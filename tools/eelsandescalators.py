#!/usr/bin/env python3
"""Draws what Eels and Escalators is played with, after photos and films of the game of 2021: its board and the outlines of its spaces, the eels and escalators on that,
the sailors, two faces of its dice, the frames of its small cards and two of their backs. Those of the characters and of Bikini Bottom are photos.
python3 tools/eelsandescalators.py <SomeTimeLater.otf>, at the root of the repo, with playwright, fonttools and cwebp. The type is Some Time Later, free at fontlibrary.org.
A name after that draws only what is called so: board, rides, pawns, dice or slips."""
import base64
import math
import random
import re
import subprocess
import sys
import tempfile
from pathlib import Path

from fontTools.misc.transform import Transform
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from playwright.sync_api import sync_playwright

from faces import mix
from vectors import FONTS, face, parsed, written

RES = Path("app/src/main/res")
TABLE = Path("table/src/main/resources/board")
CARDS = Path("games/eelsandescalators/src/main/resources/cards/bikini_bottomites")
TYPE = "Some Time Later"
FONTS[TYPE] = sys.argv[1]


# Shapes, as the d of a path

def spline(points, closed=False):
    """Through all of the points, smoothly."""
    count = len(points)
    at = (lambda i: points[i % count]) if closed else (lambda i: points[min(max(i, 0), count - 1)])
    d = "M{:.1f} {:.1f}".format(*points[0])
    for i in range(count if closed else count - 1):
        a, b, c, e = at(i - 1), at(i), at(i + 1), at(i + 2)
        d += "C" + " ".join(f"{v:.1f}" for v in (b[0] + (c[0] - a[0]) / 6, b[1] + (c[1] - a[1]) / 6, c[0] - (e[0] - b[0]) / 6, c[1] - (e[1] - b[1]) / 6, *c))
    return d + ("Z" if closed else "")


def along(points, steps=40):
    """So many points evenly along the spline through a few, each with the way it goes there."""
    fine = []
    for i in range(len(points) - 1):
        a, b, c, e = points[max(i - 1, 0)], points[i], points[i + 1], points[min(i + 2, len(points) - 1)]
        for s in range(24):
            t = s / 24
            fine.append(tuple(.5 * (2 * q + (r - p) * t + (2 * p - 5 * q + 4 * r - u) * t * t + (3 * q - p - 3 * r + u) * t ** 3) for p, q, r, u in zip(a, b, c, e)))
    fine.append(points[-1])
    far = [0]
    for (x, y), (v, w) in zip(fine, fine[1:]):
        far.append(far[-1] + math.hypot(v - x, w - y))
    found, i = [], 0
    for step in range(steps + 1):
        to = far[-1] * step / steps
        while i < len(far) - 2 and far[i + 1] < to:
            i += 1
        part = (to - far[i]) / (far[i + 1] - far[i] or 1)
        (x, y), (v, w) = fine[i], fine[i + 1]
        found.append((x + (v - x) * part, y + (w - y) * part, math.atan2(w - y, v - x)))
    return found


def between(stops, t):
    """Of values evenly from 0 to 1, the one at t."""
    at = t * (len(stops) - 1)
    low = min(int(at), len(stops) - 2)
    return stops[low] + (stops[low + 1] - stops[low]) * (at - low)


def tube(points, widths, start=0, steps=40):
    """Along the points, as wide at each part of the way as the widths say, or the rest of that from a start between 0 and 1."""
    first, sides = math.ceil(start * steps), [[], []]
    for i, (x, y, way) in enumerate(along(points, steps)[first:], first):
        half = between(widths, i / steps) / 2
        for side, reach in zip(sides, (-half, half)):
            side.append((x - math.sin(way) * reach, y + math.cos(way) * reach))
    return spline(sides[0] + sides[1][::-1], closed=True)


def circle(x, y, r, high=None):
    high = high or r
    return f"M{x - r:.1f} {y:.1f}A{r:.1f} {high:.1f} 0 1 1 {x + r:.1f} {y:.1f}A{r:.1f} {high:.1f} 0 1 1 {x - r:.1f} {y:.1f}Z"


