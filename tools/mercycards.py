#!/usr/bin/env python3
"""Draws the cards of Uno No Mercy after scans of real ones, as table/src/main/resources/cards/merciless.svg, whose symbols this prints:
python3 tools/mercycards.py <texgyreheros-bold.otf>, with fonttools. The type is TeX Gyre Heros, free at gust.org.pl, and what the back says is traced from a scan."""
import math
import sys

from fontTools.pens.recordingPen import DecomposingRecordingPen
from fontTools.ttLib import TTFont

# All here is in pixels of a scan this large, which is a card 100 wide and 140 tall
WIDE, TALL = 610, 854
UNIT = 100 / WIDE

WHITE, BLACK = "#f4f4f9", "#050404"
DYES = {"RED": ("#ec1c0b", "#a5120a"), "YELLOW": ("#f8d613", "#dda31b"), "GREEN": ("#46960f", "#205a17"), "BLUE": ("#3673b8", "#183f6d")}

FONT = TTFont(sys.argv[1])


def blend(*colors):
    return "#" + "".join(f"{sum(int(color[at:at + 2], 16) for color in colors) // len(colors):02x}" for at in (1, 3, 5))


class Shape:
    """A path as its commands, each with the points it goes by."""

    def __init__(self, *steps):
        self.steps = steps

    def __add__(self, other):
        return Shape(*self.steps, *other.steps)

    def moved(self, change):
        return Shape(*((command, [change(*point) for point in points]) for command, points in self.steps))

    def at(self, x, y, across=1, down=None):
        return self.moved(lambda px, py: (x + px * across, y + py * (down or across)))

    def rotated(self, degrees):
        cos, sin = math.cos(math.radians(degrees)), math.sin(math.radians(degrees))

        return self.moved(lambda x, y: (x * cos - y * sin, x * sin + y * cos))

    def turned(self, across=WIDE, down=TALL - 5):
        """As it is in the other corner of a card, or of something else so large."""
        return self.moved(lambda x, y: (across - x, down - y))

    def written(self):
        """In steps from point to point, so that the same shape elsewhere is written alike and compresses to nothing."""
        words, last, start = [], (0, 0), (0, 0)
        for command, points in self.steps:
            placed = [(round(x * UNIT, 1), round(y * UNIT, 1)) for x, y in points]
            if command == "M":
                words.append("M" + "{:g} {:g}".format(*placed[0]))
                start = placed[0]
            else:
                words.append(command.lower() + " ".join(f"{x - last[0]:.1f} {y - last[1]:.1f}".replace(".0", "") for x, y in placed))
            last = placed[-1] if placed else start

        return "".join(words).replace(" -", "-")


def polygon(*points):
    return Shape(("M", points[:1]), *(("L", [point]) for point in points[1:]), ("Z", []))


def rounded(radius, *corners):
    """A polygon with its corners cut round."""
    steps = []
    for before, (x, y), after in zip(corners[-1:] + corners, corners, corners[1:] + corners[:1]):
        near, far = ((x + (px - x) * radius / math.dist((x, y), (px, py)), y + (py - y) * radius / math.dist((x, y), (px, py))) for px, py in (before, after))
        steps += [("L" if steps else "M", [near]), ("Q", [(x, y), far])]
    return Shape(*steps, ("Z", []))


def box(left, top, right, bottom):
    return (left, top), (right, top), (right, bottom), (left, bottom)


def arc(x, y, across, down, start, end):
    """So much of an ellipse, in degrees clockwise from its right."""
    parts = math.ceil(abs(end - start) / 90)
    step = math.radians((end - start) / parts)
    bend = 4 / 3 * math.tan(step / 4)
    steps = []
    for part in range(parts):
        a, b = math.radians(start) + part * step, math.radians(start) + (part + 1) * step
        points = [(math.cos(a) - bend * math.sin(a), math.sin(a) + bend * math.cos(a)), (math.cos(b) + bend * math.sin(b), math.sin(b) - bend * math.cos(b)), (math.cos(b), math.sin(b))]
        steps += [] if steps else [("M", [(x + across * math.cos(a), y + down * math.sin(a))])]
        steps.append(("C", [(x + px * across, y + py * down) for px, py in points]))
    return Shape(*steps)


def ellipse(x, y, across, down, turn=0):
    return Shape(*arc(0, 0, across, down, 0, 360).steps, ("Z", [])).rotated(turn).at(x, y)


