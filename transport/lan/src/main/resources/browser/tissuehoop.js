import { h } from './dom.js';
import { coalesced, flicked, follow } from './drag.js';
import { clamp, eased, GLIDE, lerp, live, minus, mix, mod, outline, uneven } from './live.js';
import { programmed } from './shader.js';
import { ACROSS, AIM, ALL, CHANNEL, COLORS, DIGITS, DISTANT, FINE, FINER, FOCAL, HARD, HELD, HIGH, HOOP, MARBLE, MIDDLE_X, MIDDLE_Y, ON_TISSUE, PITCH, RIM, WIDE } from './tissue.js';

// All as in the app's TissueHoopBoard.kt, which says why, in centimeters from the middle of the base, to the right, away and up, and in units of the picture as TissueView has it

const [TEAL_DARK, TEAL, TEAL_LIT, TEAL_TOP] = ['#2e646a', '#468c92', '#60aaae', '#78bec0'];
const [WHITE, WHITE_LIT, WHITE_SHADE, MORTAR, WATER, CREASE] = ['#f0efeb', '#fbfaf7', '#cdcdc9', 'rgba(120, 124, 128, .45)', '#c9d4d6', 'rgba(140, 140, 138, .3)'];
const GLASS = { B: ['#5c78d6', '#2a4aae', '#111e5c'], G: ['#79be7e', '#3e8a4e', '#173f1f'], Y: ['#fad86a', '#ebb43e', '#8f6114'] };
const [DRY, SOAKED, SHOWS_THROUGH] = [[247, 246, 242].map((part) => part / 255), [150, 152, 148].map((part) => part / 255), .12];
const [SLIT, CURL, CURLED] = [.5, .35, .72];
const [RIDGES, FROM, RIDGE_STEP, LENGTH, RIDGE, RIDGED] = [56, 1.5, .25, 40, [[50, 52, 50], [244, 244, 240]].map((color) => color.map((part) => part / 255)), [.14, .2]];
const UNDER = 'rgba(20, 28, 28, .55)';
const [LIGHT, SHADED, LIT] = [[-.3, -.55, .78], .66, .4];
const [BASE, BASE_UP, WATER_FROM, WATER_UP, WALL_UP, PICTURE, PICTURE_UP] = [14.4, .9, 9.4, .5, 3, 7, 1.2];
const [AFLOAT, BAND] = [WATER_UP + MARBLE * .8, .5];
const [ARM, ARM_WIDE, SHUT, MINE_AT_REST, OTHERS_AT_REST] = [815, 35, 10, [WIDE / 2 - 330, HIGH - 45], 40];
const [PASSES, GATHER] = [340, 700];
// How far above the picture the tweezers of a player there may reach, where the canvas goes on over what is above the board as the app draws there
const ABOVE = 500;
const [CARRIED, RISES] = [2.4, 200];
const [HARDEST, PICKS, REPORTS] = [4000, 45, 2 * GLIDE];

const [sinPitch, cosPitch] = [Math.sin(PITCH * Math.PI / 180), Math.cos(PITCH * Math.PI / 180)];
const [eyeY, eyeZ] = [-cosPitch * DISTANT, AIM + sinPitch * DISTANT];

/** How many units of the picture a centimeter is seen as across, so far away and up. */
const scale = (y, z) => FOCAL / ((y - eyeY) * cosPitch - (z - eyeZ) * sinPitch);

/** Where a point is seen in the picture, as the `camera` in live.js would have it, but of so many points a frame that each may make only what it gives. */
function see(x, y, z) {
    const k = scale(y, z);
    return [MIDDLE_X + x * k, MIDDLE_Y - ((y - eyeY) * sinPitch + (z - eyeZ) * cosPitch) * k];
}

/** How large the radius of a marble there is seen. */
const radius = ([, y, z]) => MARBLE * scale(y, z);

/** The point so `high` up that is seen at that point of the picture. */
function underFinger([x, y], high) {
    const [across, up] = [(x - MIDDLE_X) / FOCAL, (MIDDLE_Y - y) / FOCAL];
    const far = (high - eyeZ) / (-sinPitch + up * cosPitch);

    return [across * far, eyeY + (cosPitch + up * sinPitch) * far];
}

