// The order its player keeps a hand in on a rack, each tile as it is written, and what they last chose to sort it by
let kept = [];
let by = null;

// What stands in each place of it, as it was last drawn
let shown = [];

/**
 * Which of a hand's tiles stands in each place of its rack, as the app's `RackGround` has it: what is new comes last, and while its player is laying
 * some of it, what has left keeps its place, to be taken back. With many new at once it has been dealt, and is as it came, unless it `refills` as
 * it is played. It is `sorted` only as its player chooses another order.
 */
export function onRack(pieces, sorted, order, isLaying, refills) {
    const tiles = pieces.map((piece) => JSON.stringify(piece));
    const isSorting = by && by !== order;
    const added = tiles.filter((tile) => !kept.includes(tile)).length;
    const isDealt = !refills && added > Math.max(1, Math.floor(tiles.length / 3));
    if (isSorting || isDealt || (added && added === tiles.length)) kept = [];
    by = order;

    const left = isSorting ? [...sorted] : [...pieces.keys()];
    const stayed = kept.flatMap((tile) => {
        const at = left.findIndex((position) => tiles[position] === tile);

        return at < 0 ? [] : left.splice(at, 1);
    });

    const standing = [...stayed, ...left];
    shown = standing.map((position) => tiles[position]);
    kept = isLaying ? [...kept, ...left.map((position) => tiles[position])] : shown;

    return standing;
}

/** Puts them all in any order. */
export function shuffle() {
    kept = kept.map((tile) => [Math.random(), tile]).sort(([a], [b]) => a - b).map(([, tile]) => tile);
}

/** Moves the tiles in each of those places to where they are listed. */
export function arrange(places) {
    kept = places.map((place) => shown[place]);
}
