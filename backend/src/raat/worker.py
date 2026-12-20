"""Step Functions tasks. Each op takes the state and returns the next state.

Deliberately free of heavy imports so it stays small and cheap. Only the
triage step runs in the separate agent function.
"""
import json
import logging

import boto3

from . import config, geo, routes, rules, spend, store

log = logging.getLogger()
log.setLevel(logging.INFO)


# ------------------------------------------------------------ transcript ---

def transcribe_start(state):
    rep = store.get("REP", state["reportId"])
    if rep.get("text") or not rep.get("audioKey"):
        return {**state, "ready": True}
    if not spend.allowed():
        log.warning("AI budget reached: sending the recording to the volunteer instead")
        return {**state, "ready": True}
    try:
        boto3.client("transcribe").start_transcription_job(
            TranscriptionJobName=f"raat-{rep['id']}", IdentifyLanguage=True,
            LanguageOptions=["hi-IN", "en-IN"],
            Media={"MediaFileUri": f"s3://{config.BUCKET}/{rep['audioKey']}"},
            OutputBucketName=config.BUCKET, OutputKey=f"transcripts/{rep['id']}.json")
        spend.add("transcribe", spend.TRANSCRIBE_SECOND * float(rep.get("audioSeconds", 30)))
    except Exception as e:
        # A retried step finds its own job already there; that is fine.
        if "ConflictException" not in type(e).__name__:
            log.exception("could not start transcription")
            return {**state, "ready": True}
    return {**state, "ready": False, "polls": 0}


def transcribe_poll(state):
    name = f"raat-{state['reportId']}"
    client = boto3.client("transcribe")
    job = client.get_transcription_job(TranscriptionJobName=name)["TranscriptionJob"]
    status, polls = job["TranscriptionJobStatus"], state["polls"] + 1
    if status == "COMPLETED":
        body = boto3.client("s3").get_object(
            Bucket=config.BUCKET, Key=f"transcripts/{state['reportId']}.json")["Body"].read()
        text = json.loads(body)["results"]["transcripts"][0]["transcript"]
        store.update("REP", state["reportId"], "SET #t = :t",
                     {":t": text[:config.MAX_TEXT_CHARS]}, {"#t": "text"})
        client.delete_transcription_job(TranscriptionJobName=name)
    # It usually takes about 8 seconds. After 30, send help anyway: the volunteer can play the audio.
    return {**state, "polls": polls,
            "ready": status in ("COMPLETED", "FAILED") or polls >= 9}


# ---------------------------------------------------------------- triage ---

def make_incident(rep, plan, status):
    at = store.now()
    return {
        "id": rep["id"], "status": status, "createdAt": at, "reports": 1, "round": 0,
        # NGO dashboards find tonight's reports in their area through this.
        "gsi1pk": f"INCS#{geo.geohash(rep['lat'], rep['lng'], store.NEAR_P)}", "gsi1sk": f"{at:010d}",
        "lat": rep["lat"], "lng": rep["lng"], "accuracy": rep.get("accuracy", 0),
        "place": rep.get("place", ""), "audioKey": rep.get("audioKey", ""),
        "urgency": plan["urgency"], "people": plan.get("people") or 1,
        "peopleSaid": plan.get("people") is not None, "tags": plan.get("tags", []),
        "summaryEn": plan["summaryEn"], "summaryHi": plan["summaryHi"],
        "planVolunteers": plan.get("volunteers", []), "planShelter": plan.get("shelter", ""),
        "triagedBy": plan["by"], "emergencyReason": plan.get("emergencyReason", ""),
        "maybeDuplicateOf": plan.get("maybeDuplicateOf", ""),
        "timeline": [store.event("RECEIVED"),
                     store.event("EMERGENCY" if status == "EMERGENCY" else "LOOKING")],
    }


