#!/usr/bin/env python3
"""Makes the cards of Dominion, games/dominion/src/main/resources/cards/dominion/*.webp, from the two sheets of second edition cards in the Tabletop Simulator
mod 2974355611 on Steam: python3 tools/dominion.py <folder>, at the root of the repo, with ffmpeg and cwebp

The folder holds the sheets of the kingdom cards and of those that every game has, as kingdom.img and base.img. Their words were compared with the prints in
the publisher's rulebook, https://www.riograndegames.com/wp-content/uploads/2016/09/Dominion2E.pdf."""
import subprocess
import sys
from pathlib import Path

OUT = Path("games/dominion/src/main/resources/cards/dominion")

KINGDOM = """
    cellar chapel moat harbinger merchant vassal village workshop bureaucrat
    gardens militia moneylender poacher remodel smithy throne_room bandit council_room
    festival laboratory library market mine sentry witch artisan back
""".split()
BASE = "copper silver gold - - estate duchy province - curse - -".split()

# How far apart cards lie on a sheet, with black between them, and what is cut out of that: 1.4 times as tall as wide, as the app draws one
APART = 445, 701
CUT = 445, 690
WIDE = 493

# Words that the sheet has too close to what follows them: where they are, how far to the left they go, and where there is bare paper to fill in behind them
CLOSE = {
    "merchant": ((138, 536, 106, 30), 4, 183),
    "moneylender": ((106, 494, 166, 32), 4, 232),
    "gardens": ((48, 460, 81, 32), 3, 128),
}


def spaced(name):
    if name not in CLOSE:
        return ""
    (x, y, wide, high), by, bare = CLOSE[name]

    return f"split=3[card][words][paper];[words]crop={wide}:{high}:{x}:{y}[words];[paper]crop={by}:{high}:{bare}:{y}[paper];" \
           f"[card][words]overlay={x - by}:{y}:format=gbrp[card];[card][paper]overlay={x + wide - by}:{y}:format=gbrp,"


def cut(sheet, names, across):
    for at, name in enumerate(names):
        if name == "-":
            continue
        png = OUT / f"{name}.png"
        shape = f"crop={APART[0]}:{APART[1]}:{at % across * APART[0]}:{at // across * APART[1]},{spaced(name)}crop={CUT[0]}:{CUT[1]}:0:6,pad={WIDE}:{CUT[1]}:(ow-iw)/2:0:black"
        subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", str(sheet), "-filter_complex", f"format=rgb24,{shape}", "-frames:v", "1", str(png)], check=True)
        subprocess.run(["cwebp", "-quiet", "-m", "6", "-q", "80", "-sharp_yuv", str(png), "-o", str(png.with_suffix(".webp"))], check=True)
        png.unlink()


folder = Path(sys.argv[1])
OUT.mkdir(parents=True, exist_ok=True)
cut(folder / "kingdom.img", KINGDOM, 9)
cut(folder / "base.img", BASE, 6)
