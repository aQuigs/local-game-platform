#!/usr/bin/env python3
"""Draws the civilization cards, the rows of their action cards, the tokens, the hourglass and the box of We're Doomed!, as app/src/main/res/raw/{civilizations,doomedactions,doomedtokens,doomedbox}.svg,
and the back of its events, as a picture in its module, and cuts their fonts, raleway.ttf and solway.ttf, down to what English needs:
python3 tools/doomed.py <folder>, with pillow, numpy, scipy, potracer, fonttools and playwright. The leaders, the icons and the eagle are traced from the scans and rulebook pictures in the
folder, and the letters are the outlines of Raleway and Solway, both under the Open Font License, which it holds too."""
import io
import math
import pathlib
import sys

import numpy as np
import potrace
from fontTools import subset
from fontTools.pens.recordingPen import DecomposingRecordingPen
from fontTools.pens.basePen import decomposeQuadraticSegment
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont
from PIL import Image, ImageFilter
from playwright.sync_api import sync_playwright
from scipy import ndimage

FOLDER = pathlib.Path(sys.argv[1])
ROOT = pathlib.Path(__file__).parent.parent
RAW = ROOT / "app/src/main/res/raw"
CARDS = ROOT / "games/weredoomed/src/main/resources/cards/were_doomed"
FONTS = RAW.parent / "font"

# A card of a civilization as it is scanned
WIDE, TALL = 933, 545
CREAM = "#fdefd8"

# How far down the dark band along the top starts, and how far across it ends
BAND, SLOPE = 90, 600


class Font:
    def __init__(self, file, **axes):
        font = TTFont(FOLDER / file)
        self.font = instantiateVariableFont(font, axes) if axes else font
        self.glyphs, self.names, self.em = self.font.getGlyphSet(), self.font.getBestCmap(), self.font["head"].unitsPerEm
        kerned = [table for lookup in self.font["GPOS"].table.LookupList.Lookup for table in lookup.SubTable if lookup.LookupType in (2, 9)] if "GPOS" in self.font else []
        self.pairs = [getattr(table, "ExtSubTable", table) for table in kerned]

    def kern(self, left, right):
        for pair in self.pairs:
            if type(pair).__name__ != "PairPos" or left not in pair.Coverage.glyphs:
                continue
            if pair.Format == 1:
                for record in pair.PairSet[pair.Coverage.glyphs.index(left)].PairValueRecord:
                    if record.SecondGlyph == right:
                        return record.Value1.XAdvance if record.Value1 else 0
            else:
                value = pair.Class1Record[pair.ClassDef1.classDefs.get(left, 0)].Class2Record[pair.ClassDef2.classDefs.get(right, 0)].Value1
                if value and getattr(value, "XAdvance", 0):
                    return value.XAdvance
        return 0

    def set(self, words, size, spacing=0):
        """The outlines of [words] from 0, 0 at their left on their line, and how wide they are."""
        scale, x, steps, last = size / self.em, 0, [], None
        for letter in words:
            name = self.names[ord(letter)]
            # Numerals as tall as capitals, where a font has those apart
            name = next((lining for lining in (f"{name}.lf", f"{name}.lnum") if lining in self.glyphs), name)
            x += self.kern(last, name) if last else 0
            pen = DecomposingRecordingPen(self.glyphs)
            self.glyphs[name].draw(pen)
            place = lambda point: ((x + point[0]) * scale, -point[1] * scale)
            for command, points in pen.value:
                if command == "qCurveTo":
                    steps += [("Q", [place(point) for point in part]) for part in decomposeQuadraticSegment(points)]
                else:
                    steps.append(({"moveTo": "M", "lineTo": "L", "curveTo": "C", "closePath": "Z"}[command], [place(point) for point in points]))
            x += self.glyphs[name].width + spacing * self.em
            last = name
        return steps, (x - spacing * self.em) * scale


HEAVY, BOLD, SLAB = Font("raleway.ttf", wght=850), Font("raleway.ttf", wght=700), Font("solway-l.ttf")
INK, PAPER = "#33231c", "#fbecd8"


def short(number):
    text = f"{number:.1f}".removesuffix(".0")
    return "0" if text == "-0" else text.replace("0.", ".", 1) if abs(number) < 1 else text


