#!/usr/bin/env python3
"""Draws the cards of Jewelers' Row, games/jewelersrow/src/main/resources/cards/jewelers_row/*.webp, and its gems and patrons:
python3 tools/jewelersrow.py <headless Chromium>, at the root of the repo, with cwebp. What each card is worth and costs, and what each patron likes, is read from Goods.kt."""
import math
import re
import subprocess
import sys
import tempfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

GOODS = Path("games/jewelersrow/src/main/kotlin/com/sqftware/gamenight/games/jewelersrow/Goods.kt").read_text()
OUT = Path("games/jewelersrow/src/main/resources/cards/jewelers_row")
TOKENS = Path("app/src/main/res/drawable-nodpi/jewelerstokens.webp")

WIDE, HIGH = 353, 494
TILE = 192
STONES = ["garnet", "amber", "jade", "lapis", "pearl"]
SHOPS = ["stall", "parlor", "salon"]

# Of each gem, from its lightest facet to its outline, and the velvet that jewelry with it lies on
FACETS = {
    "garnet": ("#ff9a94", "#e0313c", "#a80f22", "#4d0410"),
    "amber": ("#ffe39a", "#f79a1c", "#c96508", "#5b2a02"),
    "jade": ("#a9f0bd", "#25a35a", "#0f7040", "#04331c"),
    "lapis": ("#a5c8ff", "#2f66d8", "#173f9c", "#081c4d"),
    "pearl": ("#ffffff", "#f1ece4", "#cfc6ba", "#5d554b"),
    "seal": ("#d9b3f5", "#8a43bd", "#5f2590", "#2a0b45"),
}
VELVET = {"garnet": ("#7d1a27", "#3c0710"), "amber": ("#a8610f", "#532a03"), "jade": ("#17603b", "#07301c"), "lapis": ("#22408c", "#0c1a44"), "pearl": ("#8d8579", "#4c463d")}
BACKS = {"": ("#6d6455", "#37322a"), "stall": ("#2f6f73", "#173f43"), "parlor": ("#8a4a2d", "#4a2313"), "salon": ("#4b3a78", "#231a40")}
GOLD, DARK_GOLD = "#e9c25a", "#7a5512"


def around(sides, radius, turn=0.0, cx=0.0, cy=0.0):
    return [(cx + radius * math.sin(math.radians(turn + 360 * at / sides)), cy - radius * math.cos(math.radians(turn + 360 * at / sides))) for at in range(sides)]


def shape(points, **look):
    return f'<polygon points="{" ".join(f"{x:.1f},{y:.1f}" for x, y in points)}" {attributes(look)}/>'


def attributes(look):
    return " ".join(f'{name.replace("_", "-")}="{value}"' for name, value in look.items())


def path(d, **look):
    return f'<path d="{d}" {attributes(look)}/>'


def circle(cx, cy, r, **look):
    return f'<circle cx="{cx}" cy="{cy}" r="{r}" {attributes(look)}/>'


def at(x, y, scale, drawn, turn=0):
    return f'<g transform="translate({x} {y}) rotate({turn}) scale({scale})">{drawn}</g>'


def faceted(outer, inner, gem):
    """A stone cut so that light comes from its upper left."""
    light, middle, dark, line = FACETS[gem]
    sides = len(outer)
    sheen = []
    for side in range(sides):
        corners = [outer[side], outer[(side + 1) % sides], inner[(side + 1) % sides], inner[side]]
        x, y = sum(x for x, _ in corners) / 4, sum(y for _, y in corners) / 4
        toward = (-x - y) / (math.hypot(x, y) * math.sqrt(2))
        sheen.append(shape(corners, fill=light if toward > 0.5 else middle if toward > -0.4 else dark))

    return shape(outer, fill=middle, stroke=line, stroke_width=7, stroke_linejoin="round") + "".join(sheen) + shape(inner, fill=middle, stroke=light, stroke_width=1.5, stroke_opacity=0.6)


# The outline of a stone that stands on a point, and of its table
KITE = ([(0, -50), (40, 0), (0, 50), (-40, 0)], [(0, -26), (21, 0), (0, 26), (-21, 0)])