const slot = (number) => [CHANNEL * Math.cos(2 * Math.PI * number / ALL), CHANNEL * Math.sin(2 * Math.PI * number / ALL)];
const inWater = (number) => [...slot(number), AFLOAT];
const VALUE = Object.fromEntries([...DIGITS].map((digit, at) => [digit, at]));

/** What is told at each point of the grid a centimeter apart, at each point of one twice as fine, as the app's `finer`. */
function finer(at) {
    const along = (fine, of) => (fine % 2 === 0 ? of(fine / 2) : (9 * (of((fine - 1) / 2) + of((fine + 1) / 2)) - of((fine - 3) / 2) - of((fine + 3) / 2)) / 16);
    const near = (it) => clamp(it, 0, ACROSS - 1);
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
    // What tells one from another, in short, since `glide` compares each view with the last so
    toJSON: () => [sag, wet, torn, marbles, tissues],
});

const between = (from, to, by) => (from.tissues !== to.tissues ? to : {
    ...to,
    sag: mix(from.sag, to.sag, by),
    wet: mix(from.wet, to.wet, by),
    marbles: Object.fromEntries(Object.entries(to.marbles).map(([number, now]) => [number, from.marbles[number] ? mix(from.marbles[number], now, by) : now])),
});

const nearest = (x, y) => {
    const near = (at) => clamp(Math.round((at + HOOP) / (2 * HOOP) * (FINER - 1)), 0, FINER - 1);
    return near(y) * FINER + near(x);
};

/** How high the tissue is at a point, between the four points of the finer grid around it, as the app's `surface`. */
function surface({ sag }, x, y) {
    const grid = (at) => clamp((at + HOOP) / (2 * HOOP) * (FINER - 1), 0, FINER - 1.001);
    const [across, up] = [grid(x), grid(y)];
    const point = Math.floor(up) * FINER + Math.floor(across);
    const [u, v] = [across % 1, up % 1];

    return HELD - lerp(lerp(sag[point], sag[point + 1], u), lerp(sag[point + FINER], sag[point + FINER + 1], u), v);
}

/** How soaked tissue looks with so much water, as the app's `damp`. */
const damp = (wet) => eased((wet - .03) / .17);
const isIn = Array.from({ length: FINER * FINER }, (_, point) => Math.hypot(-HOOP + (point % FINER) * 2 * HOOP / (FINER - 1), -HOOP + Math.floor(point / FINER) * 2 * HOOP / (FINER - 1)) < HOOP - .05);

const { forgetLater, glide, gliding, picture, redraw } = live('.tissue-hoop canvas', paint, between);
const rest = gliding((from, to, by) => mix(from, to, eased(by)), PASSES);
const tip = gliding((from, to, by) => (from && to ? mix(from, to, by) : to));

// The hoop as its host shows it, the tweezers as they are shown or as this page's player holds them, the tissue before a fresh one and since when, a
// marble going back into the water from where the tweezers had it, and how to say and hear what this page's player does with them
let shows;
let tweezers;
let held;
let gone;
let since = 0;
let back;
let offer;

const carriedBy = ({ marble, drop }) => (marble != null && drop == null ? marble : undefined);
const isOverTissue = ({ x = 0, y = 0 }) => Math.hypot(x, y) <= ON_TISSUE * FINE;

/** Tweezers as they are now, which put back into the water a marble they no longer carry, but one set down on the tissue, as the app's board does. */
function lay(now) {
    const was = tweezers && carriedBy(tweezers);
    if (was !== undefined && carriedBy(now) !== was && !(now.drop != null && isOverTissue(now)) && !(shows.marbles ?? []).some(({ number }) => number === was)) {
        back = [was, tip.now() ?? rest.now(), performance.now()];
    }
    tweezers = now;
}

