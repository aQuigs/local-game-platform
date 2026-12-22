import { h, sayWhy } from './dom.js';
import { SLOP, coalesced, flicked, follow } from './drag.js';
import { ACROSS, BLOCK, COS, EYE, FOCAL, HIGH, MIDDLE_X, MIDDLE_Y, SHADER, SIN, SWING, WIDE } from './ice.js';
import { clamp, live, mix } from './live.js';
import { FASTEST, SLOWEST } from './offer.js';
import { about, after, turned } from './spin.js';
import { tracing } from './traced.js';

// All as in the app's IceTrayBoard.kt and IcePicture.kt, which say why, and seen as IceView has it

const [SWINGS, HALTS, DOWNRIGHT] = [1000, 2000, 4000];
const [RECENT, STOPPED, SILENT, SHAKES] = [150, 40, 80, 8];
const [REACH, SWEEP] = [1.5, 100];
const [RAISED, BACK, LOW, WAITS] = [1.9, .45, .25, 1000];
const [FARTHEST, AWAY] = [7.5, [9, -5, 5]];
const [FOLLOWS, LIFTS, BOUNCES] = [3000, 120, .0006];
const [LASTS, FADES] = [700, 900];
const [LESSON, STROKE, EXAMPLE] = [2600, 280, [4.5, 1.5, 0]];
const plus = (a, b, by = 1) => a.map((each, index) => each + by * b[index]);
const dot = (a, b) => a.reduce((sum, each, index) => sum + each * b[index], 0);

const depth = ([, y, z]) => (y - EYE[1]) * COS - (z - EYE[2]) * SIN;
const see = (at) => [MIDDLE_X + FOCAL * (at[0] - EYE[0]) / depth(at), MIDDLE_Y - FOCAL * ((at[1] - EYE[1]) * SIN + (at[2] - EYE[2]) * COS) / depth(at)];

