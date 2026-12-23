import { h } from './dom.js';
import { coalesced, flicked, follow } from './drag.js';
import { setDownLoud } from './heard.js';
import { live, mix } from './live.js';
import { programmed } from './shader.js';
import { ACROSS, AIM, ALL, CHANNEL, COLORS, DIGITS, DISTANT, FINE, FINER, FOCAL, HARD, HELD, HIGH, HOOP, MARBLE, MIDDLE_X, MIDDLE_Y, ON_TISSUE, PITCH, RIM, WIDE } from './tissue.js';

// All as in the app's TissueHoopBoard.kt, which says why, in centimeters from the middle of the base, to the right, away and up, and in units of the picture as TissueView has it

const [TEAL_DARK, TEAL, TEAL_LIT, TEAL_TOP] = ['#294a48', '#325f60', '#3d6b6e', '#4b7476'];
const [WHITE, WHITE_LIT, WHITE_SHADE, MORTAR, WATER, CREASE] = ['#fbe7d5', '#fff4de', '#dccbc2', 'rgba(150, 140, 125, .55)', '#d3d5cf', 'rgba(140, 127, 115, .3)'];
const GLASS = { B: ['#45547d', '#2e3d71', '#16224a'], G: ['#5b8d63', '#4c8256', '#203f24'], Y: ['#faba5e', '#f1a54b', '#8c5218'] };
const [DRY, SOAKED, SHOWS_THROUGH] = [[245, 220, 200], [178, 153, 132], .15];
const [LIGHT, SHADED, LIT] = [[-.3, -.55, .78], .66, .4];
const [BASE, BASE_UP, WATER_FROM, WATER_UP, WALL_UP, PICTURE, PICTURE_UP] = [14.4, .9, 9.4, .5, 3, 7, 1.2];
const LEGS = [90, 210, 330].map((degrees) => degrees * Math.PI / 180);
const BAND = .5;
const [ARM, ARM_WIDE, SHUT, MINE_AT_REST, OTHERS_AT_REST] = [815, 35, 10, [WIDE / 2 - 330, HIGH - 45], 40];
const [PASSES, GATHER] = [340, 700];
const [CARRIED, RISES] = [2.4, 200];
const [HARDEST, PICKS, REPORTS, AHEAD] = [4000, 45, 132, 1000];

const pitch = PITCH * Math.PI / 180;
const [eyeY, eyeZ] = [-Math.cos(pitch) * DISTANT, AIM + Math.sin(pitch) * DISTANT];

/** Where a point is seen in the picture, and how many units of it a centimeter there is across. */
function see(x, y, z) {
    const [dy, dz] = [y - eyeY, z - eyeZ];
    const k = FOCAL / (dy * Math.cos(pitch) - dz * Math.sin(pitch));

    return [MIDDLE_X + x * k, MIDDLE_Y - (dy * Math.sin(pitch) + dz * Math.cos(pitch)) * k, k];
}

/** The point so `high` up that is seen at that point of the picture. */
function underFinger([x, y], high) {
    const [across, up] = [(x - MIDDLE_X) / FOCAL, (MIDDLE_Y - y) / FOCAL];
    const far = (high - eyeZ) / (-Math.sin(pitch) + up * Math.cos(pitch));

    return [across * far, eyeY + (Math.cos(pitch) + up * Math.sin(pitch)) * far];
}

const slot = (number) => [CHANNEL * Math.cos(2 * Math.PI * number / ALL), CHANNEL * Math.sin(2 * Math.PI * number / ALL)];
const inWater = (number) => [...slot(number), WATER_UP + MARBLE * .8];
const VALUE = Object.fromEntries([...DIGITS].map((digit, at) => [digit, at]));

/** What is told at each point of the grid a centimeter apart, at each point of one twice as fine, as the app's `finer`. */
function finer(at) {
    const along = (fine, of) => (fine % 2 === 0 ? of(fine / 2) : (9 * (of((fine - 1) / 2) + of((fine + 1) / 2)) - of((fine - 3) / 2) - of((fine + 3) / 2)) / 16);
    const near = (it) => Math.min(Math.max(it, 0), ACROSS - 1);
    const rows = Array.from({ length: ACROSS }, (_, up) => Array.from({ length: FINER }, (_, across) => along(across, (it) => at(up * ACROSS + near(it)))));

    return Array.from({ length: FINER * FINER }, (_, point) => along(Math.floor(point / FINER), (it) => rows[near(it)][point % FINER]));
}

