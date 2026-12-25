#!/usr/bin/env python3
"""Writes sheets of pictures that repeat each other as SVGs that hold what repeats once: python3 tools/repeats.py <folder>, which has them as tools/catan.html
draws them, as PNG, and gets the SVGs, for app/src/main/res/raw. The pieces that are made of wood are drawn here, by catanpieces.py. With cwebp, numpy, Pillow,
scipy and what vectors.py needs."""
import base64
import functools
import io
import pathlib
import subprocess
import sys

import numpy as np
from PIL import Image
from scipy import ndimage

import catanpieces
from vectors import Drawing

# What is dyed is kept in blue, since a matrix makes every other color of that to within a shade or two, but not the other way round. Nearly as it is, since
# those make more of what is lost
COLORS, BLUE = 6, 1
KEPT = "-near_lossless", "40", "-q", "100"

# How far off a color made of blue may be, and how far apart those of what is dyed are at least
OFF, LEAST = 16, 12

# A side of the squares that WebP has a picture in, in pixels, how far it blurs their edges, and how much a color may differ for one to be the same
SQUARE, BLUR, SAME = 16, 3, 4


class Sheet:
    """The pictures of [file], if there is any, so many [across], with room for as many [rows] as there are to be."""

    def __init__(self, file, across, wide, tall, quality, rows):
        picture = np.asarray(Image.open(file).convert("RGBA")).astype(float) if file else np.zeros((0, across * wide, 4))
        self.picture = np.pad(picture, ((0, max(0, rows * tall - len(picture))), (0, 0), (0, 0)))
        self.across, self.wide, self.tall, self.options = across, wide, tall, ("-q", f"{quality}")
        self.drawn = {}

    def corner(self, cell):
        return cell % self.across * self.wide, cell // self.across * self.tall

    def __getitem__(self, cell):
        x, y = self.corner(cell)

        return self.picture[y:y + self.tall, x:x + self.wide]

    def lay(self, cell, picture, options=None, matrix=None):
        if picture[..., 3].any():
            png = io.BytesIO()
            Image.fromarray(np.clip(picture, 0, 255).round().astype(np.uint8)).save(png, "PNG")
            picture = {"src": webp(png.getvalue(), options or self.options), "wide": self.wide, "tall": self.tall, "at": self.corner(cell), "matrix": matrix}
            self.drawn.setdefault(cell, []).append({"picture": picture})

    def draw(self, cell, piece):
        self.drawn[cell] = piece.within(self.corner(cell), self.wide, self.tall)

    def text(self):
        for cell in range(self.picture.shape[0] // self.tall * self.across):
            if cell not in self.drawn:
                self.lay(cell, self[cell])

        return Drawing(self.picture.shape[1], self.picture.shape[0], [each for laid in self.drawn.values() for each in laid]).text


@functools.cache
def webp(png, options):
    file = subprocess.run(["cwebp", "-quiet", "-m", "6", *options, "-o", "-", "--", "-"], input=png, stdout=subprocess.PIPE, check=True).stdout

    return "data:image/webp;base64," + base64.b64encode(file).decode()


def dye(sheet, apart, groups):
    """Has what is dyed of each of these [groups] of pieces once, in blue, and makes the other colors of it, whose cells are so many [apart]. Over it goes what is not dyed of each piece."""
    seen = {piece: np.stack([sheet[piece + apart * color] for color in range(COLORS)]) for pieces in groups for piece in pieces}
    dyes = np.concatenate([each[:, spread(each) > LEAST, :3] for each in seen.values()], 1)
    blue = np.c_[dyes[BLUE], np.full(dyes.shape[1], 255)]
    matrices = [np.linalg.lstsq(blue, color, rcond=None)[0].T for color in dyes]

    for pieces in groups:
        # Each pixel of the one with the least over it there
        barest = np.argmax([spread(seen[piece]) for piece in pieces], 0)
        dyed = dyed_of(np.choose(barest[None, ..., None], [seen[piece] for piece in pieces]), matrices)
        under = np.stack([recolored(dyed, matrix) for matrix in matrices])

        for piece in pieces:
            over = laid_over(under, seen[piece])
            for color, matrix in enumerate(matrices):
                sheet.lay(piece + apart * color, dyed, KEPT, None if color == BLUE else matrix)
                sheet.lay(piece + apart * color, over)


def recolored(picture, matrix):
    return np.dstack([np.clip(picture[..., :3] @ matrix[:, :3].T + 255 * matrix[:, 3], 0, 255), picture[..., 3]])


def shown(pictures):
    """Each color as much as it is solid."""
    return np.concatenate([pictures[..., :3] * pictures[..., 3:] / 255, pictures[..., 3:]], -1)


def spread(pictures):
    """How far apart the colors of a piece are."""
    return np.ptp(shown(pictures)[..., :3], axis=0).max(-1)


def dyed_of(seen, matrices):
    """What of a piece is dyed, and that a little further on under what lies over it, for the edge of that to be mixed with."""
    made = np.stack([recolored(seen[BLUE], matrix) for matrix in matrices])
    is_dyed = (spread(seen) > LEAST) & (np.abs(shown(made) - shown(seen)).max((0, -1)) < OFF)
    # Not from its edge, which is mixed with what lies there already
    far, nearest = ndimage.distance_transform_edt(~ndimage.binary_erosion(is_dyed, iterations=2), return_indices=True)
    further = np.where((seen[BLUE][..., 3:] < 250) | is_dyed[..., None], seen[BLUE], seen[BLUE][tuple(nearest)])

    return further * (far <= 5)[..., None]


def laid_over(under, seen):
    """What lies over a piece that is [under] it in every color, for it to look as it is [seen] in each: it is as solid as it leaves the colors less apart."""
    low, high = shown(under), shown(seen)
    [low_apart, high_apart] = [each[..., :3] - each[..., :3].mean(0) for each in (low, high)]
    variance, bare = (low_apart**2).sum((0, -1)), 1 - low[0, ..., 3] / 255

    # Where the colors under it are alike too, only what is seen through tells
    solid = np.where(variance > 300, 1 - (low_apart * high_apart).sum((0, -1)) / np.maximum(variance, 1), 1 - (1 - high[0, ..., 3] / 255) / np.maximum(bare, .02))
    solid = np.where(np.abs(high - low).max((0, -1)) < OFF, 0, np.clip(solid * 1.06 - .03, 0, 1))[..., None]
    color = (high[..., :3] - (1 - solid) * low[..., :3]).mean(0)

    return np.dstack([np.clip(color / np.maximum(solid, .01), 0, 255), 255 * solid]) * (solid > 0)


def repeat(sheet, alike):
    """Has each card of those [alike] as the first of them, with the squares of its own that differ over it."""
    for first, *others in alike:
        for card in others:
            apart = ndimage.gaussian_filter(sheet[card] - sheet[first], (1, 1, 0))
            differs = ndimage.maximum_filter(np.abs(apart).max(-1), 2 * BLUR + 1) > SAME
            squares = np.add.reduceat(np.add.reduceat(differs, range(0, sheet.tall, SQUARE)), range(0, sheet.wide, SQUARE), 1) > 0
            own = ndimage.minimum_filter(squares.repeat(SQUARE, 0).repeat(SQUARE, 1)[:sheet.tall, :sheet.wide], 2 * BLUR + 1)
            sheet.lay(card, sheet[first])
            sheet.lay(card, sheet[card] * own[..., None])


def main(folder):
    def write(name, across, wide, tall, quality, change, *how, rows=0, is_all_wood=False):
        sheet = Sheet(None if is_all_wood else folder / f"{name}.png", across, wide, tall, quality, rows)
        change(sheet, *how)
        (folder / f"{name}.svg").write_text(sheet.text())

    # A ship and a harbor settlement, each alone and with its hauls and sacks
    write("explorertokens", 12, 200, 200, 80, dye, 1, [(0, 78, 84, 90), (24, 102, 108, 114), *((piece,) for piece in (6, 12, 18, *range(30, 72, 6), 96, 120))])
    write("knighttokens", 9, 200, 200, 80, lambda sheet: (dye(sheet, 7, [range(6)]), catanpieces.knights(sheet)))
    write("catantokens", 7, 200, 200, 80, catanpieces.base, rows=13)
    write("seafarertokens", 9, 200, 200, 80, catanpieces.seafarers, rows=10)
    write("rivertokens", 9, 200, 200, 80, catanpieces.rivers, rows=5)
    write("invasiontokens", 8, 200, 200, 80, catanpieces.invasion)
    write("wagontokens", 11, 200, 200, 80, catanpieces.wagons)
    write("camels", 2, 200, 200, 80, catanpieces.caravans, rows=1, is_all_wood=True)
    write("event", 12, 400, 560, 50, repeat, [range(14, 22), (7, 9), (10, 13), (11, 12)])
    write("traders", 15, 300, 420, 80, repeat, [range(2, 5), range(5, 9), range(9, 14)])


main(pathlib.Path(sys.argv[1]))
