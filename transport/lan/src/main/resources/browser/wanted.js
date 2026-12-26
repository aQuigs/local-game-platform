import { ANYWHERE, MONEY, OCEAN, SOUNDINGS } from './soundings.js';
import { TUNES } from './tower.js';

// What each prop may be heard with, as the app's `Prop.sounds`: a change to one is a change to both, as HeardAlikeTest makes sure. It imports
// only what needs no page, since that runs it without one
const CALLED = { CASH_MACHINE: 'CASH', GREEN_MACHINE: 'GREEN', TRIPLE_RED_HOT: 'REDHOT' };
const PROPS = {
    roulette: ['BALL_ROLLED', 'BALL_STRUCK', 'BALL_RATTLED'],
    prizeWheel: ['PIN_PASSED'],
    popDie: ['DIE_POPPED'],
    tower: ['MOTOR_TURNED', 'MOTOR_STOPPED', 'MOTOR_STOPPED_SOON', ...TUNES],
    slotScreen: OCEAN,
    horseRace: ['BUGLE_BLOWN', 'GATE_OPENED', 'HORSES_GALLOPED', 'HORSES_SLOWED', 'CROWD_ROARED'],
    ...Object.fromEntries(['chipDrop', 'climb', 'litSum', 'sleeper', 'slideBoard'].map((type) => [type, ['PROP_HIT']])),
};

function heardOf({ type, isAside, cabinet }) {
    if (isAside) return [];
    if (type === 'moneyReels') return [...MONEY.filter((name) => name.startsWith(CALLED[cabinet])), 'PRESSED'];

    return PROPS[type] ?? [];
}

/** All that may be heard at a table with those `piles`, its own first, as the app's `TableView.sounds`. */
export const wanted = (piles) => [...new Set([
    ...piles.flatMap(({ kind = 'CARD' }) => SOUNDINGS[kind]),
    ...piles.flatMap(({ pieces }) => pieces.filter(Boolean).flatMap(heardOf)),
    ...ANYWHERE,
])];
