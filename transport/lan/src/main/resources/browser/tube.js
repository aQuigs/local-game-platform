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
const SLID_OUT = 24;
const STRAIGHT = .7;

// How long a stick stays where it was let go of for the host to have it drawn from there, in milliseconds
const DROPPED = 1000;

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

const { glide, put, redraw } = live('.tube canvas', draw, (from, to, by) => ({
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

// The stick last slid out by a pointer, by the hole it went in at, how far by now, and whether back out of that, as the host may yet have it drawn out so
let slid;

const turned = ([x, y, z], angle) => [x * Math.cos(angle) - y * Math.sin(angle), x * Math.sin(angle) + y * Math.cos(angle), z];
const isOutside = ([x, y]) => Math.hypot(x, y) > RADIUS;
const holeAt = ({ column, row }) => [Math.cos(column * 2 * Math.PI / COLUMNS) * RADIUS, Math.sin(column * 2 * Math.PI / COLUMNS) * RADIUS, .6 + row * .95];

/** How far out a stick is drawn: as far as its host has told, or as it is slid here. */
const outOf = (hole, [told]) => (slid?.hole === hole ? Math.max(told, slid.far) * (slid.isBack ? -1 : 1) : told);

/** A stick that has come so far `out`, once the tube has been turned so far, in parts short enough to be in front of a marble or behind it, which thin toward its tips. */
function partsOf({ from, to, dye }, out, place, angle) {
    const [start, end] = [from, to].map((hole) => turned(holeAt(hole), angle));
    const across = Math.hypot(...end.map((each, at) => each - start[at]));
    const first = across / 2 - HALF + out;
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

/** How far a part of a stick is seen from a point. */
function apart({ ends: [[ax, ay], [bx, by]] }, [x, y]) {
    const [dx, dy] = [bx - ax, by - ay];
    const along = Math.min(Math.max(((x - ax) * dx + (y - ay) * dy) / (dx * dx + dy * dy), 0), 1);

    return Math.hypot(x - ax - dx * along, y - ay - dy * along);
}

function draw(pen, { marbles: all, outs }) {
    const { dye, front, picked, sticks } = shown;
    const facing = front * Math.PI / 2;
    parts = sticks.flatMap((stick, place) => partsOf(stick, outOf(holeOf(stick), outs[holeOf(stick)]), place, facing + turn)).sort((a, b) => nearness(a.middle) - nearness(b.middle));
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
    const putTube = (side) => put(pen, 'tube', TUBE, 2, 1, side, 0, PLASTICS[dye]);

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

/**
 * The end of the stick picked that a point is on, which points `out` so in the picture, and comes out by the hole it leads to unless it `isBack` out of the one it
 * went in at.
 */
function endAt(point, reach) {
    const [near] = parts.filter(({ place, middle }) => place === shown.picked && isOutside(middle)).sort((a, b) => apart(a, point) - apart(b, point));
    if (!near || apart(near, point) > reach) return undefined;

    const stick = shown.sticks[near.place];
    const [start, end] = [stick.from, stick.to].map((hole) => turned(holeAt(hole), shown.front * Math.PI / 2 + turn));
    const far = (from, to) => Math.hypot(...from.map((each, at) => each - to[at]));
    const isBack = far(near.middle, start) < far(near.middle, end);
    const [from, to] = (isBack ? [end, start] : [start, end]).map(seen);
    const across = Math.hypot(to[0] - from[0], to[1] - from[1]);

    return { hole: holeOf(stick), isBack, out: [0, 1].map((at) => (to[at] - from[at]) / across) };
}

/**
 * A tube in its base with the tray of `seat` in front. Dragged, it is turned for that player alone, and a click touches the stick nearest to it. The one that is
 * picked slides out under the pointer instead, and is pulled once it has.
 */
export function tubeBoard({ label, pieces: [{ marbles, sides, dye }, ...sticks] }, seat, touch, pull) {
    shown = { dye, sticks, front: Math.max(sides.indexOf(seat), 0), picked: sticks.findIndex((_, place) => touch(place + 1)[0]?.startsWith('picked')), touch: (place) => touch(place + 1)[1]?.(), pull };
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
    const point = [(down.clientX - left) / unit + PICTURE[0], (down.clientY - top) / unit + PICTURE[1]];
    const end = endAt(point, REACH / unit);
    let isDragged = false;
    let mine;

    follow(down, ({ clientX, clientY }) => {
        const by = [clientX - down.clientX, clientY - down.clientY].map((each) => each / unit);
        if (end && !isDragged) {
            // No farther than the pointer goes, or a slip would pull one that points nearly at its player
            const along = by[0] * end.out[0] + by[1] * end.out[1];

            if (!mine && Math.hypot(...by) * unit > SLOP && along > STRAIGHT * Math.hypot(...by)) mine = end;
            if (mine) {
                slid = Object.assign(mine, { far: Math.max(along, 0) });
                redraw();
                return;
            }
        }
        isDragged ||= Math.abs(clientX - down.clientX) > SLOP;
        if (!isDragged) return;

        turn = start + by[0] / RADIUS;
        redraw();
    }, ({ type }) => {
        if (mine) {
            const isPulled = type === 'pointerup' && mine.far * unit >= SLID_OUT && shown.pull;
            const rest = () => {
                mine.far = 0;
                redraw();
            };

            if (isPulled) {
                shown.pull();
                setTimeout(rest, DROPPED);
            } else {
                slid = undefined;
                rest();
            }
            return;
        }
        if (isDragged || type !== 'pointerup') return;

        const [nearest] = parts.filter(({ middle }) => isOutside(middle)).map(({ place, ...part }) => [apart(part, point), place]).sort(([a], [b]) => a - b);
        if (nearest?.[0] < REACH / unit) shown.touch(nearest[1]);
    });
});
