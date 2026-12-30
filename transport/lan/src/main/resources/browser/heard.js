import { isSunk } from './pocketing.js';

// What is heard of the pieces, worked out as the app's `moves` (TableCues.kt) does: a change to one is a change to both, as HeardAlikeTest
// makes sure. It imports only what needs no page, since that runs it without one

// Held in a hand, or on a rack
const HELD = ['MAHJONG_TILE'];

// What is heard as a piece of each kind comes to another pile, but for dice, which roll.js has
const MOVED = {
    CARD_MOVED: ['CARD', 'STRIP'],
    TILE_MOVED: ['DOMINO', 'PANEL', ...HELD],
    CHECKER_MOVED: ['CHECKER', 'MARK', 'CHESSMAN', 'BLOCK', 'TOKEN', 'PEG'],
    FLAP_MOVED: ['FLAP'],
    COIN_MOVED: ['SPOON'],
    GEM_MOVED: ['GEM'],
    PIN_MOVED: ['MODEL'],
    STONE_MOVED: ['STONE'],
    MARBLE_MOVED: ['MARBLE'],
    PEN_USED: ['PAPER', 'INK'],
};

// What can be taken off a board
const TAKEN = Object.values(MOVED).flat().filter((kind) => ![...HELD, ...MOVED.CARD_MOVED].includes(kind));

// How long what a card adds to a die takes to get there, which then is heard to be turned, as in the app's Added.kt
export const ADDED = 500;

// How quick something that rolls or slides is heard at the slowest, of as recorded, and how much quicker as it comes to go as fast as recorded, as in the app's TableCues
const [SLOWEST, QUICKER] = [.85, .35];

/** How quick something that rolls or slides is heard as it goes so much of as fast as it is heard as recorded: near the pitch of its recording, as its owner picked it, as the app's `rubbed`. */
const rubbed = (part) => SLOWEST + QUICKER * part;

/**
 * How loud and how quick what goes so `fast` is, as a part of how fast it is heard as loud and as quick as recorded, as the app's `heardAt`: louder as
 * it goes faster, up to that, and a little quicker.
 */
function heardAt(fast) {
    const part = Math.min(fast, 1);

    return [part, rubbed(part)];
}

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

/** Each piece that has come to another pile, with where it lay, as the app's `travels`, but for dominoes that a line turns, which sound alike wherever they come from. */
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

/** Without what is only to be looked past, or is heard as it is drawn on, as the app's `solid`. */
const solid = ({ piles }) => piles.map(({ faded, ...pile }) => ({ ...pile, pieces: pile.pieces.filter((_, at) => !faded?.includes(at)) })).filter(({ kind, pieces }) => pieces.length && kind !== 'PAD');

/** Where every piece lies, to tell whether one has moved, but for how one would lie if played there. A space in reach may be listed only for that. */
const lying = (view) => write(solid(view).map(({ glow, tags, chips, secret, turned, ...pile }) => pile));

function hasMoved(of, before, now) {
    // A pen passed on makes no sound, only what it draws
    const [were, are] = [before, now].map((view) => ({ ...view, piles: view.piles.filter((pile) => (pile.kind ?? 'CARD') === of && (of !== 'INK' || isOnBoard(pile))) }));
    if (lying(were) === lying(are)) return false;

    const traveled = travels(were, are);

    return !isDropped(traveled) && !isHandful(were, are) && (traveled.length > 0 || !isTurned(were, are, traveled));
}

const marks = ({ piles }) => write(piles.filter(({ chips }) => chips?.length).map(({ id, chips }) => [id, chips]));

/** What each pile whose words, as "+1", have gone on to another's die since `before` says, and both their keys, as the app's `addings`. */
export function addings(before, now) {
    const were = new Map(before.piles.filter(({ pieces }) => pieces.length).map(({ id, sources = [] }) => [write(id), write(sources)]));
    const isAdded = ({ id, sources = [], kind }) => kind === 'DIE' && were.has(write(id)) && were.get(write(id)) !== write(sources);

    return now.piles.filter(isAdded).flatMap(({ id: to, sources = [] }) => sources.map((from) => ({ words: now.piles.find(({ id }) => write(id) === write(from))?.tally, from, to }))).filter(({ words }) => words);
}

