"""The volunteer on the job and whoever reported the person can write to each other, and share photos,
without either seeing the other's number."""
import base64

import boto3

from raat import chat, config

def seg(marker, payload):
    return b"\xff" + bytes([marker]) + (len(payload) + 2).to_bytes(2, "big") + payload


# A tiny JPEG with an EXIF block, as a phone camera writes one, holding where it was taken.
JPEG = (b"\xff\xd8" + seg(0xE1, b"Exif\x00\x00GPS 30.3165N 78.0322E") + seg(0xFE, b"hello") + seg(0xDB, b"\x00\x01")
        + seg(0xDA, b"") + b"picture-bytes\xff\xd9")


def on_the_job(w):
    vol, other = w.volunteer("Imran"), w.volunteer("Meena", north_m=900)
    me, rid = w.report()
    offer = w.offered(vol)
    assert w.call("POST", f"/jobs/{offer['id']}/accept", {}, vol)[0] == 200
    return me, rid, vol, other, offer["id"]


def test_they_write_to_each_other_without_numbers(w):
    me, rid, vol, _, job = on_the_job(w)
    s, v = w.call("POST", f"/reports/{rid}/chat", {"text": "He is by the bus stop, under the blue sheet"}, me)
    assert s == 200 and v["chat"]["open"] and v["chat"]["volunteer"] == "Imran"
    s, b = w.call("POST", f"/jobs/{job}/chat", {"text": "Two minutes away"}, vol)
    seen = b["job"]["chat"]["messages"]
    assert [(m["who"], m["mine"], m["text"]) for m in seen] == [
        ("reporter", False, "He is by the bus stop, under the blue sheet"), ("volunteer", True, "Two minutes away")]
    told = w.view(me, rid)["chat"]["messages"]
    assert [(m["who"], m["mine"]) for m in told] == [("reporter", True), ("volunteer", False)]
    assert not any(k in m for m in told + seen for k in ("dev", "phone", "claim"))


def test_only_the_two_of_them(w):
    me, rid, vol, other, job = on_the_job(w)
    assert w.call("POST", f"/jobs/{job}/chat", {"text": "hi"}, other)[1] == {"error": "not_yours"}
    assert w.call("POST", f"/reports/{rid}/chat", {"text": "hi"}, w.phone())[0] == 404


def test_closed_before_anyone_goes_and_after_it_is_over(w):
    vol = w.volunteer("Imran")
    me, rid = w.report()
    offer = w.offered(vol)
    assert w.call("POST", f"/reports/{rid}/chat", {"text": "hello?"}, me)[1] == {"error": "chat_closed"}
    w.call("POST", f"/jobs/{offer['id']}/accept", {}, vol)
    w.call("POST", f"/reports/{rid}/chat", {"text": "thank you"}, me)
    w.call("POST", f"/jobs/{rid}/resolve", {"outcome": "BLANKET"}, vol)
    v = w.view(me, rid)["chat"]
    assert v["open"] is False and v["messages"][0]["text"] == "thank you"  # kept to read back, for a day
    assert w.call("POST", f"/reports/{rid}/chat", {"text": "?"}, me)[1] == {"error": "chat_closed"}


def test_whoever_goes_next_starts_afresh(w):
    me, rid, vol, other, job = on_the_job(w)
    w.call("POST", f"/reports/{rid}/chat", {"text": "for Imran"}, me)
    w.call("POST", f"/jobs/{job}/release", {}, vol)
    late = w.volunteer("Ravi", north_m=300)  # came on duty since: not asked before
    offer = w.offered(late)
    w.call("POST", f"/jobs/{offer['id']}/accept", {}, late)
    assert w.view(me, rid)["chat"]["messages"] == []


def test_a_photo_keeps_only_the_picture(w):
    me, rid, vol, _, job = on_the_job(w)
    s, v = w.call("POST", f"/reports/{rid}/chat", {"photo": base64.b64encode(JPEG).decode()}, me)
    [m] = v["chat"]["messages"]
    assert s == 200 and m["photo"] and m["text"] == ""
    key = f"photos/{job}/{m['id']}.jpg"
    stored = boto3.client("s3").get_object(Bucket=config.BUCKET, Key=key)["Body"].read()
    assert b"GPS" not in stored and b"hello" not in stored and b"picture-bytes" in stored
    assert stored.startswith(b"\xff\xd8\xff\xdb")
    png = base64.b64encode(b"\x89PNG\r\n\x1a\n" + b"0" * 100).decode()
    assert w.call("POST", f"/reports/{rid}/chat", {"photo": png}, me)[1] == {"error": "bad_photo"}
    assert w.call("POST", f"/reports/{rid}/chat", {"text": "   "}, me)[1] == {"error": "empty"}


def test_picture_only_refuses_what_is_not_a_jpeg():
    assert chat.picture_only(b"GIF89a") is None
    assert chat.picture_only(b"\xff\xd8\xff\xe1\x00") is None  # cut short
