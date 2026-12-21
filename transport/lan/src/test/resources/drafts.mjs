// Answers each line of DraftAlikeTest with where the page would then write, what it has on each line and what its host is still to hear, as Kotlin writes them

import { createInterface } from 'node:readline';
import { textOn, typedOnForm, unsent } from './draft.js';

let draft;

for await (const question of createInterface({ input: process.stdin })) {
    const { at, key, most, form } = JSON.parse(question);

    draft = form ? typedOnForm(form, draft, key, most) : { at, written: {} };
    console.log(form ? `${draft.at} [${form.lines.map((_, line) => textOn(form, draft, line)).join(', ')}] {${unsent(form, draft).map(([line, text]) => `${line}=${text}`).join(', ')}}` : '');
}
