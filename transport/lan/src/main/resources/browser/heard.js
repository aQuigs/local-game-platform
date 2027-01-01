import { clamp } from './live.js';
import { moneyHeard, moneyKept, moneySet, settled } from './money.js';
import { isSunk } from './pocketing.js';
import { slotHeard, slotKept, slotSet, whole } from './reels.js';
import { TIPPED } from './swing.js';
import { GATE, SLOWS, WIRE } from './track.js';

// What is heard of the pieces, worked out as the app's `moves` (TableCues.kt) does: a change to one is a change to both, as HeardAlikeTest
// makes sure. It imports only what needs no page, since that runs it without one

// Held in a hand, or on a rack
const HELD = ['NUMBER_TILE', 'MAHJONG_TILE', 'LETTER_TILE', 'IVORY_TILE', 'TRIOMINO', 'SQUARE_TILE', 'HEX_TILE'];

// What is heard as a piece of each kind comes to another pile, but for dice, which roll.js has
const MOVED = {
    CARD_MOVED: ['CARD', 'WIDE_CARD', 'DEED', 'HEADSHOT', 'PHRASE', 'SLIP', 'STRIP', 'WORD_CARD', 'PICTURE_CARD', 'BADGE'],
    TILE_MOVED: ['DOMINO', 'PANEL', 'SECTION', ...HELD],
    CHECKER_MOVED: ['CHECKER', 'MARK', 'CHESSMAN', 'BLOCK', 'TOKEN', 'PEG', 'SOLDIER', 'CAR'],
    FLAP_MOVED: ['FLAP', 'PORTRAIT', 'TRAY'],
    BAG_USED: ['BAG', 'POUCH'],
    COIN_MOVED: ['COIN', 'SPOON'],
    GEM_MOVED: ['GEM'],
    PIN_MOVED: ['PIN', 'MODEL', 'BALL'],
    STONE_MOVED: ['STONE'],
    MARBLE_MOVED: ['MARBLE', 'OPAQUE_MARBLE'],
    CHIPS_MOVED: ['CHIP'],
    PART_SET: ['PART'],
    PEN_USED: ['PAPER', 'INK'],
    FILINGS_SHAKEN: ['FILINGS'],
};

// What can be taken off a board
const TAKEN = Object.values(MOVED).flat().filter((kind) => ![...HELD, ...MOVED.CARD_MOVED].includes(kind));

// How long a chip takes from one peg to the next, and from the last to the bottom, and a climber to take a step, in milliseconds
export const HITTING = 300;
const LANDING = 360;
export const STEPPING = 220;

// How long a wheel of prizes takes to stop, how many pins each wedge has, and how soon after the last one can be told from it
export const COASTING = 3500;
export const PINS = 3;
const APART = 45;

// How many stops a tower's drum has, and how long it takes from each to the next
export const STOPS = 8;
const TURNING = 440;

// When the chips that bets are paid go on to whoever bet them, in milliseconds
export const GOES_ON = 1430;

// How long what a card adds to a die takes to get there, which then is heard to be turned, as in the app's Added.kt
export const ADDED = 500;

// How quick something that rolls or slides is heard at the slowest, of as recorded, and how much quicker as it comes to go as fast as recorded, and how much slower
// and quicker than recorded a puck may be heard, as in the app's TableCues
const [SLOWEST, QUICKER, SLOWEST_PACE, FASTEST_PACE] = [.85, .35, .5, 2];

/** How quick something that rolls or slides is heard as it goes so much of as fast as it is heard as recorded: near the pitch of its recording, as its owner picked it, as the app's `rubbed`. */
export const rubbed = (part) => SLOWEST + QUICKER * part;

/**
 * How loud and how quick `cue` is as what goes so `fast`, as a part of how fast it is heard as loud and as quick as recorded, as the app's `heardAt`: louder as
 * it goes faster, up to that, and a little quicker. Pucks and a ball in a chute go from half as quick to twice.
 */
function heardAt(cue, fast) {
    const part = Math.min(fast, 1);

    return [part, cue === 'PUCK_ROLLING' || cue === 'CHUTE_ROLLING' ? clamp(Math.sqrt(fast), SLOWEST_PACE, FASTEST_PACE) : rubbed(part)];
}

// Of the ball on the pockets of a roulette wheel from a host that sends none, as the app's RouletteWheel has them
export const STRIKES = [{ at: 3500, before: 0 }];

// How high a flight rises at least, in hundredths of a pocket, for the strike at its end to be heard as a hop's
const HOP = 40;

const write = JSON.stringify;
const isOnBoard = ({ place }) => place?.type === 'cell';

/** Whether a pile is a hollow in a board, with whatever is strewn over it. */
const isHollow = (pile) => isOnBoard(pile) && pile.layout === 'HEAP';

const placesOf = (piles) => piles.flatMap((pile, index) => pile.pieces.map((piece, at) => ({ pile, index, at, id: write(pile.id), face: piece && write(piece) })));

