// The spaces of a board that are lit and clicked as they are printed, as the app's Outline.kt and Outlined.kt have them
import { PRINTED } from './boards.js';
import { h } from './dom.js';
import { OUTLINES } from './outlines.js';

// How wide a board is in what its outlines are told in, which start from the upper left corner of the square at its foot
const WIDE = 1000;

const turn = ([x, y], quarters) => Array.from({ length: quarters }).reduce(([across, down]) => [WIDE - down, across], [x, y]);

/** The corners of the space of a `board` that has this `name`, once that is `turned` so many quarters clockwise, if its outline is known. */
export const cornersOf = (board, name, turned = 0) => OUTLINES[board]?.[name]?.map((corner) => turn(corner, turned));

/** How much higher than wide a board is. */
const above = (board) => (PRINTED[board].rows / PRINTED[board].columns - 1) * WIDE;

/** What is clicked for the space with those `corners`, in the cell of a pile in that `column` and `row`. It is as large as the board, and cut to their shape. */
export function space(board, corners, column, row) {
    const { columns, rows } = PRINTED[board];
    const shape = corners.map(([x, y]) => `${x / WIDE * 100}% ${(y + above(board)) / (WIDE + above(board)) * 100}%`).join(', ');
    const [left, top, width, height] = [-column, -row, columns, rows].map((cells) => `calc(var(--space) * ${cells})`);

    return h('i', { class: 'space', 'data-corners': corners.join(' '), style: `left: ${left}; top: ${top}; width: ${width}; height: ${height}; clip-path: polygon(${shape})` });
}

/** How far a point of the window that is not in a `space` is from it, in pixels. */
export function farFromSpace(space, clientX, clientY) {
    const { left, bottom, width } = space.getBoundingClientRect();
    const [x, y] = [(clientX - left) / width * WIDE, WIDE - (bottom - clientY) / width * WIDE];
    const points = space.dataset.corners.split(' ').map((corner) => corner.split(',').map(Number));
    const sides = points.map((from, at) => [from, points[(at + 1) % points.length]]);

    return Math.min(...sides.map(([[x1, y1], [x2, y2]]) => {
        const [across, down] = [x2 - x1, y2 - y1];
        const part = Math.min(Math.max(((x - x1) * across + (y - y1) * down) / (across ** 2 + down ** 2), 0), 1);

        return Math.hypot(x - x1 - across * part, y - y1 - down * part);
    })) * width / WIDE;
}

/** What is printed on a `board`, `turned` so many quarters clockwise, with all but the spaces that are `lit` dimmed if there are any, each by its corners before that. */
export function litPrint(board, turned, lit) {
    const high = WIDE + above(board);
    const around = lit.map((corners) => `M${corners.join(' ')}Z`).join('');
    const drawn = (looks, d) => h('svg', { class: looks, viewBox: `0 ${-above(board)} ${WIDE} ${high}` }, h('path', { d }));

    return h('div', { class: 'ground', 'aria-hidden': 'true', style: `rotate: ${turned * 90}deg; transform-origin: 50% ${100 - 50 * WIDE / high}%` },
        around && [drawn('unlit', `M0 ${-above(board)}H${WIDE}V${WIDE}H0Z${around}`), drawn('wash', around)]);
}
