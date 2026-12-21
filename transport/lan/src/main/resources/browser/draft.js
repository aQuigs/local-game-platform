// What this page has written on a form, as the app's `Draft` in Form.kt, which says why: a change to one is a change to both.

const LETTER = /^[A-Z]$/;

const isMarked = ({ lines }) => lines.some(({ mark }) => mark);

/** What is on a line of a form, with all this page has written on it as a `draft`: the line that is `at`, or another. */
export const textOn = (form, draft, line = draft.at) => (isMarked(form) ? undefined : draft.written[line]) ?? form.lines[line].text ?? '';

/** The next line with nothing on it, or once there is none, the next. */
function next(form, draft) {
    const others = form.lines.map((_, by) => (draft.at + by + 1) % form.lines.length);

    return others.find((line) => !textOn(form, draft, line).trim() && line !== draft.at) ?? others[0];
}

/** A `draft` once `key` has been touched on a form whose lines have room for so many letters. */
export function typedOnForm(form, draft, key, most) {
    const text = textOn(form, draft);
    const on = (at) => ({ ...draft, at: (at + form.lines.length) % form.lines.length });
    const write = (now) => ({ ...draft, written: { ...draft.written, [draft.at]: now } });

    if (key === 'Enter') return on(next(form, draft));
    if (key === 'ArrowUp') return on(draft.at - 1);
    if (key === 'ArrowDown') return on(draft.at + 1);
    if (key === 'Backspace') return write(text.slice(0, -1));

    return text.length < most && (LETTER.test(key) || (key === ' ' && (text.at(-1) ?? ' ') !== ' ')) ? write(text + key) : draft;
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
