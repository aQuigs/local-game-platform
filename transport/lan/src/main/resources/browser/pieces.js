import { ALL_FACE, PRINTS, SHEETS, TOKENS } from './prints.js';
import { h } from './dom.js';
import { isHand, keyOf } from './offer.js';
import { drawPanel, spokenPanel } from './panels.js';
import { centered } from './paper.js';

// Both in the order a hand is sorted by: suits black and red by turns, to be told apart. The last character asks for the suit as plain type and not as an emoji
export const SUITS = { CLUBS: '♣︎', DIAMONDS: '♦︎', SPADES: '♠︎', HEARTS: '♥︎' };
const RANKS = { TWO: '2', THREE: '3', FOUR: '4', FIVE: '5', SIX: '6', SEVEN: '7', EIGHT: '8', NINE: '9', TEN: '10', JACK: 'J', QUEEN: 'Q', KING: 'K', ACE: 'A', JOKER: '★︎' };
const PICTURED = ['JACK', 'QUEEN', 'KING', 'JOKER'];

// How far down a traditional card its marks are, from 0 for the highest to 1: in a column on each side, and in one in the middle
const SPOTS = {
    ACE: [[], [1 / 2]],
    TWO: [[], [0, 1]],
    THREE: [[], [0, 1 / 2, 1]],
    FOUR: [[0, 1], []],
    FIVE: [[0, 1], [1 / 2]],
    SIX: [[0, 1 / 2, 1], []],
    SEVEN: [[0, 1 / 2, 1], [1 / 4]],
    EIGHT: [[0, 1 / 2, 1], [1 / 4, 3 / 4]],
    NINE: [[0, 1 / 3, 2 / 3, 1], [1 / 2]],
    TEN: [[0, 1 / 3, 2 / 3, 1], [1 / 6, 5 / 6]],
};

const rank = (card) => Object.keys(RANKS).indexOf(card?.rank);
const suit = (card) => Object.keys(SUITS).indexOf(card?.suit);
const isJoker = (card) => card?.rank === 'JOKER';

// As the app's MahjongSuit, in the order of the rows of mahjong.svg
const MAHJONG = {
    CHARACTERS: [],
    BAMBOO: [],
    CIRCLES: [],
    WINDS: ['east wind', 'south wind', 'west wind', 'north wind'],
    DRAGONS: ['red dragon', 'green dragon', 'white dragon'],
    FLOWERS: ['plum flower', 'orchid', 'chrysanthemum', 'bamboo plant', 'spring', 'summer', 'autumn', 'winter'],
};
const isMahjong = (piece) => piece?.type === 'mahjongTile';
const mahjongRow = ({ suit: row }) => Object.keys(MAHJONG).indexOf(row);

const height = (card, { acesLow, highToLow = [] }) => (acesLow && card?.rank === 'ACE' ? -1 : highToLow.length ? -highToLow.indexOf(card?.rank) : rank(card));

// What a hand at a table of `view` is sorted by
export const ORDERS = {
    rank: (card, view) => (isMahjong(card) ? card.number * 10 + mahjongRow(card) : height(card, view) * 4 + suit(card)),
    suit: (card, view) => (isMahjong(card) ? mahjongRow(card) * 10 + card.number : (isJoker(card) ? 52 : 0) + suit(card) * 13 + height(card, view)),
};

/** Which of the `ORDERS` a hand at a table of `view` is sorted by, unless its player picked the other. */
export const usualOrder = (view) => (view?.bySuit ? 'suit' : 'rank');

/** Whether the orders of a hand differ, as they do not where its own player never sees it. */
export const haveOrders = (hand) => hand.pieces.some(Boolean);

/** What a hand can be sorted by, as its player would say it. */
export const orderWords = (hand) => (hand.pieces.some(isMahjong) ? { rank: 'number', suit: 'suit' } : { rank: 'rank', suit: 'suit' });

const picture = (name) => h('svg', { class: 'picture' }, h('use', { href: `#${name}` }));

function storybookFace(card, symbol, corner) {
    const pictured = PICTURED.includes(card.rank);

    return [
        pictured && picture(card.rank),
        corner(''),
        symbol && h('span', { class: `pip ${pictured ? 'worn' : ''}` }, symbol),
        !pictured && corner('turned'),
    ];
}