function paint(pen, sheet) {
    if (!sheet || !shows) return;
    const fresh = gone ? Math.min((performance.now() - since) / GATHER, 1) : 1;
    if (fresh < 1) redraw();
    else gone = undefined;

    const unit = pen.canvas.width / WIDE;
    pen.setTransform(unit, 0, 0, unit, 0, ABOVE * unit);
    pen.clearRect(0, -ABOVE, WIDE, ABOVE + HIGH);
    const by = back ? Math.min((performance.now() - back[2]) / GATHER, 1) : 1;
    if (by < 1) redraw();
    else back = undefined;
    // A marble just set down here lies on the tissue until the host has it there too, as the app's
    const setDown = tweezers.drop != null && isOverTissue(tweezers) && !(shows.marbles ?? []).some(({ number }) => number === tweezers.marble);
    const [x, y] = [(tweezers.x ?? 0) / FINE, (tweezers.y ?? 0) / FINE];
    const laid = setDown ? { ...sheet, marbles: { ...sheet.marbles, [tweezers.marble]: [x, y, surface(sheet, x, y) + MARBLE] } } : sheet;
    toy(pen, laid, fresh, back && [...back.slice(0, 2), by]);
    hoopFront(pen);
    drawTweezers(pen, tip.now() ?? rest.now(), rest.now(), carriedBy(tweezers));
}

const ALL_AROUND = [0, 2 * Math.PI];
const FRONT = [-Math.PI, 0];
const BACK = [0, Math.PI];
const ring = (radius, high, [from, to] = ALL_AROUND, steps = 72) => Array.from({ length: steps + 1 }, (_, step) => from + (to - from) * step / steps).map((angle) => see(radius * Math.cos(angle), radius * Math.sin(angle), high));
const band = (radius, from, to, around) => outline([...ring(radius, to, around, 48), ...ring(radius, from, around, 48).reverse()]);

function annulus(inner, outer, high) {
    const path = outline(ring(outer, high));
    path.addPath(outline(ring(inner, high)));
    return path;
}

// The parts that never move, worked out once, as the app's
const BASE_SIDE = band(BASE, 0, BASE_UP, FRONT);
const BASE_TOP = annulus(WATER_FROM + 3, BASE, BASE_UP);
const WATERS = annulus(WATER_FROM, WATER_FROM + 3, WATER_UP);
const WALL_INSIDE = band(PICTURE, PICTURE_UP, WALL_UP, BACK);
const WALL_TOP = annulus(PICTURE, WATER_FROM, WALL_UP);
const WALL_FRONT = band(WATER_FROM, WATER_UP, WALL_UP, FRONT);
const [DISK_X, DISK_Y] = see(0, 0, PICTURE_UP);
const [DISK_WIDE, DISK_HIGH] = [see(PICTURE, 0, PICTURE_UP)[0] - DISK_X, DISK_Y - see(0, PICTURE, PICTURE_UP)[1]];

const BLOCKS = new Path2D();
for (const row of [0, 1]) {
    const from = WATER_UP + row * 1.25;
    ring(WATER_FROM, from + 1.25, FRONT, 36).forEach((point, at) => (at ? BLOCKS.lineTo(...point) : BLOCKS.moveTo(...point)));
    for (let block = 0; block < 18; block++) {
        const angle = -Math.PI + (block + row * .5) * Math.PI / 18;
        const [x, y] = [WATER_FROM * Math.cos(angle), WATER_FROM * Math.sin(angle)];
        BLOCKS.moveTo(...see(x, y, from));
        BLOCKS.lineTo(...see(x, y, from + 1.25));
    }
}

const LEGS = [90, 210, 330].map((degrees) => {
    const [sin, cos] = [Math.sin(degrees * Math.PI / 180), Math.cos(degrees * Math.PI / 180)];
    const at = (out, aside, high) => see(out * cos - aside * sin, out * sin + aside * cos, high);
    const face = (depth, aside) => [at(13.6 + depth, aside, BASE_UP), at(11.4 + depth, aside, HELD - .4)];
    const turned = sin < 0 && cos > 0 ? -1.05 : 1.05;
    const corners = [...face(0, -1.05), ...face(0, 1.05).reverse()];

    return {
        tab: outline([[12.8, -1.4], [15.2, -1.4], [15.2, 1.4], [12.8, 1.4]].map(([out, aside]) => at(out, aside, BASE_UP))),
        side: outline([...face(0, turned), ...face(-1.1, turned).reverse()]),
        outside: outline(corners),
        along: [...corners[0], ...corners[3]],
    };
});

