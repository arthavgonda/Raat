"""What the maps get: a rough area before saying yes, the exact spot and the streets after, and how far a
volunteer may be asked."""
from unittest import mock

from raat import geo, routes, store


def test_the_offer_shows_an_area_that_holds_the_spot_but_not_the_spot(fast):
    w = fast
    vol = w.volunteer("Ravi")
    _, rid = w.report()
    offer = w.offered(vol)
    inc = store.get("INC", rid)
    a = offer["area"]
    assert (a["lat"], a["lng"]) != (float(inc["lat"]), float(inc["lng"]))
    assert geo.haversine_m(a["lat"], a["lng"], inc["lat"], inc["lng"]) < a["radiusM"]
    assert "lat" not in offer and "lng" not in offer


def test_the_job_has_the_exact_spot_and_no_route_without_amazon_location(fast):
    w = fast
    vol = w.volunteer("Ravi")
    _, rid = w.report()
    offer = w.offered(vol)
    job = w.call("POST", f"/jobs/{offer['id']}/accept", {}, vol)[1]["job"]
    inc = store.get("INC", rid)
    assert (job["lat"], job["lng"]) == (float(inc["lat"]), float(inc["lng"]))
    assert job["route"] is None  # the map draws a straight line


def test_the_streets_from_amazon_location_are_saved_on_the_job(fast, monkeypatch):
    w = fast
    vol = w.volunteer("Ravi")
    _, rid = w.report()
    offer = w.offered(vol)
    line = [[70.509, 26.8335], [70.5091, 26.831], [70.509, 26.829]]
    monkeypatch.setattr(routes, "route_line", lambda *a, **k: line)
    job = w.call("POST", f"/jobs/{offer['id']}/accept", {}, vol)[1]["job"]
    assert job["route"] == line
    assert w.duty(vol)["job"]["route"] == line


def test_how_far_a_volunteer_may_be_asked(w):
    vol = w.volunteer("Ravi")
    assert w.duty(vol)["reachKm"] == 15  # a two-wheeler, when they never said
    w.call("POST", "/profile", {"travel": "foot"}, vol)
    assert w.duty(vol)["reachKm"] == 2


def test_a_long_route_is_thinned_but_keeps_both_ends():
    points = [[i, i] for i in range(1001)]
    out = routes.thin(points)
    assert len(out) <= 301 and out[0] == [0, 0] and out[-1] == [1000, 1000]


def test_route_line_asks_amazon_location_for_the_streets(monkeypatch):
    monkeypatch.setattr(routes.config, "USE_LOCATION", True)
    monkeypatch.setattr(routes.spend, "allowed", lambda: True)
    monkeypatch.setattr(routes.spend, "add", lambda *a: None)
    client = mock.Mock()
    client.calculate_routes.return_value = {"Routes": [{"Legs": [{"Geometry": {"LineString": [[70.5, 26.8], [70.51, 26.81]]}}]}]}
    monkeypatch.setattr(routes.boto3, "client", lambda name: client)
    assert routes.route_line(26.8, 70.5, 26.81, 70.51, "foot") == [[70.5, 26.8], [70.51, 26.81]]
    kw = client.calculate_routes.call_args.kwargs
    assert kw["TravelMode"] == "Pedestrian" and kw["LegGeometryFormat"] == "Simple" and kw["Origin"] == [70.5, 26.8]
