// Answers each line of ChainAlikeTest with how the page lays out the same line: the middle and the turn of one domino after another

import { createInterface } from 'node:readline';
import { chained } from './chain.js';

for await (const line of createInterface({ input: process.stdin })) {
    console.log(JSON.stringify(chained(...JSON.parse(line)).flat().flatMap(({ x, y, turn }) => [x, y, turn])));
}
