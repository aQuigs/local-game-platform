// What the reels of a Cash Machine, a Green Machine and Triple Red Hot 7s come to and are heard with, as the app's MoneyReels and MoneyCues.kt have it: a change to one is a change to both, as
// MoneyAlikeTest makes sure. Times are in milliseconds

import { mod } from './live.js';

// A place with nothing on it, a reel that does not turn in a spin, how many places of a reel are in sight on a machine with rows, how often another of the bills on a Green
// Machine grows, and how long each line that won is shown on one with lines
export const [BLANK, STANDS, ROWS, GROWS_EVERY, LINE_EVERY] = ['-', -1, 3, 1700, 1200];
// What stands for any other symbol, and what wins free games
export const [WILD, BONUS] = ['T', '*'];
export const WORTHS = { 1: 1, 2: 2, 5: 5, T: 10, W: 20, F: 50, H: 100, D: 500, M: 1000 };

/**
 * Reels with all that they are only told where that is not as here, whether they only say that free games were won, when they rest, when what they pay is counted, whether their last spin
 * stopped with a bonus in sight on every one, and whether the last of three is awaited behind two of those.
 */
export const settled = (reels) => {
    const { spins = [], pays = 0, credits = 0, waits = 0, counts = 0, grows = 0, lines = [], won = 0, free } = reels;
    const all = spins.map(({ at, stops, from = 0, isRed = false }) => ({ at, stops, from, isRed, rests: Math.max(...stops, 0) }));
    const rests = all.at(-1)?.rests ?? 0;
    const bonuses = (all.at(-1)?.at ?? []).map((at, reel) => column(reels, reel, at).includes(BONUS));

    return {
        ...reels, spins: all, pays, credits, waits, counts, grows, lines, won, isTelling: Boolean(free) && !all.length && !free.isOver, rests, done: rests + waits + counts,
        isBonus: bonuses.length > 0 && bonuses.every(Boolean), isHeld: bonuses.length === 3 && bonuses[0] && bonuses[1],
    };
};

/** How long what `settled` reels do takes, as the app's `Prop.millis`. */
export const lasts = ({ rests, done, grows }) => Math.max(done, rests + grows);

/** What is on a reel at a place of its ring, however far around, and those in sight from one down, where a machine shows whole rows. */
export const letter = ({ rings }, reel, place) => {
    const ring = rings[reel % rings.length];

    return ring[mod(place, ring.length)];
};
export const column = (reels, reel, place) => Array.from({ length: ROWS }, (_, row) => letter(reels, reel, place + row));

/** How they stand or go after so many `millis`, as the app's `MoneyReels.under`: the last spin to have set off by then, with which it is, or before that one in which nothing turns. */
export const under = ({ spins, from }, millis) => {
    const at = spins.findLastIndex((spin) => millis >= spin.from);

    return [at, spins[at] ?? { at: from, stops: from.map(() => STANDS), from: 0 }];
};

/** Whether what a reel shows counts so many `millis` into a spin: once it has stopped, but a zero only behind another digit that has. */
export const counts = (reels, { at, stops }, reel, millis) => {
    const shown = (each) => (each < reels.played && stops[each] <= millis ? letter(reels, each, at[each]) : BLANK);

    return shown(reel) !== BLANK && at.some((_, each) => each <= reel && WORTHS[shown(each)]);
};

/** How much of what they pay is counted after so many `millis`. */
export const counted = ({ pays, rests, waits, counts, done }, millis) => (!pays || millis >= done ? pays : Math.ceil(pays * Math.max(millis - rests - waits, 0) / counts));

// On a Cash Machine: how long after a stop it is heard to wait for another, or has the others spin again, and how long a 10 is heard that nothing is awaited after
const [WAITING, ALARMS, TEN] = [225, 430, 900];

// How soon each of these fades: what is cut off by a stop or a count, the turning of its reels, and a 10
const [AT_ONCE, SOON, SLOWLY] = [60, 150, 350];

const DIGITS = { 1: 'CASH_ONE', 2: 'CASH_TWO', 5: 'CASH_FIVE', 0: 'CASH_ZERO', Z: 'CASH_ZERO' };

