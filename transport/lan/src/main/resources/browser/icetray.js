import { h } from './dom.js';
import { SLOP, coalesced, flicked, follow } from './drag.js';
import { live } from './live.js';
import { FASTEST, SLOWEST } from './offer.js';

// All as in the app's IceTrayBoard.kt, which says why, in sides of a small block from the inner near-left corner at the top of the ice: to the
// right, away and up

const ACROSS = 1000;
const [MIDDLE_X, MIDDLE_Y, FOCAL] = [500, 480, 1800];
const EYE = [3, -7.2, 13];
const [SIN, COS] = [.8192, .5736];

// As in IceTray.kt
const BLOCK = 1000;
const EDGE = 6 * BLOCK;
const FLOOR = 1.4;
const WALL = .7;
const SWING = 240;

const MAN_AT = [-.8, -1.75, 1.6, 1.9];
const MALLET_AT = [-.3, -1, 5.2, 3.9];
const [RAISED, BOUNCE, BOUNCED] = [1.5, 160, .5];
const RINGS = [.34, .2];

const ICE = [244, 247, 250];
const SEAM = [185, 198, 210];
const SHADE = [28, 43, 58];
const TARGET = '#e0261c';
const LIT = [.86, .74, .66, .92];

const depth = ([, y, z]) => (y - EYE[1]) * COS - (z - EYE[2]) * SIN;
const see = (at) => [MIDDLE_X + FOCAL * (at[0] - EYE[0]) / depth(at), MIDDLE_Y - FOCAL * ((at[1] - EYE[1]) * SIN + (at[2] - EYE[2]) * COS) / depth(at)];

const minus = (a, b) => a.map((each, index) => each - b[index]);
const dot = (a, b) => a.reduce((sum, each, index) => sum + each * b[index], 0);
const cross = ([ax, ay, az], [bx, by, bz]) => [ay * bz - az * by, az * bx - ax * bz, ax * by - ay * bx];

const radians = (tenths = 0) => tenths * Math.PI / 1800;
const lying = ({ x, y, down = 0, lean, tip, isBig = false }) => ({ x: x / BLOCK, y: y / BLOCK, z: -down / BLOCK, lean: radians(lean), tip: radians(tip), isBig });
const half = ({ isBig }) => (isBig ? 1 : .5);
const holds = (block, [x, y]) => Math.abs(x - block.x) < half(block) && Math.abs(y - block.y) < half(block);

/** Where a point of a block is that is so far from the middle of its top. */
function at({ x, y, z, lean, tip }, aside, away, up) {
    const [across, high] = [aside * Math.cos(lean) + up * Math.sin(lean), up * Math.cos(lean) - aside * Math.sin(lean)];

    return [x + across, y + away * Math.cos(tip) + high * Math.sin(tip), z + high * Math.cos(tip) - away * Math.sin(tip)];
}

/**
 * What the eye sees at a point of the picture: the top of the nearest block in the ice that is drawn there, as its place in the pile, and where on
 * it, or else where on the level of the ice.
 */
function seenAt([x, y], blocks) {
    const [aside, up] = [(x - MIDDLE_X) / FOCAL, (MIDDLE_Y - y) / FOCAL];
    const ray = [aside, up * SIN + COS, up * COS - SIN];
    const along = (far) => EYE.map((each, index) => each + far * ray[index]);
    const met = blocks.flatMap((block, index) => {
        const top = [block.x, block.y, block.z];
        const [across, away] = [minus(at(block, 1, 0, 0), top), minus(at(block, 0, 1, 0), top)];
        const facing = cross(across, away);
        const point = along(dot(minus(top, EYE), facing) / dot(ray, facing));
        const from = minus(point, top);

        return block.z > -FLOOR && Math.abs(dot(from, across)) < half(block) && Math.abs(dot(from, away)) < half(block) ? [[index + 1, point]] : [];
    });

    return met.sort(([, a], [, b]) => depth(a) - depth(b))[0] ?? [undefined, along(-EYE[2] / ray[2])];
}

