import { h } from './dom.js';
import { dieAt } from './pieces.js';

// As the app's MatBoard.kt, which says why: the mat's dots in each row from the first seat's left, its rows from that seat's end, the ring
// around a dot each seat holds, in seat order, and how long the arrow takes to come to rest, as roll.js turns it
const [ACROSS, ROWS] = [4, 6];
const COLORS = ['RED', 'BLUE', 'YELLOW', 'GREEN'];
const RINGS = ['#1b1b1b', '#7a3fb5'];
const SPINNING = 1200;

// How many spins there had been when last drawn, and when the call of the newest one is to be read
let spun;
let readAt = 0;

/** The spinner, for the players whose hands are on the host's phone to read the call from: whose spin, then its call, and the mat small below, for who holds which dot. */
export function matBoard(pile, players) {
    const [{ held = [], turn = 0, call, degrees = 0 }] = pile.pieces;
    const [spins = 0] = pile.rolls ?? [];
    if (spun !== undefined && spins !== spun) readAt = performance.now() + SPINNING;
    spun = spins;

    const at = (spot) => [spot % ACROSS + .5, ROWS - Math.floor(spot / ACROSS) - .5];
    const dots = Array.from({ length: ACROSS * ROWS }, (_, spot) => h('circle', { cx: at(spot)[0], cy: at(spot)[1], r: .4, class: COLORS[spot % ACROSS] }));
    const fingers = held.flatMap((finger, spot) => finger ? [h('circle', { cx: at(spot)[0], cy: at(spot)[1], r: .22, fill: RINGS[finger.seat] })] : []);

    return h('div', { class: 'mat live', 'aria-label': pile.label },
        h('p', {}, `${players[turn] ?? ''}'s spin`),
        h('div', { class: 'face' }, h('div', { class: 'spinner', 'data-die': dieAt(pile, 0), 'data-face': `${call.finger} ${call.dye}` }, h('i', { style: `rotate: ${degrees}deg` }))),
        h('p', { class: 'call', style: `animation-delay: ${Math.max(0, readAt - performance.now())}ms` }, call.finger, h('i', { class: call.dye }), call.dye),
        h('svg', { viewBox: `0 0 ${ACROSS} ${ROWS}` }, dots, fingers));
}
