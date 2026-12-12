// Answers each line of HeardAlikeTest with how the page differs from the app, if it does

import { createInterface } from 'node:readline';
import { heard } from './heard.mjs';

for await (const line of createInterface({ input: process.stdin })) {
    const [asked, app, was, shown] = JSON.parse(line);
    const page = heard(was, shown).sort().join();

    console.log(page === app ? '' : `${asked}: the app has ${app}, the page ${page}`);
}
