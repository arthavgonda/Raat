"""NGOs: who may volunteer is decided by the NGO they join, not by one shared code.

  ORG#id    / META       name, join code, coordinators, shelters
  ORG#id    / MEM#devId  someone who used the join code: name, phone, pending or approved
  CODE#code / META       join code -> NGO
  CONF#INDEPENDENT / META   the group people join with no NGO's code, coordinated by whoever runs Raat
  CONF#UNCHECKED / ORG#id   an NGO that signed itself up, until whoever runs Raat has checked it

An NGO signs itself up on the website and runs its dashboard at once; or whoever runs Raat
adds one with ngo.py and sends its coordinator a one-time link. Anyone may volunteer without
an NGO: they are in the Raat group at once, and whoever runs Raat can take them out. With an
NGO's code they wait until its coordinator, who can phone them, approves them.

Until an NGO that signed itself up is checked, its shelters are not offered to volunteers (a
made-up shelter could lure people) and its dashboard does not show reports (where people sleep).
"""
import hashlib
import hmac
import re
import secrets

from boto3.dynamodb.conditions import Key

from . import config, geo, store, worker

AREA_KM = config.SEARCH_RADIUS_KM[-1]  # as far as a report looks for volunteers

ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"  # nothing that reads as another letter


def _sha(s):
    return hashlib.sha256(s.encode()).hexdigest()


def _code():
    return "".join(secrets.choice(ALPHABET) for _ in range(8))


def phone(raw):
    """Digits only, 10 to 13 of them, or None."""
    digits = re.sub(r"[\s()+-]", "", str(raw or ""))
    return digits if re.fullmatch(r"\d{10,13}", digits) else None


def get(org_id):
    return store.get("ORG", org_id)


def by_code(code):
    code = str(code or "").strip().upper()
    if not re.fullmatch(f"[{ALPHABET}]{{8}}", code):
        return None
    link = store.get("CODE", code, consistent=False)
    org = link and get(link["orgId"])
    return org if org and org.get("joinCode") == code else None


def independent(make=False):
    """Where people who volunteer without an NGO go. Whoever runs Raat coordinates it. Made on first use if [make]."""
    link = store.get("CONF", "INDEPENDENT", consistent=False)
    if link or not make:
        return link and get(link["orgId"])
    org_id = _new("Raat volunteers")
    if not store.put_new({"pk": "CONF#INDEPENDENT", "sk": "META", "orgId": org_id}):
        store.table().delete_item(Key={"pk": f"ORG#{org_id}", "sk": "META"})  # made at the same moment elsewhere
    return independent()


def make_independent(org_id):
    store.table().put_item(Item={"pk": "CONF#INDEPENDENT", "sk": "META", "orgId": org_id})


def _new(name, **about):
    org_id, code = secrets.token_hex(6), _code()
    store.table().put_item(Item={"pk": f"CODE#{code}", "sk": "META", "orgId": org_id})
    store.put_new({"pk": f"ORG#{org_id}", "sk": "META", "id": org_id, "name": name.strip()[:60],
                   "joinCode": code, "createdAt": store.now(), **about})
    return org_id


def create(name):
    """Added by whoever runs Raat. Returns the NGO and a one-time link token for its first coordinator."""
    org_id = _new(name)
    return get(org_id), coordinator_link(org_id)


def register(dev_id, name, contact, number, city):
    """An NGO signing itself up: the person signing up runs it from now on, and it waits to be checked."""
    about = {"contact": contact, "phone": number, "city": city}
    org_id = _new(name, unchecked=True, signedBy=dev_id, **about)
    store.table().put_item(Item={"pk": "CONF#UNCHECKED", "sk": f"ORG#{org_id}", "name": name.strip()[:60],
                                 "at": store.now(), **about})
    return coordinates(dev_id, org_id)


