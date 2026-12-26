// Answers each line of InRowTest, a view and how many play, with whether the page has all but the first of them in one row, and how many are in each row of the grid under it

import { createInterface } from 'node:readline';
import { gridOf, scrolls } from './inrow.js';

for await (const line of createInterface({ input: process.stdin })) {
    const [view, players] = JSON.parse(line);

    const far = Array.from({ length: players - 1 }, (_, at) => ({ seat: at + 1 }));

    console.log(`${scrolls(view, far)} ${gridOf(view, far).map(({ length }) => length).join('+')}`);
}
