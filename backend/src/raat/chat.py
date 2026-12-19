"""An anonymous chat between the volunteer on the job and whoever reported the person.

  CHAT#incId / MSG#<ms>#<rand>   one message: volunteer or reporter, the device, the text, a photo

No number goes through it, and no name but the volunteer's first name, which the reporter already sees.
A thread belongs to one volunteer's time on the job: if they hand it back, whoever goes next starts afresh.
It is open while someone is on the way or there, and kept a day for reading back. Photos keep only the
picture: what a phone writes into one (where it was taken, the phone) is cut out before it is stored.
"""
import base64
import secrets
import time

import boto3
from boto3.dynamodb.conditions import Key
from botocore.config import Config

from . import config, store

OPEN = ("CLAIMED", "ARRIVED")
MAX_TEXT = 500
MAX_PHOTO = 1_500_000
KEEP_S = 86400
SHOWN = 60  # the latest messages in a view


class Refused(Exception):
    def __init__(self, status, code):
        super().__init__(code)
        self.status, self.code = status, code


def picture_only(data):
    """A JPEG with its EXIF (which can hold where it was taken), XMP and comments cut out. None if it is not a JPEG."""
    if data[:2] != b"\xff\xd8":
        return None
    out, i = bytearray(b"\xff\xd8"), 2
    while i + 1 < len(data):
        if data[i] != 0xFF:
            return None
        while i + 1 < len(data) and data[i + 1] == 0xFF:  # fill bytes before a marker
            i += 1
        marker = data[i + 1]
        if marker == 0xDA:  # start of scan: the rest is the picture itself
            return bytes(out + data[i:])
        if marker == 0xD9:
            return bytes(out + data[i:i + 2])
        if 0xD0 <= marker <= 0xD7 or marker == 0x01:
            out += data[i:i + 2]
            i += 2
            continue
        if i + 4 > len(data):
            return None
        end = i + 2 + int.from_bytes(data[i + 2:i + 4], "big")
        if 0xE1 <= marker <= 0xEF or marker == 0xFE:  # APP1 to APP15, and comments
            i = end
            continue
        out += data[i:end]
        i = end
    return None


def post(inc, dev_id, who, text, photo):
    """Adds a message from the volunteer on the job or a reporter of this person."""
    if inc["status"] not in OPEN or not inc.get("claimedBy"):
        raise Refused(409, "chat_closed")
    text = " ".join(str(text or "").split())[:MAX_TEXT]
    data = b""
    if photo:
        try:
            data = base64.b64decode(photo, validate=True)
        except ValueError:
            raise Refused(400, "bad_photo")
        data = picture_only(data) if len(data) <= MAX_PHOTO else None
        if not data:
            raise Refused(400, "bad_photo")
    if not text and not data:
        raise Refused(400, "empty")
    if not store.bump_daily(f"CHAT#{dev_id}", 300) or data and not store.bump_daily(f"PHOTO#{dev_id}", 30):
        raise Refused(429, "daily_limit")
    msg_id = f"{int(time.time() * 1000):013d}{secrets.token_hex(3)}"
    key = ""
    if data:
        key = f"photos/{inc['id']}/{msg_id}.jpg"
        boto3.client("s3").put_object(Bucket=config.BUCKET, Key=key, Body=data, ContentType="image/jpeg")
    store.table().put_item(Item={"pk": f"CHAT#{inc['id']}", "sk": f"MSG#{msg_id}", "claim": inc["claimedBy"],
                                 "who": who, "dev": dev_id, "text": text, "photoKey": key,
                                 "at": store.now(), "ttl": store.now() + KEEP_S})


def _photo_url(key):
    return boto3.client("s3", config=Config(signature_version="s3v4")).generate_presigned_url(
        "get_object", Params={"Bucket": config.BUCKET, "Key": key}, ExpiresIn=3600)


def view(inc, dev_id):
    """The thread with the volunteer on the job, as [dev_id] sees it; None when nobody has taken the job."""
    claim = inc.get("claimedBy")
    if not claim:
        return None
    page = store.table().query(KeyConditionExpression=Key("pk").eq(f"CHAT#{inc['id']}"), ScanIndexForward=False,
                               Limit=SHOWN * 2)["Items"]
    mine = [m for m in page if m.get("claim") == claim][:SHOWN]
    return {"open": inc["status"] in OPEN, "volunteer": inc.get("volunteerName", ""),
            "messages": [{"id": m["sk"][4:], "mine": m["dev"] == dev_id, "who": m["who"], "text": m.get("text", ""),
                          "photo": _photo_url(m["photoKey"]) if m.get("photoKey") else None, "at": int(m["at"])}
                         for m in reversed(mine)]}