def coordinates(dev_id, org_id):
    """This phone runs the NGO from now on, beside any that already do. None if the NGO is gone."""
    org = store.update("ORG", org_id, "ADD coordinators :d", {":d": {dev_id}})
    if org:
        store.update("DEV", dev_id, "SET coordOf = :o", {":o": org_id})
    return org


def step_down(me):
    """Its coordinator is deleting their details: their name and number leave the NGO too. With nobody left
    to run it, it goes as well, unless it has volunteers or shelters; then it stays for them, and whoever
    runs Raat can send a new coordinator a link."""
    org = me.get("coordOf") and get(me["coordOf"])
    if not org or me["id"] not in (org.get("coordinators") or ()):
        return
    org_id, theirs = org["id"], org.get("signedBy", me["id"]) == me["id"]
    org = store.update("ORG", org_id, "DELETE coordinators :d" + (" REMOVE contact, phone, signedBy" if theirs else ""),
                       {":d": {me["id"]}})
    waiting = {"pk": "CONF#UNCHECKED", "sk": f"ORG#{org_id}"}
    if not org.get("coordinators"):
        store.table().delete_item(Key=waiting)  # nobody to phone
        if not org.get("shelters") and not members(org_id):
            store.table().delete_item(Key={"pk": f"CODE#{org['joinCode']}", "sk": "META"})
            store.table().delete_item(Key={"pk": f"ORG#{org_id}", "sk": "META"})
    elif theirs and org.get("unchecked"):
        store.table().update_item(Key=waiting, UpdateExpression="REMOVE contact, phone")


def unchecked():
    """NGOs that signed themselves up, oldest first, for whoever runs Raat to phone and check."""
    items = store.table().query(KeyConditionExpression=Key("pk").eq("CONF#UNCHECKED"))["Items"]
    return sorted(({"id": i["sk"][4:], "name": i["name"], "contact": i.get("contact", ""), "phone": i.get("phone", ""),
                    "city": i.get("city", ""), "at": i["at"]} for i in items), key=lambda o: int(o["at"]))


def check(org_id):
    """Checked by whoever runs Raat: its shelters are offered and its dashboard shows reports."""
    org = get(org_id)
    if not org or not org.get("unchecked"):
        return False
    store.update("ORG", org_id, "REMOVE unchecked")
    for sid in org.get("shelters") or ():
        store.update("SHELTER", sid, "REMOVE unchecked")
    store.table().delete_item(Key={"pk": "CONF#UNCHECKED", "sk": f"ORG#{org_id}"})
    return True


def coordinator_link(org_id):
    """A new one-time link. Any older unused one stops working."""
    secret = secrets.token_urlsafe(18)
    store.update("ORG", org_id, "SET claimHash = :h", {":h": _sha(secret)})
    return f"{org_id}.{secret}"


def claim(dev_id, token):
    org_id, _, secret = str(token or "").partition(".")
    org = re.fullmatch(r"[0-9a-f]{12}", org_id) and secret and get(org_id)
    if not org or not org.get("claimHash") or not hmac.compare_digest(org["claimHash"], _sha(secret)):
        return None
    # Used once: whoever gets here first removes it.
    org = store.update("ORG", org_id, "REMOVE claimHash ADD coordinators :d",
                       {":d": {dev_id}, ":h": org["claimHash"]}, cond="claimHash = :h")
    if org:
        store.update("DEV", dev_id, "SET coordOf = :o", {":o": org_id})
    return org


def new_join_code(org_id):
    """For when the link has gone further than it should. The old code stops working."""
    code = _code()
    store.table().put_item(Item={"pk": f"CODE#{code}", "sk": "META", "orgId": org_id})
    org = store.update("ORG", org_id, "SET joinCode = :c", {":c": code})
    return org