def commit_plan(state, rep, plan, revs):
    """Turn a plan into an incident. Shared by the agent and the rules."""
    emergency = bool(plan["emergency"])
    if plan.get("sameAs") and store.join_incident(plan["sameAs"], rep["id"], emergency):
        store.add_details(plan["sameAs"], plan.get("people"), plan.get("tags", []))
        share_number(rep["id"], plan["sameAs"])
        return {**state, "outcome": "MERGED", "incidentId": plan["sameAs"]}
    status = "EMERGENCY" if emergency else "DISPATCHING"
    store.open_incident(make_incident(rep, plan, status), rep["id"], revs)
    share_number(rep["id"], rep["id"])
    return {**state, "outcome": "EMERGENCY" if emergency else "NEW", "incidentId": rep["id"]}


def share_number(rep_id, inc_id):
    """A number the reporter gave before the report was linked. Read again: it may have come meanwhile."""
    number = (store.get("REP", rep_id) or {}).get("callbackPhone")
    if number:
        store.share_callback(inc_id, rep_id, number)


def already_triaged(state, rep):
    """A retried step must not open a second incident."""
    if not rep.get("incidentId"):
        return None
    outcome = ("MERGED" if rep.get("merged")
               else "EMERGENCY" if rep.get("emergency") else "NEW")
    return {**state, "outcome": outcome, "incidentId": rep["incidentId"]}


def rules_plan(rep, nearby):
    text = rules.tidy(rep.get("text", ""))
    flag = rules.red_flag(text)
    said = rules.details(text)
    # Without a model to compare descriptions, only merge the obvious: same
    # spot, within the hour.
    same = next((i["id"] for i in nearby if i["distanceM"] <= 30 and i["minutesAgo"] <= 60), None)
    return {"by": "rules", "emergency": bool(flag), "emergencyReason": flag or "",
            "urgency": "critical" if flag else rules.urgency(text), "sameAs": same,
            "people": said["people"], "tags": said["tags"],
            "summaryEn": text[:160] or "Voice report. Play the recording.",
            "summaryHi": text[:160] or "आवाज़ में सूचना मिली है। रिकॉर्डिंग सुनें।"}


def triage_rules(state):
    """Used when the agent step fails or the AI budget is spent."""
    rep = store.get("REP", state["reportId"])
    done = already_triaged(state, rep)
    if done:
        return done
    state = {k: v for k, v in state.items() if k != "error"}
    for _ in range(8):
        nearby, revs = store.area_snapshot(rep["lat"], rep["lng"], rep.get("accuracy", 0))
        try:
            return commit_plan(state, rep, rules_plan(rep, nearby), revs)
        except store.AreaChanged:
            continue
    raise RuntimeError("area too busy")


# ---------------------------------------------------------------- offers ---

def pick(state):
    """Reserve the next few volunteers, nearest first, to be asked together."""
    inc = store.get("INC", state["incidentId"])
    base = {"reportId": state.get("reportId", inc["id"]), "incidentId": inc["id"]}
    if inc.get("claimedBy"):  # a late tap won while we were between offers
        return {**base, "next": "CLAIMED"}
    rnd = int(inc.get("round", 0))
    declined = inc.get("declined") or set()
    # First pass: nobody is asked twice. Later passes retry those who missed it.
    skip = declined | ((inc.get("offered") or set()) if rnd == 0 else set())
    radius = config.SEARCH_RADIUS_KM[min(rnd, len(config.SEARCH_RADIUS_KM) - 1)]
    near = store.volunteers_near(inc["lat"], inc["lng"], radius, skip)
    # The agent's order first, if those people are still free.
    planned = [{**v, "etaMin": p["etaMin"]}
               for p in inc.get("planVolunteers", []) for v in near if v["id"] == p["id"]]
    wave = []

    def ask(people):
        for v in routes.close_enough(people):
            if len(wave) < config.WAVE_SIZE and store.reserve_volunteer(v["id"], inc["id"]):
                wave.append({"id": v["id"], "etaMin": int(v["etaMin"])})

    ask(planned)
    # Then the nearest, three at a time, since road times are paid for.
    rest = [v for v in near if v["id"] not in {p["id"] for p in planned}]
    for i in range(0, min(len(rest), 9), 3):
        if len(wave) < config.WAVE_SIZE:
            ask(routes.add_etas(inc["lat"], inc["lng"], rest[i:i + 3]))
    if wave:
        return {**base, "next": "OFFER", "wave": wave, "offerSeconds": config.OFFER_SECONDS[inc["urgency"]]}
    if rnd >= len(config.SEARCH_RADIUS_KM):
        return {**base, "next": "GIVE_UP"}
    store.update("INC", inc["id"],
                 "SET #r = :r, #s = :s, timeline = list_append(timeline, :e)",
                 {":r": rnd + 1, ":s": "DISPATCHING", ":e": [store.event("NOBODY_YET")]},
                 {"#r": "round", "#s": "status"})
    return {**base, "next": "WAIT", "waitSeconds": config.ROUND_WAIT_S}