def letter(character, left, top, right, bottom):
    """As the font has it, but as wide and tall as on the card."""
    glyphs = FONT.getGlyphSet()
    pen = DecomposingRecordingPen(glyphs)
    glyphs[FONT.getBestCmap()[ord(character)]].draw(pen)
    names = {"moveTo": "M", "lineTo": "L", "curveTo": "C", "closePath": "Z"}
    drawn = [(names[name], list(points)) for name, points in pen.value]
    # The points that curves bend by lie within these letters too
    xs, ys = zip(*(point for _, points in drawn for point in points))
    across, down = (right - left) / (max(xs) - min(xs)), (bottom - top) / (max(ys) - min(ys))

    return Shape(*drawn).moved(lambda x, y: (left + (x - min(xs)) * across, bottom - (y - min(ys)) * down))


def path(shape, fill="none", stroke=None, wide=0):
    line = f' stroke="{stroke}" stroke-width="{round(wide * UNIT, 1):g}"' if stroke else ""

    return f'<path fill="{fill}"{line} d="{shape.written()}"/>'


def under(shape, deep, down=None):
    """All that it passes over on its way down to the left, which is the black that it stands on."""
    each = math.ceil(deep / 6)

    return sum((shape.at(-deep * at / each, (down or deep) * at / each) for at in range(1, each + 1)), Shape())


def swept(shape, deep, down=None):
    return shape + under(shape, deep, down)


def raised(shape, edge, deep):
    return [path(swept(shape, deep), BLACK, BLACK, edge * 2), path(shape, WHITE)]


def cornered(shape, edge=6, deep=6):
    """In two corners, to be read from either end."""
    under = swept(shape, deep)

    return [path(under + under.turned(), BLACK, BLACK, edge * 2), path(shape + shape.turned(), WHITE)]


def arrowed(line, point, wide, edge, deep):
    """As `raised` has it, of an arrow whose line is a stroke."""
    return [path(swept(line, deep), stroke=BLACK, wide=wide + edge * 2), path(swept(point, deep), BLACK, BLACK, edge * 2), path(line, stroke=WHITE, wide=wide), path(point, WHITE)]


defs, symbols = [], []


def symbol(name, *paths):
    symbols.append(f'<symbol id="MERCILESS_{name}" viewBox="0 0 100 140" stroke-width="0" stroke-linecap="round" stroke-linejoin="round">' + "".join(f"\n    {each}" for each in paths) + "\n</symbol>")


def dyed(name, dye, shape):
    """In a color that is lightest in its middle."""
    xs, ys = zip(*(point for _, points in shape.steps for point in points))
    middle, edge = DYES[dye]
    defs.append(
        f'<radialGradient id="MERCILESS_{name}_GLOW" gradientUnits="userSpaceOnUse" cx="{(min(xs) + max(xs)) / 2 * UNIT:.1f}" cy="{(min(ys) + max(ys)) / 2 * UNIT:.1f}" r="{math.hypot(max(xs) - min(xs), max(ys) - min(ys)) * .45 * UNIT:.1f}">'
        f'<stop offset="0" stop-color="{middle}"/><stop offset="1" stop-color="{edge}"/></radialGradient>'
    )

    return shape, f"url(#MERCILESS_{name}_GLOW)"


FACE = rounded(56, *box(41, 20, 569, 829))
CARD = polygon(*box(0, 0, WIDE, TALL))
OVAL = ellipse(301, 422, 375.5, 202.4, -57.6)

for color in DYES:
    symbol(f"{color}_GROUND", path(CARD, BLACK), path(*dyed(color, color, FACE)), path(ellipse(305, 424.5, 385.5, 213.8, -56.2), stroke=BLACK, wide=21))

# Where each number is, large and in a corner, and what else is with it
NUMBERS = [
    ((202, 266, 415, 548), (76, 52, 175, 181)),
    ((225, 271, 358, 544), (88, 54, 149, 180)),
    ((195, 266, 408, 543), (78, 52, 175, 180)),
    ((202, 263, 416, 546), (78, 50, 178, 180)),
    ((197, 270, 415, 541), (74, 54, 175, 178)),
    ((197, 271, 411, 550), (76, 54, 175, 183)),
    ((204, 254, 416, 537), (83, 52, 168, 166)),
    ((214, 311, 411, 584), (88, 50, 178, 178)),
    ((206, 268, 425, 550), (79, 54, 180, 183)),
    ((213, 245, 423, 527), (92, 52, 173, 161)),
]
LINES = {6: (box(211, 551, 396, 582), box(86, 171, 169, 187)), 9: (box(219, 541, 403, 570), box(92, 169, 173, 184))}

