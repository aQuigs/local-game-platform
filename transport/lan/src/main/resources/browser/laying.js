import { SLOP, follow } from './drag.js';
import { lying, on, sizeOf, squaresOf, turned } from './laid.js';

// How shapes are held over a board and laid on it, on any that they are, as in the app's Laying.kt, which says why, in pixels of the page

const ABOVE_FINGER = 40;
const [RAISED, SHADE, SOFT] = [5, 'rgba(0, 0, 0, .28)', 'rgba(0, 0, 0, .5)'];

export const isIn = ([left, top, wide, high], [x, y]) => x >= left && x <= left + wide && y >= top && y <= top + high;
export const farFrom = ([left, top, wide, high], [x, y]) => Math.hypot(Math.max(left - x, x - left - wide, 0), Math.max(top - y, y - top - high, 0));
export const boxOf = (laid, [x, y], unit) => [x, y, ...sizeOf(laid).map((side) => side * unit)];
export const same = (one, other) => ['set', 'shape', 'lie', 'x', 'y'].every((key) => (one?.[key] ?? 0) === (other?.[key] ?? 0));

/** The squares of a `board`, so many of them, `size`, each way within its `rim`, that shapes are laid on. */
export function gridOf(board, size, rim) {
    const side = board[2] - 2 * rim;
    const unit = side / size;
    const [left, top] = [board[0] + rim, board[1] + rim];
    const corner = ({ x = 0, y = 0 }) => [left + x * unit, top + y * unit];
    const around = ([x, y], laid) => {
        const [columns, rows] = sizeOf(laid);

        return on(size, { ...laid, x: Math.round((x - left) / unit - columns / 2), y: Math.round((y - top) / unit - rows / 2) });
    };

    return {
        board, unit, corner, around, floor: [left, top, side, side],
        over: ([x, y], laid) => around([x, y - ABOVE_FINGER - sizeOf(laid)[1] / 2 * unit], laid),
        moved: (laid, [x, y]) => on(size, { ...laid, x: (laid.x ?? 0) + Math.round(x / unit), y: (laid.y ?? 0) + Math.round(y / unit) }),
        touches: (point, laid) => farFrom(boxOf(laid, corner(laid), unit), point) < unit / 2,
    };
}

/** Makes a canvas as fine as its screen, and tells how wide and high it is, and what is ringed in it in gold. */
export function readied(pen) {
    const { canvas } = pen;
    const [wide, high] = [canvas.clientWidth, canvas.clientHeight];

    Object.assign(canvas, { width: Math.round(wide * devicePixelRatio), height: Math.round(high * devicePixelRatio) });
    pen.scale(devicePixelRatio, devicePixelRatio);

    return { wide, high, gold: getComputedStyle(canvas).getPropertyValue('--gold') };
}

/** Draws the shade under a shape from its corner, softer and farther down under what `isRaised`. */
export function shaded(pen, laid, [x, y], unit, isRaised) {
    const shade = new Path2D();
    const [aside, down] = isRaised ? [RAISED / 2, RAISED] : [unit * .03, unit * .08];

    for (const [column, row] of squaresOf(laid)) shade.rect(x + column * unit + aside, y + row * unit + down, unit, unit);
    pen.fillStyle = SHADE;
    if (isRaised) Object.assign(pen, { shadowColor: SOFT, shadowBlur: 2 * RAISED * devicePixelRatio });
    pen.fill(shade);
    pen.shadowColor = 'transparent';
}

/** Draws a box with its corners so `round`, and its shade so far `down`. */
export function slab(pen, [x, y, wide, high], color, round = 4, down = 3) {
    for (const [fill, lower] of [[SHADE, down], ...(color ? [[color, 0]] : [])]) {
        pen.fillStyle = fill;
        pen.beginPath();
        pen.roundRect(x, y + lower, wide, high, round);
        pen.fill();
    }
}

/** All around these squares, and none of what is between two of them. */
function edges(squares, [x, y], unit) {
    const path = new Path2D();
    const has = (column, row) => squares.some((square) => square[0] === column && square[1] === row);

    for (const [column, row] of squares) {
        for (const [aside, down, from, to] of [[0, -1, [0, 0], [1, 0]], [0, 1, [0, 1], [1, 1]], [-1, 0, [0, 0], [0, 1]], [1, 0, [1, 0], [1, 1]]]) {
            if (has(column + aside, row + down)) continue;
            path.moveTo(x + (column + from[0]) * unit, y + (row + from[1]) * unit);
            path.lineTo(x + (column + to[0]) * unit, y + (row + to[1]) * unit);
        }
    }

    return path;
}

/** Draws with `pen` all around a shape from its corner. */
export function outlined(pen, laid, corner, unit, color, width, dashes = []) {
    pen.setLineDash(dashes);
    Object.assign(pen, { lineCap: 'square', strokeStyle: color, lineWidth: width }).stroke(edges(squaresOf(laid), corner, unit));
    pen.setLineDash([]);
}

/** Where a pointer is on a canvas, from its left and top. */
export function pointOn(canvas) {
    const { left, top } = canvas.getBoundingClientRect();

    return ({ clientX, clientY }) => [clientX - left, clientY - top];
}

const isOne = (one, other) => one?.set === other?.set && one?.shape === other?.shape;

/**
 * Lets the pointer that went `down` move over a `grid` what it has `touched` beside that, or what is held there already, turn that by a click, and put it back by one where it came
 * from. `now` tells what is `held` by then, and has it `choose` that, and turn it.
 */
export function hold(down, pointAt, grid, touched, now) {
    const from = pointAt(down);
    const isNew = Boolean(touched) && !isOne(now().held, touched);
    const moved = isNew ? touched : now().held;
    if (!moved || (!touched && !isIn(grid.board, from))) return;

    // A mouse hides nothing of what it holds
    const lifted = down.pointerType === 'mouse' ? grid.around : grid.over;
    if (isNew) now().choose(lifted(from, moved));

    let isDragged = false;
    follow(down, (move) => {
        const by = pointAt(move).map((each, way) => each - from[way]);
        const { held, choose } = now();
        // Another finger may have turned it since
        const latest = isOne(held, moved) ? held : moved;

        isDragged ||= Math.hypot(...by) > SLOP;
        if (!isDragged) return;
        const to = touched ? lifted(pointAt(move), latest) : grid.moved(lying(moved, latest.lie), by);
        if (!same(to, held)) choose(to);
    }, ({ type }) => {
        if (type !== 'pointerup' || isDragged || isNew) return;
        if (!touched && grid.touches(from, moved)) now().turnHeld();
        else now().choose(touched ? null : grid.around(from, moved));
    });
}

/** What a board that shows as the pile `id` does as its seat holds something over it, for `hold`. */
export const holderOf = (id, offer, act) => ({
    held: offer.held?.laid,
    choose: (laid) => act.choose(laid && { type: 'lay', pile: id, set: laid.set, laid }),
    turnHeld: () => act.choose(offer.holding(turned)),
});
