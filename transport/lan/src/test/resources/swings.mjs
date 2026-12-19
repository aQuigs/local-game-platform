// Answers each line of SwingAlikeTest, a toy and what a finger does with it a tick at a time on its holder's screen, with the toy as its host,
// which shows what it was last told and has it go on by itself, has it at each check

import { createInterface } from 'node:readline';
import { held, isAtRest, ticked } from './swing.js';

for await (const question of createInterface({ input: process.stdin })) {
    const { toy, path } = JSON.parse(question);
    const checks = [];
    let shows = toy;
    let holding;

    for (const step of path) {
        if (step === 'check') {
            checks.push(shows);
        } else if (step === 'onward') {
            while (!isAtRest(shows)) shows = ticked(shows);
            checks.push(shows);
            shows = { ...shows, kept: null };
        } else {
            holding = held(holding, shows, step);
            if (holding.isTold) shows = holding.toy;
        }
    }
    console.log(JSON.stringify(checks));
}