# What a 7 and a 0 do: hands are swapped with someone, or all go around
SWAP = polygon((60, 205), (76, 190), (81, 195), (74, 202), (109, 202), (106, 209), (74, 209), (81, 216), (76, 221))
AROUND = arc(121, 228, 21, 21, 110, 265)
AROUND_HEAD = polygon((117, 200), (129, 210), (117, 219))

for number, (large, small) in enumerate(NUMBERS):
    shape, corner = letter(str(number), *large), letter(str(number), *small)
    marks = []
    if number in LINES:
        shape, corner = (each + polygon(*line) for each, line in zip((shape, corner), LINES[number]))
    if number == 7:
        marks = cornered(SWAP + SWAP.turned(228, 411), 4, 0)
    if number == 0:
        lines, heads = (half + half.turned() for half in (each + each.turned(242, 456) for each in (AROUND, AROUND_HEAD)))
        marks = arrowed(lines, heads, 5, 3.5, 0)
    symbol(f"NUMBER_{number}", *raised(shape, 13, 14), *cornered(corner), *marks)

def skip(x, y, across, down):
    """A ring with a bar over it, whose two gaps are cut the other way around."""
    gap = Shape(*arc(0, 0, .69, .69, -12, -168).steps, ("Z", []))

    return (ellipse(0, 0, 1, 1) + gap + gap.at(0, 0, -1, -1)).rotated(-36).at(x, y, across, down)


symbol("SKIP", *raised(skip(313, 427, 128, 119), 13, 15), *cornered(skip(148.5, 113.5, 69.5, 66.5)))

ARROWS = Shape(
    ("M", [(303, 294)]), ("L", [(418, 294)]), ("L", [(398, 414)]), ("L", [(367, 380)]), ("L", [(300, 436)]), ("C", [(290, 444), (284, 446), (262, 442)]), ("C", [(246, 420), (252, 392), (274, 374)]), ("L", [(338, 326)]), ("Z", []),
    ("M", [(197, 561)]), ("L", [(214, 456)]), ("L", [(246, 492)]), ("L", [(312, 436)]), ("C", [(328, 420), (340, 410), (350, 414)]), ("C", [(362, 440), (350, 470), (328, 488)]), ("L", [(278, 528)]), ("L", [(306, 561)]), ("Z", []),
)


def arrows(left, top, right, bottom):
    return ARROWS.moved(lambda x, y: (left + (x - 197) * (right - left) / 221, top + (y - 294) * (bottom - top) / 267))


symbol("REVERSE", *raised(arrows(195, 297, 416, 560), 13, 14), *cornered(arrows(86, 52, 191, 181)))


def around(x, y, across, down, wide, end, *head):
    """An arrow most of the way around, as the line and the point of it."""
    return arc(x, y, across, down, end, 356), rounded(wide / 3, *head), wide


line, point, wide = around(141.5, 115, 55, 52, 10, 45, (174, 109), (221, 109), (198, 143))
symbol("SKIP_ALL", *arrowed(*around(314, 406, 137, 130, 25, 45, (400, 392), (511, 392), (454, 474)), 8, 8), *arrowed(line + line.turned(), point + point.turned(), wide, 4, 3))


def fanned(cards, edge, deep):
    """Cards each on the last, with their ink and what is on them, over the black that all of them stand on."""
    black = [path(sum((under(card, deep) for card, *_ in cards), Shape()), BLACK, BLACK, edge * 2)] if deep else []

    return black + [each for card, ink, *on in cards for each in (path(card, BLACK, BLACK, edge * 2), path(card, ink), *on)]


def plain(*places):
    return [(rounded(9, *box(*place)), WHITE) for place in places]


def plus(place, *digits):
    """A plus, and what follows it, each where it is."""
    return sum((letter(*digit) for digit in digits), letter("+", *place))


