"""All DynamoDB access. One table, on-demand.

  DEV#id      / META    device; also the volunteer profile and duty state
  REP#id      / META    one report by one person
  INC#id      / META    one person in need; many reports can point here
  SHELTER#id  / META    beds free, and when that was last confirmed
  AREA#gh6    / REV     counter that makes "is this a duplicate?" race-free
  AREA#gh6    / INC#id  open incidents here (strongly consistent, unlike a GSI)
  ORG#id, CODE#code     NGOs and their volunteers: see orgs.py
  EMAIL#hash  / META    a confirmed address, as a hash: see people.py
  GSI1: on-duty volunteers, shelters and incidents (by time) by 4-character geohash
"""
import time
from decimal import Decimal

import boto3
from boto3.dynamodb.conditions import Key
from botocore.exceptions import ClientError

from . import config, geo

_resource = None
AREA_P, NEAR_P = 6, 4


class AreaChanged(Exception):
    """Someone else opened an incident here while we were deciding."""


def table():
    global _resource
    if _resource is None:
        _resource = boto3.resource("dynamodb")
    return _resource.Table(config.TABLE)


def now():
    return int(time.time())


def num(v):
    return Decimal(str(round(float(v), 6)))


def ttl(days=config.DATA_TTL_DAYS):
    return now() + days * 86400


def event(code, **data):
    return {"t": now(), "code": code, **{k: v for k, v in data.items() if v is not None}}


def _failed(e):
    return e.response["Error"]["Code"] in ("ConditionalCheckFailedException",
                                           "TransactionCanceledException")


def _raise_unless_condition(e):
    """Cancelled for throttling or conflict is not the same as losing a race."""
    if not _failed(e):
        raise e
    reasons = [r.get("Code") for r in e.response.get("CancellationReasons", [])]
    if reasons and "ConditionalCheckFailed" not in reasons:
        raise e


def get(kind, id_, consistent=True):
    return table().get_item(Key={"pk": f"{kind}#{id_}", "sk": "META"},
                            ConsistentRead=consistent).get("Item")


def update(kind, id_, expr, values=None, names=None, cond=None):
    """Conditional update. Returns the new item, or None if the condition failed."""
    kw = {"Key": {"pk": f"{kind}#{id_}", "sk": "META"}, "UpdateExpression": expr,
          "ReturnValues": "ALL_NEW", "ConditionExpression": cond or "attribute_exists(pk)"}
    if values:
        kw["ExpressionAttributeValues"] = values
    if names:
        kw["ExpressionAttributeNames"] = names
    for attempt in range(4):
        try:
            return table().update_item(**kw)["Attributes"]
        except ClientError as e:
            # Collided with a transaction on the same item; not a lost race.
            if (e.response["Error"]["Code"] == "TransactionConflictException" and attempt < 3):
                time.sleep(0.05 * 2 ** attempt)
                continue
            _raise_unless_condition(e)
            return None


def upsert(kind, id_, expr, values):
    return table().update_item(Key={"pk": f"{kind}#{id_}", "sk": "META"}, UpdateExpression=expr,
                               ExpressionAttributeValues=values, ReturnValues="ALL_NEW")["Attributes"]


def put_new(item):
    try:
        table().put_item(Item=item, ConditionExpression="attribute_not_exists(pk)")
        return True
    except ClientError as e:
        _raise_unless_condition(e)
        return False


def put_over(item, was, stamp):
    """Put an item in place of the one that was read (None: there was none). False if it has changed since."""
    kw = {"ConditionExpression": "attribute_not_exists(pk)"} if not was else {
        "ConditionExpression": "#s = :s", "ExpressionAttributeNames": {"#s": stamp}, "ExpressionAttributeValues": {":s": was[stamp]}}
    try:
        table().put_item(Item=item, **kw)
        return True
    except ClientError as e:
        _raise_unless_condition(e)
        return False


