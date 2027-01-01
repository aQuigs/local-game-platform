import { sum } from './chips.js';
import { contraptionOn, contraptionOver } from './contraption.js';
import { DEEDS } from './deeds.js';
import { FIREWORKS } from './fireworks.js';
import { ALL_FACE, BACKS, FRAMED, PAGES, PICTURED_DICE, PRINTS, SHEETS, SHUFFLED, TOKENS } from './prints.js';
import { h, style } from './dom.js';
import { isHand, keyOf } from './offer.js';
import { drawPanel, spokenPanel } from './panels.js';
import { centered } from './paper.js';
import { drawPrizeWheel } from './prizewheel.js';
import { drawProp, spokenProp } from './props.js';
import { scan } from './sharedpaper.js';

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

const rank = (card) => Object.keys(card?.property ? DEEDS : RANKS).indexOf(card?.property ?? card?.rank);
const suit = (card) => Object.keys(SUITS).indexOf(card?.suit);
const isJoker = (card) => card?.rank === 'JOKER';

// As the app's CardSign, in the order a hand is sorted by: how it is said, and whether it has a number
const SIGNS = {
    NUMBER: { says: '', counts: true },
    LUCKY: { says: 'lucky ', counts: true },
    UNLUCKY: { says: 'unlucky ', counts: true },
    PLUS: { says: '+', counts: true },
    TIMES: { says: '×', counts: true },
    MINUS: { says: '−', counts: true },
    DIVIDE: { says: '÷', counts: true },
    SKIP: { says: 'skip' },
    SKIP_ALL: { says: 'skip everyone' },
    REVERSE: { says: 'reverse' },
    DISCARD_ALL: { says: 'discard all' },
    WILD: { says: 'wild' },
    WILD_REVERSE_DRAW: { says: 'wild reverse +', counts: true },
    WILD_DRAW: { says: 'wild +', counts: true },
    WILD_ROULETTE: { says: 'wild color roulette' },
    FREEZE: { says: 'freeze' },
    FLIP: { says: 'flip ', counts: true },
    HEART: { says: 'second chance' },
    ONE_MORE: { says: 'just one more' },
    SWAP: { says: 'swap' },
    STEAL: { says: 'steal' },
    DISCARD: { says: 'discard' },
};
const COLORS = ['RED', 'YELLOW', 'GREEN', 'BLUE'];

const isColored = (card) => card?.type === 'colorcard';
const signed = ({ sign, number = 0 }) => Object.keys(SIGNS).indexOf(sign) * 100 + number;
const colorOf = ({ color }) => (color ? COLORS.indexOf(color) : COLORS.length);

// As the app's TileColor, in the order a rack is sorted by
const TILES = ['BLACK', 'RED', 'BLUE', 'ORANGE'];
const isNumbered = (piece) => piece?.type === 'numberTile';
const tileColor = ({ color, number }) => TILES.indexOf(color) + (number ? 0 : TILES.length);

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
    rank: (card, view) => (isMahjong(card) ? card.number * 10 + mahjongRow(card) : isNumbered(card) ? (card.number ?? 99) * 4 + TILES.indexOf(card.color) : isColored(card) ? signed(card) * 5 + colorOf(card) : height(card, view) * 4 + suit(card)),
    suit: (card, view) => (isMahjong(card) ? mahjongRow(card) * 10 + card.number : isNumbered(card) ? tileColor(card) * 100 + (card.number ?? 0) : isColored(card) ? colorOf(card) * 10000 + signed(card) : (isJoker(card) ? 52 : 0) + suit(card) * 13 + height(card, view)),
};

/** Which of the `ORDERS` a hand at a table of `view` is sorted by, unless its player picked the other. */
export const usualOrder = (view) => (view?.bySuit ? 'suit' : 'rank');

/** Whether the orders of a hand differ, as they do not where no card of a deck has a color, nor where its cards are read or its own player never sees them. */
export const haveOrders = (hand) => hand.pieces.some((piece) => piece && piece.type !== 'scan' && (!isColored(piece) || piece.color));

/** What a hand can be sorted by, as its player would say it. */
export const orderWords = (hand) => (hand.pieces.some((piece) => isColored(piece) || isNumbered(piece)) ? { rank: 'number', suit: 'color' } : hand.pieces.some(isMahjong) ? { rank: 'number', suit: 'suit' } : { rank: 'rank', suit: 'suit' });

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

/** A die that shows `face`, or with none one whose face is not seen. One to choose says whether it is `pressed`, and one on the table its `place` there. */
// At most so many stacks of this many chips are drawn, as in the app
const CHIPS = 10;
const STACKS = 4;

/** As short as it is written on a chip, as the app's `Int.short`. */
export function short(amount) {
    const digits = `${amount}`;
    const whole = (digits.length - 1) % 3 + 1;

    return amount < 1e3 || (amount < 1e4 && amount % 1e3) ? digits : `${Number(`${digits.slice(0, whole)}.${digits.slice(whole, 3)}`)}${amount < 1e6 ? 'K' : 'M'}`;
}

// With any `number` there is on the top one
export const drawChips = (chips, number) => chips?.length > 0 && h('div', { class: 'chips' }, chips.slice(0, CHIPS).map((worth, at, { length }) => h('div', { class: `chip of-${worth}` }, number && at === length - 1 && h('b', { style: `--figures: ${short(number).length}` }, short(number)))));

// The paper of each bill of a classic Monopoly set, as in the app's Bill.kt
const PAPERS = { 500: '#f9ae14', 100: '#fbd98c', 50: '#8ccbd9', 20: '#9cddb4', 10: '#f5ec8e', 5: '#f2bfcb', 1: '#f6f5f1' };

