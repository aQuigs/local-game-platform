import { h } from './dom.js';

// As the app's Slant.kt, which has what each is, and how tall a block is, for its width
const AWAY = .03;
const LONG = .906;
const BESIDE = .35;
const BEYOND = .15;
const ON_SHEET = .7;
const APART = .045;
const DOT = .06;
const FOOT = .39;
const RISE = .42;
const TALL = 1.2;

/** How high these pieces come to on each other, of which a tall one counts as two. */
export const levels = (pieces) => pieces.length + pieces.filter((piece) => piece.isTall).length;

/** A sheet of so many cells, seen from above its near end. All of it is measured in widths of a cell at that end. */
export function slanted(columns, rows) {
    const width = columns + BESIDE * 2;
    const scale = (away) => 1 / (1 + AWAY * away);
    const up = (away) => LONG * away * scale(away);
    const height = up(rows + BEYOND * 2);

    /** Where a point so many columns and rows from the far left of the cells is seen. */
    function seen(column, row) {
        const away = BEYOND + rows - row;

        return [width / 2 + (column - columns / 2) * scale(away), height - up(away)];
    }

    const path = (...points) => `M${points.map(([column, row]) => seen(column, row).map((each) => each.toFixed(3)).join(' ')).join('L')}`;

    const corners = (left, top, right, bottom) => `${path([left, top], [right, top], [right, bottom], [left, bottom])}Z`;

    /** Where a pile of these pieces lies in its cell, and how wide those are. */
    function lies({ column, row, columns: wide, rows: tall }, pieces) {
        const size = scale(BEYOND + rows - row - tall / 2);
        const [top, bottom] = [row, row + tall].map((each) => seen(0, each)[1]);
        const piece = size * ON_SHEET;
        const foot = (top + bottom) / 2 + piece * FOOT;
        const highest = Math.min(top, foot - piece * (TALL + RISE * (levels(pieces) - 1)));

        return { x: width / 2 + (column - columns / 2) * size, y: highest, w: wide * size, h: bottom - highest, base: bottom - top, piece, under: bottom - foot, rise: piece * RISE };
    }

    function square({ column, row, shade }, glow) {
        const [left, top, right, bottom] = [column + APART, row + APART, column + 1 - APART, row + 1 - APART];
        const [x, y] = [column + .5, row + .5];
        const [cx, cy] = seen(x, y);
        const ways = [[[left, y], [right, y]], [[x, top], [x, bottom]], [[left, top], [right, bottom]], [[left, bottom], [right, top]]];

        return [
            h('path', { class: `square ${glow}`, d: corners(left, top, right, bottom) }),
            h('path', { class: 'ways', d: ways.map((way) => path(...way)).join('') }),
            h('circle', { class: shade.toLowerCase(), cx, cy, r: DOT }),
        ];
    }

    function goal({ column, row, columns: wide, shade }) {
        const [base, tip] = row < rows / 2 ? [row + .94, row + .1] : [row + .06, row + .9];

        return h('path', { class: shade.toLowerCase(), d: `${path([column, base], [column + wide, base], [column + wide / 2, tip])}Z` });
    }

    /** What is printed on it for each of these cells, and any reason to look at one. */
    function sheet(cells) {
        return h('svg', { class: 'print', viewBox: `0 0 ${width} ${height}` },
            h('path', { class: 'frosted', d: corners(-BESIDE / 2, -BEYOND / 2, columns + BESIDE / 2, rows + BEYOND / 2) }),
            cells.flatMap(({ place, glow }) => (place.columns > 1 ? goal(place) : square(place, glow?.[0]?.toLowerCase() ?? ''))),
        );
    }

    // As the rest of a board's
    return { size: { columns: width, rows: height }, lies, sheet };
}