/** Two views without what lies on their boards, where one has taken the other's place, as another player's may, or what there is to choose from: none of that has moved, but for what one of them has off the board. As the app's `comparable`. */
export function comparable(before, now) {
    const [these, those] = [before, now].map(({ piles }) => piles.filter(isOnBoard).map(({ id }) => write(id)));
    if (these.some((id) => those.includes(id)) || !these.length && !those.length) return [before, now];

    const isIn = ({ piles }, { id }) => piles.some((pile) => write(pile.id) === write(id));

    return [[before, now], [now, before]].map(([view, other]) => ({ ...view, piles: view.piles.filter((pile) => !isOnBoard(pile) || isIn(other, pile)) }));
}

/** Each piece that has come to another pile, with where it lay, as the app's `travels`, but for what goes elsewhere in its own line of dominoes or numbered row, which sounds alike wherever it comes from. */
function travels({ piles: before }, { piles: now, deck: table }) {
    const [were, are] = [before, now].map(placesOf);
    const pair = (isSame) => [...are].flatMap((to) => {
        const from = were.find((place) => isSame(place, to));
        if (!from) return [];

        were.splice(were.indexOf(from), 1);
        are.splice(are.indexOf(to), 1);
        return [{ to, from }];
    });
    const isKnown = (from, to) => to.face && from.face === to.face;
    const isHere = (from, to) => from.id === to.id;
    const sortOf = ({ pile: { kind, deck = table } }) => write([kind, deck]);

    // Whatever may have stayed in its pile has
    pair((from, to) => isHere(from, to) && isKnown(from, to));
    const known = pair(isKnown);
    pair(isHere);
    were.sort((one, other) => Boolean(one.face) - Boolean(other.face) || one.index - other.index || other.at - one.at);
    are.sort((one, other) => Boolean(other.face) - Boolean(one.face));

    return [...known, ...pair((from, to) => sortOf(from) === sortOf(to))];
}

/** Whether a disc that lies where another did has not come from anywhere. */
function isTurned(before, now, traveled) {
    const were = new Map(placesOf(before.piles).map(({ id, at, face }) => [id + at, face]));
    const came = new Set(traveled.map(({ to }) => to.id + to.at));

    return placesOf(now.piles.filter((pile) => isOnBoard(pile) && pile.layout !== 'SPREAD' && pile.kind === 'CHECKER')).some(({ id, at, face }) => {
        const was = were.get(id + at);

        return was && face && was !== face && !came.has(id + at);
    });
}

const isTaken = ({ to, from }) => isOnBoard(from.pile) && !isOnBoard(to.pile) && !isHollow(from.pile) && TAKEN.includes(from.pile.kind);

const isDropped = (traveled) => traveled.some(({ to }) => to.pile.place?.shade === 'HOLES');

function isHandful(before, now) {
    const left = new Map(now.piles.map(({ id, pieces }) => [write(id), pieces.length]));

    return before.piles.some((pile) => isHollow(pile) && pile.pieces.length > 1 + (left.get(write(pile.id)) ?? 0));
}

/** Without what is only to be looked past, is heard as it is drawn on, or counts without a sound, as the app's `solid`. */
const solid = ({ piles }) => piles.map(({ faded, ...pile }) => ({ ...pile, pieces: pile.pieces.filter((piece, at) => !faded?.includes(at) && piece?.make !== 'STOPWATCH') })).filter(({ kind, pieces }) => pieces.length && kind !== 'PAD');

/** Where every piece lies, to tell whether one has moved, but for how one would lie if played there. A space in reach may be listed only for that. */
const lying = (view) => write(solid(view).map(({ glow, tags, heading, chips, theirs, secret, paid, turned, liked, likes, ...pile }) => pile));

function hasMoved(of, before, now) {
    // A pen passed on makes no sound, only what it draws
    const [were, are] = [before, now].map((view) => ({ ...view, piles: view.piles.filter((pile) => (pile.kind ?? 'CARD') === of && (of !== 'INK' || isOnBoard(pile))) }));
    if (lying(were) === lying(are)) return false;
    // Nor does a part as it comes up, or as it is part of what it was put on
    if (of === 'PART') return are.piles.some((part) => part.pieces.length > 0 && were.piles.some((it) => write(it.pieces) === write(part.pieces) && write(it.id) !== write(part.id)));

    const traveled = travels(were, are);

    return !isDropped(traveled) && !isHandful(were, are) && (traveled.length > 0 || !isTurned(were, are, traveled));
}

const staked = ({ piles }) => write(piles.filter(({ chips, theirs }) => chips?.length || theirs?.length).map(({ id, chips, theirs }) => [id, chips, theirs]));

/** The bets that have won, as the app's `paid`. */
const paid = (before, now) => now.piles.filter(({ id, paid: won }) => won && (won !== before.piles.find((pile) => write(pile.id) === write(id))?.paid || write(now.bankrolls) !== write(before.bankrolls)));

/** Who has just won, with what their bets were paid and the sum of it, as the app's `wins`. */
export function wins(was, shown, own) {
    const [before, now] = comparable(was, shown);
    const all = paid(before, now);

    return (now.bankrolls ?? []).map((has, seat) => {
        const bets = all.filter(({ id }) => (id.seat ?? own) === seat);

        return { seat, bets, sum: Math.max(bets.reduce((sum, bet) => sum + bet.paid, 0), has - (before.bankrolls?.[seat] ?? has)) };
    }).filter(({ sum }) => sum > 0);
}

