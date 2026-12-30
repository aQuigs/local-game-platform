#!/usr/bin/env python3
"""Makes the cards of Coup and its Reformation, app/src/main/res/drawable-nodpi/court.webp, from the scans of real ones in the Tabletop Simulator
mod 852334368 on Steam: python3 tools/court.py <folder>, at the root of the repo, with Pillow, numpy and cwebp

The folder holds the mod's PlayerCards.jpg, PlayerCardBack.jpg, PartyCardFrontTiled.jpeg and PartyCardBackTiled.jpeg."""
import subprocess
import sys
from pathlib import Path
from tempfile import TemporaryDirectory

import numpy
from PIL import Image, ImageOps

SHEET = Path("app/src/main/res/drawable-nodpi/court.webp")
CARD = (420, 588)

# The scans in the order of the deck's prints, by where each lies in the top row
CHARACTERS = {"Duke": 0, "Assassin": 2, "Captain": 1, "Ambassador": 4, "Contessa": 3, "Inquisitor": 5}
SCANNED = (460, 705)

# A real card is taller than the app's: as much of its top and bottom goes as its emblem and words leave free, and it is drawn 4% wider for the rest
TOP, BOTTOM = 10, 682

# Everyone's two-sided card, tiled ten by seven, within its worn edge
TILES = (10, 7)
SIDES = {"Loyalist": "PartyCardBackTiled.jpeg", "Reformist": "PartyCardFrontTiled.jpeg"}
EDGE = 7

# The printed panel of the back, and the white about it on a card
PANEL, WHITE = (37, 40, 426, 671), (28, 16)

# How often the linen of the cards repeats, in cycles a pixel, and how much about each multiple of that goes with it
LINEN, ABOUT = 0.05652, 0.0035


def ironed(scan):
    """[scan] without the linen it is printed on, which would shimmer on a small card."""
    pixels = numpy.asarray(scan, float)
    room = round(4 / LINEN)

    for along in (0, 1):
        # Whole repeats of the linen are added past each edge, or it would stay there
        ends = numpy.take(pixels, range(room), along), numpy.take(pixels, range(-room, 0), along)
        pixels = numpy.concatenate([ends[0], pixels, ends[1]], along)

    waves = numpy.meshgrid(*(numpy.fft.fftfreq(size) for size in pixels.shape[:2]), indexing="ij")
    nearest = [numpy.round(wave / LINEN) for wave in waves]
    off = sum((wave - LINEN * multiple) ** 2 for wave, multiple in zip(waves, nearest))
    is_picture = numpy.maximum(*map(abs, nearest)) <= 1
    kept = numpy.where(is_picture, 1, 1 - numpy.exp(-off / ABOUT**2))
    smooth = numpy.fft.ifft2(numpy.fft.fft2(pixels, axes=(0, 1)) * kept[..., None], axes=(0, 1)).real

    return Image.fromarray(smooth[room:-room, room:-room].clip(0, 255).astype("uint8"))


def character(scans, at):
    wide, high = SCANNED

    return ironed(scans.crop((at * wide, 0, (at + 1) * wide, high))).crop((0, TOP, wide, BOTTOM)).resize(CARD, Image.LANCZOS)


def side(tiles):
    wide, high = tiles.width / TILES[0], tiles.height / TILES[1]
    card = tiles.crop((round(4 * wide) + EDGE, round(3 * high) + EDGE, round(5 * wide) - EDGE, round(4 * high) - EDGE))

    return ImageOps.fit(card, CARD, Image.LANCZOS)


def back(scan):
    card = Image.new("RGB", CARD, "white")
    card.paste(ironed(scan).crop(PANEL).resize((CARD[0] - 2 * WHITE[0], CARD[1] - 2 * WHITE[1]), Image.LANCZOS), WHITE)

    return card


def main(folder):
    def scan(name):
        return Image.open(folder / name).convert("RGB")

    characters = scan("PlayerCards.jpg")
    cards = [character(characters, at) for at in CHARACTERS.values()] + [side(scan(name)) for name in SIDES.values()] + [back(scan("PlayerCardBack.jpg"))]
    sheet = Image.new("RGB", (CARD[0] * len(cards), CARD[1]))

    for at, card in enumerate(cards):
        sheet.paste(card, (at * CARD[0], 0))

    with TemporaryDirectory() as made:
        png = Path(made, "court.png")
        sheet.save(png)
        subprocess.run(["cwebp", "-quiet", "-m", "6", "-q", "80", "-sharp_yuv", png, "-o", SHEET], check=True)


if __name__ == "__main__":
    main(Path(sys.argv[1]))
