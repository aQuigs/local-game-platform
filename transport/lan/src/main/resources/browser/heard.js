// What is heard of the pieces, worked out as the app's `moves` (TableCues.kt) does: a change to one is a change to both, as HeardAlikeTest
// makes sure. It imports nothing, since that runs it without the rest of the page

const RACKED = ['NUMBER_TILE', 'MAHJONG_TILE', 'LETTER_TILE', 'IVORY_TILE', 'TRIOMINO'];

// What is heard as a piece of each kind comes to another pile, but for cards, which the page has no sound for, and dice, which roll.js has
const MOVED = {
    TILE_MOVED: ['DOMINO', 'PANEL', 'SECTION', ...RACKED],
    CHECKER_MOVED: ['CHECKER', 'MARK', 'CHESSMAN', 'BLOCK', 'TOKEN', 'PEG', 'SOLDIER', 'CAR'],
    FLAP_MOVED: ['FLAP', 'PORTRAIT', 'TRAY'],
    BAG_USED: ['BAG', 'POUCH'],
    COIN_MOVED: ['COIN', 'SPOON'],
    GEM_MOVED: ['GEM'],
    PIN_MOVED: ['PIN', 'MODEL'],
    STONE_MOVED: ['STONE'],
    MARBLE_MOVED: ['MARBLE', 'OPAQUE_MARBLE'],
    CHIPS_MOVED: ['CHIP'],
    PEN_USED: ['PAPER', 'INK'],
};

// What can be taken off a board
const TAKEN = Object.values(MOVED).flat().filter((kind) => !RACKED.includes(kind));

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

/** Each piece that has come to another pile, with where it lay, as the app's `travels`. */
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

/** Where every piece lies, to tell whether one has moved, but for any only to be looked past, or how one would lie if played there. A space in reach may be listed only for that. */
const lying = ({ piles }) => write(piles.map(({ glow, chips, theirs, secret, faded, paid, turned, ...pile }) => ({ ...pile, pieces: pile.pieces.filter((_, at) => !faded?.includes(at)) })).filter(({ pieces }) => pieces.length));

function hasMoved(of, before, now) {
    // A pen passed on makes no sound, only what it draws
    const [were, are] = [before, now].map((view) => ({ ...view, piles: view.piles.filter((pile) => pile.kind === of && (of !== 'INK' || isOnBoard(pile))) }));
    if (lying(were) === lying(are)) return false;

    const traveled = travels(were, are);

    return !isDropped(traveled) && !isHandful(were, are) && (traveled.length > 0 || !isTurned(were, are, traveled));
}

const staked = ({ piles }) => write(piles.filter(({ chips, theirs }) => chips?.length || theirs?.length).map(({ id, chips, theirs }) => [id, chips, theirs]));

/** The bets that have won, as the app's `paid`. */
const paid = (before, now) => now.piles.filter(({ id, paid: won }) => won && (won !== before.piles.find((pile) => write(pile.id) === write(id))?.paid || write(now.bankrolls) !== write(before.bankrolls)));

