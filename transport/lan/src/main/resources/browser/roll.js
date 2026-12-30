import { comparable } from './heard.js';
import { keyOf } from './offer.js';
import { dieAt, drawSpots } from './pieces.js';
import { isStillWanted } from './screens.js';
import { sound } from './sound.js';

// How long the first die of a roll takes to come to rest, how much longer each one after it, and how often it shows another face
const TUMBLE = 500;
const LATER = 100;
// Any more than this land along with the last of them, or dozens would keep their player waiting
const IN_TURN = 8;
const FACE = 70;

// So many dice sound like one that is rolled, and more like a handful
const A_FEW = 2;
const clack = sound('die', 3);
const clatter = sound('dice', 3);
// All of these, as the app's `Cue`
export const ROLL_CUES = { DIE_ROLLED: clack, DICE_ROLLED: clatter };

/** Where the dice lie that have been rolled since the host showed `before`, as the app's `rolled` has it. */
export function rolled(before, now) {
    if (!now || before?.match !== now.match) return [];

    const [was, is] = comparable(before.view, now.view);
    const were = new Map(was.piles.map(({ id, rolls = [] }) => [keyOf(id), rolls]));
    const isRolled = ({ id, rolls }, position) => rolls[position] !== (were.get(keyOf(id))?.[position] ?? 0);

    return is.piles.filter(({ pieces }) => pieces.length).flatMap((pile) => [...(pile.rolls ?? []).keys()].filter((position) => isRolled(pile, position)).map((position) => dieAt(pile, position)));
}

// How far one that hangs swings to either side as a string of it is cut, until it is at rest
const JOLT = [['translateY(5%) rotate(11deg)', 0], ['rotate(-7deg)', .2], ['rotate(4.5deg)', .42], ['rotate(-2.6deg)', .64], ['rotate(1.2deg)', .84], ['none', 1]].map(([transform, offset]) => ({ transform, offset }));
const JOLTING = 1600;

/** Swings each that hangs and shows another picture `now` than in the view `before`, as the app's `hanging`. */
export function jolt(page, before, now) {
    const hanging = [...page.querySelectorAll('[data-hangs]')].filter((piece) => !isStillWanted(piece));
    if (!hanging.length) return;

    const [were, are] = [before, now].map(({ piles }) => new Map(piles.flatMap((pile) => pile.pieces.map((piece, position) => [dieAt(pile, position), piece?.picture]))));

    for (const piece of hanging) {
        const at = piece.dataset.hangs;
        if (were.has(at) && were.get(at) !== are.get(at)) piece.animate(JOLT, { duration: JOLTING, easing: 'ease-out' });
    }
}

/** Lets dice at these `places` be heard, and those whose faces are seen tumble to rest. */
export function roll(page, places) {
    if (!places.length) return;

    const dice = [...page.querySelectorAll('[data-die]')].filter(({ dataset }) => places.includes(dataset.die));

    (dice.length > A_FEW ? clatter : clack)();
    if (matchMedia('(prefers-reduced-motion: reduce)').matches) return;

    dice.filter(({ dataset }) => dataset.face).forEach(tumble);
}

/** Shakes `node` side to side so many `times`, `far` at first and less each time, for so many `ms`, unless motion is to be reduced. */
export function shake(node, times, far, ms) {
    if (!node || matchMedia('(prefers-reduced-motion: reduce)').matches) return;

    node.animate(Array.from({ length: times + 1 }, (_, step) => ({ translate: `calc(${(step % 2 ? 1 : -1) * (1 - step / times)} * ${far})` })), { duration: ms });
}

function tumble(die, position) {
    const duration = TUMBLE + LATER * Math.min(position, IN_TURN - 1);
    // Two do not tumble alike
    const way = position % 2 ? -1 : 1;

    die.animate([
        { transform: `translateY(-60%) rotate(${540 * way}deg)`, easing: 'ease-in' },
        { transform: `rotate(${220 * way}deg)`, offset: .35, easing: 'ease-out' },
        { transform: `translateY(-20%) rotate(${90 * way}deg)`, offset: .6, easing: 'ease-in' },
        { transform: 'none' },
    ], { duration });
    if (die.matches('.odd')) die.querySelector('.face').animate([{ opacity: 0 }, { opacity: 0 }], { duration: duration * .8 });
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