symbol("PLUS_2", *fanned(plain((273, 283, 399, 473), (211, 377, 337, 570)), 11, 14), *cornered(plus((67, 87, 124, 142), ("2", 137, 55, 207, 162))))
symbol("PLUS_4", *fanned(plain((380, 214, 499, 403), (130, 430, 251, 619), (219, 285, 340, 475), (292, 358, 412, 548)), 7, 17), *cornered(plus((69, 85, 126, 138), ("4", 143, 57, 214, 159))))


def held(wide, tall, *places):
    """Cards of a hand, each by its upper left corner and how far it is turned."""
    return [(rounded(wide / 12, *box(0, 0, wide, tall)).rotated(turn).at(left, top), WHITE) for left, top, turn in places]


HAND = held(110, 174, (199, 303, -26), (257, 259, -11), (328, 236, 5), (411, 234, 22))
SMALL_HAND = held(60, 92, (56, 119, -40), (80, 91, -23), (110, 65, -11), (151, 50, 4))
PILE = rounded(10, (158, 513), (284, 517), (270, 617), (107, 609)) + sum((rounded(3, (110, 612 + 11 * at), (270, 619 + 11 * at), (270, 627 + 11 * at), (110, 620 + 11 * at)) for at in range(4)), Shape())
UNDER_PILE = rounded(8, (148, 508), (291, 512), (290, 540), (279, 664), (94, 657), (97, 602))
LAID = Shape(("M", [(421, 346)]), ("C", [(427, 395), (412, 435), (390, 462)]), ("C", [(375, 482), (357, 500), (337, 511)]), ("L", [(354, 517)]), ("L", [(294, 525)]), ("L", [(320, 476)]), ("L", [(323, 496)]), ("C", [(352, 484), (376, 460), (393, 434)]), ("C", [(409, 408), (419, 380), (421, 346)]), ("Z", []))
THROWN = Shape(("M", [(84, 136)]), ("C", [(118, 100), (180, 78), (246, 84)]), ("L", [(240, 70)]), ("L", [(283, 100)]), ("L", [(239, 117)]), ("L", [(247, 99)]), ("C", [(190, 94), (138, 102), (84, 136)]), ("Z", []))

symbol(
    "DISCARD_ALL",
    *fanned(HAND, 7, 5), path(UNDER_PILE, BLACK), path(PILE, WHITE), path(LAID, BLACK),
    *fanned(SMALL_HAND, 4, 0), *fanned([(card.turned(), ink) for card, ink in SMALL_HAND], 4, 0), path(THROWN + THROWN.turned(), BLACK),
)


def wild(name, *paths):
    """In black until a color is named for it, and then on that color's ground."""
    paths = [*raised(OVAL, 10.5, 0), *paths]
    symbol(name, path(CARD, BLACK), *paths)
    symbol(f"{name}_NAMED", *paths)


def colorful(name, wide, tall, *places):
    return [dyed(f"{name}_{at}", color, rounded(9, *box(left, top, left + wide, top + tall))) for at, (color, left, top) in enumerate(places)]


def small_wild(left, top):
    return rounded(9, *box(left, top, left + 119, top + 187)), WHITE, path(rounded(8, *box(left + 9, top + 9, left + 110, top + 178)), BLACK), path(ellipse(left + 59.5, top + 93, 77, 41, -57.6), WHITE)


wild("WILD_DRAW_6", *fanned(colorful("SIX", 129, 203, ("RED", 385, 227), ("GREEN", 306, 399), ("BLUE", 304, 150), ("YELLOW", 206, 228), ("RED", 112, 383), ("BLUE", 208, 476)), 7, 20), *cornered(plus((57, 102, 105, 147), ("6", 118, 60, 192, 161))))

TEN = colorful("TEN", 121, 190, ("YELLOW", 339, 101), ("BLUE", 178, 173), ("GREEN", 412, 174), ("YELLOW", 92, 317), ("BLUE", 339, 331), ("RED", 92, 548), ("GREEN", 178, 403), ("RED", 412, 405))
wild("WILD_DRAW_10", *fanned([*TEN[:4], small_wild(252, 246), *TEN[4:], small_wild(252, 477)], 7, 20), *cornered(plus((59, 97, 107, 143), ("1", 100, 59, 147, 156), ("0", 159, 57, 233, 157))))

wild(
    "WILD_REVERSE_DRAW_4",
    *fanned(colorful("FOUR", 128, 201, ("YELLOW", 374, 196), ("BLUE", 206, 272), ("GREEN", 112, 425), ("RED", 281, 349)), 7, 18), *raised(arrows(187, 268, 423, 562), 13, 12),
    *cornered(arrows(57, 50, 130, 140) + plus((143, 54, 190, 98), ("4", 187, 54, 247, 138))),
)

