// Answers each line of HeardAlikeTest with how the page differs from the app, if it does

import { createInterface } from 'node:readline';
import { heard, isCalled, isTurnOf, later, rolling, ticking } from './heard.mjs';
import { wanted } from './wanted.js';

for await (const line of createInterface({ input: process.stdin })) {
    const [asked, seat, app, before, now, offered] = JSON.parse(line);
    const [was, shown] = [before.view, now.view];
    const page = [...heard(was, shown).sort(), ...later(was, shown, offered).map((beat) => beat.join(' ')), ...[ticking(shown)].filter(Boolean).map(([cue, every]) => `${cue} every ${every}`), ...Object.entries(rolling(was, shown, offered)).map(([cue, [volume, pace]]) => `${cue} at ${volume.toFixed(3)}, ${pace.toFixed(3)}`), ...(isTurnOf(now, seat) ? ['turn'] : []), ...(isCalled(before, now, seat, before) ? ['called'] : []), ...(isCalled(null, now, seat, null) ? ['called at first'] : []), `wants [${wanted(shown.piles).join(', ')}]`].join();

    console.log(page === app ? '' : `${asked}: the app has ${app}, the page ${page}`);
}
