"""The wooden pieces of Catan as solids, by photos of them and the pictures in its rule books, for tools/repeats.py to have on its sheets, 200 pixels a picture."""
import math

from solids import ASIDE, FACED, LEVEL, Drawn, lying, standing

COLORS = "#d8232c", "#0a78bd", "#f1f0ec", "#ee8a2c", "#0f9a4e", "#6b3a1c"
WOOD, STONE, GOLD, PURPLE, BLACK = "#a5762a", "#99a1a6", "#d8b41e", "#8a3a8c", "#2b2b30"
PALE = "#fff4d6"

# How far a road and a ship may lie from level, but for that, as they come on their sheets
ROADS, SHIPS = (30, 60, 90, 120, 150), (-60, -30, 30, 60, 90)

# How far what stands in one spot is turned, to be seen from the front and a side
ASKEW = 34


def arc(x, y, wide, tall, start, end, steps):
    return [(x + wide * math.cos(math.radians(start + (end - start) * step / steps)), y + tall * math.sin(math.radians(start + (end - start) * step / steps))) for step in range(steps + 1)]


def larger(outline, by):
    return [(x * by, up * by) for x, up in outline]


def mirrored(outline):
    return [(-x, up) for x, up in reversed(outline)]


ROAD = [(-11.5, 0), (11.5, 0), (11.5, 5), (-11.5, 5)]
SETTLEMENT = [(-5.6, 0), (5.6, 0), (5.6, 8.6), (0, 12.4), (-5.6, 8.6)]
CITY = [(-9.8, 0), (9.8, 0), (9.8, 16), (4.5, 19.6), (-.8, 16), (-.8, 9.6), (-9.8, 9.6)]
SHIP = [(-10.9, 0), (10, 0), (11.2, 1.1), (12.9, 3.9), (14.4, 7.7), (4.2, 7.7), (4.2, 24.1), (2.2, 23.8), (-.4, 22.8), (-2.8, 21.3), (-4.4, 19.2), (-5.3, 16.7), (-5.5, 14.2), (-5.1, 11.2), (-4.3, 7.7), (-14.4, 7.7), (-12.6, 3.9)]
WALL = [(-12.5, 0), (12.5, 0), (12.5, 4), (-12.5, 4)]
GATE = [(-14.2, 0), (-6.3, 0), (-6.3, 13), (6.3, 13), (6.3, 0), (14.2, 0), (14.2, 24.6), (10.2, 29.7), (6.3, 24.6), (6.3, 20.3), (-6.3, 20.3), (-6.3, 24.6), (-10.2, 29.7), (-14.2, 24.6)]
BRIDGE = [(-13, 0), (-9.2, 0), *arc(0, -.6, 9.2, 4.4, 172, 8, 12), (9.2, 0), (13, 0), (13, 3.4), (8.2, 8), (-8.2, 8), (-13, 3.4)]
RAIDERS = [(-9, 0), (9, 0), (12.2, 3.6), (13.4, 8), (11.4, 9.6), (9.8, 7), (7.4, 5.8), (4.2, 5.8), (3.2, 10), (1.4, 15), (-1.2, 18.4), (-2.6, 18.6), (-4.6, 13.4), (-5.6, 9), (-6, 5.8), (-8, 5.8), (-10, 7), (-11.6, 9.6), (-13.4, 8), (-12.2, 3.6)]
# From behind, the cloth over what it rides on
WAGON = [(-5, 0), (-1.6, 0), (-1.6, 1.4), (1.6, 1.4), (1.6, 0), (5, 0), (5, 6), (3.6, 6), (3.6, 11), *arc(0, 11, 3.6, 5, 0, 180, 12)[1:-1], (-3.6, 11), (-3.6, 6), (-5, 6)]
# As the rule book has them
KNIGHT = [(4.2, 0.2), (4.1, 2.7), (6.0, 5.3), (3.1, 5.5), (1.1, 3.1), (0.7, 3.1), (-1.4, 4.9), (-0.6, 6.2), (-0.6, 7.4), (2.2, 10.2), (4.4, 10.5), (5.8, 12.1), (6.5, 12.2), (8.1, 11.5), (8.7, 12.4), (8.6, 12.9), (7.4, 14.0), (6.0, 14.8), (6.0, 15.2), (7.6, 16.5), (6.3, 16.5), (4.2, 15.0), (3.2, 13.9), (2.7, 13.9), (1.3, 15.3), (1.5, 15.8), (2.6, 16.3), (3.4, 16.3), (4.2, 16.9), (4.0, 17.8), (2.6, 18.4), (-0.4, 19.6), (-0.4, 19.9), (1.5, 20.7), (1.3, 21.0), (-1.3, 19.8), (-2.4, 18.9), (-4.0, 17.3), (-4.1, 16.3), (-4.3, 16.3), (-4.9, 16.8), (-4.9, 17.5), (-6.2, 19.5), (-7.6, 19.0), (-7.9, 18.5), (-7.9, 14.6), (-7.5, 13.6), (-7.5, 11.8), (-6.7, 10.5), (-6.7, 10.0), (-7.9, 8.7), (-8.1, 7.8), (-8.7, 7.3), (-8.7, 5.2), (-8.0, 4.6), (-6.8, 5.8), (-6.1, 5.8), (-5.1, 3.9), (-5.1, 3.4), (-5.7, 3.4), (-5.8, 3.2), (-6.4, 3.2), (-6.4, 3.5), (-7.2, 3.4), (-7.2, 0.7), (-7.1, 0.6), (3.6, 0.0)]
BARBARIAN = [(-2.9, 0.0), (-1.5, 3.7), (-1.2, 4.0), (-0.6, 3.9), (1.3, 0.1), (4.8, 0.3), (5.1, 0.6), (5.0, 1.2), (5.1, 1.4), (3.3, 1.8), (2.6, 4.1), (2.6, 4.8), (3.0, 5.6), (4.7, 6.2), (5.8, 7.4), (6.5, 9.1), (6.4, 10.8), (5.5, 12.6), (4.3, 13.8), (3.0, 14.3), (1.4, 14.2), (1.2, 14.7), (-0.2, 15.6), (-0.1, 17.2), (0.1, 17.5), (0.5, 18.6), (0.5, 19.2), (-0.3, 20.3), (-1.6, 21.0), (-3.4, 20.4), (-4.0, 19.9), (-4.5, 18.9), (-4.5, 18.5), (-3.8, 17.2), (-3.5, 16.2), (-3.6, 15.7), (-5.5, 14.7), (-6.5, 10.9), (-6.5, 10.6), (-4.8, 9.1), (-5.4, 6.2), (-4.6, 5.5), (-5.5, 1.2), (-6.5, 0.8), (-6.5, 0.0)]
CAMEL = [(-6.7, 0.1), (-6.0, 0.6), (-6.2, 1.8), (-6.7, 2.5), (-6.7, 3.6), (-5.1, 6.5), (-4.2, 6.5), (-3.5, 5.7), (-2.3, 5.7), (-1.9, 5.3), (-1.4, 2.9), (-2.2, 1.6), (-2.2, 0.7), (0.1, 0.6), (1.5, 0.9), (1.6, 2.1), (0.9, 2.8), (0.9, 3.4), (2.3, 6.4), (2.9, 6.6), (2.9, 7.0), (4.2, 7.1), (4.4, 7.5), (5.3, 7.8), (6.9, 10.0), (7.8, 12.7), (9.4, 12.6), (9.9, 13.0), (9.6, 14.4), (6.9, 16.8), (6.6, 17.0), (6.7, 16.5), (4.9, 15.4), (4.1, 13.1), (3.6, 12.5), (2.9, 13.1), (2.1, 16.3), (1.2, 16.5), (0.8, 17.0), (0.6, 16.9), (0.8, 16.5), (-0.4, 15.7), (-1.7, 14.0), (-2.1, 14.0), (-2.9, 15.3), (-4.0, 16.0), (-4.1, 16.5), (-4.4, 16.5), (-4.7, 16.0), (-5.4, 15.7), (-6.4, 13.6), (-9.4, 10.4), (-9.4, 8.4), (-9.2, 7.8), (-9.6, 6.9), (-9.5, 2.4), (-9.9, 0.7), (-9.4, 0.0)]
# Each part of these as its rings, so far up and of such a radius
ROBBER = [
    [(0, 6.5), (.6, 7.1), (3.4, 7.1), (4.5, 6.4), (5.2, 5.2)],
    [(4.9 + 16.4 * step / 14, 5.2 - 1.5 * step / 14 + 3 * math.sin(math.pi * (step / 14) ** .8)) for step in range(15)],
    [(25.8 - 5.2 * math.cos(math.radians(degrees)), 5.2 * math.sin(math.radians(degrees))) for degrees in range(44, 177, 7)],
]
MERCHANT = [[(0, 6.2), (.8, 6.2), (24, .3)]]


