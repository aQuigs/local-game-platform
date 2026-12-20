import { h } from './dom.js';
import { dieAt } from './pieces.js';

// As the app's MatBoard.kt: the mat's dots in each row from the first seat's left, its rows from that seat's end, and the ring around a dot
// each seat holds, in seat order
const [ACROSS, ROWS] = [4, 6];
const COLORS = ['RED', 'BLUE', 'YELLOW', 'GREEN'];
const RINGS = ['#1b1b1b', '#7a3fb5'];

/** The spinner, for the players whose hands are on the host's phone to read the call from: whose spin, then its call once it stands, with a `timer`, and the mat small below, for who holds which dot. */
export function matBoard(pile, players, timer) {
    const [{ held, turn, call, degrees }] = pile.pieces;
    const [spins] = pile.rolls;

    const dot = (spot, r, attributes) => h('circle', { cx: spot % ACROSS + .5, cy: ROWS - Math.floor(spot / ACROSS) - .5, r, ...attributes });

    return h('div', { class: 'mat live', 'aria-label': pile.label },
        // Nobody's among the rules
        players[turn] && h('p', {}, `${players[turn]}'s spin`),
        h('div', { class: 'face' }, h('div', { class: 'spinner', 'data-die': dieAt(pile, 0), 'data-face': spins }, h('i', { style: `rotate: ${degrees}deg` }))),
        h('p', { class: 'call' }, timer && [call.finger, h('i', { class: call.dye }), call.dye]),
        h('svg', { viewBox: `0 0 ${ACROSS} ${ROWS}` },
            held.map((_, spot) => dot(spot, .4, { class: COLORS[spot % ACROSS] })),
            held.flatMap((finger, spot) => finger ? [dot(spot, .22, { style: `--dye: ${RINGS[finger.seat]}` })] : [])));
}