def box(x, y, wide, high, r=0):
    if not r:
        return f"M{x:.1f} {y:.1f}H{x + wide:.1f}V{y + high:.1f}H{x:.1f}Z"
    return f"M{x + r:.1f} {y:.1f}H{x + wide - r:.1f}A{r} {r} 0 0 1 {x + wide:.1f} {y + r:.1f}V{y + high - r:.1f}A{r} {r} 0 0 1 {x + wide - r:.1f} {y + high:.1f}H{x + r:.1f}A{r} {r} 0 0 1 {x:.1f} {y + high - r:.1f}V{y + r:.1f}A{r} {r} 0 0 1 {x + r:.1f} {y:.1f}Z"


def poly(*points):
    return "M" + "L".join(f"{x:.1f} {y:.1f}" for x, y in points) + "Z"


def flower(x, y, r, petals=5, turn=-math.pi / 2):
    """One of those in the sky of the show, as a single line around its petals."""
    points = []
    for i in range(petals):
        at, step = turn + 2 * math.pi * i / petals, math.pi / petals
        points += [(x + math.cos(at + across * step) * r * far, y + math.sin(at + across * step) * r * far) for across, far in ((-1, .36), (-.66, .72), (-.34, .97), (.34, .97), (.66, .72))]
    return spline(points, closed=True)


def path(d, fill, **more):
    return f'<path fill="{fill}" d="{d}"' + "".join(f' {name.replace("_", "-")}="{value}"' for name, value in more.items()) + "/>"


def line(d, stroke, wide, **more):
    return path(d, "none", stroke=stroke, stroke_width=wide, **{"stroke_linecap": "round", **more})


# Lettering as outlines, since a picture can't bring a font

def words(text, x, y, size, family=TYPE):
    """Centered on a point, standing on it."""
    font = face(family, 900, False)
    glyphs, names, scale = font.getGlyphSet(), font.getBestCmap(), size / font["head"].unitsPerEm
    left = x - sum(glyphs[names[ord(letter)]].width for letter in text) * scale / 2
    pen = SVGPathPen(glyphs, lambda v: f"{v:.2f}")
    for letter in text:
        glyph = glyphs[names[ord(letter)]]
        glyph.draw(TransformPen(pen, (scale, 0, 0, -scale, left, y)))
        left += glyph.width * scale
    return pen.getCommands()


def turned(d, x, y, turn):
    """What is drawn around a corner, turned and put at a point."""
    return written(parsed(d, Transform().translate(x, y).rotate(turn)))


class Sheet:
    """What the app reads of an SVG: paths and pictures, one over another, with no groups and no blur."""

    def __init__(self, wide, high):
        self.wide, self.high, self.tints, self.shapes = wide, high, [], []

    def defined(self, drawn):
        name = f"g{len(self.tints)}"
        self.tints.append(drawn.replace("{id}", name))
        return name

    def tint(self, *colors, across=None, round_at=None, at=None):
        """From the first of the colors to the last, each so far along, or evenly."""
        stops = "".join(f'<stop offset="{far:.2f}" stop-color="{color}"/>' for far, color in zip(at or [i / (len(colors) - 1) for i in range(len(colors))], colors))
        if across:
            x1, y1, x2, y2 = across
            tint = f'<linearGradient id="{{id}}" gradientUnits="userSpaceOnUse" x1="{x1:.1f}" y1="{y1:.1f}" x2="{x2:.1f}" y2="{y2:.1f}">{stops}</linearGradient>'
        else:
            x, y, r = round_at
            tint = f'<radialGradient id="{{id}}" gradientUnits="userSpaceOnUse" cx="{x:.1f}" cy="{y:.1f}" r="{r:.1f}">{stops}</radialGradient>'
        return f"url(#{self.defined(tint)})"

    def within(self, d):
        """For the clip_path of what is to be seen only there."""
        name = self.defined(f'<clipPath id="{{id}}"><path d="{written(parsed(d, Transform()))}"/></clipPath>')
        return f"url(#{name})"

    def add(self, *shapes, scale=1, **more):
        """Shapes drawn so many times smaller, each with whatever more there is to say of it."""
        for shape in shapes:
            shape = re.sub(r' d="([^"]*)"', lambda d: f' d="{written(parsed(d[1], Transform().scale(scale)))}"', shape)
            shape = re.sub(r'stroke-width="([^"]*)"', lambda wide: f'stroke-width="{float(wide[1]) * scale:g}"', shape)
            self.shapes.append(shape.replace("/>", "".join(f' {name.replace("_", "-")}="{value}"' for name, value in more.items()) + "/>"))

    def put(self, picture, wide, high):
        """A picture in the upper left corner, as the file of a WebP."""
        name = self.defined(f'<defs><image id="{{id}}" width="{wide}" height="{high}" href="data:image/webp;base64,{base64.b64encode(picture).decode()}"/></defs>')
        self.shapes.append(f'<use href="#{name}" x="0" y="0"/>')

    def shadow(self, d):
        # No blur is read, so a few wide lines over one another
        self.add(*[line(d, "#0a0520", wide, stroke_opacity=.11) for wide in (22, 15, 9)])

    def __str__(self):
        return f'<svg xmlns="http://www.w3.org/2000/svg" width="{self.wide}" height="{self.high}" viewBox="0 0 {self.wide} {self.high}" preserveAspectRatio="none" stroke-linejoin="round">\n' + "\n".join(self.tints + self.shapes) + "\n</svg>\n"

    def write(self, file):
        file.write_text(str(self))


