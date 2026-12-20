"""An NGO signs itself up on the website and runs its dashboard at once. Its beds are offered straight away;
it sees reports as volunteers do before they say yes, roughly where."""
import json

from conftest import HERE

from raat import geo, store

from test_open_volunteering import raat_group

SIGNUP = {"name": "Sahara Trust", "contact": "Meera", "phone": "98111 22333", "city": "Dehradun"}


def sign_up(w, **change):
    me = w.phone()
    return me, *w.call("POST", "/ngos", {**SIGNUP, **change}, me)


def test_an_ngo_signs_up_and_runs_its_dashboard_at_once(w):
    me, s, view = sign_up(w)
    assert s == 200 and view["name"] == "Sahara Trust" and len(view["joinCode"]) > 4
    assert w.call("GET", "/me", None, me)[1]["coordinates"] == "Sahara Trust"
    # Its join code works: people join and its coordinator approves them.
    vol = w.phone()
    s, b = w.call("POST", "/volunteers", {"name": "Asha", "inviteCode": view["joinCode"], "phone": "98765 43210"}, vol)
    assert b == {"status": "pending", "org": "Sahara Trust"}


def test_its_beds_are_offered_at_once(w):
    me, _, _ = sign_up(w)
    s, view = w.call("POST", "/org/shelters", {"name": "Night shelter", "lat": HERE[0] + .01, "lng": HERE[1], "beds": 6}, me)
    assert s == 200 and view["shelters"][0]["beds"] == 6
    assert [s["name"] for s in store.shelters_near(*HERE)] == ["Night shelter"]


def test_it_sees_reports_at_once_but_only_roughly_where(w):
    """Anyone can sign an NGO up, so it sees no more than a volunteer does before saying yes."""
    raat_group(w)
    me, _, view = sign_up(w)
    w.call("POST", "/org/shelters", {"name": "Night shelter", "lat": HERE[0] + .01, "lng": HERE[1], "beds": 6}, me)
    ravi = w.volunteer("Ravi")
    w.report()
    w.offered(ravi)  # the report has been read and is being dispatched
    [r] = w.call("GET", "/org", None, me)[1]["reports"]
    assert r["radiusM"] == 450 and (r["lat"], r["lng"]) != HERE
    assert geo.haversine_m(r["lat"], r["lng"], *HERE) < 450  # the circle holds the spot
    assert str(HERE[0]) not in json.dumps(r) and str(HERE[1]) not in json.dumps(r)


def test_it_sees_the_exact_spot_once_one_of_its_own_goes(w):
    me, _, view = sign_up(w)
    asha = w.phone()
    w.call("POST", "/volunteers", {"name": "Asha", "inviteCode": view["joinCode"], "phone": "98765 43210"}, asha)
    w.call("POST", f"/org/members/{asha.split('.')[0]}/approve", {}, me)
    w.call("POST", "/duty", {"onDuty": True, "lat": HERE[0] + .004, "lng": HERE[1], "blankets": 2}, asha)
    w.report()
    offer = w.offered(asha)
    assert "radiusM" in w.call("GET", "/org", None, me)[1]["reports"][0]
    w.call("POST", f"/jobs/{offer['id']}/accept", {}, asha)
    [r] = w.call("GET", "/org", None, me)[1]["reports"]
    assert (r["lat"], r["lng"]) == HERE and "radiusM" not in r


def test_ngos_added_by_whoever_runs_raat_see_the_exact_spot(w):
    from test_orgs import ngo
    _, coord, _ = ngo(w)
    w.call("POST", "/org/shelters", {"name": "Night shelter", "lat": HERE[0] + .01, "lng": HERE[1], "beds": 6}, coord)
    ravi = w.volunteer("Ravi")
    w.report()
    w.offered(ravi)
    [r] = w.call("GET", "/org", None, coord)[1]["reports"]
    assert (r["lat"], r["lng"]) == HERE and "radiusM" not in r


def test_sign_up_needs_a_name_a_person_and_a_phone_and_is_limited(w):
    assert sign_up(w, name="X")[2] == {"error": "bad_name"}
    assert sign_up(w, contact="")[2] == {"error": "bad_name"}
    assert sign_up(w, phone="12")[2] == {"error": "bad_phone"}
    me, s, _ = sign_up(w)
    assert w.call("POST", "/ngos", {**SIGNUP, "name": "Second"}, me)[1] == {"error": "already_coordinator"}
