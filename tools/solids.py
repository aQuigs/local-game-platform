"""Draws solid pieces as the flat shapes that are seen of them, for tools/vectors.py to write. Sizes are in millimeters: across, toward the viewer, and up."""
import dataclasses
import itertools
import math


def dot(one, other):
    return sum(a * b for a, b in zip(one, other))


def unit(way):
    return tuple(each / math.sqrt(dot(way, way)) for each in way)


@dataclasses.dataclass(frozen=True)
class View:
    """How much is seen of the ground and of what is up, and what lights a piece: mostly a lamp that is [toward] there, and the sky, and what is before it."""
    ground: float
    up: float
    toward: tuple
    lamp: float
    sky: float
    front: float

    def seen(self, point):
        return point[0], point[1] * self.ground - point[2] * self.up

    def is_seen(self, face):
        return self.nearness(normal(face)) > .02

    def nearness(self, way):
        return way[1] * self.up + way[2] * self.ground

    def tone(self, way):
        """How light a face that is turned that [way] is, of paint that is 1 lying flat."""
        return .525 + 1.05 * (self.lamp * max(0, dot(way, unit(self.toward))) + self.sky * max(0, way[2]) + self.front * max(0, dot(way, unit((-.3, .9, .2)))))


LEFT = (-.45, -.1, .85)

# From straight above, as the board is, for what lies along a path to lie there, though its sides are seen
ABOVE = View(1, .85, LEFT, .30, .20, .16)

# From lower down, for what stands in one spot, whose shape would hardly be seen from above
ASIDE = View(.6, .92, LEFT, .28, .20, .24)

# Likewise, with the light on its front, for what is known by its outline
FACED = View(.6, .92, (-.12, .95, .3), .46, 0, .08)

# From the side, for what a lathe makes, or its neck would not be seen
LEVEL = View(.34, 1, LEFT, 0, 0, 0)


def turned(point, degrees):
    """Clockwise from above."""
    cos, sin = math.cos(math.radians(degrees)), math.sin(math.radians(degrees))

    return point[0] * cos - point[1] * sin, point[0] * sin + point[1] * cos, point[2]


def between(one, other):
    """The faces of a solid between two alike ends, each with its corners counterclockwise from in front of the first."""
    return [one, other[::-1], *([a, b, d, c] for (a, b), (c, d) in zip(zip(one, other), zip(one[1:] + one[:1], other[1:] + other[:1])))]


def standing(outline, deep, turn=0):
    """An [outline] of corners across and up, counterclockwise, cut out of wood that is so [deep]."""
    return between(*([turned((x, y, up), turn) for x, up in outline] for y in (deep / 2, -deep / 2)))


def lying(outline, deep, turn=0):
    """The same on its back, with its middle in the middle."""
    middle = max(up for _, up in outline) / 2

    return between(*([turned((x, middle - up, z), turn) for x, up in outline] for z in (deep, 0)))


def normal(face):
    pairs = list(zip(face, face[1:] + face[:1]))

    return unit([-sum((a[one] - b[one]) * (a[other] + b[other]) for a, b in pairs) for one, other in ((1, 2), (2, 0), (0, 1))])


def painted(color, tone, most=246):
    """Dark paint shines more than it darkens, and white is never as light as paper."""
    return "#" + "".join(f"{round(max(0, min(int(color[at:at + 2], 16) * tone + 26 * (tone - .75), most))):02x}" for at in (1, 3, 5))


def shape(corners, is_open=False):
    return [("M", corners[:1]), *(("L", [corner]) for corner in corners[1:]), *([] if is_open else [("Z", [])])]


def part(path, fill=None, line=None):
    return {"fill": fill, "line": line, "rule": "nonzero", "shadow": None, "clip": None, "path": path}


def ink(color, solid=1):
    return {"color": color, "solid": solid}


def stroke(color, wide):
    return ink(color) | {"wide": wide, "join": "round", "cap": "round", "dash": []}


EDGE = "#231f20"