# The board, in its cells. Where each square is, is what Board.kt says

WIDE, HIGH = 240, 240
BARE = 40
ENDS = [10, 21, 32, 43, 52]
SYMBOLS = {"eel": {3, 11, 13, 20, 27, 34, 42, 47, 49, 50}, "stairs": {1, 6, 12, 14, 18, 24, 25, 30, 35, 40}, "flower": {5, 16, 23, 28, 32, 38, 45, 46, 52}}
GREEN, DARK_GREEN, BLOOM = "#2c8a4b", "#0c2f1b", "#f9ad6c"


def place(space):
    """The middle of a square, its corners around that with how round each is, and where its number is, all as on the photos."""
    row = next(i for i, end in enumerate(ENDS) if space <= end)
    at = space - (1 if row == 0 else ENDS[row - 1] + 2)
    y = 197 - 38.8 * row
    is_right = row % 2 == 0

    if space == ENDS[row] and row < 4:
        # From the row under it to the one over it
        middle, number = (22.3, y - 19.4), (16.6, y - 7.6) if not is_right else (16.6, y - 29.2)
        corners = [(31, y - 25.9, 1.6), (31, y - 12.9, 1.6), (13.4, y - 5.2, 2.2), (13.4, y - 33.6, 2.2)]
    elif at < 0 or at > 7:
        is_right, is_under = (at > 7) == is_right, at > 7
        flip = -1 if is_under else 1
        arc = [(14.6 + 23.7 * t, -1.1 - 14.4 * t + 5.8 * t * t) for t in (.12, .25, .4, .55, .7, .85)]
        middle = (29, y - flip * .6)
        corners = [(v, y + flip * w, r) for v, w, r in [(38.5, 7.4, 1.2), (32, 11.6, 1.6), (14.6, -1.1, 2), *[(*point, 0) for point in arc], (38.3, -9.7, 1.6)]]
        number = (36, y + 8.4) if not is_right else (19.5, y + 2.6) if is_under else (36, y + 6.8)
    else:
        x = 49.5 + 20 * at
        x = x if is_right else 239 - x
        return (x, y), [(x + a * 8.7, y + b * 9.5, 1.7) for a, b in ((1, -1), (1, 1), (-1, 1), (-1, -1))], (x + 6.3, y + 8.3)

    def across(v): return 239 - v if is_right else v
    return (across(middle[0]), middle[1]), [(across(v), w, r) for v, w, r in corners], (across(number[0]), number[1])


def tile(space):
    """Its outline, with its corners rounded."""
    corners, points = place(space)[1], []
    for i, (x, y, r) in enumerate(corners):
        if not r:
            points.append((x, y))
            continue
        ends = []
        for v, w, _ in (corners[i - 1], corners[(i + 1) % len(corners)]):
            far = math.hypot(v - x, w - y)
            ends.append((x + (v - x) * min(r / far, .5), y + (w - y) * min(r / far, .5)))
        points += [tuple((1 - t) ** 2 * a + 2 * t * (1 - t) * b + t * t * c for a, b, c in zip(ends[0], (x, y), ends[1])) for t in (0, .33, .67, 1)]
    return points


SIGNS = {"START": (27, 197, "sTaRt", "#63c443"), "FINISH": (211.5, 42, "FiNiSh", "#f2ea35")}


def sign(name, by=0.0):
    x, y, *_ = SIGNS[name]
    return [(x - 11 + by, y - 22 + by), (x + 11 - by, y - 22 + by), (x + 11 - by, y + 22 - by), (x - 11 + by, y + 22 - by)]


