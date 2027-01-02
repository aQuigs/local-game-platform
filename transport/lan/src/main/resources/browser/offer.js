import { holding } from './layingboards.js';
import { fits } from './laid.js';
import { isKey, plus, retype } from './draft.js';

// What a seat can do, worked out as the app's `Offer` does: a change to one is a change to both

export const keyOf = ({ name, seat }) => (seat === undefined ? name : `${name}:${seat}`);

/** One piece of a pile, by its position there. */
export const pieceAt = (id, position) => `${keyOf(id)}@${position}`;

/** The pieces a move names, where they lie before it is made, as the app's `Move.pieces` has it. */
export const piecesOf = ({ type, from, positions, pile, position, with: beside, other }) => ({
    play: () => positions.map((each) => pieceAt(from, each)),
    swap: () => [pieceAt(from, position), pieceAt(beside, other)],
    pointat: () => [pieceAt(pile, position)],
    like: () => [pieceAt(pile, position)],
}[type]?.() ?? []);

/** Whether the table shows what a pile is called. */
export const isNamed = ({ layout, label, place }) => ['STACK', 'HEAP', 'LOOSE'].includes(layout) && label !== '' && place?.type !== 'cell';

/** Whether most of its cards, which have words on them, lie under others, so that a click lays them out to be read, as the app's `isToRead`. */
export const isToRead = ({ layout, pieces }) => layout !== 'SPREAD' && pieces.filter((piece) => piece?.type === 'scan').length > 1;

/** Only a place for chips, as a pot is. */
export const isForChips = ({ layout, label, pieces }) => layout === 'STACK' && !label && !pieces.length;

export const isHand = ({ layout, id, place }) => layout === 'SPREAD' && id.seat !== undefined && place?.type !== 'cell';

/** Whether the card at `position` of the pile with the key `pile` is one of the two a swap is of. */
const isEnd = (swap, pile, position) => (keyOf(swap.from) === pile && swap.position === position) || (keyOf(swap.with) === pile && swap.other === position);
const isPickOf = (swap, { from, positions }) => positions.length === 1 && isEnd(swap, from, positions[0]);
/** Whether what is picked is the piece that this points at, for which there is a word. */
const isWanted = ({ word, pile, position }, { from, positions }) => Boolean(word) && keyOf(pile) === from && positions.length === 1 && positions[0] === position;
/** A piece that turns where it lies, which a word names. */
const isTurn = (flip) => Boolean(flip.word) && keyOf(flip.to) === keyOf(flip.from);

/** What is picked, played as this play has it, if it can be. */
function made(play, { positions }) {
    const move = { ...play, positions: play.isSpelled ? positions : [...positions].sort((a, b) => a - b) };

    return covers(play, move) ? move : undefined;
}

const holds = (play, pick) => keyOf(play.from) === pick.from && pick.positions.every((position) => play.positions.includes(position)) && pick.positions.length <= (play.most ?? play.positions.length);

/** What a bid is on, in words that sort from low to high. */
export const bidOn = ({ face, suit }) => `${face ?? suit ?? 'no trump'}`;

// As in Move.Flick and Move.Shoot
export const SLOWEST = 120;
export const FASTEST = 20000;
export const AROUND = 3600;
export const ALONG = 1000;
export const MOST_TWIST = 5 * AROUND;

/** So many thousandths, as a shot counts them, of the `whole` a `part` is. */
export const thousandths = (part, whole) => Math.min(Math.max(Math.round(part / whole * (ALONG - 1)), 0), ALONG - 1);

// The way of a shoot an angle is, in radians clockwise from the top, as Move.Shoot.toward has it
export const toward = (radians) => ((Math.round(radians * AROUND / 2 / Math.PI) % AROUND) + AROUND) % AROUND;

// The twist of a finger's way that turned so many radians a second clockwise, or as near as one can be, as Move.Shoot.twist has it
export const twist = (radians) => Math.min(Math.max(Math.round(radians * AROUND / 2 / Math.PI), -MOST_TWIST), MOST_TWIST);

