#!/usr/bin/env python3
"""Makes the cards of Magical Athlete, games/magicalathlete/src/main/resources/cards/magical_athlete/*.webp, with its racers, chips and both sides
of its track, from the scans of a real one in the Tabletop Simulator mod 3765981300 on Steam: python3 tools/magicalathlete.py <folder>, at the
root of the repo, with ffmpeg and cwebp

The folder holds the mod's pictures, each called as the first 12 letters of the second half of its address, with .img after it."""
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

CARDS = Path("games/magicalathlete/src/main/resources/cards/magical_athlete")
DRAWABLES = Path("app/src/main/res/drawable-nodpi")

SHEET, BACK = "4C61B0B9E898", "0C7FFBD7CB3C"
TRACKS = {"mildmile": "4BDDBFF9D925", "wildwilds": "521CBD6B0FDE"}

# The racers in the order of the game's enum, each with where its card lies on the sheet and the picture of its token
RACERS = {
    "alchemist": (3, 0, "10FCAFD7D1E9"),
    "baba_yaga": (0, 1, "203B545E2089"),
    "banana": (6, 1, "C352534ED0E5"),
    "blimp": (4, 0, "5EF9DC933EE3"),
    "centaur": (1, 1, "066C3DED8E5E"),
    "cheerleader": (7, 1, "F2DC96FED65C"),
    "coach": (5, 0, "26FB0DE2869C"),
    "copycat": (2, 1, "C4CB666B065B"),
    "dicemonger": (8, 1, "442057936DDC"),
    "duelist": (0, 0, "4908B8C1DECB"),
    "egg": (6, 0, "42739843EEC6"),
    "flip_flop": (3, 1, "A88EC91DD31C"),
    "genius": (1, 0, "A8B0A0CC49FE"),
    "gunk": (7, 0, "9949D144370A"),
    "hare": (4, 1, "9421375960BF"),
    "heckler": (2, 0, "1179023600A0"),
    "huge_baby": (8, 0, "9E05C585EC8B"),
    "hypnotist": (5, 1, "F1941E82255B"),
    "inchworm": (6, 2, "10FF09C5CE0B"),
    "lackey": (4, 2, "1BF06221EB82"),
    "leaptoad": (1, 2, "D95D1CAFDAEB"),
    "legs": (7, 3, "B912D599DA22"),
    "lovable_loser": (3, 3, "0583C847092F"),
    "magician": (0, 3, "E512249F6B5D"),
    "mastermind": (6, 3, "4434A408FB02"),
    "mouth": (2, 3, "00ECF474FE43"),
    "party_animal": (8, 2, "4521C3900332"),
    "rocket_scientist": (0, 2, "11E00471CEC2"),
    "romantic": (5, 3, "5D4A1CC6C3F8"),
    "scoocher": (1, 3, "F13714092926"),
    "sisyphus": (8, 3, "8CB10DB02CE1"),
    "skipper": (5, 2, "DA01EFF0798D"),
    "stickler": (3, 2, "DE436406BA05"),
    "suckerfish": (7, 2, "94990B824E06"),
    "third_wheel": (4, 3, "CE58E9A505E0"),
    "twin": (2, 2, "BD5AB938BFF6"),
}

# Gold 3, 4 and 5, silver 1, 2 and 3, bronze 1 and 3
CHIPS = ["7C3C8FBF736D", "098CFFF20106", "08CF1BFC5FA2", "DBF13AEE4538", "F9FD01FC19B6", "7AF2502524C9", "F03ECCB00DDA", "F1A0CFB2931F"]

# How far apart cards lie on the sheet, and as the app draws one, 1.4 times as tall as wide
APART = (5000 / 9, 3104 / 4)
CARD = (530, 742)

# The tallest racer, whom the rest are drawn to the scale of, each in the middle of the foot of its square
TALLEST, RACER, CHIP = 356, 224, 160

