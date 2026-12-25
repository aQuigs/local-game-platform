import { beats, comparable, keptOf } from './heard.js';
import { keyOf } from './offer.js';
import { dieAt, drawSpots, pictureAt } from './pieces.js';
import { act } from './props.js';
import { kept, sound } from './sound.js';
import { TUNES } from './tower.js';

// How long the first die of a roll takes to come to rest, how much longer each one after it, and how often it shows another face
const TUMBLE = 500;
const LATER = 100;
// Any more than this land along with the last of them, or dozens would keep their player waiting
const IN_TURN = 8;
const FACE = 70;

// How far a wheel turns, and how long that takes it, which is as long as it is heard
const SPIN = 1440;
const SPINNING = 1200;

// How long a tray is shaken, which is as long as it is heard, and how often it goes to the other side
const SHAKING = 1430;
const SHAKES = 20;

// What a slot machine is heard with, as the app's `OceanCue`
const OCEAN = ['PRESSED', 'BOOSTED', 'HORN_FEW', 'HORN_SOME', 'HORN_MANY', 'HORN_BIG', 'STOPPED', 'CHEST', 'HELD', 'BURST', 'WILD', 'CHORD', 'COUNTING', 'COUNTED', 'SPLASH', 'OPENED', 'POPPED', 'TUNE', 'FREE_TUNE'];
const OCEAN_CUES = Object.fromEntries(OCEAN.map((name) => [name, sound(`slot_${name.toLowerCase()}`, 1)]));
// Those that are kept going, as the app's `Kept`
const KEPT = Object.fromEntries(['HORN_FEW', 'HORN_SOME', 'HORN_MANY', 'HORN_BIG', 'HELD', 'COUNTING', 'TUNE', 'FREE_TUNE'].map((name) => [name, kept(`slot_${name.toLowerCase()}`, { isTune: name.endsWith('TUNE') })]));

// What a Cash Machine, a Green Machine and Triple Red Hot 7s are heard with, as the app's `MoneyCue`, of which the reels of the first stop with any of four, and those of these that are kept going
const MONEY = ['CASH_ONE', 'CASH_TWO', 'CASH_FIVE', 'CASH_ZERO', 'CASH_COUNTED', 'GREEN_PRESSED', 'GREEN_STOPPED', 'GREEN_SMALL', 'GREEN_MIDDLE', 'GREEN_LARGE', 'GREEN_COUNTED',
    ...['PRESSED', 'SET', 'STOPPED_1', 'STOPPED_2', 'STOPPED_3', 'BONUS_1', 'BONUS_2', 'BONUS_3', 'BELL', 'WILD_1', 'WILD_2', 'WILD_3', 'COUNTED', 'WON', 'START', 'TIMES', 'TOLD'].map((name) => `REDHOT_${name}`)];
const MONEY_CUES = { CASH_STOPPED: sound('cash_stopped', 4), ...Object.fromEntries(MONEY.map((name) => [name, sound(name.toLowerCase(), 1)])) };
// All that any of them is heard with, whether as it goes or as a key of it is pressed
export const SLOT_CUES = { ...OCEAN_CUES, ...MONEY_CUES };
const MONEY_KEPT = ['CASH_TURNING', 'CASH_TEN', 'CASH_WAITING', 'CASH_ZEROS', 'CASH_RED', 'CASH_WIN_2', 'CASH_WIN_5', 'CASH_WIN_15', 'CASH_WIN_20', 'CASH_WIN_25', 'CASH_WIN_99', 'CASH_WIN_199', 'CASH_WIN_499', 'CASH_WIN_ON',
    'GREEN_TUNE_1', 'GREEN_TUNE_2', 'GREEN_TUNE_3', 'GREEN_TUNE_4', 'GREEN_COUNTING', 'REDHOT_TURNING', 'REDHOT_TUNE', 'REDHOT_HELD', 'REDHOT_COUNTING', 'REDHOT_FIRE', 'REDHOT_FREE_TUNE'];
for (const name of MONEY_KEPT) KEPT[name] = kept(name.toLowerCase(), { isTune: name !== 'CASH_TEN' });

