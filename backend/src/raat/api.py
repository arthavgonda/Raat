"""HTTP API behind an API Gateway HTTP API. Light imports keep polls cheap."""
import base64
import hashlib
import hmac
import json
import logging
import re
import secrets

import boto3
from botocore.config import Config

from . import chat, config, geo, orgs, people, routes, rules, store, worker

log = logging.getLogger()
log.setLevel(logging.INFO)
ID = re.compile(r"^[A-Za-z0-9-]{8,40}$")
OUTCOMES = ("BLANKET", "SHELTER", "REFUSED", "NOT_FOUND")


class Http(Exception):
    def __init__(self, status, code):
        super().__init__(code)
        self.status, self.code = status, code


def sha(s):
    return hashlib.sha256(s.encode()).hexdigest()


def _float(body, key, lo, hi):
    try:
        v = float(body[key])
    except (KeyError, TypeError, ValueError):
        raise Http(400, f"bad_{key}")
    if not lo <= v <= hi:
        raise Http(400, f"bad_{key}")
    return v


def _int(v, lo, hi, name):
    try:
        return min(hi, max(lo, int(v)))
    except (TypeError, ValueError):
        raise Http(400, f"bad_{name}")


def _clean(v, limit):
    return " ".join(str(v or "").split())[:limit]


def device(headers):
    """Bearer <deviceId>.<secret>. Only the hash of the secret is stored."""
    raw = headers.get("authorization", "").removeprefix("Bearer ").strip()
    dev_id, _, secret = raw.partition(".")
    if not ID.match(dev_id) or not secret:
        raise Http(401, "unauthorized")
    item = store.get("DEV", dev_id, consistent=False) or store.get("DEV", dev_id)
    if not item or not hmac.compare_digest(item["secretHash"], sha(secret)):
        raise Http(401, "unauthorized")
    return {**item, "id": dev_id}


def volunteer(me):
    if me.get("role") != "volunteer":
        raise Http(403, "not_a_volunteer")
    return me


def email_due(me):
    return people.on() and not me.get("emailHash")


def need_email(me, new=False):
    """Before they volunteer or run an NGO, their email is confirmed with a code. People who joined before Raat
    asked are let through on a day when Amazon will send no more codes: nobody is left in the cold over that."""
    if email_due(me) and (new or people.codes_left()):
        raise Http(403, "email_needed")


def tonight(me):
    """On duty, and heard from lately."""
    return bool(me.get("onDuty")) and store.now() - int(me.get("lastSeen", 0)) <= config.DUTY_STALE_S


# ------------------------------------------------------------- devices ---

def register(_me, _body, _id):
    dev_id, secret = secrets.token_hex(8), secrets.token_urlsafe(24)
    store.put_new({"pk": f"DEV#{dev_id}", "sk": "META", "secretHash": sha(secret),
                   "role": "reporter", "createdAt": store.now()})
    return {"token": f"{dev_id}.{secret}"}


def become_volunteer(me, body, _id):
    """Anyone may help: with no code they are a volunteer at once, in the Raat group, and see a
    person's exact spot only once they say they will go. An NGO's join code puts them in line for
    that NGO's coordinator instead; the operator's own code is for the operator."""
    code = _clean(body.get("inviteCode"), 40).upper()
    name = _clean(body.get("name"), 40)
    blankets = _int(body.get("blankets", 1), 0, 50, "blankets")
    travel = _travel(body, required=False)
    # No code: anyone may help, at once, in the Raat group; whoever runs Raat can take them out.
    org = orgs.by_code(code) if code else orgs.independent(make=True)
    if code and not org and not (config.INVITE_SHA256 and hmac.compare_digest(sha(code), config.INVITE_SHA256)):
        raise Http(403, "bad_invite")
    if org:
        if not name:
            raise Http(400, "bad_name")
        if me.get("role") == "volunteer":
            if me.get("orgId") == org["id"]:
                return {"status": "volunteer", "org": org["name"]}
            raise Http(409, "already_volunteer")
        number = orgs.phone(body.get("phone"))
        if not number:
            raise Http(400, "bad_phone")
        need_email(me, new=True)
        removed = orgs.join(me, org, name, number)
        people.volunteers_here({**me, "orgId": org["id"]})
        store.update("DEV", me["id"], "SET blankets = :b" + (", travel = :t" if travel else ""),
                     {":b": blankets, **({":t": travel} if travel else {})})
        if not code and not removed:
            orgs.approve(org["id"], me["id"])
            return {"status": "volunteer", "org": org["name"]}
        return {"status": "pending", "org": org["name"]}
    if not config.INVITE_SHA256 or not hmac.compare_digest(sha(code), config.INVITE_SHA256):
        raise Http(403, "bad_invite")
    if not name:
        raise Http(400, "bad_name")
    need_email(me, new=True)
    people.volunteers_here({**me, "role": "volunteer"})
    store.update("DEV", me["id"], "SET #r = :r, #n = :n, blankets = :b, onDuty = :f" + (", travel = :t" if travel else ""),
                 {":r": "volunteer", ":n": name, ":f": False, ":b": blankets, **({":t": travel} if travel else {})},
                 {"#r": "role", "#n": "name"})
    return {"ok": True, "status": "volunteer", "org": ""}