const mixed = (from, to, by) => from + (to - from) * by;
const ink = (color, shade) => `rgb(${color.map((each, index) => Math.round(mixed(each, SHADE[index], shade))).join(' ')})`;
/** How much less light there is so far down, under the frame. */
const dim = (z) => .5 * Math.min(Math.max((-z - WALL) / (FLOOR - WALL), 0), 1);

// The frame as its host says it is, with its blocks as they lie, what this seat may strike and what makes its moves, the block it has aimed at,
// how many strikes have been seen, and when the last came down and on what height
let said;
let lie = [];
let offered = [];
let here;
let picked;
let struck;
let swungAt = -Infinity;
let landing = 0;

const { glide, put, redraw } = live('.ice-tray canvas', draw, (from, to, by) => (from.length !== to.length ? to : to.map((block, index) => {
    const was = from[index];

    // One that goes back into the ice is there at once
    return block.z > was.z + .3 ? block : { ...block, ...Object.fromEntries(['x', 'y', 'z', 'lean', 'tip'].map((each) => [each, mixed(was[each], block[each], by)])) };
})));

// The only one there is to strike is aimed at already
const aimed = () => said.target ?? (offered.length === 1 ? offered[0].position : picked);

function draw(pen, blocks) {
    const outline = (corners) => {
        const path = new Path2D();
        corners.map(see).forEach(([x, y]) => path.lineTo(x, y));
        path.closePath();
        return path;
    };
    const fill = (path, color) => {
        pen.fillStyle = color;
        pen.fill(path);
    };
    const stroke = (path, color, wide) => {
        pen.strokeStyle = color;
        pen.lineWidth = wide;
        pen.stroke(path);
    };
    const faces = ([a, b, , d]) => dot(cross(minus(b, a), minus(d, a)), minus(EYE, a)) > 0;

    /** A block as a box: each side that faces the eye, lit from the near left, and its top, with a seam around it. */
    const box = (block) => {
        const corners = [[-1, -1], [1, -1], [1, 1], [-1, 1]].map((corner) => corner.map((each) => each * half(block)));
        const [top, bottom] = [0, -1].map((up) => corners.map(([aside, away]) => at(block, aside, away, up)));

        corners.forEach((corner, side) => {
            const next = (side + 1) % 4;
            const face = [bottom[side], bottom[next], top[next], top[side]];

            if (faces(face)) fill(outline(face), ink(ICE, 1 - (1 - dim((face[0][2] + face[2][2]) / 2)) * LIT[side]));
        });
        if (faces(top)) {
            fill(outline(top), ink(ICE, dim(block.z)));
            stroke(outline(top), ink(SEAM, dim(block.z)), 1.6);
        }
    };

    /** Draws what stands at a point as large as it is seen there, within so much around that point in sides, turned so far clockwise about it. */
    const stand = (name, [left, top, wide, high], point, turned = 0) => {
        const [x, y] = see(point);
        const unit = FOCAL / depth(point);

        pen.save();
        pen.translate(x, y);
        pen.rotate(turned);
        put(pen, name, [left * unit, top * unit, wide * unit, high * unit]);
        pen.restore();
    };

    // The blocks on the table and then those in the ice, far rows first and in each from its ends inward, as the eye is over the middle, the big one
    // with the nearer of its rows, and the figure in its slot, leaning as it does
    const key = (block) => [block.z > -FLOOR ? 1 : 0, half(block) - block.y, -Math.abs(block.x - EYE[0])];
    const inOrder = blocks.map((block, index) => [block, index, key(block)]).sort(([, , a], [, , b]) => a[0] - b[0] || a[1] - b[1] || a[2] - b[2]);
    const swung = performance.now() - swungAt;

    pen.clearRect(0, 0, ACROSS, ACROSS);
    put(pen, 'icetray', [0, 0, ACROSS, ACROSS], 2);
    for (const [block, index] of inOrder) {
        box(block);
        if (index + 1 === aimed()) {
            for (const far of RINGS) stroke(outline(Array.from({ length: 24 }, (_, step) => at(block, far * Math.cos(step * Math.PI / 12), far * Math.sin(step * Math.PI / 12), 0))), TARGET, 5);
        }
        if (block.isBig) stand('iceman', MAN_AT, [block.x, block.y, block.z], block.lean);
    }
    put(pen, 'icetray', [0, 0, ACROSS, ACROSS], 2, 1, 1);

    // A mallet comes down faster and faster, and bounces back slower and slower
    if (swung < SWING + BOUNCE) {
        const high = swung < SWING ? RAISED * (1 - (swung / SWING) ** 2) : BOUNCED * (1 - (1 - (swung - SWING) / BOUNCE) ** 2);

        stand('icemallet', MALLET_AT, [(said.x ?? 0) / BLOCK, (said.y ?? 0) / BLOCK, landing + high]);
        redraw();
    }
}

