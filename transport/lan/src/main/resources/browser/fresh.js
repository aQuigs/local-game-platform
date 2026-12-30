// What is fresh in this seat's hand, worked out as the app's `Fresh` does, which has why each thing is as it is: a change to one is a change to
// both, as FreshTest makes sure

import { isHand } from './offer.js';
import { isRefused } from './told.js';

/** How long it is marked, in milliseconds. */
export const FRESH = 4000;

const write = JSON.stringify;
const handOf = ({ piles }, seat) => piles.find((pile) => pile.id.seat === seat && isHand(pile) && pile.kind !== 'DIE');

/** Where in `pieces` one like each of `others` is, from the last. */
function placesOf(pieces, others) {
    const left = others.map(write);

    return [...pieces.keys()].reverse().filter((at) => {
        const found = left.indexOf(write(pieces[at]));

        return found >= 0 && left.splice(found, 1);
    });
}

function without(pieces, others) {
    const places = placesOf(pieces, others);

    return pieces.filter((_, at) => !places.includes(at));
}

export function seeing(fresh, now, seat) {
    const { view, held = [], away = [], pieces = [], faded = [], hasMoved } = fresh;
    if (write(now) === write(view)) return fresh;
    if (isRefused(now, view)) return { ...fresh, view: now, hasMoved: false };

    const { pieces: hand = [], gaps = [] } = handOf(now, seat) ?? {};
    const gained = without(hand, held).filter((piece) => !piece?.property || !held.some((old) => old?.property === piece.property));
    const came = without(gained, away).length ? gained : [];
    const isDealt = came.length * 2 > hand.length;

    return {
        view: now,
        held: hand,
        away: gaps.length ? without([...held, ...away], hand) : [],
        pieces: isDealt ? [] : [...(hasMoved ? [] : pieces), ...came.filter(Boolean)],
        faded: isDealt || hasMoved ? [] : faded,
    };
}

export const fading = (fresh) => ({ ...fresh, pieces: [], faded: [...(fresh.faded ?? []), ...(fresh.pieces ?? [])] });

export function again(fresh, then, seat) {
    const { held = [], pieces = [], faded = [] } = fresh;
    const yetToCome = without(held, handOf(then, seat)?.pieces ?? []).map(write);
    const coming = faded.filter((piece) => yetToCome.includes(write(piece)));

    return { ...fresh, pieces: [...pieces, ...coming], faded: without(faded, coming) };
}

/** A view with those of this seat's hand that are fresh marked. */
export function marking(view, { pieces = [] }, seat) {
    const hand = handOf(view, seat);
    const glow = Object.fromEntries(placesOf(hand?.pieces ?? [], pieces).map((at) => [at, 'MOVED']));

    return { ...view, piles: view.piles.map((pile) => (pile === hand ? { ...pile, glow: { ...pile.glow, ...glow } } : pile)) };
}
