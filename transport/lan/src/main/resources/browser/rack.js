// The places of a rack in the order its player keeps them: the tile each is for, as it is written, and its position in the hand, unless it has been laid.
// And what they last chose to sort it by
let kept = [];
let by = null;

const isThere = ({ position }) => position !== undefined;

/**
 * Which of a hand's tiles stands in each place of its rack, as the app's `holding` has it: what is new comes last, and while its player is laying
 * some of it, what has left keeps its place, to be taken back. Of several alike, those that were `played` have left, and those that are back come after
 * the rest in the hand. With many new at once it has been dealt, and is as it came, unless it `refills` as it is played. It is `sorted` only as its
 * player chooses another order.
 */
export function onRack(pieces, sorted, order, isLaying, refills, isPlayed) {
    const tiles = pieces.map((piece) => JSON.stringify(piece));
    const isSorting = by && by !== order;
    const added = tiles.filter((tile) => !kept.some((place) => place.tile === tile)).length;
    const isDealt = !refills && added > Math.max(1, Math.floor(tiles.length / 3));
    if (isSorting || isDealt || (added && added === tiles.length)) kept = [];
    by = order;

    const left = new Set(isSorting ? sorted : pieces.keys());
    const now = new Map();
    for (const tile of new Set(tiles)) {
        const alike = [...tiles.keys()].filter((position) => tiles[position] === tile);
        const places = kept.filter((place) => place.tile === tile);
        const staying = places.filter(isThere).sort((a, b) => isPlayed(a.position) - isPlayed(b.position)).slice(0, alike.length).sort((a, b) => a.position - b.position);

        [...staying, ...places.filter((place) => !isThere(place))].slice(0, alike.length).forEach((place, nth) => {
            now.set(place, alike[nth]);
            left.delete(alike[nth]);
        });
    }
    const all = [...kept.map((place) => ({ ...place, position: now.get(place) })), ...[...left].map((position) => ({ tile: tiles[position], position }))];
    kept = isLaying ? all : all.filter(isThere);

    return all.filter(isThere).map(({ position }) => position);
}

/** What `drawn` gives, with the rack still as it was before that. */
export function untouched(drawn) {
    const before = [kept, by];
    const given = drawn();
    [kept, by] = before;

    return given;
}

/** Puts them all in any order. */
export function shuffle() {
    kept = kept.map((tile) => [Math.random(), tile]).sort(([a], [b]) => a - b).map(([, tile]) => tile);
}

/** Moves the tiles in each of those places to where they are listed. */
export function arrange(places) {
    const shown = kept.filter(isThere);

    kept = places.map((place) => shown[place]);
}
