#!/usr/bin/env python3
"""Draws the people of table/src/main/resources/board/portraits.svg, whose symbols this prints: python3 tools/faces.py"""
import math
import re
from collections import namedtuple

Skin = namedtuple("Skin", "fill edge shade rosy nose shine line")
SKINS = {  # a big nose, what shines on a bald head and the line of a mouth last
    "peach": Skin("#f6c9a0", "#8a4f2d", "#e6a878", "#ee8f7c", "#efa682", "#fde6d0", "#8c2f22"),
    "fair": Skin("#fde0cb", "#a0654a", "#f2c3a7", "#f5a196", "#f7bda5", "#fff4ea", "#9c3a2c"),
    "tan": Skin("#dca26b", "#6f3d18", "#c4874f", "#d3714f", "#cb8553", "#f0cda2", "#74241a"),
    "brown": Skin("#a9693d", "#4d270f", "#8c512a", "#b5523a", "#96582f", "#cf9a6e", "#55190f"),
    "dark": Skin("#74472c", "#2c160a", "#5b341d", "#93422f", "#643a22", "#a27354", "#2b0f08"),
    "green": Skin("#9fce72", "#3f6420", "#7fb053", "#6f9f45", "#8abb5e", "#cdeaae", "#33501a"),
    "red": Skin("#e2513f", "#76180f", "#bf3728", "#a82a1d", "#cc4030", "#f79a8b", "#4d0d07"),
    "chalk": Skin("#f7f5f1", "#77706a", "#ddd8d0", "#e8646c", "#e9e4dc", "#ffffff", "#8c2f22"),
    "steel": Skin("#c3cbd4", "#4a5460", "#9aa5b1", "#8b97a4", "#aab4bf", "#eef2f6", "#3a424c"),
    "linen": Skin("#ece0c2", "#8b7a52", "#d3c39b", "#d3c39b", "#dccfa9", "#faf4e2", "#5f5232"),
}
HAIR = {  # fill, edge, light
    "black": ("#2b2626", "#0e0c0c", "#57504f"),
    "brown": ("#70431f", "#3a2110", "#9a6535"),
    "red": ("#c2571b", "#6d2c0a", "#e88440"),
    "blonde": ("#f3c93f", "#9a7414", "#fbe48a"),
    "white": ("#f0ede6", "#8d867c", "#ffffff"),
    "gray": ("#9b9da3", "#4d4f55", "#c9cbd0"),
    "pink": ("#f06aa8", "#8f2459", "#fbb0d2"),
    "blue": ("#3d8fe0", "#164a80", "#8fc4f5"),
    "green": ("#4fae4a", "#1f5a1d", "#97d992"),
    "purple": ("#8a55c7", "#46217a", "#bd97e8"),
}
DYES = {  # what is worn: fill, edge, light
    "red": ("#d3382f", "#6f130e", "#f07a70"),
    "orange": ("#ee8130", "#7d3a08", "#f9b377"),
    "yellow": ("#f3c93f", "#8c6a12", "#fbe48a"),
    "straw": ("#f2d26b", "#8c6a12", "#faeab0"),
    "green": ("#2f9a4c", "#0f4a20", "#63c27d"),
    "teal": ("#1f9c9a", "#0b4a49", "#66cfcc"),
    "blue": ("#2c5fb8", "#122c5c", "#6f9be6"),
    "purple": ("#7a48b8", "#3c1c66", "#ab84dd"),
    "pink": ("#ef6aa5", "#8a2453", "#f9b0d0"),
    "brown": ("#7a4a22", "#3a2110", "#b07a45"),
    "black": ("#2f3038", "#0b0b10", "#62646f"),
    "white": ("#fafafa", "#80848c", "#d9dce1"),
}

COVERS_EARS = set("afro bangs bob dreads flowing locks long mullet ringlets shortbangs waves antenna astronaut bandages feelers fur hijab knight ninja turban".split())


def n(value):
    return f"{value:.1f}".rstrip("0").rstrip(".")


def ellipse(x, y, rx, ry=None):
    """Of curves, which `flip` can mirror."""
    ry = ry or rx
    k = .5523
    return (f"M{n(x - rx)} {n(y)}C{n(x - rx)} {n(y - k * ry)} {n(x - k * rx)} {n(y - ry)} {n(x)} {n(y - ry)}"
            f"C{n(x + k * rx)} {n(y - ry)} {n(x + rx)} {n(y - k * ry)} {n(x + rx)} {n(y)}"
            f"C{n(x + rx)} {n(y + k * ry)} {n(x + k * rx)} {n(y + ry)} {n(x)} {n(y + ry)}"
            f"C{n(x - k * rx)} {n(y + ry)} {n(x - rx)} {n(y + k * ry)} {n(x - rx)} {n(y)}Z")


def star(x, y, r, points=5):
    turns = [(r if i % 2 == 0 else r * .45, math.pi * (i / points - .5)) for i in range(points * 2)]
    return "M" + "L".join(f"{n(x + far * math.cos(turn))} {n(y + far * math.sin(turn))}" for far, turn in turns) + "Z"


def mix(one, other, share):
    """The first color with a share of the other in it."""
    parts = [[int(color[i:i + 2], 16) for i in (1, 3, 5)] for color in (one, other)]
    return "#" + "".join(f"{round(a + (b - a) * share):02x}" for a, b in zip(*parts))


def flip(d):
    """Mirrors a path of absolute M, L, C, Q and Z about x = 50."""
    text, is_x = "", True
    for part in re.findall(r"[MLCQZ]|-?\d+\.?\d*", d):
        if part.isalpha():
            text += part
            is_x = True
            continue
        text += ("" if text[-1].isalpha() else " ") + (n(100 - float(part)) if is_x else part)
        is_x = not is_x
    return text


