#!/usr/bin/env python3
"""Colors the printed pieces of Secret Hitler, as drawable-nodpi/{weimar,articles,ballots,reichstag,reichstag_7,reichstag_9}.webp:
python3 tools/weimar.py <folder> [name...], with pillow and numpy. The folder has pages/, the pictures of the publisher's print-and-play by page,
which are gray (secrethitler.com, by Mike Boxleiter, Tommy Maranges and Mac Schubert, CC BY-NC-SA 4.0), and scans/, color scans of the portraits
and the backs, which it lacks. What comes of them is under the same license. The colors are those of photos of a real copy."""
import pathlib
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

FOLDER = pathlib.Path(sys.argv[1])
PICTURES = pathlib.Path(__file__).parent.parent / "app/src/main/res/drawable-nodpi"

PAPER, INK, GREEN = "#f3f1e8", "#333734", "#5fbf9b"
# In the print-and-play
WHITE, SOFT, GRAY, DARK = (255, 255, 255), (178, 178, 178), (130, 130, 130), (70, 70, 70)


def rgb(color):
    return tuple(int(color[at:at + 2], 16) for at in (1, 3, 5))


def page(number, box, turn=0):
    return Image.open(FOLDER / f"pages/p{number:02d}.png").convert("RGB").crop(box).rotate(turn, expand=True)


def scan(name, box=None):
    image = Image.open(FOLDER / "scans" / name).convert("RGB")

    return image.crop(box or (0, 0, *image.size))


def trimmed(image):
    """Without the white around it."""
    return image.crop(image.convert("L").point(lambda gray: 255 if gray < 215 else 0).getbbox())


def shades(image, many):
    """The colors that a flat picture is of, the lightest first."""
    palette = image.quantize(many, method=Image.Quantize.MAXCOVERAGE, kmeans=4)

    return sorted((tuple(palette.getpalette()[at * 3:at * 3 + 3]) for _, at in palette.getcolors()), key=sum, reverse=True)


def dyed(image, dyes, wide):
    """[image], so [wide], with the second of each two colors in [dyes] wherever it was nearest to the first."""
    pixels = np.asarray(image, dtype=np.int32)
    nearest = np.argmin([((pixels - color) ** 2).sum(axis=2) for color in dyes], axis=0)

    # Where two colors meet, the blur between them often comes nearest to a third: what is too thin to be of its own is given to its neighbors
    kept = np.full(nearest.shape, -1)
    for at in range(len(dyes)):
        core = Image.fromarray(np.uint8(nearest == at) * 255).filter(ImageFilter.MinFilter(3)).filter(ImageFilter.MaxFilter(3))
        kept[np.asarray(core) > 0] = at
    for axis, step in ((0, 1), (0, -1), (1, 1), (1, -1)) * 3:
        kept = np.where(kept < 0, np.roll(kept, step, axis), kept)
    kept = np.where(kept < 0, nearest, kept)

    colors = np.uint8([rgb(color) for color in dyes.values()])

    return Image.fromarray(colors[kept]).resize((wide, round(wide * image.height / image.width)), Image.Resampling.LANCZOS)


def sheet(ground, wide, tall, *placed):
    whole = Image.new("RGBA", (wide, tall), ground)
    for piece, left, top in placed:
        whole.paste(piece, (round(left), round(top)))

    return whole


def card(name):
    """Of a scan, without the edge that it is drawn with to look thick, and with its corners filled."""
    image = scan(name, (0, 0, 500, 700))
    filled = Image.new("RGB", image.size, image.getpixel((250, 12)))
    filled.paste(image.crop((16, 16, 484, 684)), (16, 16))

    return filled


def grayed(image, many):
    """In the gray with a touch of green that the real ones are printed in, from dark to light."""
    ramp = np.array([rgb("#2d3330"), rgb("#8d9386"), rgb("#eaece4")])
    found = shades(image, many)
    lights = [(sum(color) - sum(found[-1])) / (sum(found[0]) - sum(found[-1])) for color in found]

    return {color: "#" + "".join(f"{round(np.interp(light, (0, 0.5, 1), part)):02x}" for part in ramp.T) for color, light in zip(found, lights)}


