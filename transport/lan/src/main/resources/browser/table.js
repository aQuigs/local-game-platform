import { h } from './dom.js';
import { isNamed, keyOf } from './offer.js';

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

const PLACES = ['1st', '2nd', '3rd'];

// How far apart the cards of a row lie in the crowded middle of the table, in card widths, as in style.css
const CLOSE = .45;

// A hand whose cards are not seen is drawn as at most this many backs
const FAN = 3;

// At most this many chips of a bet are drawn, as in the app
const CHIPS = 10;

// How the upper of two fives lies on the lower by how many marks of it show, as the app's ScoreCards has it: so far right and down, and turned
const COVERS = [[0, 0, 0], [.225, .135, 30], [0, .26, 90], [0, .74, 90], [.7, .74, 90], [.8, 0, 0]];
const FIVE = 5;

// How far off its pile's middle each card of a heap lies, in card widths, as in the app's TablePlan, and the room they take
const LEANS = [.1, -.3, .3, -.1];
const HEAP = 1.9;
const lean = (pile, position) => (pile.layout === 'HEAP' && position !== undefined ? `--lean: ${LEANS[position % LEANS.length]}` : undefined);

// Which way one pile lies from another: so far to the right and so far down
const DIRECTIONS = { UP: [0, -1], UP_RIGHT: [1, -1], RIGHT: [1, 0], DOWN_RIGHT: [1, 1], DOWN: [0, 1], DOWN_LEFT: [-1, 1], LEFT: [-1, 0], UP_LEFT: [-1, -1] };

// How tall a card is, how much of one shows from under the next in a pile around another, and how far that pile is from it, in card widths
const ASPECT = 1.4;
const PEEK = .36;
const APART = .12;

// Piles around another are squeezed before their cards are narrower than this many pixels, but no shorter than so many cards
const READABLE = 40;
const SHORTEST = 3;

const rank = (card) => Object.keys(RANKS).indexOf(card?.rank);
const suit = (card) => Object.keys(SUITS).indexOf(card?.suit);
const isJoker = (card) => card?.rank === 'JOKER';
const ORDERS = { rank: (card) => rank(card) * 4 + suit(card), suit: (card) => (isJoker(card) ? 52 : 0) + suit(card) * 13 + rank(card) };
const isHand = (pile) => pile.layout === 'SPREAD' && pile.id.seat !== undefined;
const placeOf = (pile) => pile.place?.type ?? 'seat';
const listed = (names, type) => new Intl.ListFormat('en', { type }).format(names);

/** Which of a row's cards lies in each place along it, with none where one has left a gap. */
function alongRow(positions, gaps = []) {
    const left = [...positions];

    return Array.from({ length: positions.length + gaps.length }, (_, place) => (gaps.includes(place) ? undefined : left.shift()));
}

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

export function drawSpots(face) {
    const pair = (x, y) => [[x, y], [-x, -y]];
    const spots = [face % 2 ? [[0, 0]] : [], face >= 2 ? pair(1, -1) : [], face >= 4 ? pair(1, 1) : [], face === 6 ? pair(1, 0) : []].flat();

    return spots.map(([x, y]) => h('span', { class: 'dot', style: `left: ${50 + 26 * x}%; top: ${50 + 26 * y}%` }));
}

/** A die that shows `face`, or with none one whose face is not seen. One to choose says whether it is `pressed`, and one on the table its `place` there. */
function drawDie(face, looks = '', { onclick, pressed, place } = {}) {
    // By which its roll is shown
    const rolled = { 'data-die': place, 'data-face': place && face };

    return h(onclick ? 'button' : 'div', { class: `card die ${face ? '' : 'back'} ${looks}`, onclick, 'aria-label': face ? `die showing ${face}` : 'hidden die', 'aria-pressed': pressed, ...rolled },
        face ? drawSpots(face) : '?',
    );
}