def join(me, org, name, number):
    """The person waits until a coordinator approves them. True if an NGO has taken them out before."""
    removed = bool(me.get("removedAt") or me.get("emailHash") and (store.get("EMAIL", me["emailHash"]) or {}).get("removedAt"))
    old = me.get("orgId")
    if old and old != org["id"]:
        store.table().delete_item(Key={"pk": f"ORG#{old}", "sk": f"MEM#{me['id']}"})
    store.table().put_item(Item={"pk": f"ORG#{org['id']}", "sk": f"MEM#{me['id']}", "name": name,
                                 "phone": number, "status": "pending", "at": store.now(),
                                 **({"removedBefore": True} if removed else {})})
    store.update("DEV", me["id"], "SET #r = :r, #n = :n, orgId = :o, phone = :p REMOVE moved",
                 {":r": "pending", ":n": name, ":o": org["id"], ":p": number}, {"#r": "role", "#n": "name"})
    return removed


def members(org_id):
    out, kw = [], {"KeyConditionExpression": Key("pk").eq(f"ORG#{org_id}") & Key("sk").begins_with("MEM#")}
    while True:
        page = store.table().query(**kw)
        out += [{"id": m["sk"][4:], "name": m["name"], "phone": m.get("phone", ""), "status": m["status"],
                 "at": m["at"], **({"removedBefore": True} if m.get("removedBefore") else {})} for m in page["Items"]]
        if "LastEvaluatedKey" not in page:
            break
        kw["ExclusiveStartKey"] = page["LastEvaluatedKey"]
    return sorted(out, key=lambda m: (m["status"] != "pending", -int(m["at"])))


def approve(org_id, dev_id):
    done = store.transact([
        {"Update": {"Key": {"pk": f"ORG#{org_id}", "sk": f"MEM#{dev_id}"},
                    "UpdateExpression": "SET #s = :a REMOVE removedBefore", "ConditionExpression": "attribute_exists(pk)",
                    "ExpressionAttributeNames": {"#s": "status"}, "ExpressionAttributeValues": {":a": "approved"}}},
        {"Update": {"Key": {"pk": f"DEV#{dev_id}", "sk": "META"},
                    "UpdateExpression": "SET #r = :v, blankets = if_not_exists(blankets, :one), onDuty = if_not_exists(onDuty, :f) REMOVE removedAt",
                    "ConditionExpression": "orgId = :o",
                    "ExpressionAttributeNames": {"#r": "role"},
                    "ExpressionAttributeValues": {":v": "volunteer", ":o": org_id, ":one": 1, ":f": False}}},
    ])
    mark = done and (store.get("DEV", dev_id) or {}).get("emailHash")
    if mark:
        store.update("EMAIL", mark, "REMOVE removedAt")  # taken back
    return done


def leave(dev):
    """Out at once: off duty, any job they hold goes to someone else, and their name and number are not kept."""
    if dev.get("activeIncident"):
        inc = store.get("INC", dev["activeIncident"]) or {}
        if store.release_claim(dev["activeIncident"], dev["id"], "RELEASED"):
            store.release_bed(inc)
            worker.signal((store.get("INC", inc["id"]) or {}).get("taskToken"), "released")
    if dev.get("orgId"):
        store.table().delete_item(Key={"pk": f"ORG#{dev['orgId']}", "sk": f"MEM#{dev['id']}"})
    return bool(store.update("DEV", dev["id"], "SET #r = :r, onDuty = :f REMOVE orgId, gsi1pk, gsi1sk, #n, phone",
                             {":r": "reporter", ":f": False}, {"#r": "role", "#n": "name"}))


def remove(org_id, dev_id):
    """Taken out by the NGO. Remembered, so that joining the Raat group instead is not a way straight back."""
    dev = store.get("DEV", dev_id) or {}
    if dev.get("orgId") != org_id:
        return False
    leave({**dev, "id": dev_id})
    store.update("DEV", dev_id, "SET removedAt = :n", {":n": store.now()})
    if dev.get("emailHash"):
        store.update("EMAIL", dev["emailHash"], "SET removedAt = :n REMOVE vol", {":n": store.now()})
    return True


