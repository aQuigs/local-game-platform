import { h } from './dom.js';
import { SLOP, follow } from './drag.js';

// All as in the app's TubeBoard.kt, which says why, in a marble's radii

const PITCH = 35 * Math.PI / 180;
const [SIN, COS] = [Math.sin(PITCH), Math.cos(PITCH)];

// From the left, from the top, and how wide and high
const PICTURE = [-12.3, -22.7, 24.6, 39.6];
const LOGO = [-5, -22.6, 10, 3.57];
const BASE = [-12.3, 1.9, 24.6, 15];
const TUBE = [-6.4, -18.9, 12.8, 32.3];

const GLIDE = 66;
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

const pictures = {};

/** A picture once it has been read, when the tube is drawn again. */
function picture(name) {
    pictures[name] ??= Object.assign(new Image(), { src: `${name}.webp`, onload: redraw });

    return pictures[name].complete && pictures[name].naturalWidth ? pictures[name] : undefined;
}

// What is shown, how far its player has turned it, the parts of its sticks as that has them, and where its marbles were and are to be
let shown;
let turn = .35;
let parts = [];
let trip = { from: [], to: [], since: 0 };
let isDue = false;

const mix = (a, b, by) => a.map((each, at) => each + (b[at] - each) * by);
const turned = ([x, y, z], angle) => [x * Math.cos(angle) - y * Math.sin(angle), x * Math.sin(angle) + y * Math.cos(angle), z];
const seen = ([x, y, z]) => [x, -z * COS - y * SIN];
const nearness = ([, y, z]) => z * SIN - y * COS;
const isOutside = ([x, y]) => Math.hypot(x, y) > RADIUS;
const holeAt = ({ column, row }) => [Math.cos(column * 2 * Math.PI / COLUMNS) * RADIUS, Math.sin(column * 2 * Math.PI / COLUMNS) * RADIUS, .6 + row * .95];

/** A stick once the tube has been turned so far, in parts short enough to be in front of a marble or behind it, which thin toward its tips. */
function partsOf({ from, to, dye, out = 0 }, place, angle) {
    const [start, end] = [from, to].map((hole) => turned(holeAt(hole), angle));
    const across = Math.hypot(...end.map((each, at) => each - start[at]));
    const first = across / 2 - HALF + out / 100;
    const last = first + 2 * HALF;
    const at = (far) => mix(start, end, far / across);
    const thick = (far) => THICK * Math.min(1, .35 + Math.min(far - first, last - far) / TIP);
    const bends = [...Array.from({ length: LENGTHS + 1 }, (_, each) => across * each / LENGTHS), first, first + TIP, last - TIP, last];

    return [...new Set(bends)].filter((far) => far >= first && far <= last).sort((a, b) => a - b).slice(1).map((high, index, highs) => {
        const ends = [index ? highs[index - 1] : first, high];

        return { place, dye, ends: ends.map((far) => seen(at(far))), thick: ends.map(thick), middle: at((ends[0] + ends[1]) / 2) };
    });
}

/** How far a part of a stick is seen from a point. */
function apart({ ends: [[ax, ay], [bx, by]] }, [x, y]) {
    const [dx, dy] = [bx - ax, by - ay];
    const along = Math.min(Math.max(((x - ax) * dx + (y - ay) * dy) / (dx * dx + dy * dy), 0), 1);

    return Math.hypot(x - ax - dx * along, y - ay - dy * along);
}

const passed = () => Math.min((performance.now() - trip.since) / GLIDE, 1);

const marblesNow = () => trip.to.map((to, at) => (!trip.from[at] || to[2] > trip.from[at][2] + 10 ? to : mix(trip.from[at], to, passed())));

function lay() {
    const angle = shown.front * Math.PI / 2 + turn;

    parts = shown.sticks.flatMap((stick, place) => partsOf(stick, place, angle)).sort((a, b) => nearness(a.middle) - nearness(b.middle));
    redraw();
}

