// Answers each line of GripsAlikeTest with what the page makes of the same fingers

import { createInterface } from 'node:readline';
import { dotsOf, Grips } from './grips.js';

let grips;

function answer({ seat, slop, events, mat, spins, live, now, isHolding }) {
    if (!mat) {
        grips = new Grips(seat, slop);
        return null;
    }
    for (const [what, id, x, y] of events) {
        if (what === 'down') grips.down(id, [x, y], now);
        else if (what === 'moved') grips.moved(id, [x, y], now);
        else grips.up(id, now, what === 'taken');
    }

    const made = grips.moves(mat, spins, live, dotsOf(400, 600), now, isHolding);

    return { made, taken: grips.taken ?? null, due: grips.due ?? null };
}

for await (const line of createInterface({ input: process.stdin })) console.log(JSON.stringify(answer(JSON.parse(line))));
