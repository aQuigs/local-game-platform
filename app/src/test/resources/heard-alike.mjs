// Answers each line of HeardAlikeTest with how the page differs from the app, if it does

import { createInterface } from 'node:readline';
import { beats, heard, isTurnOf, keptOf, later, rolling, ticking, wins } from './heard.mjs';

for await (const line of createInterface({ input: process.stdin })) {
    const [asked, seat, app, was, now, offered] = JSON.parse(line);
    const shown = now.view;
    const pieces = shown.piles.flatMap((pile) => pile.pieces).filter(Boolean);
    const won = wins(was, shown, seat).map(({ seat, bets, sum }) => `${seat} wins ${sum} by [${bets.map(({ id, paid }) => `${id.name}${id.seat ?? ''} ${paid}`).join(', ')}]`);
    const page = [...heard(was, shown, seat).sort(), ...[...pieces.flatMap(beats), ...later(was, shown, offered, seat)].map((beat) => beat.join(' ')), ...pieces.flatMap(keptOf).map(([cue, from, until]) => `${cue} kept ${from} ${until}`), ...won, ...[ticking(shown)].filter(Boolean).map(([cue, every]) => `${cue} every ${every}`), ...Object.entries(rolling(was, shown, seat, offered)).map(([cue, [volume, pace]]) => `${cue} at ${volume.toFixed(3)}, ${pace.toFixed(3)}`), ...(isTurnOf(now, seat) ? ['turn'] : [])].join();

    console.log(page === app ? '' : `${asked}: the app has ${app}, the page ${page}`);
}