def written(steps):
    """In steps from where each part starts, so that the same shape elsewhere is written alike."""
    words, start, last = [], (0, 0), (0, 0)
    for command, points in steps:
        if command == "M":
            start, last = points[0], (0, 0)
            words.append(f"M{short(start[0])} {short(start[1])}".replace(" -", "-"))
            continue
        placed = [(round(px - start[0], 1), round(py - start[1], 1)) for px, py in points]
        words.append(command.lower() + " ".join(short(each - before) for point in placed for each, before in zip(point, last)).replace(" -", "-"))
        last = placed[-1] if placed else (0, 0)
    return "".join(words)


def turned(steps, degrees, about=(0, 0)):
    cos, sin = math.cos(math.radians(degrees)), math.sin(math.radians(degrees))
    move = lambda x, y: (about[0] + (x - about[0]) * cos - (y - about[1]) * sin, about[1] + (x - about[0]) * sin + (y - about[1]) * cos)
    return [(command, [move(*point) for point in points]) for command, points in steps]


def polygon(*points):
    return [("M", [points[0]])] + [("L", [point]) for point in points[1:]] + [("Z", [])]


def circle(x, y, radius):
    curve = radius * .5523
    return [("M", [(x + radius, y)]), ("C", [(x + radius, y + curve), (x + curve, y + radius), (x, y + radius)]), ("C", [(x - curve, y + radius), (x - radius, y + curve), (x - radius, y)]),
            ("C", [(x - radius, y - curve), (x - curve, y - radius), (x, y - radius)]), ("C", [(x + curve, y - radius), (x + radius, y - curve), (x + radius, y)]), ("Z", [])]


def rounded(x, y, wide, tall, round_by):
    curve = round_by * .4477
    return [("M", [(x + round_by, y)]), ("L", [(x + wide - round_by, y)]), ("C", [(x + wide - curve, y), (x + wide, y + curve), (x + wide, y + round_by)]),
            ("L", [(x + wide, y + tall - round_by)]), ("C", [(x + wide, y + tall - curve), (x + wide - curve, y + tall), (x + wide - round_by, y + tall)]),
            ("L", [(x + round_by, y + tall)]), ("C", [(x + curve, y + tall), (x, y + tall - curve), (x, y + tall - round_by)]),
            ("L", [(x, y + round_by)]), ("C", [(x, y + curve), (x + curve, y), (x + round_by, y)]), ("Z", [])]


def traced(mask, speck=20, scale=1.0):
    steps = []
    for curve in potrace.Bitmap(~mask).trace(turdsize=speck, alphamax=1.0, opttolerance=.5):
        at = lambda point: (point.x * scale, point.y * scale)
        steps.append(("M", [at(curve.start_point)]))
        for part in curve.segments:
            steps += [("L", [at(part.c)]), ("L", [at(part.end_point)])] if part.is_corner else [("C", [at(part.c1), at(part.c2), at(part.end_point)])]
        steps.append(("Z", []))
    return steps


class Sheet:
    def __init__(self, wide, tall):
        self.wide, self.tall, self.definitions, self.paths = wide, tall, {}, []
        self.place()

    def place(self, left=0, size=1.0):
        """Puts what is drawn from now on there, so many times as large."""
        self.left, self.size = left, size

    def laid(self, x, y):
        return self.left + x * self.size, y * self.size

    def defined(self, definition):
        return f"url(#{self.definitions.setdefault(definition, f'a{len(self.definitions)}')})"

    def glow(self, x, y, radius, *stops):
        """From its middle out, each stop a place, a color and how solid that is."""
        written_stops = "".join(f'<stop offset="{at}" stop-color="{color}"' + (f' stop-opacity="{solid}"' if solid != 1 else "") + "/>" for at, color, solid in stops)
        x, y = self.laid(x, y)
        return self.defined(f'<radialGradient id="{{id}}" gradientUnits="userSpaceOnUse" cx="{short(x)}" cy="{short(y)}" r="{short(radius * self.size)}">{written_stops}</radialGradient>')

    def fade(self, x, y, to_x, to_y, *stops):
        written_stops = "".join(f'<stop offset="{at}" stop-color="{color}"' + (f' stop-opacity="{solid}"' if solid != 1 else "") + "/>" for at, color, solid in stops)
        (x, y), (to_x, to_y) = self.laid(x, y), self.laid(to_x, to_y)
        return self.defined(f'<linearGradient id="{{id}}" gradientUnits="userSpaceOnUse" x1="{short(x)}" y1="{short(y)}" x2="{short(to_x)}" y2="{short(to_y)}">{written_stops}</linearGradient>')

    def draw(self, steps, fill, x=0, y=0, scale=1.0, solid=1.0, holes=False):
        steps = [(command, [self.laid(x + px * scale, y + py * scale) for px, py in points]) for command, points in steps]
        self.paths.append(f'<path fill="{fill}"' + (f' fill-opacity="{solid}"' if solid != 1 else "") + (' fill-rule="evenodd"' if holes else "") + f' d="{written(steps)}"/>')

    def words(self, font, words, size, x, y, fill, align=.5, spacing=0, widest=None, shadow=None):
        steps, wide = font.set(words, size, spacing)
        scale = min(1, widest / wide) if widest else 1
        left = x - wide * scale * align
        if shadow:
            color, across, down, many = shadow
            for layer in range(many, 0, -1):
                self.draw(steps, color, left + across * layer / many, y + down * layer / many, scale)
        self.draw(steps, fill, left, y, scale)
        return left, wide * scale

    @property
    def text(self):
        return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{self.wide}" height="{self.tall}" viewBox="0 0 {self.wide} {self.tall}" preserveAspectRatio="none">\n'
                + "".join(definition.format(id=id_) + "\n" for definition, id_ in self.definitions.items()) + "\n".join(self.paths) + "\n</svg>\n")

    def write(self, name):
        (RAW / f"{name}.svg").write_text(self.text)
        print(name, len(self.text))