// What a win of up to so much is counted to. One of more than the most goes on after so long with a part of that over and over
const COUNTED = [[2, 'CASH_WIN_2'], [5, 'CASH_WIN_5'], [15, 'CASH_WIN_15'], [20, 'CASH_WIN_20'], [25, 'CASH_WIN_25'], [99, 'CASH_WIN_99'], [199, 'CASH_WIN_199'], [Infinity, 'CASH_WIN_499']];
const [MOST, LONGEST] = [499, 9200];

// The most that is only heard to be won, and not to be counted up to its end
const AT_A_GLANCE = 20;

// On a Green Machine: when its tune starts, how long before a reel stops that is heard, and how long after its reels rest a count starts and ends
const [TUNE_AT, AHEAD, COUNTS_AT, ENDS_AT, TUNES] = [63, 15, 23, 15, 4];

// On Triple Red Hot 7s: how long after its reels set off how much a free game pays bursts out, when the tune of those starts, and the fire of them once they are won, how long both go on for want
// of more, and how long the fire does while its player has not started them. The tune of the reels goes on for so long after a spin and then fades, or sooner as free games are won, and so do both of
// those as they are over
const [TIMES, FREE_TUNE_AT, FIRE_AT, LINGERS, WAITS_ON] = [150, 500, 1700, 2000, 60000];
const [TUNES_FOR, TUNE_FADES, WON_FADES, OVER_FADES] = [15000, 3000, 600, 300];

// What each machine is heard with as its reels set off, what those keep going, and what as it is set to another bet
const SOUNDS = {
    CASH_MACHINE: { heard: cashHeard, kept: cashKept, set: 'PRESSED' },
    GREEN_MACHINE: { heard: greenHeard, kept: greenKept, set: 'PRESSED' },
    TRIPLE_RED_HOT: { heard: redHotHeard, kept: redHotKept, set: 'REDHOT_SET' },
};

/** What `settled` reels are heard with as they set off, each with when, as the app's `MoneyReels.heard`, but for what is kept going. */
export const moneyHeard = (reels) => (reels.isAside ? [] : SOUNDS[reels.cabinet].heard(reels));

/** What `settled` reels keep going as they set off, each from and until when, and for how long it then fades, as the app's `MoneyReels.kept`: some of it is over before it would start, as once they are stopped. */
export const moneyKept = (reels) => (reels.isAside ? [] : SOUNDS[reels.cabinet].kept(reels));

/** What is heard of `settled` reels as their machine is set to another bet, as the app's `MoneyReels.set`. */
export const moneySet = (then, reels) => (reels.isAside || reels.spins.length || reels.bet === then.bet || reels.from.join() !== (then.spins.at(-1)?.at ?? then.from).join() ? [] : [[SOUNDS[reels.cabinet].set, 0]]);

const turning = ({ stops }) => [...stops.keys()].filter((reel) => stops[reel] !== STANDS);

const landed = (most) => (most === 0 ? 'GREEN_STOPPED' : most <= 5 ? 'GREEN_SMALL' : most <= 20 ? 'GREEN_MIDDLE' : 'GREEN_LARGE');

function cashHeard(reels) {
    const { spins, pays, done } = reels;
    const stops = spins.flatMap((spin) => turning(spin).flatMap((reel) => {
        const stop = spin.stops[reel];
        const digit = DIGITS[letter(reels, reel, spin.at[reel])];

        return [['CASH_STOPPED', stop], ...(digit && counts(reels, spin, reel, stop) ? [[digit, stop]] : [])];
    }));

    return [...stops, ...(pays > AT_A_GLANCE ? [['CASH_COUNTED', done]] : [])];
}

function greenHeard(reels) {
    const { spins, pays, rests, done } = reels;
    const stops = spins.flatMap((spin) => turning(spin).map((reel) => [landed(Math.max(...column(reels, reel, spin.at[reel]).map((bill) => WORTHS[bill] ?? 0))), Math.max(spin.stops[reel] - AHEAD, 0)]));

    return [...(rests ? [['GREEN_PRESSED', 0]] : []), ...stops, ...(pays ? [['GREEN_COUNTED', done + ENDS_AT]] : [])];
}

