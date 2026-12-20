"""Volunteers and NGOs confirm an email address with a 6-digit code; reporters never do. People who joined
before Raat asked are asked too, a new phone brings back what the old one had, and everything can be deleted."""
from datetime import timedelta

import pytest
from boto3.dynamodb.conditions import Attr

from conftest import HERE
from raat import config, orgs, people, store

from test_ngo_signup import SIGNUP
from test_orgs import ngo

ASHA = "asha.k@gmail.com"


@pytest.fixture
def codes(monkeypatch):
    def switch(on=True):
        monkeypatch.setattr(config, "EMAIL_POOL", "pool" if on else "")
        monkeypatch.setattr(config, "EMAIL_POOL_HI", "pool-hi" if on else "")
    switch()
    return switch


def confirm(w, token, email=ASHA, **kw):
    s, b = w.call("POST", "/email", {"email": email}, token)
    assert s == 200, b
    s, b = w.call("POST", "/email/check", {"email": email, "code": w.cognito.sent[email.strip().lower()], **kw}, token)
    assert s == 200, b
    return b


def join(w, token, code="", name="Asha", phone="98765 43210"):
    return w.call("POST", "/volunteers", {"name": name, "inviteCode": code, "phone": phone, "blankets": 2}, token)


def go(w, token):
    return w.call("POST", "/duty", {"onDuty": True, "lat": HERE[0], "lng": HERE[1]}, token)


def me(w, token):
    return w.call("GET", "/me", None, token)[1]


# ------------------------------------------------------------- joining ---

def test_off_nothing_is_asked(w):
    t = w.phone()
    assert join(w, t)[1]["status"] == "volunteer" and go(w, t)[0] == 200
    assert me(w, t)["needsEmail"] is False
    assert w.call("POST", "/email", {"email": ASHA}, t)[0] == 404
    assert w.call("POST", "/email/check", {"email": ASHA, "code": "123456"}, t)[0] == 404


def test_a_volunteer_confirms_an_email_before_joining(w, codes):
    t = w.phone()
    assert join(w, t, phone="12")[1]["error"] == "bad_phone"  # what they typed is checked first
    assert join(w, t) == (403, {"error": "email_needed"})
    assert me(w, t)["role"] == "reporter"
    after = confirm(w, t)
    assert (after["role"], after["email"], after["needsEmail"]) == ("reporter", "a•••k@gmail.com", False)
    assert join(w, t)[1]["status"] == "volunteer" and go(w, t)[0] == 200


def test_reporting_never_needs_one(w, codes):
    t, rid = w.report()
    assert w.view(t, rid)["id"] == rid and me(w, t)["needsEmail"] is False


def test_the_address_itself_is_not_kept(w, codes):
    t = w.phone()
    confirm(w, t)
    join(w, t)
    assert w.cognito.users == {}
    assert ASHA not in str(store.table().scan()["Items"])


def test_wrong_old_and_used_codes(w, codes):
    t = w.phone()
    send = lambda **kw: w.call("POST", "/email/check", {"email": ASHA, **kw}, t)
    assert send(code="123456") == (400, {"error": "old_code"})  # none was sent
    w.call("POST", "/email", {"email": ASHA}, t)
    right = w.cognito.sent[ASHA]
    wrong = "111111" if right != "111111" else "222222"
    assert send(code=wrong) == (400, {"error": "bad_code"})
    assert send(code="12 34") == (400, {"error": "bad_code"})
    assert me(w, t)["email"] == ""
    assert send(code=f"{right[:3]} {right[3:]}")[0] == 200
    assert send(code=right)[1]["error"] == "old_code"


@pytest.mark.parametrize("bad", ["", "asha", "asha@", "asha@gmail", "a b@gmail.com", "a@b..com", "x" * 250 + "@gmail.com", None, 7])
def test_addresses_that_cannot_be(w, codes, bad):
    assert w.call("POST", "/email", {"email": bad}, w.phone()) == (400, {"error": "bad_email"})


