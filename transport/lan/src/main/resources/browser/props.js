// What moves on the set of a game show, as the app's PropFace and Prop have it. Lengths are in cells, of which all of a set is so many wide
import { BULBS } from './bulbs.js';
import { h } from './dom.js';
import { COASTING, HITTING, STEPPING, STOPS, STRIKES, stopsOf, turning } from './heard.js';
import { reeled, reeling } from './moneyface.js';
import { pictureAt } from './pieces.js';
import { raced, racing } from './racing.js';
import { gamesOf } from './reels.js';
import { slotted, spinning } from './slots.js';
import { LIT, TOWER } from './tower.js';
import { orderOf } from './track.js';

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

// How long a roulette wheel takes, when it has come out and goes back, and how far it and its ball turn and lie, as the app's RouletteFace has it
const SPINNING = 5100;
const COMES = 350;
const GOES = 4700;
const FIT = .86;
const TURN = 540;
const LAPS = 5;
const TRACK = 1.065;
const POCKET = .67;
const LEAVES = 2000;
const LIFT = .1;
const GROWS = .35;
const TOP = 3;
// In pockets a second, as the app's RouletteWheel has it
const LANDING = 50;

// How long a die takes to pop in its bubble, and how both move, as the app's PopDieFace has it
const POPPING = 700;
const LANDS = .8;
const HOPS = 3;
const OUT = 20;
const AROUND = 9;
const HIGH = 8;
const NEARER = .35;
const PRESSED = .08;

// How many ways it can lie, each of which has a picture of every face, and how many more there are of it in the air
const WAYS = 4;
const IN_AIR = 12;
const pictureOfDie = (picture) => pictureAt(picture, 6, 6);

// How long the bill that takes a lit sum comes, laughs and goes, how long its Whammy pulls each face, and which of its pictures those are, as the app's LitSum and LitSumFace have it, and how far aside it is before and after, for how wide it is
const [COMING, LAUGHING, LEAVING] = [1300, 3100, 900];
const PULLS = 130;
const LAUGHS = ['50%', '100%', '0%'];
const ASIDE = `${100 * (1 + .86) / 2 / .86}%`;

// How much is seen of a tower's film as that passes
const UNLIT = .08;

// How often each way is measured, in milliseconds. In between, the browser has it go straight
const FRAME = 16;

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

/** Where the ball of a roulette wheel is after so many `millis`, as its `strikes` have it: how many pockets ahead of its own, how far out, and how many pockets off the wheel. */
function bounced(millis, around, strikes) {
    const [first] = strikes;
    if (millis < first.at) {
        const left = first.at - millis;
        const landing = LANDING / 1000;
        const landed = first.before / 100;
        const slowing = Math.max((LAPS * around - landed - landing * first.at) / first.at ** 2, 0);
        const fallen = Math.max((millis - LEAVES) / (first.at - LEAVES), 0);

        return [landed + (landing + slowing * left) * left, TRACK - (TRACK - POCKET) * fallen ** 2, 0];
    }

    const next = strikes.findIndex(({ at }) => millis < at);
    if (next < 0) return [strikes.at(-1).before / 100, POCKET, 0];

    const { at: from, before, high = 0 } = strikes[next - 1];
    const { at: to, before: then } = strikes[next];
    const by = (millis - from) / (to - from);

    return [(before + (then - before) * by) / 100, POCKET, high / 100 * 4 * by * (1 - by)];
}

/** How a roulette wheel is after so many `millis`: how far it has turned, and where its ball's shadow is on it, with the ball up the screen and bigger the higher it is. */
function spun({ stop = 0, hasDoubleZero = true, strikes = STRIKES }, millis) {
    const turned = -TURN * (1 - millis / SPINNING) ** 2;
    const around = hasDoubleZero ? 38 : 37;
    const [ahead, out, high] = bounced(millis, around, strikes);
    const angle = (180 + turned + ahead * 360 / around) * Math.PI / 180;
    const [left, top] = [50 + 50 * out * Math.cos(angle), 50 + 50 * out * Math.sin(angle)];
    const lift = Math.sqrt(high / TOP);

    return {
        wheel: { rotate: `${turned - stop * 360 / around}deg` },
        shade: { left: `${left}%`, top: `${top}%` },
        ball: { left: `${left}%`, top: `${top - 50 * LIFT * lift}%`, scale: 1 + GROWS * lift },
    };
}

