"""Adds clearly labelled demo shelters around a point, for tests and local runs only.
Live shelters come from NGO coordinators (see ngo.py).

  python seed.py --lat 28.6139 --lng 77.2090 --region us-east-1
"""
import argparse
import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "src"))

DEMO = [  # id, name, Hindi name, degrees north, degrees east, beds, hours since confirmed
    ("demo-near-full", "Demo shelter A (full)", "डेमो आश्रय A (भरा हुआ)", 0.004, 0.003, 0, 0.2),
    ("demo-verified", "Demo shelter B", "डेमो आश्रय B", 0.010, -0.006, 12, 0.5),
    ("demo-stale", "Demo shelter C (old count)", "डेमो आश्रय C (पुरानी गिनती)", -0.008, 0.006, 5, 9),
]


def seed(lat, lng):
    from raat import geo, store
    for sid, name, name_hi, dn, de, beds, age_h in DEMO:
        la, ln = lat + dn, lng + de
        store.table().put_item(Item={
            "pk": f"SHELTER#{sid}", "sk": "META", "name": name, "nameHi": name_hi, "phone": "",
            "lat": store.num(la), "lng": store.num(ln), "beds": beds,
            "capacityAt": store.now() - int(age_h * 3600),
            "gsi1pk": f"SHELTER#{geo.geohash(la, ln, store.NEAR_P)}", "gsi1sk": sid})


if __name__ == "__main__":
    p = argparse.ArgumentParser()
    p.add_argument("--lat", type=float, required=True)
    p.add_argument("--lng", type=float, required=True)
    p.add_argument("--region", default="us-east-1")
    a = p.parse_args()
    os.environ["AWS_DEFAULT_REGION"] = a.region
    seed(a.lat, a.lng)
    print(f"added {len(DEMO)} demo shelters around {a.lat},{a.lng}")