/** A tissue as it is drawn, from a tissue hoop, as the app's `sheet`. */
const sheetOf = ({ sag, wet, torn = [], marbles = [], tissues = 0 }) => ({
    sag: finer((point) => (VALUE[sag[2 * point]] * DIGITS.length + VALUE[sag[2 * point + 1]]) / FINE),
    wet: finer((point) => VALUE[wet[point]] / (DIGITS.length - 1)),
    torn: new Set(torn),
    marbles: Object.fromEntries(marbles.map(({ number, x = 0, y = 0, z = 0 }) => [number, [x / FINE, y / FINE, z / FINE]])),
    tissues,
});

const between = (from, to, by) => (from.tissues !== to.tissues ? to : {
    ...to,
    sag: mix(from.sag, to.sag, by),
    wet: mix(from.wet, to.wet, by),
    marbles: Object.fromEntries(Object.entries(to.marbles).map(([number, now]) => [number, from.marbles[number] ? mix(from.marbles[number], now, by) : now])),
});

const nearest = (x, y) => {
    const near = (at) => Math.min(Math.max(Math.round((at + HOOP) / (2 * HOOP) * (FINER - 1)), 0), FINER - 1);
    return near(y) * FINER + near(x);
};
const surface = ({ sag }, x, y) => HELD - sag[nearest(x, y)];

const eased = (by) => by * by * (3 - 2 * by);
const isIn = Array.from({ length: FINER * FINER }, (_, point) => Math.hypot(-HOOP + (point % FINER) * 2 * HOOP / (FINER - 1), -HOOP + Math.floor(point / FINER) * 2 * HOOP / (FINER - 1)) < HOOP - .05);

const { glide, gliding, picture, redraw } = live('.tissue-hoop canvas', paint, between);
const rest = gliding((from, to, by) => mix(from, to, eased(by)), PASSES);
const tip = gliding((from, to, by) => (from && to ? mix(from, to, by) : to));

// The hoop as its host shows it, the tweezers as they are shown or as this page's player holds them, the tissue before a fresh one and since when, and
// how to say and hear what this page's player does with them
let shows;
let tweezers;
let held;
let gone;
let since = 0;
let offer;

function paint(pen, sheet) {
    if (!sheet || !shows) return;
    const fresh = gone ? Math.min((performance.now() - since) / GATHER, 1) : 1;
    if (fresh < 1) redraw();

    pen.setTransform(pen.canvas.width / WIDE, 0, 0, pen.canvas.width / WIDE, 0, 0);
    pen.clearRect(0, 0, WIDE, HIGH);
    toy(pen, sheet, fresh);
    hoopFront(pen);
    const carried = tweezers.marble != null && tweezers.drop == null ? tweezers.marble : undefined;
    drawTweezers(pen, tip.now() ?? rest.now(), rest.now(), carried);
}

/** Draws a path through the points, closed if it is a shape, and fills it, as the app's `shape`. */
function shape(pen, points, fill, isShape = true) {
    pen.beginPath();
    points.forEach(([x, y], at) => (at ? pen.lineTo(x, y) : pen.moveTo(x, y)));
    if (isShape) pen.closePath();
    if (fill) {
        pen.fillStyle = fill;
        pen.fill('evenodd');
    }
}

const ring = (radius, high, from = 0, to = 2 * Math.PI, steps = 72) => Array.from({ length: steps + 1 }, (_, step) => from + (to - from) * step / steps).map((angle) => see(radius * Math.cos(angle), radius * Math.sin(angle), high));
const band = (pen, radius, from, to, around, fill) => shape(pen, [...ring(radius, to, ...around, 48), ...ring(radius, from, ...around, 48).reverse()], fill);
const annulus = (pen, inner, outer, high, fill) => shape(pen, [...ring(outer, high), ...ring(inner, high).reverse()], fill);
const legAt = (angle, out, aside, high) => see(out * Math.cos(angle) - aside * Math.sin(angle), out * Math.sin(angle) + aside * Math.cos(angle), high);
const FRONT = [-Math.PI, 0];
const BACK = [0, Math.PI];

