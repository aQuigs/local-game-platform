import { h } from './dom.js';
import { penned, readable } from './paper.js';

/** With digits on top, and any other sign after the L, where there is room for one. */
const rowsWith = (signs, letters = true) => (letters ? [signs.replace(/\D/g, ''), 'QWERTYUIOP', `ASDFGHJKL${signs.replace(/\d/g, '')}`, 'ZXCVBNM'].filter((row) => row) : [signs]);

/** How what is typed reads so far, as the app's Move.Write has it. */
const line = ({ text, most, blanks }) => (blanks ? [...text].reduce((filled, letter) => filled.replace('_', letter), blanks) : `${text}_`.slice(0, most));

/** What is typed so far, in room that is kept for it. */
export function typedLine(typed) {
    const shown = typed ? readable(line(typed)) : '';

    return h('output', { class: 'typed', 'aria-live': 'polite', style: `--letters: ${shown.length || 1}` }, shown);
}

/** Keys to call a letter or one of the signs, or to type with, as the app's Keyboard.kt. */
export function keyboard({ typed, keys }, signs, act) {
    const button = (name, looks, isLive, label = name) => h('button', { class: looks, disabled: !isLive, 'aria-label': label, onclick: () => act.key(name) }, { Backspace: '⌫', ' ': '␣' }[name] ?? (name === '^' ? penned(name) : name));
    const key = (name) => button(name, '', typed || keys.has(name), name === '^' ? 'Batman symbol' : name);
    const rows = rowsWith(signs, typed?.letters);

    return h('div', { class: 'keyboard' },
        typedLine(typed),
        rows.map((row) => {
            const isEdited = typed && row === rows.at(-1);

            return h('div', {},
                isEdited && button(' ', 'wide', typed.spaced, 'Space'),
                [...row].map(key),
                isEdited && button('Backspace', 'wide', true));
        }),
    );
}