/** How many pennies more or less each seat has than before, if not as many, as the app's `gains`. */
export const gains = (before, now) =>
    (now.inPennies ? now.cash : []).map((has, seat) => ({ seat, more: has - (before.cash?.[seat] ?? has) })).filter(({ more }) => more);

/** What each pile whose words, as "+1", have gone on to another's die since `before` says, and both their keys, as the app's `addings`. */
export function addings(before, now) {
    const were = new Map(before.piles.filter(({ pieces }) => pieces.length).map(({ id, sources = [] }) => [write(id), write(sources)]));
    const isAdded = ({ id, sources = [], kind }) => kind === 'DIE' && were.has(write(id)) && were.get(write(id)) !== write(sources);

    return now.piles.filter(isAdded).flatMap(({ id: to, sources = [] }) => sources.map((from) => ({ words: now.piles.find(({ id }) => write(id) === write(from))?.tally, from, to }))).filter(({ words }) => words);
}

/** When each of so many pins passes the pointer. Those too close to be told apart are heard as fewer. */
const passed = (pins) => Array.from({ length: pins }, (_, pin) => Math.trunc(COASTING * (1 - Math.sqrt((pin + .5) / pins))))
    .reduce((heard, at) => [Math.min(at, (heard[0] ?? Infinity) - APART), ...heard], []).filter((at) => at >= 0);

/** How many stops a tower's drum turns, and how long that takes it. */
export const stopsOf = ({ from = 0, to = from }) => (to - from + STOPS) % STOPS;
export const turning = (tower) => stopsOf(tower) * (tower.isFast ? TURNING / 2 : TURNING);

/** When what moves in a prop hits something or takes a step, in milliseconds from its start, as the app's `Prop.hits`. */
function hits(prop) {
    const { type, path = [], from = 0, to = from, turned = 0, isOnEdge } = prop;
    if (type === 'prizeWheel') return passed(turned * (isOnEdge ? 1 : PINS));
    if (type === 'popDie') return [0];
    if (type === 'tower') return Array.from({ length: Math.ceil(turning(prop) / TURNING) }, (_, stop) => stop * TURNING);
    if (type === 'climb') return Array.from({ length: to - from }, (_, step) => step * STEPPING);

    const last = (path.length - 1) * HITTING;
    return path.length ? [...path.slice(1).map((_, peg) => (peg + 1) * HITTING), last + LANDING] : [];
}

// What is heard of one each time, unless it is a click
const STRUCK = { prizeWheel: 'PIN_PASSED', popDie: 'DIE_POPPED' };

// How often horses are heard to gallop on, how long before they are slowed down that last is, and how long a crowd takes to roar its loudest
const [GALLOPS, LAST_GALLOP, SWELLS] = [2300, 600, 6500];

// A drum that has so long to turn, and is not heard after that
const motor = (left) => (left > TURNING ? 'MOTOR_TURNED' : left === TURNING ? 'MOTOR_STOPPED' : 'MOTOR_STOPPED_SOON');

/** What a prop keeps going as it sets off, as the app's `Prop.keeps`. */
export const keptOf = (prop) => (prop.type === 'slotScreen' ? slotKept(whole(prop)) : prop.type === 'moneyReels' ? moneyKept(settled(prop)) : []);

/** What is heard of a prop, each with when, as the app's `Prop.beats`. A ball that comes down from low rattles. */
export function beats(prop) {
    const { type, strikes = STRIKES } = prop;
    if (type === 'slotScreen') return slotHeard(whole(prop));
    if (type === 'moneyReels') return moneyHeard(settled(prop));
    if (type === 'roulette') return [['BALL_ROLLED', 0], ['BALL_STRUCK', strikes[0].at], ...strikes.slice(1).map(({ at }, after) => [(strikes[after].high ?? 0) < HOP ? 'BALL_RATTLED' : 'BALL_STRUCK', at])];

    if (type === 'horseRace') {
        const gallops = Array.from({ length: Math.ceil((SLOWS - LAST_GALLOP - GATE) / GALLOPS) }, (_, after) => ['HORSES_GALLOPED', GATE + after * GALLOPS]);

        return prop.ways?.length ? [['BUGLE_BLOWN', 0], ['GATE_OPENED', GATE], ...gallops, ['HORSES_SLOWED', SLOWS], ['CROWD_ROARED', WIRE - SWELLS]] : [];
    }

    return [...hits(prop).map((at) => [type === 'tower' ? motor(turning(prop) - at) : STRUCK[type] ?? 'PROP_HIT', at]), ...(prop.tune ? [[prop.tune, 0]] : [])];
}

/**
 * What is heard of the marbles of a tube, of chips that bets were paid, of what a board that glides from one view to the next is seen to do as it glides, and of lenses as they start to buzz, each with when, and with how many percent as loud as it was recorded if not all of that, as the app's `later`.
 * But nothing of the piece on top of a pile that its seat was `offered` to hold, whose own screen moves it and is heard as it does.
 */