const HOOP_BEHIND = band(HOOP, HELD, HELD + BAND, BACK);
const HOOP_RIM = annulus(HOOP, RIM, HELD + BAND);
const HOOP_LINE = outline(ring((HOOP + RIM) / 2, HELD + BAND));
const HOOP_FRONT = band(RIM, HELD - .5, HELD + BAND, FRONT);
const HOOP_FOOT = band(RIM, HELD - .5, HELD - .3, FRONT);
const HOOP_TAB = outline([see(-1.5, -RIM, HELD - .5), see(1.5, -RIM, HELD - .5), see(1, -RIM + .3, HELD - 2), see(-1, -RIM + .3, HELD - 2)]);
const SHADED_BY = outline(ring(HOOP, HELD));

function fill(pen, path, ink) {
    pen.fillStyle = ink;
    pen.fill(path, 'evenodd');
}

function stroke(pen, path, ink, wide) {
    [pen.strokeStyle, pen.lineWidth] = [ink, wide];
    pen.stroke(path);
}

/** That `gradient` with its middle color so far along. */
function lit(gradient, [first, second, last], middle) {
    [[0, first], [middle, second], [1, last]].forEach(([at, color]) => gradient.addColorStop(at, color));
    return gradient;
}

function oval(pen, [x, y], wide, high, ink) {
    pen.fillStyle = ink;
    pen.beginPath();
    pen.ellipse(x, y, wide, high, 0, 0, 2 * Math.PI);
    pen.fill();
}

const glasses = {};

/** A marble so big where it is seen, as the app's `glass`. */
function glass(pen, number, [x, y], radius) {
    const color = COLORS[number];
    glasses[color] ??= lit(pen.createRadialGradient(-.35, -.4, 0, -.35, -.4, 1.25), GLASS[color], .45);

    pen.save();
    pen.translate(x, y);
    pen.scale(radius, radius);
    oval(pen, [0, 0], 1, 1, glasses[color]);
    pen.translate(-.38, -.42);
    pen.rotate(-34 * Math.PI / 180);
    oval(pen, [0, 0], .2, .13, 'rgba(255, 255, 255, .7)');
    pen.restore();
}

function toy(pen, sheet, fresh, returning) {
    const by = eased(fresh);
    const gathering = Object.fromEntries(Object.entries(gone?.marbles ?? {}).map(([number, at]) => {
        const [x, y, z] = mix(at, inWater(+number), by);
        return [number, [x, y, z + Math.sin(by * Math.PI) * 4]];
    }));
    const out = { ...gathering, ...sheet.marbles };
    const carried = carriedBy(tweezers);
    const all = Array.from({ length: ALL }, (_, number) => [number, out[number] ?? inWater(number)]).filter(([number]) => number in out || (number !== carried && number !== returning?.[0]));
    const low = all.filter(([, [, , z]]) => z < WALL_UP + 2 * MARBLE);
    const high = all.filter((each) => !low.includes(each));
    const under = high.filter(([number, [x, y, z]]) => !(number in gathering) && z < surface(sheet, x, y));
    const over = high.filter((each) => !under.includes(each));
    const drawn = (marbles) => [...marbles].sort(([, a], [, b]) => b[1] - a[1]).forEach(([number, at]) => glass(pen, number, see(...at), radius(at)));
    const inChannel = ([, [x, y]]) => Math.hypot(x, y) > WATER_FROM;

    const [cx, cy] = see(0, 0, 0);
    oval(pen, [cx + 11, cy + 18], 500, 352, 'rgba(0, 0, 0, .25)');
    fill(pen, BASE_SIDE, WHITE_SHADE);
    for (const { tab } of LEGS) fill(pen, tab, WHITE);
    fill(pen, BASE_TOP, WHITE);
    fill(pen, WATERS, WATER);
    drawn(low.filter((each) => each[1][1] > 0 && inChannel(each)));

    const disk = picture('thinice_picture');
    if (disk) {
        pen.save();
        pen.beginPath();
        pen.ellipse(DISK_X, DISK_Y, DISK_WIDE, DISK_HIGH, 0, 0, 2 * Math.PI);
        pen.clip();
        pen.drawImage(disk, DISK_X - DISK_WIDE, DISK_Y - DISK_HIGH, 2 * DISK_WIDE, 2 * DISK_HIGH);
        pen.restore();
    }
    drawn(low.filter((each) => !inChannel(each)));
    fill(pen, WALL_INSIDE, WHITE_SHADE);
    fill(pen, WALL_TOP, WHITE);
    fill(pen, WALL_FRONT, WHITE_LIT);
    stroke(pen, BLOCKS, MORTAR, 1.2);
    drawn(low.filter((each) => each[1][1] <= 0 && inChannel(each)));

    leg(pen, LEGS[0]);
    fill(pen, SHADED_BY, UNDER);
    drawn(under);
    leg(pen, LEGS[1]);
    leg(pen, LEGS[2]);
    if (gone) tissue(pen, gone, 1 - fresh);
    tissue(pen, sheet, fresh);
    creases(pen, sheet);
    for (const [, [x, y, z]] of over) {
        const foot = [x, y, z - MARBLE + .05];
        const [sx, sy] = see(...foot);
        oval(pen, [sx + 3, sy + 2], radius(foot) * 1.05, radius(foot) * .62, 'rgba(60, 60, 55, .28)');
    }
    drawn(over);
    if (returning) {
        const [number, from, by] = returning;
        const to = inWater(number);
        const [x, y] = mix(from, see(...to), eased(by));
        glass(pen, number, [x, y - Math.sin(by * Math.PI) * 60], radius(to));
    }
}