function traditionalFace(card, symbol, corner) {
    if (isJoker(card)) {
        const word = (turned) => h('span', { class: `corner word ${turned}` }, ...[...'JOKER'].map((letter) => h('span', {}, letter)));

        return [h('svg', { class: 'picture jester', viewBox: '0 0 458 671' }, h('use', { href: '#JESTER' })), word(''), word('turned')];
    }

    return [marked(card.rank, card.suit, 17, 68), corner(''), corner('turned')].flat();
}

/** Someone's picture, or marks in columns so far `apart` from the middle and so `tall`, in hundredths. */
function marked(rank, suit, apart, tall) {
    const half = (turn) => h('use', { href: `#${rank}_${suit}`, transform: `rotate(${turn} 650 1000)` });
    if (PICTURED.includes(rank)) return [h('svg', { class: 'picture court', viewBox: '0 0 1300 2000', preserveAspectRatio: 'none' }, half(0), half(180))];

    const [sides, middle] = SPOTS[rank];
    const column = (across, down) => down.map((at) => h('span', { class: `spot ${at > 1 / 2 ? 'down' : ''} ${rank}`, style: `left: ${across}%; top: ${50 + tall * (at - 1 / 2)}%` }, SUITS[suit]));

    return [column(50 - apart, sides), column(50, middle), column(50 + apart, sides)].flat();
}

export const dieAt = ({ id }, position) => `${keyOf(id)}/${position}`;

export function drawSpots(count) {
    const pair = (x, y) => [[x, y], [-x, -y]];
    const spots = [
        count % 2 && [[0, 0]],
        count >= 2 && pair(1, -1),
        count >= 4 && pair(1, 1),
        count >= 6 && count <= 9 && pair(1, 0),
        count >= 8 && count <= 9 && pair(0, 1),
        count >= 10 && [...pair(1, 1 / 3), ...pair(-1, 1 / 3)],
        count >= 10 && count <= 11 && pair(0, 2 / 3),
        count === 12 && [...pair(0, 1), ...pair(0, 1 / 3)],
    ].filter(Boolean).flat();
    const [spread, r] = count > 6 ? [30, 7.2] : [26, 9.5];

    // Not elements of their own, which a browser would make a whole number of pixels, and no longer round
    return [h('svg', { class: 'spots', viewBox: '-50 -50 100 100' }, spots.map(([x, y]) => h('circle', { cx: spread * x, cy: spread * y, r })))];
}

// At most so many chips of a stack are drawn, as in the app
const CHIPS = 10;

export const drawChips = (chips) => chips?.length > 0 && h('div', { class: 'chips' }, chips.slice(0, CHIPS).map((worth) => h('div', { class: `chip of-${worth}` })));

/** A die that shows `face`, or with none one whose face is not seen. One to choose says whether it is `pressed`, and one on the table its `place` there. */
export function drawDie(face, looks = '', { onclick, pressed, place } = {}) {
    // By which its roll is shown
    const rolled = { 'data-die': place, 'data-face': place && face };

    return h(onclick ? 'button' : 'div', { class: `card die ${face ? '' : 'back'} ${looks}`, onclick, 'aria-label': face ? `die showing ${face}` : 'hidden die', 'aria-pressed': pressed, ...rolled },
        face ? drawSpots(face) : '?',
    );
}

/** The key of the pile that all of one came from, as the app's `PileView.cameFrom`. */
const cameFrom = ({ place, sources }) => (place?.type !== 'cell' && sources?.length === 1 ? keyOf(sources[0]) : undefined);

/** By which a piece's flight from pile to pile is followed, and known at both ends if its `face` is seen. */
const followed = (pile, face) => ({ 'data-pile': keyOf(pile.id), 'data-count': pile.pieces.length, 'data-face': face ?? undefined, 'data-of': deckOf(pile), 'data-kind': pile.kind, 'data-from': cameFrom(pile) });

/** What the cards of a pile are of, if not playing cards. */
export const deckOf = (pile) => pile.deck ?? document.documentElement.dataset.deck;