# The icons, about 0, 0, each 100 across

def gear():
    """Six teeth, wider at their tips than where they meet, with a diamond of a hole."""
    teeth = [(34, -14), (50, -12), (50, 12), (34, 14)]
    points = [(math.cos(math.radians(60 * tooth + 30)) * x - math.sin(math.radians(60 * tooth + 30)) * y, math.sin(math.radians(60 * tooth + 30)) * x + math.cos(math.radians(60 * tooth + 30)) * y)
              for tooth in range(6) for x, y in teeth]
    return polygon(*points) + polygon((0, -5), (-5, 0), (0, 5), (5, 0))


def sunburst(radius=11, reach=30):
    rays = [step for ray in range(16) for step in turned(polygon((-1, -radius - 2), (1, -radius - 2), (1, -(reach if ray % 2 == 0 else reach * .72)), (-1, -(reach if ray % 2 == 0 else reach * .72))), ray * 22.5)]
    return circle(0, 0, radius) + rays


def triangle(size=50, at=6):
    return polygon((0, -size + at), (size * .95, size * .72 + at), (-size * .95, size * .72 + at))


def sheet_of_paper(ink, paper):
    page = [(polygon((-36, -48), (16, -48), (38, -26), (38, 48), (-36, 48)), ink), (polygon((-31, -43), (12, -43), (12, -22), (33, -22), (33, 43), (-31, 43)), paper)]
    lines = [line for row, ends in enumerate(((22,), (6, 26), (-8, 26), (14, 26), (-2, 22), (10, 26), (-10, 8))) for line in dashes(-25, -14 + row * 8, *ends)]
    return page + [(lines, ink)]


def dashes(start, y, *ends):
    for end in ends:
        yield from polygon((start, y), (end, y), (end, y + 4), (start, y + 4))
        start = end + 3


def crosshair():
    ring = polygon((0, -50), (50, 0), (0, 50), (-50, 0)) + polygon((0, -42), (-42, 0), (0, 42), (42, 0))
    needles = [step for turn in range(8) for step in turned(polygon((0, -3), (1.6, -3), (3.4, -(40 if turn % 2 == 0 else 24)), (-3.4, -(40 if turn % 2 == 0 else 24)), (-1.6, -3)), turn * 45)]
    return ring, needles


def trefoil():
    blade = [("M", [(4, -7)])] + [("L", [(math.sin(math.radians(turn)) * 48, -math.cos(math.radians(turn)) * 48)]) for turn in range(30, -31, -5)] + [("L", [(-4, -7)]), ("Z", [])]
    return [step for turn in (60, 180, 300) for step in turned(blade, turn)]


def icon(sheet, action, x, y, size, ink, light):
    scale = size / 100
    if action == "PRODUCE":
        sheet.draw(gear(), ink, x, y, scale, holes=True)
    elif action == "INDOCTRINATE":
        sheet.draw(triangle(), ink, x, y, scale)
        sheet.draw(sunburst(), light, x, y + 14 * scale, scale * .8)
    elif action == "PROPAGANDIZE":
        for steps, color in sheet_of_paper(ink, light):
            sheet.draw(steps, color, x, y, scale)
    elif action == "INVADE":
        for steps in crosshair():
            sheet.draw(steps, ink, x, y, scale, holes=True)
    else:
        sheet.draw(trefoil(), ink, x, y, scale)


