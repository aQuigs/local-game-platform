// How a board is turned through a dimension that no screen has, in its player's own view alone, as the app's `Board.swungTo` and `Board.swing` have it
import { eased } from './live.js';
import { TURNS } from './outlines.js';

// How long it takes to be turned
const SWING = 1200;

// How finely that is drawn
const STEPS = 24;

// Each turn its player has made, by what its button says, and from how many on it is still swinging there since when
const turns = [];
let from = 0;
let since = -SWING;

/** The ways it can be turned, by what their buttons say. */
export const waysToTurn = (board) => Object.keys(TURNS[board] ?? {});

/** How many turns it has come to, so long after the last was made. */
const made = (after) => from + (turns.length - from) * eased(after / SWING);

/** Turns it that `way`, from wherever it is by now. */
export function turnBoard(way) {
    const now = performance.now();

    from = made(now - since);
    turns.push(way);
    since = now;
}

const seenAt = (board, name, after) => after.reduce((at, way) => TURNS[board][way]?.[at] ?? at, name);

/** How far what lies on the space of this `name` still is from where it is seen, in its own sizes, at each step from now until it is there: a turn swings it about its own middle, but no farther out than any of the `middles` of spaces. */
function swinging(board, name, middles) {
    const after = performance.now() - since;
    const rest = middles[seenAt(board, name, turns)];

    return Array.from({ length: STEPS + 1 }, (_, step) => {
        const come = made(after + (SWING - after) * step / STEPS);
        const whole = Math.min(Math.floor(come), turns.length - 1);
        const start = seenAt(board, name, turns.slice(0, whole));
        const [now, next, over] = [0, 1, 2].map((more) => middles[seenAt(board, start, Array(more).fill(turns[whole]))]);
        const angle = (come - whole) * Math.PI / 2;

        return rest.map((ends, axis) => {
            const middle = (now[axis] + over[axis]) / 2;
            const at = middle + (now[axis] - middle) * Math.cos(angle) + (next[axis] - middle) * Math.sin(angle);
            const reach = Object.values(middles).map((each) => each[axis]);

            return Math.min(Math.max(at, Math.min(...reach)), Math.max(...reach)) - ends;
        });
    });
}

/** These `piles` of a `board` as they are seen after its player's turns: each lies, and is said to, where another did, on whose `spot` it is lit and clicked, and `swings` there. */
export function swungTo(board, piles) {
    const lying = Object.fromEntries(piles.map((pile) => [pile.id.name, pile]));
    const [way] = waysToTurn(board);
    // One that a host sent without some of its spaces stays as it is
    if (!turns.length || !way || Object.keys(TURNS[board][way]).some((name) => !lying[name])) return piles;
    const middles = Object.fromEntries(piles.map(({ id, place }) => [id.name, [place.column / place.columns, place.row / place.rows]]));
    const isSwinging = performance.now() - since < SWING;

    return piles.map((pile) => {
        const { id, place, label } = lying[seenAt(board, pile.id.name, turns)];

        return { ...pile, place, label, spot: id.name, swings: isSwinging && pile.pieces.length ? swinging(board, pile.id.name, middles) : undefined };
    });
}

/** Has the pieces on the `page` swing on to where they are seen already, for the next to be put down meanwhile. */
export function swing(page) {
    const left = SWING - (performance.now() - since);
    if (left <= 0 || matchMedia('(prefers-reduced-motion: reduce)').matches) return;

    for (const cell of page.querySelectorAll('[data-swings]')) {
        cell.animate({ translate: JSON.parse(cell.dataset.swings).map((far) => far.map((sizes) => `${sizes * 100}%`).join(' ')) }, left);
    }
}