/** Puts the pictures on pieces in the page, since a card that fetched its own would be blank until it came, and for good if it did not. */
export const keepPictures = () => document.body.insertAdjacentHTML('beforeend', parent.files['pictures.svg']);

/** What a page is marked with, for its pieces to be drawn by, at a table of `view` as `seat` sees it where the host likes this `look`. */
export function pageLooks(look, view, seat) {
    const hand = view?.piles.find((pile) => isHand(pile) && pile.id.seat === seat);

    return { ...look, deck: view?.deck ?? '', allFace: ALL_FACE.includes(view?.deck), besideHand: Boolean(hand) && !view.board && (hand.deck ?? view.deck) in PRINTS };
}

/** What a card with a picture is of, whatever else is in its pile. */
export const deckOfPrint = (card) => card?.print && Object.keys(PRINTS).find((deck) => card.print in PRINTS[deck]);

const spokenPrint = (card) => PRINTS[deckOfPrint(card)]?.[card.print];

/** In the order of a deck's pictures in its file, which ends with its back. */
function printed(deck, print) {
    const all = [...Object.keys(PRINTS[deck]), undefined];
    const [file, across, down] = SHEETS[deck];

    return h('i', { class: 'picture', style: sheetAt(file, all.indexOf(print), across, down) });
}

/** Of a deck other than of playing cards. */
function drawDeckCard(pile, card, looks, onclick) {
    const deck = deckOfPrint(card) ?? deckOf(pile);
    const name = card ? spokenPrint(card)?.toLowerCase() : 'face-down card';

    return h(onclick ? 'button' : 'div', { class: `card printed ${looks}`, onclick, 'aria-label': name, ...followed(pile, card && name), 'data-print': card?.print }, printed(deck, card?.print));
}

export function drawCard(pile, position, looks = '', onclick = undefined, faces = document.documentElement.dataset.faces) {
    const card = pile.pieces[position];
    if (card?.print || deckOf(pile)) return drawDeckCard(pile, card, looks, onclick);

    const joker = isJoker(card);
    const traditional = faces === 'TRADITIONAL';
    const symbol = card && !joker && SUITS[card.suit];
    const corner = (turned) => h('span', { class: `corner ${turned}` }, RANKS[card.rank], symbol && h('i', {}, symbol));
    const color = !card ? 'back' : card.suit === 'HEARTS' || card.suit === 'DIAMONDS' ? 'red' : '';
    const name = !card ? 'face-down card' : joker ? `${color || 'black'} joker` : `${card.rank} of ${card.suit}`.toLowerCase();

    return h(onclick ? 'button' : 'div', { class: `card playing ${color} ${traditional ? 'traditional' : ''} ${looks}`, onclick, 'aria-label': name, ...followed(pile, card && name) },
        card && (traditional ? traditionalFace : storybookFace)(card, symbol, corner),
    );
}

// As the app's OddDieFace
const isSpotted = (shape) => ['SMALL', 'MEDIUM', 'LARGE'].includes(shape);

function pokerFace(face) {
    const rank = Object.keys(RANKS).find((each) => RANKS[each] === face);
    const suit = { ACE: 'SPADES', TEN: 'DIAMONDS', NINE: 'CLUBS' }[rank] ?? 'HEARTS';

    return h('span', { class: 'face poker' }, marked(rank, suit, 22, 62), PICTURED.includes(rank) && ['', 'turned'].map((way) => h('i', { class: way }, face)));
}

function oddFace(shape, face) {
    if (isSpotted(shape)) return h('span', { class: 'face' }, drawSpots(Number(face)));
    if (/^[a-z]+$/.test(face)) return h('span', { class: 'face paint', style: `--paint: var(--${face})` });

    return h('span', { class: `face ${shape === 'TWENTY' && /^[A-Z]$/.test(face) ? 'letter' : face.length > 1 ? 'long' : ''} ${/^[69MNW]$/.test(face) && shape !== 'CUBE' ? 'underlined' : ''}` }, face);
}

