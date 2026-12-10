#!/usr/bin/env python3
"""Draws the people of table/src/main/resources/board/portraits.svg, whose symbols this prints: python3 tools/faces.py"""
import re

SKIN, SKIN_EDGE, SKIN_SHADE, ROSY = "#f6c9a0", "#8a4f2d", "#e6a878", "#ee8f7c"
HAIR = {  # fill, edge, light
    "black": ("#2b2626", "#0e0c0c", "#57504f"),
    "brown": ("#70431f", "#3a2110", "#9a6535"),
    "red": ("#c2571b", "#6d2c0a", "#e88440"),
    "blonde": ("#f3c93f", "#9a7414", "#fbe48a"),
    "white": ("#f0ede6", "#8d867c", "#ffffff"),
}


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

    def draw(self):
        has = self.has
        style = has["style"]
        getattr(self, "behind_" + style, lambda: None)()
        self.add("M38 88L37 110L63 110L62 88Z", SKIN_SHADE, SKIN_EDGE)
        if not has.get("covers_ears"):
            self.both("M21 54C13 50 11 62 15 69C17 74 22 73 23 70Z", SKIN, SKIN_EDGE)
            self.both("M19 59C16 59 16 65 19 67", "none", SKIN_EDGE, width=1.2)
        face = {
            "oval": "M50 18C70 18 80 34 80 54C80 80 66 99 50 99C34 99 20 80 20 54C20 34 30 18 50 18Z",
            "long": "M50 16C68 16 78 32 78 54C78 82 66 104 50 104C34 104 22 82 22 54C22 32 32 16 50 16Z",
            "round": "M50 20C72 20 82 36 82 58C82 82 68 97 50 97C32 97 18 82 18 58C18 36 28 20 50 20Z",
            "square": "M50 18C70 18 80 32 80 52L79 74C78 90 68 100 50 100C32 100 22 90 21 74L20 52C20 32 30 18 50 18Z",
        }[has.get("jaw", "oval")]
        self.add(face, SKIN, SKIN_EDGE, 2)
        self.add("M77 58C77 80 64 95 51 97C64 90 70 76 71 58Z", SKIN_SHADE)
        if has.get("rosy"):
            self.both(ellipse(30, 71, 7, 5.5), ROSY)
        if has.get("beard"):
            self.beard(has["beard"])
        self.mouth(has.get("mouth", "smile"))
        if has.get("mustache"):
            self.mustache(has["mustache"])
        self.nose()
        self.eyes()
        getattr(self, "style_" + style)()
        if has.get("glasses"):
            self.glasses()
        if has.get("hat"):
            getattr(self, "hat_" + has["hat"])()
        if has.get("earrings"):
            self.both(ellipse(18, 79, 3.6), "#f2c230", "#7a5a00", width=1.2)
        return self

    # The face

    def eyes(self):
        color = "#2f86d8" if self.has.get("blue") else "#6b3d1a"
        self.both(ellipse(37.5, 54, 7, 5.6), "#ffffff", "#4a2c18", width=1.3)
        for x in (38.3, 61.7):
            self.add(ellipse(x, 54.3, 3.9), color)
            self.add(ellipse(x, 54.3, 1.9), "#16100c")
            self.add(ellipse(x + 1.3, 52.8, 1), "#ffffff")
        brow = self.has.get("brow", "plain")
        edge = {HAIR["white"][0]: "#c9c3b8", HAIR["blonde"][0]: "#b98a1c"}.get(self.hair[0], self.hair[0])
        d, width = {
            "plain": ("M30 45C34 41.5 40 41.5 44 44", 3),
            "thick": ("M28 45C33 40 40 40 45 44", 6),
            "sad": ("M29 47C33 43 39 41 44 41", 3.4),
            "thin": ("M30 44C34 40 40 40 44 43", 1.6),
        }[brow]
        self.both(d, "none", edge, width=width)
        if self.has.get("lashes"):
            self.both("M31 51L27 48M33 49.5L30.5 46", "none", "#2a1a10", width=1.5)

    def nose(self):
        if self.has.get("big_nose"):
            self.add("M45.5 55C42 63 33 69 34 76.5C35 82.5 43 82.5 50 84C57 82.5 65 82.5 66 76.5C67 69 58 63 54.5 55", "#efa682", SKIN_EDGE, 1.8)
            self.both("M41 79.5C42.5 77.5 45 77.5 46.5 79.5", "none", SKIN_EDGE, width=1.8)
            self.add(ellipse(46, 71, 3, 4), "#fbd9c0")
        else:
            self.add("M47.5 60C46 65 43.5 68 45 70.5C47 72.5 53 72.5 55 70.5C56 69 55 67.5 54 66.5", "none", SKIN_EDGE, 1.9)

    def mouth(self, kind):
        y = 89 if self.has.get("big_nose") else 84
        if kind == "smile":
            self.add(f"M40 {y - 2}C45 {y + 4} 55 {y + 4} 60 {y - 2}", "none", "#8c2f22", 2.4)
        elif kind == "grin":
            self.add(f"M37 {y - 3}C42 {y + 8} 58 {y + 8} 63 {y - 3}Q50 {y + 1} 37 {y - 3}Z", "#ffffff", "#8c2f22", 2)
        elif kind == "frown":
            self.add(f"M40 {y + 4}C45 {y - 2} 55 {y - 2} 60 {y + 4}", "none", "#8c2f22", 2.6)
        elif kind == "lips":
            self.add(f"M38 {y}C42 {y - 4} 47 {y - 5} 50 {y - 2}C53 {y - 5} 58 {y - 4} 62 {y}C58 {y + 7} 42 {y + 7} 38 {y}Z", "#d3382f", "#7d1712", 1.5)
            self.add(f"M39 {y}Q50 {y + 3} 61 {y}", "none", "#7d1712", 1.3)
        elif kind == "big":
            self.add(f"M34 {y}C40 {y - 6} 46 {y - 6} 50 {y - 3}C54 {y - 6} 60 {y - 6} 66 {y}C60 {y + 10} 40 {y + 10} 34 {y}Z", "#d9786a", "#8c2f22", 1.6)
            self.add(f"M35 {y}Q50 {y + 3} 65 {y}", "none", "#8c2f22", 1.6)

    def mustache(self, kind):
        d = {
            "bushy": "M50 74C43 72 33 75 28 85C35 84 42 85 50 80Z",
            "thin": "M50 76C44 74 37 76 33 80C39 80.5 45 80.5 50 79Z",
            "droopy": "M50 75C43 72 35 75 32 82C31 88 31 93 33 96C37 92 37 86 41 83C45 81 48 81 50 80Z",
        }[kind]
        self.both(d, self.hair[0], self.hair[1], width=1.4)

    def beard(self, kind):
        self.hairy({
            "full": "M19 56C18 86 32 108 50 108C68 108 82 86 81 56C78 67 74 72 69 73C58 69 42 69 31 73C26 72 22 67 19 56Z",
            "chin": "M21 60C20 84 34 108 50 108C66 108 80 84 79 60C76 76 70 79 66 80C60 92 40 92 34 80C30 79 24 76 21 60Z",
        }[kind])
        self.strands("M29 84C33 94 39 100 45 103", "M71 84C67 94 61 100 55 103", "M50 96L50 104")
        # The skin around the mouth
        if kind == "full":
            self.add("M37 82C41 76 59 76 63 82C61 91 39 91 37 82Z", SKIN, self.hair[1], 1.2)

    def glasses(self):
        color = "#202020"
        for x in (36.5, 63.5):
            self.add(ellipse(x, 54.5, 11, 10), "none", color, 2.8)
        self.add("M47.5 53Q50 50 52.5 53", "none", color, 2.8)
        self.both("M25.5 52L19 50", "none", color, width=2.6)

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
        self.add("M38 24C44 20 54 20 60 23", "none", "#fde6d0", 3)

    def behind_afro(self):
        for x, y in ((14, 62), (10, 48), (12, 33), (20, 20), (33, 11), (50, 8), (67, 11), (80, 20), (88, 33), (90, 48), (86, 62)):
            self.hairy(ellipse(x, y, 11))
        self.add("M14 60L18 22L50 8L82 22L86 60Z", self.hair[0])

    def style_afro(self):
        for x, y in ((26, 36), (33, 27), (43, 22), (57, 22), (67, 27), (74, 36)):
            self.hairy(ellipse(x, y, 8))
        self.add("M28 34L36 20L50 14L64 20L72 34L58 26L42 26Z", self.hair[0])
        self.strands("M14 32C16 28 21 28 22 32", "M30 13C33 9 38 11 38 15", "M62 13C65 9 70 11 70 15", "M80 33C82 28 87 30 87 34", "M9 50C11 46 15 47 16 50")

    def behind_long(self):
        self.hairy("M50 6C82 6 90 32 88 60C87 80 92 94 95 104C82 110 70 108 64 102L36 102C30 108 18 110 5 104C8 94 13 80 12 60C10 32 18 6 50 6Z")

    def style_long(self):
        self.hairy("M50 10C26 10 16 32 17 60C16 72 19 78 20 84C26 70 24 54 28 44C34 38 44 32 50 22C56 32 66 38 72 44C76 54 74 70 80 84C81 78 84 72 83 60C84 32 74 10 50 10Z")
        self.strands("M46 16C32 22 24 36 22 54", "M54 16C68 22 76 36 78 54", "M12 70C13 82 10 92 9 100", "M88 70C87 82 90 92 91 100")

    def behind_waves(self):
        self.hairy("M50 6C80 6 90 26 86 46C94 54 84 64 90 74C95 84 84 96 72 92L28 92C16 96 5 84 10 74C16 64 6 54 14 46C10 26 20 6 50 6Z")

    def style_waves(self):
        self.hairy("M19 62C12 34 26 8 50 8C74 8 88 34 81 62C78 52 76 44 70 38C58 40 44 36 38 28C34 38 24 46 19 62Z")
        self.strands("M36 16C48 10 60 12 70 22", "M42 22C52 28 62 30 72 32", "M12 60C16 66 12 72 14 80", "M88 60C84 66 88 72 86 80")

    def behind_pigtails(self):
        self.both("M20 40C6 38 0 54 4 70C6 82 2 90 6 98C14 96 22 84 22 70C24 58 22 48 20 40Z", self.hair[0], self.hair[1], width=1.8)
        self.strands("M10 52C8 64 10 76 8 90", "M90 52C92 64 90 76 92 90", "M16 54C14 66 16 72 14 82", "M84 54C86 66 84 72 86 82")

    def style_pigtails(self):
        self.hairy("M19 54C14 30 26 8 50 8C74 8 86 30 81 54C78 46 76 42 73 38C68 42 64 41 60 35C56 41 50 41 48 35C44 41 38 42 34 36C28 42 23 46 19 54Z")
        self.strands("M50 9L50 28", "M40 11C36 18 34 24 34 30", "M60 11C64 18 66 24 66 30")
        self.both("M17 42L6 34L6 50ZM17 42L26 36L26 50Z", "#3d8fd9", "#123f73", width=1.4)

    def behind_locks(self):
        self.hairy("M50 6C80 6 90 28 88 52C88 66 92 74 86 84C80 88 76 84 74 78L26 78C24 84 20 88 14 84C8 74 12 66 12 52C10 28 20 6 50 6Z")

    def style_locks(self):
        self.hairy("M50 9C28 9 14 30 16 60C22 56 22 48 26 42C36 40 46 34 50 24C54 34 64 40 74 42C78 48 78 56 84 60C86 30 72 9 50 9Z")
        self.strands("M46 14C34 20 26 30 22 44", "M54 14C66 20 74 30 78 44", "M14 62C16 70 13 76 15 80", "M86 62C84 70 87 76 85 80")

    def style_hatted(self):
        """What shows of it from under a hat."""
        self.both("M22 66C13 60 13 44 18 34L28 34C24 42 24 54 22 66Z", self.hair[0], self.hair[1], width=1.8)

    def behind_bob(self):
        self.hairy("M50 10C80 10 88 34 86 54C86 70 90 76 84 82C76 86 70 80 70 74L30 74C30 80 24 86 16 82C10 76 14 70 14 54C12 34 20 10 50 10Z")

    def style_bob(self):
        self.both("M28 34C22 44 26 60 20 76C13 74 14 60 14 52C14 44 18 36 28 30Z", self.hair[0], self.hair[1], width=1.8)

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

    def svg(self):
        lines = [f'    <symbol id="FACE_{self.name.upper()}" viewBox="0 0 100 110">']
        for d, fill, stroke, width in self.paths:
            edge = f' stroke="{stroke}" stroke-width="{n(width)}"' if stroke else ' stroke="none" stroke-width="0"'
            lines.append(f'        <path d="{d}" fill="{fill}"{edge}/>')
        return "\n".join(lines + ["    </symbol>"])


