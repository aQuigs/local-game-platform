import { h, liked } from './dom.js';
import { follow } from './drag.js';
import { NEAR, along, beyond, cueBoard, dragged, heldCue, hold, onTheWay } from './cueboard.js';
import { FARTHEST, FINE } from './cueplan.js';
import { BALL, BALLS, FACE, POCKETS, SHADERS, VIEW } from './poolplan.js';
import { at } from './cueing.js';
import { called, holding, marked, sighted, slid, stick, struck, tipOf, tipped, turned } from './pooling.js';
import { spinBetween, spunBetween } from './spin.js';
import { turnsOf } from './traced.js';

// All as in the app's PoolBoard.kt, which says why

const ringed = (place, radius) => (place ? [...place, radius] : [0, 0, 0]);
const isCentered = (cue) => !cue.aside && !cue.above;

const LOOK = {
    get SHADER() { return liked('pool', SHADERS); },
    sighted, struck, turned, holding,
    TAKES: { turn: 4, lines: 2, ringed: 3 },
    RADIUS: BALL,
    ABOVE: { WIDE: VIEW.HALF_WIDE, LONG: VIEW.HALF_LONG, HIGH: VIEW.ABOVE },
    isInHand: (table) => Boolean(table.inHand),
    stick: (table, cue, by) => stick(table.balls, cue, by),
    between: (from, to, by) => ({
        ...to,
        balls: to.balls.map((now) => {
            const was = from.balls.find(({ number }) => number === now.number);
            return was ? { ...now, ...onTheWay(was, now, by), turned: spunBetween(was, now, by), spin: spinBetween(was, now, by) } : now;
        }),
    }),
    aiming: VIEW.aiming,
    watching: (table, cue) => along(VIEW.watching, cue),
    heading: () => 0,

    /** What is called, or has to be hit first, is ringed, the ball only until the cue strikes. */
    shows(table, cue, hasAim) {
        const balls = table.inHand ? [...table.balls, { number: 0, x: cue.x, y: cue.y }] : table.balls;
        const call = cue.fast ? undefined : called(table, cue);
        const ball = cue.fast ? undefined : marked(table, call);
        const pocket = POCKETS[cue.fast ? cue.pocket : call?.[1]];

        return {
            at: Array.from({ length: BALLS }, (_, index) => (balls[index] ? [...at(balls[index]), (balls[index].z ?? 0) / FINE + BALL, balls[index].number] : [0, 0, -9, -1])).flat(),
            turn: turnsOf(balls, BALLS),
            lines: [hasAim ? 1 : 0, table.inHand === 'BEHIND_LINE' ? 1 : 0],
            ringed: [...ringed(ball && at(ball), BALL * 1.4), ...ringed(pocket?.at, (pocket?.radius ?? 0) + .007)],
        };
    },

    /** The cue with what a pointer clicks there called, or as it was. */
    named(table, cue, seen, point) {
        const touched = (all) => all.reduce((best, each) => (each[0] < best[0] ? each : best), [NEAR]);
        const [, ball] = touched(table.balls.filter(({ number }) => table.calls?.includes(number)).map((each) => [beyond(seen, [...at(each), BALL], BALL, point), each.number]));
        const [, pocket] = touched(POCKETS.map((each, index) => [beyond(seen, [...each.at, 0], each.radius, point), index]));
        const { pocket: _, ...rest } = cue;

        if (ball !== undefined) return { ...rest, ball };
        const call = pocket !== undefined && called(table, cue);
        return call ? { ...cue, ball: call[0], pocket } : cue;
    },

    /** How far the tip is from the middle of the face of the cue ball, in halves of that. */
    handled: ({ aside = 0, above = 0 }) => ({ face: FACE, aside: aside / FARTHEST * FACE, above: above / FARTHEST * FACE }),
    onHeld: (cue) => document.querySelector('.pool-center')?.toggleAttribute('disabled', isCentered(cue)),
    handles: (cue) => [
        h('div', { class: 'pool-face', role: 'img', 'aria-label': 'Where the cue strikes the ball' }, h('i')),
        h('button', { class: 'pool-center', disabled: isCentered(cue), onclick: () => heldCue() && hold(tipped(heldCue(), [0, 0]), true) }, 'Center'),
    ],
};

export const poolBoard = (pile, move, act) => cueBoard(LOOK, pile, undefined, move, act);

addEventListener('pointerdown', (down) => {
    const face = down.target.closest?.('.pool-face');
    if (!face || !heldCue() || down.button) return;

    down.preventDefault();
    const reach = face.clientWidth / 2 * FACE;
    let tip = tipOf(heldCue());
    let was = down;
    dragged(true);
    follow(down, (move) => {
        tip = slid(tip, [(move.clientX - was.clientX) / reach, (was.clientY - move.clientY) / reach]);
        was = move;
        if (heldCue()) hold(tipped(heldCue(), tip));
    }, () => {
        dragged(false);
        if (heldCue()) hold(heldCue(), true);
    });
});