def test_one_inbox_has_one_fingerprint():
    same = {people.fingerprint(e) for e in ("asha.k@gmail.com", "ashak@gmail.com", "asha.k+raat@googlemail.com")}
    assert len(same) == 1 and people.fingerprint("ashak@yahoo.com") not in same
    assert people.fingerprint("asha.k@yahoo.com") != people.fingerprint("ashak@yahoo.com")


# ---------------------------------------------------------- the mail ---

def test_the_mail_greets_them_by_name_in_their_language(w, codes):
    for body in ({"name": "Asha Kumari"}, {"name": "आशा कुमारी", "lang": "hi"}, {"name": "Dr. Ravi"}, {}, {"lang": "hi"}):
        w.call("POST", "/email", {"email": ASHA, **body}, w.phone())
    assert [m[:2] for m in w.cognito.mails] == [("pool", "Asha"), ("pool-hi", "आशा"), ("pool", "Ravi"), ("pool", "there"), ("pool-hi", "दोस्त")]


@pytest.mark.parametrize("name", ["www.evil.com", "http://evil.com", "<b>x</b>", "9876543210", "x" * 21, "-", "{####}", None, 7, ["a"]])
def test_a_name_cannot_carry_anything_but_a_name(name):
    assert people.first_name(name) == "there"


def test_two_people_of_one_name_each_get_their_code(w, codes):
    a, b = w.phone(), w.phone()
    w.call("POST", "/email", {"email": "a@example.org", "name": "Asha"}, a)
    w.call("POST", "/email", {"email": "b@example.org", "name": "Asha"}, b)
    for t, email in ((a, "a@example.org"), (b, "b@example.org")):
        assert w.call("POST", "/email/check", {"email": email, "code": w.cognito.sent[email]}, t)[0] == 200
    assert w.cognito.users == {}


def test_the_code_works_only_on_the_phone_that_asked(w, codes):
    w.call("POST", "/email", {"email": ASHA}, w.phone())
    assert w.call("POST", "/email/check", {"email": ASHA, "code": w.cognito.sent[ASHA]}, w.phone()) == (400, {"error": "old_code"})


# -------------------------------------------------------------- limits ---

def later(monkeypatch, seconds):
    real = store.now
    monkeypatch.setattr(store, "now", lambda: real() + seconds)


def test_going_back_to_the_same_address_sends_nothing_new(w, codes):
    t = w.phone()
    ask = lambda email, **kw: w.call("POST", "/email", {"email": email, **kw}, t)
    assert ask(ASHA) == (200, {"ok": True, "wait": 60})
    first = w.cognito.sent[ASHA]
    assert ask("other@example.org")[1]["wait"] == 60  # "Use another email"
    s, b = ask("Asha.K+raat@gmail.com")  # and back: the same inbox, however it is spelled
    assert s == 200 and 0 < b["wait"] <= 60
    assert len(w.cognito.mails) == 2 and w.cognito.sent[ASHA] == first
    assert w.call("POST", "/email/check", {"email": ASHA, "code": first}, t)[0] == 200


def test_send_it_again_waits_a_minute_then_replaces_the_code(w, codes, monkeypatch):
    t = w.phone()
    ask = lambda **kw: w.call("POST", "/email", {"email": ASHA, **kw}, t)[1]["wait"]
    ask()
    first = w.cognito.sent[ASHA]
    assert 0 < ask(again=True) <= 60 and len(w.cognito.mails) == 1  # too soon
    later(monkeypatch, 61)
    assert ask() == 0 and len(w.cognito.mails) == 1  # the first still stands, and another may be asked for
    assert ask(again=True) == 60 and len(w.cognito.mails) == 2
    if w.cognito.sent[ASHA] != first:
        assert w.call("POST", "/email/check", {"email": ASHA, "code": first}, t)[1]["error"] == "bad_code"
    assert w.call("POST", "/email/check", {"email": ASHA, "code": w.cognito.sent[ASHA]}, t)[0] == 200