function leg(pen, { side, outside, along }) {
    fill(pen, side, TEAL_DARK);
    fill(pen, outside, lit(pen.createLinearGradient(...along), [TEAL_DARK, TEAL_TOP, TEAL], .45));
}

function hoopFront(pen) {
    fill(pen, HOOP_BEHIND, TEAL_DARK);
    fill(pen, HOOP_RIM, TEAL_LIT);
    stroke(pen, HOOP_LINE, TEAL_TOP, 2);
    fill(pen, HOOP_FRONT, TEAL);
    fill(pen, HOOP_FOOT, TEAL_DARK);
    fill(pen, HOOP_TAB, WHITE_SHADE);
}

const RAY = LENGTH + 1;
const [rayStrong, ridgeSpots, ridgeTints] = [new Float32Array(RIDGES * RAY), new Float32Array(2 * 3 * RIDGES * RAY), new Float32Array(4 * 3 * RIDGES * RAY)];

/** The ridges of a soaked tissue, so `shown`, as bands between the rays on either side, as the app's `ridges`. */
function ridges(gl, sheet, shown) {
    const apart = 2 * HOOP / (FINER - 1);
    let [wet, x, y] = [0, 0, 0];
    for (let point = 0; point < FINER * FINER; point++) {
        if (!isIn[point]) continue;
        wet += sheet.wet[point];
        x += sheet.wet[point] * (-HOOP + (point % FINER) * apart);
        y += sheet.wet[point] * (-HOOP + Math.floor(point / FINER) * apart);
    }
    if (wet < 1) return;

    // Each ray is the middle of its own ridge, and the side of those beside it
    const spot = (ridge, side, step) => (3 * ridge + side + 1) * RAY + step;

    for (let ray = 0; ray < RIDGES; ray++) {
        for (let step = 0; step <= LENGTH; step++) {
            const far = FROM + step * RIDGE_STEP;
            const angle = 2 * Math.PI * (ray + .4 * uneven(ray + 97 * sheet.tissues)) / RIDGES + .06 * Math.sin(far * .9 + ray);
            const [along, aside] = [x / wet + far * Math.cos(angle), y / wet + far * Math.sin(angle)];
            const point = nearest(along, aside);
            const seen = see(along, aside, surface(sheet, along, aside) + .02);
            const strong = Math.hypot(along, aside) >= HOOP - .3 || sheet.torn.has(point) ? -1 : clamp((damp(sheet.wet[point]) - .3) / .7, 0, 1) * clamp((far - FROM) / FROM, 0, 1) * (.6 + .4 * Math.sin(far * .7 + 5 * uneven(ray)));

            rayStrong[ray * RAY + step] = strong;
            for (const side of [-1, 0, 1]) {
                const ridge = mod(ray - side, RIDGES);
                const at = spot(ridge, side, step);
                ridgeSpots.set(seen, 2 * at);
                ridgeTints.set(RIDGE[ridge % 2], 4 * at);
                ridgeTints[4 * at + 3] = side === 0 ? RIDGED[ridge % 2] * Math.max(strong, 0) * shown : 0;
            }
        }
    }

    const corners = [];
    for (let ridge = 0; ridge < RIDGES; ridge++) {
        for (const side of [-1, 1]) {
            const beside = mod(ridge + side, RIDGES) * RAY;
            for (let step = 0; step < LENGTH; step++) {
                const [one, other] = [rayStrong[ridge * RAY + step], rayStrong[ridge * RAY + step + 1]];
                // Nothing shows between rays that are torn, nor along a middle that is dry, as most are
                if (Math.min(one, other, rayStrong[beside + step], rayStrong[beside + step + 1]) < 0 || Math.max(one, other) === 0) continue;
                corners.push(spot(ridge, 0, step), spot(ridge, side, step), spot(ridge, side, step + 1), spot(ridge, 0, step), spot(ridge, side, step + 1), spot(ridge, 0, step + 1));
            }
        }
    }
    drawMesh(gl, ridgeSpots, ridgeTints, corners);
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

            return { gl, spots: buffer('spot', 2), tints: buffer('tint', 4), corners: gl.createBuffer(), size: gl.getUniformLocation(program, 'size') };
        }, redraw);
};

