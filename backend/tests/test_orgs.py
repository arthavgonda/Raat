"""NGOs: a coordinator link, a join code, and nobody sees a job until approved."""
from conftest import HERE

from raat import orgs, store


def ngo(w, name="Goonj Dehradun"):
    org, link = orgs.create(name)
    coord = w.phone()
    s, view = w.call("POST", "/coordinators", {"token": link}, coord)
    assert s == 200 and view["name"] == name
    return org, coord, link


def join(w, code, name="Asha", phone="98765 43210"):
    t = w.phone()
    s, b = w.call("POST", "/volunteers", {"name": name, "inviteCode": code, "phone": phone, "blankets": 2}, t)
    return t, s, b


def test_join_wait_approve_then_help(w):
    org, coord, _ = ngo(w)
    assert w.call("GET", f"/orgs/{org['joinCode']}", None, w.phone())[1] == {"name": "Goonj Dehradun"}
    vol, s, b = join(w, org["joinCode"].lower())
    assert (s, b) == (200, {"status": "pending", "org": "Goonj Dehradun"})
    assert w.call("GET", "/me", None, vol)[1]["role"] == "pending"
    assert w.call("GET", "/duty", None, vol)[0] == 403  # sees nothing while waiting

    view = w.call("GET", "/org", None, coord)[1]
    asha = view["members"][0]
    assert (asha["name"], asha["phone"], asha["status"]) == ("Asha", "9876543210", "pending")
    view = w.call("POST", f"/org/members/{asha['id']}/approve", {}, coord)[1]
    assert view["members"][0]["status"] == "approved"
    assert w.call("GET", "/me", None, vol)[1] == {"role": "volunteer", "name": "Asha", "travel": "",
                                                  "org": "Goonj Dehradun", "coordinates": "",
                                                  "needsEmail": False, "email": "", "moved": False}

    assert w.call("POST", "/duty", {"onDuty": True, "lat": HERE[0] + .004, "lng": HERE[1]}, vol)[0] == 200
    w.report()
    assert w.offered(vol)["tags"] == ["asleep"]


def test_coordinator_link_works_once(w):
    org, coord, link = ngo(w)
    assert w.call("POST", "/coordinators", {"token": link}, w.phone())[0] == 403
    assert w.call("POST", "/coordinators", {"token": org["id"] + ".guess"}, w.phone())[0] == 403
    second = orgs.coordinator_link(org["id"])
    other = w.phone()
    assert w.call("POST", "/coordinators", {"token": second}, other)[0] == 200
    assert w.call("GET", "/me", None, other)[1]["coordinates"] == "Goonj Dehradun"


def test_coordinators_only_reach_their_own_ngo(w):
    a, coord_a, _ = ngo(w, "A")
    b, coord_b, _ = ngo(w, "B")
    vol, _, _ = join(w, b["joinCode"])
    vol_id = w.call("GET", "/org", None, coord_b)[1]["members"][0]["id"]
    assert w.call("POST", f"/org/members/{vol_id}/approve", {}, coord_a)[0] == 404
    assert w.call("POST", f"/org/members/{vol_id}/remove", {}, coord_a)[0] == 404
    assert w.call("GET", "/org", None, vol)[0] == 403
    assert w.call("GET", "/org", None, w.phone())[0] == 403
    assert w.call("GET", "/me", None, vol)[1]["role"] == "pending"


def test_join_needs_a_phone_and_a_real_code(w):
    org, _, _ = ngo(w)
    assert join(w, org["joinCode"], phone="")[1:] == (400, {"error": "bad_phone"})
    assert join(w, org["joinCode"], phone="12")[1] == 400
    assert join(w, "ZZZZZZZZ")[1] == 403
    assert w.call("GET", "/orgs/ZZZZZZZZ", None, w.phone())[0] == 404