def stone(gem):
    """Each of a shape of its own, about 100 across, to be told apart without its color."""
    light, middle, dark, line = FACETS[gem]
    if gem == "garnet":
        return faceted(around(8, 48, 22.5), around(8, 28, 22.5), gem)
    if gem == "lapis":
        return faceted(*KITE, gem)
    if gem == "jade":
        return faceted([(-42, -42), (42, -42), (42, 42), (-42, 42)], [(-24, -24), (24, -24), (24, 24), (-24, 24)], gem)
    if gem == "amber":
        drop = "M0-50C16-24 38-4 38 16A38 36 0 0 1-38 16C-38-4-16-24 0-50Z"
        return path(drop, fill=middle, stroke=line, stroke_width=7) + path("M2 48A36 34 0 0 0 36 14C36 4 30-6 24-14C30 14 22 36 2 48Z", fill=dark) + path("M-8-24C-20-8-28 2-26 18", fill="none", stroke=light, stroke_width=8, stroke_linecap="round")
    if gem == "pearl":
        return circle(0, 0, 45, fill=middle, stroke=line, stroke_width=6) + path("M-10 40A42 42 0 0 0 38-14A46 46 0 0 1-10 40Z", fill=dark) + circle(-15, -17, 11, fill=light)

    ridge = [(radius * math.sin(math.radians(turn)), -radius * math.cos(math.radians(turn))) for turn, radius in ((step * 15, 48 if step % 2 else 42) for step in range(24))]

    return shape(ridge, fill=middle, stroke=line, stroke_width=6, stroke_linejoin="round") + circle(0, 0, 31, fill=dark) + circle(0, 6, 14, fill="none", stroke=light, stroke_width=5) + shape([(-9, -12), (0, -22), (9, -12), (0, -5)], fill=light)


def lettered(text, x, y, size, fill="#fff", outline="#1d140c", width=None):
    return f'<text x="{x}" y="{y}" font-family="Rockwell, serif" font-weight="700" font-size="{size}" text-anchor="middle" fill="{fill}" stroke="{outline}" stroke-width="{width or size / 6}" paint-order="stroke" stroke-linejoin="round">{text}</text>'


def priced(gem, count, x, y, scale):
    return at(x, y, scale, stone(gem)) + lettered(count, x, y + 26 * scale, 78 * scale, width=16 * scale)


def metal(d, width):
    return path(d, fill="none", stroke=DARK_GOLD, stroke_width=width + 6, stroke_linecap="round", stroke_linejoin="round") + path(d, fill="none", stroke=GOLD, stroke_width=width, stroke_linecap="round", stroke_linejoin="round")


def bead(x, y, r):
    return circle(x, y, r, fill=GOLD, stroke=DARK_GOLD, stroke_width=3)


def ring(number, gem):
    band = metal("M0-40A62 62 0 1 1-.1-40Z", [13, 20, 9, 13, 16, 9, 13, 22][number - 1])
    extra = {
        2: "".join(at(x, -34, 0.3, stone(gem)) for x in (-44, 44)),
        3: metal("M0-26A48 48 0 1 1-.1-26Z", 6),
        4: "".join(bead(x, y, 8) for x, y in ((-46, -26), (46, -26), (-60, -2), (60, -2))),
        5: metal("M-34-46C-60-60-66-30-50-22", 6) + metal("M34-46C60-60 66-30 50-22", 6),
        6: "".join(at(x, y, 0.24, stone(gem)) for x, y in ((-42, -34), (42, -34), (-58, -8), (58, -8))),
        7: "".join(bead(x, y, 6) for x, y in around(9, 44, 20, 0, -64)),
        8: metal("M-52-66L-30-40M52-66L30-40M0-120V-100", 9),
    }.get(number, "")

    return band + extra + at(0, -64, 0.62 if number < 7 else 0.8, stone(gem))


def brooch(number, gem):
    pin = metal("M-96 34L96-34", 6)
    if number == 1:
        body = "".join(at(x, y, 0.42, path("M0 40C-40 10-30-40 0-50C30-40 40 10 0 40Z", fill=GOLD, stroke=DARK_GOLD, stroke_width=7), turn) for (x, y), turn in zip(around(6, 48), range(0, 360, 60)))
    elif number == 2:
        body = metal("M0 0C-30-50-90-50-84-4C-90 46-30 44 0 0C30-50 90-50 84-4C90 46 30 44 0 0Z", 12)
    elif number == 3:
        body = shape([p for pair in zip(around(8, 55), around(8, 42, 22.5)) for p in pair], fill=GOLD, stroke=DARK_GOLD, stroke_width=5, stroke_linejoin="round")
    elif number == 4:
        body = path("M34-70A74 74 0 1 0 34 70A56 56 0 1 1 34-70Z", fill=GOLD, stroke=DARK_GOLD, stroke_width=5)
    elif number == 5:
        body = path("M-84 50C-70-30-10-74 84-62C76 26 14 74-84 50Z", fill=GOLD, stroke=DARK_GOLD, stroke_width=5) + path("M-84 50C-30 20 20-10 70-52", fill="none", stroke=DARK_GOLD, stroke_width=4)
    else:
        body = f'<ellipse rx="84" ry="62" fill="{GOLD}" stroke="{DARK_GOLD}" stroke-width="5"/>' + "".join(bead(1.06 * x, 0.82 * y, 7) for x, y in around(16, 82))

    return pin + body + at(0, 0, [0.6, 0.66, 0.62, 0.5, 0.56, 0.86][number - 1], stone(gem))


