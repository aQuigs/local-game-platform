import { h } from './dom.js';
import { keyOf } from './offer.js';

// Both in the order a hand is sorted by: suits black and red by turns, to be told apart. The last character asks for the suit as plain type and not as an emoji
const SUITS = { CLUBS: '♣︎', DIAMONDS: '♦︎', SPADES: '♠︎', HEARTS: '♥︎' };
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

const rank = (card) => (isDeed(card) ? Object.keys(PROPERTIES).indexOf(card.property) : Object.keys(RANKS).indexOf(card?.rank));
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
    REVERSE: { says: 'reverse' },
    WILD: { says: 'wild' },
    WILD_DRAW: { says: 'wild +', counts: true },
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
const height = ({ sign, number = 0 }) => Object.keys(SIGNS).indexOf(sign) * 100 + number;
const colorOf = ({ color }) => (color ? COLORS.indexOf(color) : COLORS.length);

// As the app's DeedGroup and Property, which is also the order a hand is sorted by
const DEEDS = {
    BROWN: { MEDITERRANEAN: 'Mediterranean Avenue', BALTIC: 'Baltic Avenue' },
    LIGHT_BLUE: { ORIENTAL: 'Oriental Avenue', VERMONT: 'Vermont Avenue', CONNECTICUT: 'Connecticut Avenue' },
    PINK: { ST_CHARLES: 'St. Charles Place', STATES: 'States Avenue', VIRGINIA: 'Virginia Avenue' },
    ORANGE: { ST_JAMES: 'St. James Place', TENNESSEE: 'Tennessee Avenue', NEW_YORK: 'New York Avenue' },
    RED: { KENTUCKY: 'Kentucky Avenue', INDIANA: 'Indiana Avenue', ILLINOIS: 'Illinois Avenue' },
    YELLOW: { ATLANTIC: 'Atlantic Avenue', VENTNOR: 'Ventnor Avenue', MARVIN_GARDENS: 'Marvin Gardens' },
    GREEN: { PACIFIC: 'Pacific Avenue', NORTH_CAROLINA: 'North Carolina Avenue', PENNSYLVANIA: 'Pennsylvania Avenue' },
    DARK_BLUE: { PARK_PLACE: 'Park Place', BOARDWALK: 'Boardwalk' },
    RAILROAD: { READING: 'Reading Railroad', PENNSYLVANIA_RAILROAD: 'Pennsylvania Railroad', B_AND_O: 'B. & O. Railroad', SHORT_LINE: 'Short Line' },
    UTILITY: { ELECTRIC: 'Electric Company', WATER_WORKS: 'Water Works' },
};
const PROPERTIES = Object.assign({}, ...Object.values(DEEDS));

const isDeed = (card) => card?.type === 'deed';

// What a hand is sorted by
export const ORDERS = {
    rank: (card) => (isColored(card) ? height(card) * 5 + colorOf(card) : rank(card) * 4 + suit(card)),
    suit: (card) => (isColored(card) ? colorOf(card) * 10000 + height(card) : (isJoker(card) ? 52 : 0) + suit(card) * 13 + rank(card)),
};

/** What a hand can be sorted by, as its player would say it, if there is any choice. */
export const orderWords = (hand) => (hand.pieces.some(isDeed) ? undefined : hand.pieces.some(isColored) ? { rank: 'number', suit: 'color' } : { rank: 'rank', suit: 'suit' });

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

    const [sides, middle] = SPOTS[card.rank] ?? [[], []];
    const column = (across, down) => down.map((at) => h('span', { class: `spot ${at > 1 / 2 ? 'down' : ''} ${card.rank}`, style: `left: ${across}%; top: ${50 + 68 * (at - 1 / 2)}%` }, symbol));
    const half = (turn) => h('use', { href: `#${card.rank}_${card.suit}`, transform: `rotate(${turn} 650 1000)` });

    return [
        PICTURED.includes(card.rank) && h('svg', { class: 'picture court', viewBox: '0 0 1300 2000', preserveAspectRatio: 'none' }, half(0), half(180)),
        column(33, sides), column(50, middle), column(67, sides),
        corner(''), corner('turned'),
    ].flat();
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
export function drawDie(face, looks = '', { onclick, pressed, place } = {}) {
    // By which its roll is shown
    const rolled = { 'data-die': place, 'data-face': place && face };

    return h(onclick ? 'button' : 'div', { class: `card die ${face ? '' : 'back'} ${looks}`, onclick, 'aria-label': face ? `die showing ${face}` : 'hidden die', 'aria-pressed': pressed, ...rolled },
        face ? drawSpots(face) : '?',
    );
}

