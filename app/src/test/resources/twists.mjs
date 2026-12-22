// Answers each line of TwistedTest, a finger's trail as `[time, x, y]` on a screen so wide, with how fast the page reads its way turned as it flicked

import { createInterface } from 'node:readline';

// What the page listens for, which nothing here tells of
globalThis.addEventListener = () => {};
const { twisted } = await import('./drag.js');

for await (const question of createInterface({ input: process.stdin })) {
    const { trail, across } = JSON.parse(question);
    console.log(twisted(trail, across));
}