def necklace(number, gem):
    chain = metal("M-112-96C-100 10-50 44 0 46C50 44 100 10 112-96", 7)
    arc = [(-92, -30), (-60, 16), (60, 16), (92, -30)]
    if number == 1:
        hung = "".join(at(x, y, 0.4, stone(gem)) for x, y in arc) + at(0, 62, 0.8, stone(gem))
    elif number == 2:
        hung = "".join(bead(x, y, 9) for x, y in arc + [(-104, -62), (104, -62), (-78, -4), (78, -4), (-34, 36), (34, 36)]) + metal("M0 46V62", 7) + at(0, 88, 0.95, stone(gem))
    elif number == 3:
        hung = metal("M-88-24C-70 60-30 92 0 94C30 92 70 60 88-24", 5) + "".join(at(x, y, 0.36, stone(gem)) for x, y in ((-62, 48), (-34, 78), (34, 78), (62, 48))) + at(0, 56, 0.72, stone(gem))
    else:
        hung = path("M-44 44L-58 4L-24 26L0-14L24 26L58 4L44 44Z", fill=GOLD, stroke=DARK_GOLD, stroke_width=5, stroke_linejoin="round") + "".join(at(x, y, 0.42, stone(gem)) for x, y in arc) + at(0, 80, 1.05, stone(gem)) + "".join(bead(x, y, 8) for x, y in ((-58, 2), (0, -16), (58, 2)))

    return chain + hung


PIECES = {"stall": ring, "parlor": brooch, "salon": necklace}


def svg(width, height, drawn):
    return f'<svg xmlns="http://www.w3.org/2000/svg" width="{width}" height="{height}" viewBox="0 0 {width} {height}">{drawn}</svg>'


def velvet(name, light, dark):
    return f'<defs><radialGradient id="{name}" cx=".5" cy=".42" r=".75"><stop offset="0" stop-color="{light}"/><stop offset="1" stop-color="{dark}"/></radialGradient></defs>'


def card(shop, gem, number, points, price):
    light, dark = VELVET[gem]
    # The price is what is looked up most, so it is as large as there is room for
    spots = {1: [(176, 409)], 2: [(100, 409), (253, 409)], 3: [(66, 409), (176, 409), (287, 409)], 4: [(49, 409), (134, 409), (219, 409), (304, 409)]}[len(price)]
    scale = {1: 1.35, 2: 1.35, 3: 1.05, 4: 0.86}[len(price)]
    drawn = velvet("v", light, dark) + f'<rect width="{WIDE}" height="{HIGH}" fill="#f6ecd8"/><rect x="12" y="12" width="329" height="312" rx="20" fill="url(#v)"/>'
    drawn += at(176, 206 if shop == "stall" else 196, 0.86 if shop == "salon" else 1.05, PIECES[shop](number, gem))
    drawn += circle(290, 66, 46, fill="#f6ecd8", stroke=DARK_GOLD, stroke_width=4) + at(290, 66, 0.68, stone(gem))
    if points:
        drawn += lettered(points, 58, 98, 104, fill="#fff3cf", width=14)

    return drawn + "".join(priced(stone_, count, x, y, scale) for (stone_, count), (x, y) in zip(price, spots))


