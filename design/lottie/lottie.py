"""A small way to write Lottie files by hand: shapes as SVG path data, motion as keyframes.

Only what plays the same in lottie-web and lottie-android is used: shape layers, groups, paths, ellipses,
rectangles, fills, strokes (with dashes), trim paths, layer masks and markers. No expressions, no images.
"""
import json, math, re

FR, W, H = 30, 400, 400

COL = dict(pine="#0B3A2E", fir="#124B3C", seam="#2E6A57", wool="#F6EEDF", lichen="#AFCFC0", rani="#FF86B4",
           kohl="#33071C", madder="#8C1D3F", tangerine="#FF7136", sky="#8CCFEA", haldi="#F9C846")

# cubic-bezier(x1, y1, x2, y2), as in CSS
EASE = {"linear": (0, 0, 1, 1), "inout": (.45, 0, .55, 1), "in": (.55, 0, 1, .45), "out": (0, .55, .45, 1),
        "back": (.34, 1.56, .64, 1), "soft": (.33, 0, .67, 1)}


def rgb(c, k=0.0):
    """A colour as Lottie wants it: k < 0 darkens towards black, k > 0 lightens towards white."""
    c = COL.get(c, c).lstrip("#")
    v = [int(c[i:i + 2], 16) / 255 for i in (0, 2, 4)]
    v = [x * (1 + k) if k < 0 else x + (1 - x) * k for x in v]
    return v + [1]


def prop(v):
    if isinstance(v, dict) and "a" in v:
        return v
    return {"a": 0, "k": list(v) if isinstance(v, tuple) else v}


def keys(*ks, ease="inout"):
    """A moving value from (frame, value[, ease]); the ease shapes the move that starts at that key."""
    ks = sorted(ks, key=lambda k: k[0])
    out = []
    for n, k in enumerate(ks):
        v = k[1]
        kf = {"t": k[0], "s": list(v) if isinstance(v, (list, tuple)) else [v]}
        if n < len(ks) - 1:
            e = k[2] if len(k) > 2 else ease
            if e == "hold":
                kf["h"] = 1
            else:
                x1, y1, x2, y2 = EASE[e] if isinstance(e, str) else e
                kf["o"], kf["i"] = {"x": x1, "y": y1}, {"x": x2, "y": y2}
        out.append(kf)
    # Lottie on Android drops a last key whose key before it holds, so the jump never happens:
    # a copy of the last key, one frame on, keeps it.
    if len(out) > 1 and out[-2].get("h"):
        out[-1]["o"], out[-1]["i"] = {"x": 0, "y": 0}, {"x": 1, "y": 1}
        out.append({"t": out[-1]["t"] + 1, "s": out[-1]["s"]})
    return {"a": 1, "k": out}


def loop(period, rel, phase=0, until=400, ease="inout"):
    """Keys for something that repeats every [period] frames. rel: (t, value[, ease]) with 0 <= t < period.
    If the last value differs from the first, give the last key the ease "hold" so it jumps back unseen."""
    first = math.floor((-period - phase) / period)
    last = math.ceil((until + period - phase) / period)
    return keys(*[(phase + m * period + k[0],) + tuple(k[1:]) for m in range(first, last + 1) for k in rel], ease=ease)


def wave(period, f, step=2, phase=0, until=400):
    """Keys sampled from f(u), u in [0, 1), for a smooth repeating motion such as a walk."""
    return loop(period, [(t, f(t / period)) for t in range(0, period, step)], phase, until, ease="linear")


TOKEN = re.compile(r"[MmLlHhVvCcSsQqZz]|[-+]?(?:\d+\.?\d*|\.\d+)(?:[eE][-+]?\d+)?")