def jaws(x, y, r, way=0.0):
    """A head from above, round but for its open mouth, which has teeth on both sides."""
    mouth = [(.9, -.42), (.74, -.2), (.6, -.5), (.36, -.26), (.2, -.46), (-.2, -.02), (.16, .44), (.34, .22), (.56, .5), (.72, .2), (.9, .42)]
    around = [(math.cos(a), math.sin(a)) for a in [math.radians(25 + i * (310 / 22)) for i in range(23)]]
    cos, sin = math.cos(way), math.sin(way)
    return [(x + (v * cos - w * sin) * r, y + (v * sin + w * cos) * r) for v, w in mouth + around]


def mark(space, sheet):
    (x, y), _, _ = place(space)
    if space in SYMBOLS["eel"]:
        body = tube([(x - 6.6, y + 4.4), (x - 4.6, y + 1.2), (x - 2.6, y + 4.2), (x - .4, y + 1.4), (x - .2, y - 1.6), (x + 3, y - 2.4)], [.5, 1.3, 1.7, 1.9, 1.9, 1.9], steps=24)
        head = poly(*jaws(x + 4, y - 3.2, 2.9, -.7))
        return [*[line(d, DARK_GREEN, 1) for d in (body, head)], path(body, GREEN), path(head, GREEN)]
    if space in SYMBOLS["stairs"]:
        steps = []
        for i in range(8):
            steps += [(x - 6 + 1.5 * i, y - 6.6 + 1.6 * i), (x - 4.5 + 1.5 * i, y - 6.6 + 1.6 * i)]
        side = poly((x - 6, y - 5), (x - 6, y + 4.6), (x + 5.6, y + 6.6))
        light = sheet.tint("#f9b548", "#e0501a", across=[v * FINE for v in (x - 6, y - 5, x + 1, y + 6.6)])
        return [path(side, light), line(flower(x - 3, y + 2.4, 2.3), "#ffd27a", .45), path(poly(*steps, (x + 6.4, y + 6.6), (x + 4.6, y + 7), (x - 6.4, y - 4.2)), "#1b120c"), line("".join(f"M{x - 5.6 + 1.5 * i:.1f} {y - 5 + 1.6 * i:.1f}l1.1 -.9" for i in range(8)), "#a67c33", .5)]
    if space in SYMBOLS["flower"]:
        return [line(flower(x, y, 7.2), BLOOM, 1.15), line(circle(x, y, .8), BLOOM, .7)]
    return []


# How many times as large as its cells the board is drawn
FINE = 6

SEA = """<filter id="cloud" x="-60%" y="-60%" width="220%" height="220%"><feGaussianBlur stdDeviation="13"/></filter>
<filter id="brush" x="0" y="0" width="100%" height="100%"><feTurbulence type="fractalNoise" baseFrequency=".012 .05" numOctaves="4" seed="4"/><feColorMatrix values="0 0 0 0 1 0 0 0 0 1 0 0 0 0 1 1.6 0 0 0 -.62"/></filter>"""


def sea():
    """Cloudy paint, bluer at one corner and greener at the others: all of the board that only a picture can show."""
    chance = random.Random(11)
    clouds = [path(circle(20, 14, 52, 30), "#2f8fe0"), path(circle(205, 226, 70, 34), "#35b996")]
    for _ in range(26):
        clouds.append(path(circle(chance.uniform(0, WIDE), chance.uniform(0, HIGH), chance.uniform(16, 40), chance.uniform(8, 20)), chance.choice(["#3fa4de", "#38bd9c", "#7edcec", "#41c4b0", "#5fcfe6"]), fill_opacity=.6))
    return f'<svg xmlns="http://www.w3.org/2000/svg" width="{WIDE * FINE}" height="{HIGH * FINE}" viewBox="0 0 {WIDE} {HIGH}"><defs>{SEA}</defs>{path(box(0, 0, WIDE, HIGH), "#4dc3d8")}<g filter="url(#cloud)">{"".join(clouds)}</g><rect width="{WIDE}" height="{HIGH}" filter="url(#brush)" opacity=".28"/></svg>'


def shades(wide, blur, steps=8):
    """How wide and how dense so many lines are, one over another, that look as one that is blurred."""
    def dense(off): return (math.erf((wide / 2 - off) / blur / math.sqrt(2)) + math.erf((wide / 2 + off) / blur / math.sqrt(2))) / 2
    reach, so_far = wide / 2 + 2 * blur, 0
    for step in range(steps):
        to = dense(reach * (1 - (step + .5) / steps))
        yield 2 * reach * (1 - step / steps), 1 - (1 - to) / (1 - so_far)
        so_far = to


