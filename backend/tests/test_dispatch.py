import threading
import time

from conftest import HERE

import seed
from raat import config, spend, store


def codes(view):
    return [e["code"] for e in view["timeline"]]


def together(*fns):
    """Run everything at the same instant and collect the results."""
    gate, out = threading.Barrier(len(fns)), [None] * len(fns)

    def go(i):
        gate.wait()
        out[i] = fns[i]()
    ts = [threading.Thread(target=go, args=(i,)) for i in range(len(fns))]
    [t.start() for t in ts]
    [t.join() for t in ts]
    return out


def test_demo_story(make):
    """One phone reports, the first volunteer ignores it, the second accepts,
    and the reporter sees it resolved."""
    w = make(speed=0.02)
    seed.seed(*HERE)
    first, second = w.volunteer("Asha", 300), w.volunteer("Imran", 900)
    me, rid = w.report()
    w.offered(first)
    offer = w.offered(second)  # asked together; Asha never answers
    s, b = w.call("POST", f"/jobs/{offer['id']}/accept", {}, second)
    assert s == 200 and b["job"]["shelter"]["id"] == "demo-verified"
    v = w.view(me, rid)
    assert (v["status"], v["volunteerName"]) == ("CLAIMED", "Imran")
    # Asha never answered, so she is not told someone else went: the request just goes.
    told = w.duty(first)
    assert told["offer"] is None and "notice" not in told
    # Had she tapped "I'll go" now, she would hear it was taken.
    assert w.call("POST", f"/jobs/{offer['id']}/accept", {}, first)[1]["error"] == "taken"
    w.call("POST", f"/jobs/{rid}/arrived", {}, second)
    assert w.view(me, rid)["status"] == "ARRIVED"
    w.call("POST", f"/jobs/{rid}/resolve", {"outcome": "SHELTER", "bedsLeft": 7}, second)
    v = w.view(me, rid)
    assert v["status"] == "RESOLVED" and v["pollAfter"] == 0
    # The reporter hears where things stand, never how many were asked.
    assert codes(v) == ["RECEIVED", "OFFERED", "ACCEPTED", "ARRIVED", "RESOLVED"]
    assert "n" not in v["timeline"][1] and "asked" not in v and "wave" not in v
    assert [e.get("n") for e in store.get("INC", rid)["timeline"] if e["code"] == "OFFERED"] == [2]
    assert store.get("SHELTER", "demo-verified")["beds"] == 7
    assert w.duty(second)["blankets"] == 2 and w.duty(second)["job"] is None
    w.wait(lambda: w.sfn.runs[rid]["status"] == "SUCCEEDED", "workflow to finish")


def test_voice_report_is_transcribed(fast):
    me, rid = fast.phone(), "voice-report-1"
    import base64
    s, _ = fast.call("POST", "/reports", {"id": rid, "audio": base64.b64encode(b"\0\0\0 ftypM4A ".ljust(4000, b"x")).decode(),
                                          "audioSeconds": 12, "lat": HERE[0], "lng": HERE[1]}, me)
    assert s == 200
    v = fast.wait(lambda: (x := fast.view(me, rid)).get("urgency") and x, "triage")
    assert "बुज़ुर्ग" in v["heard"] and v["urgency"] == "high"
    assert abs(spend.total_usd() - 12 * 100 / 1e6) < 1e-9


# ------------------------------------------- two reports, one person ---

def test_simultaneous_reports_become_one_incident(w):
    """Twelve people report the same man at the same moment, from a few metres
    apart, including across a geohash cell edge."""
    phones = [w.phone() for _ in range(12)]
    made = together(*[lambda i=i, p=p: w.report(token=p, at=(HERE[0] + i * 1e-5, HERE[1]))
                      for i, p in enumerate(phones)])
    views = [w.wait(lambda p=p, r=r: (v := w.view(p, r)).get("urgency") and v, "triage")
             for p, r in made]
    incidents = {store.get("REP", r)["incidentId"] for _, r in made}
    assert len(incidents) == 1
    assert sum(not v["merged"] for v in views) == 1
    assert store.get("INC", incidents.pop())["reports"] == 12


def test_volunteer_sees_what_was_said(w):
    vol = w.volunteer("Asha")
    me, rid = w.report("Mm, they are on my location, um, total one. yes, they are awake, uh, "
                       "but they are shivering.")
    offer = w.offered(vol)
    assert (offer["people"], offer["peopleSaid"], offer["tags"]) == (1, True, ["awake", "shivering"])
    assert offer["summaryEn"].startswith("They are on my location, total one. Yes,")
    assert w.view(me, rid)["tags"] == ["awake", "shivering"]
    _, b = w.call("POST", f"/jobs/{offer['id']}/accept", {}, vol)
    assert b["job"]["tags"] == ["awake", "shivering"]