function cashKept(reels) {
    const { spins, pays, rests, waits, done } = reels;
    const goes = spins.flatMap((spin, at) => {
        const { stops, isRed } = spin;
        const isTwo = !at && letter(reels, 0, spin.at[0]) !== 'T' && [0, 1].every((reel) => counts(reels, spin, reel, stops[1]));
        const ten = stops[turning(spin).find((reel) => letter(reels, reel, spin.at[reel]) === 'T')];

        return [
            ...(at ? [] : [['CASH_TURNING', 0, spin.rests, SOON]]),
            ...(isTwo ? [['CASH_WAITING', stops[1] + WAITING, spin.rests, AT_ONCE]] : []),
            ...(at ? [[isRed ? 'CASH_RED' : 'CASH_ZEROS', spins[at - 1].rests + ALARMS, spin.rests, AT_ONCE]] : []),
            ...(ten === undefined ? [] : [ten < spin.rests ? ['CASH_TEN', ten, spin.rests, AT_ONCE] : ['CASH_TEN', ten, ten + TEN, SLOWLY]]),
        ];
    });
    if (!pays) return goes;

    const ends = pays > MOST ? rests + waits + LONGEST : done;
    return [...goes, [COUNTED.find(([most]) => pays <= most)[1], rests + waits, ends, AT_ONCE], ['CASH_WIN_ON', ends, done, AT_ONCE]];
}

function greenKept({ from, rests, done }) {
    return [[`GREEN_TUNE_${from.reduce((sum, at) => sum + at, 0) % TUNES + 1}`, TUNE_AT, rests, AT_ONCE], ['GREEN_COUNTING', rests + COUNTS_AT, done, AT_ONCE]];
}

/** What Triple Red Hot 7s is heard with, as the app's `MoneyReels.redHotHeard`: each reel that stops, on a bonus after one on all before it, or on a wild that wins, or what it tells of its free games. */
function redHotHeard(reels) {
    const { spins: [spin], free, lines, pays, rests, done } = reels;
    if (!spin) return free ? [[free.isOver ? 'REDHOT_TOLD' : 'REDHOT_WON', 0]] : [];

    const columns = spin.at.map((at, reel) => column(reels, reel, at));
    const stops = turning(spin).flatMap((reel) => {
        const isBonus = columns.slice(0, reel + 1).every((each) => each.includes(BONUS));
        const isWild = lines.some(({ rows }) => columns[reel][rows[reel]] === WILD);

        return [`REDHOT_STOPPED_${reel + 1}`, isBonus && `REDHOT_BONUS_${reel + 1}`, isBonus && reel === 2 && 'REDHOT_BELL', isWild && `REDHOT_WILD_${reel + 1}`].filter(Boolean).map((cue) => [cue, spin.stops[reel]]);
    });

    return [
        ...(rests ? (free ? [...(spin.from ? [['REDHOT_START', 0]] : []), ['REDHOT_TIMES', spin.from + TIMES]] : [['REDHOT_PRESSED', 0]]) : []),
        ...stops, ...(pays ? [['REDHOT_COUNTED', done]] : []),
    ];
}

/** What it keeps going, as the app's `MoneyReels.redHotKept`. */
function redHotKept(reels) {
    const { spins: [spin], free, pays, rests, waits, done, isHeld } = reels;
    const all = lasts(reels) + LINGERS;
    const played = spin ? [
        ...(isHeld ? [['REDHOT_HELD', Math.max(spin.stops[1], 0), rests, AT_ONCE]] : []),
        ...(pays ? [['REDHOT_COUNTING', rests + waits, done, AT_ONCE]] : []),
    ] : [];

    if (!free) return spin ? [['REDHOT_TUNE', 0, TUNES_FOR, TUNE_FADES], ['REDHOT_TURNING', 0, rests, AT_ONCE], ...played] : [];
    if (!free.played) return [['REDHOT_TUNE', 0, 1, WON_FADES], ['REDHOT_FIRE', FIRE_AT, WAITS_ON, WON_FADES]];
    if (free.isOver) return ['REDHOT_FREE_TUNE', 'REDHOT_FIRE'].map((cue) => [cue, 0, 1, OVER_FADES]);
    return [['REDHOT_FIRE', 0, all, WON_FADES], ['REDHOT_FREE_TUNE', spin?.from ? FREE_TUNE_AT : 0, all, WON_FADES], ...played];
}
