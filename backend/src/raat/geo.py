"""Small, dependency-free geography helpers."""
import math

_B32 = "0123456789bcdefghjkmnpqrstuvwxyz"


def haversine_m(lat1, lng1, lat2, lng2):
    lat1, lng1, lat2, lng2 = (math.radians(float(v)) for v in (lat1, lng1, lat2, lng2))
    a = (math.sin((lat2 - lat1) / 2) ** 2
         + math.cos(lat1) * math.cos(lat2) * math.sin((lng2 - lng1) / 2) ** 2)
    return 2 * 6_371_000 * math.asin(math.sqrt(a))


def geohash(lat, lng, precision):
    lat_r, lng_r = [-90.0, 90.0], [-180.0, 180.0]
    out, bits, ch, even = [], 0, 0, True
    while len(out) < precision:
        rng, val = (lng_r, float(lng)) if even else (lat_r, float(lat))
        mid = (rng[0] + rng[1]) / 2
        ch <<= 1
        if val >= mid:
            ch |= 1
            rng[0] = mid
        else:
            rng[1] = mid
        even = not even
        bits += 1
        if bits == 5:
            out.append(_B32[ch])
            bits, ch = 0, 0
    return "".join(out)


def _cell_size(precision):
    lng_bits = (5 * precision + 1) // 2
    lat_bits = 5 * precision // 2
    return 180.0 / (1 << lat_bits), 360.0 / (1 << lng_bits)


def cells_covering(lat, lng, radius_m, precision):
    """Every geohash cell a circle touches, sorted.

    If two points are within radius_m of each other, each point's own cell is
    in the other's list, so the two lists always overlap. Dedupe relies on it.
    """
    lat, lng = float(lat), float(lng)
    dlat = radius_m / 111_320
    dlng = radius_m / (111_320 * max(math.cos(math.radians(lat)), 0.01))
    h, w = _cell_size(precision)
    n_lat, n_lng = math.ceil(2 * dlat / h) + 1, math.ceil(2 * dlng / w) + 1
    cells = set()
    for i in range(n_lat + 1):
        for j in range(n_lng + 1):
            cells.add(geohash(lat - dlat + 2 * dlat * i / n_lat,
                              lng - dlng + 2 * dlng * j / n_lng, precision))
    return sorted(cells)


def eta_minutes(distance_m, travel=None):
    """Free estimate along winding streets, at the speed this volunteer travels (a two-wheeler if not known)."""
    from . import config
    return max(2, round(float(distance_m) * 1.35 / 1000 / config.travel(travel)[0] * 60 + 2))