class Head:
    def __init__(self, name, hair, **has):
        self.name, self.hair, self.has = name, HAIR[hair], has
        self.skin = SKINS[has.get("skin", "peach")]
        self.dyed = DYES[has.get("dye", "red")]
        self.paths = []

    def add(self, d, fill="none", stroke=None, width=1.6):
        self.paths.append((d, fill, stroke, width))

    def both(self, d, *how, **more):
        self.add(d, *how, **more)
        self.add(flip(d), *how, **more)

    def hairy(self, d):
        self.add(d, self.hair[0], self.hair[1], 1.8)

    def strands(self, *ds):
        for d in ds:
            self.add(d, "none", self.hair[2])

    def wear(self, sort, stage=""):
        """Draws what this head has of a sort, if any, or what is seen of that behind it."""
        name = f"{stage}{sort}_{self.has.get(sort)}"
        if hasattr(self, name) if stage else sort in self.has:
            getattr(self, name)()

    def draw(self):
        has = self.has
        self.wear("style", "behind_")
        self.wear("hat", "behind_")
        self.add("M38 88L37 110L63 110L62 88Z", self.skin.shade, self.skin.edge)
        self.wear("neck")
        if has.get("ears") == "pointed":
            self.both("M22 56C16 48 8 42 1 40C2 54 10 70 23 72Z", self.skin.fill, self.skin.edge)
            self.both("M18 60C14 54 10 50 7 48", "none", self.skin.edge, width=1.2)
        elif not COVERS_EARS & {has["style"], has.get("hat")}:
            self.both("M21 54C13 50 11 62 15 69C17 74 22 73 23 70Z", self.skin.fill, self.skin.edge)
            self.both("M19 59C16 59 16 65 19 67", "none", self.skin.edge, width=1.2)
        jaw = has.get("jaw", "oval")
        self.add({
            "oval": "M50 18C70 18 80 34 80 54C80 80 66 99 50 99C34 99 20 80 20 54C20 34 30 18 50 18Z",
            "long": "M50 16C68 16 78 32 78 54C78 82 66 104 50 104C34 104 22 82 22 54C22 32 32 16 50 16Z",
            "round": "M50 20C72 20 82 36 82 58C82 82 68 97 50 97C32 97 18 82 18 58C18 36 28 20 50 20Z",
            "square": "M50 18C70 18 80 32 80 52L79 74C78 90 68 100 50 100C32 100 22 90 21 74L20 52C20 32 30 18 50 18Z",
            "pointed": "M50 8C78 8 88 28 86 48C84 72 62 102 50 102C38 102 16 72 14 48C12 28 22 8 50 8Z",
            "box": "M26 20L74 20Q80 20 80 26L80 92Q80 98 74 98L26 98Q20 98 20 92L20 26Q20 20 26 20Z",
        }[jaw], self.skin.fill, self.skin.edge, 2)
        if jaw not in ("pointed", "box"):
            self.add("M77 58C77 80 64 95 51 97C64 90 70 76 71 58Z", self.skin.shade)
        if has.get("rosy"):
            self.both(ellipse(30, 71, 7, 5.5), self.skin.rosy)
        self.wear("marks")
        if has.get("beard"):
            self.beard(has["beard"])
        self.mouth(has.get("mouth", "smile"))
        if has.get("mustache"):
            self.mustache(has["mustache"])
        self.nose(has.get("nose", "plain"))
        self.eyes(has.get("eyes", "brown"))
        self.wear("style")
        self.wear("glasses")
        self.wear("hat")
        if has.get("earrings"):
            self.earrings(has["earrings"])
        return self

    # The face

    def eyes(self, kind):
        iris = {"blue": "#2f86d8", "green": "#3f9a46", "red": "#d3281f"}.get(kind, "#6b3d1a")
        if kind == "alien":
            self.both("M25 44C35 40 47 50 46 62C36 66 24 58 25 44Z", "#15151b", "#000000", width=1.2)
            self.add(ellipse(32, 50, 2.6), "#ffffff")
            self.add(ellipse(63, 53, 2.6), "#ffffff")
        elif kind == "lamps":
            self.both(ellipse(36.5, 50, 9), "#3a424c", "#1e242b")
            self.both(ellipse(36.5, 50, 6), "#ffd84a", "#b98a1c", width=1.2)
            self.both(ellipse(35, 48, 1.8), "#ffffff")
        else:
            closed = {"shut": "left right", "wink": "right"}.get(kind, "")
            white = ellipse(37.5, 54, 7, 5.6)
            for side, d in (("left", white), ("right", flip(white))):
                if side not in closed:
                    self.add(d, "#ffffff", "#4a2c18", 1.3)
            for side, x in (("left", 38.3), ("right", 61.7)):
                if side in closed:
                    self.add(f"M{n(x - 7)} 56C{n(x - 4)} 50 {n(x + 4)} 50 {n(x + 7)} 56", "none", "#2a1a10", 2.4)
                else:
                    self.add(ellipse(x, 54.3, 3.9), iris)
                    self.add(ellipse(x, 54.3, 1.9), "#16100c")
                    self.add(ellipse(x + 1.3, 52.8, 1), "#ffffff")
            if kind == "sleepy":
                self.both("M30 54.5C30 46.5 45 46.5 45 54.5Z", self.skin.shade, "#4a2c18", width=1.3)
        self.brows(self.has.get("brow", "plain"))
        if self.has.get("lashes"):
            self.both("M31 51L27 48M33 49.5L30.5 46", "none", "#2a1a10", width=1.5)

    def brows(self, kind):
        edge = {HAIR["white"][0]: "#c9c3b8", HAIR["blonde"][0]: "#b98a1c"}.get(self.hair[0], self.hair[0])
        if kind == "none":
            return
        if kind == "one":
            self.add("M28 45C34 39 43 41 50 45C57 41 66 39 72 45", "none", edge, 5)
            return
        d, width = {
            "plain": ("M30 45C34 41.5 40 41.5 44 44", 3),
            "thick": ("M28 45C33 40 40 40 45 44", 6),
            "sad": ("M29 47C33 43 39 41 44 41", 3.4),
            "thin": ("M30 44C34 40 40 40 44 43", 1.6),
            "angry": ("M29 40C34 41 40 43 45 47", 4),
        }[kind]
        self.both(d, "none", edge, width=width)

    def nose(self, kind):
        if kind == "big":
            self.add("M45.5 55C42 63 33 69 34 76.5C35 82.5 43 82.5 50 84C57 82.5 65 82.5 66 76.5C67 69 58 63 54.5 55", self.skin.nose, self.skin.edge, 1.8)
            self.both("M41 79.5C42.5 77.5 45 77.5 46.5 79.5", "none", self.skin.edge, width=1.8)
            self.add(ellipse(46, 71, 3, 4), "#fbd9c0")
        elif kind == "clown":
            self.add(ellipse(50, 68, 8.5), "#e0322b", "#7d1712", 1.8)
            self.add(ellipse(47, 65, 2.4), "#ffffff")
        elif kind == "pointy":
            self.add("M48 54C46 62 38 70 36 77C41 80 50 79 55 75C57 72 55 69 54 67", self.skin.nose, self.skin.edge, 1.8)
        elif kind != "none":
            self.add({
                "plain": "M47.5 60C46 65 43.5 68 45 70.5C47 72.5 53 72.5 55 70.5C56 69 55 67.5 54 66.5",
                "wide": "M47 60C46 65 40.5 67 41 71C41.5 75 47 73.5 50 74.5C53 73.5 58.5 75 59 71C59.5 67 54 65 53 60",
                "slits": "M47.5 70L46.5 73M52.5 70L53.5 73",
            }[kind], "none", self.skin.edge, 1.9)

    def mouth(self, kind):
        y = 89 if self.has.get("nose") == "big" else 84
        line = self.skin.line
        if kind == "smile":
            self.add(f"M40 {y - 2}C45 {y + 4} 55 {y + 4} 60 {y - 2}", "none", line, 2.4)
        elif kind == "smirk":
            self.add(f"M41 {y + 1}C47 {y + 3} 56 {y + 2} 61 {y - 4}", "none", line, 2.4)
        elif kind == "flat":
            self.add(f"M41 {y}L59 {y}", "none", line, 2.4)
        elif kind in ("grin", "gap"):
            self.add(f"M37 {y - 3}C42 {y + 8} 58 {y + 8} 63 {y - 3}Q50 {y + 1} 37 {y - 3}Z", "#ffffff", line, 2)
            if kind == "gap":
                self.add(f"M48 {y - 1}L48 {y + 4.4}L53 {y + 4.4}L53 {y - 1}Z", "#5c1712")
        elif kind == "open":
            self.add(f"M35 {y - 5}C42 {y - 2} 58 {y - 2} 65 {y - 5}C65 {y + 7} 57 {y + 10} 50 {y + 10}C43 {y + 10} 35 {y + 7} 35 {y - 5}Z", "#6e1b16", line, 2)
            self.add(f"M38 {y - 3.4}C45 {y - 1.4} 55 {y - 1.4} 62 {y - 3.4}L61 {y + .6}C55 {y + 2} 45 {y + 2} 39 {y + .6}Z", "#ffffff")
            self.add(ellipse(50, y + 6.8, 6.5, 2.4), "#e8717c")
        elif kind == "oh":
            self.add(ellipse(50, y, 5, 6), "#6e1b16", line, 2)
        elif kind in ("tongue", "buck"):
            if kind == "tongue":
                self.add(f"M46 {y + 1}L46 {y + 7}C46 {y + 13} 56 {y + 13} 56 {y + 7}L56 {y + 1}Z", "#ee6f7d", "#8c2f3a", 1.5)
                self.add(f"M51 {y + 2}L51 {y + 7}", "none", "#8c2f3a", 1.2)
            else:
                self.add(f"M45 {y + 1}L45.5 {y + 8}L54.5 {y + 8}L55 {y + 1}Z", "#ffffff", line, 1.4)
                self.add(f"M50 {y + 1}L50 {y + 8}", "none", line, 1.2)
            self.add(f"M39 {y - 2}C45 {y + 3.4} 55 {y + 3.4} 61 {y - 2}", "none", line, 2.4)
        elif kind == "frown":
            self.add(f"M40 {y + 4}C45 {y - 2} 55 {y - 2} 60 {y + 4}", "none", line, 2.6)
        elif kind == "lips":
            fill, edge = ("#2c2830", "#0b0a0d") if self.has.get("lipstick") == "black" else ("#d3382f", "#7d1712")
            self.add(f"M38 {y}C42 {y - 4} 47 {y - 5} 50 {y - 2}C53 {y - 5} 58 {y - 4} 62 {y}C58 {y + 7} 42 {y + 7} 38 {y}Z", fill, edge, 1.5)
            self.add(f"M39 {y}Q50 {y + 3} 61 {y}", "none", edge, 1.3)
        elif kind == "big":
            self.add(f"M34 {y}C40 {y - 6} 46 {y - 6} 50 {y - 3}C54 {y - 6} 60 {y - 6} 66 {y}C60 {y + 10} 40 {y + 10} 34 {y}Z", "#d9786a", line, 1.6)
            self.add(f"M35 {y}Q50 {y + 3} 65 {y}", "none", line, 1.6)
        elif kind == "fangs":
            self.both(f"M42 {y + .5}L43.7 {y + 7}L46.5 {y + 1.5}Z", "#ffffff", line, width=1.1)
            self.add(f"M37 {y - 2}C44 {y + 3} 56 {y + 3} 63 {y - 2}", "none", line, 2.4)
        elif kind == "clown":
            self.add("M27 80C35 76 42 79 50 79C58 79 65 76 73 80C70 97 30 97 27 80Z", "#e0322b", "#7d1712", 1.6)
            self.add("M35 83C44 85 56 85 65 83C60 92 40 92 35 83Z", "#ffffff", "#7d1712", 1.2)
        elif kind == "stitched":
            self.add("M37 85C44 82 56 88 63 84", "none", line, 2.4)
            self.add("M41 81L41 88M47 81L47 88M53 82L53 89M59 82L59 89", "none", line, 1.5)
        elif kind == "grille":
            self.add("M34 76L66 76L66 88L34 88Z", "#3a424c", "#1e242b", 1.6)
            self.add("M42 76L42 88M50 76L50 88M58 76L58 88", "none", "#c3cbd4", 1.6)

    def earrings(self, kind):
        if kind == "hoops":
            self.both(ellipse(16, 80, 5.5, 6.5), "none", "#7a5a00", width=3.4)
            self.both(ellipse(16, 80, 5.5, 6.5), "none", "#f2c230", width=2)
        elif kind == "pearls":
            self.both(ellipse(17, 77, 3.8), "#fdfbf5", "#8d867c", width=1.2)
        else:
            self.both(ellipse(18, 79, 3.6), "#f2c230", "#7a5a00", width=1.2)

    # What is on the skin

    def marks_freckles(self):
        spot = mix(self.skin.fill, self.skin.edge, .55)
        for x, y in ((28, 66), (33, 64.5), (31, 69.5), (36, 68.5), (26.5, 70.5)):
            self.both(ellipse(x, y, 1), spot)

    def marks_mole(self):
        self.add(ellipse(65, 77, 1.8), "#4a2414")

    def marks_wart(self):
        self.add(ellipse(33, 74, 2.8), self.skin.shade, self.skin.edge, 1.2)

    def marks_wrinkles(self):
        crease = mix(self.skin.shade, self.skin.edge, .45)
        self.both("M28 63C31 66 35 67 39 65.5", "none", crease, width=1.3)
        self.both("M25 50L21.5 48M25 54L21 54M25 58L21.5 60", "none", crease, width=1.2)
        self.both("M37 74C34 78 34 82 35 86", "none", crease, width=1.3)

    def marks_stubble(self):
        self.add("M21 62C22 84 35 98.5 50 98.5C65 98.5 78 84 79 62C76 73 68 76 62 74.5C55 73 45 73 38 74.5C32 76 24 73 21 62Z", mix(self.skin.fill, "#3a3634", .28))

    def marks_heart(self):
        self.add("M69 78C62 73 61 69 63.5 67C66 65.5 68.4 67 69 69C69.6 67 72 65.5 74.5 67C77 69 76 73 69 78Z", "#e0322b", "#7d1712", 1)

    def marks_plaster(self):
        self.add("M58 71L72 63Q76 62 77 65.5Q78 68 75 70L61 78Q57 79 56 76Q55 73 58 71Z", "#f3d3a4", "#9a6a35", 1.3)
        self.add("M64 67.5L70 64.2L73 70.8L67 74.5Z", "#fbe8cb", "#9a6a35", 1)

    def marks_ring(self):
        self.add("M46.5 72.5C45.5 79 54.5 79 53.5 72.5", "none", "#5d646e", 2.2)

    def marks_diamonds(self):
        self.both("M37.5 36L42 54L37.5 72L33 54Z", "#3d7fe0", "#164a80", width=1.2)

    def marks_bolts(self):
        for x, y in ((25.5, 26), (74.5, 26), (25.5, 92), (74.5, 92)):
            self.add(ellipse(x, y, 1.9), "#7a8591", "#3a424c", 1)

    def marks_stitches(self):
        self.add("M60 64L75 73M61 69L65 63M66 72L70 66M71 75L75 69", "none", self.skin.line, 1.8)

    def marks_hero(self):
        """A mask over the eyes."""
        fill, edge, _ = self.dyed
        self.add("M17 46C28 38 42 42 50 48C58 42 72 38 83 46C84 60 72 68 61 65C55 63 52 60 50 59C48 60 45 63 39 65C28 68 16 60 17 46Z", fill, edge, 1.8)

    def marks_whiskers(self):
        self.both("M33 72L16 68M33 76L15 77M34 80L17 86", "none", "#1d1a1a", width=1.6)
        self.add("M45 67L55 67L50 73Z", "#e8717c", "#1d1a1a", 1.4)

    # What is around the neck

    def neck_bowtie(self):
        fill, edge, _ = self.dyed
        self.both("M49 105L33 98.5L33 111L49 107Z", fill, edge, width=1.6)
        self.add(ellipse(50, 105.6, 3.6, 4), fill, edge, 1.6)

    def neck_pearls(self):
        for x, y in ((34, 101), (37.6, 104.6), (42, 107), (47, 108.2), (53, 108.2), (58, 107), (62.4, 104.6), (66, 101)):
            self.add(ellipse(x, y, 2.9), "#fdfbf5", "#8d867c", 1)

    def neck_scarf(self):
        fill, edge, light = self.dyed
        self.add("M28 98C38 106 62 106 72 98C78 102 77 109 74 112L26 112C23 109 22 102 28 98Z", fill, edge, 1.8)
        self.add("M36 104L34 111M44 106L43 111M56 106L57 111M64 104L66 111", "none", light, 2)

    def neck_cape(self):
        """A high collar, red inside."""
        self.both("M40 111L18 112L6 78C18 82 30 92 38 104Z", "#c3271f", "#0b0b10", width=1.8)
        self.both("M22 112L2 112L6 78C10 92 15 102 22 112Z", "#2f3038", "#0b0b10", width=1.8)

    def neck_ruff(self):
        for x, y, color in ((22, 101, "#f3c93f"), (31, 105, "#3d7fe0"), (41, 107, "#e0322b"), (50, 108, "#f3c93f"), (59, 107, "#3d7fe0"), (69, 105, "#e0322b"), (78, 101, "#f3c93f")):
            self.add(ellipse(x, y, 7, 6), color, "#4a2c18", 1.4)

    def mustache(self, kind):
        d = {
            "bushy": "M50 74C43 72 33 75 28 85C35 84 42 85 50 80Z",
            "thin": "M50 76C44 74 37 76 33 80C39 80.5 45 80.5 50 79Z",
            "droopy": "M50 75C43 72 35 75 32 82C31 88 31 93 33 96C37 92 37 86 41 83C45 81 48 81 50 80Z",
            "handlebar": "M50 75C44 72 37 76 33 81C29 85 24 82 26 75C19 80 23 91 32 88C40 87 46 84 50 80Z",
            "walrus": "M50 73C40 69 29 77 28 91C34 93.5 38 90.5 42 91C45 92 48 91.5 50 89.5Z",
        }[kind]
        self.both(d, self.hair[0], self.hair[1], width=1.4)

    def beard(self, kind):
        self.hairy({
            "full": "M19 56C18 86 32 108 50 108C68 108 82 86 81 56C78 67 74 72 69 73C58 69 42 69 31 73C26 72 22 67 19 56Z",
            "chin": "M21 60C20 84 34 108 50 108C66 108 80 84 79 60C76 76 70 79 66 80C60 92 40 92 34 80C30 79 24 76 21 60Z",
            "long": "M19 56C17 82 22 102 31 111L69 111C78 102 83 82 81 56C78 67 74 72 69 73C58 69 42 69 31 73C26 72 22 67 19 56Z",
            "strap": "M20 54C19 86 34 106 50 106C66 106 81 86 80 54L75.5 58C75 80 63 97 50 97C37 97 25 80 24.5 58Z",
            "goatee": "M40 91C45 88 55 88 60 91C62 99 57 108 50 108C43 108 38 99 40 91Z",
            "sides": "M19 48L20 72C23 80 30 82 34 78C30 70 27 62 27 48ZM81 48L80 72C77 80 70 82 66 78C70 70 73 62 73 48Z",
        }[kind])
        if kind in ("goatee", "sides", "strap"):
            return
        self.strands("M29 84C33 94 39 100 45 103", "M71 84C67 94 61 100 55 103", "M50 96L50 104")
        # The skin around the mouth
        if kind != "chin":
            self.add("M37 82C41 76 59 76 63 82C61 91 39 91 37 82Z", self.skin.fill, self.hair[1], 1.2)

    # Glasses

    def rims(self, d, color, fill="none", bridge="M47.5 53Q50 50 52.5 53", arms="M25.5 52L19 50", width=2.8):
        self.both(d, fill, color, width=width)
        self.add(bridge, "none", color, width)
        self.both(arms, "none", color, width=width - .2)

    def glasses_round(self):
        self.rims(ellipse(36.5, 54.5, 11, 10), self.has.get("rims", "#202020"))

    def glasses_square(self):
        self.rims("M25 46.5L47.5 46.5L46.5 61Q46 64 43 64L30 64Q27 64 26.5 61Z", "#202020", bridge="M47.5 50Q50 48.5 52.5 50", arms="M25 49L19 48", width=3)

    def glasses_cat(self):
        self.rims("M21 42C30 45 40 45 47 48.5C48 60 41 64.5 35 64C27 63 25 54 21 42Z", self.has.get("rims", "#c2261d"), bridge="M47 51Q50 49 53 51", arms="M23 47L19 48", width=3)

    def glasses_shades(self):
        self.rims("M25 47.5L47.5 47.5C48.5 59 43 65 36 65C28.5 65 24 58 25 47.5Z", "#0f0f14", "#25262e", bridge="M47.5 50Q50 48.5 52.5 50", arms="M25 49.5L19 48")
        self.add("M30 52L35 59M57 52L62 59", "none", "#7d808c", 2)

    def glasses_hearts(self):
        self.rims("M36.5 67C25 59 23 52 26.5 47.5C30 44 35 45.5 36.5 50C38 45.5 43 44 46.5 47.5C50 52 48 59 36.5 67Z", "#8a2453", "#ef6aa5", bridge="M47.5 51Q50 49.5 52.5 51", arms="M25.5 50L19 49", width=2.2)
        self.add("M30 51L33 55M57 51L60 55", "none", "#fbd0e2", 2)

    def glasses_half(self):
        self.rims("M26 62L47 62C47 70 42 73 36.5 73C31 73 26 70 26 62Z", "#7a5a00", bridge="M47 63.5Q50 61.5 53 63.5", arms="M26 62.5L19 59", width=1.9)

    def glasses_monocle(self):
        self.add(ellipse(62.5, 54.5, 11, 10.5), "none", "#7a5a00", 3.6)
        self.add(ellipse(62.5, 54.5, 11, 10.5), "none", "#f2c230", 1.8)
        self.add("M73 58C79 72 74 86 80 104", "none", "#7a5a00", 1.6)

    def glasses_patch(self):
        self.add("M48 47L81 33M27 50L19 46", "none", "#15151b", 2.4)
        self.add("M26 47C32 44.5 42 44.5 48 47.5C49 59 42 65 37 64.5C31 64 26 57 26 47Z", "#25262e", "#0b0b10", 1.6)

    # Hair

    def style_parted(self):
        self.hairy("M20 55C13 30 24 8 47 10C60 4 84 14 82 40C82 46 81 50 80 55C78 46 75 40 70 36C58 37 46 33 38 24C35 33 26 42 20 55Z")
        self.strands("M40 18C50 24 62 28 72 29", "M46 14C56 18 66 20 74 24")

    def style_combed(self):
        self.hairy("M20 54C14 34 22 12 46 11C70 8 84 28 80 54C78 47 77 42 75 38C70 26 58 24 50 26C40 24 30 30 26 38C23 42 21 48 20 54Z")
        self.strands("M30 22C40 16 58 15 70 24", "M34 18C44 12 58 12 66 17", "M26 30C36 22 62 20 74 32")

    def style_curly(self):
        for x, y in ((24, 46), (23, 35), (28, 25), (37, 17), (50, 14), (63, 17), (72, 25), (77, 35), (76, 46), (38, 26), (50, 23), (62, 26)):
            self.hairy(ellipse(x, y, 8))
        self.strands("M34 16C37 13 41 13 43 16", "M50 13C53 10 58 12 59 15", "M26 26C28 22 32 22 34 25", "M66 25C68 21 73 22 74 26")

    def style_spiky(self):
        self.hairy("M20 54C15 42 17 30 20 25L13 24L23 17L20 8L32 12L36 3L46 10L54 2L60 10L70 5L72 14L83 13L79 22L87 28L80 31C83 40 82 47 80 54C78 46 75 41 72 37L64 40L56 35L48 40L40 34L32 39C27 43 22 48 20 54Z")
        self.strands("M40 12L42 24", "M54 11L54 24", "M66 14L63 26", "M30 18L34 28")

    def style_bald(self):
        self.both("M22 62C13 58 11 44 18 33C22 29 25 31 25 36C22 44 23 54 22 62Z", self.hair[0], self.hair[1], width=1.8)
        self.add("M38 24C44 20 54 20 60 23", "none", self.skin.shine, 3)

    def behind_style_afro(self):
        for x, y in ((14, 62), (10, 48), (12, 33), (20, 20), (33, 11), (50, 8), (67, 11), (80, 20), (88, 33), (90, 48), (86, 62)):
            self.hairy(ellipse(x, y, 11))
        self.add("M14 60L18 22L50 8L82 22L86 60Z", self.hair[0])

    def style_afro(self):
        for x, y in ((26, 36), (33, 27), (43, 22), (57, 22), (67, 27), (74, 36)):
            self.hairy(ellipse(x, y, 8))
        self.add("M28 34L36 20L50 14L64 20L72 34L58 26L42 26Z", self.hair[0])
        self.strands("M14 32C16 28 21 28 22 32", "M30 13C33 9 38 11 38 15", "M62 13C65 9 70 11 70 15", "M80 33C82 28 87 30 87 34", "M9 50C11 46 15 47 16 50")

    def behind_style_long(self):
        self.hairy("M50 6C82 6 90 32 88 60C87 80 92 94 95 104C82 110 70 108 64 102L36 102C30 108 18 110 5 104C8 94 13 80 12 60C10 32 18 6 50 6Z")

    def style_long(self):
        self.hairy("M50 10C26 10 16 32 17 60C16 72 19 78 20 84C26 70 24 54 28 44C34 38 44 32 50 22C56 32 66 38 72 44C76 54 74 70 80 84C81 78 84 72 83 60C84 32 74 10 50 10Z")
        self.strands("M46 16C32 22 24 36 22 54", "M54 16C68 22 76 36 78 54", "M12 70C13 82 10 92 9 100", "M88 70C87 82 90 92 91 100")

    def behind_style_waves(self):
        self.hairy("M50 6C80 6 90 26 86 46C94 54 84 64 90 74C95 84 84 96 72 92L28 92C16 96 5 84 10 74C16 64 6 54 14 46C10 26 20 6 50 6Z")

    def style_waves(self):
        self.hairy("M19 62C12 34 26 8 50 8C74 8 88 34 81 62C78 52 76 44 70 38C58 40 44 36 38 28C34 38 24 46 19 62Z")
        self.strands("M36 16C48 10 60 12 70 22", "M42 22C52 28 62 30 72 32", "M12 60C16 66 12 72 14 80", "M88 60C84 66 88 72 86 80")

    def behind_style_pigtails(self):
        self.both("M20 40C6 38 0 54 4 70C6 82 2 90 6 98C14 96 22 84 22 70C24 58 22 48 20 40Z", self.hair[0], self.hair[1], width=1.8)
        self.strands("M10 52C8 64 10 76 8 90", "M90 52C92 64 90 76 92 90", "M16 54C14 66 16 72 14 82", "M84 54C86 66 84 72 86 82")

    def style_pigtails(self):
        self.hairy("M19 54C14 30 26 8 50 8C74 8 86 30 81 54C78 46 76 42 73 38C68 42 64 41 60 35C56 41 50 41 48 35C44 41 38 42 34 36C28 42 23 46 19 54Z")
        self.strands("M50 9L50 28", "M40 11C36 18 34 24 34 30", "M60 11C64 18 66 24 66 30")
        self.both("M17 42L6 34L6 50ZM17 42L26 36L26 50Z", "#3d8fd9", "#123f73", width=1.4)

    def behind_style_locks(self):
        self.hairy("M50 6C80 6 90 28 88 52C88 66 92 74 86 84C80 88 76 84 74 78L26 78C24 84 20 88 14 84C8 74 12 66 12 52C10 28 20 6 50 6Z")

    def style_locks(self):
        self.hairy("M50 9C28 9 14 30 16 60C22 56 22 48 26 42C36 40 46 34 50 24C54 34 64 40 74 42C78 48 78 56 84 60C86 30 72 9 50 9Z")
        self.strands("M46 14C34 20 26 30 22 44", "M54 14C66 20 74 30 78 44", "M14 62C16 70 13 76 15 80", "M86 62C84 70 87 76 85 80")

    def style_hatted(self):
        """What shows of it from under a hat."""
        self.both("M22 66C13 60 13 44 18 34L28 34C24 42 24 54 22 66Z", self.hair[0], self.hair[1], width=1.8)

    def behind_style_bob(self):
        self.hairy("M50 10C80 10 88 34 86 54C86 70 90 76 84 82C76 86 70 80 70 74L30 74C30 80 24 86 16 82C10 76 14 70 14 54C12 34 20 10 50 10Z")

    def style_bob(self):
        self.both("M28 34C22 44 26 60 20 76C13 74 14 60 14 52C14 44 18 36 28 30Z", self.hair[0], self.hair[1], width=1.8)

    def style_none(self):
        self.add("M38 25C44 21.5 54 21.5 60 24", "none", self.skin.shine, 3)

    def style_buzz(self):
        self.hairy("M20 53C14 28 30 12 50 12C70 12 86 28 80 53C79 45 77 39 73 35C60 29 40 29 27 35C23 39 21 45 20 53Z")

    def style_flattop(self):
        self.hairy("M20 54C17 40 17 22 20 7L80 5C83 22 83 40 80 54C79 45 77 39 73 35C60 30 40 30 27 35C23 39 21 45 20 54Z")
        self.strands("M31 13L32 24", "M44 12L44 22", "M57 11L57 22", "M69 11L68 23")

    def style_mohawk(self):
        self.hairy("M39 31L33 21L40 19L34 9L43 9L42 1L50 5L58 1L57 9L66 9L60 19L67 21L61 31C54 27 46 27 39 31Z")
        self.strands("M46 9L46 23", "M54 9L54 23")

    def style_pompadour(self):
        self.hairy("M20 56C14 42 15 30 21 25C13 8 33 -1 55 1C80 3 90 16 80 28C84 38 82 48 80 56C79 46 76 39 71 34C56 37 40 35 29 32C24 38 21 47 20 56Z")
        self.strands("M26 21C34 9 56 6 74 14", "M30 26C42 17 60 15 76 22")

    def style_slick(self):
        """Back from a peak on the forehead."""
        self.hairy("M20 56C13 32 24 9 50 9C76 9 87 32 80 56C79 42 72 31 62 28C57 28 53 31 50 37C47 31 43 28 38 28C28 31 21 42 20 56Z")
        self.strands("M38 14C32 18 28 24 26 32", "M50 13L50 28", "M62 14C68 18 72 24 74 32")

    def style_pixie(self):
        self.hairy("M20 60C11 34 24 8 52 8C78 8 89 32 81 60C79 50 77 45 74 41C64 45 44 41 34 25C35 38 28 47 25 58Z")
        self.strands("M36 19C44 30 58 35 72 35", "M46 14C54 22 66 26 76 28")

    def style_emo(self):
        """Over one eye."""
        self.hairy("M20 62C9 30 26 6 52 7C80 8 91 34 82 64C80 53 78 46 74 40C70 33 62 27 55 23C56 44 46 62 23 68Z")
        self.strands("M46 14C46 32 38 48 26 58", "M56 14C68 19 75 28 78 38")

    def behind_style_mullet(self):
        self.hairy("M18 46C10 66 12 88 5 104C18 109 30 105 34 96L66 96C70 105 82 109 95 104C88 88 90 66 82 46Z")

    def style_mullet(self):
        self.style_spiky()

    def style_cap(self):
        """Drawn back, as for a bun."""
        self.hairy("M20 54C14 30 29 14 50 14C71 14 86 30 80 54C78 41 67 28 50 27C33 28 22 41 20 54Z")
        self.strands("M46 18C36 21 29 28 25 38", "M54 18C64 21 71 28 75 38")

    def behind_style_bun(self):
        self.hairy(ellipse(50, 11, 15, 10.5))
        self.strands("M41 9C45 4 55 4 59 9")

    def style_bun(self):
        self.style_cap()

    def behind_style_buns(self):
        self.both(ellipse(20, 17, 13, 12.5), self.hair[0], self.hair[1], width=1.8)
        self.both("M13 16C14 10 22 8 26 13C28 18 22 22 19 18", "none", self.hair[2])

    def style_buns(self):
        self.style_cap()

    def behind_style_ponytail(self):
        self.hairy("M70 18C92 4 106 28 95 52C90 66 98 80 89 96C77 86 76 68 81 52C85 38 79 30 70 18Z")
        self.strands("M86 24C94 36 86 56 88 78")

    def style_ponytail(self):
        self.style_cap()
        self.add("M75 17C80 17 85 22 84 28L79 27C79 23 77 21 73 21Z", "#e0457b", "#7a1f42", 1.3)

    def behind_style_braids(self):
        for y in (100, 91, 82, 73, 64, 55):
            self.both(ellipse(11, y, 8 - (y - 55) / 22, 7), self.hair[0], self.hair[1], width=1.6)
        self.both("M7 100L16 100L15 104L8 104Z", "#e0457b", "#7a1f42", width=1.2)

    def style_braids(self):
        self.hairy("M18 58C11 32 27 8 50 8C73 8 89 32 82 58C79 42 68 30 50 24C32 30 21 42 18 58Z")
        self.strands("M46 13C34 18 26 27 23 38", "M54 13C66 18 74 27 77 38")

    def behind_style_bangs(self):
        self.behind_style_long()

    def style_bangs(self):
        self.hairy("M17 74C9 30 26 7 50 7C74 7 91 30 83 74C79 64 78 52 76 42Q50 36 24 42C22 52 21 64 17 74Z")
        self.strands("M35 13C31 20 30 27 30 35", "M50 11L50 33", "M65 13C69 20 70 27 70 35", "M13 74C14 84 11 92 10 99", "M87 74C86 84 89 92 90 99")

    def behind_style_shortbangs(self):
        self.behind_style_bob()

    def style_shortbangs(self):
        self.hairy("M17 76C9 30 26 7 50 7C74 7 91 30 83 76C79 64 78 52 76 42Q50 36 24 42C22 52 21 64 17 76Z")
        self.strands("M35 13C31 20 30 27 30 35", "M50 11L50 33", "M65 13C69 20 70 27 70 35")

    def behind_style_dreads(self):
        for x, foot in ((9, 88), (18, 98), (27, 102)):
            self.both(f"M36 12C{x + 4} 16 {x - 4.5} 34 {x - 4.5} 56L{x - 4.5} {foot}Q{x} {foot + 8} {x + 4.5} {foot}L{x + 4.5} 56C{x + 4.5} 42 {x + 10} 28 40 22Z", self.hair[0], self.hair[1], width=1.6)
            self.both(f"M{x - 3} 60L{x + 3} 63M{x - 3} 74L{x + 3} 77M{x - 3} 88L{x + 3} 91", "none", self.hair[2], width=1.3)

    def style_dreads(self):
        self.hairy("M19 60C9 34 22 7 50 7C78 7 91 34 81 60C78 44 70 33 60 29L50 34L40 29C30 33 22 44 19 60Z")
        self.strands("M40 12C34 17 30 23 28 32", "M50 11L50 27", "M60 12C66 17 70 23 72 32")

    def behind_style_ringlets(self):
        for x, y in ((14, 40), (11, 53), (13, 66), (9, 78), (14, 90), (24, 98)):
            self.both(ellipse(x, y, 11, 10), self.hair[0], self.hair[1], width=1.8)

    def style_ringlets(self):
        for x, y in ((21, 47), (22, 35), (29, 25), (39, 18), (50, 15), (61, 18), (71, 25), (78, 35), (79, 47)):
            self.hairy(ellipse(x, y, 9))
        self.strands("M35 16C38 12 43 12 45 16", "M56 14C60 10 65 13 66 17", "M24 26C26 21 31 21 33 25", "M8 52C10 47 15 47 17 51", "M83 52C85 47 90 47 92 51", "M7 78C9 73 13 73 15 77", "M85 78C87 73 91 73 93 77")

    def behind_style_flowing(self):
        """Long, from under a hat."""
        self.hairy("M15 34L85 34C91 58 87 80 95 104C82 110 70 108 64 102L36 102C30 108 18 110 5 104C13 80 9 58 15 34Z")

    def style_flowing(self):
        self.both("M30 32C23 42 26 62 20 84C14 74 12 48 17 34Z", self.hair[0], self.hair[1], width=1.8)
        self.strands("M12 66C13 80 11 92 10 100", "M88 66C87 80 89 92 90 100")

    # Hats

    def hat_fedora(self, color="#8d8f96", edge="#3f4148", band="#2d2f36"):
        self.add("M24 30C26 8 36 1 44 5Q50 8 56 5C64 1 74 8 76 30Z", color, edge, 2)
        self.add("M24 30C25 25 25.5 22 26 20Q50 27 74 20C74.5 22 75 25 76 30Q50 38 24 30Z", band)
        self.add("M6 34C18 26 82 26 94 34C86 42 68 40 50 40C32 40 14 42 6 34Z", color, edge, 2)

    def hat_brown(self):
        self.hat_fedora("#7a4a22", "#3a2110", "#d9b36a")

    def hat_cap(self):
        self.add("M14 24C14 8 34 2 50 2C66 2 86 8 86 24C84 30 80 31 78 32L22 32C20 31 16 30 14 24Z", "#2c4f9e", "#12244f", 2)
        self.add("M22 30Q50 24 78 30L78 38Q50 32 22 38Z", "#16295c", "#0c1836", 1.4)
        self.add("M22 37Q50 31 78 37C76 45 24 45 22 37Z", "#101a36", "#060b18", 1.4)
        self.add(ellipse(50, 22, 5.5), "#f3c93f", "#7a5a00", 1.4)
        self.add("M50 18.5L50 25.5M47 23Q50 27 53 23", "none", "#7a5a00", 1.4)

    def hat_beret(self):
        self.add("M15 36C8 18 34 1 60 4C84 6 98 22 88 32C80 40 70 34 50 33C34 33 24 36 15 36Z", "#2f9a4c", "#0f4a20", 2)
        self.add("M15 36C24 31 70 29 88 32C86 37 80 38 76 38Q50 33 22 40C18 40 16 39 15 36Z", "#1f7437")
        self.add("M58 5C58 3 60 1.5 63 2", "none", "#0f4a20", 3)
        self.add("M34 12C44 8 58 8 66 12", "none", "#63c27d", 2.4)

    def hat_flowers(self):
        self.add("M25 32C24 10 36 2 50 2C64 2 76 10 75 32Z", "#f2d26b", "#8c6a12", 2)
        self.add("M4 36C18 27 82 27 96 36C86 45 68 41 50 41C32 41 14 45 4 36Z", "#f2d26b", "#8c6a12", 2)
        self.add("M25 31Q50 25 75 31L75 25Q50 19 25 25Z", "#d3382f")
        for x, y, color in ((34, 22, "#e0457b"), (46, 17, "#ffffff"), (59, 20, "#6a5acd")):
            for dx, dy in ((0, -4), (3.8, -1.2), (2.4, 3.2), (-2.4, 3.2), (-3.8, -1.2)):
                self.add(ellipse(x + dx, y + dy, 2.7), color, "#5a2340", .7)
            self.add(ellipse(x, y, 2.1), "#f7b500")

    def dome(self, edge_y=34):
        """The top of a hat that sits close, for whatever is its rim."""
        fill, edge, light = self.dyed
        self.add(f"M17 {edge_y}C14 12 32 3 50 3C68 3 86 12 83 {edge_y}Q50 {edge_y - 8} 17 {edge_y}Z", fill, edge, 2)
        self.add("M27 20C31 12 38 9 46 8", "none", light, 2.4)

    def hat_baseball(self):
        fill, edge, light = self.dyed
        self.dome()
        self.add("M35 5.5C31 14 30 22 30 29M65 5.5C69 14 70 22 70 29", "none", edge, 1.2)
        self.add(ellipse(50, 17, 6.5), "#ffffff", edge, 1.4)
        self.add("M18 31C32 24 68 24 82 31C90 36 93 42 89 45C72 36 28 36 11 45C7 42 10 36 18 31Z", fill, edge, 2)
        self.add("M22 34C36 29 60 28.5 72 31", "none", light, 1.8)

    def hat_beanie(self):
        fill, edge, light = self.dyed
        self.dome()
        self.add("M15 27Q50 17 85 27Q87 33 85 39Q50 29 15 39Q13 33 15 27Z", light, edge, 2)
        self.add("M24 25L24 35M33 23L33 33M42 22L42 32M50 22L50 32M58 22L58 32M67 23L67 33M76 25L76 35", "none", edge, 1.2)

    def hat_bobble(self):
        self.hat_beanie()
        self.add(ellipse(50, 6, 9, 6.5), "#ffffff", self.dyed[1], 1.6)

    def hat_tophat(self):
        fill, edge, light = self.dyed
        self.add("M27 31L23 2L77 2L73 31Z", fill, edge, 2)
        self.add("M30 5L32 19", "none", light, 2.4)
        self.add("M25.8 22L74.2 22L73 31L27 31Z", "#b3282d", edge, 1.4)
        self.add("M8 33C22 27 78 27 92 33C88 41 68 38.5 50 38.5C32 38.5 12 41 8 33Z", fill, edge, 2)

    def hat_bowler(self):
        fill, edge, light = self.dyed
        self.add("M23 31C20 10 34 3 50 3C66 3 80 10 77 31Z", fill, edge, 2)
        self.add("M31 15C35 9 41 7 47 7", "none", light, 2.4)
        self.add("M23.5 24Q50 30 76.5 24L77 32L23 32Z", light, edge, 1.2)
        self.add("M10 28C16 34 32 31 50 31C68 31 84 34 90 28C92 38 74 40 50 40C26 40 8 38 10 28Z", fill, edge, 2)

    def hat_cowboy(self):
        fill, edge, light = self.dyed
        self.add("M26 31C24 14 29 3 39 3C45 3 47 8 50 8C53 8 55 3 61 3C71 3 76 14 74 31Z", fill, edge, 2)
        self.add("M34 10C32 15 31 19 31 23", "none", light, 2.4)
        self.add("M25.5 24Q50 30 74.5 24L74.5 32L25.5 32Z", edge)
        self.add("M1 20C6 33 26 30 50 30C74 30 94 33 99 20C102 37 78 42 50 42C22 42 -2 37 1 20Z", fill, edge, 2)

    def hat_sun(self):
        fill, edge, light = self.dyed
        self.add("M25 32C24 10 36 3 50 3C64 3 76 10 75 32Z", fill, edge, 2)
        self.add("M25 32Q50 26 75 32L75.4 24Q50 18 24.6 24Z", "#2c5fb8", edge, 1)
        self.add("M1 38C16 26 84 26 99 38C88 47 68 41 50 41C32 41 12 47 1 38Z", fill, edge, 2)
        self.add("M12 36C28 31 72 31 88 36", "none", light, 1.6)

    def hat_crown(self):
        self.add("M21 35L15 8L33 21L41 3L50 18L59 3L67 21L85 8L79 35Q50 27 21 35Z", "#f2c230", "#7a5a00", 2)
        self.add("M21.5 30Q50 22 78.5 30", "none", "#7a5a00", 1.4)
        for x, y, color in ((15, 8, "#e0322b"), (41, 4, "#3d7fe0"), (59, 4, "#3d7fe0"), (85, 8, "#e0322b")):
            self.add(ellipse(x, y, 3), color, "#7a5a00", 1.2)
        self.add("M50 21L54 25.5L50 30L46 25.5Z", "#e0322b", "#7a5a00", 1.2)

    def hat_tiara(self):
        self.add("M24 33L26 20L36 25L42 12L50 20L58 12L64 25L74 20L76 33Q50 21 24 33Z", "#dfe6f0", "#66707f", 1.8)
        self.add("M50 16L54.5 21.5L50 27L45.5 21.5Z", "#ef6aa5", "#8a2453", 1.3)
        self.both(ellipse(35, 27.6, 1.8), "#66cfcc", "#0b4a49", width=.8)

    def hat_chef(self):
        self.add("M26 28C4 24 8 2 27 6C32 -4 45 -3 50 3C55 -3 68 -4 73 6C92 2 96 24 74 28Z", "#ffffff", "#80848c", 2)
        self.add("M25 22L75 22L77 37Q50 30 23 37Z", "#ffffff", "#80848c", 2)
        self.add("M37 9L39 18M62 9L61 18M50 8L50 18", "none", "#c4c8ce", 1.8)

    def hat_wizard(self):
        fill, edge, light = self.dyed
        self.add("M22 34C33 24 43 13 52 1C58 13 67 24 78 34Z", fill, edge, 2)
        self.add("M4 38C18 28 82 28 96 38C84 46 66 41 50 41C34 41 16 46 4 38Z", fill, edge, 2)
        for x, y, r in ((50, 12, 4.5), (41, 24, 4), (59, 25, 4.5)):
            self.add(star(x, y, r), "#f3c93f", "#7a5a00", .7)
        self.add("M14 37C30 32 60 32 78 34.5", "none", light, 1.6)

    def hat_witch(self):
        fill, edge, light = self.dyed
        self.add("M24 32C33 22 38 11 42 2C52 -1 62 1 72 9C66 9 62 9 60 11C64 20 69 26 76 32Z", fill, edge, 2)
        self.add("M27.5 28Q50 34 72.5 28L76 33L24 33Z", "#7a48b8", edge, 1)
        self.add("M44 26.5L56 26.5L56 35L44 35Z", "none", "#f3c93f", 2.4)
        self.add("M2 38C16 29 84 29 98 38C86 46 66 41 50 41C34 41 14 46 2 38Z", fill, edge, 2)
        self.add("M12 37C28 33 60 33 76 34.5", "none", light, 1.6)

    def hat_pirate(self):
        self.add("M3 38C6 16 28 2 50 2C72 2 94 16 97 38C82 29 66 37 50 37C34 37 18 29 3 38Z", "#25262e", "#0b0b10", 2)
        self.add("M7 33C20 26 35 32.5 50 32.5C65 32.5 80 26 93 33", "none", "#f2c230", 2.2)
        self.add("M38 14L62 27M62 14L38 27", "none", "#f4f1ea", 2.8)
        self.add("M50 8C57 8 60 13 59 18C58.4 20.6 56 21.4 55.6 22L55.4 25.6L44.6 25.6L44.4 22C44 21.4 41.6 20.6 41 18C40 13 43 8 50 8Z", "#f4f1ea", "#0b0b10", 1.2)
        self.both(ellipse(46.2, 16.6, 2.2), "#0b0b10")

    def hat_bandana(self):
        fill, edge, light = self.dyed
        self.add("M84 30C94 28 99 34 97 42C92 40 88 40 84 36ZM84 34C90 40 92 48 88 54C84 48 81 42 82 34Z", fill, edge, 1.6)
        self.add("M17 38C12 12 32 4 50 4C68 4 88 12 83 38Q50 24 17 38Z", fill, edge, 2)
        for x, y in ((28, 25), (36, 14), (43, 24), (50, 11), (57, 24), (64, 14), (72, 25)):
            self.add(ellipse(x, y, 1.9), light)

    def hat_viking(self):
        self.both("M20 32C6 30 -2 18 3 2C8 12 15 15 24 17Z", "#f4ecd8", "#8b7a52", width=1.8)
        self.add("M18 36C14 12 32 4 50 4C68 4 86 12 82 36Q50 28 18 36Z", "#a9b1bb", "#4a5460", 2)
        self.add("M45 5L55 5L56 30L44 30Z", "#d9b36a", "#6b4a12", 1.4)
        self.add("M17 30Q50 21 83 30L83 38Q50 29 17 38Z", "#d9b36a", "#6b4a12", 1.6)
        for x, y in ((25, 33), (37, 30.5), (50, 29.6), (63, 30.5), (75, 33)):
            self.add(ellipse(x, y, 1.6), "#6b4a12")

    def behind_hat_astronaut(self):
        self.add(ellipse(50, 55, 48, 52), "#26344f", "#80848c", 2)

    def hat_astronaut(self):
        self.both("M4 46C-1 48 -1 64 4 66L9 66L9 46Z", "#ee8130", "#7d3a08", width=1.6)
        for color, width in (("#80848c", 10), ("#fafafa", 7)):
            self.add(ellipse(50, 56, 44, 51), "none", color, width)
        self.add("M20 26C25 17 32 12 40 10", "none", "#dfe9f8", 3.4)

    def hat_knight(self):
        self.add("M46 9C44 -2 62 -6 78 2C90 8 92 20 88 28C84 18 74 12 54 10Z", "#d3382f", "#6f130e", 1.8)
        self.add("M12 64C6 26 26 7 50 7C74 7 94 26 88 64L86 90L72 102L75 62C75 46 68 41 50 41C32 41 25 46 25 62L28 102L14 90Z", "#a9b1bb", "#4a5460", 2)
        self.add("M17 46C28 34 40 32 50 32C60 32 72 34 83 46", "none", "#4a5460", 1.6)
        self.add("M46 8L54 8L53.4 32L46.6 32Z", "#e2e7ec", "#4a5460", 1.2)
        for x, y in ((19, 58), (19, 72), (21, 86)):
            self.both(ellipse(x, y, 1.6), "#4a5460")

    def hat_firefighter(self):
        self.dome()
        self.add("M50 4L50 14M36 6C33 14 31 21 31 28M64 6C67 14 69 21 69 28", "none", self.dyed[1], 1.6)
        self.add("M3 40C14 27 86 27 97 40C86 47 68 40 50 40C32 40 14 47 3 40Z", self.dyed[0], self.dyed[1], 2)
        self.add("M39 10L61 10L61 23C61 29 55 32 50 34C45 32 39 29 39 23Z", "#f3c93f", "#7a5a00", 1.6)
        self.add("M50 14C54 19 56 21 55 25C54 28.6 46 28.6 45 25C44.6 22 47.6 21 50 14Z", "#d3382f")

    def hat_hardhat(self):
        fill, edge, light = self.dyed
        self.dome()
        self.add("M43 4C47 2.4 53 2.4 57 4L58 28L42 28Z", light, edge, 1.6)
        self.add("M9 36Q50 19 91 36L89 42Q50 28 11 42Z", fill, edge, 2)

    def hat_sailor(self):
        self.add("M22 30C22 12 34 4 50 4C66 4 78 12 78 30Z", "#fafafa", "#80848c", 1.8)
        self.add("M17 34L12 18Q50 6 88 18L83 34Q50 24 17 34Z", "#fafafa", "#80848c", 2)
        self.add("M15 27Q50 15 85 27", "none", "#2c5fb8", 2.4)

    def hat_party(self):
        self.add("M31 28L50 3L69 28Q50 34 31 28Z", "#3d8fe0", "#164a80", 2)
        self.add("M42 14L60 17L63 21L37.6 20.4ZM34 25L67 26L69 28L31.6 28Z", "#f3c93f")
        self.add(ellipse(50, 5, 5.5, 4.6), "#ef6aa5", "#8a2453", 1.4)

    def hat_graduate(self):
        self.add("M23 22L22 38Q50 28 78 38L77 22Z", "#25262e", "#0b0b10", 2)
        self.add("M50 3L99 17L50 31L1 17Z", "#363843", "#0b0b10", 2)
        self.add("M50 17L88 21L88 40", "none", "#f2c230", 2)
        self.add("M85 39L91 39L93 51L83 51Z", "#f2c230", "#7a5a00", 1.2)

    def hat_santa(self):
        self.add("M17 34C14 10 38 -1 62 4C84 9 96 26 93 46L85 45C84 36 81 32 78 30Z", "#d3382f", "#6f130e", 2)
        self.add("M62 10C74 14 84 24 86 36", "none", "#6f130e", 1.4)
        self.add("M13 34C12 26 18 25 22 26C38 19 62 19 78 26C84 25 88 28 87 34C86 40 80 40 76 38C60 31 40 31 24 38C18 40 14 40 13 34Z", "#ffffff", "#80848c", 1.8)
        self.add(ellipse(90, 50, 7.5), "#ffffff", "#80848c", 1.8)

    def hat_jester(self):
        self.add("M50 34C48 20 34 6 14 8C4 10 2 20 5 28C12 22 18 26 19 36Z", "#7a48b8", "#3c1c66", 2)
        self.add("M50 34C52 20 66 6 86 8C96 10 98 20 95 28C88 22 82 26 81 36Z", "#2f9a4c", "#0f4a20", 2)
        self.add("M32 32C34 18 42 10 50 3C58 10 66 18 68 32Z", "#f3c93f", "#7a5a00", 2)
        self.add("M18 32Q50 22 82 32L82 39Q50 29 18 39Z", "#d3382f", "#6f130e", 1.6)
        for x, y in ((5, 31), (50, 5), (95, 31)):
            self.add(ellipse(x, y, 4.4), "#f2c230", "#7a5a00", 1.4)

    def hat_propeller(self):
        self.add("M17 36C14 14 32 7 50 7C68 7 86 14 83 36Q50 27 17 36Z", "#d3382f", "#4a2c18", 2)
        self.add("M36 29.5C34 19 40 10 50 7C60 10 66 19 64 29.5Q50 27 36 29.5Z", "#f3c93f", "#4a2c18", 1.4)
        self.add("M23 33C20 21 27 11 40 8C33 14 29 22 30 30.6Z", "#3d8fe0", "#4a2c18", 1.2)
        self.add("M50 5C40 -1 30 0 26 5C32 9 42 8 50 5C60 -1 70 0 74 5C68 9 58 8 50 5Z", "#4fae4a", "#1f5a1d", 1.6)
        self.add(ellipse(50, 5, 2.4), "#f3c93f", "#4a2c18", 1.2)

    def hat_fur(self):
        self.add("M20 32C16 10 34 3 50 3C66 3 84 10 80 32Z", "#6b4a2e", "#2f1d10", 2)
        self.both("M9 34C5 48 8 66 17 74C25 72 26 60 24 48L26 34Z", "#8d6743", "#2f1d10", width=1.8)
        self.add("M8 36C6 24 14 20 20 21C38 13 62 13 80 21C86 20 94 24 92 36C88 43 82 41 78 39C60 33 40 33 22 39C18 41 12 43 8 36Z", "#8d6743", "#2f1d10", 2)
        self.add("M20 27L23 33M32 23L34 29M45 21L46 27M57 21L56 27M69 23L67 29M81 27L78 33M14 48L18 52M15 60L19 62M86 48L82 52M85 60L81 62", "none", "#b8926a", 1.8)

    def hat_turban(self):
        fill, edge, light = self.dyed
        self.add("M14 44C2 20 24 0 50 1C76 0 98 20 86 44C78 34 66 30 50 23C34 30 22 34 14 44Z", fill, edge, 2)
        self.add("M50 23C42 14 28 14 14 26M50 23C38 21 24 26 13 36M50 23C58 14 72 14 86 26M50 23C62 21 76 26 87 36M50 23C48 14 40 6 30 6M50 23C52 14 60 6 70 6", "none", edge, 1.4)
        self.add("M22 18C28 11 36 8 44 7", "none", light, 2.2)

    def behind_hat_hijab(self):
        fill, edge, _ = self.dyed
        self.add("M50 3C82 3 94 30 91 60C90 82 92 98 97 112L3 112C8 98 10 82 9 60C6 30 18 3 50 3Z", fill, edge, 2)

    def hat_hijab(self):
        fill, edge, light = self.dyed
        self.add("M50 5C80 5 92 30 89 60C88 82 76 104 62 112L34 112C22 104 12 82 11 60C8 30 20 5 50 5ZM50 27C34 27 25 38 24 54C24 76 36 95 50 95C64 95 76 76 76 54C75 38 66 27 50 27Z", fill, edge, 1.8)
        self.add("M24 26C32 16 42 12 52 12M20 80C28 96 44 104 66 101M70 88C64 98 52 104 40 108", "none", light, 2)

    def hat_headband(self):
        fill, edge, light = self.dyed
        self.add("M17.5 39Q50 26 82.5 39L82 29Q50 16 18 29Z", fill, edge, 1.8)
        self.add("M18 34Q50 21 82 34", "none", light, 2)

    def hat_hairband(self):
        """Thin, with a bow on it."""
        fill, edge, _ = self.dyed
        self.add("M15 38C20 14 36 9 50 9C64 9 80 14 85 38", "none", edge, 6)
        self.add("M15 38C20 14 36 9 50 9C64 9 80 14 85 38", "none", fill, 3.4)
        self.add("M70 15L55 5L56 23ZM70 15L88 7L85 26Z", fill, edge, 1.6)
        self.add(ellipse(70.5, 15, 3.8), fill, edge, 1.4)

    def hat_headphones(self):
        fill, edge, light = self.dyed
        for color, width in ((edge, 7), (fill, 4)):
            self.add("M12 54C6 -13 94 -13 88 54", "none", color, width)
        self.both("M17 47C6 46 4 54 4 62C4 71 7 78 17 77Z", fill, edge, width=1.8)
        self.both("M17 45L23 47L23 77L17 79Z", light, edge, width=1.6)

    def hat_flower(self):
        """One behind an ear."""
        for dx, dy in ((0, -7), (6.7, -2.2), (4.1, 5.7), (-4.1, 5.7), (-6.7, -2.2)):
            self.add(ellipse(80 + dx, 38 + dy, 5), self.dyed[0], self.dyed[1], 1.2)
        self.add(ellipse(80, 38, 3.8), "#f7b500", "#7a5a00", 1)

    def hat_flowercrown(self):
        self.add("M17 34C28 20 72 20 83 34", "none", "#2f7437", 4)
        for x, y, color in ((19, 32, "#ef6aa5"), (31, 25, "#ffffff"), (44, 21.5, "#7a5acd"), (57, 21.5, "#ef6aa5"), (70, 25, "#ffffff"), (81, 32, "#7a5acd")):
            for dx, dy in ((0, -4.6), (4.4, -1.4), (2.7, 3.7), (-2.7, 3.7), (-4.4, -1.4)):
                self.add(ellipse(x + dx, y + dy, 3.2), color, "#5a2340", .8)
            self.add(ellipse(x, y, 2.5), "#f7b500")

    def hat_cat(self):
        self.both("M20 34L13 3L42 17Z", self.hair[0], self.hair[1], width=2)
        self.both("M23 25L19 11L33 17.5Z", "#f3a6b8")

    def hat_horns(self):
        self.both("M25 27C15 21 12 10 17 1C22 10 30 13 38 17Z", "#4a1410", "#1c0503", width=1.8)

    def hat_ninja(self):
        self.add("M50 5C78 5 90 28 88 56C87 84 70 108 50 108C30 108 13 84 12 56C10 28 22 5 50 5ZM22 45C18 52 19 60 23 65C36 70 64 70 77 65C81 60 82 52 78 45C64 38 36 38 22 45Z", "#25262e", "#0b0b10", 2)
        self.add("M30 86C40 94 60 94 70 86M28 78C40 85 60 85 72 78", "none", "#4b4d59", 1.8)
        self.add("M14 36Q50 20 86 36L85 27Q50 11 15 27Z", "#d3382f", "#6f130e", 1.6)

    def hat_antenna(self):
        self.add("M50 20L50 9", "none", "#4a5460", 3)
        self.add(ellipse(50, 7, 4.6), "#e0322b", "#6f130e", 1.6)
        self.both("M20 48L12 48L12 66L20 66Z", "#7a8591", "#3a424c", width=1.8)

    def hat_feelers(self):
        self.both("M38 14C34 8 30 5 24 5", "none", self.skin.edge, width=3)
        self.both(ellipse(22, 6, 4.4), self.skin.fill, self.skin.edge, width=1.6)

    def hat_bandages(self):
        for d in ("M33 24Q52 30 68 26", "M27 32Q50 40 75 33", "M23 42Q36 46 48 41", "M52 42Q66 47 78 43", "M22 64Q34 62 44 66", "M56 66Q68 60 78 64", "M23 74Q50 82 76 72", "M30 88Q52 94 70 86", "M44 30L62 20", "M30 80L40 71"):
            self.add(d, "none", self.skin.edge, 1.6)

    def svg(self):
        lines = [f'    <symbol id="FACE_{self.name.upper()}" viewBox="0 0 100 110">']
        for d, fill, stroke, width in self.paths:
            edge = f' stroke="{stroke}" stroke-width="{n(width)}"' if stroke else ' stroke="none" stroke-width="0"'
            lines.append(f'        <path d="{d}" fill="{fill}"{edge}/>')
        return "\n".join(lines + ["    </symbol>"])