function draw() {
    isDue = false;
    const canvas = document.querySelector('.tube canvas');
    if (!canvas) return;

    const { dye, front, picked } = shown;
    const facing = front * Math.PI / 2;
    const pen = canvas.getContext('2d');
    pen.setTransform(FINE, 0, 0, FINE, -PICTURE[0] * FINE, -PICTURE[1] * FINE);
    pen.clearRect(...PICTURE);

    const put = (name, [x, y, wide, high], columns = 1, rows = 1, column = 0, row = 0) => {
        const image = picture(name);
        if (image) pen.drawImage(image, column * image.width / columns, row * image.height / rows, image.width / columns, image.height / rows, x, y, wide, high);
    };
    const ball = ({ at, index }) => {
        const [x, y] = seen(at);
        const look = index * 7 % 20;

        put('catseyes', [x - 1, y - 1, 2, 2], 5, 4, look % 5, Math.floor(look / 5));
    };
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

    const marbles = marblesNow().map((at, index) => ({ at, index })).filter(({ at }) => at[2] < TOP);
    const trays = marbles.filter(({ at }) => isOutside(at)).map(({ at, index }) => ({ at: turned(at, facing), index })).sort((a, b) => nearness(a.at) - nearness(b.at));
    // Each turns less the lower it has fallen, for it to come out at the tray
    const loose = marbles.filter(({ at }) => !isOutside(at)).map(({ at, index }) => ({ at: turned(at, facing + turn * Math.min(Math.max(1 - at[2] / FLOOR, 0), 1)), index }));
    const outside = parts.filter(({ middle }) => isOutside(middle));
    const inside = [
        ...parts.filter(({ middle }) => !isOutside(middle)).map((part) => [nearness(part.middle), () => rod(part)]),
        ...loose.map((marble) => [nearness(marble.at), () => ball(marble)]),
    ].sort(([a], [b]) => a - b);
    const name = `tube${dye.toLowerCase()}`;

    put('kerplunk', LOGO);
    put('tubebase', BASE, 2, 2, front % 2, Math.floor(front / 2));
    trays.filter(({ at }) => at[1] > 0).forEach(ball);
    outside.filter(({ middle }) => middle[1] > 0).forEach(rod);
    put(name, TUBE, 2);
    holes(true);
    inside.forEach(([, putIt]) => putIt());
    put(name, TUBE, 2, 1, 1);
    holes(false);
    trays.filter(({ at }) => at[1] <= 0).forEach(ball);
    outside.filter(({ middle }) => middle[1] <= 0).forEach(rod);

    if (passed() < 1) redraw();
}

function redraw() {
    if (!isDue) requestAnimationFrame(draw);
    isDue = true;
}

/** A tube in its base with the tray of `seat` in front. Dragged, it is turned for that player alone, and a click touches the stick nearest to it. */
export function tubeBoard({ label, pieces: [{ marbles, sides, dye }, ...sticks] }, seat, touch) {
    const to = marbles.map(({ x, y, z }) => [x / 100, y / 100, z / 100]);
    if (JSON.stringify(to) !== JSON.stringify(trip.to)) trip = { from: marblesNow(), to, since: performance.now() };
    shown = { dye, sticks, front: Math.max(sides.indexOf(seat), 0), picked: sticks.findIndex((_, place) => touch(place + 1)[0] === 'picked'), touch: (place) => touch(place + 1)[1]?.() };
    lay();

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
        lay();
    }, ({ type }) => {
        if (isDragged || type !== 'pointerup') return;

        const point = [(down.clientX - left) / unit + PICTURE[0], (down.clientY - top) / unit + PICTURE[1]];
        const [nearest] = parts.filter(({ middle }) => isOutside(middle)).map(({ place, ...part }) => [apart(part, point), place]).sort(([a], [b]) => a - b);
        if (nearest?.[0] < REACH / unit) shown.touch(nearest[1]);
    });
});