export const drawBill = (worth) => h('div', { class: 'thrown bill', style: `--paper: ${PAPERS[worth]}`, 'aria-hidden': 'true' }, h('div', {}, [1, 2, 3, 4].map(() => h('i', {}, `${worth}`)), h('b', {}, `${worth}`)));

export const drawPenny = () => h('div', { class: 'thrown penny', 'aria-hidden': 'true' }, carved('PENNY'));

/** In stacks by color, side by side. */
export function drawStacks(chips = []) {
    const stacks = [...new Set(chips)].flatMap((worth) => {
        const alike = chips.filter((chip) => chip === worth);

        return alike.map((_, at) => at).filter((at) => at % CHIPS === 0).map((at) => drawChips(alike.slice(at, at + CHIPS)));
    }).slice(0, STACKS);

    return h('div', { class: 'stacks', style: `--stacks: ${stacks.length}` }, stacks);
}

// How thick a chip is, as in the app's ChipStack.kt, and how the chips of others on a place to bet lie by its own, as in Stake.kt: so wide, at most so far behind them, and clear of them by so much
const THICK = .12;
const OF_OTHERS = .75;
const BEHIND = .6;
const CLEAR = .76;

export const spokenBets = ({ chips, theirs }) => [chips?.length && `${sum(chips)} bet`, theirs?.length && `${sum(theirs)} bet by others`].filter(Boolean).join(', ');

/** What lies on a place to bet so `wide` and `tall`, of chips so wide as `own`, as the app's `Bets` has it. */
export function drawBets({ chips = [], theirs = [], paid }, wide, tall, own) {
    const others = own * OF_OTHERS;
    const hasRoomPast = (tall - others * (1 + THICK)) / 2 >= own * CLEAR;
    const across = Math.min(Math.max((wide - others) / 2, hasRoomPast ? 0 : own * BEHIND), (own + others) / 2);
    const up = Math.sqrt(Math.max((own * CLEAR) ** 2 - across ** 2, 0));

    function bet(stack, width, across, up, won = '') {
        const under = (tall - width * (1 + THICK)) / 2 + up;
        const fit = Math.max(Math.floor(((tall - under) / width - 1) / THICK), 1);

        return stack.length > 0 && h('div', { class: `bet ${won}`, style: `--chip-wide: ${width}; --left: ${(wide - width) / 2 + across}; --under: ${under}` }, drawChips(stack.slice(0, fit), sum(stack)));
    }

    // In its place even when there is none, or the page would take one for the other and pulse again
    return [bet(theirs, others, across, up) || h('i', { hidden: '' }), bet(chips, own, 0, 0, paid ? 'won' : '')];
}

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

    return h('i', { class: 'picture', style: sheetAt(file, all.indexOf(print), across, down, PAST) });
}

/** What a card with a sign says, in full. */
function spokenSign({ sign, number = 0, color = '' }) {
    const { says, counts } = SIGNS[sign] ?? {};

    return `${color.toLowerCase()} ${says}${counts ? number : ''}`.trim();
}

const numbered = ({ sign, number = 0 }) => `${sign}${SIGNS[sign]?.counts ? `_${number}` : ''}`;

/** Of a deck other than of playing cards, drawn with what the app's `symbolsOf` names. */
function drawDeckCard(pile, card, looks, onclick) {
    const deck = deckOfPrint(card) ?? deckOf(pile);
    const { print, sign, color = '' } = card ?? {};
    const name = !card ? 'face-down card' : spokenPrint(card)?.toLowerCase() ?? spokenSign(card);

    return h(onclick ? 'button' : 'div', { class: `card printed ${color} ${looks}`, onclick, 'aria-label': name, ...followed(pile, card && name), 'data-print': print },
        PRINTS[deck] ? printed(deck, print) : [color && picture(`${deck}_${color}_GROUND`), picture(`${deck}_${card ? numbered(card) : 'BACK'}${color && sign.startsWith('WILD') ? '_NAMED' : ''}`), color && picture(`${deck}_${color}`)],
    );
}

/** As the app's FireworksFace. */
const fireworks = ({ at, ink, bursts, symbols }) => h('i', { class: 'fireworks', style: `color: ${ink}` },
    bursts.map(([left, top, wide]) => h('i', { style: `${sheetAt('hanabifires.webp', at, 6)}; left: ${left * 100}%; top: ${top * 100}%; width: ${wide * 100}%` })),
    symbols.map(picture),
);

/** As the app's ScannedFace: its name, until its picture has come. */
function drawScan(pile, { set, card, name, isWide }, looks, onclick) {
    const lies = isWide ? 'broad' : pile.kind === 'WIDE_CARD' ? 'broad turned' : '';
    const front = set === 'HANABI' && FIREWORKS[card];

    return h(onclick ? 'button' : 'div', { class: `card scanned ${lies} ${looks}`, onclick, 'aria-label': name ?? 'face-down card', ...followed(pile, name) }, h('b', {}, name), front ? fireworks(front) : h('i', scan(`cards/${set.toLowerCase()}/${card}.webp`)));
}