function drawCard(pile, position, looks = '', onclick = undefined, faces = document.documentElement.dataset.faces) {
    const card = pile.cards[position];
    if (pile.kind === 'DIE') return drawDie(card?.face, `${looks} ${pile.faded?.includes(position) ? 'dim' : ''}`, { onclick, pressed: onclick && `${looks === 'picked'}`, place: dieAt(pile, position) });

    const joker = isJoker(card);
    const traditional = faces === 'TRADITIONAL';
    const symbol = card && !joker && SUITS[card.suit];
    const corner = (turned) => h('span', { class: `corner ${turned}` }, RANKS[card.rank], symbol && h('i', {}, symbol));
    const color = !card ? 'back' : card.suit === 'HEARTS' || card.suit === 'DIAMONDS' ? 'red' : '';
    const name = !card ? 'face-down card' : joker ? `${color || 'black'} joker` : `${card.rank} of ${card.suit}`.toLowerCase();

    // By which its flight from pile to pile is followed
    const followed = { 'data-pile': keyOf(pile.id), 'data-count': pile.cards.length, 'data-face': card ? name : undefined };

    return h(onclick ? 'button' : 'div', { class: `card ${color} ${traditional ? 'traditional' : ''} ${looks}`, onclick, 'aria-label': name, ...followed },
        card && (traditional ? traditionalFace : storybookFace)(card, symbol, corner),
    );
}

/** A side's points, on two fives, over what it is called. */
function scoreCards({ side, points }, called) {
    const shown = Math.min(Math.max(points, 0), 2 * FIVE);
    const [right, down, turn] = COVERS[shown > FIVE ? shown - FIVE : shown];
    const [under, over] = (side.includes(0) ? ['DIAMONDS', 'HEARTS'] : ['CLUBS', 'SPADES']).map((suit) => ({ rank: 'FIVE', suit }));
    const pile = { id: { name: `score ${called}` }, cards: [under, shown > FIVE ? over : null] };
    const five = (position, part, turned) =>
        h('div', { style: `--x: ${right * part}; --y: ${down * part}; --turn: ${turned}` }, drawCard(pile, position, '', undefined, 'TRADITIONAL'));

    return h('div', { class: 'score' }, h('div', { class: 'fives', 'aria-hidden': 'true' }, five(0, -.5, 0), five(1, .5, turn)), h('small', {}, `${called} ${points}`));
}

const emptyPlace = (looks = '', onclick = undefined) => h(onclick ? 'button' : 'div', { class: `card empty ${looks}`, onclick, 'aria-label': 'empty place' });

/** How a pile around another lies, in card widths from its middle. The app's `Spoke` has why each thing is as it is. */
function spoke({ cards, place }, most) {
    const [right, down] = DIRECTIONS[place.direction];
    const [x, y] = [right, down].map((part) => part / Math.hypot(right, down));
    const length = ASPECT + PEEK * (Math.max(Math.min(cards.length, most), 1) - 1);
    const start = !right ? ASPECT / 2 + APART : !down ? .5 + APART : .5 + Math.SQRT2 * (.5 + APART);
    const middle = start + length / 2;

    return {
        x: x * middle,
        y: y * middle,
        turn: Math.atan2(x, -y) * 180 / Math.PI - 180,
        width: Math.abs(y) + Math.abs(x) * length,
        height: Math.abs(x) + Math.abs(y) * length,
        step: (length - ASPECT - PEEK) / Math.max(cards.length - 2, 1),
    };
}

/** How a pile and those `around` it lie, none longer than `most` cards make it, and the room that takes. */
function laid(around, most) {
    const lies = [{ x: 0, y: 0, turn: 0, width: 1, height: ASPECT }, ...around.map((pile) => spoke(pile, most))];
    const reach = (way) => Math.max(...lies.map(way));

    return { lies, room: { left: reach(({ x, width }) => width / 2 - x), right: reach(({ x, width }) => width / 2 + x), up: reach(({ y, height }) => height / 2 - y), down: reach(({ y, height }) => height / 2 + y) } };
}

/** Whether there is room for cards that can be read, as style.css has it. */
const isReadable = ({ room: { left, right, up, down } }) => Math.min((innerWidth - 40) / (left + right), (.71 * innerHeight - 250) / (up + down)) >= READABLE;

