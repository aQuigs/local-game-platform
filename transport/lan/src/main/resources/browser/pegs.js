import { h } from './dom.js';

// As the app's PegBoard.kt, which says why, for how far apart the tracks are
const LONG = 36;
const HIGH = 11;
const FIRST = 4.4;
const STEP = .7;
const TRACKS = [0, 1, 2];

const along = (hole) => FIRST + (hole + Math.floor(hole / 5) * .5) * STEP;
const LAST = along(34);

const around = (x, y, radius, degrees) => [x + radius * Math.cos(degrees * Math.PI / 180), y + radius * Math.sin(degrees * Math.PI / 180)];

function holeAt(track, hole) {
    if (hole < 1) return [FIRST + (hole - 1.5) * STEP, 1 + track];
    if (hole <= 35) return [along(hole - 1), 1 + track];
    if (hole <= 45) return around(LAST, HIGH / 2, 4.5 - track, -90 + (hole - 35) * 180 / 11);
    if (hole <= 80) return [along(80 - hole), 10 - track];
    if (hole <= 85) return around(FIRST, 7.25, 2.75 - track, 90 + (hole - 80) * 30);
    if (hole <= 120) return [along(hole - 86), 4.5 + track];
    return [LAST + 1.4, HIGH / 2];
}

const line = (track) => `M${FIRST - STEP / 2} ${1 + track}H${LAST}a${4.5 - track} ${4.5 - track} 0 0 1 0 ${9 - 2 * track}H${FIRST}`
    + `a${2.75 - track} ${2.75 - track} 0 0 1 0 ${-5.5 + 2 * track}H${LAST + STEP / 2}M${FIRST - STEP * 3} ${1 + track}h${STEP * 2}`;

const TICKS = [5, 10, 15, 20, 25, 30].flatMap((hole) => [1, 4.5, 8].map((top) => `M${(along(hole - 1) + along(hole)) / 2} ${top - .45}v2.9`)).join('');

const HOLES = [...TRACKS.flatMap((track) => Array.from({ length: 122 }, (_, at) => holeAt(track, at - 1))), holeAt(0, 121)].map(([x, y]) => `M${x} ${y}h0`).join('');

/** A wooden board with the pegs of `pile` in its holes. */
export function pegBoard(pile, onclick) {
    // In the order they always are, for each to move from where it was
    const pegs = pile.pieces.map(({ track, hole }) => ({ track, at: holeAt(track, hole) }));

    // A button even when it does nothing, for a new node would not show a peg move
    return h('button', { class: `peg-board ${onclick ? 'can' : ''}`, onclick, disabled: !onclick, 'aria-label': pile.label },
        h('svg', { viewBox: `0 0 ${LONG} ${HIGH}` },
            TRACKS.map((track) => h('path', { class: `groove on-${track}`, d: line(track) })),
            h('path', { class: 'ticks', d: TICKS }),
            h('path', { class: 'holes', d: HOLES }),
            pegs.flatMap(({ track, at: [x, y] }) => ['edge', `on-${track}`].map((looks) => h('path', { class: `peg ${looks}`, d: 'M0 0v-1.3', style: `transform: translate(${x}px, ${y}px)` }))),
        ));
}
