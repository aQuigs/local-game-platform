import { FARTHEST } from './cueplan.js';
import { BALL, LONG, POCKETS, REACH, VIEW, WIDE } from './poolplan.js';
import { at, buttOf, cross, shot, until, wayOf } from './cueing.js';
import { clamp, dot, length, minus, plus, times } from './live.js';

// How a pool table is seen and what a cue does there, as the app's PoolTable.kt and PoolView.kt have it, which say why: a change to one is a change to both, and
// PoolAlikeTest fails where they part. All in meters from the middle of the table, to the right and up it as it is seen from above, and up from the cloth

const [CLEAR, WAYS, ROUNDS] = [.0005, 24, 200];

const spun = ([x, y], by) => [x * Math.cos(by) - y * Math.sin(by), x * Math.sin(by) + y * Math.cos(by)];

const within = ([x, y], up) => [clamp(x, BALL - WIDE / 2, WIDE / 2 - BALL), clamp(y, BALL - LONG / 2, up)];
const isClear = ({ balls }, place) => balls.every((ball) => ball.number === 0 || length(minus(place, at(ball))) >= 2 * BALL + CLEAR);

/** The place nearest `[x, y]` where the cue ball in hand may be put down. */
export function holding(table, finger) {
    const up = REACH[table.inHand];
    const held = within(finger, up);
    if (isClear(table, held)) return held;

    for (let out = 1; out <= ROUNDS; out++) {
        const free = Array.from({ length: WAYS }, (_, way) => plus(held, spun([out * BALL / 4, 0], 2 * Math.PI * way / WAYS))).filter((place) => within(place, up).join() === place.join() && isClear(table, place));
        if (free.length) return free.reduce((best, place) => (length(minus(place, finger)) < length(minus(best, finger)) ? place : best));
    }
    return held;
}

/** How far it is from there to a cushion that `way`, `short` of its nose by so much. */
const toCushion = (from, way, short) => Math.max(Math.min(...[WIDE, LONG].map((size, axis) => (way[axis] === 0 ? Infinity : (size / 2 - short - from[axis] * (way[axis] < 0 ? -1 : 1)) / Math.abs(way[axis])))), 0);

/** Where the cue ball is as it meets the first thing in its way, and the number of the ball that is, or undefined for a cushion. */
export function sighted(table, cue) {
    const [from, way] = [at(cue), wayOf(cue)];
    const met = table.balls.filter(({ number }) => number !== 0).map((ball) => [until(minus(at(ball), from), way, 2 * BALL), ball.number]).reduce((first, each) => (each[0] < first[0] ? each : first), [Infinity]);
    const cushion = toCushion(from, way, BALL);

    return met[1] !== undefined && met[0] <= cushion ? [plus(from, times(way, met[0])), met[1]] : [plus(from, times(way, cushion))];
}

/** The ball and the pocket that a shot calls, as `[number, pocket]`, or undefined. */
export function called(table, cue) {
    if (!table.calls?.length) return undefined;

    const [ghost, met] = sighted(table, cue);
    const number = [cue.ball, ...(table.first ? [table.first] : [met, table.calls.length === 1 ? table.calls[0] : undefined])].find((each) => table.calls.includes(each));
    const ball = table.balls.find((each) => each.number === number);
    if (!ball) return undefined;

    const unit = (way) => times(way, 1 / Math.max(length(way), 1e-12));
    const way = met === number ? unit(minus(at(ball), ghost)) : wayOf(cue);
    const straight = POCKETS.map(({ mouth }) => dot(unit(minus(mouth, at(ball))), way));

    return [number, cue.pocket ?? straight.indexOf(Math.max(...straight))];
}

/** The ball that is marked on the table while a shot is aimed that makes that `call`, if any. */
export const marked = (table, call) => table.balls.find(({ number }) => number === (call?.[0] ?? table.first));

/** The cue as it strikes so `fast`, with what is called by then, and so many radians clockwise `astray` of where it was aimed. */
export function struck(table, cue, fast, astray) {
    const [ball, pocket] = called(table, cue) ?? [];
    return { ...shot(cue, fast, astray), ball, pocket };
}

/** The cue as it is held `now`, with nothing named any more that was before another ball was in its way. */
export function turned(table, was, now) {
    if (sighted(table, was)[1] === sighted(table, now)[1]) return now;

    const { ball, pocket, ...rest } = now;
    return rest;
}

/** Where the tip of the cue is, held over the `balls` behind the cue ball, drawn back `by` so many meters, and which way its butt is from there. */
export function stick(balls, cue, by) {
    const [from, way] = [at(cue), wayOf(cue)];
    const [aside, above] = [(cue.aside ?? 0) / 1000, (cue.above ?? 0) / 1000];
    const high = BALL * (1 + above);
    const over = balls.filter(({ number }) => number !== 0).map((ball) => {
        const off = minus(from, at(ball));
        const [back, across] = [dot(off, way), cross(off, way) + BALL * aside];

        return back <= 0 || back > VIEW.REACHES || Math.abs(across) > VIEW.BESIDE ? 0 : (BALL + Math.sqrt(VIEW.BESIDE ** 2 - across ** 2) - high) / back;
    });
    const slope = clamp(Math.max((VIEW.CLEARS - high) / Math.max(toCushion(from, times(way, -1), 0), BALL), ...over), VIEW.SLOPE, VIEW.STEEPEST);
    const butt = buttOf(way, slope);
    const touches = times([way[1] * aside, -way[0] * aside, above], BALL);

    return [plus(plus([...from, BALL], touches), times(butt, BALL * Math.sqrt(1 - aside * aside - above * above) + VIEW.GAP + by)), butt];
}

/** Where the tip that was `from` a place on the face of the cue ball is once a pointer has gone `by` so much, to the right of the middle and over it, in shares of as far as it may be. */
export function slid(from, by) {
    const to = plus(from, times(by, VIEW.SLIDES));
    return times(to, 1 / Math.max(length(to), 1));
}

export const tipOf = ({ aside = 0, above = 0 }) => [aside / FARTHEST, above / FARTHEST];
export const tipped = (cue, [x, y]) => ({ ...cue, aside: Math.round(x * FARTHEST), above: Math.round(y * FARTHEST) });