def _travel(body, required=True):
    travel = str(body.get("travel") or "")
    if travel and travel not in config.TRAVEL or required and not travel:
        raise Http(400, "bad_travel")
    return travel


def set_profile(me, body, _id):
    """What older versions of the app never asked, filled in later. Only for people who have joined."""
    if me.get("role") != "volunteer" and not me.get("orgId"):
        raise Http(403, "not_volunteer")
    store.update("DEV", me["id"], "SET travel = :t", {":t": _travel(body)})
    return {"travel": body["travel"]}


def who_am_i(me, _body, _id):
    """What this phone may do. Pending: joined an NGO that has not approved them yet."""
    org = me.get("orgId") and orgs.get(me["orgId"])
    coord = me.get("coordOf") and orgs.get(me["coordOf"])
    still = coord and me["id"] in (coord.get("coordinators") or ())
    return {"role": me.get("role", "reporter"), "name": me.get("name", ""), "travel": me.get("travel", ""),
            "org": org["name"] if org else "", "coordinates": coord["name"] if still else "",
            # Asked of people who volunteer or run an NGO, with a pop-up if they joined before Raat asked.
            "needsEmail": email_due(me) and bool(org or still or me.get("role") == "volunteer"),
            "email": me.get("emailShown", ""),
            # Their email was confirmed on another phone, which took over from this one.
            "moved": bool(me.get("moved"))}


def send_code(me, body, _id):
    """A 6-digit code to the address they typed."""
    email = people.address(body.get("email"))
    if not people.on():
        raise Http(404, "not_found")
    if not email:
        raise Http(400, "bad_email")
    people.send_code(me["id"], email)
    return {"ok": True}


def check_code(me, body, _id):
    """The code they were sent. What this phone may do comes back, as on a new phone it may be more than before."""
    email = people.address(body.get("email"))
    if not people.on():
        raise Http(404, "not_found")
    if not email:
        raise Http(400, "bad_email")
    people.check_code(me["id"], email, body.get("code"))
    return who_am_i(people.confirmed(me, email, runs_ngo=body.get("for") == "ngo"), None, None)


def forget_me(me, _body, _id):
    people.forget(me)
    return who_am_i({"id": me["id"]}, None, None)


def org_by_code(_me, _body, code):
    """The name on a join link, so people know whom they are joining."""
    org = orgs.by_code(code)
    if not org:
        raise Http(404, "not_found")
    return {"name": org["name"]}


# --------------------------------------------------------- coordinators ---

def become_coordinator(me, body, _id):
    need_email(me)  # before the link, which works once
    org = orgs.claim(me["id"], body.get("token"))
    if not org:
        raise Http(403, "bad_link")
    if me.get("emailHash"):
        store.update("EMAIL", me["emailHash"], "SET org = :o", {":o": org["id"]})
    return org_view({**me, "coordOf": org["id"]}, None, None)


def register_ngo(me, body, _id):
    """An NGO signs itself up and runs its dashboard at once. Until whoever runs Raat has phoned and
    checked it, its shelters are not offered and reports are not shown."""
    name, contact, city = _clean(body.get("name"), 60), _clean(body.get("contact"), 40), _clean(body.get("city"), 40)
    if len(name) < 3 or not contact:
        raise Http(400, "bad_name")
    number = orgs.phone(body.get("phone"))
    if not number:
        raise Http(400, "bad_phone")
    old = me.get("coordOf") and orgs.get(me["coordOf"])
    if old and me["id"] in (old.get("coordinators") or ()):
        raise Http(409, "already_coordinator")
    need_email(me, new=True)
    if not store.bump_daily(f"NGOS#{me['id']}", 2) or not store.bump_daily("NGOS", config.NGO_SIGNUPS_PER_DAY):
        raise Http(429, "daily_limit")
    org = orgs.register(me["id"], name, contact, number, city)
    if me.get("emailHash"):
        store.update("EMAIL", me["emailHash"], "SET org = :o", {":o": org["id"]})
    return org_view({**me, "coordOf": org["id"]}, None, None)


def check_ngo(me, _body, org_id):
    """Only whoever runs Raat, that is, the coordinators of the Raat group."""
    if coordinator(me)["id"] != (orgs.independent() or {}).get("id") or not orgs.check(org_id):
        raise Http(404, "not_found")
    return org_view(me, None, None)


def coordinator(me):
    org = me.get("coordOf") and orgs.get(me["coordOf"])
    if not org or me["id"] not in (org.get("coordinators") or ()):
        raise Http(403, "not_a_coordinator")
    need_email(me)  # the dashboard has volunteers' numbers and where people sleep
    return org


