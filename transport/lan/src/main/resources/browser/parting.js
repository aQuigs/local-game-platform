// How a chain that parts lies in its lane. The app's `Lane` and `LanesFit` have why each thing is as it is

/** How wide an end is, in pieces, and how many of them a parting is across. */
export const END = 2.4;
export const PARTING = 2;
const ABREAST = [2, 3, 4, 5, 6, 7];

/** How the `chains` of one lane end, and their partings still to be filled, each as the chain that parts and those that go on from it. */
export function laneOf(chains) {
    const goingOn = ({ id }) => chains.filter(({ place }) => place?.type === 'branch' && place.pile.name === id.name);
    const partings = chains.map((chain) => [chain, goingOn(chain)]).filter(([, others]) => others.some(({ pieces }) => !pieces.length));

    return { partings, ends: chains.filter((chain) => !goingOn(chain).length && !partings.some(([, others]) => others.includes(chain))) };
}

/** How many rows a lane takes with so many ends `abreast`, beside its partings, one under another, and then below them. */
export function rowsOf({ partings, ends }, abreast) {
    const parting = partings.reduce((all, [, others]) => all + others.length, 0);

    return Math.max(parting, Math.ceil((ends.length + parting * PARTING) / abreast));
}

/** How wide a piece is in these `lanes`, with as many ends abreast as leave it widest. */
export const tallOf = (lanes) => `min(44px, var(--wide) / 6.3, max(22px, ${ABREAST.map((abreast) => `min(var(--wide) / ${END * abreast}, (100vh - 420px) / ${lanes.reduce((all, lane) => all + rowsOf(lane, abreast), 0)} - var(--gap))`).join(', ')}))`;