/** Draws the triangles between those `corners`, each a number of the `seen` spots and their `colors`. */
function drawMesh({ gl, spots, tints, corners: order }, seen, colors, corners) {
    for (const [kind, buffer, data] of [[gl.ARRAY_BUFFER, spots, seen], [gl.ARRAY_BUFFER, tints, colors], [gl.ELEMENT_ARRAY_BUFFER, order, new Uint16Array(corners)]]) {
        gl.bindBuffer(kind, buffer);
        gl.bufferData(kind, data, gl.DYNAMIC_DRAW);
    }
    gl.drawElements(gl.TRIANGLES, corners.length, gl.UNSIGNED_SHORT, 0);
}

/** The two triangles of each whole square of the mesh, split one way or the other here and there, so its light does not run in lines. */
const HALVES = [[0, 1, 2, 0, 2, 3], [0, 1, 3, 1, 2, 3]];

// Where a tear crosses the side of a square of the mesh, and the middle of its edge in a square, are points of their own after the grid's, as the app's
const SIDES = FINER * FINER;
const MIDDLES = SIDES + 2 * FINER * (FINER - 1);
const POINTS = MIDDLES + (FINER - 1) * (FINER - 1);
const [seen, colors, points] = [new Float32Array(2 * POINTS), new Float32Array(4 * POINTS), new Float64Array(3 * POINTS)];

