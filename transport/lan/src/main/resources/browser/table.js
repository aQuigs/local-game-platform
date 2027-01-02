import { placesOf } from './atonce.js';
import { blockTowerBoard } from './blocktower.js';
import { contraptionBoard } from './contraption.js';
import { PRINTED } from './boards.js';
import { REACH, chained, isAcross } from './chain.js';
import { chatButton, me, talkButton } from './chat.js';
import { turnPage, wordPages } from './fit.js';
import { isToBetOn } from './chips.js';
import { h, listed, overAll, style } from './dom.js';
import { hasFinger } from './kept.js';
import { MOST_ABREAST, gridOf, isInRows, scrolls } from './inrow.js';
import { fieldFor, keyboard, line as lineOf, typedField, typedLine, typesOnDevice } from './keyboard.js';
import { filingsBoard } from './filings.js';
import { unaccented } from './draft.js';
import { formSheet } from './form.js';
import { handlingOf, numbersOf, positionsOf, put } from './handling.js';
import { isTurnOf } from './heard.js';
import { flipped, turned } from './laid.js';
import { lenses } from './lenses.js';
import { spaced } from './live.js';
import { loom, wordButton } from './loom.js';
import { WHOLE, lookAt } from './map.js';
import { mazeBoards } from './maze.js';
import { monkeysBoard } from './monkeys.js';
import { nightScores } from './night.js';
import { bidOn, isForChips, isHand, isNamed, isToRead, keyOf, pieceAt } from './offer.js';
import { cornersOf, litPrint, litOver, space } from './outlined.js';
import { paper } from './paper.js';
import { TIMED } from './panels.js';
import { pegBoard } from './pegs.js';
import { LOOKS, ORDERS, SUITS, breadthOf, cardOf, deckOf, drawBets, drawCard, drawChips, drawDie, drawPiece, drawStacks, haveOrders, isKept, isShuffled, isSolid, lookOf, marks, orderWords, spokenBets, tokenAt } from './pieces.js';
import { pond } from './pond.js';
import { BACKS, PRINTS } from './prints.js';
import { onRack, untouched } from './rack.js';
import { pads, wordCard } from './sketch.js';
import { levels, slanted } from './slant.js';
import { settings, settingsButton } from './settings.js';
import { slideBoard } from './slideboard.js';
import { stats } from './stats.js';
import { springTray } from './springtray.js';
import { strips } from './strips.js';
import { swungTo, waysToTurn } from './swung.js';
import { quiltingBoard } from './quilting.js';
import { tilingBoard } from './tiling.js';
import { tissueHoop } from './tissuehoop.js';
import { fingerSpots } from './fingerspots.js';
import { buttonOf } from './told.js';
import { letterTray, timed } from './tray.js';
import { tubeBoard } from './tube.js';
import { deskBoard } from './desk.js';
import { iceTray } from './icetray.js';
import { yard } from './yard.js';
import { alleyBoard } from './alley.js';
import { matBoard, matOf } from './mat.js';
import { hoopsBoard } from './hoops.js';
import { laneBoard } from './lane.js';
import { pocketedBoard } from './pocketed.js';
import { poolBoard } from './pool.js';
import { END, PARTING, laneOf, tallOf } from './parting.js';
import { ringBoard } from './ring.js';

const ENDINGS = { one: 'st', two: 'nd', few: 'rd', other: 'th' };
const ordinals = new Intl.PluralRules('en', { type: 'ordinal' });
const nth = (place) => `${place + 1}${ENDINGS[ordinals.select(place + 1)]}`;

// More names than that would take lines of their own, and nobody reads them, as in Waiting.kt
const MOST_NAMED = 6;

// So many piles that everyone plays to make a row, as in TablePlan.kt
const ROW_OF_PILES = 4;

// How many of a row of them that scrolls are in view, as there
const IN_VIEW = 3.4;

// How many columns of a score sheet are wide enough on a phone
const MOST_COLUMNS = 8;

// How far apart the cards of a row lie in the crowded middle of the table, in card widths, as in style.css
const CLOSE = .45;

// A hand whose cards are not seen is drawn as at most this many backs
const FAN = 10;

// How the upper of two fives lies on the lower by how many marks of it show, as the app's ScoreCards has it: so far right and down, and turned
const COVERS = [[0, 0, 0], [.225, .135, 30], [0, .26, 90], [0, .74, 90], [.7, .74, 90], [.8, 0, 0]];
const FIVE = 5;

// How far off its pile's middle each card of a heap lies, in card widths, as in the app's TablePlan, and the room they take
const LEANS = [.1, -.3, .3, -.1];
const HEAP = 1.9;

// The most that are drawn of pieces that lie loose, as there
const LOOSE = 12;
const lean = (pile, position) => (pile.layout === 'HEAP' && position !== undefined ? `--lean: ${LEANS[position % LEANS.length]}` : undefined);

// Which way one pile lies from another: so far to the right and so far down
const DIRECTIONS = { UP: [0, -1], UP_RIGHT: [1, -1], RIGHT: [1, 0], DOWN_RIGHT: [1, 1], DOWN: [0, 1], DOWN_LEFT: [-1, 1], LEFT: [-1, 0], UP_LEFT: [-1, -1] };

// How tall a card is, how much of one shows from under the next in a pile around another, and how far that pile is from it, in card widths
const ASPECT = 1.4;
const PEEK = .36;
const APART = .12;

// A pile around another grows no longer than so many cards, and those between the first and the last then close up
const LONGEST_SPOKE = 3;

// A space that a line is not broken at, and how long what is said of a seat may be to have no other
const UNBROKEN = '\u00A0';
const LONGEST_UNBROKEN = 16;

// With its suits as plain type and not as emoji
const plain = (text) => text?.replace(/[♣♦♥♠]/g, '$&\uFE0E');

export const isWide = matchMedia('(orientation: landscape)');

/** What the game says, with the names of the `players` it speaks of. */
const namedAmong = (players, words) => words?.replace(/\{(\d+)\}/g, (_, seat) => players[seat] ?? '');

/** What a notice says, of the one of the `players` it is about, if any. */
export const spoken = (players, { seat, text }) => [players[seat], plain(namedAmong(players, text))].filter(Boolean).join(' ');

// The boards that are pictures, triangles or dotted paper, by the shade of their cells
const PICTURED = { PIT: 'painted pits', PEGHOLE: 'painted pegholes', FIELD: 'painted field', DIMPLE: 'painted dimples', CROSSING: 'painted crossings', TRIANGLE_UP: 'triangular', TRIANGLE_DOWN: 'triangular', DOTTED: 'dot-paper', BETWEEN_DOTS: 'dot-paper' };

// What is printed on the squares of a board for letter tiles, where there is no room for all of it
const PRINT = { DOUBLE_LETTER: 'DL', TRIPLE_LETTER: 'TL', DOUBLE_WORD: 'DW', TRIPLE_WORD: 'TW', STAR: '★' };

/** The print of a board that is without some rows of its picture: all that is above those, and a row more for no gap to show, and then all that is under them. */
const halves = ({ columns, picture, lower, seam }) => [[1, seam.above + 1, '0%'], [1 + seam.above, seam.under, '100%']].map(([row, rows, end]) =>
    h('div', { 'aria-hidden': 'true', style: `grid-area: ${lower + row} / 1 / span ${rows} / -1; background: url(${picture}) 50% ${end} / ${seam.columns / columns * 100}% ${seam.rows / rows * 100}%` }));

/** Where a place is on the grid of its board. A grid has no lines past its edges, so what reaches past them, as a piece that lies askew with room to turn, does so by its margins. */
function areaOf({ column, row, columns: wide = 1, rows: tall = 1 }, columns, rows) {
    const past = [-row, column + wide - columns, row + tall - rows, -column].map((cells) => Math.max(cells, 0));
    const [above, right, below, left] = past;
    const area = `grid-area: ${row + above + 1} / ${column + left + 1} / span ${tall - above - below} / span ${wide - left - right}`;

    return past.some(Boolean) ? `${area}; margin: ${past.map((cells) => `calc(var(--space) * -${cells})`).join(' ')}` : area;
}

/** A board in two parts to lie beside each other, each with its own of the `cells`, as `cell` draws them: all down to where its print folds, and all under that. */
const folded = ({ columns, rows: all, picture, fold }, sort, cells, cell) => [['folded', 0, fold], ['under-fold', fold, all]].map(([part, top, foot]) => {
    const rows = foot - top;
    const own = cells.filter(({ place: { row } }) => row >= top && row < foot).map((pile) => cell({ ...pile, place: { ...pile.place, row: pile.place.row - top } }));

    return h('div', { class: `board ${sort} ${part}`, style: style({ columns, rows, picture: `url(${picture})`, lies: `0 ${top && '100%'} / 100% ${all / rows * 100}%` }) }, own);
});

/** Where one of a heap lies in a hollow, which may be a long one, from the middle of it to its edge, as the app's PicturedBoard has it. */
function strewn(index, { column, row, columns, rows }) {
    const layer = columns + rows > 2 ? 16 : 7;
    const out = Math.sqrt((layer - index % layer - .3) / layer) * .8;
    const turn = 2.4 * index + Math.floor(index / layer) + column * 3 + row;

    return { x: out * Math.cos(turn), y: out * Math.sin(turn) };
}

/** What goes from all of a board to the part of it to look at closely and back, or back to where play is once a hand has moved it, as the app's Nearness. */
function nearness(isWhole, isMoved, onclick) {
    const [said, icon] = isMoved
        ? ['Back to where play is', 'M16 12a4 4 0 1 1-8 0a4 4 0 1 1 8 0M20 12a8 8 0 1 1-16 0a8 8 0 1 1 16 0M12 1v3M12 20v3M1 12h3M20 12h3']
        : [isWhole ? 'Look closely' : 'See all of the board', `M15 15 20 20M16 9.5a6.5 6.5 0 1 1-13 0a6.5 6.5 0 1 1 13 0M7 9.5h5${isWhole ? 'M9.5 7v5' : ''}`];

    return h('button', { class: 'nearness', onclick, 'aria-label': said }, h('svg', { viewBox: '0 0 24 24' }, h('path', { d: icon })));
}

