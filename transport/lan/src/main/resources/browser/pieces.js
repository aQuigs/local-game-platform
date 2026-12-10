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

const rank = (card) => Object.keys(RANKS).indexOf(card?.rank);
const suit = (card) => Object.keys(SUITS).indexOf(card?.suit);
const isJoker = (card) => card?.rank === 'JOKER';

// What a hand is sorted by
const height = (card, acesLow) => (acesLow && card?.rank === 'ACE' ? -1 : rank(card));
export const ORDERS = { rank: (card, acesLow) => height(card, acesLow) * 4 + suit(card), suit: (card, acesLow) => (isJoker(card) ? 52 : 0) + suit(card) * 13 + height(card, acesLow) };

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

export function drawCard(pile, position, looks = '', onclick = undefined, faces = document.documentElement.dataset.faces) {
    const card = pile.pieces[position];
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

function drawFlap(pile, position) {
    const { number, isUp } = pile.pieces[position];

    return h('div', { class: `card flap ${isUp ? '' : 'shut'}` }, `${number}`);
}

// In the order of their columns in pigs.webp
const POSES = { DOT: 'dot up', PLAIN: 'dot down', RAZORBACK: 'razorback', TROTTER: 'trotter', SNOUTER: 'snouter', JOWLER: 'leaning jowler' };

/** Where in pigs.webp a picture is. */
export const pictureAt = (column, row) => `${column * 20}% ${row * 100 / 3}%`;

function drawPig(pile, position) {
    const { pose, isTurned, isTouching } = pile.pieces[position];
    const looks = [isTurned && 'turned', isTouching && 'touching', pile.faded?.includes(position) && 'dim'].filter(Boolean).join(' ');

    return h('div', { class: `card pig ${looks}`, role: 'img', 'aria-label': `pig: ${POSES[pose]}`, 'data-die': dieAt(pile, position), 'data-face': pose },
        h('i', { style: `background-position: ${pictureAt(Object.keys(POSES).indexOf(pose), isTurned ? 1 : 0)}` }),
    );
}

// How each kind of piece is shown, as the app's `PieceLook` has it, and how style.css knows a pile of them
export const LOOKS = {
    CARD: { called: 'Cards', draw: drawCard, pile: '', pick: 'Pick cards', isSorted: true },
    DIE: { called: 'Dice', draw: drawTableDie, pile: 'dice', isRolled: true },
    DOMINO: { called: 'Dominoes', draw: drawDomino, pile: 'dominoes', pick: 'Pick a tile' },
    CHECKER: { called: 'Board', draw: drawChecker, pile: '', pick: 'Click a checker' },
    FLAP: { called: 'Tiles', draw: drawFlap, pile: '', turn: 'Click tiles to flip them' },
    PIG: { called: 'Dice', draw: drawPig, pile: 'dice', isRolled: true },
};

export const lookOf = ({ kind = 'CARD' }) => LOOKS[kind];

export const drawPiece = (pile, ...how) => lookOf(pile).draw(pile, ...how);