/** The tissue from the far side to the near one, lit by how it slopes, gray and see-through where wet, with ragged holes where torn, so `shown`, as the app's `tissue`. */
function tissue(pen, sheet, shown) {
    const drawn = shown > 0 && mesh();
    if (!drawn) return;
    const { gl, size } = drawn;
    const apart = 2 * HOOP / (FINER - 1);
    const high = (across, up) => (across >= 0 && across < FINER && up >= 0 && up < FINER && isIn[up * FINER + across] ? HELD - sheet.sag[up * FINER + across] : HELD);
    const place = (point, x, y, z, tint) => {
        [points[3 * point], points[3 * point + 1], points[3 * point + 2]] = [x, y, z];
        seen.set(see(x, y, z), 2 * point);
        colors.set(tint, 4 * point);
    };
    const at = (point) => points.subarray(3 * point, 3 * point + 3);

    for (let point = 0; point < FINER * FINER; point++) {
        const [across, up] = [point % FINER, Math.floor(point / FINER)];
        const [x, y] = [-HOOP + across * apart, -HOOP + up * apart];
        const out = Math.hypot(x, y);
        const [aside, ahead] = [(high(across + 1, up) - high(across - 1, up)) / (2 * apart), (high(across, up + 1) - high(across, up - 1)) / (2 * apart)];
        const light = SHADED + LIT * Math.max(0, (-aside * LIGHT[0] - ahead * LIGHT[1] + LIGHT[2]) / Math.sqrt(aside * aside + ahead * ahead + 1));
        const wet = damp(sheet.wet[point]);
        const part = (at) => Math.min(1, lerp(DRY[at], SOAKED[at], wet) * light);
        const tint = [part(0), part(1), part(2), (1 - SHOWS_THROUGH * wet) * shown];
        if (isIn[point]) place(point, x, y, high(across, up), tint);
        else place(point, x * HOOP / out, y * HOOP / out, HELD, tint);
    }

    // Where the tear crosses the side from one point to the other, placed alike from either square it bounds, curled down and darker
    const side = (one, other) => {
        const [low, top] = [Math.min(one, other), Math.max(one, other)];
        const point = SIDES + (top - low === 1 ? Math.floor(low / FINER) * (FINER - 1) + (low % FINER) : FINER * (FINER - 1) + low);
        const kept = sheet.torn.has(low) ? top : low;
        const cut = SLIT + (1 - SLIT) * .9 * uneven(point);
        const by = kept === low ? cut : 1 - cut;
        const [from, to] = [at(low), at(top)];
        const tint = colors.slice(4 * kept, 4 * kept + 4).map((part, index) => (index < 3 ? part * CURLED : part));

        place(point, lerp(from[0], to[0], by), lerp(from[1], to[1], by), lerp(from[2], to[2], by) - CURL, tint);
        return point;
    };

    const corners = [];
    for (let up = FINER - 2; up >= 0; up--) {
        for (let across = 0; across < FINER - 1; across++) {
            const four = [up * FINER + across, up * FINER + across + 1, (up + 1) * FINER + across + 1, (up + 1) * FINER + across];
            if (!four.some((point) => isIn[point])) continue;
            const kept = four.map((point) => !sheet.torn.has(point));
            const keeps = kept.filter(Boolean).length;
            const next = (corner) => (corner + 1) % 4;

            if (keeps === 4) {
                const halves = HALVES[(across * 31 + up * 17) % 3 === 0 ? 1 : 0];
                corners.push(...halves.map((corner) => four[corner]));
            } else if (keeps === 2 && kept[0] === kept[2]) {
                // Torn across one way, kept across the other: the slit goes on between the kept corners
                for (let corner = 0; corner < 4; corner++) if (kept[corner]) corners.push(four[corner], side(four[corner], four[next(corner)]), side(four[(corner + 3) % 4], four[corner]));
            } else if (keeps > 0) {
                const from = [0, 1, 2, 3].find((corner) => !kept[corner] && kept[next(corner)]);
                const ring = [side(four[from], four[next(from)])];
                let corner = next(from);
                for (; kept[corner]; corner = next(corner)) ring.push(four[corner]);
                ring.push(side(four[(corner + 3) % 4], four[corner]));

                const [one, other] = [at(ring[0]), at(ring.at(-1))];
                const [dx, dy] = [other[0] - one[0], other[1] - one[1]];
                const push = (uneven(four[0] + 7) - .5) * .6;
                const middle = MIDDLES + up * (FINER - 1) + across;
                place(middle, (one[0] + other[0]) / 2 - dy * push, (one[1] + other[1]) / 2 + dx * push, (one[2] + other[2]) / 2, colors.slice(4 * ring[0], 4 * ring[0] + 4));
                for (let each = 0; each < ring.length - 1; each++) corners.push(middle, ring[each], ring[each + 1]);
            }
        }
    }

    if (sheetCanvas.width !== pen.canvas.width) [sheetCanvas.width, sheetCanvas.height] = [pen.canvas.width, pen.canvas.width * HIGH / WIDE];
    gl.viewport(0, 0, sheetCanvas.width, sheetCanvas.height);
    gl.clearColor(0, 0, 0, 0);
    gl.clear(gl.COLOR_BUFFER_BIT);
    gl.uniform2f(size, WIDE, HIGH);
    drawMesh(drawn, seen, colors, corners);
    ridges(drawn, sheet, shown);

    pen.drawImage(sheetCanvas, 0, 0, WIDE, HIGH);
}

function drawTweezers(pen, [x, y], restAt, carried) {
    const tail = [restAt[0] + ARM / 2, restAt[1]];
    const angle = x === restAt[0] && y === restAt[1] ? 0 : Math.atan2(tail[1] - y, tail[0] - x);
    const across = radius([0, 0, HELD]);
    const open = carried === undefined ? SHUT : 2 * across;
    const sticker = picture('thinice_sticker');

    if (carried !== undefined) glass(pen, carried, [x, y], across);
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
        pen.fillStyle = side < 0 ? '#f8f8f6' : '#e2e2de';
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

    return [clamp(x, 10, WIDE - ARM - 10), OTHERS_AT_REST];
}

function show() {
    tip.glide(carriedBy(tweezers) !== undefined ? see((tweezers.x ?? 0) / FINE, (tweezers.y ?? 0) / FINE, (tweezers.z ?? 0) / FINE) : undefined, held ? 0 : 2 * GLIDE);
    redraw();
}

