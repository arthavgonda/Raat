"""Serves the web app. It has no permissions, so a hole here reaches no data."""
import base64
import pathlib

FILES = {p.name: p.read_bytes() for p in (pathlib.Path(__file__).parent / "files").glob("*")}
TYPES = {"html": "text/html; charset=utf-8", "js": "text/javascript; charset=utf-8", "png": "image/png",
         "woff2": "font/woff2", "webmanifest": "application/manifest+json", "txt": "text/plain; charset=utf-8",
         "json": "application/json"}
GZIPPED = {"lottie.js"} | {n for n in FILES if n.endswith(".json")}  # stored compressed by bundle_web.py


def handler(evt, _ctx=None):
    if evt.get("rawPath") == "/.well-known/assetlinks.json":
        # Android checks this before opening the site's links in the Raat app.
        return {"statusCode": 200, "headers": {"content-type": "application/json", "cache-control": "public, max-age=3600"},
                "body": FILES["assetlinks"].decode()}
    name = (evt.get("pathParameters") or {}).get("file", "index.html")
    if name not in FILES or name in ("etag", "assetlinks"):
        return {"statusCode": 404, "body": ""}
    headers = {"content-type": TYPES[name.rsplit(".", 1)[-1]], "x-content-type-options": "nosniff",
               "x-frame-options": "DENY",
               # The origin alone, never a path (a coordinator's link carries a secret), so a Mapbox token
               # restricted to this site still works.
               "referrer-policy": "strict-origin",
               "strict-transport-security": "max-age=31536000", "cache-control": "public, max-age=86400"}
    if name.endswith("woff2"):
        headers["cache-control"] = "public, max-age=31536000, immutable"
    if name == "map.html":  # names its scripts by version, so it must never be stale
        headers["cache-control"] = "no-cache"
    if name == "index.html":
        headers |= {"cache-control": "no-cache", "etag": FILES["etag"].decode()}
        if evt.get("headers", {}).get("if-none-match", "").removeprefix("W/") == headers["etag"]:
            return {"statusCode": 304, "headers": headers}
        headers["content-encoding"] = "gzip"
    if name in GZIPPED:
        headers["content-encoding"] = "gzip"
    if name == "sw.js":
        headers["service-worker-allowed"] = "/"
    return {"statusCode": 200, "headers": headers, "isBase64Encoded": True,
            "body": base64.b64encode(FILES[name]).decode()}