def board(sea):
    sheet = Sheet(WIDE * FINE, (HIGH + BARE) * FINE)
    places = {space: place(space) for space in range(1, 53)}
    tiles = {space: poly(*tile(space)) for space in places}
    def add(*shapes, **more): sheet.add(*shapes, scale=FINE, **more)

    sheet.put(sea, WIDE * FINE, HIGH * FINE)
    add(line("".join(tiles.values()), "#17060a", 1.1))
    for space, ((x, y), *_) in places.items():
        add(path(tiles[space], sheet.tint("#d8231f", "#b8161a", "#7c0b12", at=(0, .62, 1), round_at=((x - 1.5) * FINE, (y - 2) * FINE, 13 * FINE))))
    on_tiles = sheet.within(written(parsed("".join(tiles.values()), Transform().scale(FINE))))
    add(*[line("".join(tiles.values()), "#26060a", wide, stroke_opacity=f"{dense:.3f}") for wide, dense in shades(2.6, 1.1)], clip_path=on_tiles)
    for space, (_, _, (x, y)) in places.items():
        add(*mark(space, sheet), clip_path=on_tiles)
        add(path(words(str(space), x, y, 4.1), "#ffffff"))

    for name, (x, y, text, color) in SIGNS.items():
        chance = random.Random(len(text))
        inner = [(v + chance.uniform(-.35, .35), w + chance.uniform(-.35, .35)) for a, b in zip(sign(name, 2), sign(name, 2)[1:] + sign(name, 2)[:1]) for t in (0, .25, .5, .75) for v, w in [(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t)]]
        add(line(poly(*sign(name)), "#14122e", 1), path(poly(*sign(name)), "#b9c3ee"), path(poly(*inner), "#16143a"), path(turned(words(text, 0, 4.5, 14.6), x, y, -math.pi / 2), color))

    inside = box(6.2, 6.2, WIDE - 12.4, HIGH - 12.4)
    add(path(box(0, 0, WIDE, HIGH) + inside, "#a1151d", fill_rule="evenodd"), line(inside, "#17060a", .7), line(box(.6, .6, WIDE - 1.2, HIGH - 1.2), "#17060a", 1.2))
    sheet.write(RES / "raw/eels.svg")


def outlines():
    """In thousandths of how wide the board is, from the corner of the square at its foot, as `Outline` has them."""
    def written(points):
        return " ".join(f"{round(x / WIDE * 1000)},{round((y - BARE) / WIDE * 1000)}" for x, y in points)

    spaces = {"START": sign("START"), **{str(space): tile(space) for space in range(1, 53)}, "FINISH": sign("FINISH")}
    (TABLE / "eels.txt").write_text("".join(f"{name} {written(points)}\n" for name, points in spaces.items()))


# What lies on it and stands on it: only paths, since the app reads these itself

SIDE = 480
EDGE = "#0d1a12"


def escalator(sheet, left):
    """From above, where its top comes nearer: its foot at the left and its top at the right, with eight treads between two boards."""
    s, y = SIDE / 84, SIDE / 2
    def at(t): return left + SIDE / 2 + (-37 + 74 * t) * s
    def half(t): return (8.6 + 3.2 * t) * s
    def band(a, b, inner=0.0): return poly((at(a), y - half(a) + inner), (at(b), y - half(b) + inner), (at(b), y + half(b) - inner), (at(a), y + half(a) - inner))

    sheet.shadow(band(0, 1))
    sheet.add(path(band(0, 1), "#4b3423"), line(band(0, 1), "#1d130c", 3))
    for i in range(8):
        a, b = (i / 8) ** .94, ((i + 1) / 8) ** .94
        sheet.add(path(band(a + .006, b, 2.1 * s), sheet.tint("#3a2716", "#8f6a2c", "#b48d3f", "#6d4d23", across=(at(a), 0, at(b), 0))))
        sheet.add(path(band(a + .006, b, 2.1 * s), sheet.tint("#2a1a0e", "#c79b47", "#2a1a0e", across=(0, y - half(b), 0, y + half(b))), fill_opacity=.34))
    for side in (-1, 1):
        sheet.add(line(f"M{at(0):.1f} {y + side * (half(0) - 1.9 * s):.1f}L{at(1):.1f} {y + side * (half(1) - 1.9 * s):.1f}", "#dcc2a6", 4.4, stroke_linecap="butt"), line(f"M{at(0):.1f} {y + side * (half(0) - 1.1 * s):.1f}L{at(1):.1f} {y + side * (half(1) - 1.1 * s):.1f}", "#7a5a3c", 3, stroke_linecap="butt"))
    for i in range(9):
        t = (i / 8) ** .94
        x, h = at(t), half(t) + .9 * s
        sheet.add(line(f"M{x + 4:.1f} {y - h + 8:.1f}V{y + h - 8:.1f}", "#20140b", 6, stroke_linecap="butt", stroke_opacity=.55), line(f"M{x:.1f} {y - h:.1f}V{y + h:.1f}", "#2a1b10", 7, stroke_linecap="butt"), line(f"M{x:.1f} {y - h:.1f}V{y + h:.1f}", "#dcc7ae", 3.6, stroke_linecap="butt"))


