"""Blankets given out, and a volunteer short of them calling for more."""
from conftest import HERE

from raat import api, store


def on_the_spot(w, name="Imran", blankets=2):
    vol = w.volunteer(name, 300, blankets)
    # Report ids are as long as ids get, as the apps' are.
    me, rid = w.report("Two men asleep under the flyover, shivering", rid="58945ba0-e213-4d9b-a153-3f568360283d")
    offer = w.offered(vol)
    assert w.call("POST", f"/jobs/{offer['id']}/accept", {}, vol)[0] == 200
    assert w.call("POST", f"/jobs/{rid}/arrived", {}, vol)[0] == 200
    return vol, me, rid


def test_blankets_given_are_counted(w):
    vol, me, rid = on_the_spot(w, blankets=3)
    # Found two more people there: four blankets given, though only three were carried.
    assert w.call("POST", f"/jobs/{rid}/resolve", {"outcome": "BLANKET", "given": 4}, vol)[0] == 200
    assert w.duty(vol)["blankets"] == 0  # never below none
    seen = w.view(me, rid)
    assert seen["blanketsGiven"] == 4 and seen["timeline"][-1]["given"] == 4
    assert api.report_card(store.get("INC", rid), {})["blanketsGiven"] == 4


def test_one_blanket_by_default(w):
    vol, me, rid = on_the_spot(w, blankets=2)
    w.call("POST", f"/jobs/{rid}/resolve", {"outcome": "SHELTER"}, vol)
    assert w.duty(vol)["blankets"] == 1 and w.view(me, rid)["blanketsGiven"] == 1


def test_nothing_given_when_they_were_not_found(w):
    vol, me, rid = on_the_spot(w, blankets=2)
    w.call("POST", f"/jobs/{rid}/resolve", {"outcome": "NOT_FOUND"}, vol)
    assert w.duty(vol)["blankets"] == 2 and w.view(me, rid)["blanketsGiven"] == 0


def test_short_of_blankets_asks_volunteers_nearby(w):
    vol, me, rid = on_the_spot(w, blankets=1)
    empty = w.volunteer("Ravi", 500, 0)  # carries none, so is not asked
    helper = w.volunteer("Asha", 700, 5)
    s, b = w.call("POST", f"/jobs/{rid}/more-blankets", {"count": 3}, vol)
    assert s == 200 and b["job"]["moreBlankets"]["count"] == 3
    ask_id = store.get("INC", rid)["moreBlanketsId"]
    # A second tap does not open a second call.
    assert w.call("POST", f"/jobs/{rid}/more-blankets", {"count": 3}, vol)[1]["job"]["moreBlankets"]
    assert store.get("INC", rid)["moreBlanketsId"] == ask_id
    offer = w.offered(helper)
    assert offer["id"] == ask_id and "needs 3 more blankets" in offer["summaryEn"] and offer["bring"] == 3
    assert len(ask_id) <= 40 and api.ID.match(ask_id)
    assert w.duty(empty)["offer"] is None
    assert w.call("POST", f"/jobs/{ask_id}/accept", {}, helper)[0] == 200
    job = w.duty(helper)["job"]
    assert job["bring"] == 3 and job["chat"] is None and job["shelter"] is None
    # The volunteer who called sees who is bringing them.
    more = w.duty(vol)["job"]["moreBlankets"]
    assert (more["status"], more["volunteerName"]) == ("CLAIMED", "Asha")
    # NGO dashboards see it as a call for blankets.
    assert api.report_card(store.get("INC", ask_id), {})["blanketsNeeded"] == 3
    w.call("POST", f"/jobs/{ask_id}/arrived", {}, helper)
    w.call("POST", f"/jobs/{ask_id}/resolve", {"outcome": "BLANKET", "given": 3}, helper)
    assert w.duty(helper)["blankets"] == 2
    assert w.duty(vol)["job"]["moreBlankets"]["status"] == "RESOLVED"


def test_a_new_report_there_is_not_merged_into_a_call_for_blankets(w):
    vol, _, rid = on_the_spot(w, blankets=1)
    w.call("POST", f"/jobs/{rid}/more-blankets", {"count": 2}, vol)
    ask_id = store.get("INC", rid)["moreBlanketsId"]
    nearby, _ = store.area_snapshot(*HERE)
    assert ask_id not in {i["id"] for i in nearby}


def test_only_the_volunteer_on_the_job_can_call(w):
    vol, _, rid = on_the_spot(w)
    other = w.volunteer("Meena", 900, 2)
    assert w.call("POST", f"/jobs/{rid}/more-blankets", {"count": 2}, other)[0] == 409