// As in Move.Tilt
export const MOST = 1000;

// As in Move.Strike
const FARTHEST = 100000;

// As in Move.Pull
const HALF_TURN = AROUND / 2;
export const ALL = 1000;

export const isSame = (one, other) => JSON.stringify(one) === JSON.stringify(other);

/** Whether a button that says so makes it, by itself or for what is picked, as the app's `Move.isWorded` has it. */
export const isWorded = ({ type, word }) => type === 'say' || (['pointat', 'play'].includes(type) && word != null);

/** Whether it asks to resign, which a seat may do beside whatever there is to do, and is no part of that, as the app's `butToResign` has it. */
export const isResigning = ({ type, word }) => type === 'say' && word === 'Resign';

/** Whether a seat offered `offered` may make `move`, as the app's `Move.covers` has it. */
export const covers = (offered, move) => ({ roll: coversRoll, write: coversWritten, flick: coversFlick, press: coversPress, shoot: coversShoot, tilt: coversTilt, strike: coversStrike, like: coversLike, hold: coversHold, pull: coversPull, lay: coversLay, fill: coversFill, arrange: coversArranged }[offered.type] ?? coversOther)(offered, move);

const coversRoll = (offered, move) => move.type === 'roll' && keyOf(offered.pile) === keyOf(move.pile) && (move.kept ?? []).every((position) => offered.kept?.includes(position));
const coversFlick = (offered, move) => move.type === 'flick' && keyOf(offered.pile) === keyOf(move.pile) && Math.abs(move.aside) <= FASTEST && move.ahead >= SLOWEST && move.ahead <= FASTEST;
const coversPress = (offered, move) => move.type === 'press' && keyOf(offered.pile) === keyOf(move.pile) && (offered.button ?? 0) === (move.button ?? 0);
const coversShoot = (offered, move) => move.type === 'shoot' && keyOf(offered.pile) === keyOf(move.pile) && (offered.from === undefined) === (move.from === undefined)
    && (offered.behind === undefined) === (move.behind === undefined) && isWithin(move.toward ?? 0, 0, AROUND - 1) && isWithin(move.fast ?? 0, SLOWEST, FASTEST)
    && isWithin(move.from ?? 0, 0, ALONG - 1) && isWithin(move.behind ?? 0, 0, ALONG - 1) && isWithin(move.twist ?? 0, -MOST_TWIST, MOST_TWIST);
const isWithin = (value, least, most) => Number.isInteger(value) && value >= least && value <= most;
const coversTilt = (offered, { type, pile, aside = 0, ahead = 0 }) => type === 'tilt' && keyOf(offered.pile) === keyOf(pile) && Math.abs(aside) <= MOST && Math.abs(ahead) <= MOST;
const coversStrike = (offered, { type, pile, position, x = 0, y = 0, fast = 0 }) => type === 'strike' && keyOf(offered.pile) === keyOf(pile) && offered.position === position
    && isWithin(x, 0, FARTHEST) && isWithin(y, 0, FARTHEST) && isWithin(fast, SLOWEST, FASTEST);
const coversLike = (offered, { type, pile, position }) => type === 'like' && keyOf(offered.pile) === keyOf(pile) && offered.position === position;
const coversHold = (offered, { type, pile }) => type === 'hold' && keyOf(offered.pile) === keyOf(pile);
const coversPull = (offered, { type, pile, turn = 0, far = 0 }) => type === 'pull' && keyOf(offered.pile) === keyOf(pile) && isWithin(turn, -HALF_TURN, HALF_TURN) && isWithin(far, 1, ALL);
const coversFill = ({ pile, lines, most }, { type, pile: on, lines: of, most: room, line = 0, text = '' }) => type === 'fill' && keyOf(pile) === keyOf(on) && lines === of && most === room
    && isWithin(line, 0, lines - 1) && text.length <= most && /^[A-Z ]*$/.test(text);