function marble(pen, number, [x, y, z]) {
    const [sx, sy, k] = see(x, y, z);
    const radius = MARBLE * k;
    const [lit, glass, shade] = GLASS[COLORS[number]];
    const light = pen.createRadialGradient(sx - radius * .35, sy - radius * .4, 0, sx - radius * .35, sy - radius * .4, radius * 1.25);

    [[0, lit], [.45, glass], [1, shade]].forEach(([at, color]) => light.addColorStop(at, color));
    pen.fillStyle = light;
    pen.beginPath();
    pen.arc(sx, sy, radius, 0, 2 * Math.PI);
    pen.fill();
    pen.fillStyle = 'rgba(255, 255, 255, .7)';
    pen.beginPath();
    pen.ellipse(sx - radius * .38, sy - radius * .42, radius * .2, radius * .13, -34 * Math.PI / 180, 0, 2 * Math.PI);
    pen.fill();
}

function toy(pen, sheet, fresh) {
    const by = eased(fresh);
    const gathering = Object.fromEntries(Object.entries(gone?.marbles ?? {}).map(([number, [x, y, z]]) => {
        const [toX, toY, toZ] = inWater(+number);
        return [number, [x + (toX - x) * by, y + (toY - y) * by, z + (toZ - z) * by + Math.sin(by * Math.PI) * 4]];
    }));
    const out = { ...gathering, ...sheet.marbles };
    const carried = tweezers.marble != null && tweezers.drop == null ? tweezers.marble : undefined;
    const water = Object.fromEntries(Array.from({ length: ALL }, (_, number) => number).filter((number) => !(number in out) && number !== carried).map((number) => [number, inWater(number)]));
    const all = Object.entries({ ...out, ...water }).map(([number, at]) => [+number, at]);
    const low = all.filter(([, [, , z]]) => z < WALL_UP + 2 * MARBLE);
    const high = all.filter(([, [, , z]]) => z >= WALL_UP + 2 * MARBLE);
    const under = high.filter(([number, [x, y, z]]) => !(number in gathering) && z < surface(sheet, x, y));
    const over = high.filter((each) => !under.includes(each));
    const drawn = (marbles) => [...marbles].sort(([, a], [, b]) => b[1] - a[1]).forEach(([number, at]) => marble(pen, number, at));
    const inChannel = ([, [x, y]]) => Math.hypot(x, y) > WATER_FROM;

    const [cx, cy] = see(0, 0, 0);
    pen.fillStyle = 'rgba(0, 0, 0, .25)';
    pen.beginPath();
    pen.ellipse(cx + 11, cy + 18, 500, 352, 0, 0, 2 * Math.PI);
    pen.fill();
    band(pen, BASE, 0, BASE_UP, FRONT, WHITE_SHADE);
    for (const angle of LEGS) shape(pen, [[12.8, -1], [15.2, -1], [15.2, 1], [12.8, 1]].map(([out, side]) => legAt(angle, out, side * 1.4, BASE_UP)), WHITE);
    annulus(pen, WATER_FROM + 3, BASE, BASE_UP, WHITE);
    annulus(pen, WATER_FROM, WATER_FROM + 3, WATER_UP, WATER);
    drawn(low.filter((each) => each[1][1] > 0 && inChannel(each)));

    const [mx, my] = see(0, 0, PICTURE_UP);
    const [across, away] = [see(PICTURE, 0, PICTURE_UP)[0] - mx, my - see(0, PICTURE, PICTURE_UP)[1]];
    const disk = picture('thinice_picture');
    if (disk) {
        pen.save();
        pen.beginPath();
        pen.ellipse(mx, my, across, away, 0, 0, 2 * Math.PI);
        pen.clip();
        pen.drawImage(disk, mx - across, my - away, 2 * across, 2 * away);
        pen.restore();
    }
    drawn(low.filter((each) => !inChannel(each)));
    band(pen, PICTURE, PICTURE_UP, WALL_UP, BACK, WHITE_SHADE);
    annulus(pen, PICTURE, WATER_FROM, WALL_UP, WHITE);
    band(pen, WATER_FROM, WATER_UP, WALL_UP, FRONT, WHITE_LIT);
    pen.strokeStyle = MORTAR;
    pen.lineWidth = 1.2;
    for (const row of [0, 1]) {
        const from = WATER_UP + row * 1.25;
        shape(pen, ring(WATER_FROM, from + 1.25, ...FRONT, 36), undefined, false);
        pen.stroke();
        for (let block = 0; block < 18; block++) {
            const angle = -Math.PI + (block + row * .5) * Math.PI / 18;
            shape(pen, [see(WATER_FROM * Math.cos(angle), WATER_FROM * Math.sin(angle), from), see(WATER_FROM * Math.cos(angle), WATER_FROM * Math.sin(angle), from + 1.25)], undefined, false);
            pen.stroke();
        }
    }
    drawn(low.filter((each) => each[1][1] <= 0 && inChannel(each)));

    leg(pen, LEGS[0]);
    drawn(under);
    leg(pen, LEGS[1]);
    leg(pen, LEGS[2]);
    if (gone) tissue(pen, gone, 1 - fresh);
    tissue(pen, sheet, fresh);
    creases(pen, sheet);
    for (const [, [x, y, z]] of over) {
        const [sx, sy, k] = see(x, y, z - MARBLE + .05);
        pen.fillStyle = 'rgba(60, 60, 55, .28)';
        pen.beginPath();
        pen.ellipse(sx + 3, sy + 2, MARBLE * k * 1.05, MARBLE * k * .62, 0, 0, 2 * Math.PI);
        pen.fill();
    }
    drawn(over);
}

