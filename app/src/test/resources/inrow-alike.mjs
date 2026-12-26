// Answers each line of InRowTest, a view and how many play, with whether the page has all but the first of them in one row

import { createInterface } from 'node:readline';
import { scrolls } from './inrow.js';

for await (const line of createInterface({ input: process.stdin })) {
    const [view, players] = JSON.parse(line);

    console.log(scrolls(view, Array.from({ length: players - 1 }, (_, at) => ({ seat: at + 1 }))));
}