def org_view(me, body, _id):
    """Everything the coordinator's dashboard shows: one call, polled while it is open."""
    org = coordinator(me)
    hours = 168 if str((body or {}).get("hours")) == "168" else 12
    members, shelters = orgs.members(org["id"]), orgs.shelters(org)
    points = orgs.area(shelters, orgs.with_duty(members))
    names = {m["id"]: m["name"] for m in members}
    checked = not org.get("unchecked")
    out = {"id": org["id"], "name": org["name"], "joinCode": org["joinCode"], "members": members,
           "shelters": shelters, "hours": hours, "hasArea": bool(points), "now": store.now(), "checked": checked,
           # Where people sleep, only for an NGO whoever runs Raat has checked.
           "reports": [report_card(inc, names) for inc in orgs.reports(points, hours)] if checked else []}
    if org["id"] == (orgs.independent() or {}).get("id"):
        out["toCheck"] = orgs.unchecked()
    return out


def report_card(inc, ours):
    """A report as the NGO sees it. Nothing about who made it."""
    vol = inc.get("claimedBy", "")
    return {"id": inc["id"], "status": inc["status"], "outcome": inc.get("outcome", ""), "urgency": inc["urgency"],
            "lat": inc["lat"], "lng": inc["lng"], "place": inc.get("place", ""), **said(inc),
            "summaryEn": inc["summaryEn"], "summaryHi": inc["summaryHi"], "createdAt": inc["createdAt"],
            "reports": inc.get("reports", 1), "asking": len(inc.get("asking") or ()),
            "volunteerName": inc.get("volunteerName", ""), "volunteerId": vol if vol in ours else "",
            "otherGroup": bool(vol) and vol not in ours, "etaMin": inc.get("etaMin"), "claimedAt": inc.get("claimedAt"),
            # Given out there, and blankets a volunteer called for.
            "blanketsGiven": int(inc.get("blanketsGiven", 0)), "blanketsNeeded": int(inc.get("blanketsNeeded", 0)),
            "timeline": [{k: e[k] for k in ("t", "code", "name", "n", "outcome", "given") if k in e} for e in inc.get("timeline", [])]}


def ask_again(me, _body, inc_id):
    """Nobody went. Later in the night more volunteers may be on duty: try them."""
    org = coordinator(me)
    inc = store.get("INC", inc_id)
    points = orgs.area(orgs.shelters(org), orgs.with_duty(orgs.members(org["id"])))
    if not inc or org.get("unchecked") or not orgs.in_area(points, inc):
        raise Http(404, "not_found")
    if not store.reopen(inc, org["name"]):
        raise Http(409, "not_unfilled")
    start(f"{inc_id}-again-{store.now()}", {"resume": True, "reportId": inc_id, "incidentId": inc_id})
    return org_view(me, {}, None)


def approve_member(me, _body, dev_id):
    if not orgs.approve(coordinator(me)["id"], dev_id):
        raise Http(404, "not_found")
    return org_view(me, None, None)


def remove_member(me, _body, dev_id):
    if not orgs.remove(coordinator(me)["id"], dev_id):
        raise Http(404, "not_found")
    return org_view(me, None, None)


def new_join_code(me, _body, _id):
    orgs.new_join_code(coordinator(me)["id"])
    return org_view(me, None, None)


def add_shelter(me, body, _id):
    org = coordinator(me)
    name = _clean(body.get("name"), 60)
    if not name:
        raise Http(400, "bad_name")
    if len(org.get("shelters") or ()) >= 20:
        raise Http(409, "too_many")
    number = orgs.phone(body.get("phone")) if body.get("phone") else ""
    if number is None:
        raise Http(400, "bad_phone")
    orgs.add_shelter(org["id"], name, _float(body, "lat", -90, 90), _float(body, "lng", -180, 180),
                     _int(body.get("beds", 0), 0, 500, "beds"), number, unchecked=bool(org.get("unchecked")))
    return org_view(me, None, None)


def find_places(me, body, _id):
    """For placing a shelter: places matching what was typed (q), or the address at a point (lat, lng)."""
    coordinator(me)
    text = _clean(body.get("q"), 120)
    near = (_float(body, "lat", -90, 90), _float(body, "lng", -180, 180)) if body.get("lat") and body.get("lng") else (None, None)
    if text:
        return {"places": routes.suggest_places(text, *near) if len(text) >= 3 else []}
    if near[0] is None:
        raise Http(400, "bad_q")
    return {"label": routes.place_name(*near)}


def shelter_beds(me, body, shelter_id):
    if not orgs.set_beds(coordinator(me), shelter_id, _int(body.get("beds"), 0, 500, "beds")):
        raise Http(404, "not_found")
    return org_view(me, None, None)


# ---------------------------------------------------------------- duty ---