function leg(pen, angle) {
    const side = Math.sin(angle) < 0 && Math.cos(angle) > 0 ? -1.05 : 1.05;
    const face = (depth, aside) => [legAt(angle, 13.6 + depth, aside, BASE_UP), legAt(angle, 11.4 + depth, aside, HELD - .4)];
    const outside = [...face(0, -1.05), ...face(0, 1.05).reverse()];
    const light = pen.createLinearGradient(outside[0][0], outside[0][1], outside[3][0], outside[3][1]);

    shape(pen, [...face(0, side), ...face(-1.1, side).reverse()], TEAL_DARK);
    [[0, TEAL_DARK], [.45, TEAL_TOP], [1, TEAL]].forEach(([at, color]) => light.addColorStop(at, color));
    shape(pen, outside, light);
}

function hoopFront(pen) {
    band(pen, HOOP, HELD, HELD + BAND, BACK, TEAL_DARK);
    annulus(pen, HOOP, RIM, HELD + BAND, TEAL_LIT);
    pen.strokeStyle = TEAL_TOP;
    pen.lineWidth = 2;
    shape(pen, ring((HOOP + RIM) / 2, HELD + BAND), undefined, false);
    pen.stroke();
    band(pen, RIM, HELD - .5, HELD + BAND, FRONT, TEAL);
    band(pen, RIM, HELD - .5, HELD - .3, FRONT, TEAL_DARK);
    // The white tab that hangs from the front of the hoop
    shape(pen, [see(-1.5, -RIM, HELD - .5), see(1.5, -RIM, HELD - .5), see(1, -RIM + .3, HELD - 2), see(-1, -RIM + .3, HELD - 2)], WHITE_SHADE);
}

/** The two folds the tissue came with, as the app's `creases`. */
function creases(pen, sheet) {
    pen.strokeStyle = CREASE;
    pen.lineWidth = 1.5;
    for (const fold of [0, 1]) {
        const angle = sheet.tissues * 1.1 + fold * Math.PI / 2;
        let isDrawing = false;

        pen.beginPath();
        for (let step = 0; step <= 76; step++) {
            const along = -HOOP + .5 + step * .25;
            const [x, y] = [along * Math.cos(angle), along * Math.sin(angle)];
            if (sheet.torn.has(nearest(x, y))) {
                isDrawing = false;
                continue;
            }
            const [sx, sy] = see(x, y, surface(sheet, x, y) + .02);
            if (isDrawing) pen.lineTo(sx, sy);
            else pen.moveTo(sx, sy);
            isDrawing = true;
        }
        pen.stroke();
    }
}