def road(color, turn=0):
    return Drawn(color, (100, 114), 7.1).solid(standing(ROAD, 5, turn))


def bridge(color, turn=0):
    return Drawn(color, (98, 115), 6.4).solid(standing(BRIDGE, 6, turn))


def ship(color, turn=0):
    """As it stands on its path, but turned a little less to it, for its sail to be seen."""
    return Drawn(color, (98, 149), 5.8, FACED).solid(standing(SHIP, 6, turn * .65))


def warship(color, turn=0):
    """On its side, with its hull across the path, and told from the rest by its edge."""
    return Drawn(color, (98, 110), 5.5).solid(lying(SHIP, 4.5, 90 + turn), wide=7)


def settlement(color):
    return Drawn(color, (96, 122), 7.1, ASIDE).solid(standing(SETTLEMENT, 13, ASKEW))


def city(color):
    return Drawn(color, (95, 142), 6.2, ASIDE).solid(standing(CITY, 12, ASKEW))


def fallen(outline, deep, color):
    return Drawn(color, (96, 125), 5.6).solid(lying(outline, deep, 70))


def figure(outline, color, foot, scale, **edge):
    return Drawn(color, (96, foot), scale, FACED).solid(standing(outline, 7, 20), **edge)


def base(sheet):
    sheet.draw(10, Drawn(STONE, (98, 181), 5.4, LEVEL).lathed(ROBBER))
    for index, color in enumerate(COLORS):
        first = 23 + 3 * index
        sheet.draw(first, road(color))
        sheet.draw(first + 1, settlement(color))
        sheet.draw(first + 2, city(color))
        for at, turn in enumerate(ROADS):
            sheet.draw(49 + len(ROADS) * index + at, road(color, turn))
        sheet.draw(79 + 2 * index, fallen(SETTLEMENT, 13, color))
        sheet.draw(80 + 2 * index, fallen(CITY, 12, color))