# What each civilization is good at and says of it, its ink, its colors from the middle out, those of its two edges, where its title starts in the scan, and how many players it takes
CIVILIZATIONS = {
    "autocracy": ("NUKE", "NUKES", ("FOR 5", "RESOURCES"), "#40392a", ("#f6d66b", "#d9a632", "#b27a25"), ("#c08a2c", "#a06f26"), 290, 4),
    "democracy": ("INVADE", "INVADES", ("FOR FREE",), "#54261a", ("#f9b08c", "#ef7a52", "#e0512f"), ("#e2552f", "#cc4226"), 268, 4),
    "corporatocracy": ("PROPAGANDIZE", "PROPAGANDIZES", ("FOR FREE",), "#2c3524", ("#c9d6ae", "#7f9e6a", "#4e7a45"), ("#3c7a45", "#2f6a3c"), 205, 4),
    "theocracy": ("INDOCTRINATE", "INDOCTRINATES", ("2", "INFLUENCE"), "#2e2240", ("#e3b9c6", "#a27a9c", "#6f5284"), ("#64498a", "#523c78"), 250, 4),
    "technocracy": ("PRODUCE", "PRODUCES", ("3", "RESOURCES"), "#1c2c48", ("#dccfd6", "#a39bb0", "#6e7898"), ("#54679a", "#42588a"), 250, 5),
}


def leader(name, title):
    """Whoever leads it, as what is dark and what of that is light."""
    scan = Image.open(FOLDER / f"front-{name}.png").convert("RGB")
    gray = np.asarray(scan.resize((WIDE * 2, TALL * 2), Image.Resampling.LANCZOS).filter(ImageFilter.GaussianBlur(2)).convert("L")).astype(int)
    ground = gray[760:1040, 840:1760]
    dark = gray < (gray[960:1040, 40:400].mean() + np.percentile(ground, 20)) / 2
    light = gray > (gray[60:120, 1800:1850].mean() + np.percentile(ground, 90)) / 2 - 6

    # Clear of the band along the top, which is as dark and drawn, of the edge along the foot, and of the title
    across, rows = np.arange(WIDE * 2), np.arange(TALL * 2)[:, None]
    dark &= (rows > (BAND - across / 2 * BAND / SLOPE) * 2 - 8) & (rows < 1050)
    for mask in dark, light:
        mask[270:480, title * 2 - 26:] = mask[:, 780:] = False
        mask[:12] = False
    # Nor the edges of the scan, whose corners are cut
    light[:30, :40] = light[1036:, :] = False
    light[:, :6] = light[:, 6:7]

    patches, _ = ndimage.label(dark)
    lit, many = ndimage.label(light)
    lit = np.isin(lit, 1 + np.flatnonzero(ndimage.sum(light, lit, range(1, many + 1)) > 60))
    # Dark also under what is light, so that no seam shows between the two
    body = patches == patches[1000, 120]
    figure = ndimage.binary_fill_holes(ndimage.binary_closing(body | lit, iterations=4)) | body
    figure[1036:] = figure[1036]

    return traced(figure, 60, .5), traced(lit, 30, .5)


def civilizations():
    size = .75
    sheet = Sheet(round(WIDE * size) * 5, round(TALL * size))
    for place, (name, (action, does, how, ink, (near, middle, far), (edge, foot), title, players)) in enumerate(CIVILIZATIONS.items()):
        sheet.place(place * round(WIDE * size), size)
        sheet.draw(polygon((0, 0), (WIDE, 0), (WIDE, TALL), (0, TALL)), sheet.glow(560, 300, 560, (0, near, 1), (.55, middle, 1), (1, far, 1)))

        many = len(sheet.paths)
        icon(sheet, action, 560, 300, 430, ink, near)
        sheet.paths[many:] = [path.replace("<path ", '<path fill-opacity=".1" ') for path in sheet.paths[many:]]

        sheet.draw(polygon((0, BAND - 3), (SLOPE, 0), (WIDE, 0), (0, BAND + 33)), edge)
        sheet.draw(polygon((0, 0), (SLOPE, 0), (0, BAND)), ink)
        sheet.draw(polygon((330, 527), (WIDE, 499), (WIDE, TALL), (330, TALL)), foot)

        body, lit = leader(name, title)
        sheet.draw(body, ink)
        sheet.draw(lit, CREAM)

        # The corner with its icon
        sheet.draw([("M", [(818, 0)]), ("L", [(WIDE, 0)]), ("L", [(WIDE, 116)]), ("L", [(868, 116)]), ("C", [(840, 116), (818, 94), (818, 66)]), ("Z", [])], CREAM)
        icon(sheet, action, 872, 58, 80, ink, CREAM)

        left = title + 4
        middle_of = (left + 912) / 2
        sheet.words(HEAVY, name.upper(), 104, 912, 212, CREAM, align=1, widest=912 - left, shadow=(ink, -14, 24, 12))
        sheet.words(HEAVY, f"· {does} ·", 62, middle_of, 306, ink, widest=620, spacing=.01)
        words = [BOLD.set(word, 42)[1] for word in how]
        token = 52 if len(how) > 1 else 0
        start = middle_of - (sum(words) + (token + 20 if token else 0)) / 2
        sheet.words(BOLD, how[0], 42, start, 362, ink, align=0)
        if token:
            (influence if action == "INDOCTRINATE" else resource)(sheet, start + words[0] + 10 + token / 2, 347, token)
            sheet.words(BOLD, how[1], 42, start + words[0] + token + 20, 362, ink, align=0)
        sheet.words(SLAB, f"{players}+Players", 27, 912, 524, ink, align=1)
    sheet.write("civilizations")


