"""Adds an NGO and prints its coordinator's one-time link. Run with the AWS sign-in.

  python ngo.py add "Goonj Dehradun"      a new NGO
  python ngo.py independent               the group for people who volunteer without an NGO; you approve them
  python ngo.py link <id>                 a fresh coordinator link (the old one stops working)
  python ngo.py list
"""
import argparse
import os
import pathlib
import subprocess
import sys

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE / "src"))


def site():
    """The web app's address: the one deploy.sh saved for the Android app."""
    for line in (HERE.parent / "local.properties").read_text().splitlines():
        if line.startswith("raat.apiUrl="):
            return line.split("=", 1)[1].strip().rstrip("/")
    sys.exit("No web address yet: run ./deploy.sh first.")


def table():
    return subprocess.check_output(
        ["aws", "cloudformation", "describe-stacks", "--stack-name", "raat", "--query",
         "Stacks[0].Outputs[?OutputKey=='TableName'].OutputValue", "--output", "text"], text=True).strip()


def main():
    p = argparse.ArgumentParser()
    p.add_argument("what", choices=["add", "independent", "link", "list"])
    p.add_argument("arg", nargs="?")
    a = p.parse_args()
    os.environ.setdefault("AWS_DEFAULT_REGION", os.environ.get("AWS_REGION", "us-east-1"))
    os.environ.setdefault("TABLE", table())
    from boto3.dynamodb.conditions import Attr
    from raat import orgs, store
    if a.what == "add":
        org, token = orgs.create(a.arg or sys.exit("give the NGO's name"))
    elif a.what == "independent":
        if orgs.independent():
            sys.exit(f"already set up: {orgs.independent()['id']}. For a new coordinator link: python ngo.py link <id>")
        org, token = orgs.create(a.arg or "Raat")
        orgs.make_independent(org["id"])
    elif a.what == "link":
        org = orgs.get(a.arg or "") or sys.exit("no NGO with that id; see: python ngo.py list")
        token = orgs.coordinator_link(org["id"])
    else:
        items = store.table().scan(FilterExpression=Attr("pk").begins_with("ORG#") & Attr("sk").eq("META"))["Items"]
        for o in sorted(items, key=lambda o: o["createdAt"]):
            people = orgs.members(o["id"])
            print(f"{o['id']}  {o['name']}  join code {o['joinCode']}  "
                  f"{sum(m['status'] == 'approved' for m in people)} volunteers, "
                  f"{sum(m['status'] == 'pending' for m in people)} waiting, "
                  f"{len(o.get('coordinators') or ())} coordinators"
                  + "".join(f"  {o[k]}" for k in ("contact", "phone", "city") if o.get(k)))
        return
    print(f"{org['name']} ({org['id']})")
    print(f"Coordinator link, works once: {site()}/?coord={token}")
    print(f"Join link for volunteers:     {site()}/?join={org['joinCode']}")


if __name__ == "__main__":
    main()
