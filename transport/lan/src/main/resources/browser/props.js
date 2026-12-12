// What moves on the set of a game show, as the app's PropFace and Prop have it. Lengths are in cells, of which all of a set is so many wide
import { h } from './dom.js';

const WIDE = 84;

// How many rows of pegs a chip falls past, and how long from one to the next, in milliseconds
const ROWS = 13;
const HITTING = 300;

// How far down a chip is held, hits the first peg, and lies in the end, and how far it is to the next row of pegs
const HELD = 4.5;
const HIT = 10.4;
const LAID = 61.4;
const ROW = 3.94;

// How fast a chip comes up off a peg, and is pulled down again, so as to hit the next one as long after that as it did this
const OFF = ROW * 2;
const PULL = ROW * 3;

// How far a chip rolls, in degrees, for each cell that it goes aside
const ROLL = 20;

const STEPS = 25;
const STEPPING = 220;
const FALLING = 1200;

// How tall the climber is
const TALL = 12;

// How often each way is measured, in milliseconds. In between, the browser has it go straight
const FRAME = 30;

/** Where the middle of a chip is, and how far it is turned, once it has had the `time` to hit so many pegs, less the first. */
function fallen(path, time) {
    const across = (step) => 1 + 4.5 * (path[step] + 1);
    const hit = Math.min(Math.trunc(time), path.length - 1);
    const since = time - hit;
    if (!hit) return [across(0), HELD + (HIT - HELD) * since ** 2, 0];

    // From the last peg it is further down, where it bounces once
    const from = HIT + ROW * (hit - 1);
    const lasts = hit === path.length - 1 ? (OFF + Math.sqrt(OFF ** 2 + 4 * PULL * (LAID - from))) / (2 * PULL) : 1;
    const y = since < lasts ? from + since * (PULL * since - OFF) : LAID - PULL * (since - lasts) * (2 - since);
    const x = across(hit - 1) + (across(hit) - across(hit - 1)) * Math.min(since / lasts, 1);

    return [x, y, (x - across(0)) * ROLL];
}

/** Likewise of a climber, after so many `millis`. */
function climbed(from, to, millis) {
    const walk = (to - from) * STEPPING;
    const at = from + Math.min(millis, walk) / STEPPING;
    const stride = Math.sin(at * Math.PI);
    const fall = to > STEPS ? Math.max(millis - walk, 0) / FALLING : 0;

    return [
        7 + 2.4 * at + 8 * fall,
        32.4 - .68 * at - TALL / 2 - .7 * Math.abs(stride) + fall * (50 * fall - 10),
        5 * stride + 220 * fall,
    ];
}

/** How a prop moves: how long for, on a set how high, and where it is after so much of that. */
const wayOf = ({ type, path = [], from = 0, to = from }) => (type === 'climb'
    ? { millis: (to - from) * STEPPING + (to > STEPS ? FALLING : 0), high: 36, at: (millis) => climbed(from, to, millis) }
    : { millis: path.length && (ROWS + 1) * HITTING, high: 78, at: (millis) => fallen(path, millis / HITTING) });

const posed = ([x, y, turn], high) => ({ left: `${x / WIDE * 100}%`, top: `${y / high * 100}%`, rotate: `${turn}deg` });

export const spokenProp = ({ type, path, from = 0, to = from }) => (type === 'climb' ? (to > STEPS ? 'over the edge' : `at step ${to}`) : path ? `chip in slot ${path.at(-1) / 2 + 1}` : 'no chip');

/** With what moves in it where that comes to rest. */
export function drawProp(pile, position, looks, die) {
    const prop = pile.pieces[position];
    const { millis, high, at } = wayOf(prop);
    const isEmpty = prop.type === 'chipDrop' && !millis;

    return h('div', { class: `card filling prop ${prop.type} ${looks}`, role: 'img', 'data-die': die, 'data-prop': JSON.stringify(prop) },
        !isEmpty && h('i', { style: Object.entries(posed(at(millis), high)).map((each) => each.join(': ')).join('; ') }));
}

/** Has what moves in the `drawn` prop go its way to there. */
export function act(drawn) {
    const { millis, high, at } = wayOf(JSON.parse(drawn.dataset.prop));
    const frames = Math.ceil(millis / FRAME);

    drawn.firstChild?.animate(Array.from({ length: frames + 1 }, (_, frame) => posed(at(frame / frames * millis), high)), { duration: millis });
}