def put_back(item, was):
    """Undo a put_over."""
    if was:
        table().put_item(Item=was)
    else:
        table().delete_item(Key={"pk": item["pk"], "sk": item["sk"]})


def transact(ops):
    """True if committed, False if any condition failed."""
    for op in ops:
        for body in op.values():
            body["TableName"] = config.TABLE
    for attempt in range(4):
        try:
            table().meta.client.transact_write_items(TransactItems=ops)
            return True
        except ClientError as e:
            try:
                _raise_unless_condition(e)
                return False
            except ClientError:
                if attempt == 3:
                    raise
                time.sleep(0.05 * 2 ** attempt)


def add_event(inc_id, code, **data):
    return update("INC", inc_id, "SET timeline = list_append(timeline, :e)",
                  {":e": [event(code, **data)]})


def _day(owner, resets_at):
    """Today's count for [owner]. The day begins at [resets_at] hours UTC."""
    return {"pk": owner, "sk": time.strftime("DAY#%Y-%m-%d", time.gmtime(time.time() - resets_at * 3600))}


def used_today(owner, resets_at=0):
    return int((table().get_item(Key=_day(owner, resets_at)).get("Item") or {}).get("n", 0))


def use_up(owner, limit, resets_at=0):
    table().put_item(Item={**_day(owner, resets_at), "n": limit, "ttl": ttl(2)})


def bump_daily(owner, limit, resets_at=0):
    """Count one report against today's limit. False when it is used up."""
    try:
        table().update_item(
            Key=_day(owner, resets_at),
            UpdateExpression="ADD n :one SET #t = :t",
            ConditionExpression="attribute_not_exists(n) OR n < :max",
            ExpressionAttributeNames={"#t": "ttl"},
            ExpressionAttributeValues={":one": 1, ":t": ttl(2), ":max": limit})
        return True
    except ClientError as e:
        _raise_unless_condition(e)
        return False


# ---------------------------------------------------------------- nearby ---

def _nearby(kind, lat, lng, radius_km):
    out = []
    for cell in geo.cells_covering(lat, lng, radius_km * 1000, NEAR_P):
        kw = {"IndexName": "gsi1", "KeyConditionExpression": Key("gsi1pk").eq(f"{kind}#{cell}")}
        while True:
            page = table().query(**kw)
            for it in page["Items"]:
                d = geo.haversine_m(lat, lng, it["lat"], it["lng"])
                if d <= radius_km * 1000:
                    out.append({**it, "id": it["pk"].split("#", 1)[1], "distanceM": round(d)})
            if "LastEvaluatedKey" not in page:
                break
            kw["ExclusiveStartKey"] = page["LastEvaluatedKey"]
    return sorted(out, key=lambda x: x["distanceM"])


def get_many(kind, ids):
    """Several items by id, in any order. Missing ones are left out."""
    out, keys = [], [{"pk": f"{kind}#{i}", "sk": "META"} for i in dict.fromkeys(ids)]
    client = table().meta.client
    for start in range(0, len(keys), 100):
        ask = {config.TABLE: {"Keys": keys[start:start + 100]}}
        while ask:
            page = client.batch_get_item(RequestItems=ask)
            out += page["Responses"].get(config.TABLE, [])
            ask = page.get("UnprocessedKeys") or None
    return out


def incidents_near(points, radius_km, since):
    """Incidents since a time within radius_km of any of the points, newest first."""
    cells = sorted({c for lat, lng in points for c in geo.cells_covering(lat, lng, radius_km * 1000, NEAR_P)})
    found = {}
    for cell in cells:
        kw = {"IndexName": "gsi1",
              "KeyConditionExpression": Key("gsi1pk").eq(f"INCS#{cell}") & Key("gsi1sk").gte(f"{since:010d}")}
        while True:
            page = table().query(**kw)
            for it in page["Items"]:
                if any(geo.haversine_m(lat, lng, it["lat"], it["lng"]) <= radius_km * 1000 for lat, lng in points):
                    found[it["id"]] = it
            if "LastEvaluatedKey" not in page:
                break
            kw["ExclusiveStartKey"] = page["LastEvaluatedKey"]
    return sorted(found.values(), key=lambda i: -int(i["createdAt"]))


