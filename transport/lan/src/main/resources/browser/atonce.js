// What a guest's own move shows at once, worked out as the app's `TableView.atOnce` and `Snapshot.ahead` do: a change to one is a change to both

import { WORTHS, fewest, isToBetOn, sum } from './chips.js';
import { after, handledBy } from './handling.js';
import { covers, isSame, keyOf, piecesOf } from './offer.js';
import { laying } from './layingboards.js';
import { isRunning, stopped } from './slides.js';

const pileOf = (view, id) => view.piles.find((pile) => keyOf(pile.id) === keyOf(id) && !pile.secret?.length);

/** Whether two pieces are the same, though only one is told as a piece of whatever kind, which says its kind. */
const alike = (one, other) => isSame({ ...one, type: undefined }, { ...other, type: undefined });

/** The places along a row of the pieces of `pile`, as the app's `PileView.places`: of one with spaces, the first of those free that is printed as it looks from behind, or else past them all. */
export function placesOf({ pieces, gaps = [], spaces = [] }) {
    if (!spaces.length) return [...Array(pieces.length + gaps.length).keys()].filter((place) => !gaps.includes(place));

    const free = [...spaces.keys()];
    let past = spaces.length;

    return pieces.map((piece) => {
        const at = free.findIndex((space) => alike(spaces[space], piece?.back ?? piece));

        return at < 0 ? past++ : free.splice(at, 1)[0];
    });
}

/** How many places are left empty at the end of `pile`, as on a rack that keeps its width. */
function paddingOf({ pieces, gaps = [] }) {
    let padding = 0;
    while (gaps.includes(pieces.length + gaps.length - 1 - padding)) padding++;
    return padding;
}

/** Without one of the pieces at each of `named`, as the app's `PileView.without`: where it was the only one, a row on another leaves its place empty, a rack keeps its width, and any other closes up. */
function without(pile, named) {
    const positions = named.filter((at) => (pile.counts?.[at] ?? 1) === 1);
    const kept = (list) => list?.filter((_, at) => !positions.includes(at));
    const empty = (list) => [...list.keys()].filter((at) => list[at]);
    const { glow, turned, ...rest } = pile;
    const left = kept(pile.pieces);
    const gaps = pile.gaps ?? [];
    const places = placesOf(pile);
    const emptied = positions.map((at) => places[at]);
    // Whether each place still there is empty, in turn
    const row = [...Array(pile.pieces.length + gaps.length).keys()].filter((place) => !emptied.includes(place)).map((place) => gaps.includes(place));
    const tidy = row.filter((isEmpty, at) => !isEmpty || (at > 0 && !row[at - 1] && row.slice(at + 1).includes(false)));

    return {
        ...rest,
        pieces: left,
        gaps:
            pile.place?.type === 'over' ? (left.length ? [...gaps, ...emptied] : [])
            : paddingOf(pile) ? [...empty(row), ...emptied.map((_, at) => row.length + at)]
            : empty(tidy),
        faded: pile.faded?.filter((at) => !positions.includes(at)).map((at) => at - positions.filter((each) => each < at).length),
        rolls: kept(pile.rolls),
        counts: kept(pile.counts?.map((count, at) => (named.includes(at) ? count - 1 : count))),
    };
}

const counted = ({ pieces }) => (pieces.length ? { [pieces.length - 1]: pieces.length } : {});
/** Says how many there are now, where it said so before. In a row, counters are what lies on its cards. */
const recounted = (pile, before) => (pile.layout === 'STACK' && Object.keys(before.counters ?? {}).length && isSame(before.counters, counted(before)) ? { ...pile, counters: counted(pile) } : pile);

