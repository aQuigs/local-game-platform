import { h } from './dom.js';
import { SLOP, follow } from './drag.js';
import { PLASTICS, TUBE_LOOKS } from './glass.js';
import { clamp, live, mix, tilt } from './live.js';
import { made, marblesDrawn } from './marbles.js';
import { spinBetween, spunBetween } from './spin.js';

// All as in the app's TubeBoard.kt, which says why, in a marble's radii

const { cos: COS, seen, nearness, straightOn } = tilt(35);

// From the left, from the top, and how wide and high
const PICTURE = [-12.3, -22.7, 24.6, 39.6];
const LOGO = [-5, -22.6, 10, 3.57];
const BASE = [-12.3, 1.9, 24.6, 15];
const TUBE = [-6.4, -18.9, 12.8, 32.3];

const LENGTHS = 8;
const TIP = 2;
const REACH = 28;

// As in Tube.kt
const TOP = 24;
const FLOOR = -10.8;
const COLUMNS = 40;
const ROWS = 5;
const RADIUS = 5.3;
const THICK = .19;
const HALF = 11.5;

const INKS = { RED: ['#8f1218', '#e8262b', '#ff8f86'], YELLOW: ['#a87c00', '#f7d017', '#fff2a0'] };

// How many pixels to each, on a canvas that is shown smaller
const FINE = 40;

const { glide, picture, put, redraw } = live('.tube canvas', draw, (from, to, by) => ({
    // One that goes back up is there at once
    marbles: to.marbles.map((marble, index) => {
        const was = from.marbles[index];
        return marble.at[2] > was.at[2] + 10 ? marble : { at: mix(was.at, marble.at, by), turned: spunBetween(was, marble, by), spin: spinBetween(was, marble, by) };
    }),
    outs: Object.fromEntries(Object.entries(to.outs).map(([hole, out]) => [hole, mix(from.outs[hole] ?? out, out, by)])),
}));

// What is shown, how far its player has turned it, and the parts of its sticks as they were last drawn
let shown;
let turn = .35;
let parts = [];

const turned = ([x, y, z], angle) => [x * Math.cos(angle) - y * Math.sin(angle), x * Math.sin(angle) + y * Math.cos(angle), z];
const isOutside = ([x, y]) => Math.hypot(x, y) > RADIUS;
const holeAt = ({ column, row }) => [Math.cos(column * 2 * Math.PI / COLUMNS) * RADIUS, Math.sin(column * 2 * Math.PI / COLUMNS) * RADIUS, .6 + row * .95];

/** A stick that has come so far `out`, once the tube has been turned so far, in parts short enough to be in front of a marble or behind it, which thin toward its tips. */
function partsOf({ from, to, dye }, out, place, angle) {
    const [start, end] = [from, to].map((hole) => turned(holeAt(hole), angle));
    const across = Math.hypot(...end.map((each, at) => each - start[at]));
    const first = across / 2 - HALF + out[0];
    const last = first + 2 * HALF;
    const at = (far) => mix(start, end, far / across);
    const thick = (far) => THICK * Math.min(1, .35 + Math.min(far - first, last - far) / TIP);
    const bends = [...Array.from({ length: LENGTHS + 1 }, (_, each) => across * each / LENGTHS), first, first + TIP, last - TIP, last];

    return [...new Set(bends)].filter((far) => far >= first && far <= last).sort((a, b) => a - b).slice(1).map((high, index, highs) => {
        const ends = [index ? highs[index - 1] : first, high];

        return { place, dye, ends: ends.map((far) => seen(at(far))), thick: ends.map(thick), middle: at((ends[0] + ends[1]) / 2) };
    });
}

const holeOf = ({ from }) => JSON.stringify(from);

const tubes = {};

