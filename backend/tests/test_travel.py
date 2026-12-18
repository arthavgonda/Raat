"""How a volunteer gets around: asked when someone joins, filled in later by people who joined before, and used
to decide how far away they are asked and when they will arrive."""
from conftest import HERE, INVITE

from test_orgs import join, ngo


def test_joining_saves_how_they_travel(w):
    org, coord, _ = ngo(w)
    t = w.phone()
    s, b = w.call("POST", "/volunteers", {"name": "Asha", "inviteCode": org["joinCode"], "phone": "98765 43210",
                                          "blankets": 2, "travel": "cycle"}, t)
    assert (s, b["status"]) == (200, "pending")
    assert w.call("GET", "/me", None, t)[1]["travel"] == "cycle"
    [asha] = w.call("GET", "/org", None, coord)[1]["members"]
    assert asha["status"] == "pending"
    assert w.call("POST", f"/org/members/{asha['id']}/approve", {}, coord)[0] == 200
    assert w.call("GET", "/org", None, coord)[1]["members"][0]["travel"] == "cycle"  # the coordinator sees it too


def test_an_unknown_way_of_travelling_is_refused(w):
    s, b = w.call("POST", "/volunteers", {"name": "Asha", "inviteCode": INVITE, "travel": "helicopter"}, w.phone())
    assert (s, b["error"]) == (400, "bad_travel")


def test_people_who_joined_before_fill_it_in_later(w):
    org, _, _ = ngo(w)
    t, s, _ = join(w, org["joinCode"])  # an older app never sent it
    assert s == 200 and w.call("GET", "/me", None, t)[1]["travel"] == ""
    assert w.call("POST", "/profile", {"travel": "foot"}, t) == (200, {"travel": "foot"})
    assert w.call("GET", "/me", None, t)[1]["travel"] == "foot"
    assert w.call("POST", "/profile", {"travel": ""}, t)[1]["error"] == "bad_travel"
    assert w.call("POST", "/profile", {"travel": "foot"}, w.phone())[0] == 403  # only for people who joined


def test_walkers_are_not_asked_to_go_far_but_riders_are(fast):
    w = fast
    walker = w.volunteer("Walker", north_m=3000)
    rider = w.volunteer("Rider", north_m=3200)
    assert w.call("POST", "/profile", {"travel": "foot"}, walker)[0] == 200
    w.report()
    offer = w.offered(rider)
    assert offer and not w.duty(walker)["offer"]


def test_arrival_time_follows_how_they_travel(make):
    w = make(speed=1.0)
    walker = w.volunteer("Walker", north_m=1500)
    rider = w.volunteer("Rider", north_m=1500)
    assert w.call("POST", "/profile", {"travel": "foot"}, walker)[0] == 200
    w.report()  # both are asked at once, each told when they would get there
    assert w.offered(walker)["etaMin"] > 3 * w.offered(rider)["etaMin"]