/** Where the die in a bubble is, and how near, once so much of its time is done. */
function popped({ x, y }, done) {
    const ahead = Math.max(1 - done / LANDS, 0);
    const hop = Math.abs(Math.sin(HOPS * Math.PI * ahead)) * ahead;
    const out = OUT * ahead ** 2;

    return {
        left: `${50 + x * (1 - ahead ** 2) + out * Math.cos(AROUND * ahead)}%`,
        top: `${50 + y * (1 - ahead ** 2) + out * Math.sin(AROUND * ahead) - HIGH * hop}%`,
        scale: 1 + NEARER * hop,
    };
}

/** How a prop moves: how long for, on a set how high, and where it is after so much of that. */
const wayOf = ({ type, path = [], from = 0, to = from }) => (type === 'climb'
    ? { millis: (to - from) * STEPPING + (to > STEPS ? FALLING : 0), high: 36, at: (millis) => climbed(from, to, millis) }
    : { millis: path.length && (ROWS + 1) * HITTING, high: 78, at: (millis) => fallen(path, millis / HITTING) });

const posed = ([x, y, turn], high) => ({ left: `${x / WIDE * 100}%`, top: `${y / high * 100}%`, rotate: `${turn}deg` });

const spokenRace = (horses, ways) => orderOf({ horses, ways }).slice(0, 3).map((horse, at) => `${['1st', '2nd', '3rd'][at]} ${horses[horse]}`).join(', ') || 'at the gate';

const spokenSlots = ({ wilds = [], pays = 0, free, bonus, isStill }) => (bonus ? `${gamesOf(bonus)} free games, ${bonus.picks - (bonus.popped ?? []).length} to pick`
    : [free && `free game ${free.played} of ${free.of}`, isStill ? `${wilds.length} wild` : `${pays} won`].filter(Boolean).join(', '));

const spokenReels = ({ spins, pays = 0, free }) => (free && !free.played ? `${free.of} free games won`
    : [free && !free.isOver && `free game ${free.played} of ${free.of} at ${free.times ?? 1}x`, spins || free?.isOver ? `${pays} won` : free ? '' : 'ready'].filter(Boolean).join(', '));

/** The props that count up what their player wins themselves, as the app's `Prop.countsWins`. */
export const COUNTS_WINS = ['slotScreen', 'moneyReels'];

export const spokenProp = ({ type, dollars, path, rest, face, pocket = '0', from = 0, to = from, picture, digits = '', horses, ways, ...screen }) => (type === 'litSum' ? `$${dollars}` : type === 'tower' ? `${LIT[picture] ?? 'Dark'} ${digits}`.trim() : type === 'roulette' ? `ball in ${pocket}` : type === 'horseRace' ? spokenRace(horses, ways) : type === 'slotScreen' ? spokenSlots(screen) : type === 'moneyReels' ? spokenReels(screen) : type === 'popDie' ? `${face} up` : type === 'sleeper' ? (rest === 'AWAKE' ? 'awake' : 'asleep') : type === 'climb' ? (to > STEPS ? 'over the edge' : `at step ${to}`) : path ? `chip in slot ${path.at(-1) / 2 + 1}` : 'no chip');

const written = (look) => Object.entries(look).map((each) => each.join(': ')).join('; ');
const percent = (length, all) => `${length / all * 100}%`;