export function later(was, shown, offered = [], seat = undefined) {
    const [before, now] = without(offered, comparable(was, shown));
    const [were, are] = [before, now].map((view) => piecesOf('tube', view));
    const struck = are.filter((tube) => !were.some((one) => write(one) === write(tube))).flatMap((tube) => tube.hits ?? []);

    const glided = (type, heard) => wholes(type, before, now).flatMap(([then, it]) => heard(then, it));
    const mazes = boards(before, now, seat).flatMap(([then, maze, loud]) => mazeHeard(then, maze).map((beat) => (loud < 100 ? [...beat, loud] : beat)));
    const gliding = [...glided('alley', alleyHeard), ...glided('ring', ringHeard), ...mazes,
        ...Object.entries({ pond: pondHeard, monkeys: monkeysHeard, iceTray: iceHeard, hoops: hoopsHeard, blockTower: towerHeard, lane: laneHeard, tissueHoop: tissueHeard, tweezers: tweezersHeard, poolTable: hitsHeard(POOL), pocketBoard: hitsHeard(POCKET), slotScreen: (then, it) => slotSet(whole(then), whole(it)), moneyReels: (then, it) => moneySet(settled(then), settled(it)) }).flatMap(([type, heard]) => glided(type, heard))];

    return [...struck.map((at) => ['MARBLE_STRUCK', at]), ...(paid(before, now).length > 0 ? [['CHIPS_MOVED', GOES_ON]] : []), ...(addings(before, now).length > 0 ? [['PIECE_TURNED', ADDED]] : []),
        ...new Map(gliding.map((it) => [it.join(), it])).values(),
        ...wholes('lenses', before, now).filter(([then, lenses]) => lenses.isBuzzing && !then.isBuzzing).map(() => ['RAZZ', 0]),
        ...wholes('contraption', before, now).flatMap(([then, trap]) => trapHandled(then, trap)), ...trapSprung(was, shown)];
}

/** Whether the game soon goes on by itself unless `seat` speaks up, as the app's `goesOnWithout`. */
export const goesOnWithout = ({ toAct, moves, promptedSince = [], timer, view }, seat) =>
    view.silence && (!toAct.length || timer && (!toAct.includes(seat) || moves.every((_, index) => promptedSince[index] != null)));

const seatsWithPieces = ({ view }) => solid(view).map(({ id }) => id.seat).filter((seat) => seat !== undefined);

/** Whether it can go back from looking at another's cards, as the app's `backToYours` has it. */
const isLooking = ({ moves }) => moves.some(({ type, word }) => type === 'say' && word === 'Back to your cards');

/** Whether the table waits on `seat` and not on everyone, as the app's `isTurnOf`. */
export function isTurnOf(showing, seat) {
    const { toAct } = showing;

    return toAct.includes(seat) && !goesOnWithout(showing, seat) && (toAct.length === 1 || !isLooking(showing) && seatsWithPieces(showing).some((other) => !toAct.includes(other)));
}

/** What tells one wait on `seat` from the next, if the table waits on it to choose: from when it could, and what props have done since, which its player watches. */
export const waitedOn = (showing, seat) => (!showing.hold && showing.moves.length && isTurnOf(showing, seat)
    ? write([showing.match, showing.offeredSince, showing.view.piles.filter(({ kind }) => kind === 'PROP').map(({ rolls }) => rolls)])
    : undefined);

/** Whether the table has come to wait on `seat`, and no longer does on another, where no piles tell of any, as the app's `hasPassedTo`. */
const hasPassedTo = (seat, before, now) =>
    !goesOnWithout(now, seat) && !seatsWithPieces(now).length && now.toAct.includes(seat) && !before.toAct.includes(seat) && before.toAct.some((other) => !now.toAct.includes(other));

/** Whether `seat` is to be told that it is its turn as it is shown `now`, last having been shown `before`, if anything yet, and whose turn it was at `turn`, as the app's `cues` has it. */
export const isCalled = (before, now, seat, turn) =>
    !now.places && ((isTurnOf(now, seat) && !(turn && isTurnOf(turn, seat))) || (before && hasPassedTo(seat, before, now)));

/** What the table's timer is heard to tick with, and every so many milliseconds, if it ticks, as the app's `ticking`. One wound up by hand sounds like clockwork, and a light that jumps as it ticks clicks. */
export function ticking({ piles, ticks }) {
    if (!ticks) return null;
    const has = (is) => piles.some(({ pieces }) => pieces.some((piece) => piece && is(piece)));

    return [has(({ make }) => make === 'DIAL') ? 'CLOCKWORK' : has(({ type }) => type === 'slideBoard') ? 'PROP_HIT' : 'TICK', ticks];
}

/** What is heard of a yard, as the app's `heard` of one: a racer pressed a step along, its head flipped over at an end, or a ball landed in a side yard. `seat`'s own racer is heard as it is pressed. */
function yardHeard(then, yard, seat) {
    const racers = yard.racers.map((racer, at) => [then.racers[at], racer]).filter((_, at) => at !== seat);
    const heard = {
        PRESS: racers.some(([old, racer]) => (racer.presses ?? 0) > (old.presses ?? 0)),
        FLIP: racers.some(([old, racer]) => !old.isComingBack !== !racer.isComingBack),
        PIECE_DROPPED: yard.balls.some((ball, at) => ball.isHome && !then.balls[at].isHome),
    };

    return Object.keys(heard).filter((cue) => heard[cue]);
}

