// Answers each line of PacingAlikeTest with how long the page would hold its view

import { createInterface } from 'node:readline';
import { pacing } from './pacing.js';

const lines = new Map();

for await (const question of createInterface({ input: process.stdin })) {
    const { on, made, came, canAct, now } = JSON.parse(question);

    if (!lines.has(on)) lines.set(on, pacing());
    console.log(JSON.stringify(lines.get(on)(made, came, canAct, now)));
}
