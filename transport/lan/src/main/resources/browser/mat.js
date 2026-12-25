import { h, style } from './dom.js';
import { follow, SLOP } from './drag.js';
import { ACROSS, COLORS, dotsOf, Grips, ROWS } from './grips.js';
import { dieAt } from './pieces.js';
import { timed } from './tray.js';

// As the app's MatBoard.kt: the marks on the dots each seat holds, in seat order, on a mat with everyone's fingers
const MARKS = ['#1b1b1b', '#7a3fb5', '#f26fb4', '#28c3d4'];
const FINGERS = ['INDEX', 'MIDDLE', 'RING', 'PINKY'];

// What this seat's fingers are, on which mat of which match, and what that is now
let grips;
let playing;
let onMat;
let waiting;

const vinyl = () => document.querySelector('.mat.own .vinyl');

/** The mark of a seat on the mat of a pile, whose own player alone has fingers on it where it is one's own. */
const markOf = ({ seat }, of) => MARKS[seat === undefined ? of : 0];

/** Makes what the fingers on this seat's mat make now, and looks again when they may make more. */
function settle() {
    clearTimeout(waiting);
    if (!onMat || !vinyl()) return;

    const { mat, spins, touches, isHolding, act } = onMat;
    const { width, height } = vinyl().getBoundingClientRect();
    const now = performance.now();
    const live = touches.filter(([, from]) => from <= now).map(([touch]) => touch);
    const was = grips.taken;
    const made = grips.moves(mat, spins, live, dotsOf(width, height), now, isHolding);

    // As soon as a dot may be touched, for a finger that waits on it to lose no time in a race
    const next = Math.min(...touches.map(([, from]) => from).filter((from) => from > now), grips.due ?? Infinity);
    if (next < Infinity) waiting = setTimeout(settle, next - now);

    // First of all, in a race
    for (const move of made) act.play(move);
    if (grips.taken !== was) {
        if (grips.taken !== undefined) act.hear('KNOCK');
        if (!made.length) act.show();
    }
}

/** All of the mat of a pile, small. */
const smallMat = ({ id, pieces: [{ held }] }) => {
    const dot = (spot, r, attributes) => h('circle', { cx: spot % ACROSS + .5, cy: ROWS - Math.floor(spot / ACROSS) - .5, r, ...attributes });

    return h('svg', { viewBox: `0 0 ${ACROSS} ${ROWS}` },
        held.map((_, spot) => dot(spot, .4, { class: COLORS[spot % ACROSS] })),
        held.flatMap((tip, spot) => (tip ? [dot(spot, .24, { class: 'mark', style: style({ mark: markOf(id, tip.seat) }) })] : [])));
};

const smallMats = (piles, players) => h('div', { class: 'others', style: style({ across: Math.min(piles.length, 4), rows: Math.ceil(piles.length / 4), small: `${piles.length > 3 ? 36 : 48}px` }) }, piles.map((pile) => h('figure', { class: isPlayedBy(pile.pieces[0], pile.id.seat) ? '' : 'out' }, smallMat(pile), h('figcaption', {}, players[pile.id.seat]))));

const isPlayedBy = ({ held, landing }, seat) => landing.includes(seat) || held.some((tip) => tip && tip.seat === seat);

/** The one of `piles` that `seat` plays on here, if it does, where it has everyone's name on it. */
export const matOf = (piles, seat) => piles.find(({ id, pieces: [mat] }) => mat.landing && (id.seat ?? seat) === seat && isPlayedBy(mat, seat));

/** Each player by the mark of their fingers on the `mat` they share. */
const marked = (mat, players) => h('p', { class: 'whose' }, players.map((name, seat) => h('span', { class: isPlayedBy(mat, seat) ? '' : 'out', style: style({ mark: MARKS[seat] }) }, name)));

