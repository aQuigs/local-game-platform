#!/usr/bin/env python3
"""Makes the board, the tiles and the stones of Tsuro, app/src/main/res/drawable-nodpi/tsuro*.webp, from the scans of a real one in the Tabletop
Simulator mod 2165448577 on Steam and a photo of its stones from its publisher: python3 tools/tsuro.py <folder>, at the root of the repo, with
ffmpeg and cwebp

The folder holds board.jpg, tiles.jpg (six by six, the last the back of the rest), dragon.jpg and stones.jpg."""
import subprocess
import sys
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

DRAWABLES = Path("app/src/main/res/drawable-nodpi")

# The board in cells, of which a square is so many, with a margin around those and bare table under it, and the pixels of a cell
SQUARE, MARGIN, UNDER, CELL = 36, 14, 44, 6
SIDE = 6 * SQUARE + 2 * MARGIN

# Where the marks along each edge lie on the scan, in pixels of one 1600 wide: it bends toward the fold, and either half leans its own way
SCANNED = 1600, 1615
TOP = [180, 256, 413, 489, 637.5, 713, 865, 941, 1097, 1172, 1328, 1404], 111
BOTTOM = [183, 259, 415, 490.5, 647, 722, 872, 948, 1104, 1180, 1337, 1413.5], 1502.5
LEFT = [195, 271, 427, 502, 659, 734, 888, 963, 1119, 1194, 1352, 1428], 106
RIGHT = [186.5, 263.5, 415, 497, 652.5, 728, 880, 955.5, 1111.5, 1187.5, 1343, 1419], 1493

# The columns of cells that the scanner's light glares in along the fold, and how far down that goes
GLARE = (114, 129)

TILE, ACROSS, DOWN = 240, 8, 5
STONE, WIDE = 160, 120
COLORS = "#f1eeea", "#3c6f94", "#f0c768", "#26262b", "#7c8130", "#a01c33", "#8f959d", "#c8662f"


def read(source, look):
    probe = subprocess.run(["ffmpeg", "-loglevel", "error", "-i", str(source), "-vf", look, "-frames:v", "1", "-f", "image2pipe", "-c:v", "ppm", "-"], capture_output=True, check=True).stdout
    _, size, _, pixels = probe.split(b"\n", 3)
    wide, tall = map(int, size.split())

    return wide, tall, pixels


def save(name, wide, tall, pixels, quality):
    """[pixels] in red, green, blue and how solid each is."""
    png = DRAWABLES / f"{name}.png"
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-f", "rawvideo", "-pix_fmt", "rgba", "-s", f"{wide}x{tall}", "-i", "-", str(png)], input=bytes(pixels), check=True)
    subprocess.run(["cwebp", "-quiet", "-alpha_filter", "best", "-m", "6", "-q", str(quality), str(png), "-o", str(png.with_suffix(".webp"))], check=True)
    png.unlink()


def along(marks, at):
    """Where a point so many squares along an edge is on the scan, from the [marks] a third and two thirds along each of them."""
    places = [(square + third / 3, marks[square * 2 + third - 1]) for square in range(6) for third in (1, 2)]
    after = min(max(next((index for index, (place, _) in enumerate(places) if place > at), 11), 1), 11)
    (start, low), (end, high) = places[after - 1], places[after]

    # Past the last mark, at the pace of all of them rather than of the last two
    if at < places[0][0]: return places[0][1] + (at - places[0][0]) * 232.3
    if at > places[-1][0]: return places[-1][1] + (at - places[-1][0]) * 232.3
    return low + (high - low) * (at - start) / (end - start)


def straightened(source):
    wide, tall, scan = read(source, f"scale={SCANNED[0] * 2}:{SCANNED[1] * 2}:flags=area")
    side = SIDE * CELL
    squares = [((each + 0.5) / CELL - MARGIN) / SQUARE for each in range(side)]
    tops, bottoms, lefts, rights = [[along(marks, at) for at in squares] for marks, _ in (TOP, BOTTOM, LEFT, RIGHT)]
    flat = []

    for row, down in enumerate(squares):
        line = bytearray()
        for column, across in enumerate(squares):
            x = 2 * (tops[column] + (bottoms[column] - tops[column]) * down / 6) - 0.5
            y = 2 * (lefts[row] + (rights[row] - lefts[row]) * across / 6) - 0.5
            x, y = min(max(x, 12), wide - 12), min(max(y, 4), tall - 6)
            left, over = int(x), int(y)
            aside, below = x - left, y - over
            at = (over * wide + left) * 3
            under = at + wide * 3
            for color in range(3):
                upper = scan[at + color] * (1 - aside) + scan[at + 3 + color] * aside
                lower = scan[under + color] * (1 - aside) + scan[under + 3 + color] * aside
                line.append(int(upper * (1 - below) + lower * below + 0.5))
        flat.append(line)

    return flat