// The tissue is drawn by the graphics card as one sheet of triangles, as the app's drawVertices draws it, on a canvas of its own laid over the picture
const sheetCanvas = document.createElement('canvas');
const mesh = () => {
    const gl = sheetCanvas.getContext('webgl', { premultipliedAlpha: true });
    return gl && programmed(gl,
        'attribute vec2 spot; attribute vec4 tint; uniform vec2 size; varying vec4 shade; void main() { gl_Position = vec4(spot.x / size.x * 2.0 - 1.0, 1.0 - spot.y / size.y * 2.0, 0.0, 1.0); shade = tint; }',
        'varying vec4 shade; void main() { gl_FragColor = vec4(shade.rgb * shade.a, shade.a); }',
        (program) => {
            const buffer = (name, each) => {
                const made = gl.createBuffer();
                gl.bindBuffer(gl.ARRAY_BUFFER, made);
                gl.enableVertexAttribArray(gl.getAttribLocation(program, name));
                gl.vertexAttribPointer(gl.getAttribLocation(program, name), each, gl.FLOAT, false, 0, 0);
                return made;
            };
            gl.enable(gl.BLEND);
            gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_ALPHA);

            return { gl, spots: buffer('spot', 2), tints: buffer('tint', 4), triangles: gl.createBuffer(), size: gl.getUniformLocation(program, 'size') };
        }, redraw);
};

/** The two triangles of each square of the mesh, split one way or the other here and there, so a tear's edge runs ragged rather than along the grid. */
const HALVES = [[0, 1, 2, 0, 2, 3], [0, 1, 3, 1, 2, 3]];

/** The tissue from the far side to the near one, lit by how it slopes, darker and more see-through where wet, with none where torn, so `shown`, as the app's `tissue`. */
function tissue(pen, sheet, shown) {
    const drawn = shown > 0 && mesh();
    if (!drawn) return;
    const { gl, spots, tints, triangles, size } = drawn;
    const apart = 2 * HOOP / (FINER - 1);
    const high = (across, up) => (across >= 0 && across < FINER && up >= 0 && up < FINER && isIn[up * FINER + across] ? HELD - sheet.sag[up * FINER + across] : HELD);
    const [seen, colors] = [new Float32Array(2 * FINER * FINER), new Float32Array(4 * FINER * FINER)];

    for (let point = 0; point < FINER * FINER; point++) {
        const [across, up] = [point % FINER, Math.floor(point / FINER)];
        const [x, y] = [-HOOP + across * apart, -HOOP + up * apart];
        const out = Math.hypot(x, y);
        seen.set((isIn[point] ? see(x, y, high(across, up)) : see(x * HOOP / out, y * HOOP / out, HELD)).slice(0, 2), 2 * point);

        const slope = [(high(across + 1, up) - high(across - 1, up)) / (2 * apart), (high(across, up + 1) - high(across, up - 1)) / (2 * apart)];
        const lit = (-slope[0] * LIGHT[0] - slope[1] * LIGHT[1] + LIGHT[2]) / Math.hypot(slope[0], slope[1], 1);
        const wet = Math.min(1, sheet.wet[point] * 1.4);
        const light = SHADED + LIT * Math.max(0, lit);
        colors.set([...DRY.map((dry, at) => Math.min(1, (dry + (SOAKED[at] - dry) * wet) / 255 * light)), (1 - SHOWS_THROUGH * wet) * shown], 4 * point);
    }

    const corners = [];
    for (let up = FINER - 2; up >= 0; up--) {
        for (let across = 0; across < FINER - 1; across++) {
            const four = [up * FINER + across, up * FINER + across + 1, (up + 1) * FINER + across + 1, (up + 1) * FINER + across];
            if (!four.some((point) => isIn[point])) continue;
            const halves = HALVES[(across * 31 + up * 17) % 3 === 0 ? 1 : 0];
            for (const half of [halves.slice(0, 3), halves.slice(3)]) {
                const three = half.map((corner) => four[corner]);
                if (!three.some((point) => sheet.torn.has(point))) corners.push(...three);
            }
        }
    }

    [sheetCanvas.width, sheetCanvas.height] = [pen.canvas.width, pen.canvas.height];
    gl.viewport(0, 0, sheetCanvas.width, sheetCanvas.height);
    gl.clearColor(0, 0, 0, 0);
    gl.clear(gl.COLOR_BUFFER_BIT);
    gl.uniform2f(size, WIDE, HIGH);
    gl.bindBuffer(gl.ARRAY_BUFFER, spots);
    gl.bufferData(gl.ARRAY_BUFFER, seen, gl.DYNAMIC_DRAW);
    gl.bindBuffer(gl.ARRAY_BUFFER, tints);
    gl.bufferData(gl.ARRAY_BUFFER, colors, gl.DYNAMIC_DRAW);
    gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, triangles);
    gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, new Uint16Array(corners), gl.DYNAMIC_DRAW);
    gl.drawElements(gl.TRIANGLES, corners.length, gl.UNSIGNED_SHORT, 0);

    pen.save();
    pen.setTransform(1, 0, 0, 1, 0, 0);
    pen.drawImage(sheetCanvas, 0, 0);
    pen.restore();
}

