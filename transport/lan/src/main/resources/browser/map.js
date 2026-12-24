import { SLOP, follow, swallowClick } from './drag.js';
import { clamp } from './live.js';

// How many times as large a map is for each pixel that a wheel turns, and for each that a touchpad has two fingers apart, which browsers tell of as a wheel with Ctrl down
const BY_WHEEL = 1.002;
const BY_PINCH = 1.01;

// How many pixels a line is, by which some mice turn, and how long until a wheel has come to rest, in milliseconds
const LINE = 16;
const RESTS = 200;

/** All of a board, as the app's `Look.Whole`. */
export const WHOLE = { near: 1, x: 0, y: 0 };

/**
 * How a map is laid out, by style.css, for the `part` of it to look at closely to be in the middle of what is in sight, as near as fits, or with none, for where it is
 * `looked` at to be: a point so many cells across and down, `near` times as large as where all of it is seen. As the app's `Board.look`.
 */
export function lookAt(part, looked = WHOLE) {
    if (!part) return { ...looked, near: `calc(var(--all) * ${looked.near})` };

    const { column, row, columns, rows } = part;
    return { near: `min(100cqw / ${columns}, 100cqh / ${rows})`, x: column + columns / 2, y: row + rows / 2 };
}

/** Has what lies at `from` on the `map` lie at `to`, so many `times` as large, as near as it goes, within its edges. As the app's `Look.moved`. */
function move(map, from, to, times) {
    const board = map.firstChild;
    const [sight, lies] = [map, board].map((each) => each.getBoundingClientRect());
    const [columns, rows, narrowest] = ['columns', 'rows', 'narrowest'].map((name) => Number(board.style.getPropertyValue(`--${name}`)));
    const all = Math.min(sight.width / columns, sight.height / rows);
    const was = lies.width / columns;
    const is = clamp(was * times, all, Math.max(all, sight.width / 4 / narrowest));
    const middle = (axis, size) => (from[axis] - lies[axis]) / was + (sight[axis] + sight[size] / 2 - to[axis]) / is;
    const look = { near: is / all, x: middle('x', 'width'), y: middle('y', 'height') };

    // From where it is on its way, if it is zooming
    board.getAnimations().forEach((each) => each.cancel());
    for (const [name, value] of Object.entries(lookAt(undefined, look))) board.style.setProperty(`--${name}`, value);
    tell(look);
}

/** Tells the page how the map is looked at now, or with no `look`, that it is let go of as it was last. */
const tell = (look) => dispatchEvent(new CustomEvent('looked', { detail: look }));

const isOnMap = ({ target }) => target.closest?.('.map') && !target.closest('.nearness');

// The fingers on the map, by where each went down and is, and whether they have it, rather than what lies under them
const fingers = new Map();
let hasMap = false;

const pointOf = ({ clientX: x, clientY: y }) => ({ x, y });

/** The point between the fingers, and how far from it they are. */
function spread() {
    const all = [...fingers.values()].map(({ at }) => at);
    const [x, y] = ['x', 'y'].map((axis) => all.reduce((sum, at) => sum + at[axis], 0) / all.length);

    return { x, y, apart: all.reduce((sum, at) => sum + Math.hypot(at.x - x, at.y - y), 0) };
}

/** Has the fingers move the map from now on, and touch or drag nothing that lies under them. */
function take() {
    hasMap = true;
    for (const pointerId of fingers.keys()) dispatchEvent(new PointerEvent('pointercancel', { pointerId }));
}

/** Follows a finger until it is lifted, and on past `take`, which ends only what it does to what lies under it. After what drags pieces, which so hears of each move first. */
const track = (down) => follow(down, slide, (up) => (up.isTrusted ? lift(up) : track(down)));

function slide(moved) {
    const finger = fingers.get(moved.pointerId);
    const from = spread();
    finger.at = pointOf(moved);
    // One that drags a piece leaves the map to lie
    const isPan = () => !document.querySelector('.map .dragged') && Math.hypot(finger.at.x - finger.start.x, finger.at.y - finger.start.y) >= SLOP;
    if (!hasMap && (fingers.size > 1 || isPan())) take();
    // The page may have been drawn anew
    const map = document.querySelector('#page .map');
    if (!hasMap || !map) return;

    const to = spread();
    move(map, from, to, from.apart && to.apart ? to.apart / from.apart : 1);
}

function lift(up) {
    fingers.delete(up.pointerId);
    if (!hasMap || fingers.size) return;

    hasMap = false;
    swallowClick();
    tell();
}

/** Lets a finger, or a mouse, move a map about what is in sight of it, and two zoom in and out about where they are. A piece that one finger drags is not moved so. */
addEventListener('pointerdown', (down) => {
    // On a Mac a click with Ctrl opens a menu, and the page never hears of its end
    if (!isOnMap(down) || down.button || down.ctrlKey) return;

    // Nor may it of one on a piece that is gone by then
    if (down.isPrimary) {
        fingers.clear();
        hasMap = false;
    }
    fingers.set(down.pointerId, { start: pointOf(down), at: pointOf(down) });
    track(down);
});

let resting;

addEventListener('wheel', (turn) => {
    if (!isOnMap(turn)) return;

    turn.preventDefault();
    const at = pointOf(turn);
    move(turn.target.closest('.map'), at, at, (turn.ctrlKey ? BY_PINCH : BY_WHEEL) ** (-turn.deltaY * (turn.deltaMode ? LINE : 1)));
    clearTimeout(resting);
    resting = setTimeout(tell, RESTS);
}, { passive: false });
