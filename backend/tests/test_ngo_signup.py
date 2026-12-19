"""An NGO signs itself up on the website and runs its dashboard at once. Until whoever runs Raat has
phoned and checked it, its shelters are not offered and its dashboard shows no reports."""
from conftest import HERE

from raat import orgs, store

from test_open_volunteering import raat_group

SIGNUP = {"name": "Sahara Trust", "contact": "Meera", "phone": "98111 22333", "city": "Dehradun"}


def sign_up(w, **change):
    me = w.phone()
    return me, *w.call("POST", "/ngos", {**SIGNUP, **change}, me)


def test_an_ngo_signs_up_and_runs_its_dashboard_at_once(w):
    me, s, view = sign_up(w)
    assert s == 200 and view["name"] == "Sahara Trust" and view["checked"] is False and len(view["joinCode"]) > 4
    assert w.call("GET", "/me", None, me)[1]["coordinates"] == "Sahara Trust"
    # Its join code works: people join and its coordinator approves them.
    vol = w.phone()
    s, b = w.call("POST", "/volunteers", {"name": "Asha", "inviteCode": view["joinCode"], "phone": "98765 43210"}, vol)
    assert b == {"status": "pending", "org": "Sahara Trust"}


def test_until_checked_its_shelters_are_not_offered_and_reports_are_hidden(w):
    _, raat = raat_group(w)
    me, _, view = sign_up(w)
    w.call("POST", "/org/shelters", {"name": "Night shelter", "lat": HERE[0] + .01, "lng": HERE[1], "beds": 6}, me)
    ravi = w.volunteer("Ravi")
    w.report()
    w.offered(ravi)  # the report has been read and is being dispatched
    assert store.shelters_near(*HERE) == []
    assert w.call("GET", "/org", None, me)[1]["reports"] == []
    # Whoever runs Raat sees it waiting, with a number to call, and checks it.
    [waiting] = w.call("GET", "/org", None, raat)[1]["toCheck"]
    assert (waiting["name"], waiting["contact"], waiting["phone"], waiting["city"]) == ("Sahara Trust", "Meera", "9811122333", "Dehradun")
    assert w.call("POST", f"/org/ngos/{waiting['id']}/check", {}, raat)[1]["toCheck"] == []
    assert [s["name"] for s in store.shelters_near(*HERE)] == ["Night shelter"]
    after = w.call("GET", "/org", None, me)[1]
    assert after["checked"] is True and len(after["reports"]) == 1


def test_only_whoever_runs_raat_can_check(w):
    raat_group(w)
    me, _, view = sign_up(w)
    other, _, _ = sign_up(w, name="Other Trust")
    assert w.call("POST", f"/org/ngos/{view['id']}/check", {}, other)[0] == 404
    assert w.call("POST", f"/org/ngos/{view['id']}/check", {}, me)[0] == 404
    assert orgs.get(view["id"])["unchecked"]


def test_ngos_added_by_whoever_runs_raat_need_no_check(w):
    from test_orgs import ngo
    _, coord, _ = ngo(w)
    assert w.call("GET", "/org", None, coord)[1]["checked"] is True


def test_sign_up_needs_a_name_a_person_and_a_phone_and_is_limited(w):
    assert sign_up(w, name="X")[2] == {"error": "bad_name"}
    assert sign_up(w, contact="")[2] == {"error": "bad_name"}
    assert sign_up(w, phone="12")[2] == {"error": "bad_phone"}
    me, s, _ = sign_up(w)
    assert w.call("POST", "/ngos", {**SIGNUP, "name": "Second"}, me)[1] == {"error": "already_coordinator"}
