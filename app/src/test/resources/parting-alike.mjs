// Answers each line of PartingAlikeTest with what the page makes of the same lane: its partings and its ends, by name, and how many rows it takes

import { createInterface } from 'node:readline';
import { laneOf, rowsOf } from './parting.js';

const named = ({ id }) => id.name;

for await (const line of createInterface({ input: process.stdin })) {
    const lane = laneOf(JSON.parse(line));

    console.log(JSON.stringify([lane.partings.map(([from, others]) => [from, ...others].map(named)), [lane.ends.map(named)], [2, 3, 4, 5, 6, 7].map((abreast) => [`${rowsOf(lane, abreast)}`])]));
}
