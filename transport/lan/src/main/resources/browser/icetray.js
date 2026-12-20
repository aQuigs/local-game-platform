import { h } from './dom.js';
import { SLOP, coalesced, flicked, follow } from './drag.js';
import { ACROSS, BLOCK, COS, EYE, FOCAL, HIGH, MIDDLE_X, MIDDLE_Y, SHADER, SIN, SWING, WIDE } from './ice.js';
import { clamp, live, mix } from './live.js';
import { FASTEST, SLOWEST } from './offer.js';

// All as in the app's IceTrayBoard.kt and IcePicture.kt, which say why, and seen as IceView has it

const [SWINGS, HALTS, DOWNRIGHT] = [1000, 2000, 4000];
const [RECENT, STOPPED, SILENT, SHAKES] = [150, 40, 80, 8];
const REACH = 1.5;
const [RAISED, BACK, LOW, WAITS] = [1.9, .45, .25, 1000];
const [FARTHEST, AWAY] = [7.5, [9, -5, 5]];
const [FOLLOWS, LIFTS, BOUNCES] = [3000, 120, .0006];
const [LASTS, FADES] = [700, 900];
const [LESSON, STROKE, EXAMPLE] = [2600, 280, [4.5, 1.5, 0]];
const [SETTLED, MOVING, SLOWLY, LATE] = [100, .7, .45, 6];
// How many pixels wide it is drawn at the most
const FINEST = 1600;

const MAIN = `
uniform vec2 size;
uniform vec2 shift;
uniform float share;

void main() { gl_FragColor = traced((vec2(gl_FragCoord.x, size.y - gl_FragCoord.y) + shift) * 1000.0 / size.x) * share; }
`;

const plus = (a, b, by = 1) => a.map((each, index) => each + by * b[index]);
const dot = (a, b) => a.reduce((sum, each, index) => sum + each * b[index], 0);
const cross = ([ax, ay, az], [bx, by, bz]) => [ay * bz - az * by, az * bx - ax * bz, ax * by - ay * bx];

const depth = ([, y, z]) => (y - EYE[1]) * COS - (z - EYE[2]) * SIN;
const see = (at) => [MIDDLE_X + FOCAL * (at[0] - EYE[0]) / depth(at), MIDDLE_Y - FOCAL * ((at[1] - EYE[1]) * SIN + (at[2] - EYE[2]) * COS) / depth(at)];

/** How something is turned, as a quaternion: so many tenths of a degree about an axis, one turn after another, and where that has a point. */
const about = (axis, tenths = 0) => [...axis.map((each) => each * Math.sin(tenths * Math.PI / 3600)), Math.cos(tenths * Math.PI / 3600)];
const after = ([i, j, k, w], [x, y, z, v]) => [w * x + i * v + j * z - k * y, w * y - i * z + j * v + k * x, w * z + i * y - j * x + k * v, w * v - i * x - j * y - k * z];
const turned = ([i, j, k, w], at) => plus(at, cross([i, j, k], plus(cross([i, j, k], at), at, w)), 2);

function lying({ x, y, down = 0, lean, tip, turn, isBig = false, isOut = false }) {
    const way = after(after(about([1, 0, 0], -(tip ?? 0)), about([0, 1, 0], lean)), about([0, 0, 1], turn));

    return { middle: plus([x / BLOCK, y / BLOCK, -down / BLOCK], turned(way, [0, 0, -.5])), way, half: isBig ? 1 : .5, isOut };
}

const topOf = ({ middle, way }) => plus(middle, turned(way, [0, 0, .5]));
const far = ({ middle }, [x, y]) => Math.max(Math.abs(x - middle[0]), Math.abs(y - middle[1]));

/** So far of the way from one place to another. One that goes back into the ice is there at once. */
function toward(from, to, by) {
    if (from.isOut && !to.isOut) return to;
    const way = mix(from.way, dot(from.way, to.way) < 0 ? to.way.map((each) => -each) : to.way, by);

    return { ...to, middle: mix(from.middle, to.middle, by), way: way.map((each) => each / Math.hypot(...way)) };
}

/**
 * What the eye sees at a point of the picture: the top of the nearest block in the ice that is drawn there, as its place in the pile, and where on
 * it, or else where on the level of the ice.
 */