// How far anything goes from one view to the next, in tenths of a millimeter, for it to be heard rolling or sliding, as in the app's TableCues
const ROLLED = 10;

/** Each whole of `type` that a pile is drawn as, or holds, as it was `before` and is `now`, as the app's `wholes`. */
function wholes(type, before, now) {
    const [were, are] = [before, now].map(({ piles }) => piles.map(({ pieces }) => pieces.find((piece) => piece?.type === type)).filter(Boolean));

    return are.flatMap((it, at) => (were[at] ? [[were[at], it]] : []));
}

const piecesOf = (type, { piles }) => piles.flatMap(({ pieces }) => pieces).filter((piece) => piece?.type === type);

const hasFallen = (then, trap) => (trap.falls ?? 0) > (then.falls ?? 0);

/** What is heard of a trap, as the app's `heard` of one: the cage, as it slides down its post once it is let go of. */
const trapHeard = (then, trap) => (hasFallen(then, trap) && !trap.slip ? ['PART_FELL'] : []);

/** What is heard of a trap as someone else handles it, as the app's `handled`: a loose piece put in place. */
const trapHandled = (then, trap) => (then.held && !trap.held && trap.lies?.[then.held] ? [['PART_SET', 0]] : []);

const CLACKS = {
    SNAP: 'SIGN_SNAPPED', KICK: 'BUCKET_KICKED', TIP: 'BUCKET_TIPPED', STEP: 'STAIR_KNOCKED', TUB: 'BATHTUB_HIT', BOARD: 'BOARD_SLAPPED', DIVE: 'DIVER_LANDED', TOOTH: 'TOOTH_CAUGHT', CAGE: 'CAGE_LANDED',
    FALL: 'PART_FELL',
};

/** What is heard of a trap as it goes off, or as a piece falls off it, from when it is seen to, as the app's `sprung`. Whoever did not see it by itself before sees only how it ended. */
function trapSprung(before, now) {
    if (!before.piles.some((pile) => pile.kind === 'CONTRAPTION' && !isOnBoard(pile))) return [];

    const were = piecesOf('chainReaction', before).map(write);
    const slips = wholes('contraption', before, now).flatMap(([then, trap]) => (trap.slip && hasFallen(then, trap) ? [trap.slip] : []));

    return [...piecesOf('chainReaction', now).filter((it) => !were.includes(write(it))), ...slips].flatMap(({ heard: clacks = [] }) => clacks).map(({ clack, at, loud = 100 }) => [CLACKS[clack], at, loud]);
}

/** Both views without what lies on top of any pile that a seat here was `offered` to hold, as the app's `without`. */
function without(offered, views) {
    const held = offered.filter(({ type }) => type === 'hold').map(({ pile }) => write(pile));
    if (!held.length) return views;

    return views.map((view) => ({ ...view, piles: view.piles.map((pile) => (held.includes(write(pile.id)) ? { ...pile, pieces: pile.pieces.slice(1) } : pile)) }));
}

/** What is heard of two quilts, as the app's `heard` of them: a patch sewn on, a time token that goes, or buttons that come in. */
function quiltingHeard(then, { quilts }) {
    const isMore = (count) => quilts.some((quilt, seat) => count(quilt) > count(then.quilts[seat]));
    const heard = { TILE_MOVED: isMore(({ laid = [] }) => laid.length), CHECKER_MOVED: isMore(({ at = 0 }) => at), CHIPS_MOVED: isMore(({ buttons }) => buttons) };

    return Object.keys(heard).filter((cue) => heard[cue]);
}

// A mark of the ruler, as SpringTray.TICK
const TICK = 806;

/** What is heard of a spring tray, as the app's `heard` of one: the bar's jump, or a disc lifted out that was held tight or was loose. */
function trayHeard(then, tray) {
    const gone = then.discs.flatMap((spot, at) => (spot && !tray.discs[at] ? [at] : []));
    if (then.bar - tray.bar >= TICK) return 'BAR_JUMPED';
    if (gone.includes(then.held)) return 'HELD_ONE_TAKEN';
    return gone.length > 0 ? 'LOOSE_ONE_TAKEN' : null;
}

// The glide from one view to the next, as the app's GLIDE_MILLIS, and halfway through it, which is as near as a view tells when in its tick something hit something
const GLIDE = 66;
const HALFWAY = GLIDE / 2;

const nobodys = ({ marbles }) => marbles.filter(({ seat }) => seat == null).length;

/** What of `cues` is heard `HALFWAY`, as the app's `counted`: each whose count in `now` is more than it was `then`. */
const counted = (then, now, cues) => Object.entries(cues).filter(([count]) => (now[count] ?? 0) > (then[count] ?? 0)).map(([, cue]) => [cue, HALFWAY]);

const ringHeard = (then, ring) => counted(then, ring, { strikes: 'GLASS_CLICKED', knocks: 'BORDER_KNOCKED' });

/** But not the rubber cushions. */
const alleyHeard = (then, alley) => counted(then, alley, { clacks: 'BORDER_KNOCKED', knocks: 'WALL_HIT', drops: 'DROP' });