def set_duty(me, body, _id):
    volunteer(me)
    if not body.get("onDuty"):
        store.update("DEV", me["id"], "SET onDuty = :f REMOVE gsi1pk, gsi1sk", {":f": False})
        return {"onDuty": False}
    # A coordinator follows the night on the dashboard; requests go to the NGO's volunteers, not to them.
    if me.get("coordOf"):
        raise Http(409, "runs_ngo")
    if not tonight(me):  # already out when codes were switched on: they finish the night
        need_email(me)
    lat, lng = _float(body, "lat", -90, 90), _float(body, "lng", -180, 180)
    store.update("DEV", me["id"],
                 "SET onDuty = :t, lat = :la, lng = :ln, lastSeen = :now, blankets = :b, "
                 "gsi1pk = :pk, gsi1sk = :sk",
                 {":t": True, ":la": store.num(lat), ":ln": store.num(lng), ":now": store.now(),
                  ":b": _int(body.get("blankets", me.get("blankets", 1)), 0, 50, "blankets"),
                  ":pk": f"DUTY#{geo.geohash(lat, lng, store.NEAR_P)}", ":sk": me["id"]})
    return {"onDuty": True}


def poll_duty(me, _body, _id):
    """The most frequent call by far: one half-unit read when nothing is happening."""
    volunteer(me)
    if email_due(me) and me.get("onDuty") and not tonight(me) and not me.get("activeIncident") and people.codes_left():
        me = {**me, **set_duty(me, {}, None)}  # away since the codes were switched on: asked before the next request
    out = {"onDuty": bool(me.get("onDuty")), "blankets": me.get("blankets", 0),
           "name": me.get("name", ""), "offer": None, "job": None,
           "pollAfter": config.POLL_IDLE_S,
           # How far away they may be asked, drawn as a circle on the duty map.
           "reachKm": config.travel(me.get("travel"))[1], "needsEmail": email_due(me)}
    if me.get("onDuty") and store.now() - me.get("lastSeen", 0) > config.DUTY_STALE_S // 3:
        store.update("DEV", me["id"], "SET lastSeen = :n", {":n": store.now()})
    if me.get("activeIncident"):
        out["job"] = job_view(store.get("INC", me["activeIncident"]))
        out["pollAfter"] = config.POLL_ACTIVE_S
    elif me.get("offerIncident"):
        inc = store.get("INC", me["offerIncident"])
        if inc and me["id"] in (inc.get("asking") or ()) and inc["offerExpires"] > store.now():
            out["offer"] = offer_view(inc, me)
        out["pollAfter"] = config.POLL_ACTIVE_S
    # Nobody is told that someone else took a request they did not answer: it just goes. Only a tap on
    # "I'll go" that comes too late hears so, from accept().
    return out


def audio_url(key):
    """Signed with v4: in us-east-1 boto3 still defaults to v2, which new buckets refuse."""
    return boto3.client("s3", config=Config(signature_version="s3v4")).generate_presigned_url(
        "get_object", Params={"Bucket": config.BUCKET, "Key": key}, ExpiresIn=900)


def offer_view(inc, me):
    """Before accepting: how far and how urgent, but not exactly where."""
    return {"id": inc["id"], "urgency": inc["urgency"], "place": inc.get("place", ""),
            "summaryEn": inc["summaryEn"], "summaryHi": inc["summaryHi"],
            **said(inc), "etaMin": (inc.get("offerEta") or {}).get(me["id"]),
            "distanceM": round(geo.haversine_m(me["lat"], me["lng"], inc["lat"], inc["lng"])),
            "secondsLeft": max(0, int(inc["offerExpires"]) - store.now()),
            "offerSeconds": config.OFFER_SECONDS[inc["urgency"]],
            "bring": int(inc.get("blanketsNeeded", 0)), "area": area(inc)}


def area(inc):
    """Where it is, to within a few streets: a point on a 0.005-degree grid and a circle that holds the spot.
    The exact spot comes with the job, once they have said yes."""
    step = 0.005
    return {"lat": round(round(float(inc["lat"]) / step) * step, 4), "lng": round(round(float(inc["lng"]) / step) * step, 4),
            "radiusM": 450}


def said(inc):
    """How many and in what state, as the reporter said it. Old incidents have no tags."""
    return {"people": inc.get("people", 1), "peopleSaid": bool(inc.get("peopleSaid", True)),
            "tags": list(inc.get("tags") or [])}


def job_view(inc):
    shelter = None
    if inc.get("shelterId"):
        s = store.get("SHELTER", inc["shelterId"])
        shelter = {"id": inc["shelterId"], "name": s["name"], "nameHi": s.get("nameHi", s["name"]),
                   "phone": s.get("phone", ""), "lat": s["lat"], "lng": s["lng"],
                   "ageMin": (store.now() - int(s["capacityAt"])) // 60,
                   "distanceM": round(geo.haversine_m(inc["lat"], inc["lng"], s["lat"], s["lng"]))}
    audio = audio_url(inc["audioKey"]) if inc.get("audioKey") else None
    return {"id": inc["id"], "status": inc["status"], "urgency": inc["urgency"],
            "lat": inc["lat"], "lng": inc["lng"], "accuracy": inc.get("accuracy", 0),
            "place": inc.get("place", ""), **said(inc),
            "reports": inc.get("reports", 1), "maybeDuplicate": bool(inc.get("maybeDuplicateOf")),
            "summaryEn": inc["summaryEn"], "summaryHi": inc["summaryHi"],
            "shelter": shelter, "audioUrl": audio,
            # Only the volunteer on the job gets this view, and the numbers go when it is resolved.
            "callbackPhones": sorted(inc.get("callbackPhones") or []),
            # The streets from where the volunteer said yes, from Amazon Location. None: the map draws a straight line.
            "route": json.loads(inc["routeJson"]) if inc.get("routeJson") else None,
            # With whoever reported the person, without numbers. None on a call for blankets: the volunteer is there.
            "chat": chat.view(inc, inc.get("claimedBy")) if inc.get("kind") != "blankets" else None,
            # Bringing blankets to another volunteer, not finding someone.
            "bring": int(inc.get("blanketsNeeded", 0)),
            # This volunteer's own call for more blankets here, and who is bringing them.
            "moreBlankets": more_blankets_view(inc)}


