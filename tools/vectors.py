#!/usr/bin/env python3
"""Writes what a page in tools/ draws as SVG instead of as pixels: python3 tools/vectors.py <folder> <page>..., with fonttools and playwright. Each canvas is a
file named after its title, but for those of the class picture, which are to be saved as one. A page may have a search after its name, as shelves.html?4d. The letters
are written as their outlines, since not every device has the fonts."""
import base64
import io
import math
import pathlib
import sys
import urllib.request

from fontTools.pens.basePen import decomposeQuadraticSegment
from fontTools.misc.transform import Transform
from fontTools.pens.recordingPen import DecomposingRecordingPen, RecordingPen
from fontTools.pens.transformPen import TransformPen
from fontTools.svgLib.path import parse_path
from fontTools.ttLib import TTFont
from fontTools.ttLib.ttCollection import TTCollection
from fontTools.varLib.instancer import instantiateVariableFont
from playwright.sync_api import sync_playwright

TOOLS = pathlib.Path(__file__).parent
FONTS = {
    "Superclarendon": "/System/Library/Fonts/Supplemental/SuperClarendon.ttc",
    "Helvetica Neue": "/System/Library/Fonts/HelveticaNeue.ttc",
    "DIN Condensed": "/System/Library/Fonts/Supplemental/DIN Condensed Bold.ttf",
    "Arial": "/System/Library/Fonts/Supplemental/Arial Bold.ttf",
    "Alfa Slab One": "https://github.com/google/fonts/raw/main/ofl/alfaslabone/AlfaSlabOne-Regular.ttf",
    "Archivo Black": "https://github.com/google/fonts/raw/main/ofl/archivoblack/ArchivoBlack-Regular.ttf",
    "Impact": "/System/Library/Fonts/Supplemental/Impact.ttf",
    "Open Sans": "https://github.com/google/fonts/raw/main/ofl/opensans/OpenSans%5Bwdth,wght%5D.ttf",
    "Jost": TOOLS.parent / "app/src/main/res/font/jost.ttf",
}
faces = {}


def face(family, weight, isItalic, **_):
    """The font file's own style that is nearest."""
    key = family, weight, isItalic
    if key not in faces:
        path = str(next(FONTS[each] for each in family.split(", ") if each in FONTS))
        file = io.BytesIO(urllib.request.urlopen(path).read()) if path.startswith("https:") else path
        styles = TTCollection(file).fonts if path.endswith("ttc") else [TTFont(file)]
        if "fvar" in styles[0]:
            styles = [instantiateVariableFont(styles[0], {"wght": weight})]
        faces[key] = min(styles, key=lambda font: ((font["post"].italicAngle != 0) != isItalic, font["OS/2"].usWidthClass != 5, abs(font["OS/2"].usWeightClass - weight)))

    return faces[key]


def steps_of(pen):
    """What a pen recorded, as the recorder has shapes."""
    steps = []
    for name, points in pen.value:
        if name == "qCurveTo":
            steps += [("Q", [*part]) for part in decomposeQuadraticSegment(points)]
        elif name != "endPath":
            steps.append(({"moveTo": "M", "lineTo": "L", "curveTo": "C", "closePath": "Z"}[name], [*points]))

    return steps


def outline(letter, x, y, font, lies):
    """The path of a letter, as the recorder has those of shapes."""
    drawn = face(**font)
    glyphs = drawn.getGlyphSet()
    pen = DecomposingRecordingPen(glyphs)
    size = font["size"] / drawn["head"].unitsPerEm
    glyphs[drawn.getBestCmap()[ord(letter)]].draw(TransformPen(pen, Transform(*lies).translate(x, y).scale(size, -size)))

    return steps_of(pen)


def parsed(d, lies):
    """The path that an SVG has as [d], likewise."""
    pen = RecordingPen()
    parse_path(d, TransformPen(pen, lies))

    return steps_of(pen)


def short(number):
    text = f"{number:.1f}".removesuffix(".0")

    return text.replace("0.", ".", 1) if abs(number) < 1 else text


def joined(numbers):
    return " ".join("0" if short(number) == "-0" else short(number) for number in numbers).replace(" -", "-")


def written(steps):
    """In steps from where each part starts, so that the same shape elsewhere is written alike and compresses to nothing."""
    words, start, last = [], (0, 0), (0, 0)
    for command, points, *arc in steps:
        if command == "M":
            start, last = points[0], (0, 0)
            words.append("M" + joined(start))
            continue
        placed = [(round(x - start[0], 1), round(y - start[1], 1)) for x, y in points]
        moved = [each - before for point in placed for each, before in zip(point, last)]
        words.append(command.lower() + (f"{joined(arc[0])} 0 {arc[1]} " if arc else "") + joined(moved))
        last = placed[-1] if placed else (0, 0)

    return "".join(words)


def fading(stops):
    """With a few more where a color both changes and fades, since Android mixes those otherwise than browsers do."""
    each = [stops[0]]
    for (start, ink, solid), (end, other, fainter) in zip(stops, stops[1:]):
        if ink != other and solid != fainter:
            for part in (at / 6 for at in range(1, 6)):
                mixed = "".join(f"{round(int(ink[at:at + 2], 16) * (1 - part) + int(other[at:at + 2], 16) * part):02x}" for at in (1, 3, 5))
                each.append((start + (end - start) * part, f"#{mixed}", solid * (1 - part) + fainter * part))
        each.append((end, other, fainter))

    return each


