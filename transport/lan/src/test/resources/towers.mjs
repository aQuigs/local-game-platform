// Answers each line of TowerAlikeTest, a tower and what a finger does with it on its holder's screen, with all its host was told and, for each tick of a
// fall, how loud each hit in it is heard and how it all lies

import { createInterface } from 'node:readline';
import { Stacking } from './stacking.js';

for await (const question of createInterface({ input: process.stdin })) {
    const { tower, steps } = JSON.parse(question);
    const told = [];
    let stacking = new Stacking(tower);

    for (const [does, ...how] of steps) {
        stacking[does](...how);
        if (does !== 'tick') continue;

        // Its host shows it at once
        const report = stacking.report(told.at(-1) ?? tower);
        if (report) told.push(report);
    }

    const { thick, levels, rest } = tower;
    const fall = [];
    const last = told.at(-1) ?? tower;
    if (last.stage === 'FELL') {
        stacking = new Stacking({ ...last, thick, levels, rest });
        for (let tick = 0; tick < 150; tick++) {
            stacking.tick();
            fall.push({ hits: stacking.hits, lies: stacking.blocks.map(({ x, y, z, axes }) => [x, y, z, ...axes]) });
        }
    }
    console.log(JSON.stringify({ told, fall }));
}