def more_blankets_view(inc):
    ask = inc.get("moreBlanketsId") and store.get("INC", inc["moreBlanketsId"])
    if not ask:
        return None
    return {"count": int(ask["blanketsNeeded"]), "status": ask["status"], "volunteerName": ask.get("volunteerName", ""),
            "etaMin": ask.get("etaMin"), "claimedAt": ask.get("claimedAt"), "given": int(ask.get("blanketsGiven", 0))}


def more_blankets(me, body, inc_id):
    """Short of blankets where they are, having found more people: nearby volunteers carrying blankets are
    asked to bring some, first to say yes goes, as with any request; NGO dashboards around see it too."""
    volunteer(me)
    inc = store.get("INC", inc_id) or {}
    if inc.get("claimedBy") != me["id"] or inc["status"] not in ("CLAIMED", "ARRIVED") or inc.get("kind") == "blankets":
        raise Http(409, "not_yours")
    count = _int(body.get("count", 1), 1, 20, "count")
    before = inc.get("moreBlanketsId", "")
    if before and (store.get("INC", before) or {}).get("status") not in (None, "RESOLVED", "UNFILLED"):
        return {"job": job_view(inc)}  # already being brought, or still asking
    at, name = store.now(), me.get("name") or "A volunteer"
    # The id stays within the 40 characters an id may have.
    ask = {"id": f"{inc_id[:27]}-b{at}", "kind": "blankets", "status": "DISPATCHING", "createdAt": at, "reports": 1, "round": 0,
           "gsi1pk": f"INCS#{geo.geohash(inc['lat'], inc['lng'], store.NEAR_P)}", "gsi1sk": f"{at:010d}",
           "lat": inc["lat"], "lng": inc["lng"], "accuracy": inc.get("accuracy", 0), "place": inc.get("place", ""),
           "audioKey": "", "urgency": inc["urgency"], "people": count, "peopleSaid": True, "tags": ["no_blanket"],
           "summaryEn": f"{name} needs {count} more {'blanket' if count == 1 else 'blankets'} here, for people in the cold.",
           "summaryHi": f"{name} को यहाँ ठंड में लोगों के लिए {count} और कंबल चाहिए।",
           "planVolunteers": [], "planShelter": "", "triagedBy": "volunteer", "emergencyReason": "", "maybeDuplicateOf": "",
           "blanketsNeeded": count, "forIncident": inc_id,
           "timeline": [store.event("RECEIVED"), store.event("LOOKING")]}
    if store.open_blankets(ask, inc_id, me["id"], before):
        start(ask["id"], {"resume": True, "reportId": ask["id"], "incidentId": ask["id"]})
    return {"job": job_view(store.get("INC", inc_id))}


def _chat(inc, me, who, body):
    try:
        chat.post(inc, me["id"], who, body.get("text"), body.get("photo"))
    except chat.Refused as e:
        raise Http(e.status, e.code)


def job_chat(me, body, inc_id):
    """The volunteer on the job writes to whoever reported the person."""
    volunteer(me)
    inc = store.get("INC", inc_id)
    if not inc or inc.get("claimedBy") != me["id"]:
        raise Http(409, "not_yours")
    _chat(inc, me, "volunteer", body)
    return {"job": job_view(store.get("INC", inc_id))}


def report_chat(me, body, rep_id):
    """Someone who reported the person writes to the volunteer on the way."""
    rep = _my_report(me, rep_id)
    inc = rep.get("incidentId") and store.get("INC", rep["incidentId"])
    if not inc:
        raise Http(409, "chat_closed")
    _chat(inc, me, "reporter", body)
    return view_report(me, None, rep_id)


# ---------------------------------------------------------------- jobs ---