/** As the app's DeedFace. */
function drawDeed(pile, position, looks = '', onclick = undefined) {
    const { property, isMortgaged } = pile.pieces[position] ?? {};
    const deed = DEEDS[property];
    const symbol = (name) => h('svg', { viewBox: '0 0 100 100' }, h('use', { href: `#${name}` }));
    if (!deed) return h(onclick ? 'button' : 'div', { class: `card deed unseen ${looks}`, onclick, 'aria-label': 'face-down card', ...followed(pile) }, symbol('DEED'));

    const { title, heading, group, picture, terms, note, mortgage } = deed;
    const name = (words, largest, room) => h('b', { style: `--size: ${Math.min(largest, room / words.length)}` }, words);
    const face = () => [
        h('span', { class: picture ? 'pictured' : 'band' }, picture ? symbol(picture) : h('small', {}, 'Title deed'), name(heading, .068, 1.02)),
        h('span', { class: 'terms' }, terms.map((term) => h('span', { class: term.includes('\t') && 'split' }, term.split('\t').map((part) => h('span', {}, part))))),
        h('span', { class: 'note' }, note),
    ];
    const back = () => [
        h('span', {}, title.split(/ (?=\S+$)/).map((words, at) => name(words, at ? .07 : .095, .95))),
        h('i'),
        h('span', { class: 'loan' }, `MORTGAGED\nFOR $${mortgage}`),
        h('i'),
        h('span', {}, 'Card must be turned this side\nup if property is mortgaged'),
    ];

    return h(onclick ? 'button' : 'div', { class: `card deed ${isMortgaged ? 'mortgaged' : group} ${looks}`, onclick, 'aria-label': LOOKS.DEED.spoken(pile.pieces[position]), ...followed(pile, title) }, h('span', { class: 'print' }, isMortgaged ? back() : face()));
}