def partisan(name, ink, soft):
    """On yellow with its words in the dark ink, where only the emblem is its party's own."""
    image = card(name)
    dyes = {}
    for color in shades(image, 6):
        red, green, blue = color
        isEmblem = blue < 95 and (green < 110 or red < 130)
        dyes[color] = "#f0d91f" if green > 190 else INK if max(color) < 110 else ink if isEmblem else soft

    return dyed(image, dyes, 300)


def weimar():
    portraits = [card(f"role-{name}.png") for name in ("liberal-1", "liberal-2", "liberal-3", "liberal-4", "liberal-5", "liberal-6", "fascist-1", "fascist-2", "fascist-3", "hitler")]
    parties = [
        dyed(card("party-membership.png"), {(248, 216, 100): "#f0d91f", (0, 0, 0): INK}, 300),
        partisan("party-membership-liberal.png", "#7da32c", "#c3c52a"),
        partisan("party-membership-fascist.png", "#e85a24", "#ee9422"),
    ]
    back = scan("role.cards.backcover.jpg", (4, 0, 731, 1018))
    cards = [dyed(image, grayed(image, 9), 300) for image in portraits] + parties + [dyed(back, grayed(back, 9), 300)]

    return sheet(PAPER, 4200, 420, *((image, 300 * at, 0) for at, image in enumerate(cards)))


def articles():
    tiles = [(page(3, (1278, 600, 1744, 1296)), "#4aa3c4"), (page(1, (430, 256, 1136, 728), turn=-90), "#e4512f")]
    prints = [dyed(trimmed(tile), {WHITE: PAPER, GRAY: dye}, 236) for tile, dye in tiles]
    back = dyed(scan("policy.cards.backcover.png", (0, 16, 708, 1007)), {(254, 254, 254): PAPER, (56, 58, 55): INK}, 300)

    return sheet(PAPER, 900, 420, *((tile, 300 * at + 32, (420 - tile.height) / 2) for at, tile in enumerate(prints)), (back, 600, 0))


def widened(image, more):
    """With so much [more] of its frame on either side of its words, which stay as they are."""
    near, far = round(image.width * 0.06), round(image.width * 0.1)
    wide = Image.new("RGB", (image.width + 2 * more, image.height))
    wide.paste(image, (more, 0))
    for turned in (False, True):
        side = image.rotate(180) if turned else image
        edge = Image.new("RGB", (far + more, image.height))
        edge.paste(side.crop((0, 0, near, image.height)), (0, 0))
        edge.paste(side.crop((near, 0, far, image.height)).resize((far - near + more, image.height)), (near, 0))
        wide.paste(edge.rotate(180) if turned else edge, (wide.width - edge.width if turned else 0, 0))

    return wide


def ballots():
    placed = []
    for at, number in enumerate((4, 5)):
        ballot = trimmed(page(number, (180, 256, 866, 1236), turn=-90))
        # As wide as a slip is beside its height, with as much paper on every side
        more = round((ballot.height * 384 / 224 - ballot.width) / 2)
        placed.append((dyed(widened(ballot, more), {WHITE: PAPER, DARK: INK}, 384), 400 * at + 8, 8))

    # The two signs are longer than a slip, so more of their wood shows
    president = trimmed(page(2, (2440, 556, 2800, 2048), turn=-90))
    chancellor = trimmed(page(2, (1290, 420, 1500, 2200), turn=-90).convert("L").point(lambda gray: 255 - gray).convert("RGB"))
    light, dark = "#dfc391", "#8a4a22"
    signs = [dyed(president, {WHITE: light, DARK: INK}, 380), dyed(chancellor, {(190, 190, 190): dark, (0, 0, 0): "#f3e9d8"}, 380)]
    for at, (sign, wood) in enumerate(zip(signs, (light, dark))):
        placed += [(Image.new("RGB", (400, 240), wood), 800 + 400 * at, 0), (sign, 810 + 400 * at, 120 - sign.height / 2)]

    back = dyed(scan("ballot.card.backcover.png").rotate(90, expand=True), {(100, 194, 160): GREEN, (54, 56, 53): INK}, 334)
    placed += [(Image.new("RGB", (400, 240), GREEN), 1600, 0), (back, 1633, 0)]

    return sheet(PAPER, 2000, 240, *placed)


