#!/usr/bin/env python3
"""Makes the cards of Hanabi, and its tokens, from the scans of a real deck in the Tabletop Simulator mod 673841450 on Steam:
python3 tools/hanabicards.py <folder>, at the root of the repo, with ffmpeg, cwebp, Pillow, numpy and potracer

The folder holds the mod's sheet of cards, called cards.jpg, their back.png and the two sides of each token: ready, given, storm and lightning, each a png.

All 30 cards repeat the same few things, so each is kept once: the sky over a town and a firework of each color, as pictures, and what is flat ink, as outlines."""
import statistics
import subprocess
import sys
from pathlib import Path

import numpy as np
import potrace
from PIL import Image, ImageColor, ImageFilter

PICTURES = Path("app/src/main/res/drawable-nodpi")
BACK = Path("games/hanabi/src/main/resources/cards/hanabi/back.png")
SYMBOLS = Path("table/src/main/resources/cards/hanabi.svg")

# Of a card on the sheet, in pixels, and where the 1 of each color lies there, with the rest after it
WIDTH, HEIGHT = 459, 712
FIRST = {"red": (0, 2), "yellow": (0, 1), "green": (5, 1), "blue": (0, 0), "white": (5, 2), "multicolor": (5, 0)}
UPSIDE_DOWN = "red", 5

# As the app draws a card, 1.4 times as tall as it is wide, where a real one is 1.55 times. So its picture, which is all but a white edge, is
# a little wider than it was, and that edge narrower at its top and foot than at its sides
SHAPE = (353, 494)
PICTURE = (305, 470)
EDGE = (24, 12)

TOKEN = 128

# As Fireworks.kt has them
INKS = {"red": "#d8483a", "yellow": "#eed033", "green": "#a9c94c", "blue": "#9ccbe6", "white": "#ecebec"}
WIDE = 250
PLACES = {
    1: [(170, 254, 250)],
    2: [(113, 299.5, 154), (205, 229, 204)],
    3: [(103.5, 309, 140), (212, 254.5, 190), (129.5, 186, 120)],
    4: [(217.5, 213, 184), (141.5, 320, 114), (106.5, 252, 141), (213, 289, 100)],
    5: [(119.5, 314, 132.5), (175.5, 245.5, 164), (232, 180.5, 104), (112.5, 188, 124), (259, 253.5, 100)],
}

# All that follows works on the pictures of the cards at twice their size, where these are the sides of each corner with a number and a sign, the
# rows of the signs among them, and where the roofs catch the light
CORNERS = [slice(15, 140), slice(470, 600)], [slice(15, 265), slice(675, 925)]
SIGNS = slice(172, 768)
ROOFS = slice(515, 835), slice(80, 600)
INK_OF_TOWN = "#39235a"
OUTLINE = "#efe6ea"
BANDS = [(0, "white"), (.09, "white"), (.17, "blue"), (.33, "blue"), (.41, "green"), (.54, "green"), (.6, "yellow"), (.7, "yellow"), (.77, "red"), (1, "red")]
LIT = [(0, "red"), (.18, "red"), (.43, "yellow"), (.53, "green"), (.59, "green"), (.75, "blue"), (.91, "white"), (1, "white")]


def ffmpeg(*args):
    return subprocess.run(["ffmpeg", "-loglevel", "error", "-y", *args], check=True, capture_output=True).stdout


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


def webp(png, quality=76):
    subprocess.run(["cwebp", "-quiet", "-q", f"{quality}", str(png), "-o", str(png.with_suffix(".webp"))], check=True)
    png.unlink()


