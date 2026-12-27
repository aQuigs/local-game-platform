// How a board is turned through a dimension that no screen has, in its player's own view alone, as the app's `Board.swungTo` and `Board.swing` have it
import { PRINTED } from './boards.js';
import { eased } from './live.js';
import { TURNS } from './outlines.js';

// How long it takes to be turned another quarter
const SWING = 1200;

// How finely that is drawn
const STEPS = 24;

// How many quarters it has been turned, and from how many on it is still swinging there since when
let quarters = 0;
let from = 0;
let since = -SWING;

export const canTurn = (board) => board in TURNS;

/** How many quarters it is still short of where it is seen, so long after it was last turned. */
const left = (after) => (quarters - from) * (1 - eased(after / SWING));

/** Turns it another quarter, from wherever it is by now. */
export function turnBoard() {
    const now = performance.now();

    from = quarters - left(now - since);
    quarters += 1;
    since = now;
}

const seenAt = (board, name, turns) => Array.from({ length: turns % 4 }).reduce((at) => TURNS[board][at] ?? at, name);

/** These `piles` of a `board` as they are seen now that it is turned: each lies, and is said to, where another did, on whose `spot` it is lit and clicked, and `swings` by how far right of the middle that and the next are, in its own widths. */
export function swungTo(board, piles) {
    const lying = Object.fromEntries(piles.map((pile) => [pile.id.name, pile]));
    // One that a host sent without some of its spaces stays as it is
    if (!canTurn(board) || Object.keys(TURNS[board]).some((name) => !lying[name])) return piles;
    const middle = ({ place: { column, columns } }) => (column + (columns - PRINTED[board].columns) / 2) / columns;

    return piles.map((pile) => {
        const [now, next] = [quarters, quarters + 1].map((turns) => lying[seenAt(board, pile.id.name, turns)]);

        return { ...pile, place: now.place, label: now.label, spot: now.id.name, swings: [middle(now), middle(next)] };
    });
}

/** Has the pieces on the `page` swing on to where they are seen already, for the next to be put down meanwhile. */
export function swing(page) {
    const after = performance.now() - since;
    if (after >= SWING || matchMedia('(prefers-reduced-motion: reduce)').matches) return;

    for (const cell of page.querySelectorAll('[data-swings]')) {
        const [now, next] = JSON.parse(cell.dataset.swings);
        const lies = Array.from({ length: STEPS + 1 }, (_, step) => {
            const angle = left(after + (SWING - after) * step / STEPS) * Math.PI / 2;

            return `${((Math.cos(angle) - 1) * now - Math.sin(angle) * next) * 100}%`;
        });

        cell.animate({ translate: lies }, SWING - after);
    }
}
