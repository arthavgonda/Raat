"""Plays the whole demo against the deployed server, then deletes what it made.

  AWS_PROFILE=raat-admin .venv/bin/python live_check.py [recording.m4a]

One phone reports, both volunteers nearby are asked at once, the further one taps first and gets it,
the other's request goes away without a word, the one who went runs short and calls for blankets, the
other brings them, and the reporter sees it resolved with the blankets given. Costs about a cent.
"""
import base64
import json
import pathlib
import sys
import time
import urllib.error
import urllib.request
import uuid

import boto3
from boto3.dynamodb.conditions import Key

ROOT = pathlib.Path(__file__).resolve().parent
REGION, STACK = "us-east-1", "raat"
# Sand dunes west of Jaisalmer, so a test does not ring a real volunteer's phone.
LAT, LNG = 26.8290, 70.5090


def rows(table, pk):
    return table.query(KeyConditionExpression=Key("pk").eq(pk))["Items"]


def main(recording):
    stack = boto3.client("cloudformation", region_name=REGION).describe_stacks(StackName=STACK)["Stacks"][0]
    outputs = {o["OutputKey"]: o["OutputValue"] for o in stack["Outputs"]}
    codes = any(p["ParameterKey"] == "EmailCodes" and p["ParameterValue"] == "on" for p in stack.get("Parameters", []))
    table = boto3.resource("dynamodb", region_name=REGION).Table(outputs["TableName"])
    url, made, began = outputs["ApiUrl"], [], time.time()

    def say(*words):
        print(f"{time.time() - began:6.1f}s", *words, flush=True)

    def call(method, path, token="", **body):
        req = urllib.request.Request(url + path, method=method, data=json.dumps(body).encode() if method == "POST" else None,
                                     headers={"content-type": "application/json", "authorization": f"Bearer {token}"})
        try:
            with urllib.request.urlopen(req, timeout=30) as r:
                return json.load(r)
        except urllib.error.HTTPError as e:
            raise SystemExit(f"{method} {path}: HTTP {e.code} {e.read().decode()[:300]}")

    def device():
        token = call("POST", "/devices")["token"]
        made.append(f"DEV#{token.split('.')[0]}")
        return token

    def until(what, check, seconds):
        end = time.time() + seconds
        while time.time() < end:
            found = check()
            if found:
                say(what)
                return found
            time.sleep(2)
        raise SystemExit(f"gave up waiting: {what}")

    try:
        reporter, near, far = device(), device(), device()
        invite = (ROOT / ".invite").read_text().strip()
        for token, name, d in ((near, "Asha", .004), (far, "Imran", .02)):
            if codes:  # as if each had confirmed an email: this check has no inbox to read a code from
                table.update_item(Key={"pk": f"DEV#{token.split('.')[0]}", "sk": "META"}, UpdateExpression="SET emailHash = :h",
                                  ExpressionAttributeValues={":h": "live-check"})
            call("POST", "/volunteers", token, name=name, inviteCode=invite, blankets=2)
            call("POST", "/duty", token, onDuty=True, lat=LAT + d, lng=LNG, blankets=2)
        say("two volunteers on duty")

        rep = str(uuid.uuid4())
        made.append(f"REP#{rep}"), made.append(f"INC#{rep}")
        said = {"audio": base64.b64encode(pathlib.Path(recording).read_bytes()).decode(), "audioSeconds": 10} if recording \
            else {"text": "Ek buzurg aadmi footpath par so rahe hain, bahut thand hai, kambal nahi hai"}
        call("POST", "/reports", reporter, id=rep, lat=LAT, lng=LNG, accuracy=10, place="Test", **said)
        say("report sent")
        number = call("POST", f"/reports/{rep}/phone", reporter, phone="98111 22333")["callbackPhone"]
        say("the reporter leaves a number:", number)

        offer = until("both volunteers' phones buzz together", lambda: call("GET", "/duty", far)["offer"] and call("GET", "/duty", near)["offer"], 120)
        say("  says:", offer["summaryEn"], "|", offer["summaryHi"], "|", offer["urgency"])
        assert "askedTogether" not in offer, "a volunteer is not told how many were asked"
        assert "callbackPhones" not in offer, "an offer must not carry the reporter's number"
        assert "lat" not in offer and offer["area"]["radiusM"] > 0, "an offer shows only roughly where"
        say("  the offer's map shows a circle", offer["area"]["radiusM"], "m around a nearby point, not the spot")
        job = call("POST", f"/jobs/{rep}/accept", far)["job"]
        say("the volunteer's streets from Amazon Location:", len(job["route"] or []), "points")
        assert job["route"] and len(job["route"]) > 1, "accepting should fetch the route"
        say("the further volunteer taps first and gets it, with the reporter's number:", job["callbackPhones"])
        assert job["callbackPhones"] == [number], job["callbackPhones"]
        gone = until("the other volunteer's request goes away", lambda: (d := call("GET", "/duty", near)) and not d["offer"] and d, 30)
        assert "notice" not in gone, "a volunteer who did not tap is not told someone else went"
        say("  without a word to them")
        if job["audioUrl"]:
            with urllib.request.urlopen(job["audioUrl"], timeout=30) as r:
                say(f"the recording plays: {len(r.read())} bytes, {r.headers['content-type']}")
        seen = until("the reporter sees who is coming", lambda: (v := call("GET", f"/reports/{rep}", reporter))["status"] == "CLAIMED" and v, 30)
        say("  volunteer:", seen["volunteerName"], "| heard:", seen["heard"])
        call("POST", f"/jobs/{rep}/arrived", far)
        # More people there than blankets: the other volunteer is asked to bring two.
        ask = call("POST", f"/jobs/{rep}/more-blankets", far, count=2)["job"]["moreBlankets"]
        say("the volunteer runs short and calls for", ask["count"], "blankets")
        bring = until("the other volunteer is asked to bring them", lambda: call("GET", "/duty", near)["offer"], 120)
        made.append(f"INC#{bring['id']}")
        assert bring["bring"] == 2, bring
        say("  says:", bring["summaryEn"])
        call("POST", f"/jobs/{bring['id']}/accept", near)
        until("the one who called sees who is bringing them",
              lambda: (call("GET", "/duty", far)["job"]["moreBlankets"] or {}).get("volunteerName") == "Asha", 30)
        call("POST", f"/jobs/{bring['id']}/arrived", near)
        call("POST", f"/jobs/{bring['id']}/resolve", near, outcome="BLANKET", given=2)
        call("POST", f"/jobs/{rep}/resolve", far, outcome="BLANKET", given=3)
        done = until("the reporter sees it resolved", lambda: (v := call("GET", f"/reports/{rep}", reporter))["status"] == "RESOLVED" and v, 30)
        say("  steps:", " > ".join(s["code"] for s in done["timeline"]), "| blankets given:", done["blanketsGiven"])
        assert done["blanketsGiven"] == 3 and "wave" not in done and all("n" not in s for s in done["timeline"])
        assert done["callbackPhone"] == "", "the number must go when the job is resolved"
        say("the reporter's number is gone once it is resolved")
        row = table.get_item(Key={"pk": f"INC#{rep}", "sk": "META"})["Item"]
        say("  judged by:", row["triagedBy"])
    finally:
        cells = {i.get("areaCell") for pk in made for i in rows(table, pk)} - {None}
        for pk in made + [f"AREA#{c}" for c in cells]:
            for i in rows(table, pk):
                table.delete_item(Key={"pk": i["pk"], "sk": i["sk"]})
        say("test records deleted")


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else None)
