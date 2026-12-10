#!/usr/bin/env python3
"""Draws everyone of table/src/main/resources/board/portraits.svg, whose symbols this prints: the people of faces.py, then the stars. python3 tools/stars.py"""
import math
import re

from faces import HAIR, HEADS, ROSY, SKIN, SKIN_EDGE, SKIN_SHADE, Head, ellipse, n

HAIR.update({
    "jet": ("#221d1f", "#080606", "#5a5256"),
    "honey": ("#c98d4e", "#6e4217", "#ecc08a"),
    "auburn": ("#8f3f1e", "#4a1c0a", "#c9703f"),
    "gray": ("#8e8b88", "#4b4947", "#c6c3bf"),
    "salted": ("#6b5444", "#352820", "#a08a78"),
})
LENS, LINE = "#fdeee0", "#8c2f22"
TONES = {  # what the colors of a face become
    "fair": {},
    "pale": {SKIN: "#f7dfcb", SKIN_SHADE: "#dfb99d"},
    "light": {SKIN: "#f4cfa6", SKIN_SHADE: "#dfab78", SKIN_EDGE: "#7f4c29"},
    "tan": {SKIN: "#ecbd8b", SKIN_SHADE: "#d49c64", SKIN_EDGE: "#7a4a26"},
    "bronze": {SKIN: "#c58d60", SKIN_SHADE: "#a87049", SKIN_EDGE: "#54301a", LENS: "#e6c4a6", LINE: "#6b211a", "#c8323a": "#9c3f3a"},
    "brown": {SKIN: "#a56c45", SKIN_SHADE: "#885433", SKIN_EDGE: "#432513", LINE: "#571813"},
    "deep": {SKIN: "#8f5b3a", SKIN_SHADE: "#74462b", SKIN_EDGE: "#37200f", LINE: "#4a120e"},
}
BUILDS = {  # the body, the neck, the face, and how much smaller the head is than one of faces.py, and where
    "man": ("M2 110C2 94 4 84 16 79C26 75 36 74 40 68L60 68C64 74 74 75 84 79C96 84 98 94 98 110Z",
            "M41 56L40 71Q50 84 60 71L59 56Z",
            "M50 16C70 16 79 32 79 52L78 72C77 90 66 101 50 101C34 101 23 90 22 72L21 52C21 32 30 16 50 16Z", (.62, 19, 3)),
    "woman": ("M11 110C11 96 12 87 21 82C30 78 38 76 41 70L59 70C62 76 70 78 79 82C88 87 89 96 89 110Z",
              "M43 60L42 71Q50 84 58 71L57 60Z",
              "M50 18C69 18 78 34 78 54C78 78 64 99 50 99C36 99 22 78 22 54C22 34 31 18 50 18Z", (.62, 19, 5)),
    "child": ("M20 110C20 100 21 93 29 89C35 86 40 84 43 77L57 77C60 84 65 86 71 89C79 93 80 100 80 110Z",
              "M44 64L43 78Q50 87 57 78L56 64Z",
              "M50 19C72 19 83 36 83 59C83 83 68 96 50 96C32 96 17 83 17 59C17 36 28 19 50 19Z", (.6, 20, 12)),
}
INK, WHITE, GRAY, FLAME, GOLD = "#111014", "#fbfaf6", "#85858c", "#e9672a", "#ffd23e"


def place(d, scale, dx, dy):
    """Scales and moves a path of absolute M, L, C, Q and Z."""
    text, is_x = "", True
    for part in re.findall(r"[MLCQZ]|-?\d*\.?\d+", d):
        if part.isalpha():
            text += part
            is_x = True
            continue
        text += ("" if text[-1].isalpha() else " ") + n(float(part) * scale + (dx if is_x else dy))
        is_x = not is_x
    return text


def star(x, y, r):
    points = [(r * (.4 if i % 2 else 1), i * math.pi / 5) for i in range(10)]
    return "M" + "L".join(f"{n(x + far * math.sin(a))} {n(y - far * math.cos(a))}" for far, a in points) + "Z"