def back(shop):
    """Of a shop's deck, or with none, of a card held in a hand, which only says that it is reserved."""
    light, dark = BACKS[shop]
    level = SHOPS.index(shop) + 1 if shop else 0
    lattice = "".join(path(f"M{x} 0L{x + 494} 494M{x + 494} 0L{x} 494", stroke=GOLD, stroke_opacity=0.16, stroke_width=3) for x in range(-494, 353, 44))
    emblem = f'<ellipse cx="176" cy="214" rx="132" ry="150" fill="{dark}" stroke="{GOLD}" stroke-width="7"/>'
    emblem += at(176, 238 if shop == "stall" else 214, 0.8 if shop == "salon" else 0.98, PIECES[shop](4 if shop == "salon" else 3, "pearl")) if shop else at(176, 214, 1.7, stone("seal"))
    pips = "".join(at(176 + 62 * (pip - (level - 1) / 2), 422, 0.4, faceted(*KITE, "amber")) for pip in range(level))

    return velvet("b", light, dark) + f'<rect width="{WIDE}" height="{HIGH}" fill="url(#b)"/>{lattice}<rect x="14" y="14" width="325" height="466" rx="18" fill="none" stroke="{GOLD}" stroke-width="5"/>' + emblem + pips


# Of each patron: the wall behind them, their clothes, their skin and what they wear on their head, drawn about a face 26 wide
PATRONS = {
    "CAPTAIN": ("#8fb6cc", "#1f2f55", "#e8b48c", path("M-32-22Q0-52 32-22L26-10H-26Z", fill="#1f2f55") + path("M-28-12H28L20-4H-20Z", fill="#111a30") + circle(0, -26, 6, fill=GOLD) + path("M-20 14Q0 44 20 14Q0 24-20 14Z", fill="#f2efe8")),
    "CHEF": ("#d9b48f", "#f7f3ea", "#c98a5e", path("M-24-16V-34Q-44-40-32-56Q-20-68-8-58Q4-72 18-58Q38-60 34-42Q32-34 24-33V-16Z", fill="#fffdf6", stroke="#b9b1a0", stroke_width=3) + path("M-14 10Q-6 4 0 9Q6 4 14 10Q6 15 0 12Q-6 15-14 10Z", fill="#4a2c18")),
    "BOTANIST": ("#b9d3a0", "#4f7a3c", "#8a5a3a", f'<ellipse cx="0" cy="-20" rx="44" ry="10" fill="#e4c77c" stroke="#8d6f2c" stroke-width="3"/>' + path("M-24-22Q0-60 24-22Z", fill="#e4c77c", stroke="#8d6f2c", stroke_width=3) + circle(18, -28, 7, fill="#d8436a")),
    "DIVER": ("#5fa3b5", "#33424c", "#f0c6a0", circle(0, 0, 40, fill="none", stroke="#b9772f", stroke_width=13) + circle(0, 0, 32, fill="none", stroke="#f0c98a", stroke_width=3) + "".join(circle(round(x), round(y), 4, fill="#5f3a10") for x, y in around(8, 40))),
    "SOPRANO": ("#c98aa8", "#7b1f4b", "#f3cda9", path("M-28 22Q-46-44 0-42Q46-44 28 22Q34-14 0-24Q-34-14-28 22Z", fill="#7a2d18") + shape([(-24, -34), (-20, -58), (-8, -42), (0, -64), (8, -42), (20, -58), (24, -34)], fill=GOLD, stroke=DARK_GOLD, stroke_width=3)),
    "JUDGE": ("#a89a86", "#2a2526", "#7a4d33", "".join(circle(side * 30, y, 12, fill="#efebe2", stroke="#b5ada0", stroke_width=2) for side in (-1, 1) for y in (-14, 6, 26)) + path("M-32-14Q-26-48 0-46Q26-48 32-14Q0-32-32-14Z", fill="#efebe2", stroke="#b5ada0", stroke_width=2)),
    "PAINTER": ("#e0c15c", "#3d5a80", "#e6ae84", path("M-36-20Q-40-48 4-46Q46-44 32-18Q0-30-36-20Z", fill="#b8323c") + path("M4-46L8-56", stroke="#b8323c", stroke_width=6, stroke_linecap="round") + path("M-10 16Q0 26 10 16L0 38Z", fill="#5b341c")),
    "PILOT": ("#9fc4e6", "#7a5230", "#f0c39c", path("M-30 16Q-36-44 0-44Q36-44 30 16L22 12Q28-20 0-24Q-28-20-22 12Z", fill="#6b4322") + "".join(circle(x, -26, 12, fill="#bfe3ee", stroke="#3b2a18", stroke_width=5) for x in (-13, 13))),
    "ASTRONOMER": ("#3b3a6b", "#6a4aa0", "#c58f68", shape([(-26, -20), (4, -84), (26, -20)], fill="#4b2f86", stroke="#2a1a50", stroke_width=3) + shape([p for pair in zip(around(5, 9, 0, 2, -44), around(5, 4, 36, 2, -44)) for p in pair], fill=GOLD) + path("M-22 10Q0 74 22 10Q0 24-22 10Z", fill="#d9d9e2")),
    "MAYOR": ("#c7a27c", "#3a3a3a", "#a86f48", path("M-22-18V-62H22V-18Z", fill="#23211f") + path("M-22-30H22V-22H-22Z", fill="#a8323c") + path("M-38-20H38V-13H-38Z", fill="#23211f") + metal("M-34 50Q0 82 34 50", 6)),
}