/**
 * What is heard of a toy with hoops as it glides, as the app's `heard` of one: each knock on a rim, spread over the glide, since a ball may rattle
 * there, and a ball that hits the cage, lands on a court or knocks into a tray.
 */
function hoopsHeard({ hits: were = {} }, { hits = {} }) {
    const knocks = Math.max((hits.rim ?? 0) - (were.rim ?? 0), 0);
    const rims = Array.from({ length: knocks }, (_, at) => ['RIM_HIT', Math.floor((GLIDE * (2 * at + 1)) / (2 * knocks))]);

    return [...rims, ...counted(were, hits, { cage: 'CAGE_HIT', court: 'BALL_BOUNCED', tray: 'TRAY_KNOCKED' })];
}

/** A lever that has snapped up, as the app's `snapped`, but for `seat`'s own, which is heard as it is pulled. */
function hoopsSnapped(then, hoops, seat) {
    const [were, are] = [then, hoops].map(({ snaps }) => snaps ?? [0, 0]);

    return are.some((snaps, end) => end !== seat && snaps > (were[end] ?? 0)) ? ['LEVER_SNAPPED'] : [];
}

// How many percent as loud what happens on another seat's board is heard as its own player hears it: from across the table, as in the app's TableCues
const OTHER_BOARD = 20;

/** Each board as it was `before` and is `now`, and how many percent as loud `seat` hears it: another seat's from across the table, as the app's `boards`. */
function boards(before, now, seat) {
    return now.piles.flatMap(({ id, pieces: [maze] }) => {
        if (maze?.type !== 'maze') return [];
        const then = before.piles.find((pile) => write(pile.id) === write(id))?.pieces[0];

        return then?.type === 'maze' ? [[then, maze, seat === undefined || id.seat === undefined || id.seat === seat ? 100 : OTHER_BOARD]] : [];
    });
}

/** Its ball as it drops into a hole, which is drawn at once, or as it hits a wall, but for one that is lost in its fall. */
const mazeHeard = (then, maze) => (maze.hole !== undefined && then.hole === undefined ? [['HOLE_DROP', 0]] : counted(then, maze, { knocks: 'WALL_HIT' }));

/** A head as it sets off, and marbles that are eaten or hit each other. */
function pondHeard(then, pond) {
    const isSent = pond.heads.some(({ isUp }, at) => isUp && !then.heads[at].isUp);

    return [...(isSent ? [['HEAD_SENT', 0]] : []), ...counted(then, pond, { eaten: 'DROP', strikes: 'MARBLES_MET' })];
}

// How long a mallet takes to come down on the ice, as the app's IceTray has it
const ICE_SWING = 90;

/**
 * What is heard of a frame of ice as it glides, as the app's `heard` of one: a mallet as it lands, and each block as it comes down on the table, when the
 * frame says it did, the big one with its bear apart. Those are new whenever more have landed, be it at the same moment of the next tick.
 */
function iceHeard(then, tray) {
    const hasLanded = (tray.landed ?? 0) > (then.landed ?? 0);

    return [
        (tray.strikes ?? 0) > (then.strikes ?? 0) && ['ICE_STRUCK', ICE_SWING],
        hasLanded && tray.crash != null && ['FIGURE_FELL', tray.crash],
        ...(hasLanded ? tray.hits ?? [] : []).map((at) => ['ICE_LANDED', at]),
    ].filter(Boolean);
}

/**
 * What is heard of a barrel of monkeys as it glides, as the app's `heard` of one: the barrel once it is tipped all the way, which pours them out, and a hook
 * that catches or a monkey that lands, but for those the barrel is heard to pour.
 */
export function monkeysHeard(then, toy) {
    const isPoured = toy.tip === TIPPED && (then.tip ?? 0) < TIPPED;

    return [...(isPoured ? [['MONKEYS_POURED', 0]] : []), ...counted(then, toy, { catches: 'HOOK_CAUGHT' }), ...(toy.tip ? [] : counted(then, toy, { landings: 'MONKEY_LANDED' }))];
}

/** What is heard of a tower of blocks from how it was `then`, as the app's `BlockTower.heard`: blocks that are tapped and do not give, at once, or that come down on others, as they are seen to at the end of the glide, each as loud as that was. How wood slides and how it all falls is heard with the board. No block glides to where a fall begins, so what comes with that is heard at once. */
export function towerHeard(then, tower) {
    const more = (count) => Math.min((tower[count] ?? 0) - ((tower.turn ?? 0) === (then.turn ?? 0) ? then[count] ?? 0 : 0), 100);

    return [['BLOCK_STUCK', 0, more('stuck')], ['BLOCK_KNOCKED', tower.stage === 'FELL' ? 0 : GLIDE, more('knocked')]].filter(([, , loud]) => loud > 0);
}

// How loud a marble knocks on another on a tissue at most, in percent of how loud they knock in a pond, as the app's ON_TISSUE
const KNOCKED_ON_TISSUE = 20;

