// What moves on the set of a game show, as the app's PropFace and Prop have it. Lengths are in cells, of which all of a set is so many wide
import { h } from './dom.js';
import { HITTING, STEPPING } from './heard.js';

const WIDE = 84;

// How many rows of pegs a chip falls past
const ROWS = 13;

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
const FALLING = 1200;

// How tall the climber is
const TALL = 12;

// Where things are for the bed as he sleeps in it is in style.css. How much lower he starts than he sits, how much of the button goes down, and how far the bed shakes with it
const CROUCH = .4;
const DIP = .55;
const SHAKE = .7;

// How long he takes to lie back down, to stir and to spring up, in milliseconds
const RESTS = { ASLEEP: 300, STIRRED: 260, AWAKE: 900 };

// How long a roulette wheel takes, and how far it and its ball turn and lie, as the app's RouletteFace has it
const SPINNING = 4500;
const TURN = 540;
const RUN = 1800;
const SETTLED = .8;
const TRACK = .95;
const POCKET = .67;
const DROPS = .62;
const STILL = .92;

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

/** How far a ball that is dropped has come, of all the way, after so much of its `time`. */
function bounced(time) {
    const [middle, from] = time < 1 / 2.75 ? [0, 0] : time < 2 / 2.75 ? [1.5, .75] : time < 2.5 / 2.75 ? [2.25, .9375] : [2.625, .984375];

    return 7.5625 * (time - middle / 2.75) ** 2 + from;
}

/** How far around a roulette wheel is after so much of its time, and where its ball then is on it. */
function spun({ stop = 0, hasDoubleZero = true }, time) {
    const turned = -TURN * (1 - time) ** 2;
    const out = TRACK - (TRACK - POCKET) * bounced(Math.min(Math.max((time - DROPS) / (STILL - DROPS), 0), 1));
    const angle = (180 + turned + RUN * Math.max((SETTLED - time) / SETTLED, 0) ** 2) * Math.PI / 180;

    return {
        wheel: { rotate: `${turned - stop * 360 / (hasDoubleZero ? 38 : 37)}deg` },
        ball: { left: `${50 + 50 * out * Math.cos(angle)}%`, top: `${50 + 50 * out * Math.sin(angle)}%` },
    };
}

/** How a prop moves: how long for, on a set how high, and where it is after so much of that. */
const wayOf = ({ type, path = [], from = 0, to = from }) => (type === 'climb'
    ? { millis: (to - from) * STEPPING + (to > STEPS ? FALLING : 0), high: 36, at: (millis) => climbed(from, to, millis) }
    : { millis: path.length && (ROWS + 1) * HITTING, high: 78, at: (millis) => fallen(path, millis / HITTING) });

const posed = ([x, y, turn], high) => ({ left: `${x / WIDE * 100}%`, top: `${y / high * 100}%`, rotate: `${turn}deg` });

export const spokenProp = ({ type, path, rest, pocket = '0', from = 0, to = from }) => (type === 'roulette' ? `ball in ${pocket}` : type === 'sleeper' ? (rest === 'AWAKE' ? 'awake' : 'asleep') : type === 'climb' ? (to > STEPS ? 'over the edge' : `at step ${to}`) : path ? `chip in slot ${path.at(-1) / 2 + 1}` : 'no chip');

/** With what moves in it where that comes to rest. */
export function drawProp(pile, position, looks, die) {
    const prop = pile.pieces[position];
    const written = (look) => Object.entries(look).map((each) => each.join(': ')).join('; ');
    const set = (inside) => h('div', { class: `card filling prop ${prop.type} ${prop.rest ?? ''} ${looks}`, role: 'img', 'data-die': die, 'data-prop': JSON.stringify(prop) }, inside);
    if (prop.type === 'sleeper') return set(['bed', 'button', 'up'].map((part) => h('i', { class: part })));

    if (prop.type === 'roulette') {
        const { wheel, ball } = spun(prop, 1);

        return set(h('div', { class: `bowl ${prop.hasDoubleZero === false ? 'single' : ''}` }, h('i', { class: 'wheel', style: written(wheel) }), h('i', { class: 'ball', style: written(ball) })));
    }

    const { millis, high, at } = wayOf(prop);
    const isEmpty = prop.type === 'chipDrop' && !millis;

    return set(!isEmpty && h('i', { style: written(posed(at(millis), high)) }));
}

/** Has an element `go` some way in so many `millis`, as it looks after each. */
function go(element, millis, look) {
    const frames = Math.ceil(millis / FRAME);

    element?.animate(Array.from({ length: frames + 1 }, (_, frame) => look(frame / frames * millis)), { duration: millis });
}

/** Has what moves in the `drawn` prop go its way to there. */
export function act(drawn) {
    const prop = JSON.parse(drawn.dataset.prop);
    if (prop.type === 'sleeper') return sleep(prop.rest, [...drawn.children]);
    if (prop.type === 'roulette') return ['wheel', 'ball'].forEach((part) => go(drawn.querySelector(`.${part}`), SPINNING, (time) => spun(prop, time / SPINNING)[part]));

    const { millis, high, at } = wayOf(prop);
    go(drawn.firstChild, millis, (time) => posed(at(time), high));
}

/** As the app's SleeperFace. */
function sleep(rest, [bed, button, up]) {
    const millis = RESTS[rest];
    const look = (element, at) => go(element, millis, (time) => at(time / millis));

    if (rest === 'AWAKE') return look(up, (done) => ({ scale: `1 ${1 - CROUCH * Math.exp(-4 * done) * Math.cos(10 * done)}` }));
    if (rest === 'ASLEEP') {
        look(up, (done) => ({ opacity: 1, scale: `1 ${1 - CROUCH * done ** 2}` }));
        return [bed, button].forEach((part) => look(part, () => ({ opacity: 0 })));
    }

    look(bed.parentElement, (done) => ({ rotate: `${SHAKE * Math.sin(2 * Math.PI * done)}deg` }));
    look(button, (done) => ({ scale: `1 ${1 - DIP * Math.sin(Math.PI * done)}` }));
}