def test_a_second_report_adds_what_the_first_left_out(w):
    _, rid = w.report("someone is sleeping by the gate")
    w.wait(lambda: store.get("INC", rid), "the incident")
    assert (store.get("INC", rid)["tags"], store.get("INC", rid)["peopleSaid"]) == (["asleep"], True)
    _, rid2 = w.report("two people here, no blanket, one of them is shivering")
    w.wait(lambda: (store.get("REP", rid2) or {}).get("incidentId"), "the merge")
    inc = store.get("INC", rid)
    assert inc["tags"] == ["asleep", "shivering", "no_blanket"] and inc["people"] == 2


def test_people_far_apart_stay_separate(w):
    a, b = w.report(), w.report(at=(HERE[0] + 0.002, HERE[1]))  # about 220 m
    for p, r in (a, b):
        w.wait(lambda: w.view(p, r).get("urgency"), "triage")
    assert store.get("REP", a[1])["incidentId"] != store.get("REP", b[1])["incidentId"]


def test_merged_report_can_still_be_an_emergency(w):
    vol = w.volunteer("Asha")
    w.report()
    w.offered(vol)
    p2, r2 = w.report("he is not responding now")
    v = w.wait(lambda: (x := w.view(p2, r2))["merged"] and x, "merge")
    assert v["emergency"] and v["urgency"] == "critical"


def test_closed_incident_does_not_swallow_a_new_report(w):
    vol = w.volunteer("Asha")
    _, r1 = w.report()
    w.offered(vol)
    w.call("POST", f"/jobs/{r1}/accept", {}, vol)
    w.call("POST", f"/jobs/{r1}/resolve", {"outcome": "BLANKET"}, vol)
    p2, r2 = w.report()
    assert not w.wait(lambda: (x := w.view(p2, r2)).get("urgency") and x, "triage")["merged"]


# ------------------------------------------- two volunteers, one job ---

def test_late_tap_races_the_next_volunteer(make):
    """Asked together, both tap at the same instant. Exactly one wins."""
    for _ in range(15):
        w = make(speed=0.005)
        a, b = w.volunteer("Asha", 300), w.volunteer("Imran", 900)
        me, rid = w.report()
        w.offered(a)
        w.offered(b)
        res = together(lambda: w.call("POST", f"/jobs/{rid}/accept", {}, a),
                       lambda: w.call("POST", f"/jobs/{rid}/accept", {}, b))
        assert sorted(s for s, _ in res) == [200, 409], res
        winner = (a, b)[res[0][0] != 200]
        loser = (b, a)[res[0][0] != 200]
        assert w.duty(winner)["job"]["id"] == rid
        assert w.duty(loser)["job"] is None and w.duty(loser)["offer"] is None
        assert codes(w.view(me, rid)).count("ACCEPTED") == 1
        w.call("POST", f"/jobs/{rid}/resolve", {"outcome": "BLANKET"}, winner)
        w.wait(lambda: w.sfn.runs[rid]["status"] == "SUCCEEDED", "workflow to finish")
        w.close()


def test_accept_twice_is_harmless(w):
    vol = w.volunteer("Asha")
    _, rid = w.report()
    w.offered(vol)
    assert w.call("POST", f"/jobs/{rid}/accept", {}, vol)[0] == 200
    assert w.call("POST", f"/jobs/{rid}/accept", {}, vol)[0] == 200


def test_stranger_cannot_claim(w):
    vol, other = w.volunteer("Asha", 300), w.volunteer("Imran", 6000)  # beyond the first search
    _, rid = w.report()
    w.offered(vol)
    assert w.call("POST", f"/jobs/{rid}/accept", {}, other)[0] == 409
    assert w.call("POST", f"/jobs/{rid}/accept", {}, w.phone())[0] == 403
    assert w.call("POST", f"/jobs/{rid}/resolve", {"outcome": "BLANKET"}, other)[0] == 409


def test_one_volunteer_is_never_offered_two_jobs(w):
    vol = w.volunteer("Asha")
    w.report()
    w.report(at=(HERE[0] + 0.003, HERE[1]))
    w.offered(vol)
    time.sleep(0.3)
    held = [i for i in store.table().scan()["Items"]
            if i["pk"].startswith("INC#") and i.get("asking")]
    assert len(held) == 1