def resource(sheet, x, y, wide):
    sheet.draw(circle(0, 0, 50), "#d8d2c4", x, y + wide * .02, wide / 100)
    sheet.draw(circle(0, 0, 49), "#fbfaf6", x, y - wide * .01, wide / 100)
    sheet.draw(gear(), "#0c0c0c", x, y, wide / 100 * .62, holes=True)


def influence(sheet, x, y, wide):
    sheet.draw(circle(0, 0, 50), "#000000", x, y + wide * .02, wide / 100)
    sheet.draw(circle(0, 0, 49), "#1b1b1b", x, y - wide * .01, wide / 100)
    sheet.draw(triangle(34, 4) + triangle(26, 4)[::1], "#fbfaf6", x, y, wide / 100, holes=True)
    sheet.draw(sunburst(5, 17), "#fbfaf6", x, y + wide * .08, wide / 100)


# What an action says it does, and then as the bonus of a civilization
ACTIONS = {
    "PRODUCE": (("Gain 2 Resources",), "technocracy", ("Gain 3 Resources",)),
    "INDOCTRINATE": (("Gain 1 Influence",), "theocracy", ("Gain 2 Influence",)),
    "PROPAGANDIZE": (("Spend 1 Resource to steal", "1 Influence from a player"), "corporatocracy", ("Steal 1 Influence from a", "player (for free)")),
    "INVADE": (("Spend 1 Influence to steal", "2 Resources from a player"), "democracy", ("Steal 2 Resources from a", "player (for free)")),
    "NUKE": (("Spend 8 Resources to", "eliminate a player"), "autocracy", ("Spend 5 Resources to", "eliminate a player")),
}


def actions():
    """Each as a row of an action card, and then as the row of whoever is best at it."""
    wide, tall = 1080, 100
    sheet = Sheet(wide, tall * 10)
    for place, (action, (does, best, bonus)) in enumerate(ACTIONS.items()):
        for row, lines in (place, does), (place + 5, bonus):
            y = row * tall
            _, _, _, ink, (near, middle, _), (edge, _), _, _ = CIVILIZATIONS[best]
            ink = ink if row > 4 else INK
            sheet.draw(polygon((0, y), (wide, y), (wide, y + tall), (0, y + tall)), sheet.fade(0, y, wide, y, (0, edge, 1), (.5, middle, 1), (1, near, 1)) if row > 4 else PAPER)
            sheet.draw(polygon((40, y + tall - 3), (wide - 40, y + tall - 3), (wide - 40, y + tall), (40, y + tall)), INK)
            icon(sheet, action, 88, y + 49, 70, ink, middle if row > 4 else PAPER)
            if row > 4:
                steps, long = BOLD.set("BONUS", 20)
                sheet.draw(turned(steps, -90), ink, 34, y + 49 + long / 2)
            sheet.words(HEAVY, f"{action}:", 37, 442, y + 63, ink, align=1)
            for line, words in enumerate(lines):
                sheet.words(SLAB, words, 41, 464, y + (64 if len(lines) == 1 else 43 + line * 41), ink, align=0, widest=600)
    sheet.write("doomedactions")


