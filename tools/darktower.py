#!/usr/bin/env python3
"""Writes the map of Dark Tower and the outlines of its spaces, from what was measured on the real board, and where things are in the picture
of its tower, from what tools/tower.html says: python3 tools/darktower.py board.json tower.json, at the root of the repo

A space is a line: what it is called, its kind and kingdom, its center, what touches it, and for a Citadel where its flag
stands. An outline is one too: what its space is called, and its corners. Points are in thousandths of how wide the board is, and
the tower is in pixels of its picture, its numerals as the paths of an SVG."""
import json
import math
import sys

MAP = "games/darktower/src/main/resources/darktower/spaces.txt"
OUTLINES = "table/src/main/resources/board/darktower.txt"
TOWER = "table/src/main/resources/board/tower.json"

# How far a simpler outline may be from the true one
STRAY = 1

# The tower's numerals, two of which are so wide and so tall: the segments of each, and the corners of those
DISPLAY = (92, 66)
APART = 50
LEAN = math.tan(math.radians(5))
NUMERALS = ["abcdef", "bc", "abdeg", "abcdg", "bcfg", "acdfg", "acdefg", "abc", "abcdefg", "abcdfg"]
SEGMENTS = {
    "a": [(9, 2), (31, 2), (26, 8), (14, 8)],
    "b": [(33, 4), (37, 8), (37, 27), (33, 31), (29, 27), (29, 10)],
    "c": [(33, 35), (37, 39), (37, 58), (33, 62), (29, 58), (29, 39)],
    "d": [(9, 64), (31, 64), (26, 58), (14, 58)],
    "e": [(7, 35), (11, 39), (11, 58), (7, 62), (3, 58), (3, 39)],
    "f": [(7, 4), (11, 8), (11, 27), (7, 31), (3, 27), (3, 10)],
    "g": [(9, 33), (14, 28), (26, 28), (31, 33), (26, 38), (14, 38)],
}

# How far it is from each stop of the film to the next
BESIDE = 480

# So many cells of the app's board are as wide as the real one
COLUMNS = 200

# Its base is drawn so many times as large as in the picture of it that is out
LESS = .7

# It is always in sight from so far over the numerals to so far under the lowest picture
OVER, UNDER = 45, 32


def written(points):
    return " ".join(f"{round(x)},{round(y)}" for x, y in points)


def box(corners):
    return dict(zip(("left", "top", "right", "bottom"), map(round, corners)))


def point(at):
    return dict(zip(("x", "y"), map(round, at)))


def standing(tower, cell):
    """Where things are in its picture, and in those of it getting up from a board with so many millimeters to a [cell]."""
    start, top, end, bottom = tower["digits"]
    size = (end - start) / DISPLAY[0]
    over = (bottom - top - DISPLAY[1] * size) / 2
    rise = tower["rise"]
    base = tower["base"]
    corner = [out - each for out, each in zip(tower["at"], base["at"])]

    def numeral(segments):
        return " ".join(f"M{written((start + (x + 4 - y * LEAN) * size, top + over + y * size) for x, y in SEGMENTS[each])}Z" for each in segments)

    return {
        **dict(zip(("width", "height"), tower["size"])),
        "top": round(top - OVER),
        "bottom": round(tower["pictures"][-1][3] + UNDER),
        "window": box(tower["window"]),
        "pictures": [*map(box, tower["pictures"])],
        "beside": BESIDE,
        "numerals": [*map(numeral, NUMERALS)],
        "apart": round(APART * size),
        "anchor": point(tower["at"]),
        "rise": {
            "views": rise["views"],
            **dict(zip(("width", "height"), rise["size"])),
            "anchor": point(rise["at"]),
            "over": tower["over"] * rise["scale"],
            "cell": round(cell * rise["scale"], 2),
            "larger": tower["scale"] / rise["scale"],
        },
        "base": {
            "width": round(base["size"][0] * LESS),
            "height": round(base["size"][1] * LESS),
            "keypad": box(each * LESS for each in base["keypad"]),
            "under": box([*corner, *(at + side for at, side in zip(corner, base["size"]))]),
        },
    }


def space(of, scale):
    def scaled(at):
        return " ".join(f"{round(each * scale)}" for each in at)

    flag = [scaled(of["emblem"])] if "emblem" in of else []

    return "|".join([of["id"], of["kind"].upper(), of.get("between", [of["kingdom"]])[0].upper(), scaled(of["center"]), " ".join(of["touches"]), *flag])


def stray(at, start, end):
    """How far a point is from the line between two others."""
    along = math.dist(start, end) or 1
    by = sum((a - s) * (e - s) for a, s, e in zip(at, start, end)) / along ** 2

    return math.dist(at, [s + min(max(by, 0), 1) * (e - s) for s, e in zip(start, end)])


def simpler(line):
    """Its ends, and only those points between them that keep it within STRAY of where it was."""
    far, at = max((stray(each, line[0], line[-1]), at) for at, each in enumerate(line))

    return [line[0], line[-1]] if far <= STRAY else simpler(line[:at + 1])[:-1] + simpler(line[at:])


def outline(of, scale):
    line = [[each * scale for each in at] for at in of["outline"]]
    half = len(line) // 2

    return f"{of['id']} {written(simpler(line[:half + 1])[:-1] + simpler(line[half:] + line[:1])[:-1])}"


def main(board, tower):
    scale = 1000 / board["size"][0]

    for path, line in ((MAP, space), (OUTLINES, outline)):
        with open(path, "w") as file:
            file.writelines(f"{line(each, scale)}\n" for each in board["spaces"])
    with open(TOWER, "w") as file:
        file.write(json.dumps(standing(tower, board["size"][0] / board["pxPerMm"] / COLUMNS), indent=4) + "\n")


if __name__ == "__main__":
    main(*(json.load(open(path)) for path in sys.argv[1:]))
