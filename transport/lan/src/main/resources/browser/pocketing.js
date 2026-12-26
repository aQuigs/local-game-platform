import { ASIDE, CLEAR, CUE_RING, FINE, HOLE, INNER, LINE, LIP, POCKETS, QUARTER, RING, VIEW, WIDEST } from './pocketplan.js';
import { HALF_TURN } from './poolplan.js';
import { clamp, dot, minus, mod, plus, times } from './live.js';
import { at, towardOf, wayOf } from './pooling.js';

// What can be done with a cue on a board with pockets, as the app's PocketBoard.kt and PocketView.kt have it, which say why: a change to one is a change to both, and
// PocketAlikeTest fails where they part. All in meters from the middle of the board, to the right and up it as it is seen from above, and up from it

const ROUNDS = 1e-9;

const cross = ([x, y], [aside, up]) => x * up - y * aside;
export const ahead = (side) => [[0, 1], [1, 0], [0, -1], [-1, 0]][side];
const asideOf = (side) => [[1, 0], [0, -1], [-1, 0], [0, 1]][side];
const onLine = (side, far) => plus(times(ahead(side), -LINE), times(asideOf(side), far));
const least = (all, of) => all.reduce((best, each) => (of(each) < of(best) ? each : best));
/** One that only tips on its way over a pocket is not. */
export const isSunk = ({ z = 0 }) => z <= -LIP;
const lying = (rings) => rings.filter((ring) => ring.number !== 0 && !isSunk(ring));

export const isInHand = ({ from = [] }) => from.length > 0;

/** How many rings of a `team` have yet to be sunk. */
export const left = ({ rings }, team) => rings.filter((ring) => ring.team === team && !isSunk(ring)).length;

/** Whose of its sides the line is, of those that the cue ring may be put down on if any, that is nearest a `place`. */
export const sideOf = (board, place) => least(isInHand(board) ? board.from : board.sides.map((_, side) => side), (side) => {
    const off = minus(place, onLine(side, 0));
    return Math.abs(dot(off, ahead(side))) + Math.max(Math.abs(dot(off, asideOf(side))) - ASIDE, 0);
});

/** The place nearest `place` where the cue ring in hand may be put down. */
export function holding(board, place) {
    if (!isInHand(board)) return place;
    const side = sideOf(board, place);
    const middle = onLine(side, 0);
    const far = dot(minus(place, middle), asideOf(side));
    const near = CUE_RING + RING + CLEAR;
    const taken = lying(board.rings).map((ring) => minus(at(ring), middle)).filter((off) => Math.abs(dot(off, ahead(side))) < near).map((off) => {
        const [by, reach] = [dot(off, asideOf(side)), Math.sqrt(near * near - dot(off, ahead(side)) ** 2)];
        return [by - reach, by + reach];
    });
    const wanted = clamp(far, -ASIDE, ASIDE);
    const free = [...taken.flat(), wanted].filter((spot) => Math.abs(spot) <= ASIDE && taken.every(([start, end]) => spot <= start + ROUNDS || spot >= end - ROUNDS));

    return onLine(side, free.length ? least(free, (spot) => Math.abs(spot - far)) : wanted);
}

/** The cue as it is held `now`, forward from its line. */
export function turned(board, was, now) {
    if (!isInHand(board)) return now;
    const { widest = WIDEST } = board;
    const straight = sideOf(board, at(now)) * QUARTER;
    const off = mod((now.toward ?? 0) - straight + HALF_TURN, 2 * HALF_TURN) - HALF_TURN;

    return { ...now, toward: mod(straight + clamp(off, -widest, widest), 2 * HALF_TURN) };
}

/** The cue as it strikes so `fast`, and so many radians clockwise `astray` of where it was aimed. */
export const struck = (board, cue, fast, astray) => turned(board, cue, { ...cue, fast, toward: towardOf((cue.toward ?? 0) * Math.PI / HALF_TURN + astray) });

/** How far something goes a `way` until it is so `near` what lies so far `off`, or Infinity. */
function until(off, way, near) {
    const along = dot(off, way);
    const short = near * near - cross(off, way) ** 2;

    return along <= 0 || short < 0 ? Infinity : Math.max(along - Math.sqrt(short), 0);
}

/** How far it is from there to the rim that `way`, `short` of it by so much. */
const toFrame = (from, way, short) => Math.min(...way.map((goes, axis) => (goes === 0 ? Infinity : (INNER - short - from[axis] * Math.sign(goes)) / Math.abs(goes))));

/** Where the cue ring is as it meets the first thing in its way, and the number of the ring that is, or undefined for the rim or a pocket. */
export function sighted({ rings }, cue) {
    const [from, way] = [at(cue), wayOf(cue)];
    const [far, number] = lying(rings).map((ring) => [until(minus(at(ring), from), way, CUE_RING + RING), ring.number]).reduce((first, each) => (each[0] < first[0] ? each : first), [Infinity]);
    const end = Math.min(far, ...POCKETS.map((pocket) => until(minus(pocket, from), way, HOLE)), toFrame(from, way, CUE_RING));

    return [plus(from, times(way, end)), far === end ? number : undefined];
}

/** Where the tip of the cue is, held over the frame and the rings behind the cue ring, drawn back `by` so many meters, and which way its butt is from there. */
export function stick({ rings }, cue, by) {
    const [from, way] = [at(cue), wayOf(cue)];
    const over = lying(rings).map((ring) => {
        const off = minus(from, at(ring));
        const back = dot(off, way);

        return back <= 0 || Math.abs(cross(off, way)) > RING + VIEW.THICK ? 0 : (VIEW.OVER_RINGS - VIEW.TIP) / back;
    });
    const slope = clamp(Math.max((VIEW.OVER_FRAME - VIEW.TIP) / Math.max(toFrame(from, times(way, -1), 0), CUE_RING), ...over), VIEW.SLOPE, VIEW.STEEPEST);
    const long = Math.hypot(1, slope);
    const butt = [-way[0] / long, -way[1] / long, slope / long];

    return [plus([...minus(from, times(way, CUE_RING)), VIEW.TIP], times(butt, VIEW.GAP + by)), butt];
}
