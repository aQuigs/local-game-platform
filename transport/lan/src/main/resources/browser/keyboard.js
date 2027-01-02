import { clear, h } from './dom.js';
import { isPlain } from './offer.js';
import { penned, readable } from './paper.js';

/** With digits on top, and any other sign after the L, where there is room for one. Signs alone have larger keys, for which the last row has room for a key as wide as two. */
const rowsWith = (signs, letters = true) => (letters ? [signs.replace(/\D/g, ''), 'QWERTYUIOP', `ASDFGHJKL${signs.replace(/\d/g, '')}`, 'ZXCVBNM'].filter((row) => row) : signs.match(/.{1,6}/g));

/** What is typed as it reads, a number with its commas, as the app's `Move.Write.read`. */
const read = ({ text, letters = true }) => (letters ? text : text.replace(/\B(?=(\d{3})+$)/g, ','));

/** How what is typed reads so far, as the app's Move.Write has it. */
export function line(typed) {
    const { text, most, blanks, letters = true } = typed;
    if (blanks) return [...text].reduce((filled, letter) => filled.replace('_', letter), blanks);

    return letters ? `${text}_`.slice(0, most) : read(typed) + (text.length < most ? '_' : '');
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

// The device's own keyboard covers all of a window lower than this, as on a phone on its side. Any other is only moved up by it, and so may be lower than the app's `LeastWindow`
const isHigh = matchMedia('(min-height: 480px)');

/** Whether words and numbers are typed on the device's own keyboard, as the app's `typesOnDevice`. One that is up already may have made the window so low. */
export const typesOnDevice = () => isHigh.matches || document.activeElement?.dataset.typed !== undefined;

/** What the device's own keyboard types, in a field, if it can. */
export const fieldFor = ({ typed }) => (typed && isPlain(typed) && typesOnDevice() ? typed : undefined);

// So many letters take a second line on a phone
const LINE = 34;

// Between a field and the keyboard under it
const MARGIN = 6;

// How much of the page's height a keyboard leaves it at most
const LOWERED = .8;

/** What has the device's own keyboard type `text` in a field. It may be a secret or the answer itself, so no word is changed for one that the keyboard knows better. */
export const typing = (text, hint) => ({ 'data-typed': text, autocomplete: 'off', autocorrect: 'off', autocapitalize: 'characters', spellcheck: 'false', enterkeyhint: hint });

/** Where to type on the device's own keyboard, whose own key for it sends what is typed too, as the app's `TypedField`. */
export function typedField(typed, { retype, key }) {
    const text = read(typed);

    return h('textarea', {
        class: 'typed-in', rows: text.length > LINE ? 2 : 1, placeholder: 'Type here', 'aria-label': typed.word, inputmode: typed.letters === false ? 'numeric' : 'text', ...typing(text, 'send'),
        oninput: ({ target, inputType }) => {
            retype(target.value);
            // How some keyboards say Enter in the middle of a word
            if (inputType === 'insertLineBreak') key('Enter');
        },
        onkeydown: (event) => {
            if (event.key !== 'Enter' || event.isComposing) return;
            event.preventDefault();
            key('Enter');
        },
    });
}

const seen = new WeakSet();

/** Has a `field` show `typed`, with the caret before as much of it as it was. */
function put(field, typed) {
    const after = field.value.length - field.selectionEnd;
    const at = Math.max(0, typed.length - after);

    field.value = typed;
    // Safari would have it take the focus
    if (field === document.activeElement) field.setSelectionRange(at, at);
}

/** Has each field of the page show what is typed, which it may have in another case, or a keyboard would lose its place in the word. A new one is typed in at once, where no keyboard comes up for it, and none while the table `isCovered`, as by the chat. */
export function settleFields(isCovered) {
    for (const field of document.querySelectorAll('[data-typed]')) {
        const { typed } = field.dataset;

        if (!typed && field.value) clear(field);
        else if (field.value.toUpperCase() !== typed) put(field, typed);

        if (isCovered) {
            field.blur();
            seen.delete(field);
            continue;
        }
        if (field.matches('.typed-in, .at *') && !seen.has(field) && matchMedia('(pointer: fine)').matches && document.activeElement === document.body) field.focus({ preventScroll: true });
        seen.add(field);
    }
}

let lift = 0;

/** Has the field lie right over a keyboard that comes up over the page, with the table left where it is, for what is typed about to stay in sight. A browser would move all of it up instead. */
function keepOver({ type }) {
    const field = document.activeElement;
    if (!field?.matches('.typed-in')) return;

    const { height, scale } = visualViewport;
    const isUp = height * scale < document.documentElement.clientHeight * LOWERED;
    if (type === 'resize' && isUp) scrollTo(0, 0);
    lift = isUp ? Math.max(0, field.getBoundingClientRect().bottom + lift + MARGIN - visualViewport.offsetTop - height) : 0;
    document.documentElement.style.setProperty('--lift', `${lift}px`);
}

for (const type of ['resize', 'scroll']) visualViewport.addEventListener(type, keepOver);
// Until one comes up again, if any does
document.addEventListener('focusout', () => {
    lift = 0;
    document.documentElement.style.removeProperty('--lift');
});
