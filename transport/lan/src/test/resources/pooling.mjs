// Answers each line of PoolAlikeTest, a table with how its cue was held and is, how far it is drawn, and where a finger goes, with all that comes of it

import { createInterface } from 'node:readline';
import { at, off, placed, stroke, swept, towardOf } from './cueing.js';
import { called, holding, marked, sighted, slid, stick, struck, tipOf, tipped, turned } from './pooling.js';

for await (const line of createInterface({ input: process.stdin })) {
    const [table, was, now, by, finger, then] = JSON.parse(line);
    const kept = turned(table, was, now);
    const tip = tipped(now, slid(tipOf(now), finger));

    console.log(JSON.stringify([
        sighted(table, now).flat().map((each) => each ?? -1), [...(called(table, now) ?? [-1, -1]), marked(table, called(table, now))?.number ?? -1], stick(table.balls, now, by).flat(), table.inHand ? holding(table, finger) : finger, [swept(at(now), finger, then), towardOf(by * 40 - 20)],
        [tip.aside, tip.above], [kept.ball ?? -1, kept.pocket ?? -1], [placed(now, finger).x, placed(now, finger).y], ['ball', 'pocket', 'fast', 'toward'].map((name) => struck(table, now, 1000, by - .5)[name] ?? -1),
        [off(at(now), finger, then, table.strays), stroke(finger[1] * 20, by * 40, then[1] * 20, finger[0] * 9000) ?? -1],
    ]));
}