class Star(Head):
    """Head and shoulders. What is a character's own is the method of its name, which draws, with a yield between: what is behind the head; the clothes; the hat; and what is in front of it all."""

    def __init__(self, name, hair, tone="fair", build="woman", head=None, **has):
        super().__init__(name, hair, **has)
        self.tone = TONES[tone]
        self.body, self.neck, self.face, usual = BUILDS[build]
        self.head, self.is_head = head or usual, True

    def add(self, d, fill="none", stroke=None, width=1.6):
        if self.is_head:
            d, width = place(d, *self.head), width * .78
        super().add(d, self.tone.get(fill, fill), self.tone.get(stroke, stroke), width)

    def draw(self):
        has = self.has
        steps = getattr(self, self.name.lower())()
        getattr(self, "behind_" + has["style"], lambda: None)()
        next(steps, None)
        self.is_head = False
        next(steps, None)
        self.is_head = True
        if not has.get("covers_ears"):
            self.both("M22 54C14 50 12 62 16 69C18 74 23 73 24 70Z", SKIN, SKIN_EDGE)
        self.add(self.face, SKIN, SKIN_EDGE, 2)
        self.add("M76 58C76 80 64 95 51 96C64 90 70 76 71 58Z", SKIN_SHADE)
        if has.get("rosy"):
            self.both(ellipse(31, 71, 6, 4.5), ROSY)
        self.mouth(has.get("mouth", "smile"))
        if has.get("mustache"):
            self.mustache(has["mustache"])
        self.nose()
        if has.get("glasses"):
            self.both(ellipse(36, 54.5, *has["glasses"][2:]), LENS)
        self.eyes()
        getattr(self, "style_" + has["style"])()
        next(steps, None)
        if has.get("glasses"):
            self.glasses()
        self.is_head = False
        next(steps, None)
        return self

    # The face

    def mouth(self, kind):
        if kind == "straight":
            self.add("M41 86Q50 83 59 86", "none", LINE, 2.6)
        elif kind == "laugh":
            self.add("M36 79Q50 82 64 79C64 97 36 97 36 79Z", "#6e1714", LINE, 2)
            self.add("M38 80.5Q50 83 62 80.5L61 85Q50 88 39 85Z", "#ffffff")
        elif kind == "oh":
            self.add(ellipse(50, 86, 6, 6.5), "#6e1714", LINE, 2)
        elif kind == "rouge":
            self.add("M40 84.5C44 81 48 80.5 50 82.5C52 80.5 56 81 60 84.5C56 90 44 90 40 84.5Z", "#c8323a", "#7d1712", 1.4)
            self.add("M41 84.5Q50 87 59 84.5", "none", "#7d1712", 1.2)
        elif kind == "fangs":
            self.add("M37 83C42 79 47 79 50 81C53 79 58 79 63 83C60 93 40 93 37 83Z", "#7c0f1c", "#3d060d", 1.6)
            self.both("M40 83L46 83L43 93Z", "#ffffff", "#3d060d", width=.8)
        else:
            super().mouth(kind)

    def mustache(self, kind):
        if kind == "trim":
            self.both("M50 75C44 72.5 36 75 32 82.5C39 81 45 82 50 79.5Z", *self.hair[:2], width=1.4)
        else:
            super().mustache(kind)

    def glasses(self):
        color, width, rx, ry = self.has["glasses"]
        self.both(ellipse(36, 54.5, rx, ry), "none", color, width=width)
        self.add("M46.5 53Q50 50 53.5 53", "none", color, width)
        self.both(f"M{n(36 - rx)} 52L20 50", "none", color, width=width)

    # Hair

    def style_drawn(self):
        """Back from the face."""
        self.hairy("M19 54C13 28 28 9 50 9C72 9 87 28 81 54C77 42 70 30 50 27C30 30 23 42 19 54Z")
        self.strands("M50 10L50 26", "M42 13C34 18 28 26 25 36", "M58 13C66 18 72 26 75 36")

    def style_short(self):
        self.hairy("M20 54C13 28 27 9 50 9C73 9 87 28 80 54C78 46 77 38 72 31C64 25 36 25 28 31C23 38 22 46 20 54Z")
        self.strands("M32 21C40 15 48 14 54 14")

    def style_natural(self):
        self.hairy("M19 56C3 34 18 2 50 2C82 2 97 34 81 56C79 46 78 38 73 31C62 25 38 25 27 31C22 38 21 46 19 56Z")
        self.strands("M22 24C26 16 32 11 38 9", "M74 18C78 23 81 29 82 34")

    def style_fringe(self):
        self.hairy("M18 62C10 34 24 6 50 6C76 6 90 34 82 62C80 52 78 46 74 40C68 44 62 42 60 36C56 42 48 42 45 36C40 43 32 43 29 38C23 46 20 52 18 62Z")
        self.strands("M38 12C32 18 30 26 31 34", "M52 10C56 18 56 26 53 34", "M64 14C70 22 72 28 70 34")

    def style_flowing(self):
        self.both("M50 11C26 11 14 34 15 60C15 78 6 92 4 104C12 115 27 116 35 108C38 100 31 94 27 86C22 74 24 54 29 44C36 38 46 32 50 22Z", *self.hair[:2], width=1.8)
        self.both("M46 17C32 23 22 38 21 60C21 80 12 92 11 104M22 84C24 94 28 98 27 108", "none", self.hair[2])

    def style_veil(self):
        self.both("M50 12C24 12 12 36 14 66C14 104 6 140 2 169L46 169C42 140 34 110 26 82C22 62 26 46 36 36C44 30 49 24 50 20Z", *self.hair[:2], width=1.6)
        self.both("M40 20C26 28 20 44 20 66C20 100 18 130 14 168M26 94C32 120 34 140 34 168", "none", self.hair[2])

    def style_bun(self):
        self.hairy("M19 56C8 28 28 8 50 8C72 8 92 28 81 56C80 46 76 38 68 36Q50 30 32 36C24 38 20 46 19 56Z")
        self.strands("M34 -6C42 -12 56 -12 64 -7", "M24 24C32 16 42 14 48 14", "M76 24C70 18 64 15 58 14")

    # What several wear, hold or have in their mouths

    def dots(self, points, fill, stroke=None, width=1.0, r=1.5):
        for point in points.split(","):
            self.add(ellipse(*map(float, point.split()), r), fill, stroke, width)

    def dress(self, color, edge):
        self.add(self.body, color, edge, 2)
        self.add(self.neck, SKIN_SHADE, SKIN_EDGE, 1.4)

    def stick(self, x1, y1, x2, y2, width, fill, edge, line=1.0):
        length = math.hypot(x2 - x1, y2 - y1)
        dx, dy = (y2 - y1) / length * width / 2, (x1 - x2) / length * width / 2
        corners = ((x1 + dx, y1 + dy), (x2 + dx, y2 + dy), (x2 - dx, y2 - dy), (x1 - dx, y1 - dy))
        self.add("M" + "L".join(f"{n(x)} {n(y)}" for x, y in corners) + "Z", fill, edge, line)

    def smokes(self, x1, y1, x2, y2, width, color, edge):
        self.stick(x1, y1, x2, y2, width, color, edge, .9)
        self.stick(x2 + (x1 - x2) * .13, y2 + (y1 - y2) * .13, x2, y2, width, FLAME, edge, .7)
        self.smoke(x2 - 2, y2 - 2)

    def smoke(self, x, y):
        self.add(f"M{x} {y}C{x - 5} {y - 6} {x + 5} {y - 10} {x} {y - 16}C{x - 4} {y - 21} {x + 3} {y - 25} {x} {y - 30}", "none", "#f4efe6", 1.8)

    def hand(self, x, y, rx=7.0, ry=6.0):
        self.add(ellipse(x, y, rx, ry), SKIN, SKIN_EDGE, 1.4)
        for at in (x - .35 * rx, x, x + .35 * rx):
            self.add(f"M{n(at)} {n(y - ry * .75)}L{n(at)} {n(y + ry * .1)}", "none", SKIN_EDGE, .9)

    def arms_crossed(self, color, edge, size=1.0):
        for d in ("M10 110C14 99 26 97 44 100L86 107L86 110Z", "M90 110C88 100 80 96 66 99L48 103L50 110Z"):
            self.add(place(d, size, 50 - 50 * size, 110 - 110 * size), color, edge)
        self.hand(44, 104, 8 * size, 5 * size)

    def lapels(self, color, edge):
        self.both("M41 70L34 73L30 86L37 88L34 92L50 110L49 98Z", color, edge, width=1.4)

    def bow_tie(self, y, color, edge):
        self.both(f"M50 {y}L39 {y - 6}L39 {y + 6}Z", color, edge, width=1.2)
        self.add(ellipse(50, y, 3), color, edge, 1.2)

    def flower(self, x, y, size, color, edge, heart):
        for a in range(5):
            self.add(ellipse(x + size * math.sin(a * 1.257), y - size * math.cos(a * 1.257), size * .8), color, edge, 1)
        self.add(ellipse(x, y, size * .6), heart)

    # The characters

    def gangster(self):
        yield
        self.dress("#232a44", "#0b0e1c")
        self.add("M41 69L33 74L50 110L67 74L59 69L50 80Z", "#34488a", "#0b0e1c", 1.4)
        self.lapels("#232a44", "#0b0e1c")
        self.add("M45 77L55 77L53 83L58 110L42 110L47 83Z", "#ffffff", GRAY, 1.4)
        self.add("M74 96L73 105M74 102L78 99", "none", "#3f8a3f", 1.8)
        self.flower(74, 91, 4.4, "#ffffff", "#a9a394", "#ffffff")
        yield
        self.hat_fedora("#e2ddd2", "#6b665c", "#8f897e")
        yield
        self.smokes(46, 55, 27, 61, 4.4, "#5b3418", "#26130a")

    def dancer(self):
        self.both("M18 34C2 32 -6 48 0 58C-8 66 -4 76 2 80C-4 90 2 98 8 102C18 98 18 88 14 82C22 74 20 66 18 58C24 50 24 40 18 34Z", *self.hair[:2], width=1.8)
        yield
        self.add("M2 110C6 103 20 100 34 104L66 104C80 100 94 103 98 110Z", "#bfe6f5", "#5d9cb5", 1.4)
        self.both("M36 87C26 88 18 92 8 91C1 91 1 98 8 99C18 101 28 102 36 98Z", SKIN, SKIN_EDGE, width=1.4)
        self.add("M31 97C29 90 34 87 40 85L43 78L57 78L60 85C66 87 71 90 69 97L67 110L33 110Z", SKIN, SKIN_EDGE, 1.6)
        self.add(self.neck, SKIN_SHADE, SKIN_EDGE, 1.4)
        self.add("M36 84L40.5 83L42 92Q50 95 58 92L59.5 83L64 84L66 110L34 110Z", "#ffffff", "#98a2ae", 1.6)
        self.add("M42 92L45 95L47.5 93L50 96L52.5 93L55 95L58 92M46 98L46 110M54 98L54 110", "none", "#98a2ae", 1.6)
        yield
        self.both("M18 30L2 16L-2 36ZM18 30L30 14L34 32Z", "#ffffff", "#8d97a6", width=1.6)
        self.both(ellipse(18, 29, 4.5), "#ffffff", "#8d97a6", width=1.4)

    def cowboy(self):
        yield
        self.dress("#6f95cf", "#27406e")
        self.both("M40 70L26 76C22 90 22 100 24 110L47 110L48 84Z", "#26232a", "#0b090d", width=1.6)
        self.add("M33 66Q50 80 67 66L69 74Q60 78 56 88L50 95L44 88Q40 78 31 74Z", "#3d52b5", "#161f55", 1.6)
        self.dots("39 74,46 79,54 79,61 74,50 87", "#ffffff")
        yield
        self.add("M24 32C22 4 34 -3 44 1Q50 4 56 1C66 -3 78 4 76 32Z", "#26232a", "#0b090d", 2)
        self.add("M-14 24C0 34 22 25 50 25C78 25 100 34 114 24C112 46 82 42 50 41C18 42 -12 46 -14 24Z", "#26232a", "#0b090d", 2)
        self.add("M-8 33C10 39 26 32 50 32C74 32 90 39 108 33M25 24Q50 18 75 24", "none", "#5a5460", 1.8)
        yield
        for x, rx, ry in ((23, 17, 20), (25, 13, 18), (27, 9, 15)):
            self.add(ellipse(x, 91, rx, ry), "none", "#7a5324", 4.4)
            self.add(ellipse(x, 91, rx, ry), "none", "#e3bf80", 2.6)
        self.hand(38, 102, 8, 6)

    def starlet(self):
        self.behind_long()
        yield
        self.dress("#f2a9c4", "#a5506f")
        self.add("M38 75Q50 80 62 75L50 97Z", SKIN, SKIN_EDGE, 1.2)
        self.dots("14 92,12 102,24 86,18 98,20 103,86 92,88 101,76 86,80 98,71 93,73 102,84 103", "#cdb89d", "#a48e72", 1.4, 8)
        self.add("M10 92L12 98M20 86L22 92M16 100L18 105M26 90L24 96M8 102L9 107M78 86L80 92M88 92L87 98M70 94L73 100M82 98L80 104M76 104L74 108M88 102L90 107", "none", "#f3e9da", 1.4)
        yield
        yield
        self.stick(40, 108, 14, 70, 2.6, "#2a2226", "#0c090a", .6)
        self.smokes(15, 71, 7, 60, 3.4, "#ffffff", "#6a6460")
        self.hand(29, 92, 6, 7)

    def judge(self):
        yield
        self.dress("#232229", "#08080b")
        self.add("M40 71L50 86L60 71L66 76L50 98L34 76Z", "#ffffff", GRAY, 1.4)
        self.both("M24 84C22 92 22 100 24 106M33 84L36 96", "none", "#54525e", width=1.6)
        self.arms_crossed("#232229", "#54525e")
        yield

    def censor(self):
        yield
        self.dress("#3d3c6e", "#16152f")
        self.dots("38 92,40 102,62 92,70 86,72 98,80 92,60 103,84 103,50 102,32 86", "#b9b4dd")
        self.add("M41 72Q50 90 59 72Z", SKIN, SKIN_EDGE, 1.2)
        self.add(ellipse(50, 90, 4.5, 5.5), "#f5ead2", "#8c6a12", 1.8)
        yield
        self.add("M12 40C2 18 30 -2 62 2C86 4 96 16 88 28C70 20 36 26 12 40Z", "#232640", "#0a0b18", 2)
        self.add("M18 32C32 18 58 10 82 18", "none", "#565b86", 2)
        self.flower(70, 13, 5.6, "#e88fb4", "#7c2f52", "#f7d26a")
        self.both(ellipse(39, 66, 8, 5), "none", "#4a3a20", width=2)
        self.add("M47 65Q50 63 53 65", "none", "#4a3a20", 2)
        yield
        self.add("M7 110C9 94 14 78 20 64L29 66C28 80 27 96 27 110Z", SKIN, SKIN_EDGE, 1.6)
        self.add("M4 110C5 102 7 98 10 94Q20 100 31 97L31 110Z", "#3d3c6e", "#16152f", 1.6)
        self.add("M19 66C15 57 18 48 23 47L19 38C18 35 22 34 23 37L26 45L27 35C27 32 31 32 31 35L30.5 45L38 44.5C41 44.5 41 48 38 48.5L33 49.5C35 57 33 64 29.5 67Z", SKIN, SKIN_EDGE, 1.4)

    def detective(self):
        yield
        self.dress("#d2a871", "#6f4e22")
        self.add("M41 69L36 73L50 106L64 73L59 69L50 79Z", "#ffffff", GRAY, 1.4)
        self.add("M46 77L54 77L52.5 82L56 98L50 106L44 98L47.5 82Z", "#6b2433", "#2c0b13", 1.4)
        self.both("M40 70L30 72L22 86L32 91L29 96L50 110L50 104Z", "#dfb985", "#6f4e22", width=1.6)
        self.both("M17 88C18 98 18 104 18 108", "none", "#6f4e22", width=1.4)
        self.dots("66 102", "#8a6430", "#4a3212", r=2.4)
        yield
        self.add("M26 30C24 6 30 1 42 3Q50 5 58 3C70 1 76 6 74 30Z", "#2d2b30", "#0b0a0d", 2)
        self.add("M10 30C24 27 76 27 90 30C90 41 70 39 50 39C30 39 10 41 10 30Z", "#2d2b30", "#0b0a0d", 2)
        self.add("M18 34Q50 30 82 34M26 24Q50 19 74 24", "none", "#615e68", 1.8)
        self.add(ellipse(50, 95, 4.5, 3), self.hair[0])
        yield
        self.stick(45, 55.5, 26, 63, 2.8, INK, "#000000", .8)
        self.add("M13 55L27 55L28 63C28 71 14 72 13 64Z", "#4a2a16", "#1a0c05", 1.6)
        self.add("M13 55Q20 52 27 55Q20 58 13 55Z", "#1a0c05")
        self.smoke(20, 52)

    def singer(self):
        self.hairy("M70 18C96 18 104 50 96 84C92 92 84 92 80 86C86 66 84 46 70 40Z")
        yield
        self.dress(SKIN, SKIN_EDGE)
        self.add("M30 110C30 100 33 92 36 84L50 102L66 80L80 110Z", "#26222a", "#0b090d", 1.6)
        yield
        for color, width in (("#7a5a00", 5.5), (GOLD, 3)):
            self.both(ellipse(15, 82, 8, 9), "none", color, width=width)
        yield
        self.add("M31 73Q50 86 68 71L72 76C84 79 92 86 95 110L66 110C66 98 64 90 58 83Q42 87 29 79Z", "#f1e8f6", "#6d3a86", 1.6)
        self.dots("38 79,64 78,70 86,80 87,73 95,84 96,77 104,89 104,68 103,55 81", "#8e4bb0", "#d04a6a", 1, 2.3)
        self.add("M22 110L30 86L42 90L40 110Z", SKIN, SKIN_EDGE, 1.4)
        self.stick(36, 97, 44, 70, 5, "#34323a", "#08080a")
        self.add(ellipse(45.5, 67, 4.8), "#c9ccd2", "#4d5058", 1.6)
        self.hand(37.5, 87, 7.5, 7)

    def genius(self):
        yield
        self.dress("#25232b", "#0a090d")
        self.add("M42 76L37 80L50 106L63 80L58 76L50 84Z", "#ffffff", GRAY, 1.4)
        self.both("M40 79L34 83L33 92L50 110L50 103Z", "#25232b", "#55525e", width=1.4)
        self.add("M61 97L64 91L66 95L68.5 91.5L70 98Z", "#f0a5a5", "#8c4a4a", 1)
        self.arms_crossed("#25232b", "#55525e", .74)
        self.bow_tie(81, "#d9596a", "#701a28")
        self.dots("43 79,43 83,57 79,57 83", "#ffe1d6", r=1.2)
        yield

    def vampire(self):
        self.add("M50 0C86 0 94 34 94 68C96 96 112 110 122 122L128 169L-28 169L-22 122C-12 110 4 96 6 68C6 34 14 0 50 0Z", "#17151c", "#4a4658", 2)
        yield
        self.add("M43 58L41 76L34 82L50 106L66 82L59 76L57 58Z", SKIN_SHADE, SKIN_EDGE, 1.4)
        yield

    def director(self):
        yield
        self.dress("#26252c", "#09090c")
        self.lapels("#33313b", "#09090c")
        self.add("M36 67Q50 77 64 67L66 76L56 86L52 102L48 102L44 86L34 76Z", "#ffffff", "#6f6f78", 1.6)
        self.dots("41 73,50 77,59 73,46 82,54 83,50 90", INK, r=1.7)
        self.arms_crossed("#26252c", "#5b5966")
        yield
        yield
        self.stick(79, 107, 87, 62, 3, WHITE, "#6b5a3a", .9)
        self.add(ellipse(87.5, 60, 3, 4), "#b9803f", "#54330f", 1.2)
        self.hand(79, 101, 6.5, 6)

    def stunt_man(self):
        yield
        self.dress(WHITE, GRAY)
        self.add("M38 69L34 75L50 84L66 75L62 69Q50 78 38 69Z", "#e3e2de", GRAY, 1.6)
        self.add("M50 84L50 100", "none", GRAY, 1.8)
        self.arms_crossed(WHITE, GRAY)
        yield
        self.add("M12 72C2 22 22 -2 50 -2C78 -2 98 22 88 72L76 74C80 56 78 46 72 40Q50 33 28 40C22 46 20 56 24 74Z", WHITE, "#77777e", 2)
        self.add("M24 74C20 56 22 46 28 40Q50 33 72 40C78 46 80 56 76 74", "none", INK, 4)
        self.both("M34 2C24 8 16 18 14 32L20 34C22 20 30 10 40 1Z", "#3559b0")
        self.add(star(50, 19, 18), "#d8232a", "#7c0c12", 1.4)
        self.both("M18 72L30 94", "none", INK, width=3)

    def football_player(self):
        yield
        self.add("M1 110L1 88C5 76 18 70 34 72L40 69L60 69L66 72C82 70 95 76 99 88L99 110Z", "#d2352c", "#6b100c", 2)
        self.add(self.neck, SKIN_SHADE, SKIN_EDGE, 1.4)
        self.add("M38 69Q50 86 62 69", "none", "#f3b92e", 2.8)
        for y, color in ((95, "#f3b92e"), (100, "#ffffff"), (105, "#f3b92e")):
            self.add(f"M88 {y}L98.5 {y - 2}L98.5 {y + 2}L88 {y + 4}Z", color)
        yield
        yield
        for color, width in (("#6b100c", 8), ("#f3b92e", 6.6), ("#ffffff", 4)):
            self.add("M62 87L51 87L51 95C56 93 62 95 62 100C62 106 54 107 50 104M81 88C75 85 69 89 69 97C69 108 81 108 81 100C81 93 71 93 69 99", "none", color, width)
        self.add("M27 99L44 100L43 109M28 105L43 105.5", "none", "#5d6068", 2.6)
        self.add("M1 110C0 88 8 80 20 80C34 80 40 90 39 97L28 99L27 110Z", WHITE, "#77777e", 1.8)
        self.add("M7 90C10 84 16 82 22 83", "none", "#c9c9ce", 1.8)
        self.dots("20 100", "#5d6068", r=2.6)
        self.hand(8, 104, 7, 5)

    def musical_star(self):
        for r, fill, edge, width in ((56, "#efd08a", "#8c6a24", 2), (49, "none", "#cfa656", 1.6), (42, "none", "#cfa656", 1.6)):
            self.add(ellipse(50, 34, r, r * .72), fill, edge, width)
        self.both("M22 34C8 40 10 52 14 58C6 64 8 74 13 78C6 86 10 98 18 102C26 98 28 88 24 82C30 74 28 66 25 60Z", *self.hair[:2], width=1.8)
        yield
        self.dress("#ffffff", "#8f97a3")
        self.both(ellipse(25, 96, 8, 9), "#ffffff", "#8f97a3", width=1.6)
        self.add("M39 77L41 74L44 77L47 74.5L50 77L53 74.5L56 77L59 74L61 77L60 84Q50 88 40 84Z", "#ffffff", "#8f97a3", 1.4)
        self.both("M39 86L41 91L38 97L41 103L39 109", "none", "#8f97a3", width=1.4)
        self.dots("50 91,50 98,50 105", "#d2352c", "#6b100c", .8, 1.9)
        yield
        self.both("M14 46C18 50 22 48 23 44M11 66C16 70 22 68 24 64M12 88C16 92 22 90 23 86", "none", self.hair[2])
        yield
        self.stick(17, 78, 18, 109, 2.6, "#ffffff", "#7a7a80")
        self.flower(17, 69, 8, "#f7cf4a", "#b3791a", "#fff3cf")
        self.add(ellipse(17, 69, 8), "#fff3cf")
        self.add("M17 69C21 65 24 71 19 75C12 78 7 70 12 63C18 57 28 63 26 71", "none", "#f0a73a", 2.8)
        self.hand(18, 98, 6, 6.5)

    def waiter(self):
        yield
        self.dress(WHITE, "#8f9096")
        self.both("M41 70L34 74L38 84L50 77Z", WHITE, "#8f9096", width=1.4)
        self.both("M22 84C20 92 20 98 20 104", "none", "#8f9096", width=1.6)
        self.bow_tie(75, "#1c1b20", "#000000")
        yield
        yield
        self.add("M8 104Q50 99 92 104L88 109.5L12 109.5Z", "#4a4038", "#a08c78", 1.6)
        self.add("M35 93C35 81 55 81 55 93", "none", "#8a5a24", 2.4)
        self.add("M33 97L26 93L24 96L32 103Z", "#ffffff", "#77808a", 1.2)
        self.add("M32 93Q45 89 58 93L57 106Q45 109 33 106Z", "#ffffff", "#77808a", 1.4)
        self.add("M39 105C41 100 46 98 52 97M45 100L42 96", "none", "#4f9a56", 1.8)
        self.dots("41 96,52 98,47 103", "#d45a90", r=2)
        for x in (66, 79):
            self.add(f"M{x - 5.5} 98L{x + 5.5} 98C{x + 5.5} 108 {x - 5.5} 108 {x - 5.5} 98Z", "#ffffff", "#77808a", 1.2)
        self.hand(9, 104, 6, 5)
        self.hand(91, 104, 6, 5)

    def spy(self):
        yield
        self.add(self.body, "#222026", "#4b4753", 2)
        self.add("M39 62L38 75Q50 81 62 75L61 62Z", "#222026", "#4b4753", 1.6)
        yield
        self.add("M17 40C10 8 30 -5 50 -5C70 -5 90 8 83 40C90 44 90 47 89 50C74 39 26 39 11 50C10 47 10 44 17 40Z", "#2f2b35", "#0a080c", 2)
        self.add("M17 38C30 30 70 30 83 38M32 5C40 -1 50 -1 58 0", "none", "#625c6d", 1.8)
        yield
        self.smokes(31, 66, 11, 49, 3, "#ffffff", "#6a6460")
        self.add("M17 110C20 100 25 90 28 80L39 82C38 94 38 102 36 110Z", "#222026", "#4b4753", 1.6)
        self.add("M27 84C23 76 24 68 28 62C30 59 33 60 32.5 63L32 68L36 64C39 62 41 64 39.5 67C41 72 41 80 38 85Z", SKIN, SKIN_EDGE, 1.4)
        self.add("M32 68L31 74M36 67L35 74", "none", SKIN_EDGE, 1)

    def hero(self):
        yield
        self.dress("#2a2833", "#0a090e")
        for x, y in ((14, 92), (25, 84), (24, 98), (34, 92), (12, 104), (34, 104), (66, 92), (75, 84), (76, 98), (86, 92), (66, 104), (88, 104)):
            self.add(f"M{x - 3.5} {y + 2}C{x - 4} {y - 4} {x + 4} {y - 4} {x + 3} {y + 1}C{x + 2} {y + 4} {x - 2} {y + 3} {x - 1} {y}", "none", "#d9d7e2", 1.5)
        self.add("M41 70L36 74L50 106L64 74L59 70Z", SKIN, SKIN_EDGE, 1.4)
        self.add(self.neck, SKIN_SHADE)
        self.both("M41 69L33 72L30 86L40 84Z", "#2a2833", "#8d8a9c", width=1.4)
        self.add("M42 72L50 90L58 72", "none", "#f2c230", 2)
        self.add(ellipse(50, 92, 6), GOLD, "#7a5a00", 1.6)
        yield
        yield
        self.smokes(47, 56, 20, 61, 3, "#4a2a16", "#1a0c05")

    def geisha_girl(self):
        self.hairy(ellipse(50, 4, 25, 20))
        self.hairy("M50 2C84 2 98 26 92 50C88 62 80 62 76 54L24 54C20 62 12 62 8 50C2 26 16 2 50 2Z")
        yield
        self.dress("#e89a2c", "#86500e")
        self.both("M42 71L35 76L50 98L50 88Z", "#fbf3e2", "#a58652", width=1.4)
        self.both("M37 74L29 79L50 108L50 96Z", "#c9541f", "#6e2706", width=1.4)
        yield
        for x, y, color in ((4, -8, "#f29ab8"), (96, -6, "#fbeecb")):
            self.add(f"M{x} {y}L{n(50 + (x - 50) * .6)} 16", "none", "#8a6a2a", 1.8)
            self.dots(f"{x - 6} {y - 4},{x + 6} {y - 4}", color, "#7c3a4c", 1.2, 6.5)
            self.dots(f"{x - 4} {y + 5},{x + 4} {y + 5}", color, "#7c3a4c", 1.2, 4.5)
        self.flower(16, 24, 7, "#f08a34", "#8a3d08", GOLD)
        self.flower(84, 30, 7, "#f08a34", "#8a3d08", GOLD)
        yield
        self.add("M15 102C22 80 70 70 87 95L63 106L41 106Z", "#2a2030", "#0b070e", 1.8)
        self.add("M15 102C22 80 70 70 87 95", "none", "#c9a24a", 2)
        self.add("M52 109L22 92M52 109L33 85M52 109L47 81M52 109L63 81M52 109L76 85", "none", "#75607c", 1.2)
        self.dots("35 92,46 89,58 88,69 92", "#f7d3de", r=2.6)
        self.hand(54, 104.5, 8, 5)

    def rock_star(self):
        yield
        self.add(self.body, "#e8799f", "#5a2b3f", 2)
        for d, color in (("M29 89L42 84L40 97L22 98Z", "#4b7fc9"), ("M22 98L40 97L38 109L20.5 109Z", "#f2d24a"), ("M40 97L52 98L50 109L38 109Z", "#7a55ad"), ("M42 84L58 84L52 98L40 97Z", "#f7f0e4"),
                         ("M58 84L71 89L78 98L64 98Z", "#f08a34"), ("M64 98L78 98L79.5 109L66 109Z", "#4aa58e"), ("M52 98L64 98L66 109L50 109Z", "#4b7fc9")):
            self.add(d, color, "#5a2b3f", 1)
        self.add("M44 64L43 78L50 91L57 78L56 64Z", SKIN_SHADE, SKIN_EDGE, 1.2)
        self.both("M43 76L34 80L34 91L48 88Z", "#e8799f", "#5a2b3f", width=1.4)
        yield
        yield
        self.add("M1 110C0 96 12 89 22 93C28 95 32 92 38 96C46 102 44 108 42 110Z", "#b5402a", "#4e140a", 1.8)
        self.add(ellipse(27, 103, 5), "#2a1410", "#f2d9a0", 1.4)
        self.stick(27, 104, 90, 73, 5.5, "#6b3d1c", "#28120a", 1.2)
        self.stick(85, 75.5, 97, 68, 9, "#8a4a24", "#28120a", 1.4)
        self.dots("86 69.5,91 66.5,91 78,96 75", "#f2e6cc", "#4a3212", .8, 1.8)
        self.add("M27 103L92 71M28 105L92 73.5", "none", "#f2e6cc", .9)
        self.hand(70, 85, 6.5, 6.5)
        self.hand(18, 103, 6.5, 5.5)

    def super_woman(self):
        self.behind_waves()
        yield
        self.add("M4 110C7 98 12 87 23 82C31 79 38 77 41 72L59 72C62 77 69 79 77 82C88 87 93 98 96 110Z", "#e8271c", "#6b0a06", 2)
        self.add("M19 110C18 98 22 89 32 83L68 83C78 89 82 98 81 110Z", WHITE, "#8f9096", 1.6)
        self.both("M32 110L31 98", "none", "#8f9096")
        self.add("M42 62L41 75Q50 80 59 75L58 62Z", WHITE, "#8f9096", 1.6)
        self.add("M20 83C30 79 38 77 41 73Q50 82 59 73C62 77 70 79 80 83L74 89Q58 82 50 82Q42 82 26 89Z", "#e8271c", "#6b0a06", 1.6)
        self.add(star(50, 98, 13), "#3f6fc4", "#16305f", 1.6)
        yield
        self.both("M12 58C16 64 11 70 14 78M18 66C22 74 18 82 22 88", "none", self.hair[2])