def test_a_code_lasts_an_hour(w, codes, monkeypatch):
    t = w.phone()
    w.call("POST", "/email", {"email": ASHA}, t)
    later(monkeypatch, config.CODE_VALID_S + 1)
    assert w.call("POST", "/email/check", {"email": ASHA, "code": w.cognito.sent[ASHA]}, t)[1]["error"] == "old_code"
    assert w.call("POST", "/email", {"email": ASHA}, t)[1]["wait"] == 60 and len(w.cognito.mails) == 2


def test_a_mail_that_could_not_go_leaves_the_last_code_standing(w, codes, monkeypatch):
    t = w.phone()
    w.call("POST", "/email", {"email": ASHA}, t)
    later(monkeypatch, 61)
    w.cognito.daily_limit = True
    assert w.call("POST", "/email", {"email": ASHA, "again": True}, t) == (429, {"error": "no_codes_today"})
    assert w.call("POST", "/email/check", {"email": ASHA, "code": w.cognito.sent[ASHA]}, t)[0] == 200


def test_codes_are_limited_for_a_phone_an_address_and_the_service(w, codes, monkeypatch):
    t = w.phone()
    for i in range(config.CODES_EACH_PER_DAY):
        assert w.call("POST", "/email", {"email": f"p{i}@example.org"}, t)[0] == 200
    assert w.call("POST", "/email", {"email": "another@example.org"}, t) == (429, {"error": "too_many_codes"})
    for _ in range(config.CODES_EACH_PER_DAY):  # to one inbox, from many phones
        assert w.call("POST", "/email", {"email": ASHA}, w.phone())[0] == 200
    assert w.call("POST", "/email", {"email": "ashak+2@gmail.com"}, w.phone())[1]["error"] == "too_many_codes"
    monkeypatch.setattr(config, "CODES_PER_DAY", 10)
    assert w.call("POST", "/email", {"email": "late@example.org"}, w.phone()) == (429, {"error": "no_codes_today"})


def test_guessing_is_limited(w, codes):
    t = w.phone()
    w.call("POST", "/email", {"email": ASHA}, t)
    wrong = "111111" if w.cognito.sent[ASHA] != "111111" else "222222"
    said = [w.call("POST", "/email/check", {"email": ASHA, "code": wrong}, t)[1]["error"] for _ in range(config.CODE_TRIES_PER_DAY + 1)]
    assert said == ["bad_code"] * config.CODE_TRIES_PER_DAY + ["too_many_tries"]


def test_addresses_never_confirmed_are_forgotten_within_a_day(w, codes):
    w.call("POST", "/email", {"email": "typo@example.org", "name": "Asha"}, w.phone())
    w.call("POST", "/email", {"email": "typo2@example.org", "name": "Asha", "lang": "hi"}, w.phone())
    w.call("POST", "/email", {"email": "today@example.org", "name": "Ravi"}, w.phone())
    for name in (("pool", "Asha"), ("pool-hi", "Asha")):
        w.cognito.users[name]["made"] -= timedelta(days=2)
    confirm(w, w.phone())
    assert list(w.cognito.users) == [("pool", "Ravi")]


# ----------------------------------------------- those who joined before ---

def test_someone_who_joined_before_is_asked_before_their_next_night(w, codes):
    codes(False)
    t = w.phone()
    join(w, t)
    codes()
    assert me(w, t)["needsEmail"] is True and w.duty(t)["needsEmail"] is True
    assert go(w, t) == (403, {"error": "email_needed"})
    assert confirm(w, t)["role"] == "volunteer"
    assert go(w, t)[0] == 200 and w.duty(t)["needsEmail"] is False


def test_someone_already_out_finishes_the_night(w, codes):
    codes(False)
    t = w.volunteer("Ravi")
    codes()
    assert w.duty(t)["onDuty"] is True
    assert go(w, t)[0] == 200  # the app says where they are as they move
    dev = t.split(".")[0]
    store.update("DEV", dev, "SET lastSeen = :t", {":t": store.now() - config.DUTY_STALE_S - 5})
    assert w.duty(t)["onDuty"] is False  # back the next day
    assert go(w, t)[0] == 403


