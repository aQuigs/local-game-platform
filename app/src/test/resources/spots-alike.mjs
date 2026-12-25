// Answers what the app's FingerSpots and FingerKept say too, by the page's own spots.js: a line of answers for each line of questions
import { readFileSync } from 'node:fs';
import { Kept, spotAt } from './spots.js';

let kept;

for (const line of readFileSync(0, 'utf8').trim().split('\n')) {
    const { spots, index, millis, starts, down, up, isTaken, off, isDown, live, now, isHolding } = JSON.parse(line);

    if (spots) {
        console.log(JSON.stringify(spotAt(spots, index, millis)));
        continue;
    }

    if (starts) kept = new Kept();
    if (down !== undefined) kept.down(down, true);
    if (up !== undefined) kept.letGo(up, isTaken);
    if (off) kept.letGo();
    const move = kept.move(isDown, live, now, isHolding);
    console.log(JSON.stringify({ move: move ?? null, due: kept.due ?? null }));
}
