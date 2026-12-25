#!/usr/bin/env python3
"""Packs the scans of cards that are printed on the same few papers, so that the app holds each paper once:
python3 tools/sharedpaper.py <prints> <blanks> <cards>, at the root of the repo, with cwebp, Pillow, numpy and scipy

<prints> holds the cards as printed, as <set>/<card>.png. <blanks> holds the papers without a word on them, as <slot>/<name>.png, as large as the cards they are for
and see-through around them. A card has one of each slot at most, and those of a later slot lie on the others. Only the shape of a blank counts: what it looks
like is worked out from the prints.

A card that has any becomes, in <cards>, a picture of what is its own, plain where it has paper, and as see-through there as it has ink. So its words are the
printed ones, never set anew. A line for it in paper.txt, beside the papers in the folder of the first set, names its own, then the squares where its own picture
lies on top of them, as where the art reaches over the paper. Those are found by putting it together as the app does and comparing it with its print, all over,
until nothing differs. Copies of a card that are the same print become one file, with the names of all on its line. A card that has no such paper, or would be no
smaller, is left as it is, so <cards> has to hold the scans of all and not what came of this before."""
import io
import re
import shutil
import string
import subprocess
import sys
import tempfile
from collections import defaultdict
from concurrent.futures import ProcessPoolExecutor
from functools import lru_cache
from pathlib import Path

import numpy as np
from PIL import Image
from scipy import ndimage
from scipy.cluster.hierarchy import fcluster, linkage

PRINTS, BLANKS, CARDS = map(Path, sys.argv[1:4])
WORKERS = 7

# A square is a block that WebP packs by itself, so what lies in one costs nothing beside it
SQUARE = 16
BLACK = 7

# The quality of a paper, of which what is lost shows on every card
FINE = 95

# How far a print may be from its blank along the outlines, and the paper of two cards from each other to be of one kind, of 255
LIKE, SAME = 22, 7
FEWEST = 4

# How far a card may be from its print: on average over nine pixels each way, and anywhere, from all that is within a pixel. WebP alone comes to 11 and 27 at worst
TINT, FAR = 9, 20
# In so few pixels of a square, nobody sees it
SPECK = 3
# How far a square may be off in light and in any color once its grain is smoothed away, where nothing dark is printed. Words too pale for FAR come to 2.4 and more
PALE = 2, 4
# How far its scan is from any print but its own, if only by the symbol of its set, but for the edge, where round corners were cut
OTHER = 50


def read(path):
    return np.asarray(Image.open(path).convert("RGB")).astype(np.float32)


@lru_cache(None)
def blanks():
    """Of each slot, in order, its blanks by name."""
    return {slot.name: {path.stem: np.asarray(Image.open(path).convert("RGBA")).astype(np.float32) for path in sorted(slot.glob("*.png"))} for slot in sorted(BLANKS.iterdir()) if slot.is_dir()}


def solid(blank):
    return ndimage.binary_erosion(blank[..., 3] > 250)


def shifted(print_, across, down):
    """The print with what lay so far across and down moved back, for not all were cut from their sheet at the same place."""
    height, width = print_.shape[:2]

    return np.pad(print_, ((2, 2), (2, 2), (0, 0)), "edge")[2 + down:2 + down + height, 2 + across:2 + across + width]


@lru_cache(None)
def outline(slot, name):
    """Where the blank goes from light to dark, but for where another may lie on it, and how light it is there."""
    blank = blanks()[slot][name]
    light = ndimage.gaussian_filter(blank[..., :3].mean(axis=2), .7)
    edge = ndimage.binary_erosion(solid(blank)) & (ndimage.maximum_filter(light, 5) - ndimage.minimum_filter(light, 5) > 60)
    for later in list(blanks())[list(blanks()).index(slot) + 1:]:
        for other in blanks()[later].values():
            if other.shape == blank.shape:
                edge &= ~ndimage.binary_dilation(other[..., 3] > 2, iterations=2)

    return edge, light[edge]