function drawOddDie({ shape, color, face = '', ink }, looks, onclick, place) {
    const [made, word] = [shape, color].map((name) => name.toLowerCase());
    const name = isSpotted(shape) ? `${made} ${word} die` : shape === 'CUBE' ? `${word} die` : `${word} ${made}-sided die`;
    const dyes = `--made: var(--${word}); ${ink ? `--written: var(--${ink.toLowerCase()})` : ''}`;

    return h(onclick ? 'button' : 'div', { class: `card odd ${shape} ${color} ${looks}`, style: dyes, onclick, 'aria-label': face ? `${name} showing ${face}` : name, 'data-die': place, 'data-face': face || undefined },
        carved(`DIE_${isSpotted(shape) ? 'CUBE' : shape}`),
        face && (ink ? pokerFace(face) : oddFace(shape, face)),
    );
}

function drawTableDie(pile, position, looks = '', onclick = undefined) {
    const die = pile.pieces[position];
    const place = dieAt(pile, position);
    if (die?.type === 'oddDie') return drawOddDie(die, looks, onclick, place);

    return drawDie(die?.face, looks, { onclick, pressed: onclick && `${looks.split(' ').includes('picked')}`, place });
}

function drawDomino(pile, position, looks = '', onclick = undefined) {
    const tile = pile.pieces[position];
    const halves = tile && [tile.first, tile.second];

    return h(onclick ? 'button' : 'div', { class: `card domino ${tile ? '' : 'back'} ${looks}`, onclick, 'aria-label': tile ? LOOKS.DOMINO.spoken(tile) : 'hidden domino', 'data-first': tile?.first, ...followed(pile, tile && [...halves].sort().join('-')) },
        halves?.map((half) => h('span', { class: `half of-${half}` }, drawSpots(half))),
    );
}

const mahjongName = ({ suit: row, number }) => MAHJONG[row][number - 1] ?? `${number} of ${row.toLowerCase()}`;

/** As the app's MahjongTileFace. */
function drawMahjongTile(pile, position, looks = '', onclick = undefined) {
    const tile = pile.pieces[position];
    const said = tile && mahjongName(tile);

    return h(onclick ? 'button' : 'div', { class: `card mahjong ${tile ? '' : 'back'} ${looks}`, onclick, 'aria-label': said ?? 'hidden tile', ...followed(pile, said) },
        tile && h('i', { style: `--column: ${tile.number - 1}; --row: ${mahjongRow(tile)}` }));
}

/** A piece of a board game, which its cell is clicked for, or itself where it lies in a row. */
function drawOnBoard(pile, position, looks, made, picture, onclick = undefined) {
    const face = LOOKS[pile.kind].spoken(pile.pieces[position]);

    return h(onclick ? 'button' : 'div', { class: `card man ${made} ${face} ${looks}`, onclick, ...followed(pile, face) }, picture);
}

const carved = (name) => h('svg', { viewBox: '0 0 100 100' }, h('use', { href: `#${name}` }));

function drawChecker(pile, position, looks = '') {
    const { crowned } = pile.pieces[position];

    return drawOnBoard(pile, position, looks, 'checker',
        crowned && h('svg', { class: 'crown', viewBox: '-50 -50 100 100' }, h('path', { d: 'M-30 26 -40 -20 -17 0 0 -34 17 0 40 -20 30 26Z' })));
}

function drawFlap(pile, position) {
    const { number, isUp } = pile.pieces[position];

    return h('div', { class: `card flap ${isUp ? '' : 'shut'}` }, `${number}`);
}

/** Where a picture is among so many `across` and `down`. */
const pictureAt = (picture, across, down) => `${(picture % across) * 100 / Math.max(across - 1, 1)}% ${(Math.floor(picture / across) % down) * 100 / Math.max(down - 1, 1)}%`;

/** Shows one of the pictures of a `sheet`, which has so many `across` and `down`. */
const sheetAt = (sheet, picture, across, down = 1) => `background: url(${sheet}) ${pictureAt(picture, across, down)} / ${across * 100}% ${down * 100}%`;

const drawMark = (pile, position, looks = '') => drawOnBoard(pile, position, looks, 'carved', carved(`MARK_${pile.pieces[position].sign}`));

const drawChessman = (pile, position, looks = '') => drawOnBoard(pile, position, looks, 'carved', carved(`MAN_${pile.pieces[position].role}`));