function drawTweezers(pen, [x, y], restAt, carried) {
    const tail = [restAt[0] + ARM / 2, restAt[1]];
    const angle = x === restAt[0] && y === restAt[1] ? 0 : Math.atan2(tail[1] - y, tail[0] - x);
    const across = MARBLE * see(0, 0, HELD)[2];
    const open = carried === undefined ? SHUT : 2 * across;
    const sticker = picture('thinice_sticker');

    if (carried !== undefined) {
        const [lit, glass, shade] = GLASS[COLORS[carried]];
        const light = pen.createRadialGradient(x - across * .35, y - across * .4, 0, x - across * .35, y - across * .4, across * 1.25);
        [[0, lit], [.45, glass], [1, shade]].forEach(([at, color]) => light.addColorStop(at, color));
        pen.fillStyle = light;
        pen.beginPath();
        pen.arc(x, y, across, 0, 2 * Math.PI);
        pen.fill();
    }
    pen.save();
    pen.translate(x, y);
    pen.rotate(angle);
    if (x !== restAt[0] || y !== restAt[1]) {
        pen.fillStyle = 'rgba(0, 0, 0, .2)';
        pen.beginPath();
        pen.roundRect(16, 22 - ARM_WIDE - open / 2, ARM, 2 * ARM_WIDE + open, 14);
        pen.fill();
    }
    for (const side of [1, -1]) {
        pen.save();
        pen.translate(-6, side * (open / 2 + ARM_WIDE / 2));
        pen.rotate(-Math.atan2(side * open / 2, ARM));
        pen.fillStyle = side < 0 ? '#f8f6f0' : '#e6e1d6';
        pen.beginPath();
        pen.roundRect(0, -ARM_WIDE / 2, ARM, ARM_WIDE, 13);
        pen.fill();
        pen.strokeStyle = 'rgba(0, 0, 0, .28)';
        pen.lineWidth = 1.5;
        pen.stroke();
        if (side < 0 && sticker) pen.drawImage(sticker, 14, 6, 600, 72, 48, -ARM_WIDE / 2 + 4, ARM - 110, ARM_WIDE - 8);
        pen.restore();
    }
    pen.restore();
}

/** Where tweezers lie while nobody carries a marble with them, as the app's `restOf`. */
function restOf(holder, seat, players) {
    if (holder === seat) return MINE_AT_REST;
    const others = seat === undefined ? players.map((_, at) => at) : players.map((_, at) => (seat + 1 + at) % players.length).slice(0, -1);
    const x = WIDE * (Math.max(others.indexOf(holder), 0) + .5) / Math.max(others.length, 1) - ARM / 2;

    return [Math.min(Math.max(x, 10), WIDE - ARM - 10), OTHERS_AT_REST];
}