def test_a_job_is_never_interrupted(w, codes):
    codes(False)
    t = w.volunteer("Ravi")
    _, rid = w.report()
    offer = w.offered(t)
    codes()
    assert w.call("POST", f"/jobs/{offer['id']}/accept", {}, t)[0] == 200
    store.update("DEV", t.split(".")[0], "SET lastSeen = :t", {":t": store.now() - 9999})
    assert w.duty(t)["job"]["id"] == offer["id"]
    assert w.call("POST", f"/jobs/{offer['id']}/resolve", {"outcome": "BLANKET"}, t)[0] == 200


def test_when_amazon_will_send_no_more_today_those_who_joined_before_still_help(w, codes):
    codes(False)
    old, (_, coord, _) = w.phone(), ngo(w)
    join(w, old)
    codes()
    assert w.call("GET", "/org", None, coord) == (403, {"error": "email_needed"})
    w.cognito.daily_limit = True
    assert w.call("POST", "/email", {"email": ASHA}, old) == (429, {"error": "no_codes_today"})
    assert go(w, old)[0] == 200 and w.call("GET", "/org", None, coord)[0] == 200
    assert me(w, old)["needsEmail"] is True  # still asked, and needed again tomorrow
    assert join(w, w.phone()) == (403, {"error": "email_needed"})  # nobody new gets in without one


# ------------------------------------------------------------- new phone ---

def test_a_new_phone_gets_back_their_place_and_the_old_one_is_signed_out(w, codes):
    codes(False)
    org, coord, _ = ngo(w)
    codes()
    confirm(w, coord, "coord@example.org", **{"for": "ngo"})
    old, new = w.phone(), w.phone()
    confirm(w, old)
    join(w, old, org["joinCode"])
    w.call("POST", f"/org/members/{old.split('.')[0]}/approve", {}, coord)
    w.call("POST", "/profile", {"travel": "cycle"}, old)
    after = confirm(w, new, "ashak@gmail.com")  # the same inbox
    assert (after["role"], after["org"], after["name"], after["travel"]) == ("volunteer", "Goonj Dehradun", "Asha", "cycle")
    assert go(w, new)[0] == 200  # no second approval
    was = me(w, old)
    assert (was["role"], was["moved"], was["email"], was["needsEmail"]) == ("reporter", True, "", False)
    assert go(w, old)[0] == 403
    [only] = w.call("GET", "/org", None, coord)[1]["members"]
    assert (only["id"], only["phone"], only["status"]) == (new.split(".")[0], "9876543210", "approved")


def test_one_address_volunteers_from_one_phone(w, codes):
    codes(False)
    one, two = w.volunteer("Ravi"), w.volunteer("Ravi")
    codes()
    confirm(w, one)
    confirm(w, two)
    assert me(w, one)["role"] == "reporter" and me(w, two)["role"] == "volunteer"


def test_running_an_ngo_on_a_computer_and_volunteering_on_a_phone_with_one_address(w, codes):
    desk, hand = w.phone(), w.phone()
    confirm(w, desk, **{"for": "ngo"})
    assert w.call("POST", "/ngos", SIGNUP, desk)[0] == 200
    confirm(w, hand)
    assert join(w, hand)[1]["status"] == "volunteer" and go(w, hand)[0] == 200
    assert w.call("GET", "/org", None, desk)[0] == 200 and me(w, hand)["coordinates"] == ""


def test_an_ngos_dashboard_comes_back_on_a_new_computer(w, codes):
    desk, new = w.phone(), w.phone()
    assert w.call("POST", "/ngos", SIGNUP, desk) == (403, {"error": "email_needed"})
    confirm(w, desk, **{"for": "ngo"})
    w.call("POST", "/ngos", SIGNUP, desk)
    assert confirm(w, new, **{"for": "ngo"})["coordinates"] == "Sahara Trust"
    assert w.call("GET", "/org", None, new)[0] == 200 and w.call("GET", "/org", None, desk)[0] == 200