function lying({ x, y, down = 0, lean = 0, tip = 0, turn = 0, isBig = false, isOut = false }) {
    // Each in tenths of a degree
    const [tipped, leant, spun] = [[[1, 0, 0], -tip], [[0, 1, 0], lean], [[0, 0, 1], turn]].map(([axis, tenths]) => about(axis, tenths * Math.PI / 1800));
    const way = after(after(tipped, leant), spun);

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

// When it was drawn last, which its mallet swings on from
let drawnAt = 0;

const { gliding, redraw } = live('.ice-tray canvas', draw, undefined, (canvas) => canvas.getContext('webgl', { antialias: false, depth: false }));
const picture = tracing(redraw, [WIDE, HIGH]);
const way = gliding((from, to, by) => (from.length !== to.length ? to : to.map((block, index) => toward(from[index], block, by))));

const aimed = () => picked ?? said.target;
const nearest = (point) => offered.toSorted((a, b) => far(lie[a.position - 1], point) - far(lie[b.position - 1], point))[0];
const over = ([x, y, z], down = 0) => [x, Math.min(y, FARTHEST), z + LOW + (RAISED - LOW) * (1 - down)];

/** The pointer that shows how to pick a block and swing, over and over until this player has: how far down it has the mallet, how plain it is, and where. */
function lesson(now) {
    if (hasSwung || held || !offered.length) {
        shownSince = undefined;
        return undefined;
    }

    shownSince ??= now;
    const through = (now - shownSince) / LESSON % 1;
    const block = lie[(aimed() ?? nearest(EXAMPLE).position) - 1];
    const down = !aimed() ? 0 : through < .7 ? clamp((through - .35) / .12, 0, 1) ** 2 : 1 - clamp((through - .7) / .2, 0, 1);

    return { down, shown: clamp(Math.min((through - .15) / .1, (.7 - through) / .08), 0, 1), at: plus(see(topOf(block)), [0, aimed() ? -STROKE * (1 - down) : 0]) };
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
const TAKES = { at: 4, turn: 4, mallet: 4, aimed: 1, mark: 3, finger: 3 };

/** Draws it all: smoothly once it lies still, or in a frame's time while it moves, with less detail. */
function draw(gl) {
    const now = performance.now();
    const gap = now - drawnAt;
    const shown = lesson(now);
    const fresh = clamp(1 - (now - mark.since - LASTS) / FADES, 0, 1);

    const isMoving = [swings(now, Math.min(gap, 50) / 1000, shown), way.isMoving(), shown, fresh > 0].some(Boolean);
    drawnAt = now;
    const [wide, high, isStill] = picture.sized(gl.canvas, isMoving, HIGH / WIDE);

    const blocks = way.now();
    const scene = {
        at: blocks.flatMap(({ middle, half }) => [...middle, half]),
        turn: blocks.flatMap(({ way: [w, ...axis] }) => [...axis, w]),
        aimed: [(aimed() ?? 0) - 1],
        mallet: [...foot, foot === AWAY ? -1 : BACK * clamp(foot[2] / RAISED, 0, 1)],
        mark: [...mark.at, fresh],
        finger: [...(shown?.at ?? [0, 0]), shown?.shown ?? 0],
    };
    picture.paint(gl, SHADER, TAKES, [[[0, 0, wide, high], scene]], isStill, WIDE);
}

/**
 * The frame with its ice. Whoever is to strike has the mallet over the ice, high up, until a pointer takes it, from anywhere above the frame too: it comes
 * down as that swings, and strikes where the pointer ends, as hard as it went at its fastest. That is always on the block with the rings on it, near its edge
 * if the pointer ends beyond, and only a click picks another, for its player alone. A swing that strikes nothing says why.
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

    return h('div', { class: 'ice-tray live', role: 'img', 'aria-label': label }, h('canvas', { width: picture.size[0], height: picture.size[1] }));
}

/** The fastest a pointer went lately along its `trail`, as of a moment. */
const swung = (trail, now) => trail.flatMap(([time], index) => (now - time < RECENT ? [flicked(trail.slice(0, index + 1))] : [])).sort((a, b) => Math.hypot(...b) - Math.hypot(...a))[0] ?? [0, 0];

const hasStopped = (trail, now) => {
    const [, endX, endY] = trail.at(-1);
    const [since] = trail[trail.findLastIndex(([, x, y]) => Math.hypot(x - endX, y - endY) >= SHAKES) + 1];

    return now - since >= STOPPED;
};

/** Has the mallet over a point of the picture, as low as so `fast` a swing has it, but no higher than the picture, past which it would be far off to the side. */
function take([x, y], fast) {
    held = offered.length ? { at: over(seenAt([x, Math.max(y, 0)], lie)[1], Math.min(fast / DOWNRIGHT, 1)), times: said.strikes ?? 0 } : undefined;
    redraw();
}

/**
 * Strikes the block that is picked where a swing ended in the picture, or picks the one that was clicked, or says why it struck nothing. `isStopped` is
 * whether it came to rest from a swing before it was let go, and `paged` has where a point of the picture is on the page.
 */
function strike(from, at, fast, isStopped, paged) {
    const [on, point] = seenAt(at, lie);
    // None before it may be made, as in the app
    const strikes = offered.filter((each) => here.isLive({ ...each, fast: SLOWEST }));
    const move = strikes.find(({ position }) => position === aimed() && far(lie[position - 1], point) < REACH);
    const onTray = (place) => clamp(Math.round(place * BLOCK), 0, ACROSS * BLOCK);
    // Over the rings, or where the pointer ended while there are none
    const tell = (why) => {
        const block = lie[aimed() - 1];
        const [left, top] = paged(block ? see(plus(topOf(block), [0, block.half, 0])) : at);
        sayWhy({ left, top, width: 0 }, why);
    };

    held = undefined;
    redraw();
    if (!strikes.length) return;
    // A pointer may shake as it clicks, but not off its block
    if (fast < SWINGS && on && on === seenAt(from, lie)[0]) {
        if (strikes.some(({ position }) => position === on)) picked = on;
        return;
    }
    if (fast < SWINGS && Math.hypot(at[0] - from[0], at[1] - from[1]) < SWEEP) return;
    if (!aimed()) {
        // Shown again that it has to pick one first
        hasSwung = false;
        return tell('Tap a block first');
    }
    if (fast < SWINGS) return tell(isStopped ? "Don't stop before you lift" : 'Too slow: swipe faster');
    if (!move) return tell('Missed: end your swipe on the rings');

    const low = { at: over(point, 1), times: said.strikes ?? 0 };
    hasSwung = true;
    held = low;
    setTimeout(() => {
        if (held === low) held = undefined;
        redraw();
    }, WAITS);
    here.play({ ...move, x: onTray(point[0]), y: onTray(point[1]), fast: Math.min(Math.round(fast), FASTEST) });
}

/** The picture that a swing from where a pointer came down is at: the one it is on, or on the table under it, where nothing else is to be touched. */
function pictureFor({ target, clientX, clientY }) {
    const on = target.closest?.('.ice-tray canvas');
    if (on || !target.closest?.('.table') || target.closest('button, .over')) return on;

    const canvas = document.querySelector('#page .ice-tray canvas');
    const { left, right, top } = canvas?.getBoundingClientRect() ?? {};
    return clientX >= left && clientX <= right && clientY < top ? canvas : undefined;
}

// Or a browser would scroll by a swing that starts above the picture, and take it away
addEventListener('touchstart', (event) => isTaken && event.preventDefault(), { passive: false });

addEventListener('pointerdown', (down) => {
    const canvas = offered.length && !down.button && !isTaken && pictureFor(down);
    if (!canvas) return;

    down.preventDefault();
    const { left, top, width } = canvas.getBoundingClientRect();
    const point = ({ timeStamp, clientX, clientY }) => [timeStamp, (clientX - left) * WIDE / width, (clientY - top) * WIDE / width];
    const paged = ([x, y]) => [left + x * width / WIDE, top + y * width / WIDE];
    const [, startX, startY] = point(down);
    const trail = [];
    let hasMoved = false;
    let isOver = false;
    let resting;
    let isStopped = false;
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
        const isStill = hasMoved && hasStopped(trail, now);
        // As it stops, the swing that brought it there is still recent
        isStopped = isStill && (isStopped || fast >= SWINGS);

        isOver = isUp || (fast >= HALTS && ahead > -Math.abs(aside) && isStill);
        if (isOver) {
            strike([startX, startY], [x, y], fast, isStopped, paged);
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