def offer(state):
    """Publish the offer to the whole wave, along with the token that wakes this workflow."""
    wave, inc_id = state["wave"], state["incidentId"]
    ids = {v["id"] for v in wave}
    ok = store.update(
        "INC", inc_id,
        "SET #s = :s, asking = :set, offerEta = :eta, offerExpires = :x, taskToken = :tok, "
        "timeline = list_append(timeline, :e) ADD offered :set",
        {":s": "OFFERED", ":set": ids, ":eta": {v["id"]: int(v["etaMin"]) for v in wave},
         ":x": store.now() + int(state["offerSeconds"]), ":tok": state["token"],
         ":e": [store.event("OFFERED", n=len(ids))]},
        {"#s": "status"}, cond="attribute_not_exists(claimedBy)")
    if not ok:  # claimed in the gap by an earlier volunteer
        for v in ids:
            store.free_volunteer(v, inc_id)
        signal(state["token"], "accepted")


def expire(state):
    """Nobody answered in time. If a tap landed in the last instant, keep it."""
    inc = store.update(
        "INC", state["incidentId"],
        "SET #s = :s, timeline = list_append(timeline, :e) REMOVE asking, offerExpires, taskToken",
        {":s": "DISPATCHING", ":e": [store.event("NO_REPLY")]}, {"#s": "status"},
        cond="attribute_not_exists(claimedBy)")
    for v in state["wave"]:
        store.free_volunteer(v["id"], state["incidentId"])
    return {**state, "next": "PICK" if inc else "CLAIMED"}


def await_arrival(state):
    inc = store.update("INC", state["incidentId"], "SET taskToken = :t", {":t": state["token"]})
    # The volunteer may have finished or backed out before this step began.
    if inc["status"] == "RESOLVED":
        signal(state["token"], "resolved")
    elif not inc.get("claimedBy"):
        signal(state["token"], "released")


def arrival_timeout(state):
    """Accepted, then silence for 45 minutes: ask someone else."""
    inc = store.get("INC", state["incidentId"])
    if inc["status"] in ("RESOLVED", "ARRIVED"):
        return {**state, "next": "DONE"}
    if inc.get("claimedBy") and store.release_claim(inc["id"], inc["claimedBy"], "NO_SHOW"):
        store.release_bed(inc)
    return {**state, "next": "PICK"}


def give_up(state):
    inc = store.update("INC", state["incidentId"],
                       "SET #s = :s, timeline = list_append(timeline, :e)",
                       {":s": "UNFILLED", ":e": [store.event("UNFILLED")]}, {"#s": "status"},
                       cond="attribute_not_exists(claimedBy)")
    if inc:
        store.leave_area(inc)
    return {**state, "next": "DONE" if inc else "CLAIMED"}


def signal(token, action):
    """Wake the workflow. A token that has expired is handled by its timeout."""
    if not token:
        return
    client = boto3.client("stepfunctions")
    try:
        client.send_task_success(taskToken=token, output=json.dumps({"action": action}))
    except (client.exceptions.TaskTimedOut, client.exceptions.TaskDoesNotExist,
            client.exceptions.InvalidToken):
        log.info("token already finished, nothing to wake")


OPS = {f.__name__: f for f in (transcribe_start, transcribe_poll, triage_rules, pick, offer,
                               expire, await_arrival, arrival_timeout, give_up)}


def handler(evt, _ctx=None):
    log.info(json.dumps({"op": evt["op"], "incident": evt["state"].get("incidentId"),
                         "report": evt["state"].get("reportId")}))
    state = dict(evt["state"])
    if "token" in evt:
        state["token"] = evt["token"]
    return OPS[evt["op"]](state)
