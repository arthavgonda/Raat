"""Travel times and place names from Amazon Location, with free fallbacks."""
import logging

import boto3

from . import config, geo, spend

log = logging.getLogger(__name__)


def add_etas(lat, lng, people):
    """Fill etaMin for each volunteer and sort by it. Billed per volunteer."""
    for p in people:
        p["etaMin"] = geo.eta_minutes(p["distanceM"], p.get("travel"))
    # One candidate close by needs no ranking, so it costs no route call.
    if config.USE_LOCATION and (len(people) > 1 or people and people[0]["distanceM"] > 2000) and spend.allowed():
        try:
            rows = boto3.client("geo-routes").calculate_route_matrix(
                Origins=[{"Position": [float(p["lng"]), float(p["lat"])]} for p in people],
                Destinations=[{"Position": [float(lng), float(lat)]}],
                RoutingBoundary={"Unbounded": True}, TravelMode="Car")["RouteMatrix"]
            spend.add("location", spend.ROUTE * len(people))
            for p, row in zip(people, rows):
                if row[0].get("Error"):
                    continue
                if p.get("travel") in ("foot", "cycle"):  # the streets a car takes, at their own pace
                    p["etaMin"] = max(1, round(row[0]["Distance"] / 1000 / config.travel(p["travel"])[0] * 60 + 1))
                else:
                    p["etaMin"] = max(1, round(row[0]["Duration"] / 60))
        except Exception:
            log.exception("route matrix failed, using straight-line estimates")
    return sorted(people, key=lambda p: p["etaMin"])


def close_enough(people):
    """Those who can be there soon, by road. Near on the map can be far by the nearest bridge."""
    return [p for p in people if p["etaMin"] <= config.MAX_ETA_MIN]


# Amazon Location has no bicycle mode: a cyclist goes where a walker can.
ROUTE_MODES = {"foot": "Pedestrian", "cycle": "Pedestrian", "bike": "Scooter", "car": "Car"}


def thin(points, most=300):
    """Every nth point, keeping the last, so a long route stays small on the item and on the phone."""
    if len(points) <= most:
        return points
    step = -(-len(points) // most)
    return points[::step] + ([points[-1]] if (len(points) - 1) % step else [])


def route_line(from_lat, from_lng, lat, lng, travel=None):
    """The streets from the volunteer to the person, as [lng, lat] points for the map. None if unknown."""
    if not config.USE_LOCATION or not spend.allowed():
        return None
    try:
        legs = boto3.client("geo-routes").calculate_routes(
            Origin=[float(from_lng), float(from_lat)], Destination=[float(lng), float(lat)],
            TravelMode=ROUTE_MODES.get(travel or "", "Scooter"), LegGeometryFormat="Simple")["Routes"][0]["Legs"]
        spend.add("location", spend.ROUTE)
        points = [p for leg in legs for p in leg["Geometry"]["LineString"]]
        return thin([[round(x, 5), round(y, 5)] for x, y in points]) or None
    except Exception:
        log.exception("route failed, the map draws a straight line")
        return None


def suggest_places(text, lat=None, lng=None):
    """Places in India matching what a coordinator typed, nearest first: [{title, label, lat, lng}]. Empty if none."""
    if not config.USE_LOCATION or not spend.allowed():
        return []
    args = {"QueryText": text, "MaxResults": 5, "Language": "en", "Filter": {"IncludeCountries": ["IND"]},
            "AdditionalFeatures": ["Core"]}  # Core: each place's position, at the same price
    if lat is not None:
        args["BiasPosition"] = [float(lng), float(lat)]
    else:
        args["BiasPosition"] = [78.96, 22.59]  # the middle of India
    try:
        found = boto3.client("geo-places").suggest(**args)["ResultItems"]
        spend.add("location", spend.PLACE)
    except Exception:
        log.exception("could not suggest places")
        return []
    out = []
    for item in found:
        place = item.get("Place") or {}
        if not place.get("Position"):
            continue
        label = (place.get("Address") or {}).get("Label", "")
        lng_, lat_ = place["Position"]
        out.append({"title": item.get("Title", ""), "label": label, "lat": lat_, "lng": lng_})
    return out


def place_name(lat, lng):
    """A short address for someone whose browser could not name the place. Empty if unknown."""
    if not config.USE_LOCATION or not spend.allowed():
        return ""
    try:
        found = boto3.client("geo-places").reverse_geocode(
            QueryPosition=[float(lng), float(lat)], MaxResults=1, Language="en")["ResultItems"]
        spend.add("location", spend.PLACE)
        if not found:
            return ""
        a = found[0]["Address"]
        # A shop or temple right there is easier to find in the dark than a street name.
        landmark = found[0].get("PlaceType") == "PointOfInterest" and found[0].get("Distance", 99) <= 40
        parts = [found[0]["Title"] if landmark else "", a.get("Street"), a.get("District") or a.get("Locality")]
        return ", ".join(dict.fromkeys(p for p in parts if p)) or a.get("Label", "")
    except Exception:
        log.exception("could not name the place")
        return ""