def eel(sheet, left, cells, half, bends, r=10.4, says=()):
    """From its tail at the left to its mouth at the right, seen from above, so that it is never upside down."""
    s, y = SIDE / cells, SIDE / 2
    def at(x, aside=0): return left + SIDE / 2 + x * s, y + aside * s
    jaw = min(half - 2, cells / 2 - 1.5 - r)
    nape = jaw - r
    spine = [at(-half - 4, bends[0] * .5)] + [at(-half + (nape + half) * i / (len(bends) + 1), bend) for i, bend in enumerate(bends, 1)] + [at(nape, 0), at(nape + r * .6, 0)]
    widths = [v * s for v in (.5, 3.4, 5.6, 6.8, 7.6, 8, 8, 8.8)]
    body, (x, v) = tube(spine, widths), at(jaw)
    head = poly(*jaws(x, v, r * s))

    for d in (body, head):
        sheet.shadow(d)
    for d in (body, head):
        sheet.add(line(d, EDGE, 9))
    for i in range(7):
        sheet.add(path(tube(spine, [w * (1 - .13 * i) for w in widths], .004 * i), mix("#1f5430", "#60a861", i / 6)))
    sheet.add(path(head, sheet.tint("#57a25d", "#37804a", "#1f5430", round_at=(x - r * .25 * s, v, r * 1.15 * s))))
    for text, across in says:
        sheet.add(path(turned(words(text, 0, 0, 5.5 * s), x + across * s, v, -math.pi / 2), "#ffffff"))


def rides():
    sheet = Sheet(4 * SIDE, SIDE)
    escalator(sheet, 0)
    eel(sheet, SIDE, 84, 34, [5, -5.5, 5])
    eel(sheet, 2 * SIDE, 84, 34, [5, -5.5, 5], r=12.4, says=(("YOU", -4.4), ("LOSE!", -.3)))
    eel(sheet, 3 * SIDE, 116, 48, [6, -6, 6, -6, 5.5])
    sheet.write(RES / "raw/eelsandescalators.svg")


# In the order of Pawns.kt, each with its light and its shade
SUITS = [("#d8353a", "#8d151d"), ("#3f77e6", "#173a97"), ("#f6d45a", "#c08f1c"), ("#43a851", "#176228"), ("#f58a35", "#b64c10"), ("#5b5e6b", "#23252e"), ("#8579dc", "#4435a0"), ("#eef4f6", "#a5b8c2"), ("#9a6c3c", "#553514"), ("#f79cc4", "#c04f86")]


def pawns():
    """Cut out of cardboard, each with two arms at either side, on a clear stand."""
    sheet = Sheet(160 * len(SUITS), 160)
    for at, (light, dark) in enumerate(SUITS):
        x, rim = at * 160 + 80, "#131a2c"
        sheet.add(path(circle(x, 148, 36, 9), "#0a0520", fill_opacity=.26), path(circle(x, 144, 35, 10), "#e6f6fa", fill_opacity=.62), line(circle(x, 144, 35, 10), "#ffffff", 2, stroke_opacity=.9))
        parts = [circle(x, 46, 33), box(x - 27, 50, 54, 90, 10)] + [tube([(x + side * 18, y), (x + side * 42, y + lean)], [20, 19], steps=4) + circle(x + side * 42, y + lean, 9.5) for side in (-1, 1) for y, lean in ((80, -3), (112, 2))]
        sheet.add(*[line(d, "#6d6258", 17) for d in parts], *[line(d, rim, 13) for d in parts])
        suit = sheet.tint(light, dark, across=(x - 20, 16, x + 30, 140))
        sheet.add(*[path(d, suit) for d in parts])
        sheet.add(*[path(circle(x + side * 11, 42, 4.6), rim) for side in (-1, 1)], line(f"M{x - 20} 62H{x + 20}", rim, 4), line(f"M{x - 25} 84H{x + 25}", rim, 2.4, stroke_opacity=.55))
        sheet.add(path(box(x - 21, 118, 42, 27, 4), "#f4fcff", fill_opacity=.6), line(box(x - 21, 118, 42, 27, 4), "#ffffff", 2.4), line(f"M{x - 9} 143V127H{x + 9}V143", "#8fb0bc", 3, stroke_opacity=.9))
    sheet.write(RES / "raw/sailorpawns.svg")


