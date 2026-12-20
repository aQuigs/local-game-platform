import { keyOf } from './offer.js';

/** Each table of the host's `example` from its deal on, as the app's `Example.views`, with who sits there and what is drawn by then. */
export function tablesOf(example) {
    const after = ({ view, drawings, players }, step) => ({ view: then(view, step), drawings: { ...drawings, ...step.drawings }, players });

    return (example.steps ?? []).reduce((all, step) => [...all, after(all.at(-1), step)], [{ view: example.view, drawings: {}, players: example.players }]);
}

/** The table after `step`, from the one before it: its piles that changed take the place of those with their ids, and those gone go. */
function then(table, step) {
    const changed = new Map(step.view.piles.map((pile) => [keyOf(pile.id), pile]));
    const gone = new Set((step.gone ?? []).map(keyOf));
    const kept = table.piles.filter((pile) => !gone.has(keyOf(pile.id))).map((pile) => changed.get(keyOf(pile.id)) ?? pile);
    const there = new Set(kept.map((pile) => keyOf(pile.id)));

    return { ...step.view, piles: [...kept, ...step.view.piles.filter((pile) => !there.has(keyOf(pile.id)))] };
}
