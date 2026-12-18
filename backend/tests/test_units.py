import base64
import gzip
import json
import importlib.util
import pathlib
import re
import subprocess
import sys
from urllib.parse import parse_qs, urlparse

import boto3
import pytest

from raat import agent, api, config, routes, spend


@pytest.mark.parametrize("region", ["us-east-1", "ap-south-1"])
def test_audio_links_use_the_signature_new_buckets_accept(region, monkeypatch):
    monkeypatch.setattr(boto3, "client", lambda name, **k: boto3.session.Session().client(
        name, region_name=region, aws_access_key_id="x", aws_secret_access_key="y", **k))
    query = parse_qs(urlparse(api.audio_url("audio/a.m4a")).query)
    assert query["X-Amz-Algorithm"] == ["AWS4-HMAC-SHA256"]
    assert f"/{region}/s3/" in query["X-Amz-Credential"][0]


@pytest.mark.parametrize("start, kind", [
    (b"\0\0\0 ftypM4A ", ("m4a", "audio/mp4")), (b"\x1aE\xdf\xa3", ("webm", "audio/webm")),
    (b"OggS", ("ogg", "audio/ogg")), (b"<html>", None), (b"", None)])
def test_recordings_are_known_by_their_bytes(start, kind):
    assert api.audio_kind(start) == kind


@pytest.mark.parametrize("model, micro, effort", [
    ("amazon.nova-micro-v1:0", 210, False), ("amazon.nova-lite-v1:0", 360, False),
    ("global.anthropic.claude-haiku-5-5", 700, True), ("global.anthropic.claude-haiku-4-5-20251001-v1:0", 7000, False),
    ("global.something-new", 7000, False)])  # unknown: priced as the dearest
def test_each_model_is_charged_at_its_own_price(model, micro, effort, monkeypatch):
    monkeypatch.setattr(config, "MODEL_ID", model)
    assert spend.tokens({"inputTokens": 2000, "outputTokens": 1000}) == pytest.approx(micro)
    cfg = agent.make_model().config
    assert ("output_config" in cfg.get("additional_request_fields", {})) == effort
    assert ("temperature" in cfg) == ("anthropic." not in model)  # Claude 5 refuses a temperature


class Places:
    def __init__(self, found):
        self.found = found

    def reverse_geocode(self, **request):
        assert request["QueryPosition"] == [77.22, 28.63]  # longitude first
        return {"ResultItems": self.found}


@pytest.mark.parametrize("found, name", [
    ([{"PlaceType": "PointOfInterest", "Title": "Kotak Bank", "Distance": 5, "Address": {
        "Street": "Rajiv Chowk", "District": "Connaught Place", "Locality": "New Delhi"}}], "Kotak Bank, Rajiv Chowk, Connaught Place"),
    ([{"PlaceType": "PointOfInterest", "Title": "Far Shop", "Distance": 90, "Address": {"Street": "Mall Road", "Locality": "Shimla"}}], "Mall Road, Shimla"),
    ([{"PlaceType": "Locality", "Title": "x", "Address": {"Label": "Somewhere, India"}}], "Somewhere, India"),
    ([], "")])
def test_places_are_named_by_landmark_then_street(found, name, monkeypatch):
    spent = []
    monkeypatch.setattr(config, "USE_LOCATION", True)
    monkeypatch.setattr(spend, "allowed", lambda: True)
    monkeypatch.setattr(spend, "add", lambda kind, micro: spent.append(micro))
    monkeypatch.setattr(boto3, "client", lambda service: Places(found))
    assert routes.place_name(28.63, 77.22) == name
    assert spent == [500]


def test_web_app_is_served_once_packed(tmp_path):
    backend = pathlib.Path(__file__).resolve().parent.parent
    subprocess.run([sys.executable, "bundle_web.py"], cwd=backend, check=True)
    spec = importlib.util.spec_from_file_location("site_app", backend / "build/site/app.py")
    site = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(site)
    page = site.handler({"headers": {}})
    html = gzip.decompress(base64.b64decode(page["body"])).decode()
    assert page["statusCode"] == 200 and "Someone out" in html
    assert 'src="js/' not in html and "app.css" not in html  # nothing left to fetch from the old layout
    assert site.handler({"headers": {"if-none-match": page["headers"]["etag"]}})["statusCode"] == 304
    get = lambda name: site.handler({"pathParameters": {"file": name}})
    for needed in set(re.findall(r"web/([\w.-]+)", html)):
        assert get(needed)["statusCode"] == 200, needed
    assert get("app.py")["statusCode"] == get("etag")["statusCode"] == get("../app.py")["statusCode"] == 404
    # The volunteer screens' animations: fetched later, sent compressed.
    unpack = lambda r: gzip.decompress(base64.b64decode(r["body"]))
    assert "web/lottie.js" in html and b"loadAnimation" in unpack(get("lottie.js"))
    for scene in ("welcome", "permissions", "waiting", "searching", "coming", "helped"):
        r = get(scene + ".json")
        assert r["headers"]["content-encoding"] == "gzip" and json.loads(unpack(r))["layers"], scene