def dice():
    eel = tube([(10, 74), (20, 56), (32, 72), (44, 56), (46, 40), (64, 36)], [3, 9, 11, 12, 12, 12], steps=24) + poly(*jaws(72, 30, 19, -.6))
    steps = [point for i in range(5) for point in ((16 + 14 * i, 18 + 13 * i), (30 + 14 * i, 18 + 13 * i))]
    faces = {"DIE_EEL": eel, "DIE_STAIRS": poly(*steps, (86, 84), (16, 84))}
    symbols = "".join(f'    <symbol id="{name}" viewBox="0 0 100 100" stroke-width="0">\n        <path fill="currentColor" d="{d}"/>\n    </symbol>\n\n' for name, d in faces.items())
    file = TABLE / "carved.svg"
    text = re.sub(r'    <symbol id="DIE_(?:EEL|STAIRS)".*?</symbol>\n\n', "", file.read_text(), flags=re.S)
    file.write_text(text.replace('    <symbol id="DIE_FOUR"', symbols + '    <symbol id="DIE_FOUR"'))


# The small cards

SLIP_WIDE, SLIP_HIGH = 720, 432


def scales(sheet, top, wide, high, r, **more):
    """Orange circles over one another, row by row."""
    sheet.add(path(box(0, top, wide, high), "#e2661d"))
    found = [(column * 2 * r + (r if row % 2 else 0), top + row * r) for row in range(-1, int(high / r) + 2) for column in range(-1, int(wide / r / 2) + 2)]
    for x, y in sorted(found, key=lambda each: -each[1]):
        sheet.add(path(circle(x, y, r), sheet.tint("#f58434", "#d9560f", round_at=(x, y - .3 * r, 1.4 * r))), line(circle(x, y, r), "#b8400c", r * .07), line(circle(x, y, r * .62), "#ee7a2a", r * .06, stroke_opacity=.7), **more)


def kelp(sheet, top, wide, high, chance, reach, **more):
    """Purple, with teal leaves that come in from either side."""
    sheet.add(path(box(0, top, wide, high), sheet.tint("#6d4690", "#40285f", across=(0, top, 0, top + high))))
    for side in (0, 1):
        for y in range(-10, high + 30, 15):
            far = reach * chance.uniform(.6, 1.05)
            lean = chance.uniform(-26, -8)
            leaf = spline([(wide - x if side else x, top + v) for x, v in ((0, y), (far * .5, y + lean * .2 - 8), (far, y + lean), (far * .5, y + lean * .4 + 6))], closed=True)
            sheet.add(line(leaf, "#1a1638", 4), path(leaf, chance.choice(["#3fa6ab", "#2f8b97", "#55bdb9"])), **more)