/**
 * The toy as its pile has it, as the app's TissueHoopBoard has it. While `hold` is offered to this page's seat, a pointer that comes down on a marble in
 * the water picks it up, carries it over the tissue and lets go of it there, as hard as it was still moving, which this page shows and hears at once.
 */
export function tissueHoop({ label, pieces: [said, hoop] }, seat, players, hold, act) {
    if (shows && (hoop.tissues ?? 0) !== (shows.tissues ?? 0)) [gone, since] = [sheetOf(shows), performance.now()];
    shows = hoop;
    // Nothing is held once its offer is gone, as when the tissue tears under a marble being carried
    if (!hold) held = undefined;
    lay(held ?? said);
    offer = hold && { hold, act, said };
    rest.glide(restOf(said.seat ?? 0, seat, players));
    glide(sheetOf(hoop));
    show();

    return h('div', { class: 'tissue-hoop live', role: 'img', 'aria-label': label }, h('canvas', { width: WIDE, height: ABOVE + HIGH }));
}

// On the board under the canvas, which lets a pointer through to what it reaches over above it
addEventListener('pointerdown', (down) => {
    const canvas = down.target.closest?.('.tissue-hoop')?.querySelector('canvas');
    // One marble a turn: the one just set down is on its way to the host
    if (!canvas || !offer || down.button || (held?.drop != null && isOverTissue(held))) return;

    const { left, top, width } = canvas.getBoundingClientRect();
    const at = ({ clientX, clientY }) => [(clientX - left) * WIDE / width, (clientY - top) * WIDE / width - ABOVE];
    const inHand = new Set((shows.marbles ?? []).map(({ number }) => number));
    const distance = (number) => Math.hypot(...minus(see(...inWater(number)), at(down)));
    const near = Array.from({ length: ALL }, (_, number) => number).filter((number) => !inHand.has(number)).sort((a, b) => distance(a) - distance(b))[0];
    if (near === undefined || distance(near) >= PICKS) return;

    down.preventDefault();
    const { hold, act, said } = offer;
    // One more than here, since the host may have yet to answer the last
    const grips = ((held ?? said).grips ?? 0) + 1;
    const [x, y] = slot(near);
    const gripped = { type: 'tweezers', seat: said.seat ?? 0, x: Math.round(x * FINE), y: Math.round(y * FINE), z: Math.round((WATER_UP + MARBLE) * FINE), marble: near, grips };
    const carried = (point, time) => {
        const high = HELD + MARBLE + CARRIED * Math.min((time - down.timeStamp) / RISES, 1);
        const [cx, cy] = underFinger(point, high);
        return { ...gripped, x: Math.round(cx * FINE), y: Math.round(cy * FINE), z: Math.round(high * FINE) };
    };
    const hand = (now) => {
        held = now;
        lay(now);
        show();
    };
    const trail = [[down.timeStamp, ...at(down)]];
    let told = down.timeStamp;

    hand(gripped);
    act.hear('TWEEZERS_GRIPPED');
    act.play({ ...hold, held: gripped });
    // A gesture whose offer went away while it lasted, as when the tissue tore under its marble, does nothing more
    follow(down, (move) => {
        if (!held) return;
        for (const each of coalesced(move)) trail.push([each.timeStamp, ...at(each)]);
        hand(carried(at(move), move.timeStamp));
        if (move.timeStamp - told >= REPORTS) {
            act.play({ ...hold, held: tweezers });
            told = move.timeStamp;
        }
    }, (up) => {
        if (!held) return;
        // A pointer that rests tells of nothing until it is lifted, and so sets its marble down still
        const [, ...point] = trail.at(-1);
        trail.push([up.timeStamp, ...point]);
        const drop = up.type === 'pointerup' ? clamp(Math.round(Math.hypot(...flicked(trail)) / HARDEST * HARD), 0, HARD) : 0;
        const letGo = { ...carried(point, up.timeStamp), drop };

        hand(letGo);
        act.play({ ...hold, held: letGo });
        forgetLater(() => {
            if (held !== letGo) return;
            // As the host has them, which may say nothing new after a let-go it did not take
            held = undefined;
            lay(offer.said);
            show();
        });
    });
});