def accept(me, _body, inc_id):
    volunteer(me)
    before = store.get("INC", inc_id) or {}
    if not store.claim(inc_id, store.get("DEV", me["id"])):
        inc = store.get("INC", inc_id) or {}
        if inc.get("claimedBy") != me["id"]:  # otherwise: a retry after a lost reply
            store.free_volunteer(me["id"], inc_id)
            raise Http(409, "taken" if inc.get("claimedBy") else "expired")
        return {"job": job_view(inc)}
    inc = store.get("INC", inc_id)
    eta = (before.get("offerEta") or {}).get(me["id"])  # missing after a late tap from an earlier wave
    if eta is None:
        eta = geo.eta_minutes(geo.haversine_m(me["lat"], me["lng"], inc["lat"], inc["lng"]), me.get("travel"))
    line = routes.route_line(me["lat"], me["lng"], inc["lat"], inc["lng"], me.get("travel"))
    store.update("INC", inc_id, "SET etaMin = :e" + (", routeJson = :r" if line else ""),
                 {":e": int(eta), **({":r": json.dumps(line, separators=(",", ":"))} if line else {})})
    # Everyone else asked is let go, quietly: their request disappears, with no message.
    for other in (inc.get("offered") or set()) - {me["id"]}:
        store.free_volunteer(other, inc_id)
    worker.signal(inc.get("taskToken"), "accepted")
    if inc.get("kind") != "blankets":  # bringing blankets to a volunteer needs no bed
        store.hold_bed(inc)
    return {"job": job_view(store.get("INC", inc_id))}


def decline(me, _body, inc_id):
    """The others asked keep their chance; only when all have said no is the next wave asked."""
    volunteer(me)
    inc = store.update("INC", inc_id, "ADD declined :d DELETE asking :d, offered :d",
                       {":d": {me["id"]}, ":v": me["id"]},
                       cond="contains(asking, :v) AND attribute_not_exists(claimedBy)")
    store.free_volunteer(me["id"], inc_id)
    if inc and not inc.get("asking"):  # DynamoDB drops a set when its last member goes
        everyone = store.update("INC", inc_id,
                                "SET #s = :s, timeline = list_append(timeline, :e) REMOVE offerExpires",
                                {":s": "DISPATCHING", ":o": "OFFERED", ":e": [store.event("DECLINED")]},
                                {"#s": "status"},
                                cond="attribute_not_exists(asking) AND attribute_not_exists(claimedBy) AND #s = :o")
        if everyone:
            worker.signal(everyone.get("taskToken"), "declined")
    return {"ok": True}


def arrived(me, _body, inc_id):
    volunteer(me)
    inc = store.update("INC", inc_id, "SET #s = :s, timeline = list_append(timeline, :e)",
                       {":s": "ARRIVED", ":v": me["id"], ":c": "CLAIMED",
                        ":e": [store.event("ARRIVED", name=me.get("name"))]},
                       {"#s": "status"}, cond="claimedBy = :v AND #s = :c")
    inc = inc or store.get("INC", inc_id) or {}
    if inc.get("claimedBy") != me["id"]:
        raise Http(409, "not_yours")
    return {"job": job_view(inc)}


def resolve(me, body, inc_id):
    volunteer(me)
    outcome = body.get("outcome")
    if outcome not in OUTCOMES:
        raise Http(400, "bad_outcome")
    # Blankets handed out: one by default when they gave one or took them to a shelter, more if they found others.
    given = _int(body.get("given", 1 if outcome in ("BLANKET", "SHELTER") else 0), 0, 50, "given")
    inc = store.close_incident(inc_id, me["id"], outcome, given)
    if not inc:
        cur = store.get("INC", inc_id) or {}
        if cur.get("claimedBy") == me["id"] and cur["status"] == "RESOLVED":
            return {"ok": True}
        raise Http(409, "not_yours")
    if outcome != "SHELTER":
        store.release_bed(inc)
    elif inc.get("shelterId") and body.get("bedsLeft") is not None:
        # The volunteer is standing in the shelter: the freshest count there is.
        store.set_beds(inc["shelterId"], _int(body["bedsLeft"], 0, 500, "beds"))
    for rep_id in inc.get("phoneReps") or ():
        store.update("REP", rep_id, "REMOVE callbackPhone")
    worker.signal((store.get("INC", inc_id) or {}).get("taskToken"), "resolved")
    return {"ok": True}


def release(me, _body, inc_id):
    volunteer(me)
    inc = store.get("INC", inc_id) or {}
    if store.release_claim(inc_id, me["id"]):
        store.release_bed(inc)
        worker.signal((store.get("INC", inc_id) or {}).get("taskToken"), "released")
    return {"ok": True}


def shelter_full(me, _body, inc_id):
    """The stored count was wrong. Correct it for everyone and find another."""
    volunteer(me)
    inc = store.get("INC", inc_id) or {}
    if inc.get("claimedBy") != me["id"] or not inc.get("shelterId"):
        raise Http(409, "not_yours")
    full = inc["shelterId"]
    store.set_beds(full, 0)
    store.update("INC", inc_id, "REMOVE shelterId, shelterHeld")
    store.hold_bed({**inc, "planShelter": ""}, skip=(full,))
    return {"job": job_view(store.get("INC", inc_id))}


# ------------------------------------------------------------- reports ---

def audio_kind(audio):
    """Phones record m4a; browsers record webm, ogg or mp4. The bytes say which, not the sender."""
    if audio[4:8] == b"ftyp":
        return "m4a", "audio/mp4"
    if audio[:4] == b"\x1aE\xdf\xa3":
        return "webm", "audio/webm"
    if audio[:4] == b"OggS":
        return "ogg", "audio/ogg"