def slips():
    """What Paper.FLOWERED, SCALES and KELP have around their words, one over another."""
    wide, high, chance, sheet = SLIP_WIDE, SLIP_HIGH, random.Random(3), Sheet(SLIP_WIDE, 3 * SLIP_HIGH)
    within = [dict(clip_path=sheet.within(box(0, i * high, wide, high))) for i in range(3)]
    def panel(i, by): return box(by, i * high + by, wide - 2 * by, high - 2 * by, 22)

    sheet.add(path(box(0, 0, wide, high), sheet.tint("#7fd3cc", "#bfe6c4", "#f6efb0", "#f3e59a", at=(0, .4, .75, 1), across=(0, 0, 2 * wide * high * high / (wide * wide + high * high), 2 * wide * wide * high / (wide * wide + high * high)))))
    for i in range(34):
        x, y = chance.uniform(0, wide), chance.choice([chance.uniform(0, 58), chance.uniform(high - 58, high)]) if i % 3 else chance.uniform(0, high)
        r = chance.uniform(12, 26)
        squiggle = f"M{x - r * 1.6:.0f} {y:.0f}q{r * .8:.0f} {-r * 1.5:.0f} {r * 1.6:.0f} 0t{r * 1.6:.0f} 0"
        sheet.add(line(squiggle, chance.choice(["#5fc3b4", "#e9c95a", "#8fd08a", "#f0b27a"]), 6, stroke_opacity=.5), **within[0])
    sheet.add(*[line(panel(0, 60), "#ffffff", 2 * (6 + width), stroke_opacity=f"{dense:.3f}") for width, dense in ((14, .03), (11, .07), (8, .12), (5, .18), (2, .25), (-1, .3), (-4, .4))], path(panel(0, 60), "#ffffff"))
    for x in (52, wide - 52):
        for y in (52, high - 52):
            petal = sheet.tint("#3f8fc4", "#8ccf9a", across=(x - 42, y - 42, x + 42, y + 42))
            sheet.add(path(flower(x, y, 42, 6, .2), petal, stroke="#14324e", stroke_width=4.6), path(circle(x, y, 8.4), "#d9ecc0", stroke="#14324e", stroke_width=3.8))

    scales(sheet, high, wide, high, 36, **within[1])
    sheet.add(path(panel(1, 43), "#8f3209"), path(panel(1, 46), "#ffffff"))
    kelp(sheet, 2 * high, wide, high, chance, 110, **within[2])
    sheet.add(path(panel(2, 43), "#1a1638"), path(panel(2, 46), "#ffffff"))
    sheet.write(RES / "raw/slipframes.svg")


def label(text, x, y, size, color, rim):
    d = written(parsed(words(text, 0, 0, size, "Jost"), Transform().translate(x, y).skew(math.radians(-8))))
    return [line(d, rim, size * .2), path(d, color)]


def escalators_back():
    sheet, steps = Sheet(480, 288), [point for i in range(9) for point in ((178 + 14 * i, 62 + 12 * i), (192 + 14 * i, 62 + 12 * i))]
    scales(sheet, 0, 480, 288, 40)
    sheet.add(path(poly((178, 74), (178, 156), (300, 178)), "#f9b548", stroke="#7a2c08", stroke_width=3), line(flower(212, 142, 20), "#fff0b8", 4), path(poly(*steps, (304, 182), (286, 184), (172, 82)), "#1b120c"), *label("ESCALATORS", 240, 238, 52, "#ffe98a", "#7a2c08"))
    return str(sheet)


def eels_back():
    sheet = Sheet(480, 288)
    body = tube([(118, 168), (152, 138), (186, 164), (222, 134), (262, 150), (300, 120)], [4, 20, 26, 28, 28, 28], steps=40)
    head = poly(*jaws(326, 106, 42, -.3))
    kelp(sheet, 0, 480, 288, random.Random(8), 128)
    sheet.add(*[line(d, EDGE, 9) for d in (body, head)], path(body, GREEN), path(head, GREEN), *label("EELS", 240, 246, 70, "#ffffff", "#24123c"))
    return str(sheet)


def pictured(drawn, wide, high, quality):
    """As the file of a WebP."""
    with sync_playwright() as play, tempfile.TemporaryDirectory() as folder:
        page, png, file = [Path(folder) / name for name in ("page.html", "shot.png", "shot.webp")]
        page.write_text(f'<meta charset="utf-8"><style>body {{ margin: 0 }} svg {{ display: block }}</style>{drawn}')
        browser = play.chromium.launch()
        tab = browser.new_page(viewport={"width": wide, "height": high})
        tab.goto(page.as_uri())
        tab.screenshot(path=png, omit_background=True)
        browser.close()
        subprocess.run(["cwebp", "-quiet", "-m", "6", "-q", str(quality), "-sharp_yuv", str(png), "-o", str(file)], check=True)
        return file.read_bytes()


def main():
    asked = sys.argv[2:] or ["board", "rides", "pawns", "dice", "slips"]
    if "board" in asked:
        outlines()
        board(pictured(sea(), WIDE * FINE, HIGH * FINE, 50))
    for name, draw in (("rides", rides), ("pawns", pawns), ("dice", dice), ("slips", slips)):
        if name in asked:
            draw()
    if "slips" in asked:
        for name, back in (("escalators", escalators_back()), ("eels", eels_back())):
            (CARDS / f"{name}.webp").write_bytes(pictured(back, 480, 288, 60))


main()
