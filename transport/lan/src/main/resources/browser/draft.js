// What this page has written on a form, as the app's `Draft` in Form.kt, which says why: a change to one is a change to both.

const isMarked = ({ lines }) => lines.some(({ mark }) => mark);

/** What is on a line of a form, with all this page has written on it as a `draft`: the line that is `at`, or another. */
export const textOn = (form, draft, line = draft.at) => (isMarked(form) ? undefined : draft.written[line]) ?? form.lines[line].text ?? '';

/** The next line with nothing on it, or once there is none, the next. */
function next(form, draft) {
    const others = form.lines.map((_, by) => (draft.at + by + 1) % form.lines.length);

    return others.find((line) => !textOn(form, draft, line).trim() && line !== draft.at) ?? others[0];
}

/** Whether a key is one for a letter, or for one of the signs that there are. */
export const isKey = ({ signs = '', letters = true }, key) => (letters && /^[A-Z]$/.test(key)) || signs.includes(key);

/** What is `typed` with `key` after the rest, where it fits, as the app's `Move.Write.plus`. */
export function plus(typed, key) {
    const { text, most, spaced, at } = typed;
    const fits = text.length < most && !(at && text.includes(key)) && (isKey(typed, key) || (key === ' ' && spaced && /[^ ]$/.test(text)));

    return fits ? { ...typed, text: text + key } : typed;
}

/** `text` with no accents on its letters. */
export const unaccented = (text) => text.normalize('NFD').replace(/\p{M}+/gu, '');

/** As it is typed on keys for letters alone, as the app's `String.keyed`. */
const keyed = (text) => unaccented(text).toUpperCase().replaceAll('&', ' AND ').replaceAll('-', ' ');

/** What is `typed` once a device's own keyboard has all of `text` in its field, as the app's `Move.Write.retyped`. */
export const retype = (typed, text) => [...keyed(text)].reduce(plus, { ...typed, text: '' });

/** What a line of a form takes. */
const onLine = (most, text = '') => ({ text, most, spaced: true });

/** A `draft` with `text` on a line of it. */
const write = (draft, line, text) => ({ ...draft, written: { ...draft.written, [line]: text } });

/** A `draft` once a device's own keyboard has a `line` read `text`, or all that fits of that, as the app's `Draft.retyped`. */
export const retyped = (draft, line, text, most) => write(draft, line, retype(onLine(most), text).text);

/** A `draft` once `key` has been touched on a form whose lines have room for so many letters. */
export function typedOnForm(form, draft, key, most) {
    const text = textOn(form, draft);
    const on = (at) => ({ ...draft, at: (at + form.lines.length) % form.lines.length });

    if (key === 'Enter') return on(next(form, draft));
    if (key === 'ArrowUp') return on(draft.at - 1);
    if (key === 'ArrowDown') return on(draft.at + 1);
    if (key === 'Backspace') return write(draft, draft.at, text.slice(0, -1));

    return write(draft, draft.at, plus(onLine(most, text), key).text);
}

/** What the host has yet to show of a `draft`, as after a line that was down: each line, and the text on it. */
export const unsent = (form, draft) => Object.entries(draft.written).map(([line, text]) => [Number(line), text]).filter(([line, text]) => (form.lines[line].text ?? '') !== text);

/** How long what is typed may wait to be sent, and how little time left has every key sent at once. */
const EVERY = 1_000;
const LAST = 2_000;

/** Keeps the host told by `send`, which answers whether there was anything to send, as the app's `Telling`, which says why: a change to one is a change to both. */
export function telling(send) {
    let resting;

    return function tell(left = Infinity) {
        if (resting && left > LAST) return;

        clearTimeout(resting);
        // Before anything is sent, as the page is drawn again with each move, which comes back here
        resting = setTimeout(() => {
            resting = undefined;
            tell();
        }, EVERY);
        if (send()) return;

        clearTimeout(resting);
        resting = undefined;
    };
}