# Sad faces, each by its color, its shape, its eyes and its mouth
FACES = [
    ("YELLOW", [(228, 228), (440, 264), (412, 366), (227, 366)], (303, 285), (338, 287), [(282, 332), (296, 303), (346, 302), (361, 338)]),
    ("BLUE", [(300, 350), (503, 377), (463, 492), (380, 492), (318, 460)], (367, 402), (402, 404), [(347, 450), (362, 422), (414, 418), (428, 455)]),
    ("RED", [(108, 379), (311, 341), (317, 458), (147, 496)], (192, 406), (226, 396), [(191, 456), (196, 424), (244, 414), (268, 434)]),
    ("GREEN", [(190, 468), (400, 456), (392, 580), (210, 596)], (272, 507), (307, 501), [(265, 558), (272, 524), (324, 518), (345, 545)]),
]


CHIN = polygon((272, 580), (338, 575), (328, 586), (304, 607), (286, 590))


def faces(name, place=lambda shape: shape, scale=1):
    cards = []
    for dye, corners, *eyes, mouth in FACES:
        outline = place(rounded(27, *corners) + (CHIN if dye == "GREEN" else Shape()))
        ink = dyed(f"{name}_{dye}", dye, outline)[1] if name else blend(*DYES[dye])
        sight = sum((place(ellipse(*eye, 9, 9)) for eye in eyes), Shape())
        cards.append((outline, ink, path(sight, BLACK), path(place(Shape(("M", mouth[:1]), ("C", mouth[1:]))), stroke=BLACK, wide=11 * scale)))

    return fanned(cards, 6.5 * scale, 14 * scale)


def shrunk(shape):
    return shape.at(1, -75, .49, .47)


wild("WILD_ROULETTE", *faces("SAD"), *faces(None, shrunk, .5), *faces(None, lambda shape: shrunk(shape).turned(), .5))


def ray(first, last, bend, tip):
    """A dark streak from the edge of the back, narrower and narrower."""
    (x, y), between = bend, ((first[0] + last[0]) / 2, (first[1] + last[1]) / 2)

    return Shape(("M", [first]), ("Q", [(x + (first[0] - between[0]) / 2, y + (first[1] - between[1]) / 2), tip]), ("Q", [(x + (last[0] - between[0]) / 2, y + (last[1] - between[1]) / 2), last]), ("Z", []))


RAYS = [
    ((80, 18), (103, 18), (185, 105), (242, 225)), ((142, 18), (160, 18), (218, 85), (252, 155)), ((203, 18), (209, 18), (240, 80), (260, 175)), ((244, 18), (261, 18), (284, 65), (300, 130)),
    ((295, 18), (322, 18), (356, 110), (351, 235)), ((354, 18), (364, 18), (381, 80), (381, 175)), ((422, 18), (441, 18), (440, 130), (422, 215)), ((482, 18), (492, 18), (484, 110), (465, 180)),
    ((517, 18), (524, 18), (514, 70), (502, 110)), ((564, 48), (564, 80), (545, 125), (522, 170)), ((564, 143), (564, 178), (530, 230), (497, 280)), ((37, 66), (37, 80), (118, 122), (180, 205)),
    ((37, 108), (37, 142), (138, 175), (195, 275)), ((37, 174), (37, 183), (65, 192), (90, 210)), ((37, 282), (37, 294), (65, 295), (90, 308)), ((37, 350), (37, 360), (55, 360), (76, 366)),
    ((37, 692), (37, 750), (80, 645), (112, 597)), ((52, 820), (73, 827), (80, 750), (100, 687)), ((101, 827), (108, 827), (112, 770), (124, 730)), ((130, 827), (139, 827), (145, 735), (159, 665)),
    ((180, 827), (196, 827), (188, 725), (199, 635)), ((254, 827), (263, 827), (242, 760), (240, 675)), ((295, 827), (321, 827), (268, 740), (269, 610)), ((355, 827), (371, 827), (338, 780), (320, 720)),
    ((446, 827), (461, 827), (398, 765), (366, 680)), ((508, 827), (533, 822), (425, 745), (382, 635)), ((564, 745), (564, 772), (490, 720), (445, 665)), ((564, 698), (564, 733), (475, 660), (427, 582)),
    ((564, 655), (564, 666), (550, 652), (535, 640)), ((37, 640), (37, 652), (50, 625), (65, 605)),
]