def reopen(inc, by):
    """Ask volunteers again about someone nobody went to. Only from UNFILLED, so twice is harmless."""
    cell = geo.geohash(inc["lat"], inc["lng"], AREA_P)
    return transact([
        {"Update": {
            "Key": {"pk": f"INC#{inc['id']}", "sk": "META"},
            "UpdateExpression": ("SET #s = :s, #r = :zero, areaCell = :c, timeline = list_append(timeline, :e) "
                                 "REMOVE declined, offered"),
            "ConditionExpression": "#s = :unfilled AND attribute_not_exists(claimedBy)",
            "ExpressionAttributeNames": {"#s": "status", "#r": "round"},
            "ExpressionAttributeValues": {":s": "DISPATCHING", ":zero": 0, ":c": cell, ":unfilled": "UNFILLED",
                                          ":e": [event("AGAIN", name=by)]}}},
        {"Put": {"Item": {"pk": f"AREA#{cell}", "sk": f"INC#{inc['id']}", "lat": inc["lat"], "lng": inc["lng"],
                          "accuracy": inc.get("accuracy", 0), "ttl": ttl(1), "createdAt": inc["createdAt"],
                          "summary": inc["summaryEn"]}}},
    ])


def volunteers_near(lat, lng, radius_km, exclude=()):
    """On duty, seen recently, carrying a blanket, not busy, and close enough for how they travel."""
    cutoff = now() - config.DUTY_STALE_S
    return [v for v in _nearby("DUTY", lat, lng, radius_km)
            if v["id"] not in exclude and v.get("lastSeen", 0) >= cutoff
            and v["distanceM"] <= config.travel(v.get("travel"))[1] * 1000
            and v.get("blankets", 0) > 0
            and not v.get("offerIncident") and not v.get("activeIncident")]


def shelters_near(lat, lng, radius_km=25, exclude=()):
    """Ranked by distance, with stale bed counts pushed down rather than hidden."""
    out = []
    for s in _nearby("SHELTER", lat, lng, radius_km):
        if s["id"] in exclude or s.get("beds", 0) <= 0:
            continue
        age_h = (now() - int(s.get("capacityAt", 0))) / 3600
        s["ageMin"] = round(age_h * 60)
        s["verified"] = age_h < config.SHELTER_STALE_H
        # A bed seen hours ago is worth a 3 km detour to one seen recently, and
        # the last one or two beds are the likeliest to be gone already.
        s["score"] = (s["distanceM"] / 1000 + (0 if s["verified"] else 3)
                      + (2 if s["beds"] <= 2 and age_h > 1 else 0))
        out.append(s)
    return sorted(out, key=lambda s: s["score"])


# ---------------------------------------------------------------- dedupe ---

def area_snapshot(lat, lng, accuracy=0):
    """Open incidents close by, plus the area revisions they were read at.

    Revisions are read first. If anything is written after that, the commit in
    open_incident fails and the caller looks again.
    """
    cells = geo.cells_covering(lat, lng, config.DEDUPE_MAX_M, AREA_P)
    revs = {}
    for c in cells:
        item = table().get_item(Key={"pk": f"AREA#{c}", "sk": "REV"},
                                ConsistentRead=True).get("Item") or {}
        revs[c] = int(item.get("rev", 0))
    found, oldest = [], now() - config.DEDUPE_HOURS * 3600
    for c in cells:
        page = table().query(ConsistentRead=True, KeyConditionExpression=Key("pk").eq(f"AREA#{c}")
                             & Key("sk").begins_with("INC#"))
        for it in page["Items"]:
            d = geo.haversine_m(lat, lng, it["lat"], it["lng"])
            # Phone GPS between buildings is poor, so allow for both errors.
            limit = min(config.DEDUPE_MAX_M, 40 + float(accuracy) + float(it.get("accuracy", 0)))
            # A volunteer's call for more blankets is not someone new to merge a report into.
            if it["createdAt"] >= oldest and d <= limit and not it.get("blankets"):
                found.append({"id": it["sk"][4:], "distanceM": round(d),
                              "minutesAgo": (now() - int(it["createdAt"])) // 60,
                              "summary": it.get("summary", "")})
    return sorted(found, key=lambda x: x["distanceM"]), revs