def test_decline_and_release_move_on(w):
    a, b = w.volunteer("Asha", 300), w.volunteer("Imran", 900)
    me, rid = w.report()
    w.offered(a)
    w.call("POST", f"/jobs/{rid}/decline", {}, a)
    w.offered(b)
    w.call("POST", f"/jobs/{rid}/accept", {}, b)
    c = w.volunteer("Meena", 1500)
    w.call("POST", f"/jobs/{rid}/release", {}, b)
    w.offered(c)
    assert w.view(me, rid)["status"] == "OFFERED"


def test_nearest_three_are_asked_at_once(w):
    near = [w.volunteer(n, m) for n, m in (("Asha", 300), ("Imran", 600), ("Meena", 900))]
    far = w.volunteer("Ravi", 1200)
    me, rid = w.report()
    for v in near:
        w.offered(v)
    time.sleep(0.3)
    assert w.duty(far)["offer"] is None
    assert [e.get("n") for e in store.get("INC", rid)["timeline"] if e["code"] == "OFFERED"] == [3]
    # The reporter is told a volunteer is being found, not how many were asked.
    seen = w.view(me, rid)
    assert "wave" not in seen and "n" not in next(e for e in seen["timeline"] if e["code"] == "OFFERED")
    assert "askedTogether" not in w.duty(near[0])["offer"]
    # One no leaves the others asked; the next wave waits until all have said no.
    w.call("POST", f"/jobs/{rid}/decline", {}, near[0])
    assert w.duty(near[1])["offer"] and w.view(me, rid)["status"] == "OFFERED"
    assert w.duty(near[2])["offer"]
    w.call("POST", f"/jobs/{rid}/decline", {}, near[1])
    time.sleep(0.3)
    assert w.duty(far)["offer"] is None
    w.call("POST", f"/jobs/{rid}/decline", {}, near[2])
    w.offered(far)
    assert codes(store.get("INC", rid)).count("DECLINED") == 1
    assert "DECLINED" not in codes(w.view(me, rid)) and codes(w.view(me, rid)).count("OFFERED") == 1
    assert w.call("POST", f"/jobs/{rid}/accept", {}, far)[0] == 200
    assert w.view(me, rid)["etaMin"] >= 1  # the one who is going, not whoever was asked first
    assert w.view(me, rid)["triagedBy"] in ("agent", "rules")


def test_nobody_available_tells_the_reporter(fast):
    me, rid = fast.report()
    v = fast.wait(lambda: (x := fast.view(me, rid))["status"] == "UNFILLED" and x, "giving up")
    assert codes(store.get("INC", rid)).count("NOBODY_YET") == len(config.SEARCH_RADIUS_KM)
    assert "NOBODY_YET" not in codes(v) and v["status"] == "UNFILLED"


def test_no_show_is_replaced(make):
    w = make(speed=0.002)  # 45 minutes becomes about 5 seconds
    a = w.volunteer("Asha", 300)
    me, rid = w.report()
    w.offered(a)
    assert w.call("POST", f"/jobs/{rid}/accept", {}, a)[0] == 200
    b = w.volunteer("Imran", 900)
    w.wait(lambda: "NO_SHOW" in codes(w.view(me, rid)), "no-show", 15)
    w.offered(b)
    assert w.duty(a)["job"] is None


def test_volunteer_without_blanket_or_gone_quiet_is_skipped(w):
    w.volunteer("Empty", 100, blankets=0)
    quiet = w.volunteer("Quiet", 200)
    store.update("DEV", quiet.split(".")[0], "SET lastSeen = :t",
                 {":t": store.now() - config.DUTY_STALE_S - 1})
    ok = w.volunteer("Ready", 900)
    w.report()
    w.offered(ok)
    assert w.duty(quiet)["offer"] is None


# ------------------------------------------------ stale shelter beds ---

def test_fresh_count_beats_a_closer_stale_one(w):
    seed.seed(*HERE)
    near = store.shelters_near(*HERE)
    assert [s["id"] for s in near] == ["demo-verified", "demo-stale"]
    assert not near[1]["verified"]


def test_shelter_full_on_arrival(w):
    seed.seed(*HERE)
    vol = w.volunteer("Asha")
    _, rid = w.report()
    w.offered(vol)
    w.call("POST", f"/jobs/{rid}/accept", {}, vol)
    s, b = w.call("POST", f"/jobs/{rid}/shelter-full", {}, vol)
    assert s == 200 and b["job"]["shelter"]["id"] == "demo-stale"
    assert store.get("SHELTER", "demo-verified")["beds"] == 0


def test_last_bed_is_held_once(w):
    seed.seed(*HERE)
    store.set_beds("demo-verified", 1)
    store.set_beds("demo-stale", 0)
    incs = [{"id": f"fake{i}", "lat": store.num(HERE[0]), "lng": store.num(HERE[1])}
            for i in range(6)]
    got = together(*[lambda i=i: store.hold_bed(i) for i in incs])
    assert sum(g is not None for g in got) == 1
    assert store.get("SHELTER", "demo-verified")["beds"] == 0


