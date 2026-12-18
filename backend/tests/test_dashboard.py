"""The coordinator's dashboard: tonight's reports in the NGO's area, and a second try for the ones nobody took."""
from conftest import HERE

from test_orgs import join, ngo

FAR = (HERE[0] + .5, HERE[1])  # about 55 km north: another NGO's city


def shelter(w, coord, at=HERE, name="Night shelter"):
    s, view = w.call("POST", "/org/shelters", {"name": name, "lat": at[0], "lng": at[1], "beds": 4}, coord)
    assert s == 200, view
    return view


def approved(w, org, coord, name="Asha"):
    vol, _, _ = join(w, org["joinCode"], name)
    vid = next(m["id"] for m in w.call("GET", "/org", None, coord)[1]["members"] if m["name"] == name)
    assert w.call("POST", f"/org/members/{vid}/approve", {}, coord)[0] == 200
    return vol, vid


def test_reports_in_the_area_only_and_nothing_about_the_reporter(w):
    _, coord, _ = ngo(w)
    assert w.call("GET", "/org", None, coord)[1]["hasArea"] is False  # no shelters, nobody on duty yet
    shelter(w, coord)
    _, near = w.report("Total two, an old man and his wife. They are shivering")
    w.report("A man is sleeping by the bus stand", at=FAR)
    view = w.wait(lambda: (v := w.call("GET", "/org", None, coord)[1])["reports"] and v, "the report")
    assert view["hasArea"] is True and view["hours"] == 12
    [card] = view["reports"]
    assert card["id"] == near and card["people"] == 2 and "shivering" in card["tags"]
    assert card["timeline"][0]["code"] == "RECEIVED"
    assert not {"audioKey", "audioUrl", "reporters", "taskToken", "offered"} & card.keys()
    assert w.call("GET", "/org?hours=168", None, coord)[1]["hours"] == 168


def test_volunteer_shows_on_the_map_only_while_on_duty(w):
    org, coord, _ = ngo(w)
    vol, _ = approved(w, org, coord)
    w.call("POST", "/duty", {"onDuty": True, "lat": HERE[0], "lng": HERE[1]}, vol)
    [asha] = w.call("GET", "/org", None, coord)[1]["members"]
    assert asha["onDuty"] is True and (asha["lat"], asha["lng"]) == HERE and asha["blankets"] == 2
    w.call("POST", "/duty", {"onDuty": False}, vol)
    view = w.call("GET", "/org", None, coord)[1]
    assert view["members"][0]["onDuty"] is False and "lat" not in view["members"][0]
    assert view["hasArea"] is True  # where they last were on duty still counts as the NGO's area


def test_ask_again_after_nobody_went(fast):
    w = fast
    org, coord, _ = ngo(w)
    shelter(w, coord)
    me, rid = w.report()
    w.wait(lambda: w.view(me, rid)["status"] == "UNFILLED", "giving up")

    w.sfn.speed = 1.0  # from here on offers last long enough to accept
    vol, vid = approved(w, org, coord)
    w.call("POST", "/duty", {"onDuty": True, "lat": HERE[0] + .004, "lng": HERE[1]}, vol)
    other_org, other, _ = ngo(w, "Elsewhere")
    shelter(w, other, FAR)
    assert w.call("POST", f"/org/reports/{rid}/again", {}, other)[0] == 404  # not their area

    s, view = w.call("POST", f"/org/reports/{rid}/again", {}, coord)
    assert s == 200 and view["reports"][0]["status"] == "DISPATCHING"
    assert w.call("POST", f"/org/reports/{rid}/again", {}, coord)[1] == {"error": "not_unfilled"}
    offer = w.offered(vol)
    assert w.call("POST", f"/jobs/{offer['id']}/accept", {}, vol)[0] == 200
    card = w.call("GET", "/org", None, coord)[1]["reports"][0]
    assert (card["volunteerId"], card["volunteerName"], card["otherGroup"]) == (vid, "Asha", False)
    assert w.call("POST", f"/jobs/{offer['id']}/resolve", {"outcome": "BLANKET"}, vol)[0] == 200

    seen = w.view(me, rid)
    assert seen["status"] == "RESOLVED"
    assert {"code": "AGAIN", "name": "Goonj Dehradun"}.items() <= next(e for e in seen["timeline"] if e["code"] == "AGAIN").items()
    assert w.call("GET", "/org", None, other)[1]["reports"] == []