def open_incident(inc, report_id, revs):
    """Create the incident only if nobody opened another one here meanwhile."""
    cell = geo.geohash(inc["lat"], inc["lng"], AREA_P)
    ops = [{"Update": {
        "Key": {"pk": f"AREA#{c}", "sk": "REV"},
        "UpdateExpression": "SET rev = :n, #t = :t",
        "ConditionExpression": "rev = :o" if r else "attribute_not_exists(rev)",
        "ExpressionAttributeNames": {"#t": "ttl"},
        "ExpressionAttributeValues": {":n": r + 1, ":t": ttl(), **({":o": r} if r else {})},
    }} for c, r in revs.items()]
    ops += [
        {"Put": {"Item": {"pk": f"AREA#{cell}", "sk": f"INC#{inc['id']}", "lat": inc["lat"],
                          "lng": inc["lng"], "accuracy": inc["accuracy"], "ttl": ttl(1),
                          "createdAt": inc["createdAt"], "summary": inc["summaryEn"]}}},
        {"Put": {"Item": {**inc, "pk": f"INC#{inc['id']}", "sk": "META", "areaCell": cell,
                          "ttl": ttl()},
                 "ConditionExpression": "attribute_not_exists(pk)"}},
        {"Update": {"Key": {"pk": f"REP#{report_id}", "sk": "META"},
                    "UpdateExpression": "SET incidentId = :i, emergency = :e",
                    "ConditionExpression": "attribute_not_exists(incidentId)",
                    "ExpressionAttributeValues": {":i": inc["id"],
                                                  ":e": inc["status"] == "EMERGENCY"}}},
    ]
    if not transact(ops):
        # Either the area moved, or a retry of this same report already won.
        if not (get("REP", report_id) or {}).get("incidentId"):
            raise AreaChanged()


def join_incident(inc_id, report_id, emergency):
    """Attach another report. False if the incident closed in the meantime."""
    sets = "SET timeline = list_append(timeline, :ev), reports = reports + :one"
    if emergency:
        sets += ", urgency = :crit"
    return transact([
        {"Update": {"Key": {"pk": f"INC#{inc_id}", "sk": "META"}, "UpdateExpression": sets,
                    "ConditionExpression": "attribute_exists(areaCell)",
                    "ExpressionAttributeValues": {
                        ":ev": [event("JOINED")], ":one": 1,
                        **({":crit": "critical"} if emergency else {})}}},
        {"Update": {"Key": {"pk": f"REP#{report_id}", "sk": "META"},
                    "UpdateExpression": "SET incidentId = :i, merged = :t, emergency = :e",
                    "ConditionExpression": "attribute_not_exists(incidentId)",
                    "ExpressionAttributeValues": {":i": inc_id, ":t": True, ":e": emergency}}},
    ])


def add_details(inc_id, people, tags):
    """A second report can say more. Tags only grow; the count takes the larger."""
    inc = get("INC", inc_id) or {}
    merged = [t for t in dict.fromkeys(list(inc.get("tags") or []) + list(tags))]
    sets, vals = ["tags = :t"], {":t": merged}
    if people and (not inc.get("peopleSaid") or people > int(inc.get("people", 1))):
        sets.append("people = :p, peopleSaid = :y")
        vals.update({":p": min(50, int(people)), ":y": True})
    update("INC", inc_id, "SET " + ", ".join(sets), vals)