def eagle():
    """That of the box, about its middle, 100 across."""
    scan = np.asarray(Image.open(FOLDER / "box.png").convert("RGB").crop((780, 868, 1080, 1128)).resize((900, 780), Image.Resampling.LANCZOS)).astype(int)
    steps = traced(scan[:, :, 2] < 140, 200)
    points = [point for _, part in steps for point in part]
    (left, right), (top, foot) = ((min(axis), max(axis)) for axis in zip(*points))
    scale = 100 / (right - left)
    return [(command, [((x - (left + right) / 2) * scale, (y - (top + foot) / 2) * scale) for x, y in part]) for command, part in steps]


def hexagon(size, wide=.5):
    return polygon((-size, 0), (-size * wide, -size * .87), (size * wide, -size * .87), (size, 0), (size * wide, size * .87), (-size * wide, size * .87))


def emblem(sheet, x, y, scale, ink, rocket, solid=1.0):
    """A hexagon that a rocket leaves through, on what is left of it."""
    sheet.draw(polygon((-62, -88), (62, -88), (112, 0), (80, 56), (-80, 56), (-112, 0)), ink, x, y, scale, solid)
    for side in 1, -1:
        sheet.draw(polygon((side * 92, 66), (side * 30, 66), (side * 18, 82), (side * 34, 118), (side * 62, 118)), ink, x, y, scale, solid)
        sheet.draw(polygon((0, -78), (side * 11, -54), (side * 11, 24), (side * 26, 42), (side * 26, 76), (side * 11, 62), (0, 62)), rocket[side > 0], x, y, scale)


def medal(sheet, x, y, wide, ink):
    scale = wide / 100
    sheet.draw(circle(0, 0, 50) + circle(0, 0, 46), ink, x, y, scale, holes=True)
    sheet.draw(hexagon(34) + hexagon(29), ink, x, y, scale, holes=True)
    sheet.draw(polygon((-9, -20), (9, -20), (20, 0), (9, 20), (-9, 20), (-20, 0)), ink, x, y, scale)
    for dot in range(8):
        turn = math.radians(dot * 45 + 22.5)
        sheet.draw(circle(math.cos(turn) * 40, math.sin(turn) * 40, 1.8), ink, x, y, scale)


def coin(sheet, x, y, wide):
    scale = wide / 100
    sheet.draw(circle(0, 0, 50), "#151413", x, y + 1.5 * scale, scale)
    sheet.draw(circle(0, 0, 49), "#f7f5f1", x, y, scale)
    for edge in range(8):
        half = 13 if edge % 2 == 0 else 4
        turns = [math.radians(edge * 45 + turn) for turn in (-half, 0, half)]
        rim = [(math.cos(turn) * reach, math.sin(turn) * reach) for reach, order in ((49, turns), (41, turns[::-1])) for turn in order]
        sheet.draw(polygon(*rim), "#151413", x, y, scale)
    sheet.draw(circle(0, 0, 39), "#ff9310", x, y, scale)
    sheet.draw(circle(0, 0, 36.5) + circle(0, 0, 34.5), "#f4571b", x, y, scale, holes=True)
    sheet.draw(EAGLE, "#f4571b", x, y + 8 * scale, scale * .56)
    sheet.draw(hexagon(11) + hexagon(9.2), "#f4571b", x, y - 20 * scale, scale, holes=True)
    sheet.words(HEAVY, "1", 13 * scale, x, y - 15.4 * scale, "#f4571b")


def bag(sheet, x, y, wide, cloth, shade, mark):
    scale = wide / 100
    body = [("M", [(-13, -24)]), ("C", [(-22, -8), (-36, 8), (-40, 34)]), ("C", [(-41, 42), (-38, 46), (-30, 46)]), ("C", [(-10, 48), (10, 48), (30, 46)]), ("C", [(38, 46), (41, 42), (40, 34)]),
            ("C", [(36, 8), (22, -8), (13, -24)]), ("C", [(18, -30), (20, -34), (22, -40)]), ("C", [(8, -36), (-8, -36), (-22, -40)]), ("C", [(-20, -34), (-18, -30), (-13, -24)]), ("Z", [])]
    sheet.draw(body, cloth, x, y, scale)
    for fold in (-9, -26, -20, 20), (0, -26, 2, -2), (9, -26, 20, 16):
        left, top, foot, down = fold
        sheet.draw(polygon((left - 1, top), (left + 1, top), (foot, down)), shade, x, y, scale)
    sheet.draw(rounded(-15, -28, 30, 5, 2.5), "#2a2a2c", x, y, scale)
    sheet.draw(circle(0, -30, 6), "#121213", x, y, scale)
    mark(sheet, x, y + 17 * scale, 44 * scale)


