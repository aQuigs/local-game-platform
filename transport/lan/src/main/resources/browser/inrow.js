import { isForChips } from './offer.js';

// From how many on the seats across the table are in one row that scrolls, as in the app's TablePlan
const MANY = 4;

// The toys of which every seat may have one of its own, all drawn in one row
const TOYS = ['MAZE', 'MAT'];

/** Whether the `far` seats are in one row that scrolls, unless what they have is there to compare all at once, as the app's `TablePlan.scrolls` has it. */
export function scrolls({ piles }, far) {
    const theirs = piles.filter(({ id, place }) => place?.type !== 'cell' && far.some(({ seat }) => seat === id.seat));
    const hasToyEach = far.every(({ seat }) => theirs.some(({ id, kind }) => id.seat === seat && TOYS.includes(kind)));
    const isPlayedTo = !piles.some(({ place }) => place?.type === 'cell') && far.every(({ seat }) => theirs.some(({ id, place }) => id.seat === seat && place?.type === 'middle'));
    // By any chips there are, as those across the table may have gone all in
    const isBetOn = piles.some((pile) => pile.place?.type !== 'cell' && isForChips(pile) && pile.chips?.length > 0) && !theirs.every(isForChips);
    const isCompared = hasToyEach || isPlayedTo || isBetOn || piles.some(({ isHandled }) => isHandled);

    return far.length >= MANY && !isCompared;
}
