"""Packs ../web into one page, so a slow phone makes one request. No Node needed."""
import base64
import json
import gzip
import hashlib
import os
import pathlib
import re
import shutil
import subprocess

HERE = pathlib.Path(__file__).resolve().parent
WEB = HERE.parent / "web"
OUT = HERE / "build" / "site"
LATER = ["sw.js", "manifest.webmanifest", "icon-192.png", "icon-512.png"]  # fetched from /web/ when needed
# Fetched only by volunteer screens, stored compressed: the player is 168 KB, about 47 KB gzipped.
SCENES = sorted((WEB / "lottie").glob("*.json"))
# Put into the page here, never into git: backend/.mapbox-token, or MAPBOX_TOKEN. Without one there is no map.
TOKEN_FILE = HERE / ".mapbox-token"


def app_certs():
    """The Android app's signing certificates, for the site's app links. RAAT_APP_CERTS (SHA-256 fingerprints,
    comma separated) if set; otherwise the debug key the app is built with on this machine."""
    if os.environ.get("RAAT_APP_CERTS"):
        return [c.strip().upper() for c in os.environ["RAAT_APP_CERTS"].split(",") if c.strip()]
    store = pathlib.Path.home() / ".android" / "debug.keystore"
    if not store.exists() or not shutil.which("keytool"):
        return []
    out = subprocess.run(["keytool", "-list", "-v", "-keystore", str(store), "-alias", "androiddebugkey", "-storepass", "android"],
                         capture_output=True, text=True).stdout
    return re.findall(r"SHA256:\s*([0-9A-F:]{95})", out)


def mapbox_token():
    token = os.environ.get("MAPBOX_TOKEN") or (TOKEN_FILE.read_text().strip() if TOKEN_FILE.exists() else "")
    if token and not token.startswith("pk."):
        raise SystemExit("bundle_web: the Mapbox token must be a public one, starting pk.")
    return token


def replace(text, old, new):
    if old not in text:
        raise SystemExit(f"bundle_web: {old!r} is no longer in the web app")
    return text.replace(old, new)


def exports(code):
    names = []
    for kind, rest in re.findall(r"^export (?:async )?(class|function|const) (.+)", code, flags=re.M):
        names.append(re.match(r"\w+", rest)[0])
        if kind == "const":  # "const A = 1, B = 2;" exports both
            names += re.findall(r", ([A-Z]\w*) = ", rest)
    return names


def script():
    """Every module becomes a function that returns its exports, in the order they need each other."""
    done, parts = {}, []

    def add(name):
        if name in done:
            return
        done[name] = "module_" + name.removesuffix(".js")
        code = (WEB / "js" / name).read_text()

        def use(m):
            add(m[2])
            return f"const {m[1].removeprefix('* as ')} = {done[m[2]]};"
        code = re.sub(r'^import (.+?) from "\./(.+?)";', use, code, flags=re.M)
        names = exports(code)
        code = re.sub(r"^export ", "", code, flags=re.M)
        if re.search(r"^(import|export)\b", code, flags=re.M):
            raise SystemExit(f"bundle_web: unsupported import or export in {name}")
        parts.append(f"const {done[name]} = (() => {{\n{code}\nreturn {{ {', '.join(names)} }};\n}})();")
    add("app.js")
    js = replace('"use strict";\n' + "\n".join(parts), 'register("sw.js")', 'register("web/sw.js", { scope: "/" })')
    js = replace(js, '"vendor/lottie_light.min.js"', '"web/lottie.js"')
    js = replace(js, '"__MAPBOX_TOKEN__"', json.dumps(mapbox_token()))
    return replace(js, "`lottie/${name}.json`", "`web/${name}.json`")


def main():
    shutil.rmtree(OUT, ignore_errors=True)
    files = OUT / "files"
    files.mkdir(parents=True)
    shutil.copy(HERE / "src" / "site" / "app.py", OUT)

    css = (WEB / "app.css").read_text()
    for font in (WEB / "fonts").glob("*.woff2"):
        if "latin" in font.name:
            css = replace(css, f"fonts/{font.name}", "data:font/woff2;base64," + base64.b64encode(font.read_bytes()).decode())
        else:
            css = replace(css, f"fonts/{font.name}", f"web/{font.name}")
            shutil.copy(font, files)
    shutil.copy(WEB / "fonts" / "Anek-OFL.txt", files)

    js = script()
    page = (WEB / "index.html").read_text()
    page = re.sub(r'<link rel="preload".*\n', "", page)
    page = replace(page, '<link rel="stylesheet" href="app.css">', f"<style>{css}</style>")
    page = replace(page, '<script type="module" src="js/app.js"></script>\n', "")
    page = replace(page, "</body>", f"<script>{js}</script>\n</body>")
    digest = base64.b64encode(hashlib.sha256(js.encode()).digest()).decode()
    page = replace(page, "script-src 'self' https://api.mapbox.com;", f"script-src 'self' 'sha256-{digest}' https://api.mapbox.com;")
    page = replace(page, "default-src 'self';", "default-src 'self'; font-src 'self' data:;")
    page = replace(page, 'href="manifest', 'href="web/manifest')
    page = replace(page, 'href="icon-', 'href="web/icon-')
    for name in LATER:
        shutil.copy(WEB / name, files)
    (files / "lottie.js").write_bytes(gzip.compress((WEB / "vendor" / "lottie_light.min.js").read_bytes(), 9, mtime=0))
    shutil.copy(WEB / "vendor" / "lottie-web-LICENSE.md", files / "lottie-web-LICENSE.txt")
    for scene in SCENES:
        (files / scene.name).write_bytes(gzip.compress(scene.read_bytes(), 9, mtime=0))
    # The map on a page of its own, for the Android app: /web/map.html, /web/mappage.js, /web/map.js.
    # The scripts are kept a day by phones, so each is named by what is in it, and the page is always asked for afresh.
    map_js = replace((WEB / "js" / "map.js").read_text(), '"__MAPBOX_TOKEN__"', json.dumps(mapbox_token()))
    (files / "map.js").write_text(map_js)
    page_js = replace((WEB / "js" / "mappage.js").read_text(), '"./map.js"', f'"./map.js?v={hashlib.sha256(map_js.encode()).hexdigest()[:10]}"')
    (files / "mappage.js").write_text(page_js)
    (files / "map.html").write_text(replace((WEB / "map.html").read_text(), 'src="js/mappage.js"',
                                            f'src="mappage.js?v={hashlib.sha256(page_js.encode()).hexdigest()[:10]}"'))
    # Lets Android open join and coordinator links in the Raat app, when it is installed (served at
    # /.well-known/assetlinks.json).
    (files / "assetlinks").write_text(json.dumps([{
        "relation": ["delegate_permission/common.handle_all_urls"],
        "target": {"namespace": "android_app", "package_name": "com.example.raat", "sha256_cert_fingerprints": app_certs()}}]))
    manifest = files / "manifest.webmanifest"
    manifest.write_text(replace(manifest.read_text(), '"start_url": "./"', '"start_url": "/"'))

    packed = gzip.compress(page.encode(), 9, mtime=0)
    (files / "index.html").write_bytes(packed)
    (files / "etag").write_text(f'"{hashlib.sha256(packed).hexdigest()[:16]}"')
    print(f"{len(packed) // 1024}K\tweb page, packed")


main()