export function drawCard(pile, position, looks = '', onclick = undefined, faces = document.documentElement.dataset.faces) {
    const card = pile.pieces[position];
    const back = BACKS[deckOf(pile)];
    if (card?.type === 'scan') return drawScan(pile, card, `worded ${looks}`, onclick);
    if (card?.type === 'phrase') return drawPhrase(pile, position, looks, onclick);
    if (back && !card) return drawScan(pile, back, `facedown ${looks}`, onclick);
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
    const name = isSpotted(shape) ? `${made} ${word} die` : ['CUBE', 'ROUNDED'].includes(shape) ? `${word} die` : `${word} ${made}-sided die`;
    const dyes = `--made: var(--${word}); ${ink ? `--written: var(--${ink.toLowerCase()})` : ''}`;

    return h(onclick ? 'button' : 'div', { class: `card odd ${shape} ${color} ${looks}`, style: dyes, onclick, 'aria-label': face ? `${name} showing ${face}` : name, 'data-die': place, 'data-face': face || undefined },
        carved(`DIE_${isSpotted(shape) ? 'CUBE' : shape}`),
        face && (shape === 'ROUNDED' || PICTURED_DICE.includes(face) ? h('span', { class: 'face pictured' }, carved(`DIE_${face.toUpperCase()}`)) : ink ? pokerFace(face) : oddFace(shape, face)),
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

/** As the app's NumberTileFace. */
function drawNumberTile(pile, position, looks = '', onclick = undefined) {
    const tile = pile.pieces[position];
    const said = tile && LOOKS.NUMBER_TILE.spoken(tile);

    return h(onclick ? 'button' : 'div', { class: `card tile ${tile?.color ?? ''} ${looks}`, onclick, 'aria-label': said ?? 'hidden tile', ...followed(pile, said) },
        tile && (tile.number ? h('b', { class: tile.number > 9 ? 'long' : '' }, `${tile.number}`)
            : h('svg', { viewBox: '-50 -50 100 100' }, h('path', { d: 'M0-44A44 44 0 1 1 0 44A44 44 0 1 1 0-44M-15-12V-10M15-12V-10M-26-24Q-16-32-7-24M26-24Q16-32 7-24M-5 2Q0 9 5 2M-26 8Q0 46 26 8M-24 12Q0 30 24 12' }))),
        tile && h('i', {}));
}

const mahjongName = ({ suit: row, number }) => MAHJONG[row][number - 1] ?? `${number} of ${row.toLowerCase()}`;

/** As the app's MahjongTileFace. */
function drawMahjongTile(pile, position, looks = '', onclick = undefined) {
    const tile = pile.pieces[position];
    const said = tile && mahjongName(tile);

    return h(onclick ? 'button' : 'div', { class: `card mahjong ${tile ? '' : 'back'} ${looks}`, onclick, 'aria-label': said ?? 'hidden tile', ...followed(pile, said) },
        tile && h('i', { style: `--column: ${tile.number - 1}; --row: ${mahjongRow(tile)}` }));
}

/** As the app's TriominoFace: around its middle, each number with its foot in a corner. */
function drawTriomino(pile, position, looks = '', onclick = undefined) {
    const tile = pile.pieces[position];
    const numbers = tile && [tile.first, tile.second, tile.third];
    const turn = tile?.isUp === false ? 180 : 0;
    const side = 'M0-50L43.3 25H-43.3Z';

    return h(onclick ? 'button' : 'div', { class: `card triomino ${looks}`, onclick, 'aria-label': tile ? `tile ${numbers.join('-')}` : 'hidden tile', ...followed(pile, numbers?.toSorted().join('-')) },
        h('svg', { viewBox: `-50 ${turn ? -28.9 : -57.7} 100 86.6` },
            h('path', { class: 'edge', d: side, transform: `translate(0 4) rotate(${turn})` }),
            h('path', { class: 'slab', d: side, transform: `rotate(${turn})` }),
            numbers?.map((number, at) => h('text', { transform: `rotate(${(turn ? 120 : 180) + 120 * at})`, y: 38 }, `${number}`)),
            tile && h('circle', { r: 4.500 })));
}

/** A piece of a board game, which its cell is clicked for, or itself where it lies in a row. */
function drawOnBoard(pile, position, looks, made, picture, onclick = undefined) {
    const face = LOOKS[pile.kind].spoken(pile.pieces[position]);

    return h(onclick ? 'button' : 'div', { class: `card man ${made} ${face} ${looks}`, onclick, ...followed(pile, face) }, picture);
}

const carved = (name) => h('svg', { viewBox: '0 0 100 100' }, h('use', { href: `#${name}` }));

/** What is told of the piece at this `position`, to lie over it: how many counters are on it, and its tag, drawn if it is a sign that there is a picture of. */
export function marks({ kind, counters, tags }, position) {
    const { text, dye } = tags?.[position] ?? {};
    const sign = text && document.getElementById(`TAG_${text}`);
    // As the app's `Tag.isWord`
    const looks = sign ? 'sign' : text?.length > 3 ? 'word' : '';

    return [
        counters?.[position] && h('span', { class: `counters ${kind === 'TOKEN' ? 'over' : ''}` }, `${counters[position]}`),
        text && h('span', { class: `tag ${dye ?? ''} ${looks}`, ...(sign && { role: 'img', 'aria-label': text }), style: style({ ...(dye && { dye: `var(--${dye.toLowerCase()})` }), letters: text.length }) }, sign ? carved(sign.id) : text),
    ];
}

function drawChecker(pile, position, looks = '') {
    const { crowned } = pile.pieces[position];

    return drawOnBoard(pile, position, looks, 'checker',
        crowned && h('svg', { class: 'crown', viewBox: '-50 -50 100 100' }, h('path', { d: 'M-30 26 -40 -20 -17 0 0 -34 17 0 40 -20 30 26Z' })));
}

function drawFlap(pile, position) {
    const { number, isUp } = pile.pieces[position];

    return h('div', { class: `card flap ${isUp ? '' : 'shut'}` }, `${number}`);
}

// In the order of their columns in pigs.webp
const POSES = { DOT: 'dot up', PLAIN: 'dot down', RAZORBACK: 'razorback', TROTTER: 'trotter', SNOUTER: 'snouter', JOWLER: 'leaning jowler' };

/** Where a picture is among so many `across` and `down`. */
export const pictureAt = (picture, across, down) => `${(picture % across) * 100 / Math.max(across - 1, 1)}% ${(Math.floor(picture / across) % down) * 100 / Math.max(down - 1, 1)}%`;

/** How many pixels a picture that fills a card goes on past each edge, or a card that ends within a pixel shows a line of the next picture. */
const PAST = 1;

/** Shows one of the pictures of a `sheet`, which has so many `across` and `down`, going on so many pixels `past` each edge. */
function sheetAt(sheet, picture, across, down = 1, past = 0) {
    const [left, top] = pictureAt(picture, across, down).split(' ').map((at) => `calc(${at} + ${(parseFloat(at) / 50 - 1) * past}px)`);
    const [wide, high] = [across, down].map((many) => `calc(${many * 100}% + ${many * 2 * past}px)`);

    return `background: url(${sheet}) ${left} ${top} / ${wide} ${high}`;
}

function drawPig(pile, position) {
    const { pose, isTurned, isTouching } = pile.pieces[position];

    return h('div', { class: `card pig ${isTurned ? 'turned' : ''} ${isTouching ? 'touching' : ''}`, role: 'img', 'aria-label': LOOKS.PIG.spoken({ pose }), 'data-die': dieAt(pile, position), 'data-face': pose },
        h('i', { style: `background-position: ${pictureAt(Object.keys(POSES).indexOf(pose) + (isTurned ? 6 : 0), 6, 4)}` }),
    );
}

const drawMark = (pile, position, looks = '') => drawOnBoard(pile, position, looks, 'carved', carved(`MARK_${pile.pieces[position].sign}`));

const drawChessman = (pile, position, looks = '') => drawOnBoard(pile, position, looks, 'carved', carved(`MAN_${pile.pieces[position].role}`));

function drawBlock(pile, position, looks = '') {
    const { number } = pile.pieces[position];

    return drawOnBoard(pile, position, looks, 'block', number && ['b', 'i'].map((side) => h(side, {}, `${number}`)));
}

// In the order of their columns in orbs.webp
export const DYES = ['RED', 'ORANGE', 'YELLOW', 'GREEN', 'BLUE', 'PURPLE', 'WHITE', 'BLACK'];

/** One that is not seen is under a lid. */
function drawOrb(pile, position, looks = '') {
    const { color, isMark } = pile.pieces[position] ?? {};

    return h('div', { class: `card man orb ${pile.kind} ${color ? '' : 'lid'} ${isMark ? 'mark' : ''} ${looks}`, style: `--dye: ${DYES.indexOf(color)}`, ...followed(pile, isMark ? `${color} mark` : color) });
}

// In the order of their columns in soldiers.svg, where the last is of a back, and of its rows, of which the lower half is of the armies whose low numbers are best
const ROLES = ['FLAG', 'SPY', 'SCOUT', 'MINER', 'SERGEANT', 'LIEUTENANT', 'CAPTAIN', 'MAJOR', 'COLONEL', 'GENERAL', 'MARSHAL', 'BOMB', 'CANNON', undefined];
const ARMIES = ['RED', 'BLUE', 'GREEN', 'YELLOW'];

function drawSoldier(pile, position, looks = '') {
    const { color, role, lowIsBest } = pile.pieces[position];
    const row = ARMIES.indexOf(color) + (lowIsBest ? ARMIES.length : 0);

    return h('div', { class: `card man soldier ${looks}`, style: `--role: ${ROLES.indexOf(role)}; --row: ${row}`, ...followed(pile, `${color} ${role}`) });
}

/** One that stands in a frame is clicked by its cell, and others for themselves. */
function drawPortrait(pile, position, looks = '', onclick = undefined) {
    const { person, frame = 'loose', isUp = true } = pile.pieces[position] ?? {};

    return h(onclick ? 'button' : 'div', { class: `card portrait ${frame} ${isUp ? '' : 'down'} ${looks}`, onclick, 'aria-label': onclick && 'face-down card' },
        person && h('span', {}, h('svg', { viewBox: '0 0 100 110' }, h('use', { href: `#FACE_${person}` })), h('b', {}, person.toLowerCase())),
        !(person && isUp) && h('i', {}, '?'),
    );
}

/** As the app's HeadshotFace. */
function drawHeadshot(pile, position, looks = '', onclick = undefined) {
    const { picture, name, aside, traits } = pile.pieces[position] ?? {};
    const isSpace = name && traits === undefined;
    const longest = Math.max(...(traits ?? '').split('\n').map(({ length }) => length));

    return h(onclick ? 'button' : 'div', { class: `card headshot ${isSpace ? 'space' : ''} ${name ? '' : 'faceless'} ${aside ? 'told' : ''} ${looks}`, onclick, 'aria-label': onclick && (name ?? 'face-down card') },
        h('i', { style: name && `--picture: ${pictureAt(picture, 5, 4)}` }, !name && h('b', {}, 'WHOSIT?')),
        name && h('div', {}, h('b', { style: `--size: ${Math.min(.14, 1.6 / name.length)}` }, name), aside && h('small', {}, isSpace ? aside : `(${aside})`)),
        traits && h('span', { style: `--size: ${Math.min(.09, 1.6 / longest)}` }, traits),
    );
}

const longestWord = (words) => Math.max(...words.split(' ').map(({ length }) => length));

/** What is on a page, as the app's: a heading, the last line of what leads up to its words, over a rule, and those from the left. */
function onPage({ lead = '', words }) {
    const lines = lead.split('\n');
    const title = lines.pop();

    return [
        ...lines.map((line) => h('small', {}, line)),
        h('b', { style: `--size: ${Math.min(.085, 1.25 / longestWord(title))}` }, title),
        h('div', { style: `--size: ${Math.min(.068, 1.32 / Math.sqrt(words.length))}` }, words.split('\n').map((line) => h('p', {}, line))),
    ];
}

/** As the app's PhraseFace. Those printed around a board come from no pile. */
function drawPhrase(pile, position, looks = '', onclick = undefined) {
    const phrase = pile.pieces[position];
    const said = phrase && LOOKS.PHRASE.spoken(phrase);
    const isPage = PAGES.includes(phrase?.paper);

    return h(onclick ? 'button' : 'div', { class: `card ${isPage ? `page ${phrase.paper}` : 'phrase'} ${phrase ? '' : 'faceless'} ${looks}`, onclick, 'aria-label': said ?? 'face-down card', ...(pile.place?.shade !== 'PRINTED' && followed(pile, said)) },
        isPage ? onPage(phrase) : phrase ? h('span', {}, phrase.lead && h('small', {}, phrase.lead), h('b', { style: `--size: ${Math.min(.25, 1.4 / longestWord(phrase.words))}` }, phrase.words)) : h('i', {}, '?'),
    );
}

/** One that is wide, likewise. */
function drawSlip(pile, position, looks = '', onclick = undefined) {
    if (!pile.pieces[position]?.words) return drawCard(pile, position, `slip ${looks}`, onclick);

    const { lead = '', words, paper } = pile.pieces[position];
    const said = LOOKS.SLIP.spoken(pile.pieces[position]);
    const isAmount = !words.includes(' ');

    // In marker, as the app's ScrawledFace
    const isScrawled = paper === 'RULED' || paper === 'INKED';
    const isFramed = FRAMED.includes(paper);
    const [first, rest] = isScrawled ? [Math.min(.075, 1.3 / lead.length), Math.min(.085, .56 / Math.sqrt(words.length))]
        : isFramed ? [.045, Math.min(.085, .62 / Math.sqrt(words.length))]
        : [isAmount ? Math.min(.15, 1.6 / lead.length) : Math.min(.095, 1.3 / lead.length), Math.min(isAmount ? .2 : .09, .6 / Math.sqrt(words.length))];

    return h(onclick ? 'button' : 'div', { class: `card slip ${paper} ${isFramed ? 'framed' : ''} ${looks}`, onclick, 'aria-label': said, ...followed(pile, said) },
        h('b', { style: `--size: ${first}` }, lead),
        h('span', { style: `--size: ${rest}` }, words),
    );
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

    const hangs = Boolean(sheetOf(picture)?.[5]);
    // Never by the time of day, since a page drawn again keeps its pieces, and they would jump. It swings as it changes (`jolt`) rather than go anywhere
    const sway = hangs ? `; --into: ${-(picture * 370 % 1900)}ms` : '';

    return h('div', { class: `card filling model ${pile.kind.toLowerCase()} ${hangs ? 'hangs' : ''} ${looks}`, role: 'img', 'aria-label': name, 'data-hangs': hangs ? dieAt(pile, position) : undefined, style: style + sway, ...held, ...(!hangs && followed(pile, name)) });
}

function drawToken(pile, position, looks = '', onclick = undefined) {
    return drawOnBoard(pile, position, looks, 'token', h('i', tokenSeen(pile.pieces[position], looks)), onclick);
}

/** As the app's SquareTileLook and HexTileLook. */
const drawFlatTile = (shape) => (pile, position, looks = '', onclick = undefined) => {
    const { picture, name, turn } = pile.pieces[position];

    return h(onclick ? 'button' : 'div', { class: `card ${shape} ${looks}`, onclick, 'aria-label': name, ...followed(pile, name) }, h('i', { style: tokenAt(picture, turn) }));
};

const sheetOf = (picture) => TOKENS.sheets[Math.floor(picture / TOKENS.room)];

/** How much of the width of its picture a piece is, which is how far apart those side by side stand. */
export const breadthOf = (piece) => (piece?.type === 'token' && sheetOf(piece.picture)?.[3]) || 1;

/** The card that a pile's pieces lie [on], as the app's `Spot.spots`: its picture, and where the piece at each place lies on it, as `Spots.at` has it. */
export function cardOf({ on }) {
    const { tall, space, middles } = (on && sheetOf(on.picture)?.[4]) ?? {};
    if (!middles) return undefined;

    const at = (place) => {
        const [across, down] = middles[Math.min(place, middles.length - 1)];
        return `left: ${(across - space / 2) * 100}%; top: ${(down - space / 2 / tall) * 100}%; --card: calc(100cqw * ${space})`;
    };
    return { picture: `${tokenAt(on.picture)}; aspect-ratio: 1 / ${tall}`, at };
}

/** As `Token.isSolid`. */
export const isSolid = (piece) => piece?.type === 'token' && TOKENS.solid.includes(piece.picture);

/** Where the picture of a token is on its sheet, and how far that is turned, which is not at all where the sheet has it from that side, as `Token.asSeen`. */
export function tokenAt(picture, turn = 0) {
    const side = TOKENS.turned[`${picture} ${turn}`];
    const [sheet, across, down] = sheetOf(picture);
    const place = sheetAt(sheet, (side ?? picture) % TOKENS.room, across, down);

    return turn && !side ? `${place}; rotate: ${turn}deg` : place;
}

// In the order of their columns in cars.webp, with the heads of pegs after them
const CARS = ['RED', 'BLUE', 'WHITE', 'GREEN', 'YELLOW', 'ORANGE', 'PINK_PEG', 'BLUE_PEG'];

// Where the holes in its roof are, as the app's CarFace has them
const HOLES = [.51, .667, .813].flatMap((down) => [.408, .585].map((across) => [across, down]));

function drawCar(pile, position, looks = '') {
    const { color, riders = [], heading = 0 } = pile.pieces[position];
    const picture = (name) => `background-position: ${pictureAt(CARS.indexOf(name), CARS.length, 1)}`;

    return drawOnBoard(pile, position, looks, 'car', h('i', { style: `${picture(color)}; rotate: ${heading}deg` },
        riders.slice(0, HOLES.length).map((rider, at) => h('i', { style: `${picture(`${rider}_PEG`)}; left: ${HOLES[at][0] * 100}%; top: ${HOLES[at][1] * 100}%` }))));
}

/** As the app's SpinnerLook. */
function drawSpinner(pile, position) {
    const { number, degrees = 165 - (number - 6) * 36, on = number } = pile.pieces[position];

    return h('div', { class: `card man spinner ${number ? '' : 'arrow'}`, role: 'img', 'aria-label': `spinner at ${on}`, 'data-die': dieAt(pile, position), 'data-face': on }, h('i', { style: `rotate: ${degrees}deg` }));
}

/** As the app's PictureCardLook. */
function drawPictureCard(pile, position, looks = '', onclick = undefined) {
    const { picture, name } = pile.pieces[position] ?? {};
    // A word to a line, to be read in a hand
    const words = name?.replace(' ', '\n').split('\n');

    return h(onclick ? 'button' : 'div', { class: `card pictureCard ${name ? '' : 'unseen'} ${looks}`, onclick, 'aria-label': name ?? 'face-down card', ...followed(pile, name) },
        name && [h('b', { style: `--size: ${Math.min(.19, 1.65 / Math.max(...words.map(({ length }) => length)))}` }, words.join('\n')), h('i', { style: `background-position: ${pictureAt(picture, 7, 4)}` })],
    );
}

/** As the app's BadgeLook. */
function drawBadge(pile, position, looks = '', onclick = undefined) {
    const { word, agent, picture, name } = pile.pieces[position];
    const letters = [...(word ?? '').toUpperCase()].reduce((sum, letter) => sum + ({ M: 1.3, W: 1.3, I: .5 }[letter] ?? 1), 0);

    return h(onclick ? 'button' : 'div', { class: `card badge ${agent ?? ''} ${looks}`, onclick, 'aria-label': LOOKS.BADGE.spoken(pile.pieces[position]), ...followed(pile, word ?? name) },
        word ? h('span', { style: `--size: ${Math.min(.18, 1.15 / letters)}` }, h('i', {}, word), h('b', {}, word)) : h('em', { class: 'picture', style: sheetAt('agents.svg', picture, 7, 1, PAST) }),
    );
}

/** A piece that looks like all others of its kind. */
const drawAlike = (name) => (pile, position, looks = '', onclick = undefined) =>
    h(onclick ? 'button' : 'div', { class: `card ${name} ${looks}`, onclick, 'aria-label': `${name} ${position + 1} of ${pile.pieces.length}`, ...followed(pile, name) }, carved(name.toUpperCase()));

// As many as the app's LetterTileFace has
const WOODS = 4;

/** As the app's LetterTileFace, of wood or plastic. On a board, its cell is clicked for it. */
function drawLetterTile(pile, position, looks = '', onclick = undefined) {
    const { letter, points } = pile.pieces[position] ?? {};
    const made = pile.kind === 'IVORY_TILE' ? 'ivory' : `wood-${(letter?.charCodeAt(0) ?? 0) % WOODS} ${points ? '' : 'blank'}`;

    return h(onclick ? 'button' : 'div', { class: `card man letter-tile ${made} ${looks}`, onclick, 'aria-label': LOOKS[pile.kind].spoken(pile.pieces[position]), ...followed(pile, letter) },
        letter && h('b', {}, letter), points > 0 && h('small', {}, `${points}`),
    );
}

// In the order of the rows of springdiscs.webp, as the app's DiscSheet has them, with the color of each size
const DISC_SIZES = { SMALL: 'yellow', MEDIUM: 'blue', LARGE: 'red' };

function drawDisc(pile, position, looks = '') {
    const { size } = pile.pieces[position];

    return h('div', { class: `card man disc ${looks}`, style: `--size: ${Object.keys(DISC_SIZES).indexOf(size)}`, ...followed(pile, size) });
}

const drawCasinoChip = (pile, position, looks = '', onclick = undefined) =>
    h(onclick ? 'button' : 'div', { class: `card man casino-chip ${looks}`, onclick, 'aria-label': LOOKS.CASINO_CHIP.spoken(pile.pieces[position]) }, drawChips([pile.pieces[position].worth], pile.pieces[position].worth));

const drawBag = (pile, position, looks = '', onclick = undefined) =>
    h(onclick ? 'button' : 'div', { class: `card bag ${looks}`, onclick, 'aria-label': LOOKS.BAG.spoken(), ...followed(pile) }, carved('BAG'));

const drawPouch = (pile, position, looks = '', onclick = undefined) =>
    h(onclick ? 'button' : 'div', { class: `card pouch ${looks}`, onclick, 'aria-label': LOOKS.POUCH.spoken(), ...followed(pile) });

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
    CARD: { draw: drawCard, pile: '', isCard: true, aspect: 1.4, pick: 'Pick cards', isSorted: true, spoken: (card) => card.name ?? spokenPrint(card) ?? (card.words ? LOOKS.PHRASE.spoken(card) : 'card') },
    WIDE_CARD: { draw: drawCard, pile: 'broads', isCard: true, aspect: 1 / 1.4, cell: 1.4, pick: 'Pick cards', spoken: ({ name }) => name },
    DEED: { draw: drawDeed, pile: 'deeds', isCard: true, aspect: 1.14, pick: 'Pick cards', spoken: ({ property, isMortgaged }) => [DEEDS[property].title, DEEDS[property].group.replace('_', ' ').toLowerCase(), isMortgaged && 'mortgaged'].filter(Boolean).join(', ') },
    DIE: { draw: drawTableDie, pile: 'dice', pick: 'Pick a die', spoken: ({ face }) => `${face}` },
    DOMINO: { draw: drawDomino, pile: 'racked dominoes', aspect: 2, pick: 'Pick a tile', isRacked: true, spoken: ({ first, second }) => `domino with ${first} and ${second}` },
    NUMBER_TILE: { draw: drawNumberTile, pile: 'racked', pick: 'Pick a tile', isSorted: true, isRacked: true, spoken: ({ color, number }) => `${color.toLowerCase()} ${number ?? 'joker'}` },
    MAHJONG_TILE: { draw: drawMahjongTile, pile: 'racked mahjongs', aspect: 4 / 3, isThick: true, pick: 'Pick a tile', isSorted: true, isRacked: true, spoken: mahjongName },
    TRIOMINO: { draw: drawTriomino, pile: 'racked triominoes', pick: 'Pick a tile', isRacked: true, spoken: ({ first, second, third }) => `${first}-${second}-${third}` },
    CHECKER: { draw: drawChecker, pile: '', pick: 'Click a checker', turn: 'Click the ones to flip', spoken: ({ color, crowned, under }) => [color, crowned && 'king', under && 'disc'].filter(Boolean).join(' ') },
    MARK: { draw: drawMark, pile: '', spoken: ({ sign }) => sign },
    CHESSMAN: { draw: drawChessman, pile: '', isInSquare: true, pick: 'Click a piece', spoken: ({ color, role }) => `${color} ${role}` },
    BLOCK: { draw: drawBlock, pile: '', pick: 'Click a block', spoken: ({ color, isTall, number }) => `${isTall ? 'tall ' : ''}${{ WHITE: 'light', BLACK: 'dark' }[color] ?? color.toLowerCase()} block${number ? ` numbered ${number}` : ''}` },
    FLAP: { draw: drawFlap, pile: '', turn: 'Click tiles to flip them', spoken: ({ isUp }) => (isUp ? 'up' : 'shut') },
    PORTRAIT: { draw: drawPortrait, pile: '', pick: 'Click a face', spoken: ({ person, isUp = true }) => (isUp ? person.toLowerCase() : 'flipped down') },
    TRAY: { draw: drawPortrait, pile: 'behind', isOne: true, spoken: () => 'face-down card' },
    HEADSHOT: { draw: drawHeadshot, pile: '', isCard: true, pick: 'Click a face', spoken: ({ name }) => name },
    PHRASE: { draw: drawPhrase, pile: 'phrases', isCard: true, aspect: 1.15, pick: 'Pick a card', spoken: ({ lead = '', words }) => `${lead} ${words}`.trim() },
    SLIP: { draw: drawSlip, pile: 'slips', isCard: true, aspect: .6, pick: 'Pick a card', spoken: (card) => spokenPrint(card) ?? LOOKS.PHRASE.spoken(card) },
    CAR: { draw: drawCar, pile: '', pick: 'Click a piece', spoken: ({ color }) => `${color} car` },
    SPINNER: { draw: drawSpinner, pile: '', isBuiltIn: true, spoken: ({ number, on = number }) => `at ${on}` },
    TOKEN: { draw: drawToken, pile: '', isRound: true, pick: 'Click a piece', spoken: ({ name }) => name },
    BALL: { draw: drawToken, pile: '', isRound: true, pick: 'Click a piece', turn: 'Click the ones to roll', spoken: ({ name }) => name },
    PART: { draw: drawToken, pile: '', isRound: true, pick: 'Click a piece', spoken: ({ name }) => name },
    SQUARE_TILE: { draw: drawFlatTile('square-tile'), pile: '', isCard: true, pick: 'Pick a tile', spoken: ({ name }) => name },
    HEX_TILE: { draw: drawFlatTile('hex-tile'), pile: '', aspect: 256 / 208, cell: 128 / 208, isThick: true, isMeshed: true, pick: 'Pick a tile', spoken: ({ name }) => name },
    MODEL: { draw: drawModel, pile: '', pick: 'Click a piece', spoken: ({ name }) => name },
    PICTURE_CARD: { draw: drawPictureCard, pile: 'pictureCards', isCard: true, aspect: 1.5, pick: 'Pick a card', spoken: ({ name }) => name },
    BADGE: { draw: drawBadge, pile: 'badges', isCard: true, aspect: .64, pick: 'Pick a card', spoken: ({ word, agent, name }) => [word ?? name, agent?.toLowerCase()].filter(Boolean).join(', ') },
    COIN: { draw: drawAlike('coin'), pile: 'coins', spoken: () => 'coin' },
    SPOON: { draw: drawAlike('spoon'), pile: 'spoons', spoken: () => 'spoon' },
    GEM: { ...ORB, spoken: ({ color }) => `${color} stone` },
    MARBLE: { ...ORB, spoken: ({ color }) => `${color} marble` },
    OPAQUE_MARBLE: { ...ORB, spoken: ({ color }) => `${color} marble` },
    PIN: { ...ORB, spoken: ({ color }) => `${color} peg` },
    STONE: { ...ORB, spoken: ({ color, isMark }) => `${color} ${isMark ? 'mark' : 'stone'}` },
    CHIP: { ...ORB, spoken: ({ color }) => `${color} chip` },
    DISC: { draw: drawDisc, pile: '', pick: 'Click a piece', spoken: ({ size }) => `${DISC_SIZES[size]} piece` },
    CASINO_CHIP: { draw: drawCasinoChip, pile: '', aspect: 1 + THICK, isThick: true, pick: 'Pick a chip', spoken: ({ worth }) => `$${worth.toLocaleString('en-US')} chip` },
    SOLDIER: { draw: drawSoldier, pile: 'soldiers', isInSquare: true, pick: 'Click a piece', spoken: ({ color, role = 'piece' }) => `${color} ${role}` },
    PIG: { draw: drawPig, pile: 'dice', spoken: ({ pose }) => `pig: ${POSES[pose]}` },
    PANEL: { draw: drawPanel, pile: '', pick: 'Click one', spoken: spokenPanel },
    WHEEL: { draw: (pile, position, looks) => drawPrizeWheel(pile, position, looks, dieAt(pile, position)), pile: '', spoken: ({ wedges, stop = 0 }) => `at ${wedges[stop].words}${wedges[stop].token ? ` with ${wedges[stop].token}` : ''}` },
    PROP: { draw: (pile, position, looks) => drawProp(pile, position, looks, dieAt(pile, position)), pile: '', isBuiltIn: true, spoken: spokenProp },
    // Drawn whole where it is not on its board
    CONTRAPTION: { draw: contraptionOn, over: contraptionOver, pile: '', isBuiltIn: true, isToy: true, spoken: ({ built = 0 }) => `${built} parts` },
    SECTION: { draw: drawModel, pile: '', aspect: 1, isBuiltIn: true, spoken: ({ name }) => name },
    KEY: { draw: drawModel, pile: '', aspect: 1, isBuiltIn: true, spoken: ({ name }) => name },
    INK: { draw: drawInk, pile: '', spoken: ({ type, letters }) => (type === 'initial' ? letters : type) },
    // Drawn by its board
    PEG: { pile: '' },
    POND: { pile: '' },
    TUBE: { pile: '' },
    SPRING_TRAY: { pile: '' },
    DESK: { pile: '' },
    YARD: { pile: '' },
    RING: { pile: '' },
    MAZE: { pile: '' },
    ALLEY: { pile: '' },
    ICE_TRAY: { pile: '' },
    TISSUE_HOOP: { pile: '' },
    FINGER_SPOTS: { pile: '' },
    MAT: { pile: '' },
    LENSES: { pile: '' },
    MONKEYS: { pile: '' },
    BLOCK_TOWER: { pile: '' },
    HOOPS: { pile: '' },
    LANE: { pile: '' },
    POOL_TABLE: { pile: '' }, POCKET_BOARD: { pile: '' },
    FILINGS: { pile: '' },
    TILING: { pile: '' },
    QUILTING: { pile: '' },
    FORM: { pile: '' },
    PAPER: { pile: '' },
    PAD: { pile: '' },
    WORD_CARD: { pile: '' },
    STRIP: { pile: '', pick: 'Pick one' },
    LETTER_DIE: { pile: '' },
    LETTER_TILE: { draw: drawLetterTile, pile: 'racked wooden', pick: 'Pick a tile', isRacked: true, isShuffled: true, spoken: (tile) => (!tile ? 'hidden tile' : tile.letter ? `${tile.letter} for ${tile.points}` : 'blank tile') },
    IVORY_TILE: { draw: drawLetterTile, pile: 'racked wooden ivories', aspect: 1, pick: 'Pick a tile', isRacked: true, isShuffled: true, spoken: (tile) => tile?.letter ?? 'hidden tile' },
    BAG: { draw: drawBag, pile: 'bags', spoken: () => 'bag of tiles' },
    POUCH: { draw: drawPouch, pile: 'pouches', spoken: () => 'pouch of tiles' },
};

export const lookOf = ({ kind = 'CARD' }) => LOOKS[kind];

/** As the app's `Spot` has them: whether a hand can be shuffled, and whether it is in the order its player keeps it in. */
export const isShuffled = (pile) => lookOf(pile).isShuffled || (lookOf(pile) === LOOKS.CARD && SHUFFLED.includes(deckOf(pile)));
export const isKept = (pile) => lookOf(pile).isRacked || isShuffled(pile);

export function drawPiece(pile, position, looks = '', ...how) {
    const piece = lookOf(pile).draw(pile, position, `${looks} ${pile.faded?.includes(position) ? 'dim' : ''} ${pile.sideways?.includes(position) ? 'sideways' : ''}`, ...how);
    piece.dataset.position = position;
    // Safari on an iPhone tells the window of a click only on what has a listener of its own, as a goal to turn over or a card that is to shake
    if (piece.matches('div.card:is([data-print], .dim)')) piece.onclick ??= () => {};

    return piece;
}