def patron(name, likes):
    wall, clothes, skin, worn = PATRONS[name]
    face = path("M-52 96Q-50 44 0 42Q50 44 52 96Z", fill=clothes, stroke="#1d140c", stroke_width=3) + path("M-10 20V46Q0 56 10 46V20Z", fill=skin) + f'<ellipse rx="26" ry="31" fill="{skin}" stroke="#1d140c" stroke-width="2.5"/>' + circle(-9, -3, 3, fill="#1d140c") + circle(9, -3, 3, fill="#1d140c") + path("M-7 15Q0 20 7 15", fill="none", stroke="#1d140c", stroke_width=2.5, stroke_linecap="round")
    clip = '<defs><clipPath id="t"><rect x="5" y="5" width="182" height="182" rx="16"/></clipPath></defs>'
    step = 58 if len(likes) == 3 else 78
    strip = "".join(priced(gem, count, 35, 96 + step * (row - (len(likes) - 1) / 2), 0.5 if len(likes) == 3 else 0.6) for row, (gem, count) in enumerate(likes))
    drawn = f'<rect x="5" y="5" width="182" height="182" fill="{wall}"/>' + at(122, 104, 1.02, face + worn) + '<rect x="5" y="5" width="60" height="182" fill="#f6ecd8"/>' + strip + lettered(3, 164, 48, 50, fill="#fff3cf")

    return clip + f'<g clip-path="url(#t)">{drawn}</g><rect x="5" y="5" width="182" height="182" rx="16" fill="none" stroke="{DARK_GOLD}" stroke-width="5"/>'


def save(chromium, target, width, height, drawn, quality):
    with tempfile.TemporaryDirectory() as folder:
        page, png = Path(folder) / "page.html", Path(folder) / "drawn.png"
        page.write_text(f"<!doctype html><style>body{{margin:0}}svg{{display:block}}</style>{svg(width, height, drawn)}")
        subprocess.run([chromium, "--headless", "--disable-gpu", "--hide-scrollbars", "--default-background-color=00000000", f"--window-size={width},{height}", f"--screenshot={png}", page.as_uri()], check=True, capture_output=True, timeout=60)
        subprocess.run(["cwebp", "-quiet", "-m", "6", "-sharp_yuv", "-q", str(quality), str(png), "-o", str(target)], check=True)


def main():
    chromium = sys.argv[1]
    OUT.mkdir(parents=True, exist_ok=True)
    drawings = [(OUT / f"{shop}_back.webp".lstrip("_"), WIDE, HIGH, back(shop), 55) for shop in ["", *SHOPS]]

    for shop in SHOPS:
        block = GOODS[GOODS.index(f"{shop.upper()}("):].split("    ),\n    ", 1)[0]
        designs = [[int(each) for each in found.split(",")] for found in re.findall(r"Design\(([\d, ]+)\)", block)]
        for gem in STONES:
            for number, (points, *costs) in enumerate(designs, 1):
                price = sorted(((STONES.index(gem) + after) % len(STONES), count) for after, count in enumerate(costs) if count)
                drawings.append((OUT / f"{shop}_{gem}_{number}.webp", WIDE, HIGH, card(shop, gem, number, points, [(STONES[at], count) for at, count in price]), 55))

    likes = {name: [(gem.lower(), int(each)) for gem in re.findall(r"Gem\.(\w+)", gems)] for name, each, gems in re.findall(r'(\w+)\(likes\((\d), ([^)]*)\)\)', GOODS)}
    tiles = [at(TILE / 2, TILE / 2, 1.68, stone(gem)) for gem in STONES + ["seal"]] + [patron(name, likes[name]) for name in likes]
    sheet = "".join(at(index % 8 * TILE, index // 8 * TILE, 1, tile) for index, tile in enumerate(tiles))
    drawings.append((TOKENS, 8 * TILE, 2 * TILE, sheet, 85))

    with ThreadPoolExecutor(6) as drawing:
        for each in [drawing.submit(save, chromium, *one) for one in drawings]:
            each.result()


main()