/** What is heard of a tissue in a hoop that has gone on a tick, or had a marble set down, as the app's `heard` of one: each knock of a marble on another, each crackle of a tear and each marble landing on the base, as loud as that was, when it was in the tick. */
function tissueHeard(then, hoop) {
    if ((hoop.tick ?? 0) === (then.tick ?? 0) && (hoop.marbles ?? []).length === (then.marbles ?? []).length && (hoop.tissues ?? 0) === (then.tissues ?? 0)) return [];

    return [...(hoop.knocks ?? []).map(({ at = 0, loud = 0 }) => ['MARBLES_MET', at, Math.max(1, Math.trunc((KNOCKED_ON_TISSUE * loud) / 100))]), ...(hoop.rips ?? []).map((at) => ['TISSUE_TORE', at]), ...(hoop.clatter ?? []).map(({ at = 0, loud = 0 }) => ['MARBLE_LANDED', at, loud])];
}

/** Tweezers that have gripped a marble, as the app's `heard` of them. A marble set down on the tissue is heard only as it knocks others there. */
const tweezersHeard = (then, tweezers) => ((tweezers.grips ?? 0) > (then.grips ?? 0) ? [['TWEEZERS_GRIPPED', 0]] : []);

// What each of `On` is heard as
const POOL = { CUE: 'CUE_STRUCK', RACK: 'RACK_SCATTERED', BALL: 'BALLS_CLICKED', CUSHION: 'CUSHION_HIT', POCKET: 'BALL_POCKETED' };
const POCKET = { CUE: 'RING_STRUCK', RING: 'RINGS_MET', RIM: 'RIM_KNOCKED', POCKET: 'RING_POCKETED' };

/** The cue as it strikes and all that is hit on what it is used on in a tick, by those names, but never how balls roll, as the app's `heard` of each. */
const hitsHeard = (names) => (then, now) => ((now.tick ?? 0) === (then.tick ?? 0) ? [] : (now.hits ?? []).map(({ on, after, loud }) => [names[on], after, loud]));

// How far each goes from one view to the next to be heard as loud and as quick as it was recorded, in tenths of a millimeter, as in the app's TableCues: a puck pushed at
// medium speed as it sets off, a marble shot so, a folded sheet flicked softly, a steel ball that has rolled a hand's width down a board, a weight pushed at medium speed
// down a shuffleboard table as it sets off, a disc so down a court, and a ring struck so
const [PUSHED, SHOT, FLICKED, TILTED, SLID, CUED, SENT] = [1320, 950, 500, 125, 1110, 2110, 2500];

// How many degrees a crank turned once a second goes from one view to the next, which is heard as loud and as quick as recorded, as in the app's TableCues
const CRANKED = 36;

// What disks on each bed are heard as, as the app's `sliding`: sliding, as loud and as quick as recorded where one goes so far from one view to the next, as two meet,
// and as one falls beside it
const LANES = {
    TABLE: { heard: 'WEIGHT_SLIDING', slid: SLID, met: 'WEIGHTS_MET', fell: 'WEIGHT_FELL' },
    COURT: { heard: 'DISC_SLIDING', slid: CUED, met: 'DISCS_MET', fell: 'DISC_FELL' },
};

const laneHeard = (then, lane) => counted(then, lane, { strikes: LANES[lane.bed].met, falls: LANES[lane.bed].fell });

const apart = (one, other) => Math.hypot(one.x - other.x, one.y - other.y);
const farthest = (gone) => gone.reduce((most, far) => (far > ROLLED ? Math.max(most, far) : most), 0);

// How far the fastest thing on each board has gone from how it was `then`, as the app's `gone`: no marble that was not rolling, which may have been set down for its shot,
// no ball in a maze that has fallen or was set at the start, and no folded sheet in the air, or laid down for whoever's turn it now is
const puckGone = (then, { pucks }) => farthest(pucks.slice(0, then.pucks.length).map((puck, at) => apart(puck, then.pucks[at])));

function marbleGone(then, { marbles }) {
    const were = new Map(then.marbles.filter(({ isRolling }) => isRolling).map((marble) => [marble.number ?? 0, marble]));

    return farthest(marbles.filter(({ number = 0 }) => were.has(number)).map((marble) => apart(marble, were.get(marble.number ?? 0))));
}

/** How far the fastest marble has rolled on the base, as the app's `TissueHoop.gone`. */
function baseGone(then, { marbles = [] }) {
    const were = new Map((then.marbles ?? []).filter(({ z }) => z < ON_BASE).map((marble) => [marble.number, marble]));

    return farthest(marbles.filter(({ number, z }) => z < ON_BASE && were.has(number)).map((marble) => apart(marble, were.get(marble.number))));
}

const ON_BASE = 500;

const steelGone = (then, maze) => (maze.hole === undefined && (maze.round ?? 0) === (then.round ?? 0) ? farthest([apart(maze, then)]) : 0);

// How thick a folded sheet is, in meters, and whether it lies flat, with its middle no higher than that, as the app's `Football.isFlat`
export const THICK = .0065;
const isFlat = ({ z = 0 }) => z >= 0 && z <= Math.trunc(THICK * 10000);
const paperGone = (then, desk) => (desk.near === then.near && isFlat(desk.ball) && isFlat(then.ball) ? farthest([apart(desk.ball, then.ball)]) : 0);