# ---------------------------------------------------------------- offers ---

def reserve_volunteer(vol_id, inc_id):
    """One volunteer never holds two offers."""
    return update("DEV", vol_id, "SET offerIncident = :i", {":i": inc_id, ":t": True},
                  cond="onDuty = :t AND attribute_not_exists(offerIncident) "
                       "AND attribute_not_exists(activeIncident)")


def free_volunteer(vol_id, inc_id):
    """Withdraws an offer, without a word: the request just goes from their phone."""
    update("DEV", vol_id, "REMOVE offerIncident", {":i": inc_id}, cond="offerIncident = :i")


def claim(inc_id, vol):
    """The lock. Anyone who was offered the job may take it, even late, but
    exactly one transaction can find claimedBy missing."""
    v = vol["pk"].split("#", 1)[1]
    return transact([
        {"Update": {
            "Key": {"pk": f"INC#{inc_id}", "sk": "META"},
            "UpdateExpression": ("SET claimedBy = :v, volunteerName = :name, claimedAt = :now, "
                                 "#s = :claimed, timeline = list_append(timeline, :e) "
                                 "REMOVE asking, offerExpires"),
            "ConditionExpression": ("attribute_not_exists(claimedBy) AND contains(offered, :v) "
                                    "AND #s IN (:offered, :looking)"),
            "ExpressionAttributeNames": {"#s": "status"},
            "ExpressionAttributeValues": {
                ":v": v, ":name": vol.get("name", ""), ":now": now(), ":claimed": "CLAIMED",
                ":offered": "OFFERED", ":looking": "DISPATCHING",
                ":e": [event("ACCEPTED", name=vol.get("name"))]}}},
        {"Update": {
            "Key": {"pk": f"DEV#{v}", "sk": "META"},
            "UpdateExpression": "SET activeIncident = :i REMOVE offerIncident",
            "ConditionExpression": "attribute_not_exists(activeIncident)",
            "ExpressionAttributeValues": {":i": inc_id}}},
    ])


def release_claim(inc_id, vol_id, code="RELEASED"):
    """Hand the job back so the next volunteer can be asked."""
    return transact([
        {"Update": {
            "Key": {"pk": f"INC#{inc_id}", "sk": "META"},
            "UpdateExpression": ("SET #s = :s, timeline = list_append(timeline, :e) "
                                 "REMOVE claimedBy, volunteerName, claimedAt, etaMin, "
                                 "shelterId, shelterHeld ADD declined :d DELETE offered :d"),
            "ConditionExpression": "claimedBy = :v AND #s <> :done",
            "ExpressionAttributeNames": {"#s": "status"},
            "ExpressionAttributeValues": {":s": "DISPATCHING", ":v": vol_id, ":d": {vol_id},
                                          ":done": "RESOLVED", ":e": [event(code)]}}},
        {"Update": {"Key": {"pk": f"DEV#{vol_id}", "sk": "META"},
                    "UpdateExpression": "REMOVE activeIncident",
                    "ConditionExpression": "activeIncident = :i",
                    "ExpressionAttributeValues": {":i": inc_id}}},
    ])


def share_callback(inc_id, rep_id, number, old=""):
    """A reporter's number on the open incident, for whichever volunteer goes. Not once it is closed."""
    if not inc_id:
        return
    if old and old != number:
        update("INC", inc_id, "DELETE callbackPhones :o", {":o": {old}}, cond="attribute_exists(areaCell)")
    if number:
        update("INC", inc_id, "ADD callbackPhones :p, phoneReps :r", {":p": {number}, ":r": {rep_id}},
               cond="attribute_exists(areaCell)")


