// Answers each line of SpunAlikeTest, two views of a thing and how far it is from the one to the other, with how it is turned there

import { createInterface } from 'node:readline';
import { spunBetween } from './spin.js';

for await (const question of createInterface({ input: process.stdin })) {
    const [from, to, by] = JSON.parse(question);
    console.log(JSON.stringify(spunBetween(from, to, by)));
}