/**
 * The mats of a game, one for all or one for each seat, in the order of `piles`. One that `seat` plays on here has the call at its head, over the mats of the others, if each has
 * their own, and who has which mark on it, if all share it. Anyone else is shown the spinner, to read the call from: whose spin, then its call once it stands, with a `timer`, and
 * the mats small below, for who holds which dot.
 */
export function matBoard(piles, players, seat, { match, timer, hold }, touches, act) {
    const own = matOf(piles, seat);
    const [first] = piles;
    const pile = own ?? first;
    const [mat] = pile.pieces;
    const { turn, landing, call, degrees } = mat;
    const [spins] = pile.rolls;

    const spinner = h('div', { class: 'face' }, h('div', { class: 'spinner', 'data-die': dieAt(pile, 0), 'data-face': spins }, h('i', { style: `rotate: ${degrees}deg` })));
    // Nobody's among the rules
    const whose = (tag) => players.length > 0 && h(tag, {}, landing ? 'Everyone’s spin' : `${players[turn]}'s spin`);
    const color = [h('i', { class: call.dye }), call.dye];

    onMat = undefined;
    if (!own) {
        return h('div', { class: 'mat live', 'aria-label': pile.label },
            whose('p'), spinner,
            h('p', { class: 'call' }, timer && [call.finger, ...color]),
            first.id.seat === undefined ? [smallMat(first), landing && marked(mat, players)] : smallMats(piles, players));
    }

    const of = `${match} ${seat}`;
    if (playing !== of) [playing, grips] = [of, new Grips(seat, SLOP)];
    onMat = { mat, spins, touches: touches.map((touch) => [touch, act.liveFrom(touch)]), isHolding: Boolean(hold), act };
    // Once it is drawn
    clearTimeout(waiting);
    waiting = setTimeout(settle);

    const others = piles.filter((each) => each !== own);
    const at = (spot) => ({ x: spot % ACROSS, y: Math.floor(spot / ACROSS) });
    const taker = mat.held[grips.taken]?.seat;

    return h('div', { class: 'mat live own', 'aria-label': pile.label },
        h('div', { class: 'head' },
            h('span', { class: 'logo' }), spinner,
            timer ? [
                h('span', { class: 'called', style: style({ finger: FINGERS.indexOf(call.finger) }) }),
                h('p', { class: 'call' }, whose('small'), h('b', {}, call.finger), h('span', {}, ...color)),
                h('span', { class: 'time', ...timed(timer) }),
            ] : whose('p')),
        others.length > 0 && smallMats(others, players),
        h('div', { class: 'vinyl' },
            mat.held.map((tip, spot) => h('div', { class: `disc ${COLORS[spot % ACROSS]} ${tip ? (tip.seat === seat ? 'mine' : 'theirs') : ''}`, style: style({ ...at(spot), mark: tip ? markOf(own.id, tip.seat) : 'none' }) })),
            taker !== undefined && h('div', { class: `taken ${at(grips.taken).y === ROWS - 1 ? 'top' : ''} ${{ 0: 'left', [ACROSS - 1]: 'right' }[at(grips.taken).x] ?? ''}`, role: 'status', style: style({ ...at(grips.taken), mark: markOf(own.id, taker) }) }, h('b', {}, `${players[taker]} has it!`))),
        own.id.seat === undefined && marked(mat, players));
}

function placed({ clientX, clientY }) {
    const { left, top } = vinyl().getBoundingClientRect();

    return [clientX - left, clientY - top];
}

addEventListener('pointerdown', (down) => {
    if (!onMat || down.button || !down.target.closest?.('.mat.own .vinyl')) return;

    const { pointerId } = down;
    const mine = grips;

    down.preventDefault();
    mine.down(pointerId, placed(down), performance.now());
    settle();
    // What pops up would cover the call, and a hand on the mat has no finger free to put it away
    onMat?.act.putAway();

    follow(down, (move) => {
        if (!vinyl()) return;
        mine.moved(pointerId, placed(move), performance.now());
        settle();
    }, ({ type }) => {
        mine.up(pointerId, performance.now(), type === 'pointercancel');
        settle();
    });
});