# Of a track in its picture, whose corners are round, and how many pixels a cell of its board is, with the rows of bare table over it and of all
TRACK, CORNER = (2200, 670, 0, 314), 108
CELL, COLUMNS, OVER, ROWS = 15, 126, 6, 47


def ffmpeg(*args):
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", *map(str, args)], check=True)


def webp(png, quality):
    subprocess.run(["cwebp", "-quiet", "-q", str(quality), str(png), "-o", str(png.with_suffix(".webp"))], check=True)
    png.unlink()


def save_card(name, source, cut):
    png = CARDS / f"{name}.png"
    ffmpeg("-i", source, "-vf", f"{cut},scale={CARD[0]}:{CARD[1]}:flags=lanczos", "-frames:v", 1, png)
    webp(png, 80)


def card_at(column, row):
    # A card there is a little narrower for its height than the app's, so a line of its black edge is left off above and below it
    wide, tall = APART
    high = wide * CARD[1] / CARD[0]

    return f"crop={wide:.0f}:{high:.0f}:{column * wide:.0f}:{row * tall + (tall - high) / 2:.0f}:exact=1"


def save_sheet(name, sources, columns, square, each):
    """[sources] side by side in rows of so many, each [each] in its square."""
    png = DRAWABLES / f"{name}.png"
    inputs = [part for source in sources for part in ("-i", source)]
    cut = ";".join(f"[{at}]format=rgba,{each},pad={square}:{square}:(ow-iw)/2:oh-ih:0x00000000[p{at}]" for at in range(len(sources)))
    places = "|".join(f"{at % columns * square}_{at // columns * square}" for at in range(len(sources)))
    ffmpeg(*inputs, "-filter_complex", f"{cut};{''.join(f'[p{at}]' for at in range(len(sources)))}xstack=inputs={len(sources)}:layout={places}:fill=none", "-frames:v", 1, png)
    webp(png, 84)


def save_track(name, source):
    wide, tall, left, top = TRACK
    png = DRAWABLES / f"{name}.png"
    aside, below = f"max({CORNER}-X,X-({wide - 1}-{CORNER}))", f"max({CORNER}-Y,Y-({tall - 1}-{CORNER}))"
    round_corners = f"geq=r='r(X,Y)':g='g(X,Y)':b='b(X,Y)':a='255*clip({CORNER}-hypot(max(0,{aside}),max(0,{below}))+0.5,0,1)'"
    across = COLUMNS * CELL
    ffmpeg(
        "-i", source, "-vf",
        f"crop={wide}:{tall}:{left}:{top},format=rgba,{round_corners},scale={across}:-1:flags=lanczos,pad={across}:{ROWS * CELL}:0:{OVER * CELL}:0x00000000",
        "-frames:v", 1, png,
    )
    webp(png, 82)


def main():
    folder = Path(sys.argv[1])
    CARDS.mkdir(parents=True, exist_ok=True)

    def scan(called):
        return folder / f"{called}.img"

    with ThreadPoolExecutor(6) as cutting:
        saved = [cutting.submit(save_card, name, scan(SHEET), card_at(column, row)) for name, (column, row, _) in RACERS.items()]
        saved.append(cutting.submit(save_card, "back", scan(BACK), "crop=ih/1.4:ih"))
        saved.append(cutting.submit(save_sheet, "magicalathletes", [scan(token) for _, _, token in RACERS.values()], 6, RACER, f"scale=iw*{RACER}/{TALLEST}:-1:flags=lanczos"))
        saved.append(cutting.submit(save_sheet, "magicalchips", [scan(chip) for chip in CHIPS], 4, CHIP, f"scale={CHIP - 4}:{CHIP - 4}:force_original_aspect_ratio=decrease:flags=lanczos"))
        saved += [cutting.submit(save_track, name, scan(picture)) for name, picture in TRACKS.items()]

    for each in saved:
        each.result()


main()