def test_removed_volunteer_is_off_duty_and_their_job_moves_on(w):
    org, coord, _ = ngo(w)
    vol, _, _ = join(w, org["joinCode"])
    vol_id = w.call("GET", "/org", None, coord)[1]["members"][0]["id"]
    w.call("POST", f"/org/members/{vol_id}/approve", {}, coord)
    w.call("POST", "/duty", {"onDuty": True, "lat": HERE[0] + .004, "lng": HERE[1]}, vol)
    _, rid = w.report()
    offer = w.offered(vol)
    assert w.call("POST", f"/jobs/{offer['id']}/accept", {}, vol)[0] == 200

    view = w.call("POST", f"/org/members/{vol_id}/remove", {}, coord)[1]
    assert view["members"] == []
    assert w.call("GET", "/duty", None, vol)[0] == 403
    dev = store.get("DEV", vol_id)
    assert dev["role"] == "reporter" and not dev["onDuty"] and "gsi1pk" not in dev
    inc = store.get("INC", rid)
    assert "claimedBy" not in inc and vol_id in inc["declined"]


def test_new_join_code_retires_the_old_one(w):
    org, coord, _ = ngo(w)
    view = w.call("POST", "/org/code", {}, coord)[1]
    assert view["joinCode"] != org["joinCode"]
    assert join(w, org["joinCode"])[1] == 403
    assert join(w, view["joinCode"])[1] == 200


def test_coordinators_keep_their_own_shelters(w):
    org, coord, _ = ngo(w)
    s, view = w.call("POST", "/org/shelters", {"name": "Rain basera, ISBT", "lat": HERE[0] + .01,
                                                "lng": HERE[1], "beds": 6}, coord)
    assert s == 200 and view["shelters"][0]["beds"] == 6
    sid = view["shelters"][0]["id"]
    assert store.shelters_near(*HERE)[0]["id"] == sid  # the dispatcher can use it

    view = w.call("POST", f"/org/shelters/{sid}/beds", {"beds": 2}, coord)[1]
    assert view["shelters"][0]["beds"] == 2 and view["shelters"][0]["ageMin"] == 0
    _, other, _ = ngo(w, "Other")
    assert w.call("POST", f"/org/shelters/{sid}/beds", {"beds": 9}, other)[0] == 404
    assert w.call("POST", "/org/shelters", {"name": "X", "lat": 1, "lng": 1, "phone": "12"}, coord)[0] == 400


def test_a_volunteer_does_not_lose_their_place_to_another_code(w):
    a, coord_a, _ = ngo(w, "A")
    b, _, _ = ngo(w, "B")
    vol, _, _ = join(w, a["joinCode"])
    vol_id = w.call("GET", "/org", None, coord_a)[1]["members"][0]["id"]
    w.call("POST", f"/org/members/{vol_id}/approve", {}, coord_a)
    s, b2 = w.call("POST", "/volunteers", {"name": "Asha", "inviteCode": b["joinCode"], "phone": "9876543210"}, vol)
    assert (s, b2) == (409, {"error": "already_volunteer"})
    assert w.call("GET", "/me", None, vol)[1]["role"] == "volunteer"


def test_coordinators_find_a_shelter_by_address(w, monkeypatch):
    from raat import routes
    seen = []
    monkeypatch.setattr(routes, "suggest_places", lambda text, lat=None, lng=None: seen.append((text, lat)) or
                        [{"title": "Rain basera", "label": "Rain basera, ISBT, Delhi", "lat": 28.66, "lng": 77.23}])
    monkeypatch.setattr(routes, "place_name", lambda lat, lng: "ISBT, Delhi")
    _, coord, _ = ngo(w)
    s, found = w.call("GET", f"/org/places?q=rain+basera&lat={HERE[0]}&lng={HERE[1]}", None, coord)
    assert s == 200 and found["places"][0]["lat"] == 28.66 and seen == [("rain basera", HERE[0])]
    assert w.call("GET", "/org/places?q=ra", None, coord)[1] == {"places": []}  # too short to search
    assert w.call("GET", f"/org/places?lat={HERE[0]}&lng={HERE[1]}", None, coord)[1] == {"label": "ISBT, Delhi"}
    assert w.call("GET", "/org/places?q=rain+basera", None, w.phone())[0] == 403  # only coordinators


def test_a_coordinator_is_not_sent_requests(w):
    _, coord, _ = ngo(w)
    w.volunteer(coord) if hasattr(w, "volunteer") else None
    s, body = w.call("POST", "/duty", {"onDuty": True, "lat": HERE[0], "lng": HERE[1]}, coord)
    assert s in (403, 409) and body.get("error") in ("runs_ngo", "not_a_volunteer")