/** A tower that is out, and not seen from above, as the app's TowerFace has it: what is behind its window, then its picture, and last the light on that. */
function tower({ from = 0, to = from, picture, digits = '', isFlashing }) {
    const { width, height, top, bottom, window: hole, pictures, beside, numerals, apart, base: { under } } = TOWER;
    const place = (box, aside = 0) => ({ left: percent(box.left + aside, width), top: percent(box.top, height), width: percent(box.right - box.left, width), height: percent(box.bottom - box.top, height) });
    const onFilm = (at, aside) => h('i', { style: written({ ...place(pictures[at % 3], aside), 'background-position': pictureAt(at, 3, 7) }) });

    const stops = Array.from({ length: stopsOf({ from, to }) + 1 }, (_, back) => [(to - back + STOPS) % STOPS, back * beside]);
    const at = Object.keys(LIT).indexOf(picture);
    const lit = pictures[at % 3];
    const light = lit && { '--lit': `${percent((lit.left + lit.right) / 2, width)} ${percent((lit.top + lit.bottom) / 2, height)}` };

    return h('div', { class: 'standing', style: written({ '--width': width, '--height': height, '--top': top, '--bottom': bottom, '--base': under.top, '--picture': pictures[1].right - pictures[1].left, ...light }) },
        h('div', { class: 'glazed', style: `clip-path: inset(${percent(hole.top, height)} ${percent(width - hole.right, width)} ${percent(height - hole.bottom, height)} ${percent(hole.left, width)})` },
            lit && h('i', { class: 'light' }),
            stops.length > 1 && h('div', { class: 'film' }, stops.filter(([stop]) => stop).flatMap(([stop, aside]) => [0, 1, 2].map((row) => onFilm(stop * 3 - 3 + row, aside)))),
            lit && onFilm(at),
            h('svg', { class: isFlashing && 'flashing', viewBox: `0 0 ${width} ${height}` }, [...digits].map((digit, position) => h('path', { d: numerals[digit], transform: `translate(${position * apart})` })))),
        h('i', { class: 'body' }),
        lit && h('i', { class: 'light on-it' }));
}

/** A sum in light bulbs, which are out once it has been taken, with the bill that takes it. */
function litSum({ dollars, isTaken }) {
    const rows = [...`$${dollars}`].map((letter) => BULBS[letter]);
    const lit = rows.flatMap((letter, index) => letter.flatMap((row, y) => [...row].flatMap((bulb, x) => (bulb === ' ' ? [] : [[index * (row.length + 1) + x, y]]))));
    const round = (radius) => lit.map(([x, y]) => `M${x - radius} ${y}a${radius} ${radius} 0 1 0 ${2 * radius} 0a${radius} ${radius} 0 1 0 ${-2 * radius} 0`).join('');

    return [
        h('div', { class: 'sign' }, h('svg', { class: isTaken && 'out', viewBox: `-.5 -.5 ${rows.length * (rows[0][0].length + 1) - 1} ${rows[0].length}` }, h('path', { d: round(.5) }), h('path', { d: round(.4) }))),
        isTaken && h('i', { class: 'bill' }),
    ];
}

/** With what moves in it where that comes to rest. */
export function drawProp(pile, position, looks, die) {
    const prop = pile.pieces[position];
    const set = (inside, look) => h('div', { class: `card filling prop ${prop.type} ${prop.rest ?? ''} ${looks}`, role: 'img', style: look, 'data-die': die, 'data-prop': JSON.stringify(prop) }, inside);
    if (prop.type === 'tower') return set(prop.isOut && tower(prop), `--faces: ${prop.faces ?? 0}`);
    if (prop.type === 'litSum') return set(litSum(prop));
    if (prop.type === 'horseRace') return set(racing());
    if (prop.type === 'slotScreen') return set(slotted(prop));
    if (prop.type === 'moneyReels') return set(reeled(prop));
    if (prop.type === 'sleeper') return set(['bed', 'button', 'up'].map((part) => h('i', { class: part })));

    if (prop.type === 'roulette') {
        const { wheel, shade, ball } = spun(prop, SPINNING);

        return set(h('div', { class: `bowl ${prop.hasDoubleZero === false ? 'single' : ''}` }, h('i', { class: 'rim' }), h('i', { class: 'wheel', style: written(wheel) }), h('i', { class: 'shade', style: written(shade) }), h('i', { class: 'ball', style: written(ball) })));
    }

    if (prop.type === 'popDie') {
        const picture = pictureOfDie((prop.face - 1) * WAYS + prop.turn);

        return set([h('i', { class: 'cube', style: `${written(popped(prop, 1))}; background-position: ${picture}` }), h('i', { class: 'dome' })]);
    }

    const { millis, high, at } = wayOf(prop);
    const isEmpty = prop.type === 'chipDrop' && !millis;

    return set(!isEmpty && h('i', { style: written(posed(at(millis), high)) }));
}

/** Has an element `go` some way in so many `millis`, as it looks after each, when so much of that is done. */
function go(element, millis, look) {
    const frames = Math.ceil(millis / FRAME);

    element?.animate(Array.from({ length: frames + 1 }, (_, frame) => look(frame / frames * millis, frame / frames)), { duration: millis });
}

