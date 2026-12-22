// How the screen of a slot machine goes, as the app's SlotScreen has it: a change to one is a change to both, as SlotsAlikeTest makes sure. Times are in milliseconds

import { length } from './live.js';

// How many symbols of a reel go by in a second
export const SPEED = 20;

// When the first reel of each cabinet stops, and how much later each after it does, as measured from films of it
const STOPS = { OCEAN_MAGIC: [1480, 250], OCEAN_MAGIC_GRAND: [1100, 350] };

// Where bubbles are blown, how long after the last of them lands the first reel stops, and how much longer a reel that is held takes
const [LANDED, HELD] = [800, 2600];

// When the bubbles that the horn blows leave it, all at once, and how long one flies: beside the horn and to the farthest place from it, as in IGT's films and its game
export const BLOWS = 2000;
const FLIES = [500, 1200];

// Where the horn is on the screen of each cabinet, in cells across and down from the middle of the first, each so much wider than high, as measured from IGT's films
export const HORNS = { OCEAN_MAGIC: [3.8, 3.48, 1.5], OCEAN_MAGIC_GRAND: [3.72, 5.52, 1.5] };

// How long the reels take to stand still, bubbles to burst and what is wild to turn so, a big win is seen before it is counted, and each line that pays is
const [SETTLES, BURSTS, HOLDS] = [250, 1880, 2000];
export const [WILDS, LINE] = [300, 1100];

// How long what a bubble hid, or what free games won, takes to come up, and how long all that the bubbles hid does after that
export const [SHOWN, OPENS] = [1500, 350];

// How many times the bet a big win is, and how long it takes to count any other and that, at least and at most
const BIG = 5;
const [COUNTS, COUNTS_BIG] = [[450, 1450], [3400, 9000]];

/** A screen with all that it is only told where that is not as here. */
export const whole = (screen) => {
    const { held = [], land = [], wilds = [], lines = [], lit = [], pays = 0, credits = 0, won = 0, bet = 0, cabinet = 'OCEAN_MAGIC', bubbles = {} } = screen;
    const { before = [], rose = [], blown = [], bursts = [], next = [], big: { before: risen = [], blown: blownBig = [], bursts: burstsBig = [] } = {}, isBoosted } = bubbles;

    return { ...screen, held, land, wilds, lines, lit, pays, credits, won, bet, cabinet, bubbles: { before, rose, blown, bursts, next, big: { before: risen, blown: blownBig, bursts: burstsBig }, isBoosted } };
};

/** How many free games the bubbles picked from a `bonus` hid, as the app's `Bonus.games`. */
export const gamesOf = ({ popped = [] }) => popped.reduce((sum, { games }) => sum + games, 0);

/**
 * How long a bubble that the `horn` blows takes to fly to the cell `at` of so many reels `across`, or a big one by the cell of its lower left quarter, longer the farther
 * it goes, as the app's `SlotScreen.Times.flights`.
 */
const flies = (at, across, [hornAcross, hornDown, wider], isBig = false) => {
    const away = (at, half = 0) => length([(at % across + half - hornAcross) * wider, Math.floor(at / across) - half - hornDown]);
    return FLIES[0] + Math.round((FLIES[1] - FLIES[0]) * away(at, isBig ? .5 : 0) / away(0));
};

/** When each thing in the spin on a `whole` screen happens, as the app's `SlotScreen.times`, or undefined where it does nothing or its player picks. */
export function timesOf({ reels, held, wilds, pays, bet, free, bonus, cabinet, bubbles: { blown, bursts, big }, isStill, isHurried }) {
    if (isStill || bonus || free?.isOver) return undefined;

    const isBig = pays > 0 && pays >= BIG * bet;
    const flights = [...blown.map((at) => flies(at, reels.length, HORNS[cabinet])), ...big.blown.map((at) => flies(at, reels.length, HORNS[cabinet], true))];
    const [alone, apart] = STOPS[cabinet];
    const first = flights.length ? BLOWS + Math.max(...flights) + LANDED : alone;
    const counts = Math.trunc(pays * 1000 / Math.max(bet, 1));
    const [least, most] = isBig ? COUNTS_BIG : COUNTS;

    const stops = reels.map((_, reel) => (isHurried ? 0 : first + apart * reel + HELD * held.filter((each) => each <= reel).length));
    const stood = stops.at(-1) + SETTLES;
    const wild = stood + (bursts.length || big.bursts.length ? BURSTS : 0);
    const paying = wild + (isBig ? HOLDS : 0);
    const done = pays ? paying + Math.min(Math.max(isBig ? Math.trunc(counts / 2) : counts, least), most) : wild + (wilds.length ? WILDS : 0);

    return { flights, stops, stood, wild, pays: paying, done, isBig };
}