function seenAt([x, y], blocks) {
    const [aside, up] = [(x - MIDDLE_X) / FOCAL, (MIDDLE_Y - y) / FOCAL];
    const ray = [aside, up * SIN + COS, up * COS - SIN];
    const met = blocks.flatMap((block, index) => {
        const [top, facing] = [topOf(block), turned(block.way, [0, 0, 1])];
        const point = plus(EYE, ray, dot(plus(top, EYE, -1), facing) / dot(ray, facing));
        const from = plus(point, top, -1);

        return !block.isOut && [[1, 0, 0], [0, 1, 0]].every((side) => Math.abs(dot(from, turned(block.way, side))) < block.half) ? [[index + 1, point]] : [];
    });

    return met.sort(([, a], [, b]) => depth(a) - depth(b))[0] ?? [undefined, plus(EYE, ray, -EYE[2] / ray[2])];
}

// The frame as its host says it is, with its blocks as they lie, what this seat may strike and what makes its moves, and the block it has aimed at
let said;
let lie = [];
let offered = [];
let here;
let picked;

// How many strikes have been seen to come down, where the mallet is and how fast it goes, where it set out from to come down and when, and the mark it left
let struck;
let foot = AWAY;
let speed = [0, 0, 0];
let setOut;
let mark = { at: [0, 0], since: -Infinity };

// Whether a pointer has the mallet, where, until it has come down more than so many times, whether this player has swung it yet, and since when they are shown how
let isTaken = false;
let held;
let hasSwung = false;
let shownSince;

// How wide it is drawn, with how much of its detail while it moves, when it was drawn last and last moved, and how many times in a row that came late
let wide = WIDE;
let detail = MOVING;
let drawnAt = 0;
let movedAt = 0;
let late = 0;

const { gliding, redraw } = live('.ice-tray canvas', draw, undefined, (canvas) => canvas.getContext('webgl', { antialias: false, depth: false }));
const way = gliding((from, to, by) => (from.length !== to.length ? to : to.map((block, index) => toward(from[index], block, by))));

// The only one there is to strike is aimed at already
const aimed = () => said.target ?? (offered.length === 1 ? offered[0].position : picked);
const nearest = (point) => offered.toSorted((a, b) => far(lie[a.position - 1], point) - far(lie[b.position - 1], point))[0];
const over = ([x, y, z], down = 0) => [x, Math.min(y, FARTHEST), z + LOW + (RAISED - LOW) * (1 - down)];

/** The pointer that shows how to swing, over and over until this player has: how far down it has the mallet, how plain it is, where, and the block it goes to. */
function lesson(now) {
    if (hasSwung || held || !offered.length) {
        shownSince = undefined;
        return undefined;
    }

    shownSince ??= now;
    const through = (now - shownSince) / LESSON % 1;
    const position = aimed() ?? nearest(EXAMPLE).position;
    const down = through < .7 ? clamp((through - .35) / .12, 0, 1) ** 2 : 1 - clamp((through - .7) / .2, 0, 1);

    return { position, down, shown: clamp(Math.min((through - .15) / .1, (.7 - through) / .08), 0, 1), at: plus(see(topOf(lie[position - 1])), [0, -STROKE * (1 - down)]) };
}

/** Where the mallet is to go, and how stiffly. */
function goal(shown) {
    if (held?.times === (said.strikes ?? 0)) return [held.at, FOLLOWS];
    if (shown) return [over(seenAt(shown.at, lie)[1], shown.down), FOLLOWS];
    if (aimed()) return [over(topOf(lie[aimed() - 1])), LIFTS];

    return [offered.length ? over(EXAMPLE) : AWAY, LIFTS];
}

/** Takes the mallet on its way, by way of the ice whenever it has come down once more. Whether it moves. */
function swings(now, seconds, shown) {
    const strikes = said.strikes ?? 0;

    if (strikes > struck) {
        const point = [(said.x ?? 0) / BLOCK, (said.y ?? 0) / BLOCK];
        const under = lie.find((block) => !block.isOut && far(block, point) < block.half);
        const at = [...point, under ? topOf(under)[2] : 0];

        setOut ??= { from: foot, since: now };
        const by = Math.min((now - setOut.since) / SWING, 1);
        foot = mix(setOut.from, at, by ** 2);
        if (by < 1) return true;

        speed = [0, 0, (said.fast ?? 0) * BOUNCES];
        mark = { at: point, since: now };
    }
    struck = strikes;
    setOut = undefined;

    const [to, stiff] = goal(shown);
    const left = plus(foot, to, -1);
    if (Math.hypot(...left) < .005 && Math.hypot(...speed) < .05) {
        [foot, speed] = [to, [0, 0, 0]];
        return false;
    }

    // As a spring has it that never swings past, however long since the last time
    const quick = Math.sqrt(stiff);
    const push = plus(speed, left, quick);
    const fades = Math.exp(-quick * seconds);
    foot = plus(to, plus(left, push, seconds), fades);
    speed = plus(speed, push, -quick * seconds).map((each) => each * fades);
    return true;
}

