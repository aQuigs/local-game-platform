// Answers each line of GroomingAlikeTest, a sheet and what magnets do on it, with where all its filings are then, by the numbers their floats are kept as

import { createInterface } from 'node:readline';
import { Grooming } from './grooming.js';

const bits = (floats) => [...new Int32Array(floats.buffer)];

for await (const question of createInterface({ input: process.stdin })) {
    const { sheet, done } = JSON.parse(question);
    const grooming = new Grooming(sheet);

    for (const entry of done) grooming.add(entry);
    while (grooming.isWaiting) grooming.step();
    console.log(JSON.stringify([...[grooming.x, grooming.y, grooming.c, grooming.s].map(bits), [...grooming.by]]));
}