def matched(path):
    """Which blanks the print has, and how far off it was cut."""
    light = ndimage.gaussian_filter(read(path).mean(axis=2), .7)[..., None]
    best = None

    for across, down in np.ndindex(5, 5):
        moved = shifted(light, across - 2, down - 2)[..., 0]
        found = {}
        for slot, names in blanks().items():
            off, name = min(((np.minimum(np.abs(moved[outline(slot, name)[0]] - outline(slot, name)[1]), 80).mean(), name) for name, blank in names.items() if blank.shape[:2] == moved.shape), default=(LIKE, None))
            if off < LIKE:
                found[slot] = off, name

        score = sum(LIKE - off for off, _ in found.values())
        if found and (best is None or score > best[0]):
            best = score, {slot: name for slot, (_, name) in found.items()}, (across - 2, down - 2)

    return path, *(best[1:] if best else ({}, (0, 0)))


def smooth(values, where, reach):
    """Values as they are around each place, from those that count, and how much there was to go by."""
    much = ndimage.gaussian_filter(where.astype(np.float32), reach)
    around = np.dstack([ndimage.gaussian_filter(np.where(where, values[..., i], 0).astype(np.float32), reach) for i in range(3)])

    return around / np.maximum(much, 1e-4)[..., None], much


def without_words(prints, blank, light):
    """The paper of these prints: what most of them show at a place, else what they show there beside their words, else the blank in their shade."""
    prints = prints[::max(1, len(prints) // 60)].astype(np.float32)
    median = np.median(prints, axis=0)
    agreed = np.mean(np.abs(prints - median).max(axis=3) < 10, axis=0) > .5
    off = np.where(agreed[..., None], median, np.percentile(prints, 70, axis=0)) - blank
    usual = np.median(off[light], axis=0)

    # Words that most of them have in one place are not paper
    words = light & (off.mean(axis=2) < usual.mean() - 45) & (ndimage.maximum_filter(median.mean(axis=2), 13) > median.mean(axis=2) + 60)
    agreed &= ~ndimage.binary_dilation(words, iterations=2)

    near, much = smooth(off, light & (np.abs(off - usual).max(axis=2) < 40), 14)
    paper = np.where(agreed[..., None], median, blank + np.where(much[..., None] > .02, near, usual))

    for _ in range(2):
        total, count = np.zeros_like(blank), np.zeros(light.shape, np.float32)
        for each in prints:
            bare = ~ndimage.binary_dilation(np.abs(each - paper).max(axis=2) > 24, iterations=2)
            total += each * bare[..., None]
            count += bare

        seen = (light | agreed) & (count >= max(3, .04 * len(prints)))
        mean = total / np.maximum(count, 1)[..., None]
        near, much = smooth(mean - blank, seen & light, 8)
        guess = blank + np.where(much[..., None] > .02, near, usual)
        paper = np.where(seen[..., None], mean, np.where(agreed[..., None], median, guess))

    return np.where((light | agreed)[..., None], paper, median)


def shades(prints, paper, light, dark):
    """Of each print, coarsely, how its paper and its outlines differ in color from that one, where it has no words."""
    found = []

    for each in prints:
        off = ndimage.uniform_filter(each.astype(np.float32), (3, 3, 0)) - paper
        near, much = smooth(off[::3, ::3], light[::3, ::3] & ~ndimage.binary_dilation(np.abs(off[::3, ::3]).max(axis=2) > 45), 2)
        lines = np.median(each[dark] - paper[dark], axis=0) if dark.any() else np.zeros(3)
        found.append((np.where(much[..., None] > .3, near, np.nan)[::2, ::2], lines))

    return np.array([shade for shade, _ in found]), np.array([lines for _, lines in found])


def papers(job):
    """The kinds of paper among the cards that have the same blank, each with its cards."""
    slot, name, cards, covered = job
    blank = blanks()[slot][name]
    down, across = np.where(blank[..., 3] > 2)
    box = np.s_[down.min():down.max() + 1, across.min():across.max() + 1]
    prints = np.stack([shifted(np.asarray(Image.open(path).convert("RGB")), *shift)[box] for path, shift in cards])

    color, inside = blank[box][..., :3], blank[box][..., 3] > 250
    light = ndimage.binary_erosion(inside & (ndimage.minimum_filter(color.mean(axis=2), 3) > 120))
    dark = ndimage.binary_erosion(inside, iterations=2) & (ndimage.maximum_filter(color.mean(axis=2), 3) < 80)
    known = inside & ~ndimage.binary_dilation(covered[box], iterations=2)

    paper, lines = shades(prints, without_words(prints, color, light), light, dark)
    apart = np.zeros((len(cards), len(cards)), np.float32)
    for i in range(len(cards)):
        off = np.abs(paper[i:] - paper[i]).max(axis=3).reshape(len(cards) - i, -1)
        both = np.maximum(np.nan_to_num(np.nanpercentile(off, 97, axis=1), nan=99), np.abs(lines[i:] - lines[i]).max(axis=1) / 2)
        apart[i, i:] = apart[i:, i] = both

    kinds = fcluster(linkage(apart[np.triu_indices(len(cards), 1)], "average"), SAME, "distance") if len(cards) > 1 else np.ones(1)
    found = []
    for kind in sorted(set(kinds), key=lambda kind: -(kinds == kind).sum()):
        same = np.where(kinds == kind)[0]
        if len(same) < FEWEST:
            continue

        # The edge is mixed with whatever is behind, so its color is that of the nearest that is not
        nearest = ndimage.distance_transform_edt(~known, return_distances=False, return_indices=True)
        whole = np.zeros_like(blank)
        whole[box] = np.dstack([without_words(prints[same], color, light)[nearest[0], nearest[1]], blank[box][..., 3]])
        found.append((slot, f"{slot.lstrip(string.digits)}_{name}_{string.ascii_lowercase[len(found)]}", whole.clip(0, 255).round().astype(np.uint8), [cards[i][0] for i in same]))

    return found


def webp(picture, effort, quality=75):
    """The picture as a WebP file, by the settings of every scan unless it is to be finer."""
    with tempfile.TemporaryDirectory() as folder:
        source, packed = Path(folder, "a.png"), Path(folder, "a.webp")
        Image.fromarray(picture.clip(0, 255).round().astype(np.uint8)).save(source)
        subprocess.run(["cwebp", "-quiet", "-q", str(quality), "-m", str(effort), "-sharp_yuv", "-alpha_filter", "none", source, "-o", packed], check=True)
        return packed.read_bytes()


def opened(file):
    return np.asarray(Image.open(io.BytesIO(file) if isinstance(file, bytes) else file).convert("RGBA")).astype(np.float32)


@lru_cache(64)
def paper_of(name):
    return opened(Path(FOLDER, f"{name}.webp"))


def laid(picture, names):
    """The picture under those papers."""
    for name in names:
        alpha = paper_of(name)[..., 3:] / 255
        picture = picture * (1 - alpha) + paper_of(name)[..., :3] * alpha

    return picture


def plain(picture, hole):
    """The picture with smooth color in the hole, which costs next to nothing: halved until there is none, and back."""
    if min(hole.shape) < 3 or not hole.any():
        return np.where(hole[..., None], picture[~hole].mean(axis=0) if (~hole).any() else 200, picture)

    height, width = hole.shape
    half = (height + 1) // 2, (width + 1) // 2
    margin = (0, half[0] * 2 - height), (0, half[1] * 2 - width)
    there = np.pad(~hole, margin, "edge").astype(np.float32)
    total = (np.pad(picture, (*margin, (0, 0)), "edge") * there[..., None]).reshape(half[0], 2, half[1], 2, 3).sum(axis=(1, 3))
    count = there.reshape(half[0], 2, half[1], 2).sum(axis=(1, 3))
    small = plain(total / np.maximum(count, 1)[..., None], count == 0)
    large = np.dstack([np.asarray(Image.fromarray(small[..., i].astype(np.float32)).resize((half[1] * 2, half[0] * 2), Image.BILINEAR)) for i in range(3)])

    return np.where(hole[..., None], large[:height, :width], picture)


def four_tones(ink):
    """The ink in none, all and the two tones between that most of it is near, which packs well: gray words, and the edges of all."""
    between = ink[(ink > .1) & (ink < .93)]
    tones = np.array([0, 1 / 3, 2 / 3, 1])
    for _ in range(12 if len(between) > 50 else 0):
        nearest = np.abs(between[:, None] - tones).argmin(axis=1)
        tones[1:3] = [between[nearest == i].mean() if (nearest == i).any() else tones[i] for i in (1, 2)]

    return tones[np.abs(ink[..., None] - tones).argmin(axis=2)]


def own(print_, names, on_top):
    """What of a card is its own, as see-through as it has ink."""
    alpha = np.max([paper_of(name)[..., 3] for name in names], axis=0)
    paper = laid(print_, names).mean(axis=2)
    light = print_.mean(axis=2)

    ink = np.clip((paper - light) / np.maximum(paper - BLACK, 30), 0, 1)
    ink[(alpha <= 250) | on_top | (light > ndimage.minimum_filter(paper, 3) - 14) | (ink < .1)] = 0

    # A little past each square too, or the color beside it would show as a hairline along its edge
    kept = ndimage.binary_dilation(on_top, np.ones((3, 3)), iterations=2)

    return np.dstack([plain(print_, ndimage.binary_dilation(alpha > 6) & ~kept), 255 * (1 - four_tones(ink))])


def together(picture, names, on_top):
    """The card as the app draws it."""
    drawn = np.where(on_top[..., None], picture[..., :3], laid(picture[..., :3], names))
    alpha = picture[..., 3:] / 255

    return drawn * alpha + BLACK * (1 - alpha)


def squares(values):
    """What they come to in each square."""
    return np.add.reduceat(np.add.reduceat(values.astype(np.float32), range(0, values.shape[0], SQUARE), axis=0), range(0, values.shape[1], SQUARE), axis=1)


def spread(chosen, shape):
    return np.repeat(np.repeat(chosen, SQUARE, axis=0), SQUARE, axis=1)[:shape[0], :shape[1]]


def off(one, other):
    """How far each pixel of either is from all that is within a pixel of it in the other."""
    one, other = (ndimage.gaussian_filter(each, (.7, .7, 0)) for each in (one, other))

    return np.max([np.maximum(a - ndimage.maximum_filter(b, (3, 3, 1)), ndimage.minimum_filter(b, (3, 3, 1)) - a).max(axis=2) for a, b in ((one, other), (other, one))], axis=0)


def inside(card):
    """The card without its very edge, which is not there in one that was cut a pixel off."""
    return np.pad(card[2:-2, 2:-2], ((2, 2), (2, 2), (0, 0)), "edge")


def pale(print_, drawn):
    """The squares in which a pale mark is not as printed, with those around it, into which it may run."""
    light = print_.mean(axis=2)
    calm = ndimage.maximum_filter(light, 9) - ndimage.minimum_filter(light, 9) < 45
    much = squares(calm)
    smooth = ndimage.gaussian_filter(print_ - drawn, (2, 2, 0))
    by_light, *by_color = (np.sqrt(squares(each ** 2 * calm) / np.maximum(much, 1)) for each in (smooth.mean(axis=2), *np.moveaxis(smooth, 2, 0)))

    found = (much > 99) & ((by_light > PALE[0]) | (np.max(by_color, axis=0) > PALE[1]))
    marks = found & (ndimage.uniform_filter(found.astype(np.float32), 3, mode="constant") * 9 > 2.5)

    return found | ndimage.binary_dilation(marks, np.ones((3, 3)))


def differs(print_, drawn):
    """The squares in which the card is not as printed."""
    print_, drawn = inside(print_), inside(drawn)
    tint = np.abs(ndimage.uniform_filter(print_ - drawn, (9, 9, 0))).max(axis=2) > TINT

    return (squares(off(print_, drawn) > FAR) + squares(tint) // 3 > SPECK) | pale(print_, drawn)


def alike(copies):
    """The copies of a card in lists of those that are the same print."""
    kinds = []
    for path in sorted(copies, key=lambda path: (len(path.stem), path.stem)):
        print_ = read(path)
        same = next((paths for first, paths in kinds if first.shape == print_.shape and off(inside(first), inside(print_)).max() <= FAR and not differs(first, print_).any()), None)
        if same:
            same.append(path)
        else:
            kinds.append((print_, [path]))

    return [paths for _, paths in kinds]


def rectangles(chosen):
    """Those squares in few rectangles, each from left, top to right, bottom."""
    left, found = chosen.copy(), []
    while left.any():
        top, start = np.argwhere(left)[0]
        end, bottom = start, top
        while end < left.shape[1] and left[top, end]:
            end += 1
        while bottom < left.shape[0] and left[bottom, start:end].all():
            bottom += 1

        left[top:bottom, start:end] = False
        found.append(f"{start},{top},{end},{bottom}")

    return found


def settled(print_, names, on_top, effort):
    """The file of what is the card's own, once all that would not be as printed is on top."""
    while True:
        spot = spread(on_top, print_.shape)
        file = webp(own(print_, names, spot), effort)
        wrong = differs(print_, together(opened(file), names, spot)) & ~on_top
        if not wrong.any():
            return file

        on_top |= wrong
        on_top |= ndimage.binary_closing(np.pad(on_top, 1), np.ones((3, 3)))[1:-1, 1:-1]


def packed(job):
    """The card's file and its line, unless it would be no smaller."""
    path, names, shift = job
    print_ = read(path)
    if off(print_, read(CARDS / path.relative_to(PRINTS).with_suffix(".webp")))[4:-4, 4:-4].max() > OTHER:
        raise ValueError(f"{path} is not the card that its scan is of")

    print_ = shifted(print_, *shift)
    on_top = np.zeros([-(-side // SQUARE) for side in print_.shape[:2]], bool)

    # Most of what goes on top is found thirty times as fast
    settled(print_, names, on_top, effort=4)
    file = settled(print_, names, on_top, effort=6)
    if len(file) >= len(webp(print_, 6)):
        return path, None, None

    return path, file, " ".join([",".join(names), *rectangles(on_top)])


def start(folder):
    global FOLDER
    FOLDER = folder


def main():
    paths = sorted(PRINTS.glob("*/**/*.png"))
    with ProcessPoolExecutor(WORKERS) as pool:
        found = {path: (names, shift) for path, names, shift in pool.map(matched, paths, chunksize=8)}

        jobs = []
        slots = list(blanks())
        for at, slot in enumerate(slots):
            for name in blanks()[slot]:
                cards = [(path, shift) for path, (names, shift) in found.items() if names.get(slot) == name]
                over = [np.any([blanks()[later][found[path][0][later]][..., 3] > 2 for later in slots[at + 1:] if later in found[path][0]] or [np.zeros(blanks()[slot][name].shape[:2], bool)], axis=0) for path, _ in cards]
                if len(cards) >= FEWEST:
                    jobs.append((slot, name, cards, np.mean(over, axis=0) > .5))

        kinds = [kind for each in pool.map(papers, sorted(jobs, key=lambda job: -len(job[2]))) for kind in each]

    home = CARDS / paths[0].relative_to(PRINTS).parts[0] / "paper"
    shutil.rmtree(home, ignore_errors=True)
    home.mkdir()
    for _, name, paper, cards in kinds:
        (home / f"{name}.webp").write_bytes(webp(paper, 6, FINE))
        print(name, len(cards))

    has = defaultdict(list)
    for _, name, _, cards in sorted(kinds, key=lambda kind: kind[0]):
        for path in cards:
            has[path].append(name)

    cards = defaultdict(list)
    for path in sorted(has):
        cards[path.parent, re.sub(r"-\d+$", "", path.stem)].append(path)

    lines = []
    with ProcessPoolExecutor(WORKERS, initializer=start, initargs=(home,)) as pool:
        same = {paths[0]: paths for each in pool.map(alike, cards.values()) for paths in each}

        for path, file, line in pool.map(packed, [(path, has[path], found[path][1]) for path in same], chunksize=4):
            card, *copies = (each.relative_to(PRINTS).with_suffix("") for each in same[path])
            if file is None:
                print("stays a scan:", card)
                continue

            (CARDS / card.with_suffix(".webp")).write_bytes(file)
            for copy in copies:
                (CARDS / copy.with_suffix(".webp")).unlink()
            lines.append(f"{'='.join(map(str, [card, *copies]))} {line}\n")

    home.with_suffix(".txt").write_text("".join(sorted(lines)))


if __name__ == "__main__":
    main()
