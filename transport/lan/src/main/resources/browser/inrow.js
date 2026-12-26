import { isForChips } from './offer.js';

// From how many on the seats across the table are in one row that scrolls, as in the app's TablePlan
const MANY = 4;

// The most of them in each of several rows, as there
export const MOST_ABREAST = 5;

// The toys of which every seat may have one of its own, all drawn in one row
const TOYS = ['MAZE', 'MAT'];

/** Whether the `far` seats are in one row that scrolls, unless what they have is there to compare all at once, as the app's `TablePlan.scrolls` has it. */
export function scrolls({ piles }, far) {
    const theirs = piles.filter(({ id, place }) => place?.type !== 'cell' && far.some(({ seat }) => seat === id.seat));
    const hasToyEach = far.every(({ seat }) => theirs.some(({ id, kind }) => id.seat === seat && TOYS.includes(kind)));
    // By any chips there are, as those across the table may have gone all in
    const isBetOn = piles.some((pile) => pile.place?.type !== 'cell' && isForChips(pile) && pile.chips?.length > 0) && !theirs.every(isForChips);
    const isCompared = hasToyEach || isBetOn || piles.some(({ isHandled }) => isHandled);

    return far.length >= MANY && !isCompared;
}

/** The `far` seats in rows, of which none is shorter than the first, for what each plays to the middle to be all in view under the row that scrolls, as the app's `TablePlan.farMiddle` has it, or none where it is not. */
export function gridOf(view, far) {
    const { piles } = view;
    const playedBy = ({ seat }) => piles.filter(({ id, place }) => id.seat === seat && place?.type === 'middle').length;
    if (!scrolls(view, far) || piles.some(({ place }) => place?.type === 'cell') || !far.every(playedBy)) return [];
    const half = Math.floor(far.length / 2);

    return far.length > (far.every((seat) => playedBy(seat) > 1) ? MANY : MOST_ABREAST) ? [far.slice(0, half), far.slice(half)] : [far];
}