/**
 * The frame with its ice. A touch aims at a block, for its player alone until it is struck, and a pointer that flicks down strikes where it
 * first touched, as hard as it went down: the block under it, as the aim follows the pointer, or else the one aimed at, which its host has the
 * mallet reach for.
 */
export function iceTray({ label, pieces: [tray, ...blocks] }, strikes, act) {
    const places = (all) => `${all.map(({ position }) => position)}`;

    if (places(strikes) !== places(offered)) picked = undefined;
    [said, offered, here] = [tray, strikes, act];
    lie = blocks.map(lying);
    if ((tray.strikes ?? 0) > struck) {
        const point = [(tray.x ?? 0) / BLOCK, (tray.y ?? 0) / BLOCK];

        swungAt = performance.now();
        landing = lie.find((block) => holds(block, point) && block.z > -FLOOR)?.z ?? 0;
    }
    struck = tray.strikes ?? 0;
    glide(lie);

    return h('div', { class: 'ice-tray live', role: 'img', 'aria-label': label }, h('canvas', { width: ACROSS, height: ACROSS }));
}

addEventListener('pointerdown', (down) => {
    const canvas = down.target.closest?.('.ice-tray canvas');
    if (!canvas || !offered.length || down.button) return;

    down.preventDefault();
    const { left, top, width } = canvas.getBoundingClientRect();
    const point = ({ timeStamp, clientX, clientY }) => [timeStamp, (clientX - left) * ACROSS / width, (clientY - top) * ACROSS / width];
    const trail = [point(down)];

    follow(down, (move) => {
        trail.push(...coalesced(move).map(point));
    }, (up) => {
        if (up.type !== 'pointerup') return;

        trail.push(point(up));
        const [, startX, startY] = trail[0];
        // A pointer that only shakes as it clicks has flicked nothing, however fast
        const isFlick = trail.some(([, x, y]) => Math.hypot(x - startX, y - startY) > SLOP * ACROSS / width);
        const fast = isFlick ? flicked(trail)[1] : 0;
        // None before it may be made, as in the app
        const strikes = offered.filter((each) => here.isLive({ ...each, fast: SLOWEST }));
        const [on, [x, y]] = seenAt([startX, startY], lie);
        const under = strikes.find(({ position }) => position === on);
        const strike = under ?? strikes.find(({ position }) => position === aimed());
        const onTray = (far) => Math.min(Math.max(Math.round(far * BLOCK), 0), EDGE);

        if (fast < SLOWEST) {
            picked = under?.position ?? picked;
            redraw();
        } else if (strike) {
            picked = strike.position;
            here.play({ ...strike, x: onTray(x), y: onTray(y), fast: Math.min(Math.round(fast), FASTEST) });
        }
    });
});
