#!/usr/bin/env python3
"""Writes the outlines of the spaces on a Parcheesi board, from what was measured on one side of the real one, as all four are alike:
python3 tools/parcheesi.py, at the root of the repo

A line is what a space is called and its corners, in thousandths of how wide the board is with the cloth around it. The track is counted
counterclockwise from green's ENTER."""
import math

OUTLINES = "table/src/main/resources/board/parcheesi.txt"

# How wide the cloth is on each side, in thousandths of the print that it is around, as is all that follows
CLOTH = 15

# How far in from the edge the lines across an arm are, and where the lines along it are
ACROSS = [0, 42, 82, 123, 164, 205, 246, 288, 327]
LEFT, INNER_LEFT, INNER_RIGHT, RIGHT = 336, 446, 554, 664

# From the near side, counterclockwise
COLORS = ["green", "red", "blue", "yellow"]
AROUND, QUARTER = 68, 17

START = (831, 832, 163)
HOME = [(340, 662), (660, 662), (558, 560), (442, 560)]


def space(left, right, row):
    top, bottom = 1000 - ACROSS[row + 1], 1000 - ACROSS[row]
    return [(left, top), (right, top), (right, bottom), (left, bottom)]


# The two that turn into the next arm are cut off at its corner
CORNER = [(RIGHT, 1000 - ACROSS[7]), (INNER_RIGHT, 1000 - ACROSS[7]), (INNER_RIGHT, 670), (667, 670), (689, 689)]


def arm():
    """The spaces of the near side, by their place on the track or on the red path."""
    track = {row - 4: space(INNER_RIGHT, RIGHT, row) for row in range(7)} | {-6 - row: space(LEFT, INNER_LEFT, row) for row in range(7)}
    track |= {3: CORNER, -13: [(1000 - x, y) for x, y in CORNER], -5: space(INNER_LEFT, INNER_RIGHT, 0)}

    x, y, radius = START
    circle = [(x + radius * math.cos(turn * math.pi / 12), y + radius * math.sin(turn * math.pi / 12)) for turn in range(24)]
    path = {f"path{row}": space(INNER_LEFT, INNER_RIGHT, row) for row in range(1, 8)}

    return track, path | {"start": circle, "home": HOME}


def turned(corners, quarters):
    for _ in range(quarters):
        corners = [(y, 1000 - x) for x, y in corners]
    return corners


def on_board(at):
    return round((at + CLOTH) / (1000 + 2 * CLOTH) * 1000)


def main():
    track, own = arm()
    spaces = {f"space{(place + quarters * QUARTER) % AROUND + 1}": turned(corners, quarters) for quarters in range(4) for place, corners in track.items()}
    spaces |= {f"{color}{name}": turned(corners, quarters) for quarters, color in enumerate(COLORS) for name, corners in own.items()}

    with open(OUTLINES, "w") as file:
        for name, corners in spaces.items():
            file.write(f"{name} {' '.join(f'{on_board(x)},{on_board(y)}' for x, y in corners)}\n")


main()