// How many numbers each uniform of the shader takes
const TAKES = { at: 4, turn: 4, mallet: 4, aimed: 1, mark: 3, finger: 3, size: 2, shift: 2, share: 1 };
const made = new WeakMap();

/** What puts each uniform in the shader, and what was last drawn with it: made again after the browser has taken it away, as it may from a page in the background. */
function painter(gl) {
    if (!made.has(gl)) {
        const program = gl.createProgram();

        for (const [type, text] of [[gl.VERTEX_SHADER, 'attribute vec2 corner; void main() { gl_Position = vec4(corner, 0.0, 1.0); }'], [gl.FRAGMENT_SHADER, `precision highp float;\n${SHADER}${MAIN}`]]) {
            const shader = gl.createShader(type);
            gl.shaderSource(shader, text);
            gl.compileShader(shader);
            gl.attachShader(program, shader);
        }
        gl.linkProgram(program);
        gl.useProgram(program);
        gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer());
        gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 3, -1, -1, 3]), gl.STATIC_DRAW);
        gl.enableVertexAttribArray(gl.getAttribLocation(program, 'corner'));
        gl.vertexAttribPointer(gl.getAttribLocation(program, 'corner'), 2, gl.FLOAT, false, 0, 0);
        gl.enable(gl.BLEND);
        gl.blendFunc(gl.ONE, gl.ONE);

        gl.canvas.addEventListener('webglcontextlost', (lost) => lost.preventDefault(), { once: true });
        gl.canvas.addEventListener('webglcontextrestored', () => {
            made.delete(gl);
            redraw();
        }, { once: true });
        made.set(gl, { put: Object.fromEntries(Object.entries(TAKES).map(([name, takes]) => [name, gl[`uniform${takes}fv`].bind(gl, gl.getUniformLocation(program, name))])) });
    }

    return made.get(gl);
}

/** Draws it all: smoothly once it lies still, or in a frame's time while it moves, with less detail. */
function draw(gl) {
    const now = performance.now();
    const gap = now - drawnAt;
    const shown = lesson(now);
    const fresh = clamp(1 - (now - mark.since - LASTS) / FADES, 0, 1);

    if ([swings(now, Math.min(gap, 50) / 1000, shown), way.isMoving(), shown, fresh > 0].some(Boolean)) movedAt = now;
    drawnAt = now;
    const isStill = now - movedAt >= SETTLED;
    if (movedAt === now) redraw();
    else if (!isStill) setTimeout(redraw, SETTLED);
    late = !isStill && gap > 24 && gap < 200 ? late + 1 : 0;
    if (late > LATE) detail = SLOWLY;

    const { canvas } = gl;
    const fine = Math.min(Math.round(canvas.clientWidth * devicePixelRatio), FINEST);
    wide = isStill ? fine : Math.round(fine * detail);
    if (canvas.width !== wide) [canvas.width, canvas.height] = [wide, tall()];

    const blocks = way.now();
    const scene = {
        size: [canvas.width, canvas.height],
        at: blocks.flatMap(({ middle, half }) => [...middle, half]),
        turn: blocks.flatMap((block) => block.way),
        aimed: [(aimed() ?? shown?.position ?? 0) - 1],
        mallet: [...foot, foot === AWAY ? -1 : BACK * clamp(foot[2] / RAISED, 0, 1)],
        mark: [...mark.at, fresh],
        finger: [...(shown?.at ?? [0, 0]), shown?.shown ?? 0],
        share: [isStill ? .25 : 1],
    };
    const by = painter(gl);
    const all = JSON.stringify(scene);
    // What is drawn stays, and is a lot of work
    if (all === by.drawn) return;

    by.drawn = all;
    gl.viewport(0, 0, canvas.width, canvas.height);
    gl.clear(gl.COLOR_BUFFER_BIT);
    for (const [name, values] of Object.entries(scene)) by.put[name](values);
    for (const shift of isStill ? [[-.25, -.25], [.25, -.25], [-.25, .25], [.25, .25]] : [[0, 0]]) {
        by.put.shift(shift);
        gl.drawArrays(gl.TRIANGLES, 0, 3);
    }
}

const tall = () => Math.round(wide * HIGH / WIDE);

/**
 * The frame with its ice. Whoever is to strike has the mallet over the ice, high up, until a pointer takes it: it comes down as that swings, and strikes
 * where the pointer ends, as hard as it went at its fastest. That is on the block under it, or the nearest that may be struck. A slow one only aims, for its
 * player alone.
 */
