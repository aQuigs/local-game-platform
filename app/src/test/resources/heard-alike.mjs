// Answers each line of HeardAlikeTest with how the page differs from the app, if it does

import { createInterface } from 'node:readline';
import { beats, heard, later, wins } from './heard.mjs';

for await (const line of createInterface({ input: process.stdin })) {
    const [asked, seat, app, was, shown] = JSON.parse(line);
    const pieces = shown.piles.flatMap((pile) => pile.pieces).filter(Boolean);
    const won = wins(was, shown, seat).map(({ seat, bets, ahead }) => `${seat} wins ${ahead} by [${bets.map(({ id, paid }) => `${id.name}${id.seat ?? ''} ${paid}`).join(', ')}]`);
    const page = [...heard(was, shown).sort(), ...[...pieces.flatMap(beats), ...later(was, shown)].map((beat) => beat.join(' ')), ...won].join();

    console.log(page === app ? '' : `${asked}: the app has ${app}, the page ${page}`);
}
