// The spaces of a board that are lit and clicked as they are printed, as the app's Outline.kt and Outlined.kt have them
import { PRINTED } from './boards.js';
import { h } from './dom.js';
import { OUTLINES } from './outlines.js';

// How wide a board is in what its outlines are told in, which start from the upper left corner of the square at its foot
const WIDE = 1000;

function turn([x, y], angle) {
    const [across, down] = [x - WIDE / 2, y - WIDE / 2];

    return [across * Math.cos(angle) - down * Math.sin(angle), across * Math.sin(angle) + down * Math.cos(angle)].map((from) => Math.round(WIDE / 2 + from));
}

/** The corners of the space of a `board` that has this `name`, once that is `turned` so many of its sides clockwise, if its outline is known. */
export const cornersOf = (board, name, turned = 0) => OUTLINES[board]?.[name]?.map((corner) => turn(corner, 2 * Math.PI * turned / PRINTED[board].sides));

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

const traced = (spaces) => spaces.map((corners) => `M${corners.join(' ')}Z`).join('');
const drawn = (board, looks, d) => h('svg', { class: looks, viewBox: `0 ${-above(board)} ${WIDE} ${WIDE + above(board)}` }, h('path', { d }));

/** Those of its spaces that are `lit` over what lies on them, each by its corners, in a wider line of light with a dark one behind it. */
export const litOver = (board, lit) => lit.length > 0 && h('div', { class: 'ground litover', 'aria-hidden': 'true' }, ['backing', 'wash'].map((looks) => drawn(board, looks, traced(lit))));

/** What is printed on a `board`, `turned` so many of its sides clockwise, with all but the spaces that are `lit` dimmed if there are any, and those that the last move `moved` a piece from or to tinted, each by its corners before that. */
export function litPrint(board, turned, lit, moved) {
    const high = WIDE + above(board);
    const [around, last] = [lit, moved].map(traced);

    return h('div', { class: 'ground', 'aria-hidden': 'true' },
        h('div', { style: `rotate: ${turned * 360 / PRINTED[board].sides}deg; transform-origin: 50% ${100 - 50 * WIDE / high}%` },
            last && drawn(board, 'last', last), around && [drawn(board, 'unlit', `M0 ${-above(board)}H${WIDE}V${WIDE}H0Z${around}`), drawn(board, 'wash', around)]));
}