def close_incident(inc_id, vol_id, outcome, given):
    """given: blankets handed out there, more than one when the volunteer found others in the cold too.
    They come off what the volunteer carries, never below none."""
    inc = get("INC", inc_id)
    if not inc or inc.get("claimedBy") != vol_id:
        return None
    left = max(0, int((get("DEV", vol_id) or {}).get("blankets", 0)) - given)
    ok = transact([
        {"Update": {
            "Key": {"pk": f"INC#{inc_id}", "sk": "META"},
            "UpdateExpression": ("SET #s = :s, outcome = :o, blanketsGiven = :g, timeline = list_append(timeline, :e) "
                                 "REMOVE areaCell, callbackPhones"),
            "ConditionExpression": "claimedBy = :v AND #s <> :s",
            "ExpressionAttributeNames": {"#s": "status"},
            "ExpressionAttributeValues": {":s": "RESOLVED", ":o": outcome, ":v": vol_id, ":g": given,
                                          ":e": [event("RESOLVED", outcome=outcome, given=given)]}}},
        {"Update": {"Key": {"pk": f"DEV#{vol_id}", "sk": "META"},
                    "UpdateExpression": "SET blankets = :left REMOVE activeIncident",
                    "ConditionExpression": "activeIncident = :i",
                    "ExpressionAttributeValues": {":i": inc_id, ":left": left}}},
        {"Delete": {"Key": {"pk": f"AREA#{inc['areaCell']}", "sk": f"INC#{inc_id}"}}},
    ]) if inc.get("areaCell") else False
    return inc if ok else None


def open_blankets(ask, parent_id, vol_id, before):
    """A volunteer's call for more blankets, as a request of its own at the same spot. Once per job at a time:
    [before] is the call the job had when read, so two taps at once open one."""
    cell = geo.geohash(ask["lat"], ask["lng"], AREA_P)
    return transact([
        {"Put": {"Item": {"pk": f"AREA#{cell}", "sk": f"INC#{ask['id']}", "lat": ask["lat"], "lng": ask["lng"],
                          "accuracy": ask["accuracy"], "ttl": ttl(1), "createdAt": ask["createdAt"],
                          "summary": ask["summaryEn"], "blankets": True}}},
        {"Put": {"Item": {**ask, "pk": f"INC#{ask['id']}", "sk": "META", "areaCell": cell, "ttl": ttl()},
                 "ConditionExpression": "attribute_not_exists(pk)"}},
        {"Update": {"Key": {"pk": f"INC#{parent_id}", "sk": "META"},
                    "UpdateExpression": "SET moreBlanketsId = :b",
                    "ConditionExpression": "claimedBy = :v AND " + ("moreBlanketsId = :old" if before else "attribute_not_exists(moreBlanketsId)"),
                    "ExpressionAttributeValues": {":b": ask["id"], ":v": vol_id, **({":old": before} if before else {})}}},
    ])


def leave_area(inc):
    """Stop matching new reports to an incident nobody is working on."""
    if inc.get("areaCell"):
        table().delete_item(Key={"pk": f"AREA#{inc['areaCell']}", "sk": f"INC#{inc['id']}"})
        update("INC", inc["id"], "REMOVE areaCell")


# -------------------------------------------------------------- shelters ---

def hold_bed(inc, skip=()):
    """Hold one bed at the planned shelter, or the next best that has one."""
    ranked = shelters_near(inc["lat"], inc["lng"], exclude=skip)
    ranked.sort(key=lambda s: s["id"] != inc.get("planShelter"))
    for s in ranked:
        if update("SHELTER", s["id"], "SET beds = beds - :one", {":one": 1, ":z": 0},
                  cond="beds > :z"):
            update("INC", inc["id"], "SET shelterId = :s, shelterHeld = :t",
                   {":s": s["id"], ":t": True})
            return s
    return None


def release_bed(inc):
    if inc.get("shelterHeld"):
        update("SHELTER", inc["shelterId"], "SET beds = beds + :one", {":one": 1})


def set_beds(shelter_id, free):
    return update("SHELTER", shelter_id, "SET beds = :f, capacityAt = :t",
                  {":f": max(0, int(free)), ":t": now()})