// In the order of their columns in orbs.webp
const DYES = ['RED', 'ORANGE', 'YELLOW', 'GREEN', 'BLUE', 'PURPLE', 'WHITE', 'BLACK'];

function drawOrb(pile, position, looks = '') {
    const { color, isMark } = pile.pieces[position];

    return h('div', { class: `card man orb ${pile.kind} ${isMark ? 'mark' : ''} ${looks}`, style: `--dye: ${DYES.indexOf(color)}`, ...followed(pile, isMark ? `${color} mark` : color) });
}

/** How a token is seen, and is while it is held, where that differs. */
function tokenSeen({ picture, held = picture, turn = 0 }, looks) {
    const [lying, inHand] = [picture, held].map((seen) => tokenAt(seen, turn));

    return { style: looks.includes('picked') ? inHand : lying, 'data-held': inHand === lying ? undefined : inHand };
}

/** A token stretched to whatever shape its place is, as the app's ModelLook draws it. */
function drawModel(pile, position, looks = '') {
    const { picture, name } = pile.pieces[position];
    const { style, ...held } = tokenSeen(pile.pieces[position], looks);

    const hangs = Boolean(sheetOf(picture)?.[3]);
    // Never by the time of day, since a page drawn again keeps its pieces, and they would jump. It swings as it changes (`jolt`) rather than go anywhere
    const sway = hangs ? `; --into: ${-(picture * 370 % 1900)}ms` : '';

    return h('div', { class: `card filling model ${hangs ? 'hangs' : ''} ${looks}`, role: 'img', 'aria-label': name, 'data-hangs': hangs ? dieAt(pile, position) : undefined, style: style + sway, ...held, ...(!hangs && followed(pile, name)) });
}

function drawToken(pile, position, looks = '', onclick = undefined) {
    return drawOnBoard(pile, position, looks, 'token', h('i', tokenSeen(pile.pieces[position], looks)), onclick);
}

const sheetOf = (picture) => TOKENS.sheets[Math.floor(picture / TOKENS.room)];

/** Where the picture of a token is on its sheet, and how far that is turned. */
export function tokenAt(picture, turn = 0) {
    const [sheet, across, down] = sheetOf(picture);
    const place = sheetAt(sheet, picture % TOKENS.room, across, down);

    return turn ? `${place}; rotate: ${turn}deg` : place;
}

/** A piece that looks like all others of its kind. */
const drawAlike = (name) => (pile, position, looks = '', onclick = undefined) =>
    h(onclick ? 'button' : 'div', { class: `card ${name} ${looks}`, onclick, 'aria-label': `${name} ${position + 1} of ${pile.pieces.length}`, ...followed(pile, name) }, carved(name.toUpperCase()));

// How tall an initial's letters are, in cells of a dotted sheet
const INITIAL = .8;

// What a pen is, and what it draws on a dotted sheet over two cells each way: a line from dot to dot, or an initial in the middle of a box
const INKED = {
    pen: () => h('svg', { viewBox: '0 0 100 100' }, h('g', { transform: 'rotate(-45 50 50)' },
        h('path', { d: 'M8 50L22 44.5L22 55.5Z', fill: '#c9a14a', stroke: '#6b5523', 'stroke-width': 1.5, 'stroke-linejoin': 'round' }),
        h('circle', { cx: 8, cy: 50, r: 1.8, fill: '#1e1e26' }),
        h('rect', { x: 22, y: 44, width: 58, height: 12, rx: 2, fill: '#eef1f5', stroke: '#9aa3b2', 'stroke-width': 1.5 }),
        h('path', { d: 'M24 50L78 50', stroke: '#1e1e26', 'stroke-width': 2.5, 'stroke-linecap': 'round' }),
        h('rect', { x: 78, y: 43, width: 14, height: 14, rx: 3, fill: '#1e1e26' }))),
    line: ({ isAcross }) => h('svg', { viewBox: '0 0 2 2' }, h('path', { class: 'stroke', pathLength: 1, d: isAcross ? 'M0 1H2' : 'M1 0V2', 'stroke-width': .1 })),
    initial: ({ letters = '' }) => h('svg', { viewBox: '0 0 2 2' }, centered(letters, 1, 1, INITIAL)),
};

