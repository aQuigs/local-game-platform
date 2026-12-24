#!/usr/bin/env python3
"""Makes the cards of Hanabi, games/hanabi/src/main/resources/cards/hanabi/*.webp, and its tokens, from the scans of a real deck in the
Tabletop Simulator mod 673841450 on Steam: python3 tools/hanabicards.py <folder>, at the root of the repo, with ffmpeg and cwebp

The folder holds the mod's sheet of cards, called cards.jpg, their back.png and the two sides of each token: ready, given, storm and lightning, each a png."""
import statistics
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

OUT = Path("games/hanabi/src/main/resources/cards/hanabi")
TOKENS = Path("app/src/main/res/drawable-nodpi/hanabitokens.webp")

# Of a card on the sheet, in pixels, and where the 1 of each color lies there, with the rest after it
WIDTH, HEIGHT = 459, 712
FIRST = {"blue": (0, 0), "multicolor": (5, 0), "yellow": (0, 1), "green": (5, 1), "red": (0, 2), "white": (5, 2)}
UPSIDE_DOWN = "red_5"

# As the app draws a card, 1.4 times as tall as it is wide, where a real one is 1.55 times. So its picture, which is all but a white edge, is
# a little wider than it was, and that edge narrower at its top and foot than at its sides
SHAPE = (353, 494)
PICTURE = (305, 470)

TOKEN = 128


def ffmpeg(*args, given=None):
    return subprocess.run(["ffmpeg", "-loglevel", "error", "-y", *args], input=given, check=True, capture_output=True).stdout


def printed(source, cut):
    """Where on a card its picture is, from its left, top, right and bottom: where the white edge ends on most lines in from there, after any black that the scan has around it."""
    raw = ffmpeg("-i", str(source), "-vf", f"{cut},scale={WIDTH}:{HEIGHT},format=gray", "-f", "rawvideo", "-")
    rows = [raw[y * WIDTH : (y + 1) * WIDTH] for y in range(HEIGHT)]

    def edge(line):
        white = next(at for at in range(len(line)) if min(line[at : at + 4]) > 200)

        return next(at for at in range(white, len(line)) if max(line[at : at + 4]) < 170)

    def edges(lines):
        middle = lines[60:-60:7]

        return int(statistics.median(map(edge, middle))), int(statistics.median(edge(line[::-1]) for line in middle))

    (left, right), (top, bottom) = edges(rows), edges([bytes(column) for column in zip(*rows)])

    return left, top, WIDTH - right, HEIGHT - bottom


def webp(png, out):
    subprocess.run(["cwebp", "-quiet", "-q", "76", str(png), "-o", str(out)], check=True)
    png.unlink()


def save_card(name, source, cut):
    left, top, right, bottom = printed(source, cut)
    # As much of the edge as is left around the picture, whose corners the app rounds by itself
    aside, over = (SHAPE[0] - PICTURE[0]) // 2, (SHAPE[1] - PICTURE[1]) // 2
    png = OUT / f"{name}.png"
    shape = f"{cut},scale={WIDTH}:{HEIGHT},crop={right - left}:{bottom - top}:{left}:{top},scale={PICTURE[0]}:{PICTURE[1]}:flags=lanczos,pad={SHAPE[0]}:{SHAPE[1]}:{aside}:{over}:0xF3F1F2"
    ffmpeg("-i", str(source), "-vf", shape, "-frames:v", "1", str(png))
    webp(png, OUT / f"{name}.webp")


def main():
    scans = Path(sys.argv[1])
    OUT.mkdir(parents=True, exist_ok=True)

    with ThreadPoolExecutor(4) as cutting:
        saved = [cutting.submit(save_card, "back", scans / "back.png", "null")]

        for color, (column, row) in FIRST.items():
            for number in range(1, 6):
                name = f"{color}_{number}"
                cut = f"crop={WIDTH}:{HEIGHT}:{(column + number - 1) * WIDTH}:{row * HEIGHT}" + (",hflip,vflip" if name == UPSIDE_DOWN else "")
                saved.append(cutting.submit(save_card, name, scans / "cards.jpg", cut))

    for each in saved:
        each.result()

    sides = ["ready", "given", "storm", "lightning"]
    png = TOKENS.with_suffix(".png")
    each = ";".join(f"[{at}]scale={TOKEN}:{TOKEN}:flags=lanczos[t{at}]" for at in range(len(sides)))
    ffmpeg(*[part for side in sides for part in ("-i", str(scans / f"{side}.png"))], "-filter_complex", f"{each};{''.join(f'[t{at}]' for at in range(len(sides)))}hstack={len(sides)}", str(png))
    webp(png, TOKENS)


main()
