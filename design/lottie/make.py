#!/usr/bin/env python3
"""Raat's animations, drawn in code in the blanket's colours, written as Lottie files.

    python3 design/lottie/make.py            writes every animation next to this file
    python3 design/lottie/make.py welcome    writes one

The same file plays in the web app (lottie-web) and on Android (lottie-compose). Nothing here is traced from
anyone else's artwork.
"""
import math, os, random, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from lottie import *  # noqa: E402,F403

HERE = os.path.dirname(os.path.abspath(__file__))
CX, CY, R = 200, 204, 180          # the round window every animation sits in
SKIN, SKIN2, CLAY = "#B87A4B", "#8E5A36", "#B5562E"


def window():
    return look(circle(CX, CY, R), fill="fir", name="window")


def night(rnd, until, stars=6, moon=(296, 92), periods=(40, 60, 120)):
    """Moon and twinkling stars, for the sky part of a window. Each twinkle repeats in a length that fits the loop."""
    out = []
    spots = [(110, 86), (154, 54), (238, 50), (342, 156), (70, 168), (196, 36), (128, 132), (330, 214)][:stars]
    for n, (x, y) in enumerate(spots):
        period = rnd.choice(periods)
        out.append(look(sparkle(5 + rnd.random() * 3), fill="wool", op=80, p=(x, y),
                        s=loop(period, [(0, [55, 55]), (period / 2, [110, 110])], rnd.randrange(period), until)))
    if moon:
        x, y = moon
        out.append(look(circle(x, y, 22), fill="wool", op=92, name="moon"))
        out.append(look(circle(x + 12, y - 7, 19), fill="fir", name="moon shadow"))
    return out


