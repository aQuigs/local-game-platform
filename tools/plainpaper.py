#!/usr/bin/env python3
"""Readies the scans of cards on plain paper for tools/sharedpaper.py, which finds paper to share only where it is alike:
python3 tools/plainpaper.py <cuts> <prints> <blanks>, with Pillow, numpy and scipy

<cuts> holds the cards of a set as they were cut from their scans, all at the same place, as <card>.png. A scanner lights each card a little differently, and
unevenly. So in <prints>, each is brought to the light that is usual for its kind of paper, as told by what is bare of it, and gets the rim that most of its kind
have, but where its picture runs over that. <blanks> gets the paper of each kind, as plain1.png. Look at what it says of each kind: a card that moves far may be of
another."""
import sys
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np
from PIL import Image
from scipy import ndimage
from scipy.cluster.hierarchy import fcluster, linkage

CUTS, PRINTS, BLANKS = map(Path, sys.argv[1:4])
WORKERS = 6

# How far apart the colors of two kinds of paper are, of 255
APART = 11
# How little the light changes within two pixels where nothing is printed, and how far a scanner takes a paper from its usual color, coarsely and then beside a place
CALM, NEAR, NEARER = 9, np.array([10, 12, 18]), 7
# How deep the rim goes, from the edge of the paper
RIM = 2
# What is so far from the paper is a mark. One that touches the rim is what lay behind the card, cut a little aside or askew, unless it goes deeper than that, or is
# so small and yet beyond the rim that it is of the signature
MARK, BEHIND, TIP = 25, 7, 40
# Bare paper is never in patches smaller than this: those are something as light as paper in a picture
PATCH = 2500


def read(path):
    return np.asarray(Image.open(path).convert("RGB")).astype(np.float32)


def write(path, picture):
    Image.fromarray(picture.clip(0, 255).round().astype(np.uint8)).save(path)


def calm(card):
    light = card.mean(axis=2)

    return ndimage.maximum_filter(light, 5) - ndimage.minimum_filter(light, 5) < CALM


def lit(path):
    """The bare paper of a card as its scanner lit it, all over: a curve through what is seen of it. And the usual color of that."""
    card = read(path)
    height, width = card.shape[:2]
    down, across = np.mgrid[-1:1:height * 1j, -1:1:width * 1j]
    curve = np.stack([across ** i * down ** j for i in range(4) for j in range(4 - i)], -1).reshape(-1, 10)
    seen = calm(card) & (card.mean(axis=2) > 120)
    paper = np.array([np.bincount(card[seen][:, i].astype(int), minlength=256).argmax() for i in range(3)], np.float32)

    for near in (NEAR, *[NEAR / 3] * 3):
        bare = np.flatnonzero(seen & (np.abs(card - paper) < near).all(axis=2))[::7]
        with np.errstate(all="ignore"):
            paper = (curve @ np.linalg.lstsq(curve[bare], card.reshape(-1, 3)[bare], rcond=None)[0]).reshape(card.shape)

    return paper, np.median(paper.reshape(-1, 3), axis=0)


def blank(paths, papers):
    """The paper of these cards: plain in its usual light, with the rim that most of them have. And how far each place in it is from its edge."""
    usual = np.mean(papers, axis=0)
    most = np.median([read(path) for path in paths], axis=0)
    near = np.abs(most - usual).max(axis=2) < 40
    depth = ndimage.distance_transform_edt(ndimage.binary_fill_holes(near))

    return np.where(((depth > RIM) | near)[..., None], usual, most), depth


def evened(job):
    """Brings the card to that paper."""
    path, lit_, paper, depth = job
    plain = depth > RIM
    card = read(path)
    card = np.where(plain[..., None], card * paper / lit_, card)

    # What is left of its light, by the bare paper beside each place
    bare = calm(card) & (np.abs(card - paper).max(axis=2) < NEARER) & plain
    patches, _ = ndimage.label(bare)
    bare &= (np.bincount(patches.ravel()) >= PATCH)[patches]
    much = ndimage.gaussian_filter(bare.astype(np.float32), 5)
    left = np.dstack([ndimage.gaussian_filter(np.where(bare, card[..., i] - paper[..., i], 0).astype(np.float32), 5) for i in range(3)])
    card = card - left / np.maximum(much, .02)[..., None] * np.clip(much / .2, 0, 1)[..., None]

    # As far as the rim, since what crosses it does so in a few pixels that are hardly told from it
    marks, count = ndimage.label(plain & (np.abs(card - paper).max(axis=2) > MARK), np.ones((3, 3)))
    each = range(1, count + 1)
    touches = ndimage.minimum(depth, marks, each) < RIM + 2
    reaches = ndimage.maximum(depth, marks, each)
    printed = (reaches > BEHIND) | (np.bincount(marks.ravel())[1:] < TIP) & (reaches > RIM + 1)
    behind, over = (np.isin(marks, np.flatnonzero(touches & of) + 1) for of in (~printed, printed))

    rim = ~plain & ~ndimage.binary_dilation(over, np.ones((3, 3)), iterations=RIM + 1)
    write(PRINTS / path.name, np.where((rim | ndimage.binary_dilation(behind, np.ones((3, 3)), iterations=2))[..., None], paper, card))


def main():
    paths = sorted(CUTS.glob("*.png"))
    for folder in (PRINTS, BLANKS):
        folder.mkdir(parents=True, exist_ok=True)

    with ProcessPoolExecutor(WORKERS) as pool:
        papers, colors = map(np.array, zip(*pool.map(lit, paths, chunksize=4)))
        kinds = fcluster(linkage(colors, "average"), APART, "distance")

        for kind in sorted(set(kinds)):
            of = np.flatnonzero(kinds == kind)
            paper, depth = blank([paths[i] for i in of], papers[of])
            name = f"plain{kind}"
            write(BLANKS / f"{name}.png", paper)
            moved = np.abs(colors[of] - np.median(colors[of], axis=0)).max(axis=1)
            print(name, np.median(colors[of], axis=0).round(), f"{len(of)} cards, of which {paths[of[moved.argmax()]].stem} moves most, by {moved.max():.0f}")
            list(pool.map(evened, [(paths[i], papers[i], paper, depth) for i in of], chunksize=4))


if __name__ == "__main__":
    main()
