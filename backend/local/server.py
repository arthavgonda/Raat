"""Runs the whole backend on this computer. No AWS, no cost.

  .venv/bin/python -m local.server          then build the app with
  raat.apiUrl=http://10.0.2.2:8787          (emulator), or this computer's Wi-Fi
                                            address for a real phone

Differences from AWS: speech is not transcribed (every recording "says" the same
sample sentence), places are not named, triage uses the rules instead of Bedrock, and everything is
forgotten when it stops.
"""
import json
import urllib.parse
import logging
import mimetypes
import os
import pathlib
import socket
import sys
import threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

ROOT = pathlib.Path(__file__).resolve().parent.parent
WEB = ROOT.parent / "web"
mimetypes.add_type("font/woff2", ".woff2")
mimetypes.add_type("application/manifest+json", ".webmanifest")
sys.path[:0] = [str(ROOT), str(ROOT / "src")]

from local import stack as local_stack  # noqa: E402

PORT = 8787
# The Mapbox token stays out of git: in backend/.mapbox-token, or MAPBOX_TOKEN. Without one there is no map.
TOKEN_FILE = ROOT / ".mapbox-token"
MAPBOX = (os.environ.get("MAPBOX_TOKEN") or (TOKEN_FILE.read_text().strip() if TOKEN_FILE.exists() else "")).encode()
# RAAT_SPEED=0.1 makes every workflow timeout ten times shorter.
stack = local_stack.Stack(speed=float(os.environ.get("RAAT_SPEED", "1")))
seeded, seed_lock = [], threading.Lock()


def seed_once(body):
    """Put the demo shelters around wherever the first phone turns up."""
    try:
        lat, lng = float(body["lat"]), float(body["lng"])
    except (KeyError, TypeError, ValueError):
        return
    with seed_lock:
        if not seeded:
            import seed
            seed.seed(lat, lng)
            seeded.append(1)


class Handler(BaseHTTPRequestHandler):
    def serve(self):
        path = self.path.split("?")[0]
        if path.startswith("/local-audio/"):
            return self.audio(path.removeprefix("/local-audio/"))
        # /web/... as on AWS, where the Android app's map page lives.
        page = (WEB / (path.strip("/").removeprefix("web/") or "index.html")).resolve()
        if self.command == "GET" and page.is_relative_to(WEB) and page.is_file():
            data = page.read_bytes()
            if page.name == "map.js" and MAPBOX:
                data = data.replace(b"__MAPBOX_TOKEN__", MAPBOX)
            return self.reply(200, mimetypes.guess_type(page.name)[0] or "application/octet-stream", data)
        raw = self.rfile.read(int(self.headers.get("Content-Length") or 0)).decode()
        if raw:
            try:
                seed_once(json.loads(raw))
            except ValueError:
                pass
        stack.audio_base = f"http://{self.headers.get('Host')}/local-audio/"
        r = local_stack.api.handler({
            "requestContext": {"http": {"method": self.command}}, "rawPath": path,
            "queryStringParameters": dict(urllib.parse.parse_qsl(urllib.parse.urlsplit(self.path).query)) or None,
            "headers": {k.lower(): v for k, v in self.headers.items()}, "body": raw or None})
        self.reply(r["statusCode"], "application/json", r["body"].encode())

    do_GET = do_POST = serve

    def audio(self, key):
        try:
            data = stack.s3().get_object(Bucket=local_stack.config.BUCKET, Key=key)["Body"].read()
        except Exception:
            return self.reply(404, "text/plain", b"")
        self.reply(200, "image/jpeg" if key.endswith(".jpg") else "audio/webm" if key.endswith("webm") else "audio/mp4", data)

    def reply(self, status, kind, data):
        self.send_response(status)
        self.send_header("Content-Type", kind)
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def log_message(self, fmt, *args):
        if "/duty" not in self.path and self.command != "GET":
            print(self.command, self.path, args[1])


def wifi_address():
    s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        s.connect(("192.0.2.1", 9))  # sends nothing; just picks the right interface
        return s.getsockname()[0]
    except OSError:
        return "127.0.0.1"
    finally:
        s.close()


if __name__ == "__main__":
    sys.stdout.reconfigure(line_buffering=True)
    logging.getLogger().setLevel(logging.WARNING)
    print(f"Raat is running on this computer.\n  Emulator:  http://10.0.2.2:{PORT}\n"
          f"  Phone:     http://{wifi_address()}:{PORT}  (same Wi-Fi)\n"
          f"  Web app:   http://localhost:{PORT}  (add ?phone=2 for a second phone in another tab)\n"
          f"  Volunteer invite code: {local_stack.INVITE}")
    from raat import orgs
    org, link = orgs.create("Demo NGO")
    raat, raat_link = orgs.create("Raat")
    orgs.make_independent(raat["id"])
    print(f"  Raat:      the people who help without an NGO, and NGOs to check http://localhost:{PORT}/?coord={raat_link}  (works once)")
    print(f"  Demo NGO:  coordinator link http://localhost:{PORT}/?coord={link}  (works once)\n"
          f"             join link      http://localhost:{PORT}/?join={org['joinCode']}\n  Ctrl+C to stop.")
    try:
        ThreadingHTTPServer(("0.0.0.0", PORT), Handler).serve_forever()
    except KeyboardInterrupt:
        pass