/** What each seat's player writes in what they take, as the app's Wording has it: the first letter of their name, or its first two, or the first and their seat number, whichever tells it from the others' first. */
function initials(names) {
    const letters = names.map((name) => unaccented(name).toUpperCase().replace(/[^A-Z]/g, ''));
    const isOwn = (seat, start) => letters.every((other, at) => at === seat || !other.startsWith(start));

    return letters.map((each, seat) => [each.slice(0, 1), each.slice(0, 2)].find((start) => start && isOwn(seat, start)) ?? `${each.slice(0, 1)}${seat + 1}`);
}

const placeOf = (pile) => pile.place?.type ?? 'seat';

/** The keys of the piles that what comes to one is seen to come from, for fly.js. */
const cameBy = ({ sources }) => (sources?.length ? JSON.stringify(sources.map(keyOf)) : undefined);

/** Which of a row's cards lies in each place along it, with none where one has left a gap. */
function alongRow(positions, gaps = []) {
    const left = [...positions];

    return Array.from({ length: positions.length + gaps.length }, (_, place) => (gaps.includes(place) ? undefined : left.shift()));
}

/** Which of a row's pieces lies on each of the spaces printed for them, and past those. */
function onSpaces(pile) {
    const places = placesOf(pile);

    return Array.from({ length: Math.max(pile.spaces.length, ...places.map((place) => place + 1)) }, (_, place) => (places.includes(place) ? places.indexOf(place) : undefined));
}

/** A side's points, on two fives, over what it is called. */
function scoreCards({ side, points }, called) {
    const shown = Math.min(Math.max(points, 0), 2 * FIVE);
    const [right, down, turn] = COVERS[shown > FIVE ? shown - FIVE : shown];
    const [under, over] = (side.includes(0) ? ['DIAMONDS', 'HEARTS'] : ['CLUBS', 'SPADES']).map((suit) => ({ rank: 'FIVE', suit }));
    const pile = { id: { name: `score ${called}` }, pieces: [under, shown > FIVE ? over : null] };
    const five = (position, part, turned) =>
        h('div', { style: `--x: ${right * part}; --y: ${down * part}; --turn: ${turned}` }, drawCard(pile, position, '', undefined, 'TRADITIONAL'));

    return h('div', { class: 'score' }, h('div', { class: 'fives', 'aria-hidden': 'true' }, five(0, -.5, 0), five(1, .5, turn)), h('small', {}, `${called} ${points}`));
}

const emptyPlace = (looks = '', onclick = undefined) => h(onclick ? 'button' : 'div', { class: `card empty ${looks}`, onclick, 'aria-label': 'empty place' });

/** How a pile around another lies, in card widths from its middle. The app's `Spoke` has why each thing is as it is. */
function spoke({ pieces, place }) {
    const [right, down] = DIRECTIONS[place.direction];
    const [x, y] = [right, down].map((part) => part / Math.hypot(right, down));
    const length = ASPECT + PEEK * (Math.max(Math.min(pieces.length, LONGEST_SPOKE), 1) - 1);
    const start = !right ? ASPECT / 2 + APART : !down ? .5 + APART : .5 + Math.SQRT2 * (.5 + APART);
    const middle = start + length / 2;

    return {
        x: x * middle,
        y: y * middle,
        turn: Math.atan2(x, -y) * 180 / Math.PI - 180,
        width: Math.abs(y) + Math.abs(x) * length,
        height: Math.abs(x) + Math.abs(y) * length,
        step: (length - ASPECT - PEEK) / Math.max(pieces.length - 2, 1),
    };
}

/** How a pile and those `around` it lie, and the room that takes: as much on each side, so that the pile stays in the middle however long the others are. */
function laid(around) {
    const lies = [{ x: 0, y: 0, turn: 0, width: 1, height: ASPECT }, ...around.map(spoke)];
    const across = Math.max(...lies.map(({ x, width }) => Math.abs(x) + width / 2));
    const down = Math.max(...lies.map(({ y, height }) => Math.abs(y) + height / 2));

    return { lies, room: { left: across, right: across, up: down, down } };
}

/** In a cell one card tall, more cards than this stay as wide as this many would be, and lie on each other, as the app's Board has them. */
const FEW = 3;

/** How far apart cards spread in a cell so `wide` and `tall` lie, for the width of each, if they have to lie on each other. */
function lapped({ layout, pieces, place, gaps = [] }, { isCard, aspect = 1 }, wide, tall) {
    const count = pieces.length + gaps.length, few = Math.min(wide / FEW, tall / aspect);

    // Where one is to be chosen or read, all of each is seen
    return layout === 'SPREAD' && isCard && place?.shade !== 'CHOICE' && count > FEW && few * count > wide && few * aspect * 2 > tall ? (wide / few - 1) / (count - 1) : undefined;
}

/** How wide each piece of a pile is, side by side in rows in a cell so `wide` and `tall`, as the app's Board has it. */
function inRows(pile, look, wide, tall, most) {
    const { layout, pieces, gaps = [] } = pile, { isCard, isBuiltIn, isThick, aspect = 1 } = look;
    const count = ['SPREAD', 'SUPPLY'].includes(layout) ? Math.max(pieces.length + gaps.length, 1) : 1;
    const breadth = lapped(pile, look, wide, tall) ?? breadthOf(pieces[0]);
    const widest = (across) => Math.min(wide / (1 + (across - 1) * breadth), tall / (Math.ceil(count / across) * aspect));

    return Math.min(Math.max(...Array.from({ length: count }, (_, at) => widest(at + 1))), isCard || isBuiltIn || isThick ? Infinity : most);
}

const isSet = (pile) => pile.layout === 'JOINED' && pile.id.seat === undefined;

/** `piles` with the cards of the one with the key `read` laid out over the middle, as those to choose from are, which come before it, as the app's `reading`. */
function reading(piles, read) {
    const over = piles.find((pile) => keyOf(pile.id) === read && isToRead(pile));
    const cells = piles.filter((pile) => placeOf(pile) === 'cell').map(({ place }) => ({ columns: 1, rows: 1, ...place }));
    if (!over || !cells.length || cells.some(({ shade }) => shade === 'CHOICE')) return piles;

    const place = { type: 'cell', column: 0, row: 0, shade: 'CHOICE', columns: Math.max(...cells.map(({ column, columns }) => column + columns)), rows: Math.max(...cells.map(({ row, rows }) => row + rows)) };

    return piles.flatMap((pile) => (pile === over ? [{ ...pile, id: { ...pile.id, name: 'read' }, pieces: [], sideways: [], counters: {}, tags: {} }, { ...pile, layout: 'SPREAD', place, label: '', tally: '', sideways: [] }] : [pile]));
}

/** Whether the pile with the key `read` is one of `piles` that can be laid out to be read. */
export const isOpen = (piles, read) => reading(piles, read) !== piles;

/** Whether reading how to play is a move among these, as in Mao. */
export const paysToRead = (moves) => moves.some(({ type, feature }) => type === 'use' && feature === 'GUIDE');

/** Whether this browser watches because its player sits out, as the app's `Place.sitsOut` has it. */
export const sitsOut = (place) => place.watching != null && (place.out ?? []).includes(me(place));

/** What one who watches is told of the next game, as the app works it out from `Place.sitsOut` and `Place.isNext`. */
function watchingNow(place) {
    const { watchers = [], free = 0, out = [] } = place;

    if (sitsOut(place)) return "You're sitting out";
    return watchers.filter((name) => !out.includes(name)).slice(0, free).includes(me(place)) ? "You're in the next game" : 'No free seat in this game';
}

let last = { buttons: [] };

/** The `buttons` of a `match`, or only the room of the last there were. */
function lastBeside(buttons, match) {
    if (buttons.length) last = { match, buttons };
    if (buttons.length || last.match !== match) return buttons;

    return last.buttons.map((button) => {
        const room = button.cloneNode(true);
        room.disabled = true;
        room.style.visibility = 'hidden';

        return room;
    });
}

/** Whether the table is covered, for nobody to study it for free, as the app's `Snapshot.isCovered`. */
const isCovered = ({ hold, isStudied }, aside) => isStudied && (aside || hold && !hold.goesOn);

