"""Travel times and place names from Amazon Location, with free fallbacks."""
import logging

import boto3

from . import config, geo, spend

log = logging.getLogger(__name__)


def add_etas(lat, lng, people):
    """Fill etaMin for each volunteer and sort by it. Billed per volunteer."""
    for p in people:
        p["etaMin"] = geo.eta_minutes(p["distanceM"], p.get("travel"))
    # One candidate needs no ranking, so it never costs a route call.
    if config.USE_LOCATION and len(people) > 1 and spend.allowed():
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