/** By which a piece's flight from pile to pile is followed, and known at both ends if its `face` is seen. */
const followed = (pile, face) => ({ 'data-pile': keyOf(pile.id), 'data-count': pile.pieces.length, 'data-face': face ?? undefined });

/** Of a deck other than of playing cards, drawn with what the app's `symbolsOf` names. */
function drawDeckCard(pile, card, looks, onclick) {
    const { deck } = document.documentElement.dataset;
    const { sign = 'BACK', number = 0, color = '' } = card ?? {};
    const { says, counts } = SIGNS[sign] ?? {};
    const name = card ? `${color.toLowerCase()} ${says}${counts ? number : ''}`.trim() : 'face-down card';

    return h(onclick ? 'button' : 'div', { class: `card printed ${color} ${looks}`, onclick, 'aria-label': name, ...followed(pile, card && name) },
        picture(`${deck}_${sign}${counts ? `_${number}` : ''}${color && sign.startsWith('WILD') ? '_NAMED' : ''}`),
        color && picture(`${deck}_${color}`),
    );
}

/** As the app's DeedFace. */
function drawDeed(pile, { property }, looks, onclick) {
    const [group] = Object.entries(DEEDS).find(([, deeds]) => property in deeds);
    const title = PROPERTIES[property];
    const word = group.replace('_', ' ').toLowerCase();
    const longest = Math.max(...title.split(' ').map((part) => part.length));

    return h(onclick ? 'button' : 'div', { class: `card deed ${group} ${looks}`, onclick, 'aria-label': `${title}, ${word}`, ...followed(pile, title) },
        h('b', {}, word),
        h('span', { style: `font-size: ${Math.min(0.61, 4.7 / longest)}em` }, title),
    );
}

export function drawCard(pile, position, looks = '', onclick = undefined, faces = document.documentElement.dataset.faces) {
    const card = pile.pieces[position];
    if (document.documentElement.dataset.deck) return drawDeckCard(pile, card, looks, onclick);
    if (isDeed(card)) return drawDeed(pile, card, looks, onclick);

    const joker = isJoker(card);
    const traditional = faces === 'TRADITIONAL';
    const symbol = card && !joker && SUITS[card.suit];
    const corner = (turned) => h('span', { class: `corner ${turned}` }, RANKS[card.rank], symbol && h('i', {}, symbol));
    const color = !card ? 'back' : card.suit === 'HEARTS' || card.suit === 'DIAMONDS' ? 'red' : '';
    const name = !card ? 'face-down card' : joker ? `${color || 'black'} joker` : `${card.rank} of ${card.suit}`.toLowerCase();

    return h(onclick ? 'button' : 'div', { class: `card ${color} ${traditional ? 'traditional' : ''} ${looks}`, onclick, 'aria-label': name, ...followed(pile, card && name) },
        card && (traditional ? traditionalFace : storybookFace)(card, symbol, corner),
    );
}

const drawTableDie = (pile, position, looks = '', onclick = undefined) =>
    drawDie(pile.pieces[position]?.face, `${looks} ${pile.faded?.includes(position) ? 'dim' : ''}`, { onclick, pressed: onclick && `${looks === 'picked'}`, place: dieAt(pile, position) });

function drawDomino(pile, position, looks = '', onclick = undefined) {
    const tile = pile.pieces[position];
    const halves = tile && [tile.first, tile.second];

    return h(onclick ? 'button' : 'div', { class: `card domino ${tile ? '' : 'back'} ${looks}`, onclick, 'aria-label': tile ? `domino with ${halves.join(' and ')}` : 'hidden domino', ...followed(pile, tile && [...halves].sort().join('-')) },
        halves?.map((half) => h('span', { class: `half of-${half}` }, drawSpots(half))),
    );
}

function drawChecker(pile, position, looks = '') {
    const { color } = pile.pieces[position];

    return h('div', { class: `card checker ${color} ${looks}`, ...followed(pile, color) });
}

// How each kind of piece is shown, as the app's `PieceLook` has it, and how style.css knows a pile of them
export const LOOKS = {
    CARD: { called: 'Cards', draw: drawCard, pile: '', pick: 'Pick cards', isSorted: true },
    DIE: { called: 'Dice', draw: drawTableDie, pile: 'dice', isRolled: true },
    DOMINO: { called: 'Dominoes', draw: drawDomino, pile: 'dominoes', pick: 'Pick a tile' },
    CHECKER: { called: 'Board', draw: drawChecker, pile: '', pick: 'Click a checker' },
};

export const lookOf = ({ kind = 'CARD' }) => LOOKS[kind];

export const drawPiece = (pile, ...how) => lookOf(pile).draw(pile, ...how);
