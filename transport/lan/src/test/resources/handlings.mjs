// Answers each line of HandlingAlikeTest with how the page would have the hand lie

import { createInterface } from 'node:readline';
import { after, movedSince, over, positionsOf, put } from './handling.js';

for await (const question of createInterface({ input: process.stdin })) {
    const [[lies, moved, other], [before, now]] = JSON.parse(question);

    console.log(JSON.stringify([{ order: positionsOf(lies) }, put(lies, { up: [], ...moved }), over(lies, other), after(lies, before, now), { order: movedSince(other.order, lies.order) }]));
}