/** Any card game's table, with this seat nearest and the others across from it, and its hand sorted by `order`. */
export function table({ place, showing, returning }, offer, order, act) {
    const { view } = showing;
    const seats = place.players.map((name, seat) => ({ seat, name, toAct: showing.toAct.includes(seat), away: place.away?.includes(seat) }));
    const near = seats[place.seat];
    const far = [...seats.slice(place.seat + 1), ...seats.slice(0, place.seat)];
    const covers = new Map(view.piles.filter((pile) => placeOf(pile) === 'over').map((pile) => [keyOf(pile.place.pile), pile]));
    const hand = view.piles.find((pile) => isHand(pile) && pile.id.seat === near.seat);

    const pilesOf = (seat, where) => view.piles.filter((pile) => pile.id.seat === seat && pile.layout !== 'ASIDE' && pile !== hand && where.includes(placeOf(pile)));

    const pileAt = (id) => view.piles.find((pile) => keyOf(pile.id) === keyOf(id));

    /** How a card of a pile looks and what clicking it does. A pile that a pick can go to is clicked for that, even one to pick from. */
    function touch(pile, position) {
        const key = keyOf(pile.id);
        const move = offer.touches.get(key);

        if (move) return ['whole can', () => act.play(move)];
        if (offer.lifts.has(key)) return [offer.pick?.from === key ? 'whole picked' : 'whole can', () => act.lift(key)];
        if (!offer.sources.has(key)) return [];

        const looks = offer.isPicked(key, position) ? 'picked' : offer.canPlay(key, position) ? 'can' : 'dim';
        return [looks, offer.canTouch(key, position) ? () => act.touch(key, position) : undefined];
    }

    /** A pile where it lies, under any that lies over it. */
    function spot(pile) {
        const over = covers.get(keyOf(pile.id));
        // With nothing yet over it, it is clicked for both
        const clicked = over?.cards.length === 0 && offer.touches.has(keyOf(over.id)) ? over : pile;
        if (!pile.cards.length && placeOf(pile) === 'middle' && !touch(clicked).length) return null;

        const stacked = pile.layout === 'STACK';
        const fanned = isHand(pile) && pile !== hand && pile.cards.every((card) => !card);
        const by = (position) => ORDERS[order](pile.cards[position]);
        const all = [...pile.cards.keys()];
        const shown = stacked ? all.slice(-1) : pile.layout === 'HEAP' ? all.slice(-LEANS.length) : fanned ? all.slice(0, FAN) : isHand(pile) ? all.sort((a, b) => by(a) - by(b)) : all;
        const lower = alongRow(shown, pile.gaps);
        const upper = over ? alongRow([...over.cards.keys()], over.gaps) : [];
        const slots = Array.from({ length: Math.max(lower.length, upper.length, 1) }, (_, place) => h('div', { class: 'slot', 'data-place': place, style: lean(pile, lower[place]) },
            lower[place] !== undefined ? drawCard(pile, lower[place], ...touch(clicked, lower[place])) : !pile.gaps?.includes(place) && emptyPlace(...touch(clicked)),
            upper[place] !== undefined && drawCard(over, upper[place], ...touch(over, upper[place])),
        ));

        const dice = pile.kind === 'DIE';

        return h('div', { class: `pile ${pile.layout.toLowerCase()} ${dice ? 'dice' : ''} ${fanned ? 'fanned' : ''} ${over ? 'covered' : ''}` },
            h('div', { class: `cards ${pile.cards.length > 1 && !dice ? 'deep' : ''}` }, dice && stacked && pile.cards.length > 0 && h('strong', {}, `${pile.cards.length} ×`), slots),
            (isNamed(pile) || (fanned && pile.label)) && h('small', {}, dice ? pile.label : `${pile.label} ${pile.cards.length || ''}`),
            pile.chips?.length && h('div', { class: 'chips' }, pile.chips.slice(0, CHIPS).map((worth) => h('div', { class: `chip of-${worth}` }))),
        );
    }

    /** A pile with those around it, if any. */
    function wheel(pile) {
        const around = view.piles.filter((other) => placeOf(other) === 'around' && keyOf(other.place.pile) === keyOf(pile.id));
        if (!around.length) return spot(pile);

        let most = Math.max(...around.map(({ cards }) => cards.length));
        while (most > SHORTEST && !isReadable(laid(around, most))) most -= 1;
        const { lies, room } = laid(around, most);
        const style = (values) => Object.entries(values).map(([name, value]) => `--${name}: ${value}`).join('; ');

        return h('div', { class: 'wheel', style: style(room) }, [pile, ...around].map((each, at) => h('div', { style: style(lies[at]) }, spot(each))));
    }

    const group = (piles, looks = '') => piles.length > 0 && h('div', { class: `group ${looks}` }, piles.map(wheel));

    /** What the table keeps that no pile shows: for a seat, or with none for everyone. */
    function factsOf(seat) {
        const facts = (view.facts ?? []).filter(({ seats: whose = [] }) => (seat === undefined ? !whose.length : whose.includes(seat)));

        return facts.map(({ label, value }) => (value ? `${label} ${value}` : label)).join(' · ');
    }

    function seatName({ seat, name, toAct, away }) {
        const facts = factsOf(seat);

        const partner = view.partners?.includes(seat);

        return h('div', { class: `name ${toAct ? 'to-act' : ''} ${away ? 'away' : ''} ${partner ? 'partner' : ''}` },
            h('span', {}, name), away && h('small', {}, 'Offline'), partner && h('small', {}, 'Partner'), facts && h('small', {}, facts));
    }

    function hint() {
        const away = seats.filter((seat) => seat.toAct && seat.away).map((seat) => seat.name);
        const slow = seats.filter((seat) => seat.toAct && !seat.away).map((seat) => seat.name);

        const touchesPiles = offer.touchesPiles && !offer.pick;

        if (returning) return 'Reconnecting…';
        if (offer.ready.size > 1) return 'Click where it goes';
        if (offer.score) return '';
        if (near.toAct && offer.scores.size) return offer.keeps ? 'Click dice to keep, or a line to score on' : 'Click a line to score on';
        if (offer.sources.size) return offer.ready.size ? '' : touchesPiles ? 'Pick cards or click a pile' : 'Pick cards';
        if (near.toAct && offer.turns.length) return offer.turns.every(Boolean) ? `Click ${listed(offer.turns, 'disjunction')}` : 'Click a pile';
        if (near.toAct) return touchesPiles ? 'Click a pile' : 'Your turn';
        return [away.length && `${listed(away)} ${away.length > 1 ? 'are' : 'is'} offline`, slow.length && `Waiting on ${listed(slow)}`].filter(Boolean).join('. ');
    }

    /** A choice of one of the bids there are, by its count and by its face. */
    function bidder() {
        const { count, face } = offer.bid.bid;

        function step(sign, words, by) {
            const next = offer.nearest(count + by, face);

            return h('button', { 'aria-label': words, onclick: () => act.choose(next), ...(next === offer.bid && { disabled: '' }) }, sign);
        }

        return h('div', { class: 'bidder' },
            step('−', 'Fewer dice', -1), h('strong', { 'aria-live': 'polite' }, `${count}`), step('+', 'More dice', 1),
            [1, 2, 3, 4, 5, 6].filter((each) => offer.nearest(count, each)).map((each) => drawDie(each, each === face ? 'chosen' : '', { onclick: () => act.choose(offer.nearest(count, each)), pressed: `${each === face}` })),
        );
    }

    /** What every seat has scored, with what each line would be worth to this one penciled in. */
    function scoreSheet() {
        const columns = [near, ...far];

        function line({ label, marks, sum }) {
            const score = offer.scores.get(label);
            const chosen = score && score === offer.score;
            const cells = columns.map(({ seat }) => (score && seat === near.seat ? h('td', { class: 'penciled' }, `${score.points}`) : h('td', {}, marks[seat])));

            return h('tr', { class: `${sum ? 'sum' : ''} ${chosen ? 'chosen' : score ? 'can' : ''}`, onclick: score && (() => act.choose(chosen ? null : score)) },
                // A click on it is one on its line
                h('th', {}, score ? h('button', { 'aria-pressed': `${Boolean(chosen)}` }, label) : label), cells);
        }

        return h('table', { class: 'scores', style: `--lines: ${view.sheet.lines.length + 1}` },
            h('tr', {}, h('th', {}), columns.map(({ name, toAct, away }) => h('td', { class: `${toAct ? 'to-act' : ''} ${away ? 'penciled' : ''}` }, name))),
            view.sheet.lines.map(line),
        );
    }

    function buttons() {
        const lesser = offer.sources.size || offer.bid ? '' : 'main';
        const button = (words, move, looks = 'main') => h('button', { class: looks, onclick: () => act.play(move) }, words);
        const named = (id) => pileAt(id)?.label.toLowerCase() ?? '';

        function playing({ from, to, word }) {
            if (word) return word;
            if (placeOf(pileAt(to)) === 'middle') return 'Play';
            if (to.seat === near.seat && from.seat === near.seat) return `Lay ${named(to)}`;

            const where = to.seat === undefined || to.seat === near.seat ? isNamed(pileAt(to)) && named(to) : place.players[to.seat];
            return where ? `Play to ${where}` : 'Play';
        }

        // A pick with several places to go is played by clicking one of them
        const [play, ...others] = offer.ready.values();

        return [
            offer.pressed.map((take) => button(take.word ?? `${take.to.seat === undefined ? 'Move' : 'Take'} ${named(take.from)}`, take, lesser)),
            offer.says.map((say) => button(say.word, say, lesser)),
            offer.bid && button(offer.bid.word, offer.bid),
            play?.type === 'play' && !others.length && button(playing(play), play),
            offer.rolling && button('Roll', offer.rolling, offer.score ? '' : 'main'),
            offer.score && button(`Score ${offer.score.points}`, offer.score),
            offer.onlyTurn && button(offer.onlyTurn.word ?? (pileAt(offer.onlyTurn.to).layout === 'SPREAD' ? 'Draw a card' : 'Turn a card'), offer.onlyTurn),
        ].flat();
    }

    const said = view.notice && [place.players[view.notice.seat], view.notice.text.replace(/[♣♦♥♠]/g, '$&\uFE0E')].filter(Boolean).join(' ');

    function result() {
        return h('div', { class: 'over late' }, h('section', { class: 'sheet' },
            h('h1', {}, 'Game over'),
            said && h('h2', {}, said),
            h('ol', { class: 'places' }, showing.places.map((tied, index) =>
                h('li', { class: tied.includes(near.seat) ? 'you' : '' }, h('span', {}, PLACES[index] ?? `${index + 1}th`), h('span', {}, listed(tied.map((seat) => place.players[seat])))))),
            h('p', { class: 'status' }, returning ? 'Reconnecting…' : `Waiting for ${place.players[0]} to deal`),
            h('button', { onclick: act.leave }, 'Leave'),
        ));
    }

    const shared = pilesOf(undefined, ['seat', 'middle']);
    const across = ({ layout, cards }) => (layout === 'STACK' ? 1 : layout === 'HEAP' ? HEAP : 1 + CLOSE * Math.max(cards.length - 1, 0));
    const length = shared.reduce((sum, pile) => sum + across(pile), 0);
    const played = group(pilesOf(near.seat, ['middle']), 'middle');
    const scores = (ours) => (view.scores ?? []).filter(({ side }) => side.includes(near.seat) === ours).map((score) => scoreCards(score, ours ? 'Us' : 'Them'));
    const aside = view.piles.filter((pile) => pile.layout === 'ASIDE' && pile.cards.length).map((pile) => `${pile.label}: ${pile.cards.length}`);

    return h('div', { class: 'table' },
        h('header', {}, h('strong', {}, place.game), h('span', {}, factsOf()), place.guide && h('button', { onclick: act.read }, 'How to play'), h('button', { onclick: act.leave }, 'Leave')),
        view.sheet ? scoreSheet() : h('section', { class: 'far', style: `--seats: ${far.length}` }, far.map((seat) =>
            h('div', { class: 'seat' }, seatName(seat), group(pilesOf(seat.seat, ['seat'])), group(pilesOf(seat.seat, ['middle']), 'middle')))),
        h('section', { class: 'shared', style: `--length: ${Math.max(length, 1)}` }, group(shared), h('p', { class: 'notice', 'aria-live': 'polite' }, said), h('small', {}, aside.join(' · '))),
        h('section', { class: 'near' },
            view.scores?.length ? h('div', { class: 'scored' }, scores(true), played, scores(false)) : played,
            group(pilesOf(near.seat, ['seat'])),
            h('div', { class: 'controls' },
                seatName(near),
                hand?.cards.length > 1 && h('button', { class: 'sort', onclick: act.sort }, order === 'suit' ? 'Sort by rank' : 'Sort by suit'),
                h('span', { class: 'hint', 'aria-live': 'polite' }, hint()),
                offer.bid && bidder(),
                h('div', { class: 'buttons' }, buttons()),
            ),
            hand && h('div', { class: 'hand' }, spot(hand)),
        ),
        showing.places && result(),
    );
}