// But for one that falls, and none while one is to be slid: that one is set out, held and let go, and the rest are racked
const diskGone = (then, { disks, next }) => (next == null && then.next == null ? farthest(disks.slice(0, then.disks.length).map((disk, at) => ((disk.z ?? 0) === 0 && (then.disks[at].z ?? 0) === 0 ? apart(disk, then.disks[at]) : 0))) : 0);

// But for one that falls, or that has been put back
function ringGone(then, { rings, tick = 0 }) {
    const were = new Map(then.rings.filter((ring) => !isSunk(ring)).map((ring) => [ring.number, ring]));

    return tick === (then.tick ?? 0) ? 0 : farthest(rings.filter((ring) => !isSunk(ring) && were.has(ring.number)).map((ring) => apart(ring, were.get(ring.number))));
}

/**
 * How loud and how quick what rolls or slides on a board is heard as a table shown as one view comes to be shown as another, by what it is heard as, as the
 * app's `rolling` has it: as fast as it is seen to go, and a ball on a board that is not `seat`'s from across the table. A ball in a chute is as loud and as
 * quick as recorded all the way, as on the toy, but not while the table stands still, shown again as it was. A crank that its seat was `offered` to turn is
 * heard as it does.
 */
export function rolling(was, shown, seat = undefined, offered = []) {
    const [before, now] = without(offered, comparable(was, shown));
    const isSame = ([then, it]) => write(then) === write(it);
    const fastest = (type, cue, fast) => {
        const all = wholes(type, before, now).map(([then, it]) => fast(then, it));

        return all.length ? [[cue, heardAt(cue, Math.max(...all))]] : [];
    };
    // Shown again as they were, as someone tilts one between two ticks, boards say nothing of their balls
    const tilted = wholes('maze', before, now).every(isSame) ? [] : boards(before, now, seat).map(([then, maze, loud]) => {
        const [volume, pace] = heardAt('ROLLING', steelGone(then, maze) / TILTED);

        return [volume * loud / 100, pace];
    });
    const loudest = tilted.reduce((most, it) => (most && most[0] >= it[0] ? most : it), undefined);
    const sliding = wholes('lane', before, now).map(([then, lane]) => [LANES[lane.bed].heard, diskGone(then, lane) / LANES[lane.bed].slid]).reduce((most, it) => (most && most[1] >= it[1] ? most : it), undefined);

    return Object.fromEntries([
        ...fastest('alley', 'PUCK_ROLLING', (then, alley) => puckGone(then, alley) / PUSHED),
        ...fastest('ring', 'MARBLE_ROLLING', (then, ring) => marbleGone(then, ring) / SHOT),
        ...fastest('tissueHoop', 'MARBLE_ROLLING', (then, hoop) => baseGone(then, hoop) / SHOT),
        ...fastest('desk', 'PAPER_SLIDING', (then, desk) => paperGone(then, desk) / FLICKED),
        ...(sliding ? [[sliding[0], heardAt(...sliding)]] : []),
        ...fastest('pocketBoard', 'RING_SLIDING', (then, board) => ringGone(then, board) / SENT),
        ...fastest('hoops', 'CHUTE_ROLLING', (then, hoops) => (hoops.isRolling && !isSame([then, hoops]) ? 1 : 0)),
        ...fastest('contraption', 'CRANK_TURNING', (then, trap) => Math.max((trap.turned ?? 0) - (then.turned ?? 0), 0) / CRANKED),
        ...(loudest ? [['ROLLING', loudest]] : []),
    ]);
}

/** What is heard as a table shown as one view comes to be shown as another, as the app's cues are called, but for what `seat` heard as it made it. */
export function heard(was, shown, seat) {
    const [before, now] = comparable(was, shown);
    const traveled = travels(before, now);
    const others = {
        CHIPS_MOVED: staked(before) !== staked(now) || paid(before, now).length > 0,
        COIN_MOVED: gains(before, now).length > 0,
        HANDFUL_TAKEN: isHandful(before, now),
        PIECE_TAKEN: traveled.some(isTaken),
        PIECE_TURNED: isTurned(before, now, traveled),
        PIECE_DROPPED: isDropped(traveled),
        // They vanish at once, unlike what else a court does
        MARBLES_PICKED_UP: wholes('ring', before, now).some(([then, ring]) => nobodys(ring) < nobodys(then)),
        TILE_MOVED: wholes('tiling', before, now).some(([then, tiling]) => (tiling.laid ?? []).length > (then.laid ?? []).length),
    };
    const moved = Object.keys(MOVED).filter((cue) => MOVED[cue].some((kind) => hasMoved(kind, before, now)));

    return [...new Set([...moved, ...Object.keys(others).filter((cue) => others[cue]),
        ...wholes('springTray', before, now).flatMap(([then, tray]) => trayHeard(then, tray) ?? []),
        ...wholes('yard', before, now).flatMap(([then, yard]) => yardHeard(then, yard, seat)),
        ...wholes('hoops', before, now).flatMap(([then, hoops]) => hoopsSnapped(then, hoops, seat)),
        ...wholes('quilting', before, now).flatMap(([then, quilting]) => quiltingHeard(then, quilting)),
        ...wholes('contraption', before, now).flatMap(([then, trap]) => trapHeard(then, trap))])];
}