/** Has what moves in the `drawn` prop go its way to there. */
export function act(drawn) {
    const prop = JSON.parse(drawn.dataset.prop);
    if (prop.type === 'litSum') return prop.isTaken && take(drawn);
    if (prop.type === 'horseRace') return raced(drawn.firstChild);
    if (prop.type === 'slotScreen') return spinning(drawn.firstChild);
    if (prop.type === 'moneyReels') return reeling(drawn.firstChild);
    if (prop.type === 'tower') return drawn.querySelector('.film')?.animate({ opacity: [UNLIT, UNLIT], translate: [percent(-stopsOf(prop) * TOWER.beside, TOWER.width), '0%'] }, { duration: turning(prop) });
    if (prop.type === 'sleeper') return sleep(prop.rest, [...drawn.children]);
    if (prop.type === 'prizeWheel') {
        const turn = (prop.turned ?? 0) * 360 / prop.wedges.length;

        // What is left of its way is the square of what is left of its time
        return drawn.animate({ rotate: prop.isOnEdge ? [`x ${turn}deg`, 'x 0deg'] : [`${-turn}deg`, '0deg'] }, { duration: COASTING, easing: 'cubic-bezier(.3333, .6667, .6667, 1)' });
    }
    if (prop.type === 'roulette') {
        const aside = { translate: '0%', scale: 1, easing: 'ease-in-out' };
        const out = { translate: `${100 * (drawn.clientWidth / drawn.clientHeight - 1)}%`, scale: FIT, easing: 'ease-in-out' };
        drawn.firstChild.animate([aside, { ...out, offset: COMES / SPINNING }, { ...out, offset: GOES / SPINNING }, aside], { duration: SPINNING });

        return ['wheel', 'shade', 'ball'].forEach((part) => go(drawn.querySelector(`.${part}`), SPINNING, (millis) => spun(prop, millis)[part]));
    }

    if (prop.type === 'popDie') {
        const [cube, dome] = drawn.children;
        cube.animate(Array.from({ length: IN_AIR }, (_, step) => ({ backgroundPosition: pictureOfDie(6 * WAYS + step), easing: 'step-end', offset: step / IN_AIR })), { duration: POPPING * LANDS });
        go(cube, POPPING, (_, done) => popped(prop, done));

        return go(dome, POPPING, (_, done) => ({ scale: 1 - PRESSED * Math.exp(-7 * done) * Math.cos(16 * done) }));
    }

    const { millis, high, at } = wayOf(prop);
    go(drawn.firstChild, millis, (time) => posed(at(time), high));
}

/** As the app's LitSumFace. */
function take(drawn) {
    const duration = COMING + LAUGHING + LEAVING;
    const [stands, goes] = [COMING / duration, (COMING + LAUGHING) / duration];
    const bill = drawn.querySelector('.bill');

    drawn.querySelector('svg').animate([{ opacity: 1 }, { opacity: 1, offset: goes }, { opacity: 0, offset: goes }, { opacity: 0 }], { duration });
    bill.animate([{ opacity: 1, translate: `-${ASIDE}` }, { opacity: 1, translate: '0%', offset: stands }, { opacity: 1, translate: '0%', offset: goes }, { opacity: 1, translate: ASIDE }], { duration });
    bill.animate([...LAUGHS, LAUGHS[0]].map((face) => ({ backgroundPosition: face, easing: 'step-end' })), { duration: PULLS * LAUGHS.length, iterations: (COMING + LAUGHING) / PULLS / LAUGHS.length });
}

/** As the app's SleeperFace. */
function sleep(rest, [bed, button, up]) {
    const millis = RESTS[rest];
    const look = (element, at) => go(element, millis, (_, done) => at(done));

    if (rest === 'AWAKE') return look(up, (done) => ({ scale: `1 ${1 - CROUCH * Math.exp(-4 * done) * Math.cos(10 * done)}` }));
    if (rest === 'ASLEEP') {
        look(up, (done) => ({ opacity: 1, scale: `1 ${1 - CROUCH * done ** 2}` }));
        return [bed, button].forEach((part) => look(part, () => ({ opacity: 0 })));
    }

    look(bed.parentElement, (done) => ({ rotate: `${SHAKE * Math.sin(2 * Math.PI * done)}deg` }));
    look(button, (done) => ({ scale: `1 ${1 - DIP * Math.sin(Math.PI * done)}` }));
}