def hourglass(sheet, x, y, tall, full):
    """With that much of its sand still at the top."""
    scale = tall / 100
    sand = sheet.fade(x - 18 * scale, y, x + 18 * scale, y, (0, "#e8640c", 1), (.45, "#ff9a2e", 1), (1, "#ec6a10", 1))
    half = lambda down: 15.5 if abs(down) > 16 else 2 + 13.5 * math.sin(abs(down) / 16 * math.pi / 2) ** 1.3
    glass = [(-half(down), down) for down in range(-31, 34)] + [(half(down), down) for down in range(33, -32, -1)]
    sheet.draw(polygon(*glass), "#e9eef0", x, y, scale, .82)

    if full > 0:
        top = -2 - 25 * full ** .6
        rows = [top + (-1 - top) * step / 12 for step in range(13)]
        sheet.draw(polygon(*[(-half(row) + 1, row) for row in rows], *[(half(row) - 1, row) for row in reversed(rows)]), sand, x, y, scale)
        sheet.draw(polygon((-.6, -2), (.6, -2), (.6, 32), (-.6, 32)), "#ff8f22", x, y, scale)
    if full < 1:
        high = 21 * (1 - full) ** .6
        heap = [(across, 33 - high * (1 - (abs(across) / 15) ** 1.7)) for across in range(-15, 16)]
        sheet.draw(polygon((-15, 33), *heap, (15, 33)), sand, x, y, scale)

    sheet.draw(polygon((-12, -29), (-9.5, -29), (-9.5, -14), (-12, -17)) + polygon((-12, 17), (-9.5, 14), (-9.5, 31), (-12, 31)), "#ffffff", x, y, scale, .55)
    for cap, high in (-46, 15), (32, 14):
        sheet.draw(rounded(-19, cap, 38, high, 3), sheet.fade(x - 19 * scale, y, x + 19 * scale, y, (0, "#0b0b0c", 1), (.3, "#3a3a3d", 1), (.6, "#17171a", 1), (1, "#050506", 1)), x, y, scale)
    oval = [(command, [(px, py * .16 - 46) for px, py in points]) for command, points in circle(0, 0, 21.5)]
    sheet.draw(oval, "#151413", x, y + scale * 1.2, scale)
    sheet.draw([(command, [(px * .95, (py + 46) * .95 - 46) for px, py in points]) for command, points in oval], "#ff7d2a", x, y, scale)


def button(sheet, x, y, wide, up):
    """A red one that stands so far `up` from its ring."""
    scale = wide / 100
    sheet.draw(circle(0, 0, 50), "#0b0b0c", x, y + 2 * scale, scale)
    sheet.draw(circle(0, 0, 49), sheet.fade(x, y - 49 * scale, x, y + 49 * scale, (0, "#8e8e93", 1), (.5, "#4a4a4e", 1), (1, "#29292c", 1)), x, y, scale)
    sheet.draw(circle(0, 0, 39), "#161013", x, y, scale)
    sheet.draw(circle(0, 0, 35), "#7a0c0c", x, y + 3 * scale, scale)
    sheet.draw(circle(0, 0, 35), sheet.glow(x - 10 * scale, y - (up + 14) * scale, 52 * scale, (0, "#ff7a66", 1), (.35, "#e8231c", 1), (1, "#a80f10", 1)), x, y - (up - 3) * scale, scale)


# The minutes that an hourglass has left, for each picture of it, which come quicker as it runs out
LEFT = [0, .25, .5, .75, 1, 1.5, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15]