def test_bed_is_returned_when_not_used(w):
    seed.seed(*HERE)
    vol = w.volunteer("Asha")
    _, rid = w.report()
    w.offered(vol)
    w.call("POST", f"/jobs/{rid}/accept", {}, vol)
    assert store.get("SHELTER", "demo-verified")["beds"] == 11
    w.call("POST", f"/jobs/{rid}/resolve", {"outcome": "BLANKET"}, vol)
    assert store.get("SHELTER", "demo-verified")["beds"] == 12


# ---------------------------------------------------------- emergency ---

def test_emergency_skips_the_queue(w):
    vol = w.volunteer("Asha")
    me, rid = w.report("आदमी बेहोश है, साँस नहीं ले रहा")
    v = w.wait(lambda: (x := w.view(me, rid))["status"] == "EMERGENCY" and x, "emergency")
    assert v["emergency"] and "OFFERED" not in codes(v)
    assert w.duty(vol)["offer"] is None
    for _ in range(2):  # a double tap starts one search, not two
        w.call("POST", f"/reports/{rid}/volunteer", {}, me)
    w.offered(vol)
    assert len(w.sfn.runs) == 2


# ------------------------------------------------- access, limits, cost ---

def test_access(w):
    me, rid = w.report()
    assert w.call("GET", f"/reports/{rid}", None, w.phone())[0] == 404
    assert w.call("GET", f"/reports/{rid}", None, "nope")[0] == 401
    assert w.call("GET", f"/reports/{rid}", None, me.split(".")[0] + ".wrong")[0] == 401
    assert w.call("GET", "/duty", None, me)[0] == 403
    assert w.call("POST", "/volunteers", {"name": "X", "inviteCode": "guess"}, me)[0] == 403


def test_offer_hides_exact_location_until_accepted(w):
    vol = w.volunteer("Asha")
    w.report()
    offer = w.offered(vol)
    assert "lat" not in offer and abs(offer["distanceM"] - 500) <= 1
    _, b = w.call("POST", f"/jobs/{offer['id']}/accept", {}, vol)
    assert abs(b["job"]["lat"] - HERE[0]) < 1e-6


def test_retry_does_not_report_twice(w):
    me, rid = w.report()
    body = {"id": rid, "text": "again", "lat": HERE[0], "lng": HERE[1]}
    assert w.call("POST", "/reports", body, me)[0] == 200
    assert len(w.sfn.runs) == 1
    assert w.call("POST", "/reports", body, w.phone())[0] == 409


def test_daily_limit_and_bad_input(w):
    me = w.phone()
    for i in range(config.REPORTS_PER_DEVICE_PER_DAY):
        w.report(token=me, at=(HERE[0] + i * 0.01, HERE[1]))
    body = {"id": "one-too-many", "text": "x", "lat": 1, "lng": 1}
    assert w.call("POST", "/reports", body, me)[0] == 429
    p = w.phone()
    for bad in ({}, {**body, "lat": 200}, {**body, "text": " "}, {**body, "id": "../x"},
                {**body, "lat": "NaN"}, {**body, "audio": "!!"}, []):
        assert w.call("POST", "/reports", bad, p)[0] == 400, bad


def test_service_wide_daily_cap(w, monkeypatch):
    monkeypatch.setattr(config, "REPORTS_PER_DAY", 2)
    w.report()
    w.report(at=(HERE[0] + 0.01, HERE[1]))
    s, b = w.call("POST", "/reports", {"id": "over-the-cap", "text": "x", "lat": 1, "lng": 1},
                  w.phone())
    assert (s, b["error"]) == (503, "busy")


def test_budget_spent_still_dispatches(fast):
    """Past the cap nothing paid is called, and help is still sent."""
    import base64
    fast.transcribe.start_transcription_job = None  # would raise if called
    spend.add("bedrock", config.AI_BUDGET_USD * 1e6)
    vol = fast.volunteer("Asha")
    me = fast.phone()
    fast.call("POST", "/reports", {"id": "over-budget-1", "lat": HERE[0], "lng": HERE[1],
                                   "audio": base64.b64encode(b"\0\0\0 ftypM4A ".ljust(4000, b"x")).decode()}, me)
    fast.wait(lambda: fast.duty(vol)["offer"], "an offer")
    _, b = fast.call("POST", "/jobs/over-budget-1/accept", {}, vol)
    assert b["job"]["audioUrl"]  # the volunteer listens to the recording instead
    assert spend.total_usd() == config.AI_BUDGET_USD