const coversLay = ({ pile, set, shapes = [], room = [] }, move) => move.type === 'lay' && keyOf(pile) === keyOf(move.pile) && set === move.set
    && (move.laid ? move.laid.set === set && shapes.includes(move.laid.shape) && (!room.length || fits(move.laid, room)) : !room.length && move.room?.length > 0);
const coversArranged = ({ pieces, to }, { type, from, positions, to: onto, most, word }) => type === 'play' && most === 1 && !word && positions.length === 1
    && keyOf(onto) !== keyOf(from) && to.some((pile) => keyOf(pile) === keyOf(onto)) && pieces.some(({ pile, position }) => pieceAt(pile, position) === pieceAt(from, positions[0]));
const isOf = (offered, write) => isSame({ ...offered, text: '' }, { ...write, text: '' });

/** With what touching each of its piles leaves typed, by the key of that, as the app's `Move.Write.touched`. */
const touched = (typed) => (typed.at ?? []).map((pile, index) => {
    const { text, signs, most } = typed;
    const sign = signs[index];

    return [keyOf(pile), { ...typed, text: text.includes(sign) ? text.slice(0, text.indexOf(sign)) : (text + sign).slice(0, most) }];
});

/** Whether a device's own keyboard can type it, as the app's `Move.Write.isPlain`. */
export const isPlain = ({ blanks, at, signs = '' }) => !blanks && !at?.length && /^\d*$/.test(signs);

const coversWritten = (offered, move) => isOf(offered, move) && move.text.length >= offered.least && move.text.length <= offered.most && (offered.spaced ? move.text.split(' ') : [move.text]).every((word) => word && [...word].every((key) => isKey(offered, key)));
const coversOther = ({ most, least, ...offered }, { most: _, least: __, ...move }) => isSame(most ? { ...offered, positions: move.positions } : offered, move)
    && (!most || (move.positions.length >= (least ?? (offered.isSpelled ? 2 : 1)) && move.positions.length <= most && move.positions.every((position) => offered.positions.includes(position))));

/** The plays that an offer to arrange pieces stands for, as the app's `Move.Arrange.plays`. */
const playsOf = ({ pieces, to }) => pieces.flatMap(({ pile: from, position }) => to.filter((pile) => keyOf(pile) !== keyOf(from)).map((pile) => ({ type: 'play', from, positions: [position], to: pile, most: 1 })));

/** Those of the moves offered that a try covers, or is the same as, as the app's `pointedOut`. */
function pointedOut(moves) {
    const times = new Map();
    for (const move of moves.map((each) => JSON.stringify(each))) times.set(move, (times.get(move) ?? 0) + 1);
    // Of hundreds, few go between the same two piles
    const between = ({ from, to }) => `${keyOf(from)} ${keyOf(to)}`;
    const tries = new Map();
    for (const each of moves.filter(({ type, most }) => type === 'play' && most)) tries.set(between(each), [...(tries.get(between(each)) ?? []), each]);
    const isTried = (move) => move.type === 'play' && (tries.get(between(move)) ?? []).some((each) => !isSame(each, move) && covers(each, move));

    return moves.filter((move) => times.get(JSON.stringify(move)) > 1 || isTried(move));
}

/** A piece as it lies once its player has turned it so many degrees clockwise, if at all, as the app's `Piece.turned`. */
export function turnedBy(piece, by) {
    if (piece?.type !== 'token' || !by) return piece;
    const { type, picture, name, turn = 0, ...rest } = piece;

    return { type, picture, name, turn: (turn + by) % 360 || undefined, ...rest };
}

/**
 * What this seat can do, worked out from its legal moves alone. It is the app's `Offer` (Picking.kt), which says why each
 * thing is as it is, over again: a change to either is a change to both. A pick is cards at `positions` of the pile with
 * the key `from`, which then held all of `among`, or with no positions the whole of a pile that `lifts`,
 * and is for what was then `offered`. One that its player may lay as they like has its `turn` so far.
 * `chosen` is the bid or the score last chosen, what has been typed, or what is held over a board, if any.
 */