UNO = Shape(
    ("M", [(101, 300)]), ("L", [(127, 296)]), ("L", [(139, 372)]), ("C", [(142, 390), (153, 399), (170, 398)]), ("C", [(188, 396), (200, 385), (198, 366)]), ("L", [(190, 290)]), ("L", [(217, 287)]),
    ("L", [(227, 370)]), ("C", [(230, 402), (207, 424), (172, 427)]), ("C", [(136, 430), (115, 412), (110, 380)]), ("Z", []),
) + polygon((229, 286), (256, 283), (328, 357), (319, 277), (346, 273), (363, 403), (339, 407), (264, 331), (273, 412), (246, 416)) + ellipse(430, 329, 68, 69) + ellipse(430, 328, -38, 40)
SHINE = [
    polygon((x + 1, y + 6), (x + 17, y), (x + 19, y + 17), (x + 3, y + 24)) + polygon((x + 5, y + 29), (x + 20, y + 21), (x + 21, y + 30), (x + 7, y + 37)) for x, y in ((83, 351), (167, 293), (296, 278), (441, 306))
]
BANNER = polygon((45, 474), (54, 465), (197, 453), (192, 424), (200, 400), (368, 400), (374, 438), (536, 425), (547, 553), (540, 562), (58, 601))
SHOW_EM = [("S", 213, 440, 231, 462), ("H", 234, 438, 250, 459), ("O", 253, 435, 272, 456), ("W", 275, 431, 297, 453), ("'", 313, 425, 319, 436), ("E", 325, 424, 340, 447), ("M", 344, 421, 363, 444)]
# Each letter with how round its corners are
NO_MERCY = [
    (3, (73, 497), (90, 493), (109, 512), (115, 478), (129, 477), (129, 563), (116, 565), (97, 540), (97, 566), (79, 569)),
    (17, (134, 491), (199, 483), (206, 554), (141, 565)), (4, (162, 541), (182, 539), (179, 509), (161, 511)),
    (3, (241, 485), (260, 482), (272, 504), (278, 481), (299, 479), (303, 554), (291, 554), (284, 534), (277, 554), (270, 554), (260, 533), (259, 554), (245, 555)),
    (3, (306, 478), (351, 472), (354, 494), (326, 498), (327, 507), (349, 507), (352, 519), (327, 522), (328, 532), (355, 529), (358, 545), (313, 549)),
    (6, (359, 472), (398, 466), (411, 472), (416, 490), (405, 513), (421, 540), (402, 542), (381, 520), (381, 541), (365, 544)), (3, (381, 504), (394, 498), (397, 490), (381, 488)),
    (6, (419, 478), (430, 465), (463, 461), (467, 485), (443, 489), (444, 515), (467, 513), (470, 536), (440, 539), (425, 528)),
    (3, (469, 463), (490, 460), (500, 475), (510, 452), (528, 450), (515, 490), (512, 533), (490, 535), (490, 503)),
]

DYES["BACK"] = ("#b51512", "#970e0b")
standing = swept(UNO, 24, 14)
symbol(
    "BACK",
    path(CARD, BLACK), path(*dyed("BURST", "BACK", rounded(54, *box(37, 18, 564, 827)))), path(sum((ray(*each) for each in RAYS), Shape()), "#430809"),
    path(standing, WHITE, WHITE, 23), path(BANNER, BLACK), path(standing, BLACK, BLACK, 11), path(sum(SHINE, Shape()), "#2b292a"), path(UNO, WHITE, WHITE, 3), path(UNO, "#f3dc2b"),
    path(sum((letter(*each) for each in SHOW_EM), Shape()), WHITE, WHITE, 2.5), path(sum((rounded(*each) for each in NO_MERCY), Shape()), WHITE),
)

print("""<!--
Whole cards, 100 wide and 140 tall, called as CardPictures.kt says. The app reads this itself, so it holds only symbols, made of paths that
each give their own fill and stroke, and glows around a point. It is what tools/mercycards.py prints.
-->
<svg xmlns="http://www.w3.org/2000/svg">""")
print(*defs, *symbols, "</svg>", sep="\n")