// So many dice sound like one that is rolled, and more like a handful
const A_FEW = 2;
const clack = sound('die', 3);
const clatter = sound('dice', 3);
const patter = sound('pigs', 3);
const rattle = sound('tray', 1);
const ticking = sound('wheel', 1);
const BEATS = { ...SLOT_CUES, PROP_HIT: sound('claves', 1), PIN_PASSED: sound('flapper', 3), BALL_ROLLED: sound('rolling', 1), BALL_STRUCK: sound('ball', 3), BALL_RATTLED: sound('rattle', 3), DIE_POPPED: sound('pop', 1), BUGLE_BLOWN: sound('bugle', 1), GATE_OPENED: sound('bell', 1), HORSES_GALLOPED: sound('hooves', 3), HORSES_SLOWED: sound('hooves_slowed', 1), CROWD_ROARED: sound('crowd', 1), MOTOR_TURNED: sound('tower_motor', 3), MOTOR_STOPPED: sound('tower_motor_stopped', 1), MOTOR_STOPPED_SOON: sound('tower_motor_stopped_soon', 1), ...Object.fromEntries(TUNES.map((tune) => [tune, sound(`tower_${tune.toLowerCase()}`, 1)])) };

// How long what is kept going takes to fade away once it is over, if it does not say, in so many steps, as in the app's TableCues
const [FADING, FADES] = [600, 12];

// What each prop keeps going, by where it is
const keeping = new Map();

// The last two rows of a pig's pictures, with one that will touch another not there yet
const TUMBLING = Array.from({ length: 12 }, (_, step) => ({ backgroundPosition: pictureAt(12 + step, 6, 4), translate: '0', easing: 'step-end' }));

/** Where the dice lie that have been rolled since the host showed `before`, as the app's `rolled` has it. */
export function rolled(before, now) {
    if (!now || before?.match !== now.match) return [];

    const [was, is] = comparable(before.view, now.view);
    const were = new Map(was.piles.map(({ id, rolls = [] }) => [keyOf(id), rolls]));
    const isRolled = ({ id, rolls }, position) => rolls[position] !== (were.get(keyOf(id))?.[position] ?? 0);

    return is.piles.filter(({ pieces }) => pieces.length).flatMap((pile) => [...(pile.rolls ?? []).keys()].filter((position) => isRolled(pile, position)).map((position) => dieAt(pile, position)));
}

// How far one that hangs swings to either side as a string of it is cut, until it is at rest
const SWUNG = [['translateY(5%) rotate(11deg)', 0], ['rotate(-7deg)', .2], ['rotate(4.5deg)', .42], ['rotate(-2.6deg)', .64], ['rotate(1.2deg)', .84], ['none', 1]].map(([transform, offset]) => ({ transform, offset }));
const SWINGING = 1600;

/** Swings each that hangs at the table and shows another picture than in the view `before`, as the app's `hanging`. */
export function swing(page, before, now) {
    if (matchMedia('(prefers-reduced-motion: reduce)').matches) return;

    const were = new Map(before.piles.flatMap((pile) => pile.pieces.map((piece, position) => [dieAt(pile, position), piece?.picture])));
    const others = now.piles.flatMap((pile) => pile.pieces.flatMap((piece, position) => ((were.get(dieAt(pile, position)) ?? piece?.picture) === piece?.picture ? [] : [dieAt(pile, position)])));

    for (const piece of page.querySelectorAll('[data-hangs]')) {
        if (others.includes(piece.dataset.hangs) && !piece.closest('.shows')) piece.animate(SWUNG, { duration: SWINGING, easing: 'ease-out' });
    }
}

/** Lets dice at these `places` be heard, and those whose faces are seen tumble to rest. */
export function roll(page, places) {
    if (!places.length) return;

    const dice = [...page.querySelectorAll('[data-die]')].filter(({ dataset }) => places.includes(dataset.die));

    const tray = dice[0]?.closest('.shaker');
    const isWheel = dice.some((die) => die.matches('.spinner'));
    const props = dice.filter((die) => die.dataset.prop);
    for (const prop of props) {
        const going = prop.dataset.prop;
        const shown = JSON.parse(going);
        // Not once it is gone from the page, as when the game ends
        beats(shown).forEach(([cue, after]) => setTimeout(() => prop.isConnected && prop.dataset.prop === going && BEATS[cue](), after));
        keep(prop, keptOf(shown));
    }
    if (!props.length) (tray ? rattle : isWheel ? ticking : dice.some((die) => die.matches('.pig')) ? patter : dice.length > A_FEW ? clatter : clack)();
    shake(tray, SHAKES, '4%', SHAKING);
    if (matchMedia('(prefers-reduced-motion: reduce)').matches) {
        props.forEach(wait);
        return;
    }

    dice.filter(({ dataset }) => dataset.face || dataset.prop).forEach(tumble);
}

