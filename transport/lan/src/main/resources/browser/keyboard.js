import { h } from './dom.js';
import { penned, readable } from './paper.js';

/** With digits on top, and any other sign after the L, where there is room for one. Signs alone have larger keys, for which the last row has room for a key as wide as two. */
const rowsWith = (signs, letters = true) => (letters ? [signs.replace(/\D/g, ''), 'QWERTYUIOP', `ASDFGHJKL${signs.replace(/\d/g, '')}`, 'ZXCVBNM'].filter((row) => row) : signs.match(/.{1,6}/g));

/** How what is typed reads so far, as the app's Move.Write has it. */
export function line({ text, most, blanks, letters = true }) {
    if (blanks) return [...text].reduce((filled, letter) => filled.replace('_', letter), blanks);

    return letters ? `${text}_`.slice(0, most) : text.replace(/\B(?=(\d{3})+$)/g, ',') + (text.length < most ? '_' : '');
}

/** What is typed so far, in room that is kept for it. */
export function typedLine(typed) {
    const shown = typed ? readable(line(typed)) : '';

    return h('output', { class: `typed ${shown.length > 30 ? 'long' : ''}`, 'aria-live': 'polite', style: `--letters: ${shown.length || 1}` }, shown && h('span', {}, shown));
}

/** Keys to call a letter or one of the signs, or to type with, as the app's Keyboard.kt. */
export function keyboard({ typed, keys, fill }, signs, act) {
    const button = (name, looks, isLive, label = name) => h('button', { class: looks, disabled: !isLive, 'aria-label': label, onclick: () => act.key(name) }, { Backspace: '⌫', Enter: '⏎', ' ': '␣' }[name] ?? (name === '^' ? penned(name) : name));
    const key = (name) => button(name, '', typed || fill || keys.has(name), name === '^' ? 'Batman symbol' : name);
    const hasLetters = typed?.letters ?? true;
    const rows = rowsWith(signs, hasLetters);

    return h('div', { class: 'keyboard' },
        !fill && typedLine(typed),
        rows.map((row) => {
            const isEdited = (typed || fill) && row === rows.at(-1);

            return h('div', {},
                isEdited && hasLetters && button(' ', 'wide', fill || typed.spaced, 'Space'),
                [...row].map(key),
                fill && row.endsWith('L') && button('Enter', '', true, 'Next line'),
                isEdited && button('Backspace', hasLetters ? 'wide' : 'double', true));
        }),
    );
}
