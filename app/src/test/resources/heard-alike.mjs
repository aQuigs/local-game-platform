// Answers each line of HeardAlikeTest with how the page differs from the app, if it does

import { createInterface } from 'node:readline';
import { beats, chuteRolling, heard, later, rolling, ticking, wins } from './heard.mjs';
import { slotKept, whole } from './reels.js';

for await (const line of createInterface({ input: process.stdin })) {
    const [asked, seat, app, was, shown, offered] = JSON.parse(line);
    const pieces = shown.piles.flatMap((pile) => pile.pieces).filter(Boolean);
    const won = wins(was, shown, seat).map(({ seat, bets, sum }) => `${seat} wins ${sum} by [${bets.map(({ id, paid }) => `${id.name}${id.seat ?? ''} ${paid}`).join(', ')}]`);
    const page = [...heard(was, shown, seat).sort(), ...[...pieces.flatMap(beats), ...later(was, shown, offered)].map((beat) => beat.join(' ')), ...pieces.filter(({ type }) => type === 'slotScreen').flatMap((screen) => slotKept(whole(screen))).map(([cue, from, until]) => `${cue} kept ${from} ${until}`), ...won, ...[ticking(shown)].filter(Boolean).map(([cue, every]) => `${cue} every ${every}`), ...[rolling(was, shown)].filter(Boolean).map((fast) => `rolling ${fast.toFixed(3)}`), ...(chuteRolling(was, shown) ? ['chute rolling'] : [])].join();

    console.log(page === app ? '' : `${asked}: the app has ${app}, the page ${page}`);
}