function moved(view, from, named, to) {
    const [source, target] = [pileOf(view, from), pileOf(view, to)];
    if (!source || !target) return undefined;

    // A fanned piece takes those that lie on it along, as the app's `PileView.carried`
    const positions = source.layout === 'FAN' && named.length ? [...source.pieces.keys()].slice(Math.min(...named)) : named;

    // As the view says each would lie there, where that is not as it is held
    const moving = positions.map((at) => source.pieces[at] && (target.turned?.[at] ?? source.pieces[at]));
    // How many of those alike go, only the rules can tell, but for a touch, which sends one, and a supply, which gives one of each
    if (moving.some((piece) => !piece) || keyOf(from) === keyOf(to) || !moving.length || (!source.playsAtTouch && source.layout !== 'SUPPLY' && positions.some((at) => (source.counts?.[at] ?? 1) > 1))) return undefined;

    const left = source.layout === 'SUPPLY' ? { ...source, counts: source.counts?.map((count, at) => (positions.includes(at) ? count - 1 : count)) } : without(source, positions);
    const start = target.pieces.length + (target.gaps?.length ?? 0) - paddingOf(target);
    const isBet = isToBetOn(target) && moving.every(({ type }) => type === 'casinoChip');
    const landed = isBet ? { ...target, chips: fewest(sum(target.chips) + sum(moving.map(({ worth }) => worth)), WORTHS) } : {
        ...target,
        pieces: [...target.pieces, ...moving],
        // Into a rack's empty places first
        gaps: target.gaps?.filter((gap) => gap < start || gap >= start + moving.length),
        rolls: target.rolls?.length ? [...target.rolls, ...positions.map((at) => source.rolls?.[at] ?? 0)] : target.rolls,
        counts: target.counts?.length ? [...target.counts, ...moving.map(() => 1)] : target.counts,
    };
    const unsure = landed.pieces.slice(target.pieces.length).map((_, at) => ({ pile: to, position: target.pieces.length + at }));

    return { view: { ...view, piles: view.piles.map((pile) => (pile === source ? recounted(left, source) : pile === target ? recounted(landed, target) : pile)) }, unsure };
}

function swapped(view, { from, position, with: beside, other }) {
    const [one, two] = [pileOf(view, from)?.pieces[position], pileOf(view, beside)?.pieces[other]];
    if (!one || !two) return undefined;

    const put = (pile, at, piece) => ({ ...pile, pieces: pile.pieces.map((each, index) => (index === at ? piece : each)) });
    const piles = view.piles.map((pile) => (keyOf(pile.id) === keyOf(from) ? put(pile, position, two) : pile)).map((pile) => (keyOf(pile.id) === keyOf(beside) ? put(pile, other, one) : pile));

    return { view: { ...view, piles }, unsure: [{ pile: from, position }, { pile: beside, position: other }] };
}

/** Only what runs stops at once: any other button does what its rules say. */
function halted(view, { pile: id, after = 0 }) {
    const pile = pileOf(view, id);
    const [board] = pile?.pieces ?? [];

    return board?.type === 'slideBoard' && isRunning(board) ? { view: { ...view, piles: view.piles.map((each) => (each === pile ? { ...pile, pieces: [stopped(board, after)] } : each)) }, unsure: [] } : undefined;
}

function laid(view, { pile: id, laid: piece }) {
    const pile = pileOf(view, id);
    const [board] = pile?.pieces ?? [];
    const once = piece && laying(board, piece);

    return once && { view: { ...view, piles: view.piles.map((each) => (each === pile ? { ...pile, pieces: [once] } : each)) }, unsure: [] };
}

/** The table as `move` leaves it at once, with the places of the pieces it moved, or undefined where only the rules can tell what it does. */
export function atOnce(view, move) {
    if (move.type === 'play') return moved(view, move.from, move.positions, move.to);
    if (move.type === 'take') return moved(view, move.from, [...(pileOf(view, move.from)?.pieces.keys() ?? [])], move.to);
    if (move.type === 'swap') return swapped(view, move);
    if (move.type === 'press') return halted(view, move);
    if (move.type === 'lay') return laid(view, move);
    if (move.type === 'point') return handed(view, move.seat);

    return undefined;
}

/** Tweezers go to whoever they are passed to, as the app's `handed`. */
function handed(view, seat) {
    const pile = view.piles.find(({ pieces }) => pieces[0]?.type === 'tweezers');
    if (!pile) return undefined;
    const { grips } = pile.pieces[0];

    return { view: { ...view, piles: view.piles.map((each) => (each === pile ? { ...each, pieces: [{ type: 'tweezers', seat, ...(grips && { grips }) }, ...each.pieces.slice(1)] } : each)) }, unsure: [] };
}

/** What `showing` shows on making `move` against the version numbered `seen`, until the host answers, or undefined where that is not shown at once, or the host would not take it against `seen`. */
export function ahead(showing, move, seen) {
    const { version, moves, offeredSince, atOnce: shown = [], handled = {} } = showing;
    if (seen < offeredSince || seen > version || !shown.includes(moves.findIndex((offer) => covers(offer, move)))) return undefined;

    const made = atOnce(showing.view, move);
    if (!made) return undefined;

    const handOf = (view, seat) => handledBy(view, Number(seat))?.pieces ?? [];

    return {
        ...showing, view: made.view, moves: moves.filter((each) => !piecesOf(each).length && each.type !== 'arrange'), atOnce: [], unsure: made.unsure,
        handled: Object.fromEntries(Object.entries(handled).map(([seat, lies]) => [seat, after(lies, handOf(showing.view, seat), handOf(made.view, seat))])),
    };
}