# Pixels to a unit of a board, and in units its edge and the print within it, where the second board and the cards for the piles begin, and all of it
UNIT = 6
EDGE, PRINT = 4, 232
FASCISTS, PILES = 83, 166
WIDE, TALL = 240, 208

BLUES = {WHITE: "#5fc0d2", SOFT: "#9aa77a", GRAY: "#23597c"}
REDS = {WHITE: "#ea5433", SOFT: "#c39a35", GRAY: "#b81c2e"}


def board(number, dyes, bare, turn=0):
    """Its two halves joined, as the page has them one over the other, the left one upside down. The faint dots of its first [bare] spaces only turn to noise."""
    upright = page(number, (0, 0, 3300, 2550), turn=90)
    left, right = upright.crop((218, 152, 2320, 1646)).rotate(180), upright.crop((218, 1658, 2320, 3150))
    whole = Image.new("RGB", (4210, 1494), "white")
    # The line to cut along hides a little of either half
    whole.paste(left.crop((2101, 0, 2102, 1494)).resize((3, 1494)), (2102, 0))
    whole.paste(right.crop((0, 0, 1, 1492)).resize((3, 1492)), (2105, 0))
    whole.paste(left, (0, 0))
    whole.paste(right, (2108, 0))
    whole = trimmed(whole).rotate(turn)

    unit = whole.width / PRINT
    first = 48.1 if dyes == BLUES else 30.7
    for at in range(bare):
        middle = first + 34 * at
        ImageDraw.Draw(whole).rectangle([round(edge * unit) for edge in (middle - 14.2, 16, middle + 14.2, 57.5)], fill="white")

    # Twice as large, for its thinnest letters to be wide enough to keep
    return dyed(whole.resize((whole.width * 2, whole.height * 2)), dyes, PRINT * UNIT)


def fascist(number, bare):
    return board(number, REDS, bare, turn=180)


def pile(top, color):
    """The card that a pile lies on, with paper around it."""
    drawn = dyed(trimmed(page(7, (930, top, 1612, top + 995))), {WHITE: PAPER, SOFT: color}, 28 * UNIT)

    return sheet(PAPER, 30 * UNIT, 42 * UNIT, (drawn, UNIT, (42 * UNIT - drawn.height) / 2))


def reichstag():
    prints = [(board(9, BLUES, bare=4), 0), (fascist(10, bare=2), FASCISTS)]
    edges = [(Image.new("RGB", (WIDE * UNIT, image.height + 2 * EDGE * UNIT), "#17191a"), 0, row * UNIT) for image, row in prints]
    piles = [(pile(1292, GREEN), 0, PILES * UNIT), (pile(243, INK), (WIDE - 30) * UNIT, PILES * UNIT)]

    return sheet((0, 0, 0, 0), WIDE * UNIT, TALL * UNIT, *edges, *((image, EDGE * UNIT, (row + EDGE) * UNIT) for image, row in prints), *piles)


def reichstag_for(number, bare):
    """What is printed otherwise for more players: the first three spaces, and the line at the foot."""
    whole = fascist(number, bare)
    parts = [[round(at * UNIT) for at in box] for box in ((14.5, 14.5, 113, 59.5), (4, 63, 228, 71))]

    return sheet((0, 0, 0, 0), WIDE * UNIT, TALL * UNIT, *((whole.crop(part), part[0] + EDGE * UNIT, part[1] + (FASCISTS + EDGE) * UNIT) for part in parts))


MADE = {"weimar": weimar, "articles": articles, "ballots": ballots, "reichstag": reichstag, "reichstag_7": lambda: reichstag_for(11, bare=1), "reichstag_9": lambda: reichstag_for(12, bare=0)}

for name in sys.argv[2:] or MADE:
    MADE[name]().save(PICTURES / f"{name}.webp", quality=82, method=6)
    print(name, (PICTURES / f"{name}.webp").stat().st_size // 1024, "KB")