HEADS = [
    Head("Alex", "black", style="parted", mustache="thin", mouth="big"),
    Head("Alfred", "red", style="locks", mustache="droopy", eyes="blue", jaw="long"),
    Head("Anita", "blonde", style="pigtails", eyes="blue", rosy=True, lashes=True, brow="thin", mouth="grin", jaw="round"),
    Head("Anne", "black", style="afro", nose="big", earrings=True, lashes=True, brow="thin", mouth="lips"),
    Head("Bernard", "brown", style="hatted", hat="brown", nose="big", mouth="frown", brow="sad"),
    Head("Bill", "red", style="bald", beard="chin", rosy=True, jaw="round"),
    Head("Charles", "blonde", style="combed", mustache="bushy", mouth="big"),
    Head("Claire", "red", style="bob", hat="flowers", glasses="round", lashes=True, brow="thin"),
    Head("David", "blonde", style="parted", beard="full"),
    Head("Eric", "blonde", style="hatted", hat="cap", jaw="square"),
    Head("Frans", "red", style="spiky", brow="thick"),
    Head("George", "white", style="hatted", hat="fedora", mouth="frown", jaw="long"),
    Head("Herman", "red", style="bald", nose="big", brow="thick", mouth="frown"),
    Head("Joe", "blonde", style="curly", glasses="round", mouth="grin"),
    Head("Maria", "brown", style="long", hat="beret", earrings=True, lashes=True, brow="thin", mouth="lips"),
    Head("Max", "brown", style="curly", mustache="bushy", nose="big", mouth="big", jaw="round"),
    Head("Paul", "white", style="parted", glasses="round", brow="thick", mouth="frown"),
    Head("Peter", "white", style="combed", nose="big", eyes="blue", mouth="big", jaw="long"),
    Head("Philip", "black", style="curly", beard="full", rosy=True),
    Head("Richard", "brown", style="bald", beard="full", mustache="bushy", jaw="long"),
    Head("Robert", "brown", style="parted", nose="big", eyes="blue", rosy=True, mouth="frown", brow="sad", jaw="long"),
    Head("Sam", "white", style="bald", glasses="round", jaw="round"),
    Head("Susan", "white", style="waves", rosy=True, lashes=True, brow="thin", mouth="lips"),
    Head("Tom", "black", style="bald", glasses="round", eyes="blue", jaw="long"),
]

