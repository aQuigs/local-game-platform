// How a hand that everyone sees its player handle lies, as the app's `Handling` has it, and how its cards go there, as in its Handled.kt: a change to one is a change to both

import { isSame } from './offer.js';

const MOVING = { id: 'handled', duration: 300 };
const EASE = 'cubic-bezier(.4, 0, .2, 1)';
const UP = 'translateY(var(--up))';

// Also while it is held out for another to choose from
const holderOf = ({ id, place }) => id.seat ?? place?.seat;

/** The hand that `seat` handles where everyone can see, if it has one now. */
export const handledBy = ({ piles }, seat) => piles.find((pile) => pile.isHandled && holderOf(pile) === seat);

/** How the hand that is this `pile` lies, among those `handled`, unless its cards are not all there. */
export function handlingOf(pile, handled) {
    const lies = pile.isHandled && handled?.[holderOf(pile)];

    return lies?.order.length === pile.pieces.length ? lies : undefined;
}

/** The number of the card at each position in the pile. */
export const numbersOf = ({ order }) => order.toSorted((one, other) => one - other);

/** Where in the pile each card lies, from left to right. */
export function positionsOf(lies) {
    const numbers = numbersOf(lies);

    return lies.order.map((card) => numbers.indexOf(card));
}

/** The cards of `other`, held like the first as far as that goes. */
export function over({ order, up = [], isClosed = false }, other) {
    const stay = order.filter((card) => other.order.includes(card));
    const came = other.order.filter((card) => !stay.includes(card));

    return stay.length ? { order: [...stay, ...came], up: [...stay.filter((card) => up.includes(card)), ...came.filter((card) => other.up?.includes(card))], isClosed } : other;
}

/** Put in this `order` with these `up`, but for any cards that it no longer has. */
export const put = (lies, { order = lies.order, up = lies.up }) => over({ ...lies, order, up }, lies);

/** As it goes on once the pile that held `before` holds `now`, with cards gone from anywhere in it and others put on its end. */
export function after(lies, before, now) {
    const numbers = numbersOf(lies);
    const stay = [];
    before.forEach((piece, at) => stay.length < now.length && isSame(piece, now[stay.length]) && stay.push(numbers[at]));

    return over(lies, { order: [...stay, ...now.slice(stay.length).map((_, at) => (numbers.at(-1) ?? 0) + 1 + at)] });
}

/** The cards that were moved past others since they lay in the order `before`: those that went the farthest, or both of two that changed places. */
export function movedSince(before, order) {
    const [was, now] = [before.filter((card) => order.includes(card)), order.filter((card) => before.includes(card))];
    const far = (card) => Math.abs(now.indexOf(card) - was.indexOf(card));
    const farthest = Math.max(...now.map(far));

    return farthest > 0 ? now.filter((card) => far(card) === farthest) : [];
}

// Of its card, which may be dragged off it
const boxOf = (slot) => (slot.firstElementChild ?? slot).getBoundingClientRect();

const goingIn = (slot) => slot.getAnimations().filter(({ id }) => id === MOVING.id);

const handsIn = (page) => new Map([...page.querySelectorAll('.handled')].map((pile) => [pile.dataset.at, new Map([...pile.querySelectorAll('.slot')].map((slot) => [Number(slot.dataset.number), {
    slot,
    lies: `${slot.offsetLeft} ${slot.className}`,
    isUp: slot.matches('.up'),
    isGoing: goingIn(slot).length > 0,
    box: boxOf(slot),
}]))]));

/**
 * Has the cards of each hand that is handled go to where they lie once the page is drawn anew. One that was lifted gets all the way up, however soon it is down again, and one
 * that was moved goes over the rest, which would otherwise hardly be told from its back. On its own player's page, the pointer has moved it.
 */
export function handling(page) {
    const before = handsIn(page);

    return () => {
        const isStill = matchMedia('(prefers-reduced-motion: reduce)').matches;

        for (const [at, hand] of handsIn(page)) {
            const lay = before.get(at) ?? new Map();
            const moved = movedSince([...lay.keys()], [...hand.keys()]);

            for (const [card, { slot, lies, isUp }] of hand) {
                const was = lay.get(card);
                if (was?.slot === slot && was.lies === lies) continue;

                goingIn(slot).forEach((way) => way.cancel());
                if (!was || isStill) continue;

                const box = boxOf(slot);
                const way = [`translate(${was.box.x - box.x}px, ${was.box.y - box.y}px)`, ...(was.isUp && was.isGoing && !isUp ? [UP] : []), 'none'];
                slot.animate(way.map((transform) => ({ transform, easing: EASE })), { ...MOVING, duration: MOVING.duration * (way.length - 1) });
                if (moved.includes(card) && !slot.closest('.hand')) slot.animate({ transform: ['none', UP, 'none'] }, { ...MOVING, composite: 'add' });
            }
        }
    };
}
