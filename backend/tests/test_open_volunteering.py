"""Anyone may volunteer: without an NGO's code they wait until whoever runs Raat approves them. And a reporter may
leave a number for the volunteer who goes, seen by that volunteer only, and gone once it is resolved."""
from raat import orgs

from test_orgs import join, ngo


def raat_group(w):
    org, coord, _ = ngo(w, "Raat")
    orgs.make_independent(org["id"])
    return org, coord


def test_without_a_code_they_wait_for_raat(w):
    _, raat = raat_group(w)
    vol, s, b = join(w, "")
    assert (s, b) == (200, {"status": "pending", "org": "Raat"})
    assert w.call("GET", "/duty", None, vol)[0] == 403  # nothing until approved
    [asha] = w.call("GET", "/org", None, raat)[1]["members"]
    assert (asha["name"], asha["status"], asha["phone"]) == ("Asha", "pending", "9876543210")
    assert w.call("POST", f"/org/members/{asha['id']}/approve", {}, raat)[0] == 200
    assert w.call("GET", "/me", None, vol)[1]["role"] == "volunteer"


def test_without_a_code_a_phone_number_is_needed(w):
    raat_group(w)
    assert join(w, "", phone="")[1:] == (400, {"error": "bad_phone"})


def test_without_a_code_and_no_raat_group_it_is_refused(w):
    assert join(w, "")[1:] == (403, {"error": "bad_invite"})


def test_an_ngo_code_still_goes_to_that_ngo(w):
    raat_group(w)
    org, coord, _ = ngo(w)
    _, s, b = join(w, org["joinCode"])
    assert b == {"status": "pending", "org": "Goonj Dehradun"}


def test_the_volunteer_on_the_job_can_call_the_reporter(fast):
    w = fast
    vol, other = w.volunteer("Ravi"), w.volunteer("Meena", north_m=800)
    reporter, rid = w.report()
    assert w.call("POST", f"/reports/{rid}/phone", {"phone": "12"}, reporter)[1]["error"] == "bad_phone"
    assert w.call("POST", f"/reports/{rid}/phone", {"phone": "+91 98111 22333"}, w.phone())[0] == 404  # not theirs
    assert w.call("POST", f"/reports/{rid}/phone", {"phone": "+91 98111 22333"}, reporter)[1]["callbackPhone"] == "919811122333"
    offer = w.offered(vol)
    assert "callbackPhones" not in offer  # not before they say yes
    job = w.call("POST", f"/jobs/{offer['id']}/accept", {}, vol)[1]["job"]
    assert job["callbackPhones"] == ["919811122333"]
    assert w.duty(other)["job"] is None
    assert w.call("POST", f"/jobs/{rid}/resolve", {"outcome": "BLANKET"}, vol)[0] == 200
    assert w.view(reporter, rid)["callbackPhone"] == ""  # gone once it is resolved
    from raat import store
    assert "callbackPhones" not in store.get("INC", rid)


def test_a_number_given_later_reaches_the_volunteer_and_can_be_taken_back(fast):
    w = fast
    vol = w.volunteer("Ravi")
    reporter, rid = w.report()
    offer = w.offered(vol)
    w.call("POST", f"/jobs/{offer['id']}/accept", {}, vol)
    w.call("POST", f"/reports/{rid}/phone", {"phone": "98111 22333"}, reporter)
    assert w.duty(vol)["job"]["callbackPhones"] == ["9811122333"]
    w.call("POST", f"/reports/{rid}/phone", {"phone": ""}, reporter)
    assert w.duty(vol)["job"]["callbackPhones"] == []