/**
 * What is heard of a die as what is added to it turns it, and of what a board that glides from one view to the next is seen to do as it glides, each with when, and with how many percent as loud as it was recorded if not all of that, as the app's `later`.
 * But nothing of the piece on top of a pile that its seat was `offered` to hold, whose own screen moves it and is heard as it does.
 */
export function later(was, shown, offered = []) {
    const [before, now] = without(offered, comparable(was, shown));
    const gliding = Object.entries({ ring: ringHeard, lane: laneHeard, poolTable: hitsHeard(POOL), pocketBoard: hitsHeard(POCKET) }).flatMap(([type, heard]) => wholes(type, before, now).flatMap(([then, it]) => heard(then, it)));

    return [...(addings(before, now).length > 0 ? [['PIECE_TURNED', ADDED]] : []), ...new Map(gliding.map((it) => [it.join(), it])).values()];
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

/** What tells one wait on `seat` from the next, if the table waits on it to choose: from when it could. */
export const waitedOn = (showing, seat) => (!showing.hold && showing.moves.length && isTurnOf(showing, seat)
    ? write([showing.match, showing.offeredSince])
    : undefined);

/** Whether the table has come to wait on `seat`, and no longer does on another, where no piles tell of any, as the app's `hasPassedTo`. */
const hasPassedTo = (seat, before, now) =>
    !goesOnWithout(now, seat) && !seatsWithPieces(now).length && now.toAct.includes(seat) && !before.toAct.includes(seat) && before.toAct.some((other) => !now.toAct.includes(other));

/** Whether `seat` is to be told that it is its turn as it is shown `now`, last having been shown `before`, if anything yet, and whose turn it was at `turn`, as the app's `cues` has it. */
export const isCalled = (before, now, seat, turn) =>
    !now.places && ((isTurnOf(now, seat) && !(turn && isTurnOf(turn, seat))) || (before && hasPassedTo(seat, before, now)));

/** What the table's timer is heard to tick with, and every so many milliseconds, if it ticks, as the app's `ticking`. */
export const ticking = ({ ticks }) => (ticks ? ['TICK', ticks] : null);

// How far anything goes from one view to the next, in tenths of a millimeter, for it to be heard rolling or sliding, as in the app's TableCues
const ROLLED = 10;

/** Each whole of `type` that a pile is drawn as, or holds, as it was `before` and is `now`, as the app's `wholes`. */
function wholes(type, before, now) {
    const [were, are] = [before, now].map(({ piles }) => piles.map(({ pieces }) => pieces.find((piece) => piece?.type === type)).filter(Boolean));

    return are.flatMap((it, at) => (were[at] ? [[were[at], it]] : []));
}

/** Both views without what lies on top of any pile that a seat here was `offered` to hold, as the app's `without`. */
function without(offered, views) {
    const held = offered.filter(({ type }) => type === 'hold').map(({ pile }) => write(pile));
    if (!held.length) return views;

    return views.map((view) => ({ ...view, piles: view.piles.map((pile) => (held.includes(write(pile.id)) ? { ...pile, pieces: pile.pieces.slice(1) } : pile)) }));
}

// The glide from one view to the next, as the app's GLIDE_MILLIS, and halfway through it, which is as near as a view tells when in its tick something hit something
const GLIDE = 66;
const HALFWAY = GLIDE / 2;

const nobodys = ({ marbles }) => marbles.filter(({ seat }) => seat == null).length;

/** What of `cues` is heard `HALFWAY`, as the app's `counted`: each whose count in `now` is more than it was `then`. */
const counted = (then, now, cues) => Object.entries(cues).filter(([count]) => (now[count] ?? 0) > (then[count] ?? 0)).map(([, cue]) => [cue, HALFWAY]);

const ringHeard = (then, ring) => counted(then, ring, { strikes: 'GLASS_CLICKED', knocks: 'BORDER_KNOCKED' });

// What each of `On` is heard as
const POOL = { CUE: 'CUE_STRUCK', RACK: 'RACK_SCATTERED', BALL: 'BALLS_CLICKED', CUSHION: 'CUSHION_HIT', POCKET: 'BALL_POCKETED' };
const POCKET = { CUE: 'RING_STRUCK', RING: 'RINGS_MET', RIM: 'RIM_KNOCKED', POCKET: 'RING_POCKETED' };

/** The cue as it strikes and all that is hit on what it is used on in a tick, by those names, but never how balls roll, as the app's `heard` of each. */
const hitsHeard = (names) => (then, now) => ((now.tick ?? 0) === (then.tick ?? 0) ? [] : (now.hits ?? []).map(({ on, after, loud }) => [names[on], after, loud]));

// How far each goes from one view to the next to be heard as loud and as quick as it was recorded, in tenths of a millimeter, as in the app's TableCues: a marble shot
// at medium speed as it sets off, a folded sheet flicked softly, a weight pushed at medium speed down a shuffleboard table as it sets off, a disc so down a court, and
// a ring struck so
const [SHOT, FLICKED, SLID, CUED, SENT] = [950, 500, 1110, 2110, 2500];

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
// and no folded sheet in the air, or laid down for whoever's turn it now is
function marbleGone(then, { marbles }) {
    const were = new Map(then.marbles.filter(({ isRolling }) => isRolling).map((marble) => [marble.number ?? 0, marble]));

    return farthest(marbles.filter(({ number = 0 }) => were.has(number)).map((marble) => apart(marble, were.get(marble.number ?? 0))));
}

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
 * app's `rolling` has it: as fast as it is seen to go.
 */
export function rolling(was, shown, offered = []) {
    const [before, now] = without(offered, comparable(was, shown));
    const fastest = (type, cue, fast) => {
        const all = wholes(type, before, now).map(([then, it]) => fast(then, it));

        return all.length ? [[cue, heardAt(Math.max(...all))]] : [];
    };
    const sliding = wholes('lane', before, now).map(([then, lane]) => [LANES[lane.bed].heard, diskGone(then, lane) / LANES[lane.bed].slid]).reduce((most, it) => (most && most[1] >= it[1] ? most : it), undefined);

    return Object.fromEntries([
        ...fastest('ring', 'MARBLE_ROLLING', (then, ring) => marbleGone(then, ring) / SHOT),
        ...fastest('desk', 'PAPER_SLIDING', (then, desk) => paperGone(then, desk) / FLICKED),
        ...(sliding ? [[sliding[0], heardAt(sliding[1])]] : []),
        ...fastest('pocketBoard', 'RING_SLIDING', (then, board) => ringGone(then, board) / SENT),
    ]);
}

/** What is heard as a table shown as one view comes to be shown as another, as the app's cues are called. */
export function heard(was, shown) {
    const [before, now] = comparable(was, shown);
    const traveled = travels(before, now);
    const others = {
        CHIPS_MOVED: marks(before) !== marks(now),
        HANDFUL_TAKEN: isHandful(before, now),
        PIECE_TAKEN: traveled.some(isTaken),
        PIECE_TURNED: isTurned(before, now, traveled),
        PIECE_DROPPED: isDropped(traveled),
        // They vanish at once, unlike what else a court does
        MARBLES_PICKED_UP: wholes('ring', before, now).some(([then, ring]) => nobodys(ring) < nobodys(then)),
    };
    const moved = Object.keys(MOVED).filter((cue) => MOVED[cue].some((kind) => hasMoved(kind, before, now)));

    return [...new Set([...moved, ...Object.keys(others).filter((cue) => others[cue])])];
}