def seafarers(sheet):
    sheet.draw(6, ship(BLACK))
    for index, color in enumerate(COLORS):
        for first, each in ((0, ship), (18, warship)):
            sheet.draw(first + index, each(color))
            for at, turn in enumerate(SHIPS):
                sheet.draw(27 + len(SHIPS) * (first // 3 + index) + at, each(color, turn))


def knights(sheet):
    for index, color in enumerate(COLORS):
        # As far under its city as that stands on it
        sheet.draw(7 * index + 6, Drawn(color, (96, 146), 6.2 * .75, ASIDE).solid(standing(WALL, 25, ASKEW)))
    sheet.draw(42, Drawn(GOLD, (96, 165), 5, ASIDE).solid(standing(GATE, 6, 20)))
    sheet.draw(43, Drawn(PURPLE, (98, 176), 6.4, LEVEL).lathed(MERCHANT))
    sheet.draw(44, Drawn(BLACK, (98, 145), 6.2, ASIDE).solid(standing(RAIDERS, 6, 22)))


def rivers(sheet):
    for index, color in enumerate(COLORS):
        sheet.draw(index, bridge(color))
        for at, turn in enumerate(ROADS):
            sheet.draw(9 + len(ROADS) * index + at, bridge(color, turn))


def invasion(sheet):
    for index, color in enumerate(COLORS):
        sheet.draw(index, figure(KNIGHT, color, 169, 7))
    sheet.draw(6, figure(BARBARIAN, WOOD, 172, 7.6, edge=PALE, wide=5))


def wagons(sheet):
    for index, color in enumerate(COLORS):
        sheet.draw(index, Drawn(color, (96, 144), 7.8, ASIDE).solid(standing(WAGON, 19, 58)))


def caravans(sheet):
    for index, outline in enumerate((CAMEL, mirrored(CAMEL))):
        sheet.draw(index, figure(outline, WOOD, 145, 6.1, edge=PALE, wide=5))