/** The back and the front of a tube in the plastic of `dye`, once their picture has been read. Turned into it here, since Safari's canvas has no filters. */
function tubeOf(dye) {
    const image = picture('tube');
    const by = PLASTICS[dye];
    if (!image || !by) return image;
    if (tubes[dye]) return tubes[dye];

    const { width, height } = image;
    const canvas = h('canvas', { width, height });
    const pen = canvas.getContext('2d');
    pen.drawImage(image, 0, 0);
    const pixels = pen.getImageData(0, 0, width, height);
    const { data } = pixels;

    for (let at = 0; at < data.length; at += 4) {
        const red = data[at];
        const green = data[at + 1];
        const blue = data[at + 2];
        const opacity = data[at + 3];
        if (!opacity) continue;

        for (let way = 0; way < 4; way++) data[at + way] = by[way * 5] * red + by[way * 5 + 1] * green + by[way * 5 + 2] * blue + by[way * 5 + 3] * opacity + by[way * 5 + 4];
    }

    pen.putImageData(pixels, 0, 0);
    return tubes[dye] = canvas;
}

/** How far a part of a stick is seen from a point. */
function apart({ ends: [[ax, ay], [bx, by]] }, [x, y]) {
    const [dx, dy] = [bx - ax, by - ay];
    const along = Math.min(Math.max(((x - ax) * dx + (y - ay) * dy) / (dx * dx + dy * dy), 0), 1);

    return Math.hypot(x - ax - dx * along, y - ay - dy * along);
}

function draw(pen, { marbles: all, outs }) {
    const { dye, front, picked, sticks } = shown;
    const facing = front * Math.PI / 2;
    parts = sticks.flatMap((stick, place) => partsOf(stick, outs[holeOf(stick)], place, facing + turn)).sort((a, b) => nearness(a.middle) - nearness(b.middle));
    pen.setTransform(FINE, 0, 0, FINE, -PICTURE[0] * FINE, -PICTURE[1] * FINE);
    pen.clearRect(...PICTURE);

    const ball = (marble) => putMarble(pen, marble, seen(marble.at), 1 / FINE);
    const rod = ({ place, dye: ink, ends: [[ax, ay], [bx, by]], thick: [thick, thin] }) => {
        const length = Math.max(Math.hypot(bx - ax, by - ay), 1e-3);
        const [dx, dy] = [(bx - ax) / length, (by - ay) / length];
        // To the side that the light comes from, above
        const [ux, uy] = dx > 0 ? [dy, -dx] : [-dy, dx];
        // A little into the next, for no gap to show between them
        const a = (up) => [ax - dx * .03 + ux * up, ay - dy * .03 + uy * up];
        const b = (up) => [bx + dx * .03 + ux * up, by + dy * .03 + uy * up];
        const strip = (low, high, color) => {
            pen.fillStyle = color;
            pen.beginPath();
            for (const corner of [a(low * thick), b(low * thin), b(high * thin), a(high * thick)]) pen.lineTo(...corner);
            pen.fill();
        };
        const [edge, side, shine] = INKS[ink] ?? INKS.YELLOW;

        if (place === picked) strip(-2.1, 2.1, '#fff');
        strip(-1, 1, edge);
        strip(-.62, 1, side);
        strip(.3, .62, shine);
    };
    const holes = (isBehind) => {
        for (let column = 0; column < COLUMNS; column++) {
            const [x, y] = turned(holeAt({ column, row: 0 }), facing + turn);
            if (y > 0 !== isBehind) continue;

            for (let row = 0; row < ROWS; row++) {
                const [across, down] = seen([x, y, holeAt({ column, row })[2]]);
                for (const [by, ink] of isBehind ? [[0, '#262c3c4d']] : [[.07, '#ffffff80'], [0, '#262c3c80']]) {
                    pen.fillStyle = ink;
                    pen.beginPath();
                    pen.ellipse(across, down + by, .27 * Math.abs(y) / RADIUS, .27 * COS, 0, 0, 7);
                    pen.fill();
                }
            }
        }
    };

    const looks = made(TUBE_LOOKS);
    const marbles = all.flatMap((marble, index) => {
        const { at } = marble;
        // Each turns less the lower it has fallen, for it to come out at the tray
        const angle = facing + (isOutside(at) ? 0 : turn * clamp(1 - at[2] / FLOOR, 0, 1));

        return at[2] < TOP ? [{ at: turned(at, angle), look: looks[index % looks.length], spun: marble, radius: FINE, seen: (way) => straightOn(turned(way, angle)) }] : [];
    }).sort((a, b) => nearness(a.at) - nearness(b.at));
    const putMarble = marblesDrawn(marbles, redraw);
    const [trays, loose] = [true, false].map((isOut) => marbles.filter(({ at }) => isOutside(at) === isOut));
    const outside = parts.filter(({ middle }) => isOutside(middle));
    const inside = [
        ...parts.filter(({ middle }) => !isOutside(middle)).map((part) => [nearness(part.middle), () => rod(part)]),
        ...loose.map((marble) => [nearness(marble.at), () => ball(marble)]),
    ].sort(([a], [b]) => a - b);
    const tube = tubeOf(dye);
    const putTube = (side) => tube && pen.drawImage(tube, side * tube.width / 2, 0, tube.width / 2, tube.height, ...TUBE);

    put(pen, 'kerplunk', LOGO);
    put(pen, 'tubebase', BASE, 2, 2, front % 2, Math.floor(front / 2));
    trays.filter(({ at }) => at[1] > 0).forEach(ball);
    outside.filter(({ middle }) => middle[1] > 0).forEach(rod);
    putTube(0);
    holes(true);
    inside.forEach(([, putIt]) => putIt());
    putTube(1);
    holes(false);
    trays.filter(({ at }) => at[1] <= 0).forEach(ball);
    put(pen, 'tuberim', BASE);
    outside.filter(({ middle }) => middle[1] <= 0).forEach(rod);
}

