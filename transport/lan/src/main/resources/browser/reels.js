// How the screen of a slot machine goes, as the app's SlotScreen has it: a change to one is a change to both, as SlotsAlikeTest makes sure. Times are in milliseconds

import { length } from './live.js';

// How many symbols of a reel go by in a second
export const SPEED = 20;

// Each cabinet's screen as films of it time it: its horn is so many cells across and down from the middle of the first, as is where a big bubble hangs once it has grown. Its first
// reel stops so long after a spin sets off where nothing is blown, and each after it so much later. What each horn blows leaves it, all at once, so long after a spin sets
// off, and so long before that the first of it swells there, which takes so long to grow. The first reel then waits so long, or where that is not said, until the last of it
// has landed
const small = { swells: 600, grows: 400 };
const alike = { leaves: 2000, swells: 420, grows: 250 };
const MAKES = {
    OCEAN_MAGIC: { horn: [3.8, 3.48], first: 1480, apart: 250, blows: { FEW: alike, SOME: alike, MANY: alike } },
    OCEAN_MAGIC_GRAND: {
        horn: [3.72, 5.52], hangs: [3.55, 4.15], first: 1100, apart: 350, waits: 2000,
        blows: { FEW: { ...small, leaves: 1600 }, SOME: { ...small, leaves: 2600 }, MANY: { ...small, leaves: 4500 }, BIG: { leaves: 5400, swells: 2200, grows: 1100 } },
    },
};

/** Where a bubble that is blown leaves from in a `cabinet`, as the app's `Make.leavesFrom`. */
export const leavesFrom = (cabinet, isBig) => MAKES[cabinet][isBig ? 'hangs' : 'horn'];

/** How many cells across and down the middle of a cell is from that of the first, or of a big bubble by the cell of its lower left quarter, as the app's `SlotScreen.middle`. */
export const middleOf = (at, across, isBig) => (isBig ? [at % across + .5, Math.floor(at / across) - .5] : [at % across, Math.floor(at / across)]);

// How much wider than high a cell is
const WIDER = 1.5;

// Where bubbles are blown, how long after the last of them lands the first reel stops, and how much longer a reel that is held takes
const [LANDED, HELD] = [800, 2600];

// How long a bubble that the horn blows flies: beside the horn and to the farthest place from it, as in IGT's films and its game
const FLIES = [500, 1200];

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

// How many bubbles are some, and how many are many
const [SOME, MANY] = [3, 5];

/**
 * Of the `bubbles` of a `whole` screen, big ones too, whether any bursts, those that the horn blows, small ones and then big ones, each with whether it is big, and what
 * it sounds for, as the app's `Bubbles.isBursting`, `Bubbles.flown` and `Bubbles.horn`.
 */
export const bubblesOf = ({ blown, bursts, big }) => ({
    isBursting: bursts.length > 0 || big.bursts.length > 0,
    flown: [...blown.map((at) => [at, false]), ...big.blown.map((at) => [at, true])],
    horn: big.blown.length ? 'BIG' : blown.length >= MANY ? 'MANY' : blown.length >= SOME ? 'SOME' : blown.length ? 'FEW' : undefined,
});

/** When each thing in the spin on a `whole` screen happens, as the app's `SlotScreen.times`, or undefined where it does nothing or its player picks. */
export function timesOf({ reels, held, wilds, pays, bet, free, bonus, cabinet, bubbles, isStill, isHurried }) {
    if (isStill || bonus || free?.isOver) return undefined;

    const isBig = pays > 0 && pays >= BIG * bet;
    const { first: alone, apart, blows, waits } = MAKES[cabinet];
    const { isBursting, flown, horn } = bubblesOf(bubbles);
    const blow = blows[horn];
    // How far a bubble goes to the middle of a cell, or of a big one's, in cells as high as they are
    const away = (at, isBig) => {
        const [[across, down], [fromAcross, fromDown]] = [middleOf(at, reels.length, isBig), leavesFrom(cabinet, isBig)];
        return length([(across - fromAcross) * WIDER, down - fromDown]);
    };
    const farthest = away(0);
    const flights = flown.map(([at, isBig]) => FLIES[0] + Math.round((FLIES[1] - FLIES[0]) * away(at, isBig) / farthest));
    const first = blow ? blow.leaves + (waits ?? Math.max(...flights) + LANDED) : alone;
    const counts = Math.trunc(pays * 1000 / Math.max(bet, 1));
    const [least, most] = isBig ? COUNTS_BIG : COUNTS;

    const stops = reels.map((_, reel) => (isHurried ? 0 : first + apart * reel + HELD * held.filter((each) => each <= reel).length));
    const stood = stops.at(-1) + SETTLES;
    const wild = stood + (isBursting ? BURSTS : 0);
    const paying = wild + (isBig ? HOLDS : 0);
    const done = pays ? paying + Math.min(Math.max(isBig ? Math.trunc(counts / 2) : counts, least), most) : wild + (wilds.length ? WILDS : 0);

    return { blow, flights, stops, stood, wild, pays: paying, done, isBig };
}