def create_report(me, body, _id):
    """The app picks the id, so a retry on a bad network cannot report twice."""
    rep_id = str(body.get("id", ""))
    if not ID.match(rep_id):
        raise Http(400, "bad_id")
    lat, lng = _float(body, "lat", -90, 90), _float(body, "lng", -180, 180)
    text = _clean(body.get("text"), config.MAX_TEXT_CHARS)
    audio = b""
    if body.get("audio"):
        try:
            audio = base64.b64decode(body["audio"], validate=True)
        except ValueError:
            raise Http(400, "bad_audio")
        if not 500 <= len(audio) <= config.MAX_AUDIO_BYTES or not audio_kind(audio):
            raise Http(400, "bad_audio")
    if not audio and not text:
        raise Http(400, "empty")

    existing = store.get("REP", rep_id)
    if existing and existing["reporterId"] != me["id"]:
        raise Http(409, "bad_id")
    if not existing:
        if not store.bump_daily(f"DEV#{me['id']}", config.REPORTS_PER_DEVICE_PER_DAY):
            raise Http(429, "daily_limit")
        if not store.bump_daily("ALL", config.REPORTS_PER_DAY):
            log.error("daily report cap reached")
            raise Http(503, "busy")
        ext, mime = audio_kind(audio) or ("", "")
        key = f"audio/{rep_id}.{ext}" if audio else ""
        if audio:
            boto3.client("s3").put_object(Bucket=config.BUCKET, Key=key, Body=audio, ContentType=mime)
        store.put_new({
            "pk": f"REP#{rep_id}", "sk": "META", "id": rep_id, "reporterId": me["id"],
            "text": text, "audioKey": key, "lat": store.num(lat), "lng": store.num(lng),
            # Billed time is bounded by the file size, whatever the app claims.
            "audioSeconds": max(_int(body.get("audioSeconds", 30), 1, 60, "seconds"),
                                len(audio) // 8000),
            "accuracy": _int(body.get("accuracy", 0), 0, 500, "accuracy"),
            # Phones name the place themselves for free; browsers can't.
            "place": _clean(body.get("place") or routes.place_name(lat, lng), 120),
            "createdAt": store.now(), "ttl": store.ttl()})
    start(rep_id, {"reportId": rep_id})
    return {"id": rep_id}


def start(name, state):
    """Named executions: starting the same one twice is harmless."""
    client = boto3.client("stepfunctions")
    try:
        client.start_execution(stateMachineArn=config.STATE_MACHINE_ARN, name=name,
                               input=json.dumps(state))
    except client.exceptions.ExecutionAlreadyExists:
        pass


def _my_report(me, rep_id):
    rep = store.get("REP", rep_id)
    if not rep or rep["reporterId"] != me["id"]:
        raise Http(404, "not_found")
    return rep


def view_report(me, _body, rep_id):
    """Never says which shelter: the person may be hiding from whoever is asking."""
    rep = _my_report(me, rep_id)
    out = {"id": rep_id, "status": "RECEIVED", "emergency": bool(rep.get("emergency")),
           "merged": bool(rep.get("merged")), "place": rep.get("place", ""),
           "lat": rep["lat"], "lng": rep["lng"], "heard": rules.tidy(rep.get("text", "")),
           "timeline": [{"t": rep["createdAt"], "code": "RECEIVED"}], "callbackPhone": rep.get("callbackPhone", ""),
           "spoken": bool(rep.get("audioKey")), "pollAfter": config.POLL_ACTIVE_S}
    if rep.get("incidentId"):
        inc = store.get("INC", rep["incidentId"])
        out.update(status=inc["status"], urgency=inc["urgency"], timeline=for_reporter(inc["timeline"]),
                   summaryEn=inc["summaryEn"], summaryHi=inc["summaryHi"], **said(inc),
                   volunteerName=inc.get("volunteerName", ""), etaMin=inc.get("etaMin"),
                   claimedAt=inc.get("claimedAt"), outcome=inc.get("outcome", ""), blanketsGiven=int(inc.get("blanketsGiven", 0)),
                   triagedBy=inc.get("triagedBy", ""), chat=chat.view(inc, me["id"]))
        if inc["status"] in ("RESOLVED", "UNFILLED"):
            out["pollAfter"] = 0
    return out


# What the person who reported is told: where things stand. Never how many volunteers were asked, who
# did not answer or said no, or how far the search went; only that a volunteer is being found, who is coming,
# and, if they drop out, that someone else is being found.
REPORTER_SEES = {"RECEIVED", "JOINED", "OFFERED", "ACCEPTED", "RELEASED", "NO_SHOW", "ARRIVED", "RESOLVED", "UNFILLED", "EMERGENCY", "AGAIN"}


def for_reporter(timeline):
    out = []
    for e in timeline:
        if e["code"] not in REPORTER_SEES:
            continue
        if e["code"] == "OFFERED":
            if out and out[-1]["code"] == "OFFERED":
                continue  # one "finding a volunteer" for each search, however many rounds it takes
            e = {k: v for k, v in e.items() if k != "n"}
        out.append(e)
    return out


def set_callback(me, body, rep_id):
    """The reporter's number, if they want the volunteer to be able to call them. Empty takes it away."""
    rep = _my_report(me, rep_id)
    raw = str(body.get("phone") or "").strip()
    number = orgs.phone(raw) if raw else ""
    if raw and not number:
        raise Http(400, "bad_phone")
    if number:
        store.update("REP", rep_id, "SET callbackPhone = :p", {":p": number})
    else:
        store.update("REP", rep_id, "REMOVE callbackPhone")
    # Read again: the report may have joined an incident meanwhile. The worker does the same after linking.
    inc_id = (store.get("REP", rep_id) or {}).get("incidentId")
    store.share_callback(inc_id, rep_id, number, rep.get("callbackPhone", ""))
    return view_report(me, None, rep_id)


def send_volunteer(me, _body, rep_id):
    """After an emergency verdict, the reporter can ask for a volunteer as well."""
    rep = _my_report(me, rep_id)
    inc_id = rep.get("incidentId")
    inc = inc_id and store.update(
        "INC", inc_id, "SET #s = :s, timeline = list_append(timeline, :e)",
        {":s": "DISPATCHING", ":em": "EMERGENCY", ":e": [store.event("LOOKING")]},
        {"#s": "status"}, cond="#s = :em")
    if inc:
        start(f"{inc_id}-volunteer", {"resume": True, "reportId": rep_id, "incidentId": inc_id})
    return view_report(me, None, rep_id)


ROUTES = [(m, re.compile(f"^{p}$"), f) for m, p, f in (
    ("GET", "/duty", poll_duty),
    ("GET", "/reports/([^/]+)", view_report),
    ("GET", "/me", who_am_i),
    ("POST", "/me/delete", forget_me),
    ("POST", "/email", send_code),
    ("POST", "/email/check", check_code),
    ("GET", "/orgs/([^/]+)", org_by_code),
    ("GET", "/org", org_view),
    ("POST", "/coordinators", become_coordinator),
    ("POST", "/ngos", register_ngo),
    ("POST", "/org/ngos/([^/]+)/check", check_ngo),
    ("POST", "/org/members/([^/]+)/approve", approve_member),
    ("POST", "/org/members/([^/]+)/remove", remove_member),
    ("POST", "/org/code", new_join_code),
    ("POST", "/org/shelters", add_shelter),
    ("GET", "/org/places", find_places),
    ("POST", "/org/shelters/([^/]+)/beds", shelter_beds),
    ("POST", "/org/reports/([^/]+)/again", ask_again),
    ("POST", "/devices", register),
    ("POST", "/volunteers", become_volunteer),
    ("POST", "/profile", set_profile),
    ("POST", "/duty", set_duty),
    ("POST", "/reports", create_report),
    ("POST", "/reports/([^/]+)/volunteer", send_volunteer),
    ("POST", "/reports/([^/]+)/phone", set_callback),
    ("POST", "/jobs/([^/]+)/accept", accept),
    ("POST", "/jobs/([^/]+)/chat", job_chat),
    ("POST", "/reports/([^/]+)/chat", report_chat),
    ("POST", "/jobs/([^/]+)/decline", decline),
    ("POST", "/jobs/([^/]+)/arrived", arrived),
    ("POST", "/jobs/([^/]+)/resolve", resolve),
    ("POST", "/jobs/([^/]+)/release", release),
    ("POST", "/jobs/([^/]+)/shelter-full", shelter_full),
    ("POST", "/jobs/([^/]+)/more-blankets", more_blankets),
)]


def reply(status, body):
    return {"statusCode": status, "headers": {"content-type": "application/json"},
            "body": json.dumps(body, ensure_ascii=False,
                               default=lambda o: int(o) if o == o.to_integral_value() else float(o))}


def handler(evt, _ctx=None):
    method, path = evt["requestContext"]["http"]["method"], evt["rawPath"]
    try:
        for m, pattern, fn in ROUTES:
            hit = pattern.match(path)
            if m != method or not hit:
                continue
            arg = hit.group(1) if hit.groups() else None
            if arg and not ID.match(arg):
                raise Http(404, "not_found")
            me = None if fn is register else device(evt.get("headers", {}))
            raw = evt.get("body") or "{}"
            if evt.get("isBase64Encoded"):
                raw = base64.b64decode(raw).decode()
            try:
                body = json.loads(raw)
            except ValueError:
                raise Http(400, "bad_json")
            if not isinstance(body, dict):
                raise Http(400, "bad_json")
            if method == "GET":
                body = dict(evt.get("queryStringParameters") or {})
            return reply(200, fn(me, body, arg))
        raise Http(404, "not_found")
    except (Http, people.Refused) as e:
        return reply(e.status, {"error": e.code})
    except Exception:
        log.exception("unhandled")
        return reply(500, {"error": "server"})