def move(old_id, me):
    """The same person on a new phone, known by their email. Their place with an NGO comes along, approval and
    all, unless this phone has one already; the old phone is signed out."""
    old = store.get("DEV", old_id) or {}
    if old.get("role") in ("volunteer", "pending") and not me.get("orgId") and me.get("role") != "volunteer":
        if old.get("orgId"):
            key = {"pk": f"ORG#{old['orgId']}", "sk": f"MEM#{old_id}"}
            mem = store.table().get_item(Key=key, ConsistentRead=True).get("Item")
            if mem:
                store.table().put_item(Item={**mem, "sk": f"MEM#{me['id']}"})
        keep = {k: old[k] for k in ("role", "name", "phone", "orgId", "blankets", "travel") if k in old}
        store.update("DEV", me["id"], "SET onDuty = :off, " + ", ".join(f"#{k} = :{k}" for k in keep),
                     {":off": False, **{f":{k}": v for k, v in keep.items()}}, {f"#{k}": k for k in keep})
    if old:
        leave({**old, "id": old_id})
        # A phone that also runs an NGO stays confirmed for that.
        store.update("DEV", old_id, "SET moved = :t" + ("" if old.get("coordOf") else " REMOVE emailHash, emailShown"), {":t": True})


# -------------------------------------------------------------- shelters ---

def add_shelter(org_id, name, lat, lng, beds, number="", unchecked=False):
    sid = secrets.token_hex(6)
    store.put_new({"pk": f"SHELTER#{sid}", "sk": "META", "orgId": org_id, "name": name, "nameHi": name,
                   **({"unchecked": True} if unchecked else {}),
                   "phone": number or "", "lat": store.num(lat), "lng": store.num(lng), "beds": beds,
                   "capacityAt": store.now(),
                   "gsi1pk": f"SHELTER#{geo.geohash(lat, lng, store.NEAR_P)}", "gsi1sk": sid})
    store.update("ORG", org_id, "ADD shelters :s", {":s": {sid}})
    return sid


def shelters(org):
    out = []
    for sid in sorted(org.get("shelters") or ()):
        s = store.get("SHELTER", sid, consistent=False)
        if s:
            out.append({"id": sid, "name": s["name"], "beds": int(s.get("beds", 0)), "phone": s.get("phone", ""),
                        "lat": s["lat"], "lng": s["lng"], "ageMin": (store.now() - int(s.get("capacityAt", 0))) // 60})
    return out


def set_beds(org, shelter_id, beds):
    if shelter_id not in (org.get("shelters") or ()):
        return None
    return store.set_beds(shelter_id, beds)


# ------------------------------------------------------------- tonight ---

def with_duty(members_):
    """Adds what each approved volunteer is doing. Where they are is shown only while on duty."""
    devs = {d["pk"][4:]: d for d in store.get_many("DEV", [m["id"] for m in members_ if m["status"] != "pending"])}
    fresh, anchors = store.now() - config.DUTY_STALE_S, []
    for m in members_:
        d = devs.get(m["id"])
        if not d:
            continue
        on = bool(d.get("onDuty")) and int(d.get("lastSeen", 0)) >= fresh
        m.update(onDuty=on, blankets=int(d.get("blankets", 0)), job=d.get("activeIncident", ""),
                 asked=bool(d.get("offerIncident")), travel=d.get("travel", ""))
        if on:
            m.update(lat=d["lat"], lng=d["lng"], seenMin=(store.now() - int(d["lastSeen"])) // 60)
        if "lat" in d:
            anchors.append((d["lat"], d["lng"]))  # the last place they were on duty: part of the NGO's area
    return anchors


def area(shelters_, anchors):
    """Where the NGO works: around its shelters and wherever its volunteers go on duty."""
    return [(s["lat"], s["lng"]) for s in shelters_] + list(anchors)


def in_area(points, inc):
    return any(geo.haversine_m(lat, lng, inc["lat"], inc["lng"]) <= AREA_KM * 1000 for lat, lng in points)


def reports(points, hours):
    return store.incidents_near(points, AREA_KM, store.now() - hours * 3600)[:300] if points else []
