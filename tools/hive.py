#!/usr/bin/env python3
"""Draws the tiles of Hive as app/src/main/res/raw/hivetiles.svg, with the insects as its own rulebook has them:
python3 tools/hive.py <Hive-Ultimate-rules-2024-UK.pdf>, which is free at gen42.com, with pymupdf, fonttools and playwright."""
import math
import sys

import pymupdf

from vectors import written

# Where each insect is drawn beside its rules, by page, in points
PLACES = [
    (0, 306, 324, 349, 361),
    (0, 612, 307, 652, 356),
    (0, 304, 428, 341, 474),
    (0, 608, 132, 639, 177),
    (0, 612, 514, 652, 556),
    (1, 48, 438, 91, 488),
    (1, 41, 198, 76, 240),
    (1, 342, 129, 380, 172),
]

# As photos have them, a little lighter on black where they would hardly show
BRIGHT = ["#f3a81f", "#8a4a26", "#8a78cf", "#2f9e41", "#2f8fc9", "#767d86", "#c9222f", "#1fa08a"]
LIT = ["#f6ae2b", "#a8623a", "#9a89dd", "#36ab49", "#359bd6", "#a2a8b0", "#d8303a", "#2bb29b"]

# The face of a tile, its rim that catches the light, and its side
SLABS = [("#f5e9cf", "#fffaf0", "#cdb98f"), ("#1d1d20", "#4a4a50", "#050506")]

# A tile in pixels, a hexagon with a corner at the top, as seen from a little to this side of it, and how long the insect on it is from corner to corner
WIDE, TALL = 208, 256
THICK = 16
INSECT = 166


def hexagon(left, top, inset, drop=0.0, round_by=14):
    """A path around the face of the tile there, so far in from its edge, with its corners rounded."""
    radius_x, radius_y = (WIDE / 2 - inset) / math.cos(math.pi / 6), (TALL - THICK) / 2 - inset
    corners = [(left + WIDE / 2 + radius_x * math.sin(math.pi / 3 * at), top + (TALL - THICK) / 2 + drop - radius_y * math.cos(math.pi / 3 * at)) for at in range(6)]
    steps = []

    for at, (x, y) in enumerate(corners):
        def toward(other):
            far = math.dist((x, y), other)
            return x + (other[0] - x) * round_by / far, y + (other[1] - y) * round_by / far

        start, end = toward(corners[at - 1]), toward(corners[(at + 1) % 6])
        steps += [("L" if steps else "M", [start]), ("Q", [(x, y), end])]

    return written(steps + [("Z", [])])


def parts_of(page, left, top, right, bottom):
    """What an insect is drawn of, with the middle of it all and its size from corner to corner."""
    place = pymupdf.Rect(left, top, right, bottom)
    parts = [part for part in page.get_drawings() if part["fill"] and place.contains(part["rect"]) and part["rect"].width > 0.3]
    box = pymupdf.Rect(min(part["rect"].x0 for part in parts), min(part["rect"].y0 for part in parts), max(part["rect"].x1 for part in parts), max(part["rect"].y1 for part in parts))

    return parts, ((box.x0 + box.x1) / 2, (box.y0 + box.y1) / 2), math.hypot(box.width, box.height)


def insect(left, top, parts, middle, size):
    """One path of all its parts, in the middle of the tile there."""
    def at(point):
        return left + WIDE / 2 + (point.x - middle[0]) * INSECT / size, top + (TALL - THICK) / 2 + (point.y - middle[1]) * INSECT / size

    steps = []
    for part in parts:
        last = None
        for kind, *points in part["items"]:
            if last is None or math.dist(last, points[0]) > 0.001:
                steps += [("Z", [])] * bool(last) + [("M", [at(points[0])])]
            steps.append(("L" if kind == "l" else "C", [at(point) for point in points[1:]]))
            last = points[-1]
        steps.append(("Z", []))

    return written(steps)


book = pymupdf.open(sys.argv[1])
insects = [parts_of(book[page], *place) for page, *place in PLACES]
width, height = WIDE * len(insects), TALL * 2

print(f'<svg xmlns="http://www.w3.org/2000/svg" width="{width}" height="{height}" viewBox="0 0 {width} {height}" preserveAspectRatio="none">')
for row, ((face, rim, side), inks) in enumerate(zip(SLABS, (BRIGHT, LIT))):
    for column, (drawn, ink) in enumerate(zip(insects, inks)):
        there = WIDE * column, TALL * row
        print(f'<path fill="{side}" d="{hexagon(*there, 1, THICK - 1)}{hexagon(*there, 1, THICK / 2)}"/>')
        print(f'<path fill="{rim}" d="{hexagon(*there, 1)}"/>')
        print(f'<path fill="{face}" d="{hexagon(*there, 6, 1)}"/>')
        print(f'<path fill="{ink}" d="{insect(*there, *drawn)}"/>')
print("</svg>")
