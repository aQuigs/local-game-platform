// Answers each line of HeardAlikeTest with how the page differs from the app, if it does

import { createInterface } from 'node:readline';
import { heard, hits } from './heard.mjs';

for await (const line of createInterface({ input: process.stdin })) {
    const [asked, app, was, shown] = JSON.parse(line);
    const props = shown.piles.flatMap(({ pieces }) => pieces).filter((piece) => ['chipDrop', 'climb', 'roulette'].includes(piece?.type));
    const page = [...heard(was, shown).sort(), ...props.flatMap(hits)].join();

    console.log(page === app ? '' : `${asked}: the app has ${app}, the page ${page}`);
}
