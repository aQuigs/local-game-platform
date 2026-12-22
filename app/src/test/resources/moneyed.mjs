// Answers each line of MoneyAlikeTest, the reels of a machine, with what they do and are heard with, as that has it

import { createInterface } from 'node:readline';
import { counted, counts, lasts, moneyHeard, moneyKept, settled, under } from './money.js';

for await (const question of createInterface({ input: process.stdin })) {
    const reels = settled(JSON.parse(question));
    const shown = [];
    for (let at = 0; at <= lasts(reels) + 500; at += 487) shown.push(counted(reels, at) + reels.from.map((_, reel) => (counts(reels, under(reels, at)[1], reel, at) ? '+' : '-')).join(''));
    const heard = moneyHeard(reels).map((beat) => beat.join('@'));
    const kept = moneyKept(reels).map(([cue, from, until, fades]) => `${cue}@${from}-${until}~${fades}`);

    console.log([lasts(reels), shown.join(' '), heard.join(' '), kept.join(' ')].join(' | '));
}