/** How long what a `whole` screen does takes, as the app's `Prop.millis`. */
export const lasts = (screen) => {
    const times = timesOf(screen);

    return screen.isStill ? 0 : times ? times.done + LINE * screen.lines.length : SHOWN + (screen.bonus?.isOver ? OPENS : 0);
};

// When, as the app's SlotCues.kt has it: a press is heard after it is pressed, the horn after it is pressed, a reel after it stops and what it stopped on after that, a
// reel that is held for how long, and bubbles that burst after all have stood still
const [PRESSES, HORN, CLICKS, LANDS, RISES, BURSTS_HEARD] = [90, 300, 60, 390, 2100, 180];

// How many bubbles the horn blows, big ones too, for it to sound longer, and longer again, as IGT's own game has it, and how long each horn sounds before it fades, as its
// recording
const [SOME, MANY] = [3, 5];
const SOUNDS = { HORN_FEW: 3600, HORN_SOME: 3490, HORN_MANY: 6190 };

// How long the tune of the reels goes on after they are done, and that of picking while its player has not picked
const [LINGERS, PICKS] = [2000, 60000];

/** What a `whole` screen is heard with as it sets off, as the app's `SlotScreen.heard`, but for what is kept going, and a bubble picked, which `slots.js` has heard at the tap. */
export function slotHeard(screen) {
    const { isAside, isStill, bonus, free, isHurried, reels, held, land, lit, wilds, pays, bubbles: { bursts, big } } = screen;
    if (isAside || isStill) return [];
    if (bonus) return [...(bonus.popped?.length ? [] : [['OPENED', 0]]), ...(bonus.isOver ? [['SPLASH', SHOWN]] : [])];

    const times = timesOf(screen);
    if (!times) return [['CHORD', 0]];

    const chests = [...new Set(land.filter((reel) => !held.includes(reel + 1) && !(reel === reels.length - 1 && lit.length)).map((reel) => times.stops[reel] + LANDS))];

    return [
        ...(!free || isHurried ? [['PRESSED', 0]] : []),
        ...[...new Set(times.stops)].map((at) => ['STOPPED', at + CLICKS]),
        ...chests.map((at) => ['CHEST', at]),
        ...(bursts.length || big.bursts.length ? [['BURST', times.stood + BURSTS_HEARD]] : []),
        ...(wilds.length && !bursts.length && !big.bursts.length ? [['WILD', times.wild]] : []),
        ...(times.isBig || lit.length ? [['CHORD', times.wild]] : []),
        ...(times.isBig ? [['SPLASH', times.pays]] : []),
        ...(pays ? [['COUNTED', times.done]] : []),
    ];
}

/** What a `whole` screen keeps going as it sets off, each from and until when, as the app's `SlotScreen.kept`. */
export function slotKept(screen) {
    const { isAside, isStill, bonus, free, isHurried, held, pays, bubbles: { blown, big } } = screen;
    if (isAside || isStill) return [];

    const times = timesOf(screen);
    const tune = free || bonus ? 'FREE_TUNE' : 'TUNE';
    if (!times) return [[tune, 0, bonus ? PICKS : SHOWN + LINGERS]];

    const all = blown.length + big.blown.length;
    const horn = all >= MANY ? 'HORN_MANY' : all >= SOME ? 'HORN_SOME' : 'HORN_FEW';
    return [
        [tune, 0, times.done + LINGERS],
        ...(all && !isHurried ? [[horn, HORN, HORN + SOUNDS[horn]]] : []),
        ...(pays ? [['COUNTING', times.pays, times.done]] : []),
        ...(isHurried ? [] : held.map((reel) => ['HELD', times.stops[reel - 1] + LANDS, times.stops[reel - 1] + LANDS + RISES])),
    ];
}

/** What is heard of a `whole` screen as it is set to another bet, as the app's `SlotScreen.set`: its key, and Bubble Boost when that is turned on. */
export function slotSet(then, screen) {
    const windows = ({ reels }) => reels.map(({ ring, at, from }) => (ring + ring).slice(at, at + from.length)).join();
    if (screen.isAside || !screen.isStill || windows(screen) !== windows(then) || screen.bet === then.bet && screen.bubbles.isBoosted === then.bubbles.isBoosted) return [];

    return [['PRESSED', 0], ...(screen.bubbles.isBoosted && !then.bubbles.isBoosted ? [['BOOSTED', PRESSES]] : [])];
}