/**
 * Keeps each of `told` going for `prop`, from and until when it says, as the app's `Keeping`: anything it kept before stops, unless it starts that again at once, which
 * goes on. What would be over before it starts is not heard, and all of it stops once the prop is gone from the page.
 */
function keep(prop, told) {
    const all = told.filter(([, from, until]) => until > from);
    const place = prop.dataset.die;
    const { timers = [], on = new Set() } = keeping.get(place) ?? {};
    timers.forEach(clearTimeout);
    const set = (name, volume) => {
        KEPT[name](volume, 1);
        if (volume) on.add(name);
        else on.delete(name);
    };
    for (const name of on) if (!all.some(([kept, from]) => kept === name && !from)) set(name, 0);

    const later = (after, then) => setTimeout(() => (prop.isConnected ? then() : [...on].forEach((name) => set(name, 0))), after);
    keeping.set(place, {
        on,
        timers: all.flatMap(([name, from, until, fades = FADING]) => [later(from, () => set(name, 1)), ...Array.from({ length: FADES }, (_, step) => later(until + (step + 1) * fades / FADES, () => set(name, 1 - (step + 1) / FADES)))]),
    });
}

/** Has what moves in a prop stay where it was for as long as it would take, since where it comes to is not to be seen sooner. */
function wait(prop) {
    act(prop);
    for (const { effect } of prop.getAnimations({ subtree: true })) effect.updateTiming({ easing: 'step-end' });
}

/** Shakes `node` side to side so many `times`, `far` at first and less each time, for so many `ms`, unless motion is to be reduced. */
export function shake(node, times, far, ms) {
    if (!node || matchMedia('(prefers-reduced-motion: reduce)').matches) return;

    node.animate(Array.from({ length: times + 1 }, (_, step) => ({ translate: `calc(${(step % 2 ? 1 : -1) * (1 - step / times)} * ${far})` })), { duration: ms });
}

function tumble(die, position) {
    if (die.dataset.prop) return act(die);

    if (die.matches('.spinner')) {
        die.animate([{ rotate: `${-SPIN}deg` }, { rotate: '0deg' }], { duration: SPINNING, easing: 'cubic-bezier(0, 0, .2, 1)' });
        return;
    }

    const duration = TUMBLE + LATER * Math.min(position, IN_TURN - 1);
    const isPig = die.matches('.pig');
    // A pig turns in its pictures, and two do not tumble alike
    const way = isPig ? 0 : position % 2 ? -1 : 1;

    die.animate([
        { transform: `translateY(-60%) rotate(${540 * way}deg)`, easing: 'ease-in' },
        { transform: `rotate(${220 * way}deg)`, offset: .35, easing: 'ease-out' },
        { transform: `translateY(-20%) rotate(${90 * way}deg)`, offset: .6, easing: 'ease-in' },
        { transform: 'none' },
    ], { duration });
    if (isPig) die.firstChild.animate(TUMBLING, { duration: duration * .8, iterationStart: position % 2 / 2 });
    else if (die.matches('.odd')) die.querySelector('.face').animate([{ opacity: 0 }, { opacity: 0 }], { duration: duration * .8 });
    else turn(die, performance.now() + duration * .8);
}

/** Has a die show one face after another `until` then, and at last the one it has by now, if that is still seen. */
function turn(die, until, shown = Number(die.dataset.face)) {
    const face = Number(die.dataset.face);
    if (!face) return;

    const passing = performance.now() < until;
    const next = passing ? (shown + Math.floor(Math.random() * 5)) % 6 + 1 : face;

    die.replaceChildren(...drawSpots(next));
    if (passing) setTimeout(() => turn(die, until, next), FACE);
}
