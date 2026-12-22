// Answers each line of SlotsAlikeTest, a machine's screen, with when each thing in its spin happens and how long all of it takes

import { createInterface } from 'node:readline';
import { lasts, timesOf, whole } from './reels.js';

for await (const question of createInterface({ input: process.stdin })) {
    const screen = whole(JSON.parse(question));
    const times = timesOf(screen);
    console.log(JSON.stringify(times ? [...times.stops, times.stood, times.wild, times.pays, times.done, times.isBig, ...times.flights, ...(times.blow ? [times.blow.leaves, times.blow.swells, times.blow.grows] : []), lasts(screen)] : [lasts(screen)]));
}