def blurred(mask, radius):
    return np.asarray(Image.fromarray((np.clip(mask, 0, 1) * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(radius)), np.float32) / 255


def shift(card, model):
    """How far down and right a card has to go for its branch and roofs, which are dark, to lie on those of the model, at most 10 pixels each way."""
    ours, theirs = (np.fft.rfft2(dark - dark.mean()) for dark in (np.clip(95 - each.mean(-1), 0, 60) for each in (card, model)))
    fits = np.roll(np.fft.irfft2(theirs * np.conj(ours), s=card.shape[:2]), (10, 10), (0, 1))[:21, :21]

    return tuple(int(at) - 10 for at in np.unravel_index(fits.argmax(), fits.shape))


def aligned(scans):
    """The picture of each card, all of them over one another."""
    sheet, cards = Image.open(scans / "cards.jpg").convert("RGB"), {}

    for color, (column, row) in FIRST.items():
        for number in range(1, 6):
            left, top = (column + number - 1) * WIDTH, row * HEIGHT
            turned = ",hflip,vflip" if (color, number) == UPSIDE_DOWN else ""
            card = sheet.crop((left, top, left + WIDTH, top + HEIGHT)).rotate(180 if turned else 0)
            box = printed(scans / "cards.jpg", f"crop={WIDTH}:{HEIGHT}:{left}:{top}{turned}")
            cards[color, number] = np.asarray(card.crop(box).resize([2 * side for side in PICTURE], Image.LANCZOS), np.float32)

    for _ in range(2):
        model = np.median(list(cards.values()), 0)
        cards = {name: np.roll(card, shift(card, model), (0, 1)) for name, card in cards.items()}

    return cards


def far(shape, place, wide=.93):
    """How far each point is from the middle of a firework, where 1 is its edge, or how far out most of it goes, for one that others lie over."""
    y, x = np.mgrid[: shape[0], : shape[1]]

    return np.hypot(x - 2 * (place[0] - EDGE[0]), y - 2 * (place[1] - EDGE[1])) / (place[2] * wide)


def lit_up(shape):
    """Where the fireworks of each number are."""
    return {number: np.any([far(shape, place) < 1 for place in places], 0) for number, places in PLACES.items()}


def dusk(height):
    """How bright the sky is in each row."""
    return np.interp(np.arange(height), [0, 100, 200, 300, 400, 500, 600], [84, 70, 71, 78, 84, 90, 97])[:, None]


def backdrop(cards, corners):
    """What lies behind the fireworks, numbers, signs and lights, from the cards that have none of them there, or else from beside it."""
    shape, every = corners.shape, np.stack(list(cards.values()))
    red, green, blue = np.moveaxis(np.stack([blurred(card / 255, 1.2) for card in every]), -1, 0) * 255
    marked = corners.copy()
    marked[ROOFS] = True
    under = lit_up(shape)
    inked = np.maximum(red - blue + 8, green - red + 4) > 0
    hidden = np.stack([under[number] for _, number in cards]) | marked & (inked | (red + green + blue > 420))
    always = np.all(list(under.values()), 0)
    hidden = np.where(always, inked | (red + green + blue > 3 * dusk(shape[0]) + 72), hidden)
    sky = np.ma.median(np.ma.array(every, mask=np.repeat(hidden[..., None], 3, -1)), 0).filled(0)
    known = blurred((~hidden).sum(0) > 1, 1) > .99

    for radius in (2, 4, 8, 16):
        near = blurred(known, radius)
        fill = blurred(np.where(known[..., None], sky / 255, 0), radius) * 255 / np.maximum(near, .004)[..., None]
        beside = (near > .04) & ~known
        sky[beside] = fill[beside]
        known |= beside

    return sky


def town(sky):
    """How solid what stands before the sky is: the branch, the roofs and the pole on them."""
    dark = dusk(len(sky))

    return blurred((dark - sky.mean(-1)) / (dark - 52), .9)


def solid(card, sky, ink):
    """How much ink of a color covers each point."""
    over = np.array(ink) - sky

    return np.clip(((card - sky) * over).sum(-1) / np.maximum((over * over).sum(-1), 900), 0, 1)


def outline(mask, level, least):
    """As a path, whatever is this solid and has at least so many pixels."""
    larger = np.asarray(Image.fromarray((np.clip(mask, 0, 1) * 255).astype(np.uint8)).resize((mask.shape[1] * 3, mask.shape[0] * 3), Image.BICUBIC)) > level * 255
    path = ""

    def short(value):
        return f"{round(value, 1) + 0:g}"

    def placed(point):
        return round(EDGE[0] + point.x / 6, 1), round(EDGE[1] + point.y / 6, 1)

    for curve in potrace.Bitmap(~larger).trace(turdsize=9 * least, opttolerance=.6):
        at = placed(curve.start_point)
        path += f"M{short(at[0])} {short(at[1])}"

        for part in curve.segments:
            corners = [placed(point) for point in ((part.c, part.end_point) if part.is_corner else (part.c1, part.c2, part.end_point))]
            steps = []
            for corner in corners:
                steps += [corner[0] - at[0], corner[1] - at[1]]
                if part.is_corner:
                    at = corner
            at = corners[-1]
            path += ("l" if part.is_corner else "c") + " ".join(map(short, steps))

        path += "z"

    return path.replace(" -", "-")


def firework(cards, sky, color, hidden):
    """The largest of a color, in its ink and as solid as that is there, each point from the first card where nothing else is."""
    size = (2 * WIDE, 2 * WIDE)
    alone, light, behind = np.zeros(size, bool), np.zeros((*size, 3)), np.zeros((*size, 3))

    for number in range(1, 5):
        place = x, y, wide = max(PLACES[number], key=lambda each: each[2])
        others = [far(hidden.shape, other, .86) < 1 for other in PLACES[number] if other != place]
        cut = wide / WIDE, 0, 2 * (x - EDGE[0]) - wide, 0, wide / WIDE, 2 * (y - EDGE[1]) - wide

        def large(layer, how=Image.BILINEAR):
            return np.asarray(Image.fromarray(layer.astype(np.float32)).transform(size, Image.AFFINE, cut, how))

        free = (large(~np.any([hidden, *others], 0), Image.NEAREST) > 0) & ~alone
        for to, card in ((light, cards[color, number]), (behind, sky)):
            to[free] = np.dstack([large(card[..., at]) for at in range(3)])[free]
        alone |= free

    if color in INKS:
        cover, ink = solid(light, behind, ImageColor.getrgb(INKS[color])), np.broadcast_to(ImageColor.getrgb(INKS[color]), light.shape)
    else:
        over = light - behind
        cover = np.clip((over.max(-1) - 10) / 135, 0, 1)
        ink = np.clip(behind + over / cover.clip(.3)[..., None], 0, 255)
        ink = blurred(ink / 255 * cover[..., None] ** 2, 3) * 255 / blurred(cover ** 2, 3).clip(.01)[..., None]

    cover = np.clip((blurred(cover, 1.4) - .16) / .75, 0, 1) * (np.hypot(*np.mgrid[-WIDE:WIDE, -WIDE:WIDE]) < WIDE - 4)

    return Image.fromarray(np.dstack([ink.clip(0, 255), cover * 255]).round().astype(np.uint8)).resize((WIDE, WIDE), Image.LANCZOS)


def bands(name, stops, start, end):
    ends = " ".join(f'{way}{at}="{value}"' for at, point in ((1, start), (2, end)) for way, value in zip("xy", point))
    inks = "".join(f'<stop offset="{offset:.3f}" stop-color="{INKS[color]}"/>' for offset, color in stops)

    return f'<linearGradient id="HANABI_{name}" gradientUnits="userSpaceOnUse" {ends}>{inks}</linearGradient>'


def symbol(name, *paths):
    drawn = "".join(f'<path d="{path}" fill="{fill}" stroke="{OUTLINE if is_outlined else "none"}"/>' for path, fill, is_outlined in paths)

    return f'<symbol id="HANABI_{name}" viewBox="0 0 {SHAPE[0]} {SHAPE[1]}" stroke-width="1.1" stroke-linejoin="round">{drawn}</symbol>'


def symbols(cards, sky, corners):
    """What is flat ink: what stands before the fireworks, the lights on it, each number, and the sign of each color."""
    numbers = corners.copy()
    numbers[SIGNS] = False
    signs = corners & ~numbers
    lit = {name: solid(card, sky, ImageColor.getrgb(INKS[name[0]])) for name, card in cards.items() if name[0] in INKS}
    under = lit_up(corners.shape)

    roofs = np.zeros(corners.shape, bool)
    roofs[ROOFS] = True
    roofs[700:735, :200] = False
    lights = np.ma.mean(np.ma.array(list(lit.values()), mask=[under[number] for _, number in lit]), 0).filled(0) * (roofs & ~corners)

    def of(cover, where):
        return outline(blurred(np.mean(cover, 0) * where, 1.1), .76, 30)

    lights = outline(blurred(lights, .5), .42, 3)
    yield bands("LIT", LIT, (64, 0), (290, 0))
    # Those at the foot of the card are upside down
    yield bands("BANDS", [(offset * 66 / 442, color) for offset, color in BANDS] + [(1 - offset * 66 / 442, color) for offset, color in reversed(BANDS)], (0, 26), (0, 468))
    yield symbol("TOWN", (outline(town(sky) * np.any(list(under.values()), 0), .45, 20), INK_OF_TOWN, False))
    yield symbol("LIGHTS", (lights, "currentColor", False))
    yield symbol("LIGHTS_MULTICOLOR", (lights, "url(#HANABI_LIT)", False))

    for number in range(1, 6):
        path = of([lit[color, number] for color in INKS], numbers)
        yield symbol(number, (path, "currentColor", True))
        yield symbol(f"{number}_MULTICOLOR", (path, "url(#HANABI_BANDS)", True))

    for color, ink in INKS.items():
        yield symbol(color.upper(), (of([lit[color, number] for number in range(1, 6)], signs), ink, True))

    wheel = np.mean([cards["multicolor", number] for number in range(1, 6)], 0)
    soft = blurred(wheel / 255, .8) * 255
    inks = np.array([ImageColor.getrgb(ink) for ink in INKS.values()] + [(70, 45, 110), (150, 140, 185)])
    nearest = np.linalg.norm(soft[..., None, :] - inks, axis=-1).argmin(-1)
    blades = [(outline(blurred((nearest == at) * signs, .9), .5, 60), ink, False) for at, ink in enumerate(INKS.values()) if ink != INKS["white"]]
    yield symbol("MULTICOLOR", (outline(blurred(np.clip(np.abs(wheel - sky).max(-1) / 140, 0, 1) * signs, .7), .55, 30), "#efebed", False), *blades)


def save_cards(scans):
    cards = aligned(scans)
    corners = np.zeros(next(iter(cards.values())).shape[:2], bool)
    for columns in CORNERS[0]:
        for rows in CORNERS[1]:
            corners[rows, columns] = True
    sky = backdrop(cards, corners)

    whole = Image.new("RGB", SHAPE, "#f3f1f2")
    whole.paste(Image.fromarray(sky.clip(0, 255).astype(np.uint8)).resize(PICTURE, Image.LANCZOS), EDGE)
    whole.save(PICTURES / "hanabisky.png")
    webp(PICTURES / "hanabisky.png", 80)

    stands = np.asarray(Image.fromarray(town(sky) > .4).convert("L").filter(ImageFilter.MedianFilter(7)))
    hidden = corners | (blurred(stands, 3) > .02)
    # And the lights on them
    hidden[634:710, 330:] = hidden[512:650, 470:504] = True
    fires = Image.new("RGBA", (WIDE * len(FIRST), WIDE))
    for at, color in enumerate(FIRST):
        fires.paste(firework(cards, sky, color, hidden), (at * WIDE, 0))
    fires.save(PICTURES / "hanabifires.png")
    webp(PICTURES / "hanabifires.png", 70)

    drawn = "\n".join(symbols(cards, sky, corners))
    SYMBOLS.write_text(f"""<!--
The flat ink on the cards of Hanabi, each over a whole card, called as Fireworks.kt says. The app reads this itself, so it holds only symbols, made of
paths that each give their own fill and stroke. It is what tools/hanabicards.py makes.
-->
<svg xmlns="http://www.w3.org/2000/svg">
{drawn}
</svg>
""")


def main():
    scans = Path(sys.argv[1])
    save_cards(scans)

    # As much of the edge as is left around the picture, whose corners the app rounds by itself
    left, top, right, bottom = printed(scans / "back.png", "null")
    ffmpeg("-i", str(scans / "back.png"), "-vf", f"scale={WIDTH}:{HEIGHT},crop={right - left}:{bottom - top}:{left}:{top},scale={PICTURE[0]}:{PICTURE[1]}:flags=lanczos,pad={SHAPE[0]}:{SHAPE[1]}:{EDGE[0]}:{EDGE[1]}:0xF3F1F2", "-frames:v", "1", str(BACK))
    webp(BACK)

    sides = ["ready", "given", "storm", "lightning"]
    png = PICTURES / "hanabitokens.png"
    each = ";".join(f"[{at}]scale={TOKEN}:{TOKEN}:flags=lanczos[t{at}]" for at in range(len(sides)))
    ffmpeg(*[part for side in sides for part in ("-i", str(scans / f"{side}.png"))], "-filter_complex", f"{each};{''.join(f'[t{at}]' for at in range(len(sides)))}hstack={len(sides)}", str(png))
    webp(png)


main()