def parse(d):
    """SVG path data (M L H V C S Q Z, either case) as Lottie bezier shapes, one per subpath."""
    toks, i, cmd = TOKEN.findall(d), 0, None
    x = y = 0.0
    subs, cur, c2 = [], None, None

    def nums(n):
        nonlocal i
        v = [float(t) for t in toks[i:i + n]]
        i += n
        return v

    def add(px, py, inx=0.0, iny=0.0):
        cur["v"].append([px, py]); cur["i"].append([inx, iny]); cur["o"].append([0.0, 0.0])

    while i < len(toks):
        if toks[i].isalpha():
            cmd = toks[i]
            i += 1
            if cmd in "Zz":
                if len(cur["v"]) > 1 and math.dist(cur["v"][0], cur["v"][-1]) < 1e-6:
                    cur["i"][0] = cur["i"][-1]
                    for k in "vio":
                        cur[k].pop()
                cur["c"] = True
                x, y = cur["v"][0]
                continue
        rel, C = cmd.islower(), cmd.upper()
        ox, oy = (x, y) if rel else (0.0, 0.0)
        if C == "M":
            px, py = nums(2)
            x, y = px + ox, py + oy
            cur = {"i": [[0.0, 0.0]], "o": [[0.0, 0.0]], "v": [[x, y]], "c": False}
            subs.append(cur)
            cmd, c2 = ("l" if rel else "L"), None
        elif C in "LHV":
            if C == "L":
                px, py = nums(2)
                x, y = px + ox, py + oy
            elif C == "H":
                x = nums(1)[0] + ox
            else:
                y = nums(1)[0] + oy
            add(x, y)
            c2 = None
        elif C in "CSQ":
            if C == "C":
                a, b, cx, cy, px, py = nums(6)
                a, b, cx, cy = a + ox, b + oy, cx + ox, cy + oy
            elif C == "S":
                cx, cy, px, py = nums(4)
                cx, cy = cx + ox, cy + oy
                a, b = (2 * x - c2[0], 2 * y - c2[1]) if c2 else (x, y)
            else:
                qx, qy, px, py = nums(4)
                qx, qy = qx + ox, qy + oy
                a, b = x + 2 / 3 * (qx - x), y + 2 / 3 * (qy - y)
                cx, cy = px + ox + 2 / 3 * (qx - px - ox), py + oy + 2 / 3 * (qy - py - oy)
            px, py = px + ox, py + oy
            cur["o"][-1] = [a - x, b - y]
            add(px, py, cx - px, cy - py)
            x, y, c2 = px, py, (cx, cy)
    return subs


def path(d):
    return [{"ty": "sh", "ks": prop(s)} for s in parse(d)]


def morph(*frames, ease="inout"):
    """One path that changes shape: (frame, path data[, ease]); every path needs the same points."""
    return [{"ty": "sh", "ks": keys(*[(f[0], parse(f[1])[0]) + tuple(f[2:]) for f in frames], ease=ease)}]


def ell(cx, cy, w, h=None):
    return [{"ty": "el", "p": prop([cx, cy]), "s": prop([w, w if h is None else h]), "d": 1}]


def rect(cx, cy, w, h, r=0):
    return [{"ty": "rc", "p": prop([cx, cy]), "s": prop([w, h]), "r": prop(r), "d": 1}]


def trim(s=0, e=100, o=0):
    return {"ty": "tm", "s": prop(s), "e": prop(e), "o": prop(o), "m": 1}


def tr(p=(0, 0), a=(0, 0), s=(100, 100), r=0, o=100):
    return {"ty": "tr", "p": prop(p), "a": prop(a), "s": prop(s), "r": prop(r), "o": prop(o), "sk": prop(0), "sa": prop(0)}


def repeat(count, dx=0, dy=0, so=100, eo=100):
    """Copies of everything before it in a group, each moved by dx, dy; opacity runs from so to eo."""
    return {"ty": "rp", "nm": "copies", "c": prop(count), "o": prop(0), "m": 1,
            "tr": {"ty": "tr", "p": prop([dx, dy]), "a": prop([0, 0]), "s": prop([100, 100]), "r": prop(0), "so": prop(so), "eo": prop(eo)}}


def look(geom, fill=None, line=None, width=2, op=100, lop=100, fk=0.0, lk=0.0, cut=None, dash=None, cap=2, rep=None, name="", **t):
    """One drawn thing: geometry (path data or items) with a fill and/or a line. Keywords left go to its transform."""
    items = path(geom) if isinstance(geom, str) else list(geom)
    if cut:
        items.append(cut)
    if line:
        st = {"ty": "st", "c": prop(line if isinstance(line, dict) else rgb(line, lk)), "o": prop(lop), "w": prop(width), "lc": cap, "lj": 2, "ml": 4}
        if dash:
            st["d"] = [{"n": "d", "nm": "dash", "v": prop(dash[0])}, {"n": "g", "nm": "gap", "v": prop(dash[1])},
                       {"n": "o", "nm": "offset", "v": prop(dash[2] if len(dash) > 2 else 0)}]
        items.append(st)
    if fill:
        items.append({"ty": "fl", "c": prop(fill if isinstance(fill, dict) else rgb(fill, fk)), "o": prop(op), "r": 1})
    if rep:
        items.append(rep)
    return {"ty": "gr", "nm": name, "it": items + [tr(**t)], "np": len(items)}