function show() {
    const carrying = tweezers.marble != null && tweezers.drop == null;
    tip.glide(carrying ? see((tweezers.x ?? 0) / FINE, (tweezers.y ?? 0) / FINE, (tweezers.z ?? 0) / FINE).slice(0, 2) : undefined, held ? 0 : 2 * 66);
    redraw();
}

/**
 * The toy as its pile has it, as the app's TissueHoopBoard has it. While `hold` is offered to this page's seat, a pointer that comes down on a marble in
 * the water picks it up, carries it over the tissue and lets go of it there, as hard as it was still moving, which this page shows and hears at once.
 */
export function tissueHoop({ label, pieces: [said, hoop] }, seat, players, hold, act) {
    if (shows && (hoop.tissues ?? 0) !== (shows.tissues ?? 0)) [gone, since] = [sheetOf(shows), performance.now()];
    if (performance.now() - since > GATHER) gone = undefined;
    shows = hoop;
    tweezers = held ?? said;
    offer = hold && { hold, act, said };
    rest.glide(restOf(said.seat ?? 0, seat, players));
    glide(sheetOf(hoop));
    show();

    return h('div', { class: 'tissue-hoop live', role: 'img', 'aria-label': label }, h('canvas', { width: WIDE, height: HIGH }));
}

addEventListener('pointerdown', (down) => {
    const canvas = down.target.closest?.('.tissue-hoop canvas');
    if (!canvas || !offer || down.button) return;

    const { left, top, width } = canvas.getBoundingClientRect();
    const at = ({ clientX, clientY }) => [(clientX - left) * WIDE / width, (clientY - top) * WIDE / width];
    const inHand = new Set((shows.marbles ?? []).map(({ number }) => number));
    const distance = (number) => Math.hypot(see(...inWater(number))[0] - at(down)[0], see(...inWater(number))[1] - at(down)[1]);
    const near = Array.from({ length: ALL }, (_, number) => number).filter((number) => !inHand.has(number)).sort((a, b) => distance(a) - distance(b))[0];
    if (near === undefined || distance(near) >= PICKS) return;

    down.preventDefault();
    const { hold, act, said } = offer;
    const [x, y] = slot(near);
    const gripped = { type: 'tweezers', seat: said.seat ?? 0, x: Math.round(x * FINE), y: Math.round(y * FINE), z: Math.round((WATER_UP + MARBLE) * FINE), marble: near, grips: (said.grips ?? 0) + 1 };
    const carried = (point, time) => {
        const high = HELD + MARBLE + CARRIED * Math.min((time - down.timeStamp) / RISES, 1);
        const [cx, cy] = underFinger(point, high);
        return { ...gripped, x: Math.round(cx * FINE), y: Math.round(cy * FINE), z: Math.round(high * FINE) };
    };
    const hand = (now) => {
        held = tweezers = now;
        show();
    };
    const trail = [[down.timeStamp, ...at(down)]];
    let told = down.timeStamp;

    hand(gripped);
    act.hear('TWEEZERS_GRIPPED');
    act.play({ ...hold, held: gripped });
    follow(down, (move) => {
        for (const each of coalesced(move)) trail.push([each.timeStamp, ...at(each)]);
        hand(carried(at(move), move.timeStamp));
        if (move.timeStamp - told >= REPORTS) {
            act.play({ ...hold, held: tweezers });
            told = move.timeStamp;
        }
    }, (up) => {
        // A pointer that rests tells of nothing until it is lifted, and so sets its marble down still
        const [, ...point] = trail.at(-1);
        trail.push([up.timeStamp, ...point]);
        const drop = up.type === 'pointerup' ? Math.min(Math.max(Math.round(Math.hypot(...flicked(trail)) / HARDEST * HARD), 0), HARD) : 0;
        const letGo = { ...carried(point, up.timeStamp), drop, tick: shows.tick ?? 0 };

        hand(letGo);
        if (Math.hypot(letGo.x, letGo.y) <= ON_TISSUE * FINE) act.hear('MARBLE_SET_DOWN', setDownLoud(drop));
        act.play({ ...hold, held: letGo });
        setTimeout(() => {
            if (held === letGo) held = undefined;
        }, AHEAD);
    });
});