def welcome():
    """Someone out in the cold; a blanket comes down over their shoulders; they warm up with chai."""
    L0, OP = 36, 156                      # intro, then a loop from L0 to OP
    rnd = random.Random(7)

    sky = layer("sky", window(), *night(rnd, OP),
                look(ell(206, 342, 250, 22), fill="pine", op=60, name="shadow"), op=OP)

    def shiver(x=0, y=0, until=18):
        """Shaking with cold until the blanket lands."""
        return keys(*[(t, [x + ((2 if (t // 2) % 2 else -2) if t < until else 0), y]) for t in range(0, until + 2, 2)], ease="linear")

    trousers = "#7A5A48"
    under = layer("before the blanket", group(
                  look("M196,318 L244,248 L250,324", line=trousers, lk=-.2, width=30, p=(-14, 4), name="far leg"),
                  look("M178,320 L252,244 L262,322", line=trousers, width=32, name="near leg"),
                  look("M190,158 C166,170 152,222 156,300 C157,324 164,338 182,338 L210,338 C210,300 220,262 236,236 "
                       "C242,210 236,176 224,162 C212,154 200,153 190,158 Z", fill="lichen", name="kurta"),
                  look("M226,178 C234,192 236,200 238,208", line="lichen", lk=-.15, width=18, name="arm"),
                  p=shiver()), op=OP)

    S = ("M203,78 C228,78 248,96 250,122 C252,142 262,160 276,190 C290,222 300,270 304,316 C305,332 296,340 280,340 "
         "L130,340 C114,340 106,330 108,316 C112,262 126,214 144,178 C154,158 160,140 160,122 C160,98 178,78 203,78 Z")
    front = "M218,150 C228,176 234,200 242,228 C252,262 260,296 268,344"
    diamonds = [x for x in range(92, 330, 28)]
    blanket = layer(
        "blanket",
        look(S, fill="haldi", name="wool"),
        look("M90,60 L170,60 C150,120 136,200 140,345 L90,345 Z", fill="haldi", fk=-.13, name="shade"),
        look(zigzag(96, 316, 92, 10, 3), line="haldi", lk=-.4, width=1.4, lop=38, rep=repeat(17, 0, 12), name="knit"),
        look(rect(205, 288, 240, 4), fill="madder"),
        look(rect(205, 307, 240, 30), fill="rani", name="band"),
        look("".join(f"M{x},295 L{x + 12},307 L{x},319 L{x - 12},307 Z " for x in diamonds), fill="madder"),
        look("".join(f"M{x},302 L{x + 5},307 L{x},312 L{x - 5},307 Z " for x in diamonds), fill="wool"),
        look(rect(205, 325, 240, 4), fill="wool"),
        look(rect(205, 332, 240, 3), fill="madder"),
        look(zigzag(96, 316, 296, 10, 3), line="madder", width=1.2, lop=30, rep=repeat(2, 0, 16)),
        look(front, line="haldi", lk=-.35, width=7, lop=45, p=(7, 0), name="overlap"),
        look(front, line="rani", width=12, name="border"),
        look(front, line="wool", width=3, dash=(2, 9), name="embroidery"),
        look(ell(205, 122, 78, 80), fill="haldi", fk=-.38, name="hood"),
        look(ell(205, 122, 80, 82), line="rani", width=6),
        # A short drop, fading in as it comes, so it never shows outside the round window.
        op=OP, mask=S, a=(205, 340, 0), o=keys((0, 0), (5, 0), (11, 100)),
        p=keys((0, [205, 282, 0], "in"), (17, [205, 346, 0], "soft"), (23, [205, 336, 0]), (30, [205, 340, 0])),
        s=keys((0, [96, 106, 100]), (17, [108, 90, 100], "soft"), (23, [97, 104, 100]), (30, [100, 100, 100])))

    def calm(a, b):
        """Opacity: there while cold, gone once warm (a), or the other way round (b)."""
        return keys((20, a), (26, b))

    breath = [look(ell(0, 0, 10), fill="wool", op=keys((t0, 0), (t0 + 3, 60), (t0 + 12, 0)),
                   p=keys((t0, [236, 142]), (t0 + 12, [258, 128])), s=keys((t0, [60, 60]), (t0 + 12, [180, 180])))
              for t0 in (0, 8)]
    steam = [look("M0,0 C-6,-10 6,-18 0,-28 C-6,-38 4,-44 0,-52", line="wool", width=3, cap=2,
                  cut=trim(0, loop(120, [(0, 0), (40, 100, "hold")], ph, OP), 0),
                  lop=loop(120, [(0, 0), (25, 70), (80, 0)], ph, OP),
                  p=loop(120, [(0, [x, 180]), (80, [x, 160], "hold")], ph, OP))
             for x, ph in ((232, 0), (242, 40), (251, 80))]
    face = group(
        look("M174,120 C170,96 186,80 206,82 C226,82 242,96 238,116 C230,104 216,100 204,104 C194,100 182,106 178,124 Z", fill="#1E1513"),
        look(ell(178, 128, 10, 14), fill=SKIN, fk=-.08),
        look(ell(214, 124, 4, 5) + ell(230, 123, 4, 5), fill="kohl", op=calm(100, 0), name="eyes open"),
        look("M209,124 Q214,128 219,124 M226,123 Q231,127 235,123", line="kohl", width=2.2, lop=calm(0, 100), name="eyes shut"),
        look("M224,140 L227,138 L230,140 L233,138", line="kohl", width=2, lop=calm(100, 0), name="cold mouth"),
        look("M222,138 Q227,143 232,138", line="kohl", width=2.2, lop=calm(0, 100), name="smile"),
        look(ell(212, 134, 10, 6) + ell(234, 133, 8, 6), fill="rani", op=keys((22, 0), (40, 60))),
        name="face")
    head = group(look(ell(206, 122, 62, 66), fill=SKIN), face, name="head",
                 a=(205, 150), p=shiver(205, 150),
                 r=loop(120, [(0, 0), (60, 3)], L0, OP))
    shoe = "M248,322 C248,312 260,308 270,312 L294,322 C302,326 300,338 290,338 L254,338 C249,338 248,330 248,322 Z"
    shoes = [group(look(shoe, fill="kohl", fk=k), look("M250,334 L298,334", line="wool", width=3, lop=70), p=(dx, dy))
             for dx, dy, k in ((-22, 2, -.2), (0, 0, 0))]
    cup = group(
        look("M226,184 L254,184 L250,214 L230,214 Z", fill=CLAY),
        look(ell(240, 184, 28, 7), fill=CLAY, fk=-.25),
        look(ell(240, 185, 23, 4), fill="#C98A55"),
        look(ell(226, 206, 18, 16), fill=SKIN, name="hand"),
        look(ell(254, 206, 16, 16), fill=SKIN, fk=-.06, name="hand"),
        look("M216,198 C222,192 232,194 236,200 M246,200 C252,194 262,194 266,200", line="haldi", lk=-.15, width=6,
             lop=keys((16, 0), (20, 100)), name="cuffs"),
        name="chai", p=shiver())
    top = layer("in front", *shoes, cup, *steam, head, *breath, op=OP)
    return animation("welcome", OP, sky, under, blanket, top, markers=[("intro", 0, L0), ("loop", L0, OP - L0)])


def permissions():
    """A phone: a pin drops on the map and pulses (location), then a card arrives and the bell rings (notifications)."""
    OP = 120
    rnd = random.Random(3)
    sky = layer("sky", window(), *night(rnd, OP, stars=5, moon=None), op=OP)
    grid = "".join(f"M{x},102 L{x},318 " for x in range(145, 260, 22)) + "".join(f"M134,{y} L266,{y} " for y in range(112, 318, 22))
    pin = "M0,0 C-6,-10 -18,-20 -18,-34 C-18,-44 -10,-52 0,-52 C10,-52 18,-44 18,-34 C18,-20 6,-10 0,0 Z"
    at = (204, 236)
    rings = [look(ell(*at, 60), line="rani", width=3, lop=keys((t, 0), (t + 1, 80), (t + 40, 0)),
                  a=at, p=at, s=keys((t, [20, 20]), (t + 40, [170, 170]), ease="out")) for t in (32, 50, 68)]
    phone = layer(
        "phone",
        look(rect(200, 210, 150, 252, 28), fill="wool", fk=-.04, name="body"),
        look(rect(200, 210, 134, 222, 18), fill="pine", name="screen"),
        look(grid, line="lichen", width=1.2, lop=16),
        look("M134,262 C170,250 224,272 266,244 M192,102 C198,170 176,248 186,318", line="seam", width=10, name="roads"),
        look(rect(200, 106, 36, 6, 3), fill="fir", name="speaker"),
        look(ell(at[0], at[1] + 2, 26, 8), fill="kohl", op=keys((6, 0), (20, 50), (104, 50), (114, 0)),
             a=at, p=at, s=keys((6, [30, 30]), (20, [100, 100]))),
        *rings,
        group(look(pin, fill="rani"), look(ell(0, -34, 14), fill="wool"),
              p=keys((0, [at[0], at[1] - 70], "in"), (20, list(at)), (114, list(at))),
              s=keys((0, [90, 110]), (20, [118, 84]), (26, [94, 106]), (32, [100, 100]), (104, [100, 100]), (114, [40, 40])),
              o=keys((4, 0), (10, 100), (106, 100), (114, 0)), name="pin"),
        group(look(rect(200, 140, 118, 44, 11), fill="wool"),
              look(ell(160, 140, 18), fill="rani"),
              look(rect(206, 133, 66, 6, 3), fill="kohl", op=70), look(rect(196, 147, 46, 5, 2.5), fill="kohl", op=35),
              p=keys((50, [0, -18], "back"), (62, [0, 0]), (100, [0, 0]), (112, [0, -10])),
              o=keys((50, 0), (58, 100), (100, 100), (110, 0)), name="card"),
        op=OP)
    t0 = 58
    wiggle = [(t0, 0)] + [(t0 + 4 + 4 * n, a) for n, a in enumerate([-20, 16, -12, 8, -4, 0])]
    bell = layer(
        "bell",
        group(look("M-26,-10 Q-33,0 -26,10 M26,-10 Q33,0 26,10", line="haldi", width=3,
                   lop=keys((t0, 0), (t0 + 2, 100), (t0 + 22, 100), (t0 + 30, 0))),
              look("M-16,8 C-16,-6 -12,-18 0,-18 C12,-18 16,-6 16,8 L20,14 L-20,14 Z", fill="haldi"),
              look(ell(0, 18, 9), fill="haldi", fk=-.3), look(ell(0, -20, 7), fill="haldi"),
              look(ell(13, -12, 11), fill="rani", s=keys((t0, [0, 0]), (t0 + 6, [100, 100], "back"), (106, [100, 100]), (114, [0, 0])),
                   a=(13, -12), p=(13, -12)),
              a=(0, -20), p=(268, 92), r=keys(*wiggle), s=keys((t0 - 8, [0, 0], "back"), (t0, [100, 100]), (106, [100, 100]), (116, [0, 0]))),
        op=OP)
    return animation("permissions", OP, sky, phone, bell)


def waiting():
    """Waiting for the NGO: a blanket being knitted, a row at a time, into a basket, under the moon."""
    OP = 120
    rnd = random.Random(11)
    sky = layer("sky", window(), *night(rnd, OP, stars=6, moon=(106, 96)), op=OP)
    colours = ["rani", "tangerine", "wool", "sky", "tangerine", "rani"]
    sw, row, top = 23, 17, 118
    xs = [200 - sw * 2.5 + c * sw for c in range(6)]
    y0 = 131

    def stitch_at(x, y, colour, **t):
        left, right = stitch(x, y, sw, row)
        return group(look(rect(x, y + 3, sw, row * .8), fill=colour, fk=-.45),
                     look(left, fill=colour, line=colour, lk=-.5, width=1.1, lop=70),
                     look(right, fill=colour, fk=-.1, line=colour, lk=-.5, width=1.1, lop=70), **t)

    pops = [10 + 14 * c for c in range(6)]
    columns = [group(stitch_at(x, y0 + row, c), name="column") for x, c in zip(xs, colours)]
    for col in columns:      # every finished row, as copies down the column
        col["it"].insert(len(col["it"]) - 1, repeat(8, 0, row))
        col["np"] += 1
    new_row = [stitch_at(x, y0, c, a=(x, y0), p=(x, y0), s=keys((t, [0, 0], "back"), (t + 8, [100, 100]), (119, [100, 100]))) for x, c, t in zip(xs, colours, pops)]
    fabric = group(*new_row, *columns, p=keys((0, [0, 0]), (94, [0, 0]), (112, [0, row]), (119.9, [0, row], "hold")), name="fabric")

    tip = [(t, [x, top + 10]) for t, x in zip(pops, xs)]
    needle_keys = [(0, [xs[0] - 8, top + 6])] + tip + [(96, [xs[-1] + 6, top + 6]), (118, [xs[0] - 8, top + 6])]
    ball = (262, 240)

    def strand(x, y):
        return f"M{ball[0] - 8},{ball[1] - 20} C{ball[0] - 30},{ball[1] - 70} {x + 30},{y + 40} {x},{y}"
    basket = "M110,252 L290,252 L276,324 C274,332 268,336 260,336 L140,336 C132,336 126,332 124,324 Z"
    straw = "#C9A15B"
    knitting = layer(
        "knitting",
        fabric,
        look(f"M112,{top + 2} L292,{top - 6}", line="wool", width=5, name="needle"), look(ell(296, top - 6, 13), fill="haldi"),
        look(ell(*ball, 50), fill="rani", name="ball"),
        group(look("M-18,-8 C-6,-20 12,-18 20,-6 M-22,4 C-8,-8 12,-8 22,6 M-16,14 C-4,4 10,6 18,16", line="madder", width=2.4, lop=60),
              p=ball, r=keys((0, 0), (119.9, -360), ease="linear")),
        {"ty": "gr", "nm": "yarn", "it": morph(*[(t, strand(*v)) for t, v in needle_keys]) +
         [{"ty": "st", "c": prop(rgb("rani")), "o": prop(100), "w": prop(2.5), "lc": 2, "lj": 2, "ml": 4}, tr()], "np": 2},
        group(look("M0,0 L64,-70", line="wool", width=5), look(ell(66, -72, 13), fill="haldi"),
              p=keys(*needle_keys), r=loop(12, [(0, 4), (6, -4)], 0, OP, ease="soft"), name="needle"),
        look(basket, fill=straw, name="basket"),
        look(zigzag(118, 286, 270, 12, 4), line=straw, lk=-.35, width=2.5, rep=repeat(4, 0, 15)),
        look(rect(200, 254, 188, 14, 7), fill=straw, fk=.12, name="rim"),
        op=OP)
    return animation("waiting", OP, sky, knitting)


def searching():
    """Raat asking: rings go out from the report and three volunteers nearby light up, the far ones do not."""
    OP = 90
    rnd = random.Random(5)
    cx, cy = CX, CY

    def chord(x=None, y=None):
        if x is not None:
            h = (R * R - (x - cx) ** 2) ** .5
            return f"M{x},{cy - h} L{x},{cy + h} "
        h = (R * R - (y - cy) ** 2) ** .5
        return f"M{cx - h},{y} L{cx + h},{y} "
    grid = "".join(chord(x=x) for x in range(cx - 160, cx + 161, 32)) + "".join(chord(y=y) for y in range(cy - 160, cy + 161, 32))
    near = [(118, 150), (300, 176), (236, 306)]
    far = [(74, 262), (312, 96), (168, 62), (330, 268)]
    reach = 128

    def hit(x, y):
        d = ((x - cx) ** 2 + (y - cy) ** 2) ** .5
        return round((d - 14) / (reach - 14) * 45)
    diamond = "M0,-11 L11,0 L0,11 L-11,0 Z"
    asked = []
    for x, y in near:
        h = hit(x, y)
        asked.append(look(diamond, fill=loop(45, [(0, rgb("lichen")), (h, rgb("lichen")), (h + 3, rgb("haldi")), (h + 16, rgb("lichen"))], 0, OP),
                          p=(x, y), s=loop(45, [(0, [100, 100]), (h, [100, 100]), (h + 4, [140, 140], "back"), (h + 14, [100, 100])], 0, OP)))
    lines = "".join(f"M{cx},{cy} L{x},{y} " for x, y in near)
    map_ = layer(
        "map",
        window(), *night(rnd, OP, stars=4, moon=None, periods=(30, 45, 90)),
        look(grid, line="lichen", width=1.2, lop=14),
        look(lines, line="wool", width=2, dash=(4, 7), lop=loop(90, [(0, 0), (20, 0), (34, 55), (74, 55)], 0, OP),
             cut=trim(0, loop(90, [(0, 0), (20, 0), (40, 100), (80, 100, "hold")], 0, OP))),
        *[look(diamond, fill="lichen", op=55, p=xy) for xy in far],
        *[look(ell(cx, cy, 2 * reach), line="wool", width=2.5, lop=loop(45, [(0, 70), (45 - 1, 0, "hold")], ph, OP),
               a=(cx, cy), p=(cx, cy), s=loop(45, [(0, [10, 10], "linear"), (44, [100, 100], "hold")], ph, OP)) for ph in (0,)],
        *asked,
        look(ell(cx, cy, 34), fill="wool", op=loop(45, [(0, 30), (22, 10)], 0, OP), s=loop(45, [(0, [80, 80]), (22, [120, 120])], 0, OP), a=(cx, cy), p=(cx, cy)),
        look(ell(cx, cy, 18), fill="wool"),
        op=OP)
    return animation("searching", OP, map_)


def coming():
    """A volunteer on the way, a folded blanket in their arms, breath in the cold, street lamps going by."""
    OP, T = 60, 30
    rnd = random.Random(9)
    ground = 334
    speed = 4
    lamps = []
    for x in (120, 360, 600):
        lamps.append(group(look(f"M{x},{ground} L{x},150 L{x + 20},150", line="seam", lk=.25, width=5, cap=1),
                           look(ell(x + 20, 158, 90), fill="haldi", op=6), look(ell(x + 20, 158, 46), fill="haldi", op=10),
                           look(ell(x + 20, 158, 16, 11), fill="haldi")))
    street = layer("street", window(), *night(rnd, OP, stars=5, moon=(300, 84), periods=(30, 60)),
                   group(*lamps, p=keys((0, [0, 0]), (OP, [-speed * OP, 0]), ease="linear")),
                   look(f"M0,{ground + 4} L400,{ground + 4}", line="wool", width=3, lop=30, dash=(18, 22, keys((0, 0), (OP, speed * OP), ease="linear"))),
                   op=OP, mask=circle(CX, CY, R))

    def thigh(u):
        return -22 * math.cos(2 * math.pi * u)

    def shin(u):
        return 4 + (55 * math.sin(math.pi * (u - .5) / .5) if u >= .5 else 0)

    def bob(u):
        return 3 * math.cos(4 * math.pi * u)
    hip = (192, 252)
    trousers, jacket = "#D8C9AE", "rani"

    def leg(phase, k):
        def f(fn):
            return lambda u: fn((u + phase) % 1)
        foot = group(look("M-8,74 C-8,68 0,66 6,68 L20,72 C26,74 26,82 20,82 L-8,82 Z", fill="kohl", fk=k),
                     a=(0, 78), p=(0, 78), r=wave(T, lambda u: -(thigh((u + phase) % 1) + shin((u + phase) % 1)) * .8, until=OP))
        lower = group(look("M0,40 L0,76", line=trousers, lk=k, width=16), foot,
                      a=(0, 40), p=(0, 40), r=wave(T, f(shin), until=OP))
        return group(look("M0,0 L0,40", line=trousers, lk=k, width=17), lower,
                     p=wave(T, lambda u: [hip[0], hip[1] + bob(u)], until=OP), r=wave(T, f(thigh), until=OP))
    bundle = group(
        group(look("M200,224 L198,236 M205,225 L204,238 M210,225 L210,237 M215,225 L216,236", line="haldi", lk=-.1, width=2.6),
              a=(208, 224), p=(208, 224), r=wave(T, lambda u: 12 * math.sin(2 * math.pi * u), until=OP), name="tassels"),
        look(rect(230, 218, 66, 15, 7.5), fill="haldi", fk=-.14),
        look(rect(228, 205, 66, 15, 7.5), fill="sky"),
        look("".join(f"M{x},199 L{x + 6},205 L{x},211 L{x - 6},205 Z " for x in range(205, 256, 13)), fill="madder"),
        look(rect(230, 192, 64, 15, 7.5), fill="haldi"),
        look(zigzag(202, 258, 190, 8, 3), line="wool", width=1.6, lop=80),
        name="blanket")
    breath = look(ell(0, 0, 12), fill="wool", op=loop(T, [(0, 0), (4, 55), (24, 0)], 0, OP),
                  p=loop(T, [(0, [230, 156]), (24, [264, 144], "hold")], 0, OP), s=loop(T, [(0, [40, 40]), (24, [160, 160], "hold")], 0, OP))
    body = group(
        group(look("M184,174 C170,178 160,172 150,180", line="tangerine", width=9),
              a=(184, 174), p=(184, 174), r=wave(T, lambda u: 8 * math.sin(2 * math.pi * u), until=OP), name="scarf end"),
        look("M178,186 C176,174 186,168 198,168 C212,168 220,176 220,188 L222,250 C222,258 216,262 208,262 L184,262 "
             "C176,262 172,256 172,248 Z", fill=jacket, name="jacket"),
        look(rect(198, 172, 36, 11, 5), fill="tangerine", name="scarf"),
        look(ell(202, 146, 46, 48), fill=SKIN2, name="head"),
        look(ell(190, 150, 9, 12), fill=SKIN2, fk=-.15),
        look("M178,146 C178,126 188,116 202,116 C216,116 226,126 226,144 Z", fill="haldi", name="cap"),
        look(rect(202, 142, 50, 9, 4.5), fill="haldi", fk=-.2),
        look(ell(203, 113, 14), fill="wool"),
        look(ell(214, 150, 5), fill="kohl"),
        look("M210,159 Q216,163 221,158", line="kohl", width=2.2),
        look("M200,184 L204,222 L246,226", line=jacket, lk=-.12, width=14),
        bundle,
        look(ell(252, 224, 12, 11), fill=SKIN2),
        breath,
        p=wave(T, lambda u: [0, bob(u)], until=OP), name="body")
    walker = layer("walker", leg(.5, -.25), body, leg(0, 0), op=OP, a=(196, ground, 0), p=(190, ground, 0), s=(116, 116, 100))
    return animation("coming", OP, street, walker)


def helped():
    """Helped: yarn runs off the ball into a heart, the heart is knitted in, a little sparkle. Plays once."""
    OP = 90
    rnd = random.Random(2)
    heart = ("M204,270 C150,232 112,198 112,154 C112,122 136,100 162,100 C182,100 196,112 204,128 "
             "C212,112 226,100 246,100 C272,100 296,122 296,154 C296,198 258,232 204,270")
    yarn = "M118,292 C150,306 186,292 204,270 C150,232 112,198 112,154 C112,122 136,100 162,100 C182,100 196,112 204,128 " \
           "C212,112 226,100 246,100 C272,100 296,122 296,154 C296,198 258,232 204,270"
    sky = layer("sky", window(), *night(rnd, OP, stars=6, moon=None), op=OP)
    rows = list(range(262, 96, -12))
    pulse = keys((60, [100, 100, 100]), (66, [107, 107, 100]), (74, [100, 100, 100]))
    knit = layer("knitted heart",
                 *[group(look(rect(204, y, 200, 12), fill="rani", fk=.12), look(zigzag(100, 308, y - 3, 10, 3), line="madder", width=1.3, lop=35),
                         o=keys((40 + n * 1.3, 0), (44 + n * 1.3, 100))) for n, y in enumerate(rows)],
                 op=OP, mask=heart + " Z", a=(204, 190, 0), p=(204, 190, 0), s=pulse)
    line = layer("yarn",
                 look(yarn, line="rani", width=10, cut=trim(0, keys((4, 0), (46, 100)))),
                 look(yarn, line="wool", width=2, lop=40, dash=(2, 8), cut=trim(0, keys((4, 0), (46, 100)))),
                 op=OP, a=(204, 190, 0), p=(204, 190, 0), s=pulse)
    ball = layer("ball",
                 group(look(ell(0, 0, 44), fill="rani"),
                       look("M-16,-8 C-6,-18 10,-16 18,-6 M-20,4 C-8,-6 10,-6 20,6 M-14,13 C-4,4 8,6 16,14", line="madder", width=2.2, lop=60),
                       p=(108, 304), r=keys((4, 0), (46, -220)), s=keys((4, [100, 100]), (46, [66, 66]))),
                 op=OP)
    sparks = []
    for n in range(8):
        a = n * math.pi / 4 + math.pi / 8
        x, y = 204 + 150 * math.cos(a), 190 + 130 * math.sin(a)
        sparks.append(look(sparkle(9 if n % 2 else 6), fill="haldi" if n % 2 else "wool",
                           p=keys((58, [204 + 110 * math.cos(a), 190 + 95 * math.sin(a)]), (72, [x, y])),
                           s=keys((58, [0, 0], "back"), (66, [100, 100]), (78, [100, 100]), (88, [0, 0])),
                           r=keys((58, 0), (88, 90))))
    return animation("helped", OP, sky, knit, line, ball, layer("sparkle", *sparks, op=OP), markers=[("once", 0, OP)])


# Permission scenes. One file each, three parts: "ask" loops while the question is open, then "yes" or "no"
# plays once and holds. The parts sit apart on the timeline, so a held last frame never shows the next part.
ASK, YES, NO = (0, 60), (60, 46), (110, 46)
P_OP = 160


def shown(a, b, fade=4):
    """Opacity keys: hidden, in from frame a, out at frame b."""
    return keys((0, 0), (a, 0), (a + fade, 100), (b - 1, 100, "hold"), (b, 0))


def tick(x, y, at):
    """The haldi tick that says it worked, popping in at frame [at] of the yes part."""
    return group(look(circle(0, 0, 21), fill="haldi"), look("M-9,1 L-3,8 L10,-7", line="kohl", width=4.5),
                 p=(x, y), s=keys((0, [0, 0]), (at, [0, 0], "back"), (at + 10, [100, 100]), (106, [100, 100], "hold"), (110, [0, 0])),
                 name="tick")


def type_box(y=322, w=210):
    """No: a box to type in slides up, and a line of text is typed into it. Said in words beside it."""
    text = trim(0, keys((0, 0), (124, 0), (146, 100)))
    x0 = -w / 2 + 22
    return group(look(rect(0, 0, w, 48, 15), fill="wool"),
                 look(f"M{x0},0 L{x0 + 86},0", line="kohl", width=5, lop=55, cut=text),
                 look(rect(0, 0, 3, 24, 1.5), fill="rani", p=keys((0, [x0 - 2, 0]), (124, [x0 - 2, 0]), (146, [x0 + 90, 0])),
                      o=keys((0, 100), (148, 100, "hold"), (151, 0, "hold"), (154, 100))),
                 p=keys((0, [200, y + 50]), (112, [200, y + 50], "out"), (124, [200, y])), o=shown(112, P_OP + 1), name="type box")


def cut_line(x0, y0, x1, y1, at):
    """No: a slash drawn across, a wool line on a pine edge."""
    d = f"M{x0},{y0} L{x1},{y1}"
    grow = trim(0, keys((0, 0), (at, 0), (at + 10, 100)))
    return group(look(d, line="pine", width=13, cut=grow), look(d, line="wool", width=6, cut=trim(0, keys((0, 0), (at, 0), (at + 10, 100)))),
                 name="slash")


def sampled(period, ph, f, until=P_OP, step=2, hidden=None):
    """Keys for a cycle that repeats in the ask part only (frames 0 to [period], which the ask marker loops):
    f(u) for u in [0, 1) of a pass that starts at [ph]; [hidden] after the ask part, so it never shows in yes or no."""
    ks = [(t, f(((t - ph) % period) / period)) for t in range(0, period + 1, step)]
    if hidden is not None:
        ks += [(period + 1, hidden)]
    return keys(*ks, ease="linear")


def glow(x, y, d, colour="wool"):
    """A soft light behind the scene's subject, breathing while it asks and gone after."""
    return [look(ell(x, y, d * k), fill=colour, op=sampled(60, 0, lambda u, k=k: (5 + 6 * (1 - math.cos(2 * math.pi * u)) / 2) * (1.4 - k), hidden=0))
            for k in (1, .72)]


def burst(cx, cy, at, n=10, r0=30, r1=128):
    """Yes: sparkles fly out from the subject and fade."""
    out = []
    for k in range(n):
        a = k * 2 * math.pi / n + .3
        r = r1 * (1 if k % 2 else .8)
        x0, y0, x1, y1 = cx + r0 * math.cos(a), cy + r0 * math.sin(a), cx + r * math.cos(a), cy + r * math.sin(a)
        out.append(look(sparkle(8 if k % 2 else 5.5), fill=("haldi", "wool", "rani")[k % 3],
                        p=keys((0, [x0, y0]), (at, [x0, y0], "out"), (at + 18, [x1, y1])),
                        s=keys((0, [0, 0]), (at, [0, 0], "back"), (at + 6, [110, 110]), (at + 18, [0, 0])),
                        r=keys((0, 0), (at, 0), (at + 18, 120))))
    return out


def ripple(x, y, w, h, at, colour="rani", width=3, grow=3.2, life=26):
    """A ring that spreads out flat from a point and fades."""
    return look(ell(x, y, w, h), line=colour, width=width, lop=keys((0, 0), (at, 0, "hold"), (at + 1, 90), (at + life, 0)),
                a=(x, y), p=(x, y), s=keys((0, [30, 30]), (at, [30, 30], "out"), (at + life, [100 * grow, 100 * grow])))


def location():
    """Location. Ask: over a folded paper map, a pin hovers and a ring searches the spot below it. Yes: it dips,
    drops and lands with a squash, rings spread over the map, sparkles, a tick. No: it greys and tips over,
    and a box to type the place slides up."""
    rnd = random.Random(5)
    sky = layer("sky", window(), *night(rnd, P_OP, stars=5, moon=(104, 96), periods=(30, 60)), op=P_OP)
    top, bottom = 194, 292

    def at(u, v):
        half = 108 + 34 * v
        return 200 + (u - .5) * 2 * half, top + (bottom - top) * v

    def quad(u0, u1, v0=0, v1=1):
        pts = [at(u0, v0), at(u1, v0), at(u1, v1), at(u0, v1)]
        return "M" + " L".join(f"{x:.1f},{y:.1f}" for x, y in pts) + " Z"

    def line_(f, n=24):
        return "M" + " L".join("{:.1f},{:.1f}".format(*at(*f(k / n))) for k in range(n + 1))
    spot = at(.5, .56)
    up = [spot[0], spot[1] - 74]
    pin = "M0,0 C-7,-12 -22,-24 -22,-41 C-22,-54 -12,-63 0,-63 C12,-63 22,-54 22,-41 C22,-24 7,-12 0,0 Z"
    dim = keys((0, 100), (110, 100), (128, 55))
    board = layer(
        "map",
        look(ell(200, 302, 290, 26), fill="pine", op=55, name="map shadow"),
        look(quad(0, 1, 1, 1.09), fill="wool", fk=-.35, op=dim, name="edge"),
        *[look(quad(k / 3, (k + 1) / 3), fill="wool", fk=(-.04, -.13, -.06)[k], op=dim, name="panel") for k in range(3)],
        look(line_(lambda u: (u, .2 + .08 * math.sin(u * 5))), line="sky", width=7, lop=keys((0, 70), (110, 70), (128, 30)), name="river"),
        look(line_(lambda u: (u, .66 - .3 * u + .06 * math.sin(u * 9))), line="seam", width=8, lop=keys((0, 45), (110, 45), (128, 20)), name="road"),
        look(line_(lambda u: (.3 + .14 * u + .03 * math.sin(u * 7), u)), line="seam", width=6, lop=keys((0, 45), (110, 45), (128, 20)), name="lane"),
        look(ell(*at(.8, .78), 46, 18), fill="lichen", op=keys((0, 80), (110, 80), (128, 35)), name="park"),
        look(ell(*at(.16, .86), 30, 12), fill="lichen", op=keys((0, 60), (110, 60), (128, 25))),
        # Ask: a ring searches the spot, twice a loop.
        *[look(ell(*spot, 60, 20), line="rani", width=3,
               lop=sampled(60, ph, lambda u: 85 * (1 - u) if u < .66 else 0, hidden=0),
               a=spot, p=spot, s=sampled(60, ph, lambda u: [40 + 150 * min(u, .66), 40 + 150 * min(u, .66)], hidden=[40, 40]))
          for ph in (0, 30)],
        look(ell(spot[0], spot[1] + 2, 40, 12), fill="kohl", op=keys((0, 30), (106, 30, "hold"), (110, 30), (126, 0)),
             a=spot, p=spot,
             s=keys((0, [70, 70]), (30, [48, 48]), (60, [70, 70]), (64, [60, 60]), (72, [110, 110]), (75, [125, 100]), (82, [100, 100]),
                    (106, [100, 100], "hold"), (110, [70, 70])), name="pin shadow"),
        ripple(*spot, 80, 26, 72), ripple(*spot, 80, 26, 80, width=2.4), ripple(*spot, 80, 26, 88, colour="haldi", width=2),
        op=P_OP)
    marker = layer(
        "pin",
        *glow(up[0], up[1] - 40, 120),
        group(look(pin, fill=keys((0, rgb("rani")), (110, rgb("rani")), (128, rgb("seam")))),
              look(pin, line="kohl", width=2.4, lop=30),
              look(ell(0, -41, 17), fill=keys((0, rgb("wool")), (110, rgb("wool")), (128, rgb("lichen")))),
              look("M-12,-50 C-8,-56 -2,-58 4,-58", line="wool", width=3, lop=keys((0, 55), (110, 55), (124, 0)), name="shine"),
              p=keys((0, up), (30, [up[0], up[1] - 14]), (60, up), (64, [up[0], up[1] - 10], "in"), (72, list(spot)),
                     (106, list(spot), "hold"), (110, up), (126, [up[0] - 8, up[1] + 30], "in"), (140, [spot[0] - 44, spot[1] + 2])),
              s=keys((0, [136, 140]), (30, [130, 146]), (60, [136, 140]), (64, [130, 148]), (72, [130, 148]), (75, [170, 108]),
                     (81, [124, 152]), (87, [140, 136]), (92, [138, 138]), (106, [138, 138], "hold"), (110, [136, 140])),
              r=keys((0, -4), (30, 4), (60, -4), (64, 0), (110, 0), (126, -12, "in"), (140, -78), (146, -70), (150, -76)), name="pin"),
        *burst(spot[0], spot[1] - 44, 74),
        tick(272, 118, 82), op=P_OP)
    return animation("location", P_OP, sky, board, marker, layer("type", type_box(), op=P_OP),
                     markers=[("ask", *ASK), ("yes", *YES), ("no", *NO)])


def voice():
    """The microphone. Ask: sound waves roll out from it, the mic breathing. Yes: its grille lights up, a voice
    level dances either side, sparkles, a tick. No: it greys, a slash goes across, and a box to type in slides up."""
    rnd = random.Random(6)
    sky = layer("sky", window(), *night(rnd, P_OP, stars=5, moon=None, periods=(30, 60)), op=P_OP)
    c = (200, 172)
    body = keys((0, rgb("wool")), (110, rgb("wool")), (124, rgb("lichen")))
    grille = keys((0, rgb("kohl")), (60, rgb("kohl")), (68, rgb("rani")), (106, rgb("rani"), "hold"), (110, rgb("kohl")))
    fade = keys((0, 100), (110, 100), (124, 55))
    breathe = keys((0, [100, 100]), (30, [104, 104]), (60, [100, 100]), (64, [92, 108]), (70, [106, 96]), (76, [100, 100]))
    mic = layer(
        "mic",
        *glow(c[0], c[1] + 6, 170, "rani"),
        group(look("M146,184 C146,250 254,250 254,184", line="wool", width=10, lop=fade, name="cradle"),
              look("M200,250 L200,284 M168,290 L232,290", line="wool", width=10, lop=fade, name="stand"),
              look(rect(200, 166, 74, 124, 37), fill=body, op=fade, name="body"),
              look(rect(200, 166, 74, 124, 37), line="kohl", width=2.4, lop=25),
              *[look(f"M178,{y} L222,{y}", line=grille, width=4.5, lop=45) for y in (132, 146, 160, 174)],
              look("M176,120 C178,110 186,106 194,105", line="wool", width=4, lop=keys((0, 0), (60, 0), (66, 70), (106, 70, "hold"), (110, 0)), name="shine"),
              a=(200, 290), p=(200, 290), s=breathe),
        op=P_OP)
    waves = []
    for side in (-1, 1):
        for ph in (0, 20, 40):
            d = f"M{200 + side * 50},{126} Q{200 + side * 74},{172} {200 + side * 50},{218}"
            waves.append(look(d, line="rani", width=5,
                              lop=sampled(60, ph, lambda u: 90 * math.sin(math.pi * u) if u < 1 else 0, hidden=0),
                              a=c, p=c, s=sampled(60, ph, lambda u: [80 + 90 * u, 80 + 50 * u], hidden=[100, 100])))
    bars = []
    for side in (-1, 1):
        for n in range(4):
            x = 200 + side * (60 + n * 15)
            rnd2 = random.Random(n * 7 + (side > 0))
            hs = [rnd2.choice((24, 40, 58, 74, 34, 66)) * (1 - n * .14) for _ in range(8)]
            bars.append(look(rect(x, c[1], 9, 40, 4.5), fill="rani" if n % 2 == 0 else "haldi", o=shown(64, 107), a=(x, c[1]), p=(x, c[1]),
                             s=keys(*[(64 + 5 * i, [100, h * 2.3]) for i, h in enumerate(hs)], (106, [100, 30]))))
    marks = layer("sound", *waves, *bars, *burst(200, 160, 68), tick(268, 104, 80), cut_line(146, 100, 256, 266, 114), op=P_OP)
    return animation("voice", P_OP, sky, mic, marks, layer("type", type_box(330), op=P_OP),
                     markers=[("ask", *ASK), ("yes", *YES), ("no", *NO)])


def notify():
    """Notifications. Ask: a bell sways, its clapper a beat behind. Yes: it rings hard with rings either side, a
    message drops in above it, sparkles, a tick. No: it goes still and grey, and a slash goes across."""
    rnd = random.Random(7)
    sky = layer("sky", window(), *night(rnd, P_OP, stars=6, moon=None, periods=(30, 60)), op=P_OP)
    t0 = 62
    ring = [(t0 + 4 * n, a) for n, a in enumerate([0, -24, 20, -16, 12, -8, 4, 0])]
    sway = keys((0, -8), (30, 8), (60, -8, "out"), *ring, (106, 0, "hold"), (110, -8, "out"), (124, 0))
    lag = keys((0, 8), (30, -8), (60, 8, "out"), *[(t + 2, -a * 1.3) for t, a in ring], (106, 0, "hold"), (110, 6, "out"), (124, 0))
    colour = keys((0, rgb("haldi")), (110, rgb("haldi")), (126, rgb("lichen")))
    shade = keys((0, rgb("haldi", -.28)), (110, rgb("haldi", -.28)), (126, rgb("lichen", -.2)))
    hang = (200, 130)
    bell = layer(
        "bell",
        *glow(200, 196, 190, "haldi"),
        group(group(look(ell(0, 22, 10), fill=shade, name="clapper"), a=(0, -18), p=(0, -18), r=lag),
              look("M-25,-4 Q-32,8 -25,20 M25,-4 Q32,8 25,20 M-33,-10 Q-43,8 -33,26 M33,-10 Q43,8 33,26", line="haldi", width=2.6,
                   lop=keys((0, 0), (t0, 0), (t0 + 2, 100), (t0 + 26, 100), (t0 + 34, 0)), name="ringing"),
              look("M-16,8 C-16,-6 -12,-18 0,-18 C12,-18 16,-6 16,8 L20,14 L-20,14 Z", fill=colour, name="bell"),
              look("M-11,6 C-11,-4 -8,-12 -2,-14", line="wool", width=2.2, lop=keys((0, 50), (110, 50), (124, 0)), name="shine"),
              look(rect(0, 13, 42, 4, 2), fill=shade),
              look(ell(0, -20, 7), fill=colour),
              a=(0, -20), p=hang, s=(330, 330), r=sway, name="bell"),
        op=P_OP)
    card = group(look(rect(200, 0, 190, 50, 15), fill="wool"),
                 look(ell(128, 0, 22), fill="rani"), look("M123,-1 L127,4 L134,-4", line="wool", width=2.6),
                 look(rect(206, -8, 104, 7, 3.5), fill="kohl", op=70), look(rect(188, 8, 68, 6, 3), fill="kohl", op=35),
                 p=keys((0, [0, -30]), (t0 + 4, [0, -30], "back"), (t0 + 16, [0, 0]), (104, [0, 0]), (110, [0, -16])),
                 o=keys((0, 0), (t0 + 4, 0), (t0 + 10, 100), (104, 100, "hold"), (108, 0)), name="message")
    msg = layer("message", group(card, p=(0, 68)), op=P_OP)
    return animation("notify", P_OP, sky, bell, msg,
                     layer("marks", *burst(200, 200, 70, r1=150), tick(292, 128, 84), cut_line(130, 112, 270, 290, 116), op=P_OP),
                     markers=[("ask", *ASK), ("yes", *YES), ("no", *NO)])


def mail():
    """Confirming an email. Ask: a knitted envelope, shut with a sweater button, floats by on its thread. Open: the
    button turns, the flap lifts, a letter comes up and six figures land on it. Code: they ripple while it waits."""
    OP, T = 184, 64                       # ask 0-60, open T-122, code 122-182
    rnd = random.Random(11)
    sky = layer("sky", window(), *night(rnd, OP, stars=7, moon=(322, 122), periods=(30, 60)), op=OP)

    def floating(f, rest):
        """f(u) over each of the two loops, at rest while it opens."""
        turn = [(t, f(t / 60)) for t in range(0, 61, 3)]
        return keys(*turn, (T, rest), *[(t + 122, v) for t, v in turn], ease="linear")

    sin = lambda u: math.sin(2 * math.pi * u)
    trail = [look(d, line=c, width=w, lop=keys((0, 70), (T, 70), (T + 10, 0)),
                  dash=(10, 12, loop(60, [(0, 0), (59.99, -44 * 2, "hold")], 0, OP, ease="linear")))
             for d, c, w in (("M34,266 C62,296 84,246 104,252", "haldi", 4), ("M44,226 C66,244 80,208 102,216", "wool", 3))]

    # The envelope, about its own middle: 208 wide, its top edge at -62.
    flap = lambda y, c=0: f"M-100,-62 C-60,{-62 + (y + 62) * .42} -22,{y - c} 0,{y} C22,{y - c} 60,{-62 + (y + 62) * .42} 100,-62 Z"
    body = "M-104,-58 C-104,-66 -96,-66 -90,-61 L0,22 L90,-61 C96,-66 104,-66 104,-58 L104,56 C104,66 98,72 88,72 L-88,72 C-98,72 -104,66 -104,56 Z"
    lift = [(0, 20), (T + 8, 20, "in"), (T + 15, -62)]
    closed = morph((0, flap(20, 4)), (T + 8, flap(20, 4), "in"), (T + 15, flap(-61, 0)))
    edge = morph((0, flap(13, 4)), (T + 8, flap(13, 4), "in"), (T + 15, flap(-61, 0)))
    opened = morph((0, flap(-63, 0)), (T + 15, flap(-63, 0), "out"), (T + 25, flap(-138, -4)))
    button = group(
        look(ell(0, 0, 44), fill="haldi", fk=-.3), look(ell(0, -2, 42), fill="haldi"), look(ell(0, -2, 30), line="haldi", lk=-.2, width=2.5),
        look("M-5,-7 L5,3 M5,-7 L-5,3", line="madder", width=3.4, name="thread"),
        p=keys(*[(t[0], [0, t[1]]) + tuple(t[2:]) for t in lift]),
        s=keys((0, [100, 100]), (T, [100, 100], "back"), (T + 7, [112, 112]), (T + 8, [112, 112], "in"), (T + 15, [100, 0])),
        r=keys((0, 0), (T, 0, "back"), (T + 8, 90)), o=keys((0, 100), (T + 15, 100, "hold"), (T + 16, 0)), name="button")
    xs = [-65 + 26 * n for n in range(6)]
    figures = []
    for n, x in enumerate(xs):
        at = T + 34 + 4 * n
        up = [(122 + t, [x, -22 - 7 * max(0, sin(t / 60 - n * .09)) ** 2]) for t in range(0, 61, 3)]
        figures.append(look(rect(x, -22, 21, 30, 6), fill="lichen", op=55, name="box"))
        figures.append(look(ell(0, 0, 12), fill="madder" if n % 2 else "rani", fk=0 if n % 2 else -.12, p=keys((0, [x, -22]), *up, ease="linear"),
                            s=keys((0, [0, 0]), (at, [0, 0], "back"), (at + 7, [100, 100])), name="figure"))
    letter = group(look(rect(0, 72, 180, 66), fill="wool", fk=.35, o=keys((0, 0, "hold"), (T + 26, 100)), name="its foot"),
                   look(rect(0, -2, 180, 112, 10), fill="wool", fk=.35), *figures,
                   look("M-72,14 L72,14 M-72,30 L20,30", line="lichen", width=5, lop=70),
                   p=keys((0, [0, 6]), (T + 18, [0, 6], "back"), (T + 34, [0, -76])), name="letter")
    diamonds = range(-91, 92, 26)
    front = [look(body, fill="rani", name="wool"),
             look(rect(0, 46, 208, 25), fill="madder", name="band"),
             look("".join(f"M{x},36 L{x + 10},46 L{x},56 L{x - 10},46 Z " for x in diamonds), fill="wool"),
             look("".join(f"M{x},42 L{x + 4},46 L{x},50 L{x - 4},46 Z " for x in diamonds), fill="haldi"),
             look("M-93,-52 L0,33 L93,-52", line="wool", width=2.6, dash=(7, 7), lop=keys((0, 0), (T + 12, 0), (T + 18, 90)), name="stitches")]
    envelope = layer(
        "envelope",
        group(look("M-100,-62 L100,-62 L100,60 L-100,60 Z", fill="madder", name="inside"),
              look(opened, fill="rani", fk=-.22, o=keys((0, 0), (T + 14, 0, "hold"), (T + 15, 100)), name="flap, open"),
              letter, *front,
              look(closed, fill="rani", fk=-.12, o=keys((0, 100), (T + 15, 100, "hold"), (T + 16, 0)), name="flap"),
              look(edge, line="wool", width=2.4, dash=(7, 7), lop=85, o=keys((0, 100), (T + 12, 100, "hold"), (T + 13, 0)), name="stitches"),
              button,
              p=floating(lambda u: [200 + 3 * sin(u), 222 - 7 * sin(u)], [200, 222]),
              r=keys((0, -4), (30, 1), (60, -4), (T, -4), (T + 14, 0), (122, 0), (152, 2), (182, 0)),
              s=keys((0, [100, 100]), (T, [100, 100]), (T + 7, [104, 95]), (T + 16, [97, 104]), (T + 26, [100, 100])), name="envelope"), op=OP)
    shade = layer("shade", look(ell(200, 340, 170, 16), fill="pine", op=70,
                                a=(200, 340), p=(200, 340), s=keys((0, [100, 100]), (15, [92, 92]), (45, [108, 108]), (60, [100, 100]), (122, [100, 100]), (137, [92, 92]), (167, [108, 108]), (182, [100, 100]))), op=OP)
    return animation("mail", OP, sky, shade, layer("trail", *trail, op=OP), envelope, layer("sparks", *burst(200, 128, T + 26, n=10, r0=60, r1=150), op=OP),
                     markers=[("ask", 0, 60), ("open", T, 122 - T), ("code", 122, 60)])


SCENES = {"welcome": welcome, "permissions": permissions, "waiting": waiting, "searching": searching,
          "coming": coming, "helped": helped, "location": location, "voice": voice, "notify": notify, "mail": mail}

ROOT = os.path.dirname(os.path.dirname(HERE))
COPIES = [os.path.join(ROOT, "app", "src", "main", "res", "raw"), os.path.join(ROOT, "web", "lottie")]

if __name__ == "__main__":
    for name in sys.argv[1:] or SCENES:
        made = SCENES[name]()
        for where in [HERE] + COPIES:       # the Android app and the web app play these same files
            os.makedirs(where, exist_ok=True)
            dump(made, os.path.join(where, f"{name}.json"))
        print(f"{name}.json  {os.path.getsize(os.path.join(HERE, f'{name}.json')) // 1024} KB")