/** As the app's InkLook. Its `letters` are an initial's, which the table works out from the names at it. */
function drawInk(pile, position, looks = '', onclick = undefined) {
    const piece = pile.pieces[position];
    const face = LOOKS.INK.spoken(piece);

    return h(onclick ? 'button' : 'div', { class: `card ink ${piece.type} ${looks}`, onclick, 'aria-label': face, ...followed(pile, face) }, INKED[piece.type](piece));
}

const ORB = { draw: drawOrb, pile: '', isRound: true, pick: 'Click a piece' };

// How each kind of piece is shown, as the app's `PieceLook` has it, and how style.css knows a pile of them
export const LOOKS = {
    CARD: { draw: drawCard, pile: '', isCard: true, aspect: 1.4, pick: 'Pick cards', isSorted: true, spoken: (card) => spokenPrint(card) ?? 'card' },
    DIE: { draw: drawTableDie, pile: 'dice', pick: 'Pick a die', spoken: ({ face }) => `${face}` },
    DOMINO: { draw: drawDomino, pile: 'racked dominoes', aspect: 2, pick: 'Pick a tile', isRacked: true, spoken: ({ first, second }) => `domino with ${first} and ${second}` },
    MAHJONG_TILE: { draw: drawMahjongTile, pile: 'racked mahjongs', aspect: 4 / 3, isThick: true, pick: 'Pick a tile', isSorted: true, isRacked: true, spoken: mahjongName },
    CHECKER: { draw: drawChecker, pile: '', pick: 'Click a checker', turn: 'Click the ones to flip', spoken: ({ color, crowned, under }) => [color, crowned && 'king', under && 'disc'].filter(Boolean).join(' ') },
    MARK: { draw: drawMark, pile: '', spoken: ({ sign }) => sign },
    CHESSMAN: { draw: drawChessman, pile: '', isInSquare: true, pick: 'Click a piece', spoken: ({ color, role }) => `${color} ${role}` },
    FLAP: { draw: drawFlap, pile: '', turn: 'Click tiles to flip them', spoken: ({ isUp }) => (isUp ? 'up' : 'shut') },
    TOKEN: { draw: drawToken, pile: '', isRound: true, pick: 'Click a piece', spoken: ({ name }) => name },
    MODEL: { draw: drawModel, pile: '', pick: 'Click a piece', spoken: ({ name }) => name },
    SPOON: { draw: drawAlike('spoon'), pile: 'spoons', spoken: () => 'spoon' },
    GEM: { ...ORB, spoken: ({ color }) => `${color} stone` },
    MARBLE: { ...ORB, spoken: ({ color }) => `${color} marble` },
    STONE: { ...ORB, spoken: ({ color, isMark }) => `${color} ${isMark ? 'mark' : 'stone'}` },
    PANEL: { draw: drawPanel, pile: '', pick: 'Click one', spoken: spokenPanel },
    INK: { draw: drawInk, pile: '', spoken: ({ type, letters }) => (type === 'initial' ? letters : type) },
    // Only the sign of a category
    BLOCK: { pile: '', spoken: () => 'block' },
    // Drawn by its board
    PEG: { pile: '' },
    DESK: { pile: '' },
    RING: { pile: '' },
    LANE: { pile: '' },
    POOL_TABLE: { pile: '' }, POCKET_BOARD: { pile: '' },
    PAPER: { pile: '' },
    PAD: { pile: '' },
    STRIP: { pile: '', pick: 'Pick one' },
    // Only what social games are listed by
    PHRASE: { pile: '' },
};

export const lookOf = ({ kind = 'CARD' }) => LOOKS[kind];

/** Whether a hand is in the order its player keeps it in, as the app's `Spot` has it. */
export const isKept = (pile) => lookOf(pile).isRacked;

export function drawPiece(pile, position, looks = '', ...how) {
    const piece = lookOf(pile).draw(pile, position, `${looks} ${pile.faded?.includes(position) ? 'dim' : ''} ${pile.sideways?.includes(position) ? 'sideways' : ''}`, ...how);
    piece.dataset.position = position;

    return piece;
}
