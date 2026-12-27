import { Offer, keyOf } from './offer.js';
import { usualOrder } from './pieces.js';
import { table } from './table.js';

const idle = { get: (made, name) => made[name] ?? (() => {}) };

/** All that is drawn of a table which answers no click, as the first of its `players` sees it. */
export const stillOf = ({ view, players, drawings = {} }) => table({ place: { game: '', players, seat: 0 }, showing: { view, moves: [], toAct: [] }, chat: {} }, new Offer(view, []), { order: usualOrder(view), told: [], played: [] }, new Proxy({ isExample: true, drawings: () => drawings, tone: () => () => {} }, idle));

/** Each table of the host's `example` from its deal on, as the app's `Example.views`, with who sits there and what is drawn by then. */
export function tablesOf(example) {
    const after = ({ view, drawings, players }, step) => ({ view: then(view, step), drawings: { ...drawings, ...step.drawings }, players });

    return (example.steps ?? []).reduce((all, step) => [...all, after(all.at(-1), step)], [{ view: example.view, drawings: {}, players: example.players }]);
}

// Longer than balls take from one table to the next, in milliseconds
const RESTS = 250;

/** How many of the `steps` in the next table is that stays a while after `step`, past those gone in no time as balls roll, as the app's `restAfter`. */
export function restAfter(steps, step) {
    const next = steps.findIndex(({ after }, at) => at > step && after >= RESTS);

    return next < 0 ? steps.length : next;
}

/** The table after `step`, from the one before it: its piles that changed take the place of those with their ids, and those gone go. */
function then(table, step) {
    const changed = new Map(step.view.piles.map((pile) => [keyOf(pile.id), pile]));
    const gone = new Set((step.gone ?? []).map(keyOf));
    const kept = table.piles.filter((pile) => !gone.has(keyOf(pile.id))).map((pile) => changed.get(keyOf(pile.id)) ?? pile);
    const there = new Set(kept.map((pile) => keyOf(pile.id)));

    return { ...step.view, piles: [...kept, ...step.view.piles.filter((pile) => !there.has(keyOf(pile.id)))] };
}
