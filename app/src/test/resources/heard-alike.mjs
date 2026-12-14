// Answers each line of HeardAlikeTest with how the page differs from the app, if it does

import { createInterface } from 'node:readline';
import { beats, heard, struck } from './heard.mjs';

for await (const line of createInterface({ input: process.stdin })) {
    const [asked, app, was, shown] = JSON.parse(line);
    const pieces = shown.piles.flatMap((pile) => pile.pieces).filter(Boolean);
    const page = [...heard(was, shown).sort(), ...pieces.flatMap(beats).map((beat) => beat.join(' ')), ...struck(was, shown)].join();

    console.log(page === app ? '' : `${asked}: the app has ${app}, the page ${page}`);
}
