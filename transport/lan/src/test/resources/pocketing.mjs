// Answers each line of PocketAlikeTest, a board with how its cue was held and is, how far it is drawn, and where a finger goes, with all that comes of it

import { createInterface } from 'node:readline';
import { holding, left, sideOf, sighted, stick, struck, turned } from './pocketing.js';

for await (const line of createInterface({ input: process.stdin })) {
    const [board, was, now, by, finger] = JSON.parse(line);

    console.log(JSON.stringify([
        sighted(board, now).flat().map((each) => each ?? -1), stick(board, now, by).flat(), holding(board, finger), [turned(board, was, now).toward], [sideOf(board, finger)],
        ['fast', 'toward'].map((name) => struck(board, now, 1000, by - .5)[name]), [left(board, 0), left(board, 1)],
    ]));
}