def without_glare(flat):
    """Each column along the fold as light as those on either side of it are nearby, for its drawing to go on across it."""
    side, start, end = len(flat), int(GLARE[0] * CELL), int(GLARE[1] * CELL)
    beside, reach = 10, 45

    def sums(columns, color):
        total = [0]
        for line in flat: total.append(total[-1] + sum(line[column * 3 + color] for column in columns) / len(columns))
        return total

    for color in range(3):
        left, right = sums(range(start - beside, start), color), sums(range(end, end + beside), color)
        for column in range(start, end):
            here, part = sums([column], color), (column - start + 0.5) / (end - start)
            for row, line in enumerate(flat):
                low, high = max(row - reach, 0), min(row + reach, side)
                wanted = (left[high] - left[low]) * (1 - part) + (right[high] - right[low]) * part
                line[column * 3 + color] = min(int(line[column * 3 + color] * wanted / max(here[high] - here[low], 1)), 255)

    return flat


def board(folder):
    flat = without_glare(straightened(folder / "board.jpg"))
    side = len(flat)
    pixels = bytearray()
    for line in flat:
        for column in range(side): pixels += line[column * 3:column * 3 + 3] + b"\xff"

    save("tsuro", side, side + UNDER * CELL, pixels + bytes(side * UNDER * CELL * 4), 80)


def tiles(folder):
    """The 35, the back and the dragon, each with its corners cut as the real ones are, and a hair of its edge off for no paper to show."""
    corner, shown = TILE * 0.045, []
    cell = "crop=732:732:{}:{},crop=716:716:8:8"
    for at in range(36):
        turn = ",hflip,vflip" if at == 35 else ""
        shown.append(read(folder / "tiles.jpg", cell.format(at % 6 * 732, at // 6 * 732) + f",scale={TILE}:{TILE}:flags=lanczos{turn}")[2])
    shown.append(read(folder / "dragon.jpg", cell.format(0, 0) + f",scale={TILE}:{TILE}:flags=lanczos")[2])

    def solid(x, y):
        aside, below = (max(corner - min(each + 0.5, TILE - each - 0.5), 0) for each in (x, y))
        return int(255 * min(max(corner - (aside * aside + below * below) ** 0.5 + 0.5, 0), 1))

    edges = [[solid(x, y) for x in range(TILE)] for y in range(TILE)]
    pixels = bytearray(TILE * ACROSS * TILE * DOWN * 4)
    for at, tile in enumerate(shown):
        for y in range(TILE):
            start = ((at // ACROSS * TILE + y) * ACROSS * TILE + at % ACROSS * TILE) * 4
            for x in range(TILE):
                place = (y * TILE + x) * 3
                pixels[start + x * 4:start + x * 4 + 4] = tile[place:place + 3] + bytes([edges[y][x]])

    save("tsurotiles", TILE * ACROSS, TILE * DOWN, pixels, 78)


# The outline of the green stone in the photo, which nothing stands before, as an egg cut off at its foot: its middle, half its breadth, and how tall it is over and under that
EGG = (128, 312, 82, 121, 132)
FOOT = 411


def stones(folder):
    """The dragon carved in one of them, in the color of each."""
    middle, belly, half, over, under = EGG
    tall, wide = STONE, WIDE
    _, _, photo = read(folder / "stones.jpg", "scale=800:442")
    scale = (wide - 8) / (2 * half)
    pixels = bytearray(tall * len(COLORS) * tall * 4)
    lights = {}

    for y in range(tall):
        for x in range(wide):
            px, py = middle + (x + 0.5 - wide / 2) / scale, FOOT - (tall - 2 - y - 0.5) / scale
            high = over if py < belly else under
            edge = 1 - (abs((px - middle) / half) ** 2.15 + abs((py - belly) / high) ** 2.15) ** (1 / 2.15)
            solid = min(max(edge * half * scale + 0.5, 0), 1) * min(max((FOOT - py) * scale + 0.5, 0), 1)
            if solid > 0:
                at = (min(max(int(py), 0), 441) * 800 + min(max(int(px), 0), 799)) * 3
                lights[x, y] = solid, sum(photo[at:at + 3]) / 3

    usual = sorted(light for _, light in lights.values())[len(lights) // 2]
    for index, color in enumerate(COLORS):
        paint = [int(color[at:at + 2], 16) for at in (1, 3, 5)]
        for (x, y), (solid, light) in lights.items():
            shade = light / usual
            at = (y * tall * len(COLORS) + index * tall + (tall - wide) // 2 + x) * 4
            pixels[at:at + 4] = bytes([*(int(min(each * shade if shade < 1 else each + (255 - each) * min((shade - 1) * 0.55, 1), 255)) for each in paint), int(255 * solid)])

    save("tsurostones", tall * len(COLORS), tall, pixels, 90)


if __name__ == "__main__":
    with ProcessPoolExecutor() as making:
        for made in [making.submit(make, Path(sys.argv[1])) for make in (board, tiles, stones)]: made.result()