/** Any game's table, with this seat nearest and the others across from it, its hand sorted by `order`, its notebook open if there are `notes`, and what it has `told` to look back on. */
export function table({ place, showing, returning, nudges = {}, chat }, offer, { order, isAside, isLeaving, looked, notes, reading: read, told, played: sent, opened, draft }, act) {
    const named = (words) => namedAmong(place.players, words);

    const lettered = initials(place.players);

    /** What is printed on a piece, with players' names for the seats it speaks of, or written there in a seat's initial. */
    const worded = (piece) => (['phrase', 'panel'].includes(piece?.type) ? { ...piece, words: named(piece.words), lead: named(piece.lead), timer: TIMED.includes(piece.make) ? showing.timer : undefined }
        : piece?.type === 'initial' ? { ...piece, letters: lettered[piece.seat] } : piece);

    const { isHidden } = showing;
    const view = { ...showing.view, piles: reading(showing.view.piles, opened).map((pile) => ({ ...pile, pieces: pile.pieces.map(worded) })) };
    const seats = place.players.map((name, seat) => ({ seat, name, toAct: showing.toAct.includes(seat), away: place.away?.includes(seat), nudger: nudges[seat] }));
    // One without a seat watches from the first, and is told what next
    const near = seats[place.seat ?? 0];
    const far = [...seats.slice(near.seat + 1), ...seats.slice(0, near.seat)];
    // As the app's `lookedAt`
    const [up, ...others] = seats.filter(({ toAct }) => toAct);
    const lookedAt = up && !others.length ? up.seat : view.notice?.seat;
    // For seatrow.js
    const placeIn = (those) => (lookedAt === undefined ? undefined : those.findIndex(({ seat }) => seat === lookedAt));
    const watching = place.seat === undefined && watchingNow(place);
    // Its bar, which is the one the app has unless its player likes another
    const isTurn = place.seat !== undefined && place.players.length > 1 && !returning && !showing.hold && isTurnOf(showing, place.seat);
    const isOnBar = isTurn && settings.turnSign === 'BAR';
    const rim = settings.turnSign === 'RIM' && h('div', { class: `turn-rim ${isTurn ? 'lit' : ''}` });
    const covers = new Map(view.piles.filter((pile) => placeOf(pile) === 'over').map((pile) => [keyOf(pile.place.pile), pile]));
    const looming = view.piles.find((pile) => placeOf(pile) === 'looming');
    const hand = view.piles.find((pile) => isHand(pile) && pile.id.seat === place.seat);

    // Chains with nothing to go out from, each in a row with the seat that owns it, and with those that it parts into
    const lanes = view.piles.filter((pile) => pile.layout === 'CHAIN' && placeOf(pile) === 'seat');
    const partedOf = ({ id }) => laneOf(view.piles.filter((pile) => pile.layout === 'CHAIN' && pile.id.seat === id.seat));

    const pilesOf = (seat, where) => view.piles.filter((pile) => pile.id.seat === seat && pile.layout !== 'ASIDE' && pile !== hand && !lanes.includes(pile) && !isSet(pile) && !(pile.kind in whole) && where.includes(placeOf(pile)));

    const isCell = (key) => view.piles.some((pile) => placeOf(pile) === 'cell' && keyOf(pile.id) === key);

    const pileAt = (id) => view.piles.find((pile) => keyOf(pile.id) === keyOf(id));

    // Where its player is to find out what can be done, what may be tried looks like anything else
    const canIf = (shown) => (shown ? 'can' : 'untold');

    const triedOn = offer.tried && keyOf(offer.tried.play.to);

    /** How a card of a pile looks and what clicking it does. A pile that a pick can go to is clicked for that, even one to pick from. */
    function touch(pile, position) {
        const key = keyOf(pile.id);
        // A click closes one that is open, whatever it would do to it where it lies
        const move = key === opened ? undefined : offer.touches.get(key);

        if (isHidden && pile.secret) return ['whole', act.peek];
        if (move?.type === 'write') return [move.text.length < offer.typed.text.length ? 'whole picked' : 'whole can', () => act.choose(move)];
        // It turns there what is tried on it
        if (key === triedOn) return ['whole can', () => act.touch(keyOf(offer.tried.play.from), offer.tried.play.positions[0])];
        // Their name alone is ringed
        if (move) return [move.type === 'point' ? 'whole' : `whole ${canIf(offer.shows(move))} ${offer.ready.has(key) ? 'goal' : ''}`, () => act.play(move)];
        if (offer.lifts.has(key)) return [`whole ${offer.pick?.from === key ? 'picked' : canIf(!view.hidesMoves)} movable lifts`, () => act.lift(key)];
        if (!offer.sources.has(key)) return [];

        // As the app's `picking`: nobody has to be told all the time of what there are only words for before someone else, as a gift to them
        const isQuiet = pile.id.seat !== undefined && pile.id.seat !== near.seat && !offer.dims(key) && !offer.playing(key, position);
        const looks = offer.isPicked(key, position) ? (offer.tried ? 'tried' : 'picked') : offer.swap(key, position) ? 'can swap' : offer.canPlay(key, position) ? (isQuiet ? '' : canIf(offer.showsPiece(key, position))) : offer.dims(key) ? 'dim' : '';
        const canTouch = offer.canTouch(key, position);
        // What drag.js goes by, as the app's `Grasp`
        const how = !canTouch || !offer.canMove(key, position) ? '' : offer.playing(key, position) ? ' movable plays' : ' movable';
        return [`${looks}${how}`, canTouch ? () => act.touch(key, position) : undefined];
    }

    /** What is picked as it lies on its place already, which has left the hand for it. */
    function drawTried({ play: { from, positions: [position] }, piece }) {
        const held = pileAt(from);

        return drawPiece({ ...held, pieces: held.pieces.with(position, piece) }, position);
    }

    /** Clicked where nothing else is, one whose cards are to be read has them laid out, or put back. */
    const opening = (pile) => {
        const key = keyOf(pile.id), open = () => act.open(key);

        return (isToRead(pile) || key === opened) && { tabindex: 0, onclick: ({ target }) => target.closest('button') || open(), onkeydown: ({ key: pressed, target, currentTarget }) => pressed === 'Enter' && target === currentTarget && open() };
    };

    const isFanned = (pile) => isHand(pile) && pile !== hand && pile.pieces.every((card) => !card);

    // The host may yet turn away what is ahead of it
    const racked = (pile, sorted) => onRack(pile.pieces, sorted, order, showing.unsure || pile.gaps?.length > 0, isShuffled(pile), (position) => sent.includes(pieceAt(pile.id, position)));
    // A hand as it was is not to undo how its player has arranged it since
    const inHand = (pile, sorted) => (pile !== hand || !isKept(pile) ? sorted : showing.isReplay ? untouched(() => racked(pile, sorted)) : racked(pile, sorted));

    // The next is another
    if (!hand && !act.isExample && !showing.isReplay) onRack([], [], order);

    const lies = hand && handlingOf(hand, showing.handled);

    /** Clicked where nothing else is, a card of the hand that is handled here is lifted, or put down. */
    function lifting(pile, position) {
        // One too soon to play it is not to signal instead
        if (pile !== hand || !lies || pile.playsAtTouch) return undefined;

        const card = numbersOf(lies)[position];

        return () => act.handle((now) => put(now, { up: now.up?.includes(card) ? now.up.filter((each) => each !== card) : [...now.up ?? [], card] }));
    }

    /** As the app's `Spot.vacant`. */
    const isVacant = (pile) => !pile.pieces.length && !pile.chips?.length && !pile.gaps?.length && placeOf(pile) === 'middle';

    /** A pile where it lies, under any that lies over it. In the middle there is nothing to see of an empty one, unless its place is to be. */
    function spot(pile, isPlaceSeen) {
        const over = covers.get(keyOf(pile.id));
        // With nothing yet over it, it is clicked for both
        const clicked = over?.pieces.length === 0 && offer.touches.has(keyOf(over.id)) ? over : pile;
        const [looks, press] = touch(clicked);
        if (isVacant(pile) && !looks && !isPlaceSeen) return null;

        const { pile: kind, isOne } = lookOf(pile);
        const stacked = pile.layout === 'STACK';
        const isLoose = pile.layout === 'LOOSE';
        const fanned = isFanned(pile);
        const handling = handlingOf(pile, showing.handled);
        const by = (position) => (pile.pieces[position]?.type !== 'scan' ? ORDERS[order](pile.pieces[position], view) : 0);
        const all = [...pile.pieces.keys()];
        const shown = handling ? positionsOf(handling) : isLoose ? all.slice(-LOOSE) : stacked ? all.slice(-1) : pile.layout === 'HEAP' ? all.slice(-LEANS.length) : fanned ? all.slice(0, FAN) : isHand(pile) ? inHand(pile, all.sort((a, b) => by(a) - by(b))) : all;
        // Touched whole, it takes a click anywhere along its row, as in the app: between its pieces, and where one has gone since the click began
        const pressed = pile.layout === 'ROW' && !over && looks?.startsWith('whole') ? press : undefined;
        const gap = () => pressed && h('button', { class: 'card empty gone', onclick: pressed, tabindex: -1, 'aria-hidden': 'true' });
        const lower = pile.spaces?.length ? onSpaces(pile) : alongRow(shown, pile.gaps);
        const upper = over ? alongRow([...over.pieces.keys()], over.gaps) : [];
        const card = cardOf(pile);
        const reach = (position) => {
            const [looks, onclick = lifting(pile, position)] = touch(clicked, position);
            return [looks, onclick];
        };
        const slots = Array.from({ length: Math.max(lower.length, upper.length, 1) }, (_, place) => h('div', { class: `slot ${pile.glow?.[lower[place]]?.toLowerCase() ?? ''} ${handling?.up?.includes(handling.order[place]) ? 'up' : ''}`, 'data-place': place, 'data-number': handling?.order[place], style: card ? card.at(place) : lean(pile, lower[place]) },
            // Under a card that is lifted
            pile.isNumbered && h('span', { class: 'nth' }, nth(place)),
            lower[place] !== undefined ? drawPiece(pile, lower[place], ...reach(lower[place])) : pile.spaces?.length ? null : stacked || pile.isNumbered || !pile.gaps?.includes(place) || (!place && !pile.pieces.length && looks) ? emptyPlace(...(pile.label || looks ? [looks, press] : ['unnamed'])) : gap(),
            upper[place] !== undefined && drawPiece(over, upper[place], ...touch(over, upper[place])),
            pile.counts?.[lower[place]] > 1 && h('b', {}, `${pile.counts[lower[place]]}`),
            marks(pile, lower[place]),
            pile.tellsSize && place > 0 && place === lower.length - 1 && h('b', {}, `${pile.pieces.length}`),
        ));

        // As of a bid
        const isCountedBeside = pile.pieces[0]?.type === 'die';

        return h('div', { class: `pile ${pile.layout.toLowerCase()} ${kind} ${fanned ? 'fanned' : ''} ${pile.deck && isInRows(pile, view) ? 'in-rows' : ''} ${over ? 'covered' : ''} ${isForChips(pile) ? 'for-chips' : ''} ${handling ? 'handled' : ''} ${pile === hand && isKept(pile) && !lookOf(pile).isRacked ? 'kept' : ''} ${handling?.isClosed ? 'closed' : ''} ${pile.isNumbered ? 'numbered' : ''} ${pile.heading ? 'headed' : ''}`, 'data-at': keyOf(pile.id), 'data-sources': cameBy(pile), ...(isForChips(pile) && { 'data-purse': keyOf(pile.id), 'data-chips': pile.chips?.join(' ') ?? '' }), ...won(pile), style: style({ count: slots.length }), ...(isOne && { role: 'img', 'aria-label': pile.label }) },
            pile.heading && h('p', { class: 'heading' }, named(pile.heading)),
            h('div', { class: `cards ${pile.pieces.length > 1 && !isCountedBeside && !card ? 'deep' : ''} ${card ? 'on-card' : ''}`, style: card?.picture, ...(pressed ? { onclick: ({ target }) => target.closest('button') || pressed() } : opening(pile)), 'data-tally': isLoose && !isNamed(pile) && pile.pieces.length ? `${pile.pieces.length}` : pile.tally }, isCountedBeside && stacked && pile.pieces.length > 0 && h('strong', {}, `${pile.pieces.length} ×`), slots),
            (isNamed(pile) || (fanned && pile.label)) && h('small', {}, isCountedBeside ? pile.label : `${pile.label} ${pile.pieces.length > (fanned ? 0 : 1) ? pile.pieces.length : ''}`),
            isForChips(pile) ? drawStacks(pile.chips) : drawChips(pile.chips),
        );
    }

    /** The pieces of a chain from so many of them on. */
    function track(chain, from = 0) {
        const [looks = '', onclick] = touch(chain);
        const tiles = [...chain.pieces.keys()].slice(from).map((position) => h('span', {}, drawPiece(chain, position)));

        return h('button', { class: `track ${looks}`, onclick, disabled: !onclick, 'aria-label': onclick && `${seats[chain.id.seat]?.name ?? ''} ${chain.label}`.trim() }, drawChips(chain.chips), tiles);
    }

    /** A row with a seat, what it holds and how its chain ends, or with a chain that is nobody's. What it holds once that is turned up takes the chain's place. */
    function lane(chain) {
        const seat = seats[chain.id.seat];
        const held = seat && seat !== near ? pilesOf(seat.seat, ['seat']) : [];
        const isTurnedUp = held.some((pile) => !isFanned(pile) && pile.pieces.length);
        const { ends, partings } = partedOf(chain);

        return h('div', { class: 'lane' },
            seat ? seatName(seat) : h('div', { class: 'name' }, h('span', {}, chain.label)),
            h('div', { class: isTurnedUp ? 'turned-up' : 'held' }, isTurnedUp ? group(held) : held.filter(isFanned).flatMap((pile) => [spot(pile), h('small', {}, pile.pieces.length)])),
            !isTurnedUp && (ends[0] === chain ? track(chain) : h('div', { class: 'tracks', style: style({ end: END, across: PARTING }) },
                drawChips(chain.chips),
                partings.map(([from, others]) => h('div', { class: 'parting', style: style({ down: others.length }) }, h('span', {}, drawPiece(from, from.pieces.length - 1)), h('div', {}, others.map((other) => track(other, -1))))),
                ends.map((end) => track(end, -1)),
            )),
        );
    }

    /** The far seats' in turn, then any that is nobody's, then this one's. */
    const inLanes = () => [...far.map(({ seat }) => seat), undefined, near.seat].flatMap((seat) => lanes.filter(({ id }) => id.seat === seat)).map(lane);

    /** A domino with the chains that go out from it. Any of a chain's dominoes is clicked for all of it. */
    function chains(pile, around) {
        const first = pile.pieces.at(-1);
        const laid = chained(around, first);
        const tiles = around.flatMap((chain, index) => laid[index].map((lies, position) => ({ chain, position, ...lies })));
        const reach = (way) => Math.max(1, ...tiles.map(({ y, turn }) => way * y + (turn % 180 ? .5 : 1)));
        const room = { left: REACH, right: REACH, up: reach(-1), down: reach(1) };

        function tile({ chain, position, x, y, turn }) {
            const [looks, onclick] = touch(chain, position);
            const drawn = chain.pieces.length ? drawPiece(chain, position, position === chain.pieces.length - 1 ? looks : '', onclick) : onclick && emptyPlace(looks, onclick);

            return drawn && h('div', { style: style({ x, y, turn }) }, drawn);
        }

        return h('div', { class: 'wheel chains dominoes', style: style(room) }, h('div', { style: style({ x: 0, y: 0, turn: isAcross(first) ? 0 : -90 }) }, spot(pile)), tiles.map(tile));
    }

    /** What is said by a token, with its word for a screen reader, and on a `tab` where that is not what is printed there. */
    const litKey = (say, lies = '', tab = null) => h('button', { class: 'key', style: lies + tokenAt(say.token.picture), onclick: () => act.play(say), 'aria-label': named(say.word) }, tab);

    /** The board, if there is one, with each pile in its cell. All of a cell is clicked for the only piece that moves. */
    function board() {
        const all = view.piles.filter((pile) => placeOf(pile) === 'cell').map((pile) => ({ ...pile, place: { shade: 'PLAIN', rows: 1, columns: 1, part: 0, ...pile.place } }));
        if (!all.length) return null;
        // Those to choose from in place of all else, as the app has them
        const choices = all.filter(({ place }) => place.shade === 'CHOICE');
        const upright = choices.length ? choices : act.isExample ? all : swungTo(view.board, all);

        // A long narrow one lies on its side where there is more room for it
        const isTurned = upright[0].place.shade === 'PIT' && isWide.matches;
        const across = Math.max(...upright.map(({ place }) => place.column + place.columns));
        const turn = ({ row, column, rows: tall, columns: wide, ...place }) => ({ ...place, row: across - column - wide, column: row, rows: wide, columns: tall });
        // What is part of the board, then what lies flat on it and then what is solid, of each the farthest first, for what stands nearer to be in front of it. What is turned lies over those, and like the panels of a show is as its game lists it
        const cells = upright.map((pile) => (isTurned ? { ...pile, place: turn(pile.place) } : pile)).sort((a, b) => Boolean(a.place.turn) - Boolean(b.place.turn) || (a.place.turn || view.board === 'STUDIO' ? 0 : Boolean(lookOf(b).isBuiltIn) - Boolean(lookOf(a).isBuiltIn) || a.pieces.some(isSolid) - b.pieces.some(isSolid) || a.place.row - b.place.row));

        const print = PRINTED[view.board];
        const isChoosing = Boolean(print) && choices.length > 0;
        const printed = !isChoosing && print;
        const rows = printed ? printed.rows : Math.max(...cells.map(({ place }) => place.row + place.rows));
        const columns = printed ? printed.columns : Math.max(...cells.map(({ place }) => place.column + place.columns));
        // Of a card to choose, with a little room around it
        const tallest = isChoosing && 1.04 * Math.max(...cells.map((pile) => lookOf(pile).cell ?? lookOf(pile).aspect ?? 1));
        const isLong = cells.some(({ layout, place }) => layout === 'COLUMN' && place.rows === 1);
        const slant = cells.some(({ place }) => place.shade === 'SHEET') ? slanted(columns, rows) : null;

        const outlineOf = ({ id, place, spot = id.name }, turned = 0) => (printed && place.shade === 'OUTLINED' ? cornersOf(view.board, spot, turned) : undefined);
        const isOutlined = cells.some((pile) => outlineOf(pile));
        const isLit = (pile) => !lookOf(pile).isInSquare && outlineOf(pile) && /^whole can/.test(touch(pile)[0]);
        /** Whether something long lies across it and others, as an escalator does, and could hide it, as the app's Board.kt has it. What is in a space of its own only stands before the one behind. */
        const isCovered = (pile) => cells.some(({ pieces, place }) => {
            const token = pieces.at(-1);
            if (token?.type !== 'token' || place.shade === 'OUTLINED' || place.columns < pile.place.columns * 2) return false;
            const [x, y] = [['column', 'columns'], ['row', 'rows']].map(([from, many]) => pile.place[from] + pile.place[many] / 2 - place[from] - place[many] / 2);
            const angle = -(token.turn ?? 0) * Math.PI / 180;

            return Math.abs(x * Math.cos(angle) - y * Math.sin(angle)) < place.columns / 2 && Math.abs(x * Math.sin(angle) + y * Math.cos(angle)) < place.columns * .15;
        });
        /** Whether it is a square that the last move went from or to, which tints what is printed there. */
        const isMoved = (pile) => Boolean(lookOf(pile).isInSquare && pile.glow?.[0] === 'MOVED' && outlineOf(pile));

        /** How much larger it is for this part of it to fill the place of all of it, and how far past each edge of that the rest is. */
        const cut = ({ row, column, rows: tall, columns: wide }) => ({ near: columns / wide, past: [row, columns - column - wide, rows - row - tall, column].map((cells) => `calc(var(--card) * ${-cells})`).join(' ') });

        const partAt = (across, down) => cells.find(({ place: { row, column, rows: tall, columns: wide } }) => across >= column && across < column + wide && down >= row && down < row + tall)?.place.part;

        function cell(pile) {
            const { row, column, shade, rows: tall, columns: wide, part } = pile.place;
            const say = offer.inPlace.get(keyOf(pile.id));
            if (say) return litKey(say, `${areaOf(pile.place, columns, rows)}; --wide: ${wide}; `, say.word !== say.token.name && h('b', {}, named(say.word)));

            if (pile.pieces[0]?.type === 'slideBoard') return h('div', { class: 'cell bare', style: areaOf(pile.place, columns, rows), 'data-at': keyOf(pile.id) }, slideBoard(pile, offer.presses, showing.timer, act));

            const long = tall * (tallest || (sort === 'laid' ? shape : 1));
            if (pile.layout === 'ROW') return h('div', { class: 'cell lined', style: `grid-area: ${row + 1} / 1 / auto / -1` }, spot(pile));

            const isDotted = shade === 'FELT' && [2, columns - 2].includes(column) && [2, rows - 2].includes(row);
            const lines = `${column && partAt(column - 1, row) !== part ? 'line-left' : ''} ${row && partAt(column, row - 1) !== part ? 'line-top' : ''}`;
            const last = pile.pieces.length - 1;
            const moves = pile.pieces.findLastIndex((_, position) => offer.canPlay(keyOf(pile.id), position));
            const top = moves < 0 ? last : moves;
            const [looks = '', onclick] = touch(pile, top);
            const isColored = Boolean(pile.place.dye);
            const isAdded = shade === 'ADDED';
            const isGrid = shade === 'GRID';
            const isBare = ['BARE', 'OUTLINED', 'SPACE', 'CHOICE'].includes(shade) || isAdded || isGrid || isColored;
            const corners = outlineOf(pile, view.turned);
            const look = lookOf(pile);
            const spoken = (piece) => (piece ? look.spoken(piece) : 'face down');
            const isWhole = looks.startsWith('whole');
            const [upright, across] = isBare ? [[wide, long], [long, wide]].map((sides) => inRows(pile, look, ...sides, shade === 'SPACE' || shade === 'CHOICE' && !print ? Infinity : print ? print.columns / print.abreast : 2)) : [];
            const laps = isBare && lapped(pile, look, wide, long);
            // The stylesheet draws any two .03 closer, for a full row not to wrap, which cards on each other never do
            const breadth = laps ? laps + .03 : breadthOf(pile.pieces[0]);
            const isAcross = look.isThick && pile.layout === 'STACK' && across > upright;
            // Until a second tap puts it there
            const aimed = !pile.pieces.length && pile.glow?.[0] && pile.turned?.[0];
            const preview = aimed || isWhole && pile.turned?.[offer.pick?.positions[0]];
            const isUpright = shade === 'HOLES';
            const isMarquee = shade === 'MARQUEE';
            const isSmall = isBare && shade !== 'SPACE' && !isColored && !look.isCard && wide * tall === 1;
            // A card is seen under the one that is on its way to it
            const shown = [...pile.pieces.keys()].slice(pile.layout === 'STACK' && (look.isCard || pile.counters) ? (sort === 'laid' ? -2 : -1) : 0);
            const isHeap = pile.layout === 'HEAP';
            // Each card of a fan is clicked by itself, unless all of it is where another goes, as is each piece of a supply, and each card spread out, as the app's PilePiece picks it
            const isFan = pile.layout === 'FAN' && !isWhole;
            const isSupply = pile.layout === 'SUPPLY';
            const isApart = isFan || isSupply || (pile.layout === 'SPREAD' && look.isCard && !isWhole);
            const isBet = isToBetOn(pile);
            const carried = isFan && offer.pick?.from === keyOf(pile.id) ? Math.min(...offer.pick.positions) : Infinity;
            const isPlace = sort === 'laid' && look.isCard && pile.label && !pile.pieces.length;

            function drawn(position) {
                const [own = '', click] = isApart ? touch(pile, position) : position === top && !isWhole ? [looks] : [];

                return drawPiece(pile, position, `${own === 'dim' && !isSupply ? '' : own} ${position >= carried ? 'carried' : ''}`, click);
            }

            const glow = (position) => pile.glow?.[position]?.toLowerCase() ?? '';
            const marked = `cell ${isGrid ? 'grid' : ''} ${pile.place.turn ? 'strewn' : ''} ${pile.layout.toLowerCase()} ${isAcross ? 'across' : ''} ${look.isMeshed && !isSupply ? 'meshed' : ''} ${slant ? '' : isBare ? 'bare' : shade.toLowerCase()} ${isUpright || isMoved(pile) ? '' : glow(0)} ${row + tall <= rows / 2 ? '' : 'near-edge'} ${lines} ${look.isRound && wide === tall && !isSmall ? 'round' : ''} ${isSmall ? (look.isRacked ? 'loose' : 'small') : ''} ${isColored ? `printed-${pile.place.dye}` : ''} ${isWhole ? looks : ''} ${aimed ? 'aimed' : ''} ${wide > tall ? 'along' : ''} ${isBet ? 'to-bet-on' : ''} ${pile.layout === 'FAN' && row + tall === rows && tall > wide ? 'to-end' : ''} ${printed && (isBet || look.isCard) ? 'framed' : ''} ${offer.spots.some((touch) => keyOf(touch.pile) === keyOf(pile.id)) || hasFinger(keyOf(pile.id)) ? 'kept' : ''}`;
            // Each as so many of its widths and heights from it, for the page to glide its piece along
            const via = pile.via?.map(({ column: across, row: down, columns = 1, rows = 1 }) => [(across + columns / 2 - column - wide / 2) / wide, (down + rows / 2 - row - tall / 2) / tall]);
            const held = isBet ? spokenBets(pile) : !pile.pieces.length ? 'empty' : isHeap ? `${last + 1}` : ['SPREAD', 'SUPPLY', 'FAN'].includes(pile.layout) ? listed(pile.pieces.map(spoken)) : `${last ? `${last + 1} ` : ''}${spoken(pile.pieces[last])}`.toLowerCase();
            const whose = pile.id.seat === undefined ? '' : pile.id.seat === place.seat ? 'your ' : `${seats[pile.id.seat].name}'s `;
            const lies = `--column: ${column}; --wide: ${wide}; ${isBare ? `--each: ${isAcross ? across : upright}; --breadth: ${breadth}; ` : ''}${slant ? style(slant.lies(pile.place, pile.pieces)) : areaOf(pile.place, columns, rows)}; --turn: ${pile.place.turn ?? 0}deg`;
            // Its part of a picture as large as the board
            const own = isAdded ? `; background: url(${print.picture.replace('.', 'added.')}) ${column / (columns - wide) * 100}% ${row / (rows - tall) * 100}% / ${columns / wide * 100}% ${rows / tall * 100}%` : '';
            // Clear of the frame around the middle
            const clear = isMarquee ? `; padding: ${[row === 1, column + wide === columns - 1, row + tall === rows - 1, column === 1].map((isAtEdge) => `calc(var(--card) * ${isAtEdge ? .27 : 0})`).join(' ')}` : '';

            return h(onclick && !isApart ? 'button' : 'div', { class: marked, style: lies + own + clear, ...(onclick && !isApart ? { onclick } : opening(pile)), 'aria-label': [whose + pile.label, held].filter(Boolean).join(', '), 'data-at': keyOf(pile.id), 'data-via': via?.length ? JSON.stringify(via) : undefined, 'data-sources': cameBy(pile), 'data-swings': pile.swings && JSON.stringify(pile.swings), ...won(pile) },
                isDotted && h('i', { class: 'dot' }),
                isBet && drawBets(pile, wide, long, columns / print.chipsAbreast),
                isColored && h('em', { style: `--letters: ${pile.label.length}` }, pile.label),
                PRINT[shade] && h('span', { class: 'print' }, h('b', {}, PRINT[shade]), shade !== 'STAR' && h('i', {}, `${shade.replace('_', ' ')} SCORE`)),
                isMarquee && !shown.length && h('b', { style: `--letters: ${pile.label.length}` }, pile.label),
                isPlace && h('div', { class: `slot ${look.pile}` }, emptyPlace()),
                alongRow(shown, pile.gaps).map((position) => h('div', { class: `slot ${isUpright || look.isCard ? glow(position) : ''}`, style: isHeap ? style(strewn(position, pile.place)) : `--at: ${slant ? levels(pile.pieces.slice(0, position)) : position}` }, position !== undefined && drawn(position), pile.counts && h(...(look.isCard || look.isMeshed ? ['span', { class: 'counters' }] : ['b', {}]), `${pile.counts[position]}`), marks(pile, position))),
                pile.tally && (isPlace || ['scan', 'die'].includes(pile.pieces[last]?.type)) && h('b', { class: `tally ${pile.pieces[last]?.type === 'die' ? 'beside' : ''}` }, pile.tally),
                preview && h('div', { class: 'slot preview' }, drawPiece({ ...pile, pieces: [preview] }, 0, 'whole')),
                keyOf(pile.id) === triedOn && h('div', { class: 'slot' }, drawTried(offer.tried)),
                isHeap && shown.length > 1 && h('b', {}, `${shown.length}`),
                corners && space(view.board, corners, column, row));
        }

        const sort = printed ? `printed ${view.board.toLowerCase()} ${print.isFramed ? '' : 'unframed'} ${print.isSteady ? 'steady' : ''} ${columns > rows ? 'wide' : ''} ${print.fold ? 'cabinet' : ''}` : slant ? 'slanted' : PICTURED[cells[0].place.shade] ?? (isLong ? 'long' : cells.some(({ place }) => place.dye) ? 'cardboard' : cells.every(({ place }) => ['BARE', 'SPACE', 'CHOICE'].includes(place.shade)) ? 'laid' : cells.some(({ kind }) => kind === 'FLAP') ? 'box' : cells.some(({ place }) => place.shade.endsWith('_TRAY')) ? 'tray' : cells.some(({ place }) => place.shade === 'PRINTED') ? 'poster' : 'squares');

        /** What of a pile stands over the pieces of the board, those on their way among them. */
        const overhead = (pile) => h('div', { class: 'overhead', style: areaOf(pile.place, columns, rows) }, lookOf(pile).over(pile));

        // In the room of the board that they take the place of, for all to stay where it is
        if (isChoosing) return h('div', { class: 'board around', style: style(print), ...purse() }, h('div', { class: 'choices', style: style({ columns, rows, tall: tallest }) }, cells.map(cell)));

        // Of a cell, which what lies wide in it does not change
        const shape = Math.max(...cells.map((pile) => lookOf(pile).cell ?? lookOf(pile).aspect ?? 1));
        const isDealt = cells.every(({ place, kind = 'CARD' }) => place.shade === 'BARE' && place.columns * place.rows === 1 && kind === 'CARD');
        const part = !looked && view.closely;
        // Laid a section at a time, with no print for them to lie on, it has all the room there is, and its player moves it about
        const isMap = !act.isExample && !print && cells.some(({ kind }) => kind === 'SECTION');

        if (printed?.fold && isWide.matches && !act.isExample) return folded(printed, sort, cells, cell);

        const whole = h('div', { class: `board ${sort} across-${columns} ${isTurned ? 'turned' : ''} ${isOutlined ? 'outlined' : ''} ${isOutlined && lookOf(cells[0]).isInSquare ? 'squared' : ''} ${isDealt ? 'dealt' : ''}`, style: style({ columns, rows, above: rows - 1, turned: view.turned ?? 0, ...(sort === 'laid' && { tall: shape, longest: shape }), ...slant?.size, ...(printed && { picture: `url(${print.picture})`, ...(print.seam ? { print: 'none' } : print.bare && { lies: `0 ${print.lower / print.bare * 100}% / 100% ${100 - print.bare / rows * 100}% no-repeat` }) }), ...(isMap ? { ...lookAt(part, looked), narrowest: Math.min(...cells.map(({ place }) => place.columns)) } : part && cut(part)) }), ...purse() }, slant?.sheet(cells), printed?.seam && halves(print), isOutlined && litPrint(view.board, view.turned ?? 0, ...[isLit, isMoved].map((which) => cells.filter(which).map((pile) => outlineOf(pile)))), cells.map(cell), isOutlined && litOver(view.board, cells.filter((pile) => isLit(pile) && isCovered(pile)).map((pile) => outlineOf(pile, view.turned))), cells.filter((pile) => lookOf(pile).over).map(overhead));

        return isOutlined || view.closely || isMap
            ? h('div', { class: `part ${part ? 'cut' : ''} ${isMap ? 'map' : ''}` }, whole, (view.closely || looked?.near > 1) && nearness(looked?.near === 1, view.closely && looked?.near > 1, () => act.see(looked ? undefined : WHOLE)))
            : whole;
    }

    /** A pile with those around it, if any. */
    function wheel(pile) {
        const around = view.piles.filter((other) => placeOf(other) === 'around' && keyOf(other.place.pile) === keyOf(pile.id));
        if (!around.length) return spot(pile);
        if (around.some(({ layout }) => layout === 'CHAIN')) return chains(pile, around);

        const { lies, room } = laid(around);

        return h('div', { class: 'wheel', style: style(room) }, [pile, ...around].map((each, at) => h('div', { style: style(lies[at]) }, spot(each))));
    }

    const group = (piles, looks = '') => piles.length > 0 && h('div', { class: `group ${looks}`, style: style({ across: Math.max(...piles.map(({ pieces, gaps = [] }) => pieces.length + gaps.length)) }) }, piles.map(wheel));

    /** What one player has, over their name unless that is said there already. */
    const owned = (drawn, name) => h('div', { class: 'owned' }, drawn, name && h('small', {}, name));

    /** What everyone plays to, under what only lies there. Enough to make a row lie in rows, each beside the last with the room for it. */
    function playedTo(piles, beside) {
        if (!beside.length || piles.length < ROW_OF_PILES) return [inMiddle(beside), group(piles, 'middle')];
        const rows = Array.from({ length: Math.ceil(piles.length / ROW_OF_PILES) }, (_, row) => piles.slice(row * ROW_OF_PILES, (row + 1) * ROW_OF_PILES));

        return h('div', { class: 'group middle' }, h('div', { class: 'beside' }, inMiddle(beside)), rows.map((row) => group(row)));
    }

    /** Everyone's piles, and those of one owner together, over one name. */
    function inMiddle(piles) {
        const whose = (pile) => pile.place?.seat;
        const ownedBy = (seat) => {
            const theirs = piles.filter((pile) => whose(pile) === seat);

            return owned(group(theirs), !theirs.some(isNamed) && place.players[seat]);
        };

        return piles.length > 0 && h('div', { class: 'group' }, piles.map((pile, at) =>
            (whose(pile) === undefined ? wheel(pile) : piles.findIndex((other) => whose(other) === whose(pile)) === at && ownedBy(whose(pile)))));
    }

    /** Marks where the cash of a seat is, or with none the bank's, as the app's `purse`. */
    const purse = (seat) => ({ 'data-purse-of': seat ?? 'bank', ...(view.cash && { 'data-cash': seat === undefined ? -view.cash.reduce((sum, each) => sum + each, 0) : view.cash[seat] }), ...(view.inPennies && { 'data-pennies': '' }) });

    /** Marks where a bet has won. */
    const won = ({ id, paid }) => paid && { 'data-won-at': keyOf(id) };

    const wordsOf = ({ label, value }) => (value ? `${label} ${value}` : label);

    /** What the table keeps that no pile shows: for a seat, or with none for everyone, either what all may see or what is `secret`. */
    function factsOf(seat, secret = false) {
        const facts = (view.facts ?? []).filter(({ seats: whose = [], isSecret = false }) => (seat === undefined ? !whose.length && isSecret === secret : whose.includes(seat)));

        // No line is broken within one but where it is too long for a line, as in the app
        return named(facts.map(wordsOf).map((words) => (words.length > LONGEST_UNBROKEN ? words : words.replaceAll(' ', UNBROKEN))).join(`${UNBROKEN}· `));
    }

    const secrets = factsOf(undefined, true);

    function seatName({ seat, name, toAct, away }, words = name) {
        const facts = factsOf(seat);

        const partner = view.partners?.includes(seat);

        const point = offer.points.get(seat);

        const isSecret = view.facts?.some((fact) => fact.isSecret && fact.seats?.includes(seat));

        return h(point ? 'button' : 'div', { class: `name ${toAct ? 'to-act' : ''} ${away ? 'away' : ''} ${partner ? 'partner' : ''}`, onclick: point && (() => act.play(point)), ...purse(seat) },
            h('span', { 'aria-live': words !== name && 'polite' }, words), away && h('small', {}, 'Offline'), partner && h('small', {}, 'Partner'), facts && h('small', { class: `facts ${isSecret ? 'secret' : ''}` }, facts));
    }

    const away = seats.filter((seat) => seat.toAct && seat.away).map((seat) => seat.name);
    const offlineOf = (names) => names.length > 0 && `${listed(names)} ${names.length > 1 ? 'are' : 'is'} offline`;
    const offline = offlineOf(away);

    function hint() {
        const slow = seats.filter((seat) => seat.toAct && !seat.away);
        const names = slow.length > MOST_NAMED ? `${slow.length} players` : listed(slow.map(({ name }) => name));
        const words = [offline, slow.length && `${slow.every(({ nudger }) => nudger != null) ? 'Nudged' : 'Waiting on'} ${names}`].filter(Boolean).join('. ');
        const canNudge = !showing.hold && !showing.isReplay && slow.some(({ nudger }) => nudger === null);
        const waiting = canNudge ? h('button', { title: 'Nudge', onclick: act.nudge }, words) : words;

        const touchesPiles = offer.touchesPiles && !offer.pick;

        if (returning) return 'Reconnecting…';
        if (watching) return '';
        if (secrets) return secrets;
        if (near.toAct && isHidden && !showing.moves.length) return 'Peek to choose';
        if (offer.turn || offer.tried) return 'Click it again to turn it';
        // Which brings back what else there is to do, as what it asks for says
        if (offer.withheld.length) return 'Click its place to put it back';
        // Unless a heading already says it, where that is done
        if (near.toAct && view.ask) return view.piles.some(({ heading }) => heading === view.ask) ? '' : named(view.ask);
        if (offer.tilt) return 'Press and hold to tilt the board';
        if (offer.ready.size > 1 || [...offer.ready].some(([key, { word }]) => isCell(key) && !word)) return 'Click where it goes';
        if (offer.score) return '';
        if (near.toAct && offer.scores.size) return offer.keeps ? 'Click dice to keep, or a line to score on' : 'Click a line to score on';
        if (offer.points.size && !offer.sources.size) return 'Click a player';
        // What it can do meanwhile is not what the game waits for
        if (!near.toAct && showing.moves.length && showing.moves.every(({ type }) => ['pointat', 'say', 'write'].includes(type))) return waiting;
        if (offer.sources.size && !offer.onlyTurn) {
            const { isCard, pick } = lookOf(view.piles.find(({ id }) => offer.sources.has(keyOf(id))));

            return offer.ready.size || offer.staysPicked ? '' : touchesPiles && isCard ? 'Pick cards or click a pile' : pick;
        }
        const turn = LOOKS[view.piles.find(({ id }) => offer.touches.has(keyOf(id)))?.kind]?.turn;
        if (near.toAct && offer.turns.length && turn) return turn;
        if (near.toAct && offer.turns.length) return offer.turns.every(Boolean) ? `Click ${listed(offer.turns, 'disjunction')}` : 'Click a pile';
        const choice = view.piles.find((pile) => isCell(keyOf(pile.id)) && offer.touches.get(keyOf(pile.id))?.type === 'take');
        if (near.toAct && choice) return lookOf(choice).pick;
        // With nothing it can do yet, as while its own shot rolls, the app says nothing either
        if (near.toAct) return showing.moves.length ? (touchesPiles ? 'Click a pile' : isOnBar ? '' : 'Your turn') : '';
        return waiting;
    }

    /** A choice of one of the bids there are, by its count and by its face. */
    function bidder() {
        const { bid } = offer.bid;

        function step(sign, words, higher) {
            const next = offer.nextBid(higher);

            return h('button', { 'aria-label': words, onclick: () => act.choose(next), ...(!next && { disabled: '' }) }, sign);
        }

        function kind(each) {
            const { face, suit } = each;
            const pressed = `${bidOn(each) === bidOn(bid)}`;
            const looks = pressed === 'true' ? 'chosen' : '';
            const onclick = () => act.choose(offer.nearest(bid.count, each));

            return face ? drawDie(face, looks, { onclick, pressed })
                : h('button', { class: `trump ${suit} ${looks}`, onclick, 'aria-pressed': pressed, 'aria-label': suit?.toLowerCase() ?? 'no trump' }, SUITS[suit] ?? 'NT');
        }

        return h('div', { class: 'bidder' },
            step('−', 'Fewer', false), h('strong', { 'aria-live': 'polite' }, spaced(bid.count)), step('+', 'More', true),
            offer.bidKinds.length > 1 && offer.bidKinds.map(kind),
        );
    }

    /**
     * What every seat has scored, with what each line would be worth to this one penciled in, or what it knows, with what it has `marked` itself where it knows nothing.
     * The columns of more than it is made for scroll beside the names of the lines, to whoever is `lookedAt`.
     */
    function scoreSheet(sheet, marked = null) {
        const columns = [near, ...far];

        function line({ label, marks, sum }) {
            const score = offer.scores.get(label);
            const chosen = score && score === offer.score;
            const noted = (seat, name) => h('td', {}, h('button', { class: 'penciled', 'aria-label': `${label}, ${name} ${marked[`${label}:${seat}`] ?? ''}`.trim(), onclick: () => act.mark(label, seat) }, marked[`${label}:${seat}`]));
            const cells = columns.map(({ seat, name }) => (score && seat === near.seat ? h('td', { class: 'penciled' }, `${score.points}`) : marked && !sum && !marks[seat] ? noted(seat, name) : h('td', { class: /[♦♥]/.test(marks[seat]) ? 'red' : '' }, plain(marks[seat]))));

            return h('tr', { class: `${sum ? 'sum' : ''} ${chosen ? 'chosen' : score ? 'can' : ''}`, onclick: score && (() => act.choose(chosen ? null : score)) },
                // A click on it is one on its line
                h('th', {}, score ? h('button', { 'aria-pressed': `${Boolean(chosen)}` }, label) : label), cells);
        }

        const whole = h('table', { class: 'scores', style: `--lines: ${sheet.lines.length + 1}` },
            h('tr', {}, h('th', {}), columns.map(({ name, toAct, away }) => h('td', { class: `${toAct ? 'to-act' : ''} ${away ? 'penciled' : ''}` }, name))),
            sheet.lines.map(line),
        );

        return columns.length > MOST_COLUMNS ? h('div', { class: 'columns', style: style({ columns: columns.length }), 'data-to': placeIn(columns) }, whole) : whole;
    }

    const field = view.hasKeyboard && fieldFor(offer);

    /** The table's own keys, where nothing is typed on the device's, as the app's `ControlRow` has it. */
    function typedIn() {
        if (!view.hasKeyboard) return wholes.some(({ kind }) => kind === 'LETTER_DIE') && typedLine(offer.typed);

        return !field && !(offer.fill && typesOnDevice()) && keyboard(offer, view.signs ?? '', act);
    }

    function buttons() {
        const lesser = view.silence || (offer.sources.size && !offer.counted.length) || offer.bid || offer.write || offer.lay.size || view.hasKeyboard ? '' : 'main';
        const pressed = (words, onclick, looks, isSaid, marks) => (looming ? wordButton(words, onclick, isSaid) : h('button', { class: looks, onclick, ...marks }, words));
        const button = (words, move, looks = 'main', marks = {}) => pressed(words, () => act.play(move), looks, move.type === 'say', marks);
        const called = (id) => pileAt(id)?.label.toLowerCase() ?? '';

        function playing({ from, to, word, isSpelled, positions }) {
            if (word) return `${named(word)}${isSpelled ? ` ${positions.map((at) => pileAt(from).pieces[at]?.name).join('')}` : ''}`;
            if (placeOf(pileAt(to)) === 'middle') return 'Play';
            if (to.seat === near.seat && from.seat === near.seat) return `Lay ${called(to)}`;

            const where = to.seat === undefined || to.seat === near.seat ? isNamed(pileAt(to)) && called(to) : place.players[to.seat];
            return where ? `Play to ${where}` : 'Play';
        }

        const beside = [
            isAside && pressed('Show the result', () => act.setAside(false)),
            // Ahead of the rest, which stay where they are as these come and go
            chat.confiding && talkButton(chat.confiding, act),
            offer.turn && button(named(offer.turn.word), offer.turn),
            offer.pressed.map((take) => button(named(take.word) ?? `${take.to.seat === undefined ? 'Move' : 'Take'} ${called(take.from)}`, take, lesser)),
            // Which fit.js may lay out in pages
            offer.wanted.map((point) => button(named(point.word), point)),
            // The one that says itself once the time is up drains as that runs
            offer.says.map((say) => (say.token ? litKey(say) : button(named(say.word), say, say.color ? `dyed ${say.color}` : say.word === view.silence ? `main ${showing.timer ? 'draining' : ''}` : lesser, { 'data-say': '', 'data-at': keyOf(buttonOf(say.word)), ...(say.word === view.silence && showing.timer && timed(showing.timer)) }))),
            offer.bid && button(named(offer.bid.word), offer.bid),
            offer.write && h('button', { class: 'main', disabled: !offer.written, onclick: () => act.play(offer.written) }, `${named(offer.write.word)}${offer.write.at ? ` ${lineOf(offer.typed)}` : ''}`),
            // Which say all along how many pieces they take
            offer.counted.map(([play, made]) => pressed(playing(play), () => act.play(made), 'main', false, { disabled: !made })),
            offer.alone && button(playing(offer.alone), offer.alone),
            offer.held && [pressed('Turn', () => act.choose(offer.holding(turned)), ''), pressed('Flip', () => act.choose(offer.holding(flipped)), ''), pressed('Place', () => act.play(offer.held), 'main', false, { disabled: !offer.canLay })],
            offer.rolling && button('Roll', offer.rolling, offer.score ? '' : 'main'),
            offer.score && button(`Score ${offer.score.points}`, offer.score),
            offer.onlyTurn && button(named(offer.onlyTurn.word) ?? (pileAt(offer.onlyTurn.to).layout === 'SPREAD' ? 'Draw a card' : 'Turn a card'), offer.onlyTurn),
        ].flat().filter(Boolean);

        // Farthest from the buttons pressed most, whose room it leaves as they go, for no click meant for one of them to land on it
        return offer.resign ? [button(named(offer.resign.word), offer.resign, ''), ...lastBeside(beside, showing.match)] : beside;
    }

    /** The buttons, with the words to say first, in pages, where fit.js found that they need them. */
    function controls() {
        const all = buttons();
        const said = all.filter((button) => button.hasAttribute('data-say'));
        const paging = wordPages(said.map((button) => button.textContent));
        if (!paging) return all;

        const pages = h('div', { class: 'pages', style: style({ high: `${paging.high}px` }) }, paging.pages.map((page) => h('div', { class: 'page' }, page.map((at) => said[at]))));
        const dots = h('div', { class: 'dots', onclick: turnPage }, paging.pages.map((_, at) => h('i', { class: at === paging.at ? 'at' : '' })));

        return [pages, dots, ...all.filter((button) => !said.includes(button))];
    }

    const said = view.notice && spoken(place.players, view.notice);
    // Not while a slap that lands low could open it, where a button is clear of it
    const isRaced = showing.moves.some(({ type, at }, index) => showing.promptedSince?.[index] != null && (type !== 'say' || at?.length));
    const looksBack = !isRaced && told.some((notice) => JSON.stringify(notice) !== JSON.stringify(view.notice));

    /** What seats that share a place came to, as the app's `scoreOf`. */
    function scoreOf(seats) {
        const last = view.sheet?.lines.at(-1);
        const total = last?.sum ? last.marks.map((value, seat) => ({ label: last.label, value, seats: [seat] })) : [];
        const kept = [...(view.scores ?? []).map(({ side, points }) => ({ label: 'Score', value: `${points}`, seats: side })), ...(view.facts ?? []).filter(({ isSecret }) => !isSecret), ...total];
        const amounts = seats.filter((seat) => !view.partners?.includes(seat)).map((seat) => kept.find(({ label, value, seats: whose }) => whose?.includes(seat) && /^[−-]?\$?\d/.test(value || label)));
        const [score, ...others] = new Set(amounts.map((fact) => fact && wordsOf(fact).replace(/ \([+−-]?[\d,]+\)$/, '')));

        return score && !others.length && h('small', {}, score);
    }

    const covered = isCovered(showing, returning || isLeaving);

    /**
     * Who a game that holds is waiting for, or the seconds until it goes on, over a table that is still touched around it unless it is covered. As in the app,
     * a seat's own lost line comes before a hold it knows of only as it was then, and is said here only where the table, which says it too, is covered.
     */
    function held() {
        const { awaiting = [], goesOn } = showing.hold ?? {};
        const said = returning ? covered && h('h1', {}, 'Reconnecting…') : goesOn ? [h('p', {}, 'Going on in'), h('p', { class: 'countdown', ...timed(goesOn) })] : awaiting.length && [h('h1', {}, offlineOf(awaiting.map((seat) => place.players[seat]))), h('p', {}, 'The game goes on once they’re back.')];

        return said && h('div', { class: 'over ending holding' }, h('section', { class: 'sheet', role: 'status' }, said));
    }

    function result() {
        return h('div', { class: `over ending ${isAside === undefined ? 'late' : ''}` }, h('section', { class: 'sheet' },
            h('h1', {}, 'Game over'),
            said && h('h2', {}, said),
            (showing.places.length > 1 || !said && place.players.length > 1) && h('ol', { class: 'places' }, showing.places.map((seats, index) =>
                h('li', { class: seats.includes(place.seat) ? 'you' : '' }, h('span', {}, (showing.tied?.includes(index) ? 'Tied for ' : '') + nth(index)), h('span', {}, listed(seats.map((seat) => place.players[seat])), scoreOf(seats),
                    showing.tiebreaks?.[index] && h('small', {}, `Tiebreaker: ${named(showing.tiebreaks[index])}`))))),
            nightScores(place),
            watching && h('p', {}, watching),
            h('footer', {},
                h('p', { class: 'status' }, returning ? 'Reconnecting…' : `Waiting for ${place.host} to start`),
                h('div', { class: 'doors' },
                    showing.results && h('button', { onclick: () => act.read('stats') }, 'Stats'),
                    h('button', { onclick: () => act.setAside(true) }, 'See the table'),
                    chatButton(chat, act),
                    h('button', { onclick: act.leave }, 'Leave'),
                ),
            ),
        ));
    }

    // How a pile that is drawn as one thing is
    const whole = { PEG: (pile) => pegBoard(pile, touch(pile)[1]), PAPER: (pile) => paper(pile, (position) => touch(pile, position)), PAD: (pile) => pile === sheets[0] && pads(sheets, showing, act), WORD_CARD: ({ pieces: [top] }) => wordCard(top, view.deck), STRIP: (pile) => pile === papers[0] && strips(papers, touch, offer.likes, act.play), LETTER_DIE: (pile) => letterTray(pile, offer.typed, showing.timer, act), POND: (pile) => pond(pile, near.seat, touch(pile)[1]), TUBE: (pile) => tubeBoard(pile, near.seat, (position) => touch(pile, position), offer.played && (() => act.play(offer.played))), SPRING_TRAY: (pile) => springTray(pile, (position) => touch(pile, position)), DESK: (pile) => deskBoard(pile, near.seat, offer.flick && ((aside, ahead) => act.play({ ...offer.flick, aside, ahead }))), YARD: (pile) => yard(pile, place.players, place.seat, offer.press, act), LENSES: (pile) => lenses(pile, place.seat, offer.presses, act), RING: (pile) => ringBoard(pile, near.seat, offer.shoot, act.play), ALLEY: (pile) => alleyBoard(pile, offer.shoot, act.play), LANE: (pile) => laneBoard(pile, offer.shoot, act.play), POOL_TABLE: (pile) => poolBoard(pile, offer.hold, act.play), POCKET_BOARD: (pile) => pocketedBoard(pile, near.seat, offer.hold, act.play, place.players), ICE_TRAY: (pile) => iceTray(pile, offer.strikes, act), MAT: (pile) => pile === mats[0] && matBoard(mats, place.players, place.seat, showing, offer.spots, act), MONKEYS: (pile) => monkeysBoard(pile, offer.hold, act.play, act.hear), FINGER_SPOTS: (pile) => fingerSpots(pile, place.seat, place.players, showing, offer.spots, act), TISSUE_HOOP: (pile) => tissueHoop(pile, place.seat, place.players, offer.hold, act), FILINGS: (pile) => filingsBoard(pile, { place, showing }, act), BLOCK_TOWER: (pile) => blockTowerBoard(pile, offer.hold, act), CONTRAPTION: (pile) => contraptionBoard(pile, offer.hold, act, showing.match), HOOPS: (pile) => hoopsBoard(pile, near.seat, offer.pull, act, showing.match), TILING: (pile) => tilingBoard(pile, place.seat, offer, act), QUILTING: (pile) => quiltingBoard(pile, place.seat, offer, act), FORM: (pile) => formSheet(pile, draft, showing.timer, offer.fill && act), MAZE: (pile) => pile === mazes[0] && mazeBoards(mazes, place.players, place.seat, offer.tilt && ((aside, ahead) => act.play({ ...offer.tilt, ...(aside && { aside }), ...(ahead && { ahead }) }))) };
    const wholes = view.piles.filter(({ kind, layout, place }) => kind in whole && layout !== 'ASIDE' && place?.type !== 'cell');
    const [sheets, papers] = ['PAD', 'STRIP'].map((which) => wholes.filter(({ kind }) => kind === which));
    const turns = [near, ...far].map(({ seat }) => seat);
    // Those of a kind of which every seat may have one: one that is everyone's first, and then in turn from this seat's, as the names over them are
    const ofEach = (which) => wholes.filter(({ kind }) => kind === which).sort((one, other) => turns.indexOf(one.id.seat) - turns.indexOf(other.id.seat));
    const [mazes, mats] = [ofEach('MAZE'), ofEach('MAT')];
    const shared = pilesOf(undefined, ['seat', 'middle', 'owned']);
    const across = ({ layout, pieces }) => (layout === 'STACK' ? 1 : layout === 'HEAP' ? HEAP : 1 + CLOSE * Math.max(pieces.length - 1, 0));
    // What everyone plays to has a line of its own, under what only lies there
    const [amid, beside] = [true, false].map((isMiddle) => shared.filter((pile) => (placeOf(pile) === 'middle') === isMiddle));
    const length = Math.max(...[amid, beside].map((piles) => piles.reduce((sum, pile) => sum + across(pile), 0)));
    const sets = view.piles.filter(isSet);
    const played = group(pilesOf(near.seat, ['middle']), 'middle');
    const atSeat = group(pilesOf(near.seat, ['seat']));

    /** What each seat across the table plays, over its name, in these `rows` of them. */
    function inGrid(rows) {
        const places = ({ seat, name }) => {
            const piles = pilesOf(seat, ['middle']);
            const counts = piles.filter((pile) => isNamed(pile) && pile.pieces.length > 1).map(({ pieces }) => pieces.length);

            const open = piles.every(isVacant) && piles.find((pile) => !isForChips(pile));

            return owned(open ? h('div', { class: 'group' }, spot(open, true)) : group(piles), [name, ...counts].join(' '));
        };

        return h('section', { class: 'grid', style: style({ abreast: rows.at(-1).length, all: far.length }) }, rows.map((row) => h('div', {}, row.map(places))));
    }

    const scores = (ours) => (view.scores ?? []).filter(({ side }) => side.includes(near.seat) === ours).map((score) => scoreCards(score, ours ? 'Us' : 'Them'));
    const aside = view.piles.filter((pile) => pile.layout === 'ASIDE' && pile.pieces.length).map((pile) => `${pile.label}: ${pile.pieces.length}`);

    // What is drawn whole, or a hand laid down in the middle, takes the height of another row
    const isCrowded = wholes.length || (shared.length === 1 && placeOf(shared[0]) === 'owned');

    // Where reading it is part of the game, as in Mao, closing it is a move (main.js), which a key pressed on its button while it is open must not make, and it is not read while the line is down, when nothing is offered
    const pays = paysToRead(showing.moves);
    const readGuide = () => {
        if (read || (pays && returning)) return;
        act.read('guide');
    };
    // Where cards are read, what is said of the table is of what they do
    const isRead = [view, ...view.piles].some(({ deck }) => deck in BACKS);
    const replay = showing.hasLastMove !== undefined && h('button', { class: 'replays', 'aria-label': 'Replay the last move', title: 'Replay the last move', onclick: act.replay, disabled: returning || Boolean(showing.hold) || !showing.hasLastMove });
    const header = h('header', {}, h('strong', {}, place.game), h('span', { style: style({ letters: factsOf().length }) }, !isRead && factsOf()), chatButton(chat, act), view.notebook && h('button', { onclick: act.note }, 'Notebook'), replay, place.guide && h('button', { class: 'guides', 'aria-label': 'How to play', onclick: readGuide, disabled: pays && returning }, h('i', {}, 'How to play')), settingsButton(act), h('button', { onclick: act.leave }, 'Leave'));
    const over = [
        held(),
        showing.places && !isAside && !showing.isReplay && result(),
        showing.isReplay && h('div', { class: 'over replaying', onclick: act.replay }, h('button', { class: 'main', 'aria-label': 'End the replay' }, 'Replay ✕')),
        read === 'told' && overAll('What happened', h('div', { class: 'guide' }, told.map((notice) => h('p', {}, spoken(place.players, notice)))), act.read),
        read === 'stats' && showing.results && overAll(place.game, stats(showing.results, place.players), act.read),
        notes && view.notebook && h('div', { class: 'over' }, h('section', { class: 'sheet notebook' }, scoreSheet(view.notebook, notes), h('button', { class: 'main', onclick: act.note }, 'Close'))),
    ];

    const isInRow = scrolls(view, far);
    const grid = gridOf(view, far);
    // As the app's `Strip.hasOwnCards`
    const hasOwnCards = far.map(({ seat }) => pilesOf(seat, ['seat'])).some((piles) => piles.length > 1 && piles.some(({ on }) => on));
    const seatRows = Math.ceil(far.length / MOST_ABREAST);
    const farSeats = far.map((seat) => h('div', { class: `seat ${seat === up && !others.length ? 'up' : ''}` }, seatName(seat), group(pilesOf(seat.seat, ['seat'])), !grid.length && group(pilesOf(seat.seat, ['middle']), 'middle')));

    if (looming) return h('div', { class: `loom ${covered ? 'veiled' : ''}` }, rim, header, loom(looming, view.board, { drawn: board(), told: said, buttons: buttons(), hint: returning ? 'Reconnecting…' : offline || watching && 'Watching' }), over);

    const ways = act.isExample ? [] : waysToTurn(view.board);

    return h('div', { class: `table ${isCrowded ? 'crowded' : ''} ${view.board ? 'pictured' : ''} ${hasOwnCards ? 'own-cards' : ''} ${offer.isPending ? 'pending' : ''} ${covered ? 'veiled' : ''}`, 'data-match': showing.match, style: view.ticks && style({ ticks: `${view.ticks}ms` }) },
        rim, header,
        view.sheet ? scoreSheet(view.sheet) : lanes.length ? h('section', { class: 'lanes', style: `--tall: ${tallOf(lanes.map(partedOf))}` }, inLanes()) : !matOf(mats, place.seat) && h('section', { class: 'far', style: style({ seats: isInRow ? IN_VIEW : far.length, abreast: Math.ceil(far.length / seatRows) }) },
            isInRow ? h('div', { class: 'seat-row', 'data-to': placeIn(far) }, farSeats) : farSeats),
        grid.length > 0 && inGrid(grid),
        h('section', { class: `shared ${view.piles.length && view.piles.every(({ kind }) => kind === 'STRIP') ? 'all-strips' : ''}`, style: style({ length: Math.max(length, 1), strips: papers.reduce((sum, { pieces }) => sum + pieces.length, 0) }) }, board(), sets.length > 0 && h('div', { class: 'sets' }, sets.map((set) => h('div', { 'data-set': keyOf(set.id) }, spot(set)))), wholes.map((pile) => whole[pile.kind](pile)), playedTo(amid, beside), h('p', { class: `notice ${view.notice?.sound === 'CHEER' ? 'cheered' : ''}`, style: `--letters: ${said?.length}`, 'aria-live': 'polite' }, looksBack ? h('button', { title: 'What happened', onclick: () => act.read('told') }, said) : said, isRead && h('small', {}, factsOf())), h('small', {}, aside.join(' · '))),
        h('section', { class: 'near' },
            grid.length ? h('div', { class: 'pair' }, played, atSeat) : [view.scores?.length ? h('div', { class: 'scored' }, scores(true), played, scores(false)) : played, atSeat],
            field && typedField(field, act),
            h('div', { class: `controls ${isOnBar ? 'turn' : ''}` },
                seatName(near, isOnBar && !offer.points.has(near.seat) ? 'Your turn' : undefined),
                isHidden !== undefined && h('button', { class: 'sort', onclick: act.peek }, isHidden ? 'Peek' : 'Hide'),
                lies && h('button', { class: 'sort', onclick: () => act.handle((now) => ({ ...now, isClosed: !now.isClosed })) }, `${lies.isClosed ? 'Open' : 'Close'} fan`),
                hand?.pieces.length > 1 && !lies && lookOf(hand).isSorted && !PRINTS[deckOf(hand)] && haveOrders(hand) && h('button', { class: 'sort order', onclick: act.sort }, `Sort by ${orderWords(hand)[order === 'suit' ? 'rank' : 'suit']}`),
                hand && isShuffled(hand) && h('button', { class: 'sort', onclick: act.shuffle }, 'Shuffle'),
                h('span', { class: `hint ${secrets ? 'secret' : ''} ${near.toAct && view.ask ? 'asked' : ''}`, 'aria-live': secrets ? 'off' : 'polite' }, hint()),
                offer.bid && bidder(),
                typedIn(),
                h('div', { class: 'buttons' }, controls()),
                ways.length > 0 && h('div', { class: 'swings' }, ways.map((way) => h('button', { onclick: () => act.turnBoard(way) }, way))),
            ),
            hand && h('div', { class: 'hand' }, spot(hand)),
        ),
        watching && h('p', { class: 'watching' }, h('strong', {}, 'Watching'), h('span', {}, watching)),
        over,
    );
}