export class Offer {
    #cards;
    #plays;
    #playsFrom = new Map();

    // Those that a try covers, or is the same as, which are offered beside it only to be shown
    #pointedOut;
    #swaps;
    #pointed;
    #roll;
    #spread;
    #hidesMoves;
    #supplies;
    #atTouch;
    #chosen;
    #preset;

    constructor(view, moves, picked, chosen, isWaitedOn = false) {
        this.#cards = new Map(view.piles.map((pile) => [keyOf(pile.id), JSON.stringify(pile.pieces)]));
        const resting = isWaitedOn && picked?.offered && this.#cards.get(picked.from) === picked.among ? picked.offered.filter((move) => move.type === 'play' && holds(move, picked)) : [];
        const playing = moves.filter((move) => !isResigning(move));
        this.resign = moves.find(isResigning);
        const kind = (type) => (playing.length ? playing : resting).filter((move) => move.type === type);
        const from = ({ from: pile }) => keyOf(pile);
        // One per pile
        const flips = [...new Map(kind('flip').map((flip) => [from(flip), flip])).values()];
        const takes = kind('take');

        this.#spread = new Set(view.piles.filter(({ layout }) => layout === 'SPREAD').map(({ id }) => keyOf(id)));
        this.#hidesMoves = view.hidesMoves;
        this.#supplies = new Set(view.piles.filter(({ layout, counts }) => layout === 'SUPPLY' && !counts?.length).map(({ id }) => keyOf(id)));
        this.#atTouch = new Set(view.piles.filter(({ playsAtTouch }) => playsAtTouch).map(({ id }) => keyOf(id)));
        this.#plays = [...kind('play'), ...kind('arrange').flatMap(playsOf)];
        this.#pointedOut = view.hidesMoves ? pointedOut(playing) : [];
        // Whatever may be tried where the table points out what is legal
        const onlyTurns = playing.every(({ type }) => type === 'flip' || (type === 'play' && this.#pointedOut.length)) && this.#pointedOut.every(({ type }) => type === 'flip');
        for (const play of this.#plays) {
            if (!this.#playsFrom.has(from(play))) this.#playsFrom.set(from(play), []);
            this.#playsFrom.get(from(play)).push(play);
        }
        this.#swaps = kind('swap');
        this.#pointed = kind('pointat');
        this.keys = new Map(kind('say').filter(({ word }) => view.hasKeyboard && word.length === 1 && isKey(view, word)).map((say) => [say.word, say]));
        const words = kind('say').filter((say) => !say.bid && !this.keys.has(say.word));
        this.inPlace = new Map(words.filter(({ token }) => token).flatMap((say) => (say.at ?? []).map((pile) => [keyOf(pile), say])));
        [this.write] = kind('write');
        [this.flick] = kind('flick');
        this.presses = kind('press');
        [this.press] = this.presses;
        [this.shoot] = kind('shoot');
        [this.tilt] = kind('tilt');
        this.strikes = kind('strike');
        this.likes = kind('like');
        this.spots = kind('touch');
        [this.hold] = kind('hold');
        [this.pull] = kind('pull');
        // What can be laid of each set, by its number
        this.lay = new Map(kind('lay').map((lay) => [lay.set, lay]));
        [this.fill] = kind('fill');
        const laid = chosen?.type === 'lay' && holding(view.piles.find(({ id }) => keyOf(id) === keyOf(chosen.pile))?.pieces[0], chosen.laid);
        this.#chosen = chosen;
        this.held = laid ? { ...chosen, laid } : undefined;
        const buttons = words.filter((say) => ![...this.inPlace.values()].includes(say));
        this.says = this.held ? [] : buttons;
        this.withheld = this.held ? buttons : [];
        this.canLay = Boolean(this.held && this.lay.has(this.held.set) && covers(this.lay.get(this.held.set), this.held));
        const typed = this.write && isOf(this.write, chosen) ? chosen : this.write;
        this.typed = typed && { ...typed, text: typed.text ?? '' };
        const written = typed && { ...this.typed, text: this.typed.text.trimEnd() };
        this.written = written && covers(this.write, written) ? written : undefined;
        this.bids = kind('say').filter((say) => say.bid);
        this.bid = this.bids.find((say) => isSame(say, chosen)) ?? this.bids[0];
        this.scores = new Map(kind('score').map((score) => [score.line, score]));
        this.score = kind('score').find((score) => isSame(score, chosen));
        this.points = new Map(kind('point').map((point) => [point.seat, point]));
        [this.#roll] = kind('roll');
        // Using the feature makes it, so it has no button
        this.uses = new Set(kind('use').map(({ feature }) => feature));
        this.keeps = this.#roll?.kept?.length > 0;
        this.sources = new Set([...this.#playsFrom.keys(), ...this.#swaps.flatMap((swap) => [keyOf(swap.from), keyOf(swap.with)]), ...this.#pointed.map(({ pile }) => keyOf(pile)), ...(this.keeps ? [keyOf(this.#roll.pile)] : []), ...(this.#supplies.has(picked?.from) ? [picked.from] : [])]);
        this.lifts = new Set(takes.map(from).filter((pile, at, all) => all.indexOf(pile) !== at && !this.sources.has(pile)));

        const whole = takes.filter((take) => !this.lifts.has(from(take)));
        const named = new Map(view.piles.filter(isNamed).map(({ id, label }) => [keyOf(id), label]));
        const pressed = new Set([...named.keys(), ...this.sources, ...flips.map(from)]);
        this.pressed = whole.filter((take) => pressed.has(from(take)));
        this.touchesPiles = this.lifts.size > 0 || this.pressed.length < whole.length;

        this.#preset = view.piles.filter((pile) => pile.picked?.length).map(({ id, picked: positions }) => ({ from: keyOf(id), positions, among: this.#cards.get(keyOf(id)) }))
            .find((pick) => (this.#playsFrom.get(pick.from) ?? []).some((play) => holds(play, pick)));
        const isFor = (move) => !picked.offered || picked.offered.some((was) => was === move || isSame(was, move) || (was.type === 'arrange' && covers(was, move)));
        const pick = this.#kept(picked) ?? (picked && this.#isThere(picked) && (this.#supplies.has(picked.from) || this.lifts.has(picked.from) || (this.#playsFrom.get(picked.from) ?? []).some((play) => holds(play, picked) && isFor(play)) || this.#swaps.some((swap) => isPickOf(swap, picked) && isFor(swap)) || this.#pointed.some((point) => isWanted(point, picked) && isFor(point))) ? picked : this.#preset ?? this.#inHand(view, playing, flips));
        const ways = pick ? this.#waysOf(pick) : [];
        this.pick = pick && { ...pick, offered: playing.length ? playing : pick.offered, turn: ways.includes(pick.turn) ? pick.turn : ways[0] };
        this.staysPicked = this.#supplies.has(this.pick?.from);
        this.wanted = this.pick?.isTouched ? this.#pointed.filter((point) => isWanted(point, this.pick)) : [];
        const turn = this.pick && flips.find((flip) => from(flip) === this.pick.from);
        this.turn = turn && isTurn(turn) ? turn : null;
        this.rolling = this.#rolling(view);
        this.onlyTurn = flips.length === 1 && onlyTurns ? flips[0] : null;
        this.turns = flips.length > 1 && onlyTurns ? flips.map((flip) => named.get(from(flip))) : [];

        const ready = this.pick ? [
            ...(this.#playsFrom.get(this.pick.from) ?? []).filter(({ turn }) => turn === this.pick.turn).map((play) => made(play, this.pick)).filter(Boolean),
            ...takes.filter((take) => from(take) === this.pick.from && this.lifts.has(this.pick.from)),
        ] : [];
        this.ready = new Map(ready.map((move) => [keyOf(move.to), move]));

        const cells = new Set(view.piles.filter(({ place }) => place?.type === 'cell').map(({ id }) => keyOf(id)));
        const places = [...this.ready.values()];
        const areAlike = new Set(view.piles.filter(({ id }) => this.ready.has(keyOf(id))).map(({ label }) => label)).size === 1;
        const shown = places.filter((move) => this.shows(move));
        const [only, ...others] = shown.length === 1 ? shown : places.length > 1 ? places.filter((move) => areAlike && isWorded(move)) : places;
        this.played = only?.type === 'play' && !others.length && (only.word || !cells.has(keyOf(only.to))) ? only : null;
        // Those that take so many pieces at least, each as the pick makes it, or undefined until it can. The one that takes the most comes last
        this.counted = this.#plays.filter(({ least }) => least).sort((one, other) => one.most - other.most).map((play) => [play, this.pick?.from === from(play) ? made(play, this.pick) : undefined]);
        // The play that has a button of its own, where none of those stands for it
        this.alone = this.played && !this.counted.some(([play]) => covers(play, this.played)) ? this.played : null;
        // Where its player may turn its piece, which lies there already, for them alone
        this.tried = this.played?.turn === undefined ? null : { play: this.played, piece: turnedBy(JSON.parse(this.pick.among)[this.played.positions[0]], this.played.turn) };
        const taken = whole.filter((take) => (!this.pick || cells.has(from(take)) && !this.staysPicked) && !(this.pressed.includes(take) && this.#plays.some(({ to }) => keyOf(to) === from(take))));
        const said = words.flatMap((say) => (say.at ?? []).map((pile) => [keyOf(pile), say]));
        const pointed = view.piles.filter(({ id, secret }) => !secret && this.points.has(id.seat)).map(({ id }) => [keyOf(id), this.points.get(id.seat)]);
        const touches = [...[...flips, ...taken].map((move) => [from(move), move]), ...said, ...(typed ? touched(this.typed) : []), ...pointed];
        const once = touches.filter(([pile]) => !this.sources.has(pile) && touches.filter(([other]) => other === pile).length === 1);
        this.touches = new Map([...once, ...[...this.ready].filter(([, move]) => move !== this.tried?.play)]);
    }

    /** A bid of each face or suit there is to bid on, from low to high. */
    get bidKinds() {
        const kinds = new Map(this.bids.map(({ bid }) => [bidOn(bid), bid]));

        return [...kinds.keys()].sort().map((on) => kinds.get(on));
    }

    /** Of the bids like `kind`, the one whose count is nearest to `count`. */
    nearest(count, kind) {
        const off = (say) => Math.abs(say.bid.count - count);

        return this.bids.filter((say) => bidOn(say.bid) === bidOn(kind)).sort((a, b) => off(a) - off(b))[0];
    }

    /** The next bid like the one chosen that is `higher`, or else lower, past any between them that can't be made. */
    nextBid(higher) {
        const { bid: from } = this.bid;
        const off = ({ bid }) => higher ? bid.count - from.count : from.count - bid.count;

        return this.bids.filter((say) => bidOn(say.bid) === bidOn(from) && off(say) > 0).sort((a, b) => off(a) - off(b))[0];
    }

    /** What is held over a board once it has `changed`. One that was turned past an edge goes on from there, and not from where it shows on its board. */
    holding(changed) {
        return this.held && { ...this.held, laid: changed(this.#chosen.laid) };
    }

    /** Whether the pile clicked for this move shows that it can be. */
    shows(move) {
        const { type, to } = move;

        return !this.#hidesMoves || (type === 'flip' && !(this.sources.has(keyOf(to)) && this.#spread.has(keyOf(to)))) || this.#pointedOut.some((offered) => covers(offered, move));
    }

    /** Whether the piece shows that it can be picked, as the app's `shows` has it for one. */
    showsPiece(pile, position) {
        return !this.#hidesMoves || this.#pointedOut.some((play) => play.type === 'play' && keyOf(play.from) === pile && play.positions.includes(position) && (!this.pick || holds(play, this.pick)));
    }

    isPicked(pile, position) {
        return this.pick?.from === pile && this.pick.positions.includes(position);
    }

    canPlay(pile, position) {
        return (this.staysPicked && this.isPicked(pile, position)) || this.#canKeep(pile, position) || this.canMove(pile, position) || this.#pointsAt(pile, position).length > 0;
    }

    /** Whether it can go somewhere, or trade places, rather than only be pointed at or kept. */
    canMove(pile, position) {
        return this.#playsOf(pile, position).length > 0 || this.#swapsOf(pile, position).length > 0;
    }

    /** Whether what is picked stays so wherever it is dropped: it goes nowhere until more is picked with it, or is tried where it goes already. */
    get isPending() {
        return Boolean(this.tried) || Boolean(this.pick) && !this.ready.size && (this.#playsFrom.get(this.pick.from) ?? []).some((play) => holds(play, this.pick));
    }

    /** Whether those of a pile that no click picks are shown apart from the others. */
    dims(pile) {
        return !this.#pointed.some((point) => keyOf(point.pile) === pile);
    }

    canTouch(pile, position) {
        return Boolean(this.swap(pile, position)) || this.isPicked(pile, position) || this.touch(pile, position) !== this.pick;
    }

    /** The move that clicking the piece picked makes, if it turns it. */
    turning(pile, position) {
        return this.isPicked(pile, position) ? this.turn : null;
    }

    /** The move that clicking a piece makes at once, as pointing at it does where there is no word for that, and playing it where its pile plays at a touch. */
    playing(pile, position) {
        const point = this.#pointsAt(pile, position).find(({ word }) => !word);
        if (point) return point;

        const plays = this.#atTouch.has(pile) ? this.#playsOf(pile, position) : [];

        return plays.length === 1 && plays[0].positions.length === 1 ? plays[0] : null;
    }

    swap(pile, position) {
        const { pick } = this;

        return pick && !this.isPicked(pile, position) ? this.#swapsOf(pile, position).find((swap) => isPickOf(swap, pick)) : undefined;
    }

    touch(pile, position) {
        const pick = this.#touched(pile, position);

        // The same one where nothing has come of it, by which canTouch tells
        return pick?.from === pile && !pick.isTouched && pick.positions.includes(position) ? { ...pick, isTouched: true } : pick;
    }

    #touched(pile, position) {
        const { pick } = this;
        const plays = this.#playsOf(pile, position);

        if (this.isPicked(pile, position) && pick.turn !== undefined) {
            const ways = this.#waysOf(pick);
            return { ...pick, turn: ways[(ways.indexOf(pick.turn) + 1) % ways.length] };
        }
        if (this.isPicked(pile, position)) {
            const left = pick.positions.filter((other) => other !== position);
            if (left.length) return { ...pick, positions: left };
            return this.#preset?.from === pile || (!pick.isTouched && this.#pointsAt(pile, position).some(({ word }) => word)) ? pick : null;
        }
        if (!this.canPlay(pile, position)) return pick;
        if (this.#canKeep(pile, position)) return { from: pile, positions: [...(pick?.from === pile ? pick.positions : []), position], among: this.#cards.get(pile) };
        if (plays.some((play) => play.most !== 1 && play.positions.some((other) => this.isPicked(pile, other)))) {
            const wider = { ...pick, positions: [...pick.positions, position] };
            return this.#plays.some((play) => holds(play, wider)) ? wider : pick;
        }
        return { from: pile, positions: [position], among: this.#cards.get(pile) };
    }

    /** What is typed once a key has been: a letter, a sign, a space, or Backspace for the last of them to go. */
    type(key) {
        return key === 'Backspace' ? { ...this.typed, text: this.typed.text.slice(0, -1) } : plus(this.typed, key);
    }

    /** What is typed once a device's own keyboard has all of `text` in its field, as the app's `Move.Write.retyped`. */
    retype(text) {
        return retype(this.typed, text);
    }

    lift(pile) {
        return this.pick?.from === pile ? null : { from: pile, positions: [], among: this.#cards.get(pile) };
    }

    #inHand(view, playing, flips) {
        const plays = this.#plays;
        const [first] = plays;
        if (!first || this.#supplies.has(keyOf(first.from)) || first.word && view.piles.some(({ id, layout }) => layout === 'SUPPLY' && keyOf(id) === keyOf(first.from)) || !plays.every(({ from, positions }) => isSame([from, positions], [first.from, first.positions]))) return null;

        const cells = new Set(view.piles.filter(({ place }) => place?.type === 'cell').map(({ id }) => keyOf(id)));
        const turned = new Set(flips.map((flip) => keyOf(flip.from)));
        const isOnBoard = first.positions.length === 1 && !this.#swaps.length && plays.every(({ to }) => cells.has(keyOf(to)) && !turned.has(keyOf(to)) && !this.#pointed.some(({ pile }) => keyOf(pile) === keyOf(to)) && !view.piles.some((pile) => keyOf(pile.id) === keyOf(to) && isToRead(pile)));
        const isForegone = !view.piles.some((pile) => isHand(pile) && keyOf(pile.id) === keyOf(first.from)) && plays.length > 1 && plays.length === playing.length && plays.every(({ most }) => !most);

        return isOnBoard || isForegone ? { from: keyOf(first.from), positions: first.positions, among: this.#cards.get(keyOf(first.from)) } : null;
    }

    /** Whether its pile is as it was, or only added to where its pieces are arranged, or as many where they turn. */
    #isThere({ from, among, offered }) {
        const now = this.#cards.get(from);

        if (now === among) return true;
        if (offered?.some(({ type }) => type === 'arrange')) return Boolean(now?.startsWith(`${among.slice(0, -1)},`));
        return Boolean(now && offered?.some((move) => move.type === 'flip' && keyOf(move.from) === from && isTurn(move)) && JSON.parse(now).length === JSON.parse(among).length);
    }

    /** Each way that the piece picked can be laid, in turn. */
    #waysOf(pick) {
        const turns = (this.#playsFrom.get(pick.from) ?? []).filter((play) => holds(play, pick)).map(({ turn }) => turn);

        return [...new Set(turns)].filter((turn) => turn !== undefined).sort((a, b) => a - b);
    }

    #canKeep(pile, position) {
        return this.keeps && keyOf(this.#roll.pile) === pile && this.#roll.kept.includes(position);
    }

    #kept(picked) {
        if (!this.keeps || picked?.from !== keyOf(this.#roll.pile)) return null;

        const now = this.#cards.get(picked.from);
        const [were, are] = [picked.among, now].map((cards) => JSON.parse(cards));
        const positions = picked.positions.filter((position) => this.#canKeep(picked.from, position) && isSame(were[position], are[position]));

        return positions.length ? { ...picked, positions, among: now } : null;
    }

    #rolling(view) {
        if (!this.#roll) return null;

        const pile = keyOf(this.#roll.pile);
        const kept = this.pick?.from === pile ? [...this.pick.positions].sort((a, b) => a - b) : [];

        return kept.length < view.piles.find(({ id }) => keyOf(id) === pile).pieces.length ? { ...this.#roll, kept } : null;
    }

    #swapsOf(pile, position) {
        return this.#swaps.filter((swap) => isEnd(swap, pile, position));
    }

    #pointsAt(pile, position) {
        return this.#pointed.filter((point) => keyOf(point.pile) === pile && point.position === position);
    }

    #playsOf(pile, position) {
        return (this.#playsFrom.get(pile) ?? []).filter((play) => play.positions.includes(position));
    }
}