export function iceTray({ label, pieces: [tray, ...blocks] }, strikes, act) {
    const places = (all) => `${all.map(({ position }) => position)}`;

    if (places(strikes) !== places(offered)) picked = undefined;
    [said, offered, here] = [tray, strikes, act];
    lie = blocks.map(lying);
    // None has come down unless it did while this was seen
    struck = Math.min(struck ?? Infinity, tray.strikes ?? 0);
    way.glide(lie);
    redraw();

    return h('div', { class: 'ice-tray live', role: 'img', 'aria-label': label }, h('canvas', { width: wide, height: tall() }));
}

/** The fastest a pointer went lately along its `trail`, as of a moment. */
const swung = (trail, now) => trail.flatMap(([time], index) => (now - time < RECENT ? [flicked(trail.slice(0, index + 1))] : [])).sort((a, b) => Math.hypot(...b) - Math.hypot(...a))[0] ?? [0, 0];

const hasStopped = (trail, now) => {
    const [, endX, endY] = trail.at(-1);
    const [since] = trail[trail.findLastIndex(([, x, y]) => Math.hypot(x - endX, y - endY) >= SHAKES) + 1];

    return now - since >= STOPPED;
};

/** Has the mallet over a point of the picture, as low as so `fast` a swing has it. */
function take(at, fast) {
    const [on, point] = seenAt(at, lie);

    if (offered.some(({ position }) => position === on)) picked = on;
    held = offered.length ? { at: over(point, Math.min(fast / DOWNRIGHT, 1)), times: said.strikes ?? 0 } : undefined;
    redraw();
}

/** Strikes at a point of the picture, where a swing ended. */
function strike(at, fast) {
    const [on, point] = seenAt(at, lie);
    // None before it may be made, as in the app
    const strikes = offered.filter((each) => here.isLive({ ...each, fast: SLOWEST }));
    const near = nearest(point);
    const move = strikes.find(({ position }) => position === on) ?? strikes.find((each) => each === near && far(lie[near.position - 1], point) < REACH);
    const onTray = (place) => clamp(Math.round(place * BLOCK), 0, ACROSS * BLOCK);

    held = undefined;
    redraw();
    if (fast < SWINGS || !move) return;

    const low = { at: over(point, 1), times: said.strikes ?? 0 };
    picked = move.position;
    hasSwung = true;
    held = low;
    setTimeout(() => {
        if (held === low) held = undefined;
        redraw();
    }, WAITS);
    here.play({ ...move, x: onTray(point[0]), y: onTray(point[1]), fast: Math.min(Math.round(fast), FASTEST) });
}

addEventListener('pointerdown', (down) => {
    const canvas = down.target.closest?.('.ice-tray canvas');
    if (!canvas || !offered.length || down.button || isTaken) return;

    down.preventDefault();
    const { left, top, width } = canvas.getBoundingClientRect();
    const point = ({ timeStamp, clientX, clientY }) => [timeStamp, (clientX - left) * WIDE / width, (clientY - top) * WIDE / width];
    const [, startX, startY] = point(down);
    const trail = [];
    let hasMoved = false;
    let isOver = false;
    let resting;
    isTaken = true;

    // One that goes up the screen may be drawing back, so only letting go ends that
    function heard(points, now = points.at(-1)[0], isUp = false) {
        clearTimeout(resting);
        if (isOver) return;

        trail.push(...points);
        // All but the last of what is long past
        trail.splice(0, trail.findLastIndex(([time]) => now - time > 2 * RECENT));
        const [, x, y] = trail.at(-1);
        // A pointer that only shakes as it clicks has swung nothing, however fast
        hasMoved ||= Math.hypot(x - startX, y - startY) > SLOP * WIDE / width;
        const [aside, ahead] = hasMoved ? swung(trail, now) : [0, 0];
        const fast = Math.hypot(aside, ahead);

        isOver = isUp || (fast >= HALTS && ahead > -Math.abs(aside) && hasStopped(trail, now));
        if (isOver) {
            strike([x, y], fast);
        } else {
            take([x, y], fast);
            // A pointer that lies still tells of nothing
            resting = setTimeout(() => heard([], now + SILENT), SILENT);
        }
    }

    heard([point(down)]);
    follow(down, (move) => heard(coalesced(move).map(point)), (up) => {
        isTaken = false;
        if (up.type === 'pointerup') {
            heard([point(up)], up.timeStamp, true);
        } else {
            clearTimeout(resting);
            isOver = true;
            held = undefined;
            redraw();
        }
    });
});
