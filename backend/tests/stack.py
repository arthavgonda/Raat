"""For the tests: the whole backend in one process, with in-memory AWS from moto, the real handlers
and the real state machine. Costs nothing and needs no credentials."""
import hashlib
import json
import urllib.parse
import os
import pathlib
import secrets
import threading
from datetime import datetime, timezone

ROOT = pathlib.Path(__file__).resolve().parent.parent
INVITE = "RAAT2026"
CANNED = os.environ.get("RAAT_HEARS") or "सड़क किनारे एक बुज़ुर्ग आदमी सो रहे हैं, बहुत ठिठुर रहे हैं, उनके पास कंबल नहीं है।"

os.environ.update(
    AWS_ACCESS_KEY_ID="local", AWS_SECRET_ACCESS_KEY="local", AWS_DEFAULT_REGION="us-east-1",
    AWS_EC2_METADATA_DISABLED="true", USE_LOCATION="0", STATE_MACHINE_ARN="local",
    INVITE_SHA256=hashlib.sha256(INVITE.encode()).hexdigest(),
    POLL_IDLE_S=os.environ.get("POLL_IDLE_S", "4"))
for leaked in ("AWS_PROFILE", "AWS_SESSION_TOKEN"):
    os.environ.pop(leaked, None)

import boto3  # noqa: E402
import botocore.client  # noqa: E402
from botocore.exceptions import ClientError  # noqa: E402
from moto import mock_aws  # noqa: E402

from raat import api, config, store, worker  # noqa: E402

import asl  # noqa: E402

_real_client = boto3.client
_real_call = botocore.client.BaseClient._make_api_call
_one_at_a_time = threading.RLock()


def _atomic_call(self, *a, **k):
    """DynamoDB applies each request atomically; moto needs help to do so under
    threads. Requests from different threads still interleave freely."""
    with _one_at_a_time:
        return _real_call(self, *a, **k)


class FakeTranscribe:
    """Always hears the same sentence. Real transcription needs AWS."""
    text = CANNED

    def start_transcription_job(self, OutputKey, **kw):
        boto3.client("s3").put_object(Bucket=config.BUCKET, Key=OutputKey, Body=json.dumps(
            {"results": {"transcripts": [{"transcript": self.text}]}}).encode())

    def get_transcription_job(self, **kw):
        return {"TranscriptionJob": {"TranscriptionJobStatus": "COMPLETED"}}

    def delete_transcription_job(self, **kw):
        pass


class FakeCognito:
    """The parts of a Cognito user pool that people.py uses, refusing what the real one refuses.
    [sent] is everyone's inbox: address -> the last code."""

    def __init__(self):
        self.users, self.sent, self.daily_limit = {}, {}, False

    @staticmethod
    def _no(code, message=""):
        raise ClientError({"Error": {"Code": code, "Message": message}}, "cognito")

    def _user(self, email):
        return self.users.get(email) or self._no("UserNotFoundException")

    def list_users(self, UserPoolId, Limit):
        return {"Users": [{"Username": e, "UserCreateDate": u["made"]} for e, u in self.users.items()][:Limit]}

    def admin_create_user(self, UserPoolId, Username, MessageAction, UserAttributes):
        assert MessageAction == "SUPPRESS", "a second email, with a password in it"
        if Username in self.users:
            self._no("UsernameExistsException")
        self.users[Username] = {"status": "FORCE_CHANGE_PASSWORD", "made": datetime.now(timezone.utc),
                                "verified": {"Name": "email_verified", "Value": "true"} in UserAttributes}

    def admin_set_user_password(self, UserPoolId, Username, Password, Permanent):
        assert len(Password) >= 8 and Permanent
        self._user(Username)["status"] = "CONFIRMED"

    def admin_delete_user(self, UserPoolId, Username):
        self._user(Username)
        del self.users[Username]

    def forgot_password(self, ClientId, Username):
        user = self._user(Username)
        if self.daily_limit:
            self._no("LimitExceededException", "Exceeded daily email limit for the operation or the account.")
        if user["status"] != "CONFIRMED":
            self._no("NotAuthorizedException", "User password cannot be reset in the current state.")
        if not user["verified"]:
            self._no("InvalidParameterException")
        user["code"] = self.sent[Username] = f"{secrets.randbelow(10 ** 6):06d}"

    def confirm_forgot_password(self, ClientId, Username, ConfirmationCode, Password):
        user = self._user(Username)
        if "code" not in user:
            self._no("ExpiredCodeException")
        if ConfirmationCode != user["code"]:
            self._no("CodeMismatchException")
        del user["code"]


class LocalS3:
    """moto's S3, with audio links the tests can read."""

    def __init__(self, stack):
        self.stack, self.real = stack, _real_client("s3")

    def __getattr__(self, name):
        return getattr(self.real, name)

    def generate_presigned_url(self, op, Params, ExpiresIn):
        if self.stack.audio_base:
            return self.stack.audio_base + Params["Key"]
        return self.real.generate_presigned_url(op, Params=Params, ExpiresIn=ExpiresIn)


class Stack:
    def __init__(self, speed=1.0, agent=None):
        self.closed, self.audio_base = False, None
        self.mock = mock_aws()
        self.mock.start()
        botocore.client.BaseClient._make_api_call = _atomic_call
        store._resource = None
        definition = asl.load(ROOT / "statemachine.asl.json", WorkerArn="worker", AgentArn="agent")
        self.sfn = asl.Client(definition, {
            "worker": worker.handler,
            # Without Bedrock the agent step is rules only, as when the budget is spent.
            "agent": agent or (lambda e: worker.triage_rules(dict(e["state"])))}, speed)
        self.transcribe = FakeTranscribe()
        self.cognito = FakeCognito()
        fakes = {"stepfunctions": self.sfn, "transcribe": self.transcribe, "cognito-idp": self.cognito}
        self.s3 = lambda: LocalS3(self)
        boto3.client = lambda name, *a, **k: (
            fakes.get(name) or (self.s3() if name == "s3" else _real_client(name, *a, **k)))
        boto3.client("dynamodb").create_table(
            TableName=config.TABLE, BillingMode="PAY_PER_REQUEST",
            AttributeDefinitions=[{"AttributeName": a, "AttributeType": "S"}
                                  for a in ("pk", "sk", "gsi1pk", "gsi1sk")],
            KeySchema=[{"AttributeName": "pk", "KeyType": "HASH"},
                       {"AttributeName": "sk", "KeyType": "RANGE"}],
            GlobalSecondaryIndexes=[{"IndexName": "gsi1", "Projection": {"ProjectionType": "ALL"},
                                     "KeySchema": [{"AttributeName": "gsi1pk", "KeyType": "HASH"},
                                                   {"AttributeName": "gsi1sk", "KeyType": "RANGE"}]}])
        boto3.client("s3").create_bucket(Bucket=config.BUCKET)

    def close(self):
        if self.closed:
            return
        self.closed = True
        self.sfn.stop()
        boto3.client = _real_client
        botocore.client.BaseClient._make_api_call = _real_call
        self.mock.stop()
        store._resource = None

    def call(self, method, path, body=None, token=""):
        path, _, query = path.partition("?")
        r = api.handler({"requestContext": {"http": {"method": method}}, "rawPath": path,
                         "queryStringParameters": dict(urllib.parse.parse_qsl(query)) or None,
                         "headers": {"authorization": f"Bearer {token}"},
                         "body": json.dumps(body) if body is not None else None})
        return r["statusCode"], json.loads(r["body"])