/** Who has just won, with what their bets were paid and how far they have come out ahead, as the app's `wins`. */
export function wins(was, shown, own) {
    const [before, now] = comparable(was, shown);
    const bets = paid(before, now);

    return (now.bankrolls ?? []).map((has, seat) => ({ seat, bets: bets.filter(({ id }) => (id.seat ?? own) === seat), ahead: Math.max(has - (before.bankrolls?.[seat] ?? has), 0) }))
        .filter(({ bets, ahead }) => bets.length > 0 || ahead > 0);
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

// A drum that has so long to turn, and is not heard after that
const motor = (left) => (left > TURNING ? 'MOTOR_TURNED' : left === TURNING ? 'MOTOR_STOPPED' : 'MOTOR_STOPPED_SOON');

/** What is heard of a prop, each with when, as the app's `Prop.beats`. A ball that comes down from low rattles. */
export function beats(prop) {
    const { type, strikes = STRIKES } = prop;
    if (type === 'roulette') return [['BALL_ROLLED', 0], ['BALL_STRUCK', strikes[0].at], ...strikes.slice(1).map(({ at }, after) => [(strikes[after].high ?? 0) < HOP ? 'BALL_RATTLED' : 'BALL_STRUCK', at])];

    return [...hits(prop).map((at) => [type === 'tower' ? motor(turning(prop) - at) : STRUCK[type] ?? 'PROP_HIT', at]), ...(prop.tune ? [[prop.tune, 0]] : [])];
}

/** What is heard of the marbles of a tube and of chips that bets were paid, each with when, as the app's `later`. */
export function later(was, shown) {
    const [before, now] = comparable(was, shown);
    const [were, are] = [before, now].map(({ piles }) => piles.flatMap(({ pieces }) => pieces).filter((piece) => piece?.type === 'tube'));
    const struck = are.filter((tube) => !were.some((one) => write(one) === write(tube))).flatMap((tube) => tube.hits ?? []);

    return [...struck.map((at) => ['MARBLE_STRUCK', at]), ...(paid(before, now).length > 0 ? [['CHIPS_MOVED', GOES_ON]] : []), ...alleyHeard(...[before, now].map(wholeOf('alley'))).map((cue) => [cue, HALFWAY])];
}

/** What the table's timer is heard to tick with, and every so many milliseconds, if it ticks, as the app's `ticking`. One wound up by hand sounds like clockwork. */
export function ticking({ piles, ticks }) {
    if (!ticks) return null;
    const isWound = piles.some(({ pieces }) => pieces.some((piece) => piece?.make === 'DIAL'));

    return [isWound ? 'CLOCKWORK' : 'TICK', ticks];
}

/** The piece of `type` that a pile of a view is drawn as a whole of. */
const wholeOf = (type) => ({ piles }) => piles.map(({ pieces }) => pieces[0]).find((piece) => piece?.type === type);

/** What is heard of a yard, as the app's `heard` of one: a racer pressed a step along, its head flipped over at an end, or a ball landed in a side yard. `seat`'s own racer is heard as it is pressed. */
function yardHeard(then, yard, seat) {
    if (!then || !yard) return [];
    const racers = yard.racers.map((racer, at) => [then.racers[at], racer]).filter((_, at) => at !== seat);
    const heard = {
        PRESS: racers.some(([old, racer]) => (racer.presses ?? 0) > (old.presses ?? 0)),
        FLIP: racers.some(([old, racer]) => !old.isComingBack !== !racer.isComingBack),
        PIECE_DROPPED: yard.balls.some((ball, at) => ball.isHome && !then.balls[at].isHome),
    };

    return Object.keys(heard).filter((cue) => heard[cue]);
}

// How far a ball or a puck goes from one view to the next, in tenths of a millimeter either way, for it to be heard rolling, as in the app's TableCues
const ROLLED = 10;

const mazesOf = ({ piles }) => piles.map(({ pieces }) => pieces[0]).filter((piece) => piece?.type === 'maze');

// A mark of the ruler, as SpringTray.TICK
const TICK = 806;

/** What is heard of a spring tray, as the app's `heard` of one: the bar's jump, or a disc lifted out that was held tight or was loose. */
function trayHeard(then, tray) {
    if (!then || !tray) return null;
    const gone = then.discs.flatMap((spot, at) => (spot && !tray.discs[at] ? [at] : []));
    if (then.bar - tray.bar >= TICK) return 'BAR_JUMPED';
    if (gone.includes(then.held)) return 'HELD_ONE_TAKEN';
    return gone.length > 0 ? 'LOOSE_ONE_TAKEN' : null;
}

/** What is heard of a court, as the app's `heard` of one: a shot or a lag set off, marbles that hit, and those won picked up. */
function ringHeard(then, ring) {
    if (!then || !ring) return [];
    const shot = ({ marbles }) => marbles.filter(({ shot }) => shot).length;
    const nobodys = ({ marbles }) => marbles.filter(({ seat }) => seat == null).length;

    return Object.entries({
        MARBLE_ROLLED: shot(ring) > shot(then),
        GLASS_CLICKED: (ring.strikes ?? 0) > (then.strikes ?? 0),
        BORDER_KNOCKED: (ring.knocks ?? 0) > (then.knocks ?? 0),
        MARBLES_PICKED_UP: nobodys(ring) < nobodys(then),
    }).flatMap(([cue, isHeard]) => (isHeard ? [cue] : []));
}

// Halfway through the glide from one view to the next, as the app's GLIDE_MILLIS has it, which is as near as a view tells when in its tick a puck hit something
const HALFWAY = 33;

/** What is heard of an alley, as the app's `heard` of one: pucks that hit each other, a cushion or a wall, and one that drops into the pit, each heard `HALFWAY`. */
function alleyHeard(then, alley) {
    if (!then || !alley) return [];
    const more = (count) => (alley[count] ?? 0) > (then[count] ?? 0);

    return Object.entries({ BORDER_KNOCKED: more('clacks'), STONE_MOVED: more('bumps'), WALL_HIT: more('knocks'), DROP: more('drops') }).flatMap(([cue, isHeard]) => (isHeard ? [cue] : []));
}

// How far the fastest puck goes from one view to the next for its roll to be heard as loud as it was recorded: Rebound's medium push of 2 m/s over a tick of 66 ms, as in the app's TableCues
const ROLLS_AS_RECORDED = 1320;

/** How fast the fastest puck of an alley is seen to roll as a table shown as one view comes to be shown as another, as the app's `rolling` has it. */
export function rolling(was, shown) {
    const [then, alley] = comparable(was, shown).map(wholeOf('alley'));
    if (!then || !alley) return 0;
    const farthest = Math.max(0, ...alley.pucks.slice(0, then.pucks.length).map(({ x, y }, at) => Math.hypot(x - then.pucks[at].x, y - then.pucks[at].y)));

    return farthest > ROLLED ? farthest / ROLLS_AS_RECORDED : 0;
}

/** What is heard as a table shown as one view comes to be shown as another, as the app's cues are called, but for what `seat` heard as it made it. */
export function heard(was, shown, seat) {
    const [before, now] = comparable(was, shown);
    const traveled = travels(before, now);
    const [then, pond] = [before, now].map(wholeOf('pond'));
    const tray = trayHeard(...[before, now].map(wholeOf('springTray')));
    const [were, are] = [before, now].map(mazesOf);
    const mazes = are.flatMap((maze, at) => (were[at] ? [[were[at], maze]] : []));
    const others = {
        CHIPS_MOVED: staked(before) !== staked(now) || paid(before, now).length > 0,
        HANDFUL_TAKEN: isHandful(before, now),
        PIECE_TAKEN: traveled.some(isTaken),
        PIECE_TURNED: isTurned(before, now, traveled),
        PIECE_DROPPED: isDropped(traveled),
        HEAD_SENT: pond?.heads.some(({ isUp }, at) => isUp && !then.heads[at].isUp),
        DROP: pond?.eaten > (then?.eaten ?? 0),
        MARBLES_MET: pond?.strikes > (then?.strikes ?? 0),
        WALL_HIT: mazes.some(([was, maze]) => (maze.knocks ?? 0) > (was.knocks ?? 0)),
        HOLE_DROP: mazes.some(([was, maze]) => maze.hole !== undefined && was.hole === undefined),
        ROLLING: mazes.some(([was, maze]) => maze.hole === undefined && maze.round === was.round && Math.max(Math.abs(maze.x - was.x), Math.abs(maze.y - was.y)) > ROLLED),
        ...(tray && { [tray]: true }),
    };
    const moved = Object.keys(MOVED).filter((cue) => MOVED[cue].some((kind) => hasMoved(kind, before, now)));

    return [...new Set([...moved, ...Object.keys(others).filter((cue) => others[cue]), ...yardHeard(...[before, now].map(wholeOf('yard')), seat), ...ringHeard(...[before, now].map(wholeOf('ring')))])];
}