class Drawing:
    def __init__(self, width, height, drawn):
        self.width, self.height, self.definitions, self.parts = width, height, {}, []
        for each in drawn:
            self.lay(**each["picture"]) if "picture" in each else self.draw(**each)

    @property
    def text(self):
        return (
            f'<svg xmlns="http://www.w3.org/2000/svg" width="{self.width}" height="{self.height}" viewBox="0 0 {self.width} {self.height}" preserveAspectRatio="none" stroke-linejoin="round">\n'
            + "".join(f"{definition.format(id=name)}\n" for definition, name in self.definitions.items()) + "".join(f"<{each}/>\n" for each in self.parts) + "</svg>\n"
        )

    def defined(self, definition):
        return f"#{self.definitions.setdefault(definition, f'a{len(self.definitions)}')}"

    def lay(self, src, wide, tall, at, matrix=None):
        """A picture, which is stored once however often it is laid, with its colors by a [matrix] if there is one."""
        file = base64.b64encode(urllib.request.urlopen(src).read()).decode()
        picture = self.defined(f'<defs><image id="{{id}}" width="{wide}" height="{tall}" href="data:image/webp;base64,{file}"/></defs>')
        ink = ""
        if matrix is not None:
            values = " ".join(f"{each:.3g}" for row in matrix for each in (*row[:3], 0, row[3]))
            ink = f' filter="url({self.defined(f"""<filter id="{{id}}" color-interpolation-filters="sRGB"><feColorMatrix values="{values} 0 0 0 1 0"/></filter>""")})"'
        self.parts.append(f'use href="{picture}" x="{short(at[0])}" y="{short(at[1])}"{ink}')

    def paint(self, attribute, paint):
        if "kind" not in paint:
            return f'{attribute}="{paint["color"]}"' + self.solid(attribute, paint["solid"])

        stops = "".join(f'<stop offset="{offset:.3g}" stop-color="{color}"{self.solid("stop", solid)}/>' for offset, color, solid in fading(paint["stops"]))
        (x, y), *end = paint["at"]
        if paint["kind"] == "linear":
            gradient = f'<linearGradient id="{{id}}" gradientUnits="userSpaceOnUse" x1="{short(x)}" y1="{short(y)}" x2="{short(end[0][0])}" y2="{short(end[0][1])}">{stops}</linearGradient>'
        else:
            flat = round(paint["flat"], 3)
            y, squeezed = (y / flat, f' gradientTransform="scale(1 {flat})"') if flat != 1 else (y, "")
            gradient = f'<radialGradient id="{{id}}" gradientUnits="userSpaceOnUse" cx="{short(x)}" cy="{short(y)}" r="{short(paint["reach"])}"{squeezed}>{stops}</radialGradient>'

        return f'{attribute}="url({self.defined(gradient)})"'

    @staticmethod
    def solid(attribute, solid):
        return "" if solid == 1 else f' {attribute}-opacity="{solid:.2g}"'.replace('"0.', '".')

    def draw(self, fill, line, rule, shadow, clip, path=None, said=None, letters=()):
        steps = path or (parsed(**said) if said else [step for letter in letters for step in outline(**letter)])
        shape = written(steps)
        cut = f' clip-path="url({self.defined(f"""<clipPath id="{{id}}"><path d="{written(clip)}"/></clipPath>""")})"' if clip else ""
        if shadow:
            self.shade(steps, bool(fill), line, cut, **shadow)

        style = self.paint("fill", fill) + (' fill-rule="evenodd"' if rule == "evenodd" else "") if fill else 'fill="none"'
        if line:
            style += " " + self.line(line)
            # What is filled and then drawn around is one path
            if self.parts and not cut and not shadow and self.parts[-1].endswith(f'd="{shape}"') and "stroke" not in self.parts[-1]:
                self.parts[-1] = self.parts[-1].replace(" d=", f' {self.line(line)} d=')
                return
        self.parts.append(f'path {style}{cut} d="{shape}"')

    def line(self, line):
        return (self.paint("stroke", line) + f' stroke-width="{short(line["wide"])}"' + ("" if line["join"] == "round" else f' stroke-linejoin="{line["join"]}"')
                + ("" if line["cap"] == "butt" else f' stroke-linecap="{line["cap"]}"')
                + (f' stroke-dasharray="{joined(line["dash"])}"' if line["dash"] else ""))

    def shade(self, steps, isFilled, line, cut, color, solid, blur, down):
        """A blurred shadow as a few lines around the shape, each wider and fainter."""
        shape = written([(command, [(x, y + down) for x, y in points], *arc) for command, points, *arc in steps])
        layers = min(8, max(1, round(blur / 1.5)))
        reach = blur * .75
        seen = 0
        for layer in range(layers, 0, -1):
            wide = reach * (layer - .5) / layers
            # As dark as a blurred edge is so far from it
            dark = solid * (1 - math.erf(wide / (blur / 2) / math.sqrt(2))) if layer > 1 else solid * .8
            each = 1 - (1 - dark) / (1 - seen)
            seen = dark
            ink = f'"{color}"'
            fill = f"fill={ink}{self.solid('fill', each)}" if isFilled else 'fill="none"'
            self.parts.append(f'path {fill} stroke={ink}{self.solid("stroke", each)} stroke-width="{short((line["wide"] if line else 0) + 2 * wide)}"{cut} d="{shape}"')


def main(folder, *pages):
    with sync_playwright() as playwright:
        browser = playwright.chromium.launch()
        for page in pages:
            tab = browser.new_page()
            tab.on("pageerror", lambda error: sys.exit(f"{page}: {error}"))
            tab.add_init_script(path=TOOLS / "vectors.js")
            path, *search = page.split("?")
            tab.goto("?".join([pathlib.Path(path).resolve().as_uri(), *search]), wait_until="networkidle")
            for each in tab.evaluate("window.recorded()"):
                file = pathlib.Path(folder) / f"{each.pop('title')}.svg"
                file.write_text(Drawing(**each).text)
                print(file.name, file.stat().st_size)


if __name__ == "__main__":
    main(*sys.argv[1:])
