// Answers each line of DraftAlikeTest with where the page would then write, what it has on each line and what its host is still to hear, as Kotlin writes them

import { createInterface } from 'node:readline';
import { retyped, textOn, typedOnForm, unsent } from './draft.js';

let draft;

for await (const question of createInterface({ input: process.stdin })) {
    const { at, key, line: on, text: whole, most, form } = JSON.parse(question);

    if (whole !== undefined) draft = retyped(draft, on, whole, most);
    else draft = form ? typedOnForm(form, draft, key, most) : { at, written: {} };
    console.log(form ? `${draft.at} [${form.lines.map((_, line) => textOn(form, draft, line)).join(', ')}] {${unsent(form, draft).map(([line, text]) => `${line}=${text}`).join(', ')}}` : '');
}