/** A tube in its base with the tray of `seat` in front. Dragged, it is turned for that player alone, and a click touches the stick nearest to it. */
export function tubeBoard({ label, pieces: [{ marbles, sides, dye }, ...sticks] }, seat, touch) {
    shown = { dye, sticks, front: Math.max(sides.indexOf(seat), 0), picked: sticks.findIndex((_, place) => touch(place + 1)[0] === 'picked'), touch: (place) => touch(place + 1)[1]?.() };
    glide({ marbles: marbles.map(({ x, y, z, ...spun }) => ({ ...spun, at: [x / 100, y / 100, z / 100] })), outs: Object.fromEntries(sticks.map((stick) => [holeOf(stick), [(stick.out ?? 0) / 100]])) });

    return h('div', { class: 'tube live', role: 'img', 'aria-label': label }, h('canvas', { width: PICTURE[2] * FINE, height: PICTURE[3] * FINE }));
}

addEventListener('pointerdown', (down) => {
    const canvas = down.target.closest?.('.tube canvas');
    if (!canvas) return;

    down.preventDefault();
    const { left, top, width } = canvas.getBoundingClientRect();
    const unit = width / PICTURE[2];
    const start = turn;
    let isDragged = false;

    follow(down, ({ clientX }) => {
        isDragged ||= Math.abs(clientX - down.clientX) > SLOP;
        if (!isDragged) return;

        turn = start + (clientX - down.clientX) / unit / RADIUS;
        redraw();
    }, ({ type }) => {
        if (isDragged || type !== 'pointerup') return;

        const point = [(down.clientX - left) / unit + PICTURE[0], (down.clientY - top) / unit + PICTURE[1]];
        const [nearest] = parts.filter(({ middle }) => isOutside(middle)).map(({ place, ...part }) => [apart(part, point), place]).sort(([a], [b]) => a - b);
        if (nearest?.[0] < REACH / unit) shown.touch(nearest[1]);
    });
});