def test_a_coordinators_link_is_not_used_up_by_being_asked(w, codes):
    _, token = orgs.create("Goonj Dehradun")
    t = w.phone()
    assert w.call("POST", "/coordinators", {"token": token}, t) == (403, {"error": "email_needed"})
    confirm(w, t, **{"for": "ngo"})
    assert w.call("POST", "/coordinators", {"token": token}, t)[1]["name"] == "Goonj Dehradun"


# ------------------------------------------------------ taken out, or leaving ---

def test_someone_an_ngo_took_out_waits_to_be_let_in_again_wherever_they_join(w, codes):
    codes(False)
    org, coord, _ = ngo(w)
    raat, raat_coord, _ = ngo(w, "Raat")
    orgs.make_independent(raat["id"])
    codes()
    for t, email in ((coord, "c@example.org"), (raat_coord, "r@example.org")):
        confirm(w, t, email, **{"for": "ngo"})
    old = w.phone()
    confirm(w, old)
    join(w, old, org["joinCode"])
    w.call("POST", f"/org/members/{old.split('.')[0]}/remove", {}, coord)
    assert join(w, old)[1] == {"status": "pending", "org": "Raat"}  # not at once, as others are
    w.call("POST", "/me/delete", {}, old)
    new = w.phone()  # everything deleted, a new phone, the same inbox
    confirm(w, new, "asha.k+new@gmail.com")
    assert join(w, new)[1]["status"] == "pending"
    [waiting] = w.call("GET", "/org", None, raat_coord)[1]["members"]
    assert waiting["removedBefore"] is True
    after = w.call("POST", f"/org/members/{waiting['id']}/approve", {}, raat_coord)[1]["members"][0]
    assert after["status"] == "approved" and "removedBefore" not in after
    assert go(w, new)[0] == 200


def test_a_volunteer_deletes_everything_mid_job(fast, codes):
    w = fast
    codes(False)
    asha, ravi = w.volunteer("Asha", north_m=100), None
    codes()
    confirm(w, asha)
    reporter, rid = w.report()
    w.call("POST", f"/jobs/{w.offered(asha)['id']}/accept", {}, asha)
    s, b = w.call("POST", "/me/delete", {}, asha)
    assert s == 200 and (b["role"], b["name"], b["email"]) == ("reporter", "", "")
    dev = asha.split(".")[0]
    assert set(store.get("DEV", dev)) == {"pk", "sk", "secretHash", "role", "createdAt"}
    assert store.table().scan(FilterExpression=Attr("pk").begins_with("EMAIL#"))["Items"] == []
    w.wait(lambda: w.view(reporter, rid)["status"] != "CLAIMED", "the job to go to someone else")
    assert w.call("GET", "/duty", None, asha)[0] == 403


def test_an_ngos_only_coordinator_deletes_their_details(w, codes):
    codes(False)
    empty, full, vol = w.phone(), w.phone(), w.phone()
    w.call("POST", "/ngos", SIGNUP, empty)
    _, view = w.call("POST", "/ngos", {**SIGNUP, "name": "Full Trust"}, full)
    join(w, vol, view["joinCode"])
    for t in (empty, full):
        assert w.call("POST", "/me/delete", {}, t)[1]["coordinates"] == ""
        assert w.call("GET", "/org", None, t)[0] == 403
    assert "9811122333" not in str(store.table().scan()["Items"]) and "Meera" not in str(store.table().scan()["Items"])
    names = {o["name"] for o in store.table().scan(FilterExpression=Attr("joinCode").exists())["Items"]}
    assert names == {"Full Trust"}  # it has someone waiting; the empty one is gone
    assert me(w, vol)["org"] == "Full Trust"