/** How long what a `whole` screen does takes, as the app's `Prop.millis`. */
export const lasts = (screen) => {
    const times = timesOf(screen);

    return screen.isStill ? 0 : times ? times.done + LINE * screen.lines.length : SHOWN + (screen.bonus?.isOver ? OPENS : 0);
};

// When, as the app's SlotCues.kt has it: a press is heard after it is pressed, the horn after it is pressed, a reel after it stops and what it stopped on after that, a
// reel that is held for how long, and bubbles that burst after all have stood still
const [PRESSES, HORN, CLICKS, LANDS, RISES, BURSTS_HEARD] = [90, 300, 60, 390, 2100, 180];

// How long each horn sounds before it fades, as its recording
const SOUNDS = { FEW: 3600, SOME: 3490, MANY: 6190, BIG: 4100 };

// How long the tune of the reels goes on after they are done, and that of picking while its player has not picked
const [LINGERS, PICKS] = [2000, 60000];

/** What a `whole` screen is heard with as it sets off, as the app's `SlotScreen.heard`, but for what is kept going, and a bubble picked, which `slots.js` has heard at the tap. */
export function slotHeard(screen) {
    const { isAside, isStill, bonus, free, isHurried, reels, held, land, lit, wilds, pays, bubbles } = screen;
    if (isAside || isStill) return [];
    if (bonus) return [...(bonus.popped?.length ? [] : [['OPENED', 0]]), ...(bonus.isOver ? [['SPLASH', SHOWN]] : [])];

    const times = timesOf(screen);
    if (!times) return [['CHORD', 0]];

    const chests = [...new Set(land.filter((reel) => !held.includes(reel + 1) && !(reel === reels.length - 1 && lit.length)).map((reel) => times.stops[reel] + LANDS))];
    const { isBursting } = bubblesOf(bubbles);

    return [
        ...(!free || isHurried ? [['PRESSED', 0]] : []),
        ...[...new Set(times.stops)].map((at) => ['STOPPED', at + CLICKS]),
        ...chests.map((at) => ['CHEST', at]),
        ...(isBursting ? [['BURST', times.stood + BURSTS_HEARD]] : []),
        ...(wilds.length && !isBursting ? [['WILD', times.wild]] : []),
        ...(times.isBig || lit.length ? [['CHORD', times.wild]] : []),
        ...(times.isBig ? [['SPLASH', times.pays]] : []),
        ...(pays ? [['COUNTED', times.done]] : []),
    ];
}

/** What a `whole` screen keeps going as it sets off, each from and until when, as the app's `SlotScreen.kept`. */
export function slotKept(screen) {
    const { isAside, isStill, bonus, free, isHurried, held, pays, bubbles } = screen;
    if (isAside || isStill) return [];

    const times = timesOf(screen);
    const tune = free || bonus ? 'FREE_TUNE' : 'TUNE';
    if (!times) return [[tune, 0, bonus ? PICKS : SHOWN + LINGERS]];

    const { horn } = bubblesOf(bubbles);
    return [
        [tune, 0, times.done + LINGERS],
        ...(horn && !isHurried ? [[`HORN_${horn}`, HORN, HORN + SOUNDS[horn]]] : []),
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
