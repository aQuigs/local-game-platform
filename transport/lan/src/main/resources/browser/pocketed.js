import { h, style } from './dom.js';
import { along, cueBoard, onTheWay, toward } from './cueboard.js';
import { CUE_RING, FINE, MAKES, QUARTER, RINGS, VIEW } from './pocketplan.js';
import { HALF_TURN } from './poolplan.js';
import { ahead, holding, isInHand, left, sideOf, sighted, stick, struck, turned } from './pocketing.js';
import { at } from './pooling.js';

// All as in the app's PocketedBoard.kt, which says why

const { shader: SHADER, cue: CUE, teams: TEAMS } = MAKES.CLASSIC;

const LOOK = {
    SHADER, sighted, struck, turned, holding, isInHand, stick,
    TAKES: { hasAim: 1 },
    RADIUS: CUE_RING,
    ABOVE: { WIDE: VIEW.HALF, LONG: VIEW.HALF, HIGH: VIEW.ABOVE },
    isPicturedFromAbove: true,
    painted: style({ paint: CUE }),
    between: (from, to, by) => ({
        ...to,
        rings: to.rings.map((now) => {
            const was = from.rings.find(({ number }) => number === now.number);
            return was ? { ...now, ...onTheWay(was, now, by) } : now;
        }),
    }),
    aiming: (cue) => along(VIEW.aiming, cue),
    watching: (board, cue) => toward(VIEW.watching, [0, 0], ahead(sideOf(board, at(cue)))),
    heading: (board, cue, seat) => (seat === cue.seat ? sideOf(board, at(cue)) : Math.max(board.sides.indexOf(seat), 0)) * QUARTER * Math.PI / HALF_TURN,

    shows(board, cue, hasAim) {
        const rings = isInHand(board) ? [...board.rings, { number: 0, x: cue.x, y: cue.y }] : board.rings;

        return {
            at: Array.from({ length: RINGS }, (_, index) => (rings[index] ? [...at(rings[index]), (rings[index].z ?? 0) / FINE, (rings[index].team ?? -1) + 1] : [0, 0, -9, -1])).flat(),
            hasAim: hasAim ? 1 : 0,
        };
    },
};

/** The board, with how many rings each team has left, by one of them. */
export const pocketedBoard = (pile, seat, move, act, players) => cueBoard(LOOK, pile, seat, move, act, h('div', { class: 'rings-left' }, pile.pieces[1].teams.map((seats, team) =>
    h('div', {}, h('i', { style: style({ paint: TEAMS[team] }) }), h('b', {}, String(left(pile.pieces[1], team))), h('span', {}, seats.map((each) => players[each]).join(' + '))))));