class Drawn:
    """A piece as it is seen: of one [color], with its middle on the ground at a pixel, so many of which a millimeter takes."""

    def __init__(self, color, middle, scale, view=ABOVE):
        self.color, self.middle, self.scale, self.view, self.parts = color, middle, scale, view, []

    def at(self, point):
        x, y = self.view.seen(point)

        return self.middle[0] + x * self.scale, self.middle[1] + y * self.scale

    def within(self, corner, wide, tall):
        """What it is drawn of, on a place so [wide] and [tall] with its corner there, which all of it has to be in."""
        def moved(points):
            assert all(0 <= x <= wide and 0 <= y <= tall for x, y in points), f"{self.color} at {self.middle} reaches {min(points)} to {max(points)}"

            return [(x + corner[0], y + corner[1]) for x, y in points]

        def filled(fill):
            return fill | {"at": moved(fill["at"])} if fill and "at" in fill else fill

        return [each | {"fill": filled(each["fill"]), "path": [(command, moved(points)) for command, points in each["path"]]} for each in self.parts]

    def shadow(self, faces, long=.3):
        """All of it one path, or it would be darker where two faces of a piece keep the light away."""
        path = []
        for face in faces:
            corners = [self.at((x - LEFT[0] / LEFT[2] * up * long, y - LEFT[1] / LEFT[2] * up * long, 0)) for x, y, up in face]
            area = sum(a[0] * b[1] - b[0] * a[1] for a, b in zip(corners, corners[1:] + corners[:1]))
            path += shape(corners if area > 0 else corners[::-1]) if abs(area) > 2 else []
        self.parts.append(part(path, ink("#120c06", .3)))

    def solid(self, faces, edge=EDGE, wide=3):
        """With a dark line around all of it, for it to be told from what it stands on."""
        self.shadow(faces)
        faces = sorted(filter(self.view.is_seen, faces), key=lambda face: sum(map(self.view.nearness, face)) / len(face))
        self.parts.append(part([step for face in faces for step in shape([*map(self.at, face)])], line=stroke(edge, wide)))

        for index, face in enumerate(faces):
            tone = self.view.tone(normal(face))
            color = painted(self.color, tone)
            self.parts.append(part(shape([*map(self.at, face)]), ink(color), stroke(color, .8)))

            # The edge that it has with one that is seen already is a little worn, and shines
            for other in faces[:index]:
                shared = [corner for corner in face if any(math.dist(corner, each) < 1e-6 for each in other)]
                if len(shared) == 2 and dot(normal(face), normal(other)) < .8:
                    worn = painted(self.color, max(tone, self.view.tone(normal(other))) + (.06 if self.view is FACED else .16), 255)
                    self.parts.append(part(shape([*map(self.at, shared)], is_open=True), line=stroke(worn, 1.6)))

        return self

    def lathed(self, turnings):
        """What a lathe makes, each of its [turnings] a list of rings that are so far up and of such a radius."""
        def ring(up, radius, degrees=range(0, 360, 15)):
            return [(radius * math.cos(math.radians(each)), radius * math.sin(math.radians(each)), up) for each in degrees]

        self.shadow([face for turning in turnings for one, other in itertools.pairwise(turning) for face in between(ring(*one), ring(*other))])

        paths = []
        for turning in turnings:
            right, left = ([ring(*each, [degrees])[0] for each in turning] for degrees in (0, 180))
            corners = right + ring(*turning[-1], range(345, 180, -15)) + left[::-1] + ring(*turning[0], range(165, 0, -15))
            radius = max(radius for _, radius in turning)
            stops = [(offset, painted(self.color, tone, 255), 1) for offset, tone in ((0, .84), (.27, 1.2), (.5, .98), (.8, .64), (1, .56))]
            paths.append((shape([*map(self.at, corners)]), {"kind": "linear", "at": [self.at((-radius, 0, 0)), self.at((radius, 0, 0))], "stops": stops}))
        self.parts.append(part([step for path, _ in paths for step in path], line=stroke(EDGE, 3)))
        self.parts += [part(path, fill) for path, fill in paths]

        return self
