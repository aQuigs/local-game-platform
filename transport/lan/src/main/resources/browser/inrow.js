import { isForChips } from './offer.js';
import { ALL_FACE } from './prints.js';

// From how many on the seats across the table are in one row that scrolls, as in the app's TablePlan
const MANY = 4;

// The most of them that are in view at once where what they have is there to compare, as there
const MOST_COMPARED = 9;

// The most of them in each of several rows, as there
export const MOST_ABREAST = 5;

// The most of what each of them plays to the middle that lies in one of those rows, before there are more, as there
const MOST_IN_GRID = 10;

// More pieces than this that cannot overlap lie in rows, as there
const MOST_IN_ROW = 3;

// The toys of which every seat may have one of its own, all drawn in one row
const TOYS = ['MAZE', 'MAT'];

/** Whether the `far` seats are in one row that scrolls, unless what they have is there to compare all at once, as the app's `TablePlan.scrolls` has it. */
export function scrolls({ piles }, far) {
    const theirs = piles.filter(({ id, place }) => place?.type !== 'cell' && far.some(({ seat }) => seat === id.seat));
    const hasToyEach = far.every(({ seat }) => theirs.some(({ id, kind }) => id.seat === seat && TOYS.includes(kind)));
    // By any chips there are, as those across the table may have gone all in
    const isBetOn = piles.some((pile) => pile.place?.type !== 'cell' && isForChips(pile) && pile.chips?.length > 0) && !theirs.every(isForChips);
    const isCompared = hasToyEach || (far.length <= MOST_COMPARED && (isBetOn || piles.some(({ isHandled }) => isHandled)));

    return far.length >= MANY && !isCompared;
}

/** Whether a pile lies in rows itself at one of several seats, since its cards are all picture and too many for one, as the app's `Spot.rows` has it. Beside a board there is no height for that, but in the middle. */
export const isInRows = ({ place, layout, deck, pieces }, view) => layout === 'ROW' && ALL_FACE.includes(deck ?? view.deck) && pieces.length > MOST_IN_ROW && (place?.type === 'middle' || view.piles.every(({ place }) => place?.type !== 'cell'));

/** The `far` seats in rows, of which none is shorter than the first, for what each plays to the middle to be all in view under the row that scrolls, as the app's `TablePlan.farMiddle` has it, or none where it is not. */
export function gridOf(view, far) {
    const { piles } = view;
    const playedBy = ({ seat }) => piles.filter(({ id, place }) => id.seat === seat && place?.type === 'middle').length;
    if (!scrolls(view, far) || piles.some(({ place }) => place?.type === 'cell') || !far.every(playedBy)) return [];

    const isWide = (each) => playedBy(each) > 1 || piles.some((pile) => pile.id.seat === each.seat && pile.place?.type === 'middle' && isInRows(pile, view));

    const count = far.length > (far.every(isWide) ? MANY : MOST_ABREAST) ? Math.max(2, Math.ceil(far.length / MOST_IN_GRID)) : 1;
    const upTo = (row) => Math.floor((far.length * row) / count);

    return Array.from({ length: count }, (_, row) => far.slice(upTo(row), upTo(row + 1)));
}