def tokens():
    side = 200
    sheet = Sheet(side * 5, side * 6)
    middle = lambda place: (place % 5 * side + side / 2, place // 5 * side + side / 2)
    resource(sheet, *middle(0), 184)
    influence(sheet, *middle(1), 184)
    coin(sheet, *middle(2), 188)
    bag(sheet, *middle(3), 196, "#f4f3f0", "#cfccc6", lambda *at: sheet.draw(gear(), "#141414", at[1], at[2], at[3] / 100, holes=True))
    bag(sheet, *middle(4), 196, "#1c1c1f", "#3b3b40", lambda *at: (sheet.draw(triangle(50, 0) + triangle(41, 0), "#d9d6e4", at[1], at[2], at[3] / 100, holes=True), sheet.draw(sunburst(8, 24), "#d9d6e4", at[1], at[2] + 5, at[3] / 100)))
    for place, minutes in enumerate(LEFT):
        hourglass(sheet, *middle(place + 5), 196, minutes / 15)
    button(sheet, *middle(25), 184, 14)
    button(sheet, *middle(26), 184, 3)
    sheet.write("doomedtokens")


def box():
    """Open, from above: what goes into the Project, and its lid beside that."""
    wide, tall, wall, lid = 900, 662, 14, 590
    sheet = Sheet(wide, tall)
    whole = lambda left, top, right, foot: polygon((left, top), (right, top), (right, foot), (left, foot))
    sheet.draw(rounded(0, 0, wide, tall, 8), "#4a2d20")
    sheet.draw(whole(wall, wall, lid, tall - wall), sheet.glow(300, 300, 440, (0, "#c69468", 1), (.7, "#b27f54", 1), (1, "#8d6040", 1)))
    for edge in ((wall, 0, wall + 46, 0), whole(wall, wall, wall + 46, tall - wall)), ((lid, 0, lid - 60, 0), whole(lid - 60, wall, lid, tall - wall)), ((0, wall, 0, wall + 46), whole(wall, wall, lid, wall + 46)):
        sheet.draw(edge[1], sheet.fade(*edge[0], (0, "#2b170d", .55), (1, "#2b170d", 0)))
    emblem(sheet, 302, 232, 1.62, "#7d5237", ("#a87650", "#936440"), .8)
    sheet.words(HEAVY, "THE PROJECT", 86, 302, 262, "#dcb48c", widest=500, shadow=("#4a2d20", -8, 14, 7))

    sheet.draw(whole(lid, wall, wide - wall, tall - wall), sheet.fade(lid, 0, wide, 0, (0, "#c99a6e", 1), (1, "#bd8a5c", 1)))
    right = (lid + wide - wall) / 2
    sheet.draw([(command, [(-x, -y) for x, y in points]) for command, points in EAGLE], "#5d3a28", right, 122, 1.8)
    medal(sheet, right, tall / 2, 160, "#5d3a28")
    sheet.draw(EAGLE, "#5d3a28", right, tall - 122, 1.8)
    sheet.write("doomedbox")


def back():
    wide, tall = 500, 700
    sheet = Sheet(wide, tall)
    whole = polygon((0, 0), (wide, 0), (wide, tall), (0, tall))
    sheet.draw(whole, sheet.glow(250, 350, 330, (0, "#fbaa4c", 1), (.6, "#f1862a", 1), (1, "#dd6a1e", 1)))
    for y, up in (0, 1), (tall, -1):
        at = lambda *points: polygon(*((x, y + up * down) for x, down in points))
        sheet.draw(at((0, 0), (0, 235), (250, 145), (wide, 235), (wide, 0)), "#e2741f", solid=.55)
        sheet.draw(at((0, 0), (0, 145), (wide, 145), (wide, 0)), "#a0561f")
        sheet.draw(at((0, 0), (0, 107), (250, 145), (wide, 107), (wide, 0)), "#22130e")
    emblem(sheet, 250, 330, 1.72, "#8b4a1c", ("#ffb85e", "#f39536"), .9)
    sheet.words(HEAVY, "EVENT", 118, 254, 362, "#fff6e6", widest=400, shadow=("#22130e", -10, 20, 10))

    with sync_playwright() as playwright:
        tab = playwright.chromium.launch().new_page(viewport={"width": wide, "height": tall})
        tab.set_content(f"<style>body {{ margin: 0 }} svg {{ display: block }}</style>{sheet.text}")
        picture = Image.open(io.BytesIO(tab.screenshot())).convert("RGB").resize((300, 420), Image.Resampling.LANCZOS)
    CARDS.mkdir(parents=True, exist_ok=True)
    picture.save(CARDS / "back.webp", quality=88, method=6)


def fonts():
    letters = [chr(code) for code in range(32, 127)] + list("‘’“”–—…éñ")
    for name, font in ("raleway", Font("raleway.ttf", wght=800).font), ("solway", SLAB.font):
        cut = subset.Subsetter(subset.Options(layout_features=["kern", "liga", "lnum"], hinting=False, name_IDs=[0, 13, 14]))
        cut.populate(text="".join(letters))
        cut.subset(font)
        font.save(FONTS / f"{name}.ttf")
        print(name, (FONTS / f"{name}.ttf").stat().st_size)


if __name__ == "__main__":
    EAGLE = eagle()
    civilizations()
    actions()
    tokens()
    box()
    back()
    fonts()