STARS = [
    Star("Gangster", "brown", build="man", style="hatted", mouth="straight"),
    Star("Dancer", "jet", "brown", "child", style="drawn", lashes=True, brow="thin"),
    Star("Cowboy", "brown", build="man", style="locks", mustache="bushy", mouth="straight", covers_ears=True),
    Star("Starlet", "honey", style="flowing", lashes=True, rosy=True, brow="thin", mouth="grin", covers_ears=True, blue=True),
    Star("Judge", "jet", "bronze", style="drawn", lashes=True, brow="thin", mouth="rouge", glasses=("#2c1510", 3, 11, 9.5)),
    Star("Censor", "gray", style="waves", brow="thin", mouth="oh", covers_ears=True),
    Star("Detective", "jet", "tan", "man", style="hatted", mustache="trim", mouth="straight", glasses=("#3a3026", 2.4, 11, 9)),
    Star("Singer", "jet", "brown", style="drawn", lashes=True, brow="thin", mouth="oh"),
    Star("Genius", "jet", build="child", style="parted", mouth="straight", glasses=("#17161a", 4, 12.5, 12)),
    Star("Vampire", "jet", "pale", style="veil", lashes=True, mouth="fangs", covers_ears=True),
    Star("Director", "salted", build="man", style="curly", mustache="bushy", brow="thick", mouth="frown"),
    Star("Stunt_Man", "brown", build="man", style="hatted", mouth="straight", covers_ears=True, blue=True),
    Star("Football_Player", "jet", "deep", "man", style="short", mustache="droopy", mouth="straight"),
    Star("Musical_Star", "honey", build="child", style="fringe", lashes=True, rosy=True, brow="thin", mouth="laugh", covers_ears=True),
    Star("Waiter", "gray", "tan", "man", style="short", mouth="grin"),
    Star("Spy", "jet", "light", style="bob", lashes=True, brow="thin", mouth="rouge", covers_ears=True, glasses=("#5a2c1c", 3.2, 12.5, 11)),
    Star("Hero", "jet", "bronze", "man", style="natural", mustache="trim", mouth="grin"),
    Star("Geisha_Girl", "jet", "light", head=(.55, 22.5, 14), style="bun", lashes=True, brow="thin", mouth="rouge", covers_ears=True),
    Star("Rock_Star", "jet", "brown", "child", style="afro", mouth="laugh"),
    Star("Super_Woman", "auburn", style="fringe", lashes=True, brow="thin", mouth="rouge", covers_ears=True),
]

if __name__ == "__main__":
    print("\n".join(each.draw().svg() for each in HEADS + STARS))