def group(*kids, name="", **t):
    """Things drawn together, the first at the back. Keywords go to the group's transform."""
    items = [k for k in reversed([k for k in kids if k])]
    return {"ty": "gr", "nm": name, "it": items + [tr(**t)], "np": len(items)}


def layer(name, *kids, op, mask=None, p=(0, 0, 0), a=(0, 0, 0), s=(100, 100, 100), r=0, o=100):
    out = {"ddd": 0, "ind": 0, "ty": 4, "nm": name, "sr": 1, "ao": 0, "ip": 0, "op": op, "st": 0, "bm": 0,
           "ks": {"o": prop(o), "r": prop(r), "p": prop(p), "a": prop(a), "s": prop(s)},
           "shapes": [k for k in reversed([k for k in kids if k])]}
    if mask:
        out["hasMask"] = True
        out["masksProperties"] = [{"inv": False, "mode": "a", "pt": prop(parse(mask)[0]), "o": prop(100), "x": prop(0), "nm": "clip"}]
    return out


def animation(name, op, *layers, markers=()):
    """Layers in painter order, the first at the back. markers: (name, start frame, length)."""
    ls = list(reversed(layers))
    for n, l in enumerate(ls):
        l["ind"] = n + 1
    return {"v": "5.7.4", "fr": FR, "ip": 0, "op": op, "w": W, "h": H, "nm": name, "ddd": 0, "assets": [],
            "layers": ls, "markers": [{"tm": t, "cm": c, "dr": d} for c, t, d in markers]}


def tidy(v):
    if isinstance(v, float):
        r = round(v, 3)
        return int(r) if r == int(r) else r
    if isinstance(v, list):
        return [tidy(x) for x in v]
    if isinstance(v, dict):
        return {k: tidy(x) for k, x in v.items()}
    return v


def dump(anim, to):
    with open(to, "w") as f:
        json.dump(tidy(anim), f, separators=(",", ":"))


# Shapes used by more than one animation

def circle(cx, cy, r):
    k = r * .5523
    return (f"M{cx},{cy - r} C{cx + k},{cy - r} {cx + r},{cy - k} {cx + r},{cy} C{cx + r},{cy + k} {cx + k},{cy + r} {cx},{cy + r} "
            f"C{cx - k},{cy + r} {cx - r},{cy + k} {cx - r},{cy} C{cx - r},{cy - k} {cx - k},{cy - r} {cx},{cy - r} Z")


def sparkle(s):
    """A four-pointed star of radius s around 0,0."""
    k = s * .14
    return (f"M0,{-s} C{k},{-k} {k},{-k} {s},0 C{k},{k} {k},{k} 0,{s} C{-k},{k} {-k},{k} {-s},0 "
            f"C{-k},{-k} {-k},{-k} 0,{-s} Z")


def zigzag(x0, x1, y, step=10, amp=3):
    """A row of knitted Vs, as one line."""
    pts, x, up = [], x0, True
    while x <= x1:
        pts.append(f"{x},{y if up else y + amp}")
        x, up = x + step / 2, not up
    return "M" + " L".join(pts)


def stitch(cx, cy, w=18, h=14):
    """One knitted V like the blanket's (two fat leaning threads), centred on cx, cy: (left, right) path data."""
    out = []
    for side in (0, 1):
        def X(f):
            return cx - w / 2 + (w - f * w if side else f * w)

        def Y(f):
            return cy - h / 2 + f * h
        out.append(f"M{X(.06)},{Y(.1)} C{X(.2)},{Y(-.06)} {X(.47)},{Y(.34)} {X(.485)},{Y(.62)} "
                   f"C{X(.5)},{Y(1.1)} {X(.5)},{Y(1.5)} {X(.4)},{Y(1.42)} C{X(.24)},{Y(1.24)} {X(.03)},{Y(1.06)} {X(.02)},{Y(.74)} Z")
    return out