HEADS = [
    Head("Alex", "black", style="parted", mustache="thin", mouth="big"),
    Head("Alfred", "red", style="locks", mustache="droopy", blue=True, jaw="long", covers_ears=True),
    Head("Anita", "blonde", style="pigtails", blue=True, rosy=True, lashes=True, brow="thin", mouth="grin", jaw="round"),
    Head("Anne", "black", style="afro", big_nose=True, earrings=True, lashes=True, brow="thin", mouth="lips", covers_ears=True),
    Head("Bernard", "brown", style="hatted", hat="brown", big_nose=True, mouth="frown", brow="sad"),
    Head("Bill", "red", style="bald", beard="chin", rosy=True, jaw="round"),
    Head("Charles", "blonde", style="combed", mustache="bushy", mouth="big"),
    Head("Claire", "red", style="bob", hat="flowers", glasses=True, lashes=True, brow="thin", covers_ears=True),
    Head("David", "blonde", style="parted", beard="full"),
    Head("Eric", "blonde", style="hatted", hat="cap", jaw="square"),
    Head("Frans", "red", style="spiky", brow="thick"),
    Head("George", "white", style="hatted", hat="fedora", mouth="frown", jaw="long"),
    Head("Herman", "red", style="bald", big_nose=True, brow="thick", mouth="frown"),
    Head("Joe", "blonde", style="curly", glasses=True, mouth="grin"),
    Head("Maria", "brown", style="long", hat="beret", earrings=True, lashes=True, brow="thin", mouth="lips", covers_ears=True),
    Head("Max", "brown", style="curly", mustache="bushy", big_nose=True, mouth="big", jaw="round"),
    Head("Paul", "white", style="parted", glasses=True, brow="thick", mouth="frown"),
    Head("Peter", "white", style="combed", big_nose=True, blue=True, mouth="big", jaw="long"),
    Head("Philip", "black", style="curly", beard="full", rosy=True),
    Head("Richard", "brown", style="bald", beard="full", mustache="bushy", jaw="long"),
    Head("Robert", "brown", style="parted", big_nose=True, blue=True, rosy=True, mouth="frown", brow="sad", jaw="long"),
    Head("Sam", "white", style="bald", glasses=True, jaw="round"),
    Head("Susan", "white", style="waves", rosy=True, lashes=True, brow="thin", mouth="lips", covers_ears=True),
    Head("Tom", "black", style="bald", glasses=True, blue=True, jaw="long"),
]

if __name__ == "__main__":
    print("\n".join(head.draw().svg() for head in HEADS))