WOMAN = dict(lashes=True, brow="thin")

# In the order of their names, as they stand on a tray
MORE = [
    Head("Abby", "red", style="braids", marks="freckles", eyes="green", mouth="gap", skin="fair", **WOMAN),
    Head("Aisha", "black", style="none", hat="hijab", dye="teal", skin="brown", **WOMAN),
    Head("Amara", "black", style="afro", skin="dark", nose="wide", mouth="lips", earrings="hoops", **WOMAN),
    Head("Amir", "black", style="parted", skin="tan", beard="goatee", mustache="thin", brow="thick"),
    Head("Angus", "red", style="hatted", hat="beret", beard="long", mustache="bushy", eyes="blue", skin="fair", jaw="round", rosy=True),
    Head("Archie", "blonde", style="spiky", marks="freckles", mouth="buck", jaw="round"),
    Head("Arjun", "black", style="none", hat="turban", dye="orange", skin="brown", beard="full", mustache="handlebar", brow="thick"),
    Head("Barry", "brown", style="mullet", mustache="droopy", glasses="shades", jaw="square"),
    Head("Basil", "gray", style="hatted", hat="bowler", dye="black", glasses="monocle", mustache="thin", mouth="flat", jaw="long"),
    Head("Bella", "brown", style="ringlets", glasses="shades", mouth="lips", skin="tan", brow="thin"),
    Head("Boris", "gray", style="none", hat="fur", mustache="walrus", nose="big", brow="thick", rosy=True),
    Head("Brenda", "red", style="shortbangs", glasses="square", mouth="smirk", **WOMAN),
    Head("Bruno", "black", style="none", mustache="handlebar", brow="one", nose="big", mouth="flat", jaw="round"),
    Head("Carlos", "black", style="pompadour", skin="tan", beard="sides", mouth="smirk"),
    Head("Carmen", "black", style="bun", hat="flower", skin="tan", mouth="lips", earrings="hoops", **WOMAN),
    Head("Chester", "gray", style="bald", beard="long", mustache="walrus", glasses="half", skin="fair"),
    Head("Chloe", "pink", style="bob", hat="beanie", dye="purple", marks="ring", mouth="tongue", **WOMAN),
    Head("Clyde", "brown", style="hatted", hat="cowboy", dye="brown", marks="stubble", mouth="smirk", jaw="square", skin="tan", eyes="sleepy"),
    Head("Coco", "green", style="ringlets", skin="chalk", nose="clown", mouth="clown", marks="diamonds", neck="ruff", brow="none", eyes="blue"),
    Head("Cora", "white", style="bun", glasses="half", marks="wrinkles", neck="pearls", rosy=True, skin="fair", **WOMAN),
    Head("Daisy", "blonde", style="waves", hat="flowercrown", rosy=True, eyes="green", **WOMAN),
    Head("Damien", "black", style="slick", hat="horns", skin="red", beard="goatee", mustache="thin", brow="angry", mouth="fangs", eyes="green", ears="pointed"),
    Head("Dexter", "brown", style="flattop", glasses="square", mouth="buck", neck="bowtie", dye="blue", marks="freckles"),
    Head("Diana", "black", style="long", hat="tiara", marks="hero", dye="blue", mouth="lips", eyes="blue", **WOMAN),
    Head("Diego", "black", style="curly", hat="headband", dye="green", skin="tan", mustache="thin", mouth="grin"),
    Head("Duncan", "brown", style="none", hat="knight", mustache="bushy", eyes="blue"),
    Head("Earl", "gray", style="hatted", hat="baseball", dye="green", beard="full", mustache="bushy", skin="fair", nose="big"),
    Head("Edna", "white", style="curly", glasses="cat", marks="wrinkles", mouth="lips", earrings="pearls", **WOMAN),
    Head("Elvis", "black", style="pompadour", glasses="shades", beard="sides", neck="scarf", mouth="smirk", jaw="long"),
    Head("Ernie", "blonde", style="none", mouth="open", jaw="round", rosy=True, eyes="shut", skin="fair"),
    Head("Farah", "black", style="none", hat="hijab", dye="pink", glasses="round", skin="tan", mouth="lips", **WOMAN),
    Head("Felix", "blonde", style="slick", neck="bowtie", dye="green", mustache="thin", eyes="blue", jaw="long"),
    Head("Finn", "red", style="curly", hat="headphones", dye="blue", marks="freckles", mouth="grin", skin="fair"),
    Head("Fiona", "red", style="ringlets", nose="big", mouth="lips", earrings="hoops", **WOMAN),
    Head("Flora", "brown", style="flowing", hat="sun", dye="straw", rosy=True, mouth="open", **WOMAN),
    Head("Floyd", "pink", style="mohawk", marks="ring", brow="angry", mouth="frown", jaw="square"),
    Head("Franco", "black", style="hatted", hat="chef", mustache="handlebar", neck="scarf", rosy=True, jaw="round"),
    Head("Gina", "black", style="flowing", hat="bobble", dye="red", skin="tan", mouth="grin", **WOMAN),
    Head("Grace", "black", style="dreads", skin="dark", nose="wide", mouth="grin", neck="scarf", dye="yellow", **WOMAN),
    Head("Gus", "brown", style="hatted", hat="hardhat", dye="yellow", mustache="walrus", brow="thick", jaw="square"),
    Head("Hana", "black", style="bangs", rosy=True, jaw="round", **WOMAN),
    Head("Hazel", "black", style="flowing", hat="witch", dye="black", skin="green", nose="pointy", marks="wart", mouth="smirk", brow="angry", lashes=True),
    Head("Hugo", "gray", style="combed", glasses="square", mustache="bushy", marks="wrinkles", mouth="frown", jaw="square"),
    Head("Igor", "black", style="flattop", skin="green", marks="stitches", mouth="stitched", brow="one", jaw="square", eyes="sleepy"),
    Head("Ingrid", "blonde", style="braids", hat="viking", eyes="blue", mouth="open", **WOMAN),
    Head("Iris", "purple", style="buns", glasses="hearts", mouth="grin", rosy=True, **WOMAN),
    Head("Ivan", "brown", style="hatted", hat="sailor", beard="strap", eyes="blue", mouth="grin", jaw="square"),
    Head("Jack", "brown", style="locks", hat="pirate", glasses="patch", beard="goatee", mustache="handlebar", skin="tan", mouth="smirk"),
    Head("Jade", "green", style="mohawk", earrings="hoops", marks="ring", mouth="lips", lipstick="black", eyes="green", **WOMAN),
    Head("Jamal", "black", style="flattop", skin="dark", nose="wide", beard="goatee", mouth="grin"),
    Head("Janet", "gray", style="pixie", glasses="cat", rims="#1f9c9a", mouth="flat", marks="wrinkles", **WOMAN),
    Head("Jenny", "brown", style="flowing", hat="baseball", dye="blue", mouth="tongue", marks="freckles", **WOMAN),
    Head("Jinx", "red", style="none", hat="jester", skin="fair", mouth="grin", marks="heart", rosy=True),
    Head("Kate", "red", style="bob", hat="firefighter", skin="fair", marks="freckles", mouth="grin", **WOMAN),
    Head("Kent", "black", style="parted", marks="hero", eyes="blue", jaw="square", mouth="grin"),
    Head("Kevin", "brown", style="hatted", hat="propeller", marks="freckles", mouth="tongue", jaw="round"),
    Head("Kira", "black", style="emo", mouth="lips", lipstick="black", marks="ring", skin="fair", eyes="green", **WOMAN),
    Head("Kitty", "black", style="shortbangs", hat="cat", marks="whiskers", nose="none", eyes="green", **WOMAN),
    Head("Kofi", "black", style="buzz", skin="dark", nose="wide", glasses="round", rims="#f2c230", mouth="open"),
    Head("Layla", "black", style="waves", skin="brown", marks="mole", mouth="lips", earrings="hoops", **WOMAN),
    Head("Lena", "black", style="none", skin="dark", mouth="lips", earrings="hoops", nose="wide", neck="pearls", **WOMAN),
    Head("Leo", "blonde", style="locks", marks="stubble", skin="tan", eyes="blue", mouth="grin", hat="headband", dye="orange"),
    Head("Lily", "black", style="pigtails", skin="tan", mouth="gap", glasses="round", rims="#c2261d", jaw="round", **WOMAN),
    Head("Lola", "red", style="waves", hat="bandana", dye="red", mouth="lips", marks="mole", eyes="wink", **WOMAN),
    Head("Louis", "brown", style="locks", hat="crown", beard="full", mustache="handlebar", rosy=True),
    Head("Lucy", "brown", style="curly", hat="headphones", dye="pink", mouth="open", skin="brown", **WOMAN),
    Head("Mabel", "white", style="braids", glasses="round", marks="wrinkles", skin="brown", **WOMAN),
    Head("Marcus", "black", style="none", skin="dark", nose="wide", beard="full", mustache="bushy", brow="thick"),
    Head("Maya", "black", style="braids", hat="cowboy", dye="straw", skin="brown", mouth="grin", **WOMAN),
    Head("Mei", "black", style="shortbangs", glasses="round", mouth="oh", rosy=True, **WOMAN),
    Head("Merlin", "white", style="locks", hat="wizard", dye="purple", beard="long", mustache="droopy", nose="big", brow="thick", eyes="blue"),
    Head("Milo", "brown", style="hatted", hat="beanie", dye="orange", glasses="square", marks="stubble"),
    Head("Mona", "brown", style="long", brow="none", eyes="sleepy", mouth="smirk"),
    Head("Nadia", "brown", style="cap", hat="astronaut", skin="tan", **WOMAN),
    Head("Nick", "white", style="hatted", hat="santa", beard="long", mustache="bushy", glasses="half", rosy=True, jaw="round"),
    Head("Nora", "red", style="ponytail", hat="hardhat", dye="white", mouth="smirk", eyes="blue", **WOMAN),
    Head("Olive", "brown", style="buns", marks="freckles", mouth="tongue", eyes="wink", skin="tan", **WOMAN),
    Head("Oscar", "gray", style="curly", beard="goatee", mustache="handlebar", glasses="round", skin="brown", mouth="frown"),
    Head("Pearl", "white", style="waves", hat="crown", neck="pearls", earrings="pearls", mouth="lips", marks="wrinkles", **WOMAN),
    Head("Penny", "red", style="pigtails", glasses="square", mouth="buck", eyes="blue", skin="fair", **WOMAN),
    Head("Raj", "black", style="combed", skin="brown", mustache="bushy", glasses="square"),
    Head("Rocky", "brown", style="buzz", marks="plaster", brow="angry", mouth="flat", nose="wide", jaw="square"),
    Head("Rosa", "black", style="ponytail", hat="flower", dye="pink", skin="brown", mouth="grin", rosy=True, **WOMAN),
    Head("Ruby", "red", style="emo", mouth="lips", marks="mole", neck="pearls", **WOMAN),
    Head("Rusty", "gray", style="none", hat="antenna", skin="steel", jaw="box", eyes="lamps", nose="none", brow="none", mouth="grille", marks="bolts"),
    Head("Shadow", "black", style="none", hat="ninja", brow="angry"),
    Head("Sofia", "brown", style="flowing", hat="graduate", glasses="round", mouth="grin", skin="tan", **WOMAN),
    Head("Stan", "blonde", style="hatted", hat="cap", glasses="shades", mustache="bushy", mouth="flat", jaw="square"),
    Head("Stella", "blonde", style="ponytail", glasses="shades", earrings="hoops", brow="thin"),
    Head("Tess", "blue", style="pixie", mouth="grin", marks="ring", earrings="pearls", skin="fair", **WOMAN),
    Head("Theo", "brown", style="bun", beard="full", mustache="bushy"),
    Head("Toby", "black", style="curly", hat="party", mouth="open", skin="brown", eyes="shut"),
    Head("Tut", "black", style="none", skin="linen", hat="bandages", brow="none", nose="slits", mouth="flat", eyes="red"),
    Head("Vera", "black", style="shortbangs", skin="chalk", mouth="fangs", neck="cape", eyes="red", **WOMAN),
    Head("Victor", "black", style="slick", skin="chalk", mouth="fangs", neck="cape", ears="pointed", brow="angry"),
    Head("Wanda", "blonde", style="afro", glasses="cat", rims="#7a48b8", mouth="lips", **WOMAN),
    Head("Winston", "white", style="hatted", hat="tophat", dye="black", mustache="walrus", glasses="monocle", rosy=True, neck="bowtie"),
    Head("Zack", "blue", style="spiky", mouth="smirk", glasses="round", skin="fair"),
    Head("Ziggy", "green", style="none", hat="feelers", skin="green", jaw="pointed", eyes="alien", nose="slits", brow="none"),
    Head("Zoe", "black", style="ringlets", skin="brown", mouth="open", hat="hairband", dye="yellow", **WOMAN),
]

if __name__ == "__main__":
    print("\n".join(head.draw().svg() for head in HEADS + MORE))
