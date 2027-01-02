import { withLate } from './arriving.js';

const SVG = ['svg', 'g', 'image', 'use', 'circle', 'rect', 'path', 'text'];

// How far over what it points at a tip is, and how near the middle of the window, as wide as it may be, to stay in it
const ABOVE = 8;
const EDGE = 152;

// What an element answers to, and the timer that what is drawn on it runs by, which are no attributes of it
const PROPERTIES = ['onclick', 'onpointerdown', 'onkeydown', 'onsubmit', 'onchange', 'oninput', 'onfocus', 'timer'];

/** An element. Its children are elements or text, never markup: much of the text is what another player typed. */
export function h(tag, attributes = {}, ...children) {
    const space = SVG.includes(tag) ? 'http://www.w3.org/2000/svg' : 'http://www.w3.org/1999/xhtml';
    const node = document.createElementNS(space, tag);

    for (const [name, value] of Object.entries(attributes)) {
        if (PROPERTIES.includes(name)) node[name] = value;
        else if (value !== undefined && value !== false) node.setAttribute(name, name === 'style' ? withLate(value) : value);
    }
    node.append(...children.flat().filter(Boolean));

    return node;
}

/** The style of an element that has these `values` for what its looks are worked out from. */
export const style = (values) => Object.entries(values).map(([name, value]) => `--${name}: ${value}`).join('; ');

/** Which of these `looks` the host likes for `what`, or the classic one where this page does not know it. */
export const liked = (what, looks) => looks[document.documentElement.dataset[what]] ?? looks.CLASSIC;

/** A row of a table, with each of `columns` in a `cell`. */
export const row = (cell, ...columns) => h('tr', {}, columns.map((words) => h(cell, {}, `${words}`)));

/** `names` as a sentence lists them. */
export const listed = (names, type) => new Intl.ListFormat('en', { type }).format(names);

/** Says `words` over a `box` of the page for so many milliseconds, or until the pointer goes down first, and gives what puts it away sooner. Clicks go through it, and the first goes where it was meant. */
export function tip({ left, top, width }, words, lasts) {
    const said = h('div', { class: 'tip', role: 'status', style: `left: clamp(${EDGE}px, ${left + width / 2}px, calc(100vw - ${EDGE}px)); top: ${top - ABOVE}px` }, words);
    const gone = () => {
        said.remove();
        removeEventListener('pointerdown', gone);
        clearTimeout(going);
    };
    const going = setTimeout(gone, lasts);

    document.body.append(said);
    addEventListener('pointerdown', gone, { once: true });

    return gone;
}

// As the app's `ECHO_MILLIS`
const ECHO = 500;

/** Empties a field that has been sent, and again if the keyboard puts back what it had of it, as the app's `Echo`. */
export function clear(field) {
    const sent = ` ${field.value.trim()}`;
    let before = '';
    const wipe = () => {
        if (!before && sent.endsWith(` ${field.value.trim()}`)) field.value = '';
        before = field.value;
    };

    field.value = '';
    // Before anyone else hears of it
    field.addEventListener('input', wipe, true);
    setTimeout(() => field.removeEventListener('input', wipe, true), ECHO);
}

// How long why a try came to nothing is said where it was made, as in the app
const REFUSED = 3_000;
let unsay;

/** Says why a try came to nothing over the `box` of the page where it was made, for a while, in place of what was said of the one before, as the app's `RefusalTip`. */
export function sayWhy(box, words) {
    unsay?.();
    unsay = tip(box, words, REFUSED);
}

// What the pointer last went down on, as words selected out past the edge of a sheet end in a click beside it
let pressed;

/** A `sheet` over the whole page, which a click beside it closes, but none on what it says. */
export const overlay = (sheet, close, looks = '') => h('div', {
    class: `over ${looks}`,
    onpointerdown: ({ target }) => { pressed = target; },
    onclick: ({ target }) => { if (target === pressed && target.matches('.over')) close(); },
}, sheet);

/** Something to read over the whole page, with a button to `close` it that stays in view. */
export const overAll = (title, content, close, looks = '') => overlay(h('section', { class: `sheet ${looks}` }, h('h1', {}, title), content, h('footer', {}, h('button', { class: 'main', onclick: () => close() }, 'Close'))), close);

/** The way to the log that index.html keeps, wherever something may go wrong. */
export const logButton = () => h('button', { onclick: () => openLog() }, 'Log');

/** Makes `old` the same as `fresh`, keeping what it can, so that nothing under the pointer is replaced halfway through a click. */
export function update(old, fresh) {
    if (old.nodeName !== fresh.nodeName) {
        old.replaceWith(fresh);
        return;
    }
    if (old.nodeType === Node.TEXT_NODE) {
        if (old.data !== fresh.data) old.data = fresh.data;
        return;
    }

    for (const { name } of [...old.attributes]) {
        if (!fresh.hasAttribute(name)) old.removeAttribute(name);
    }
    for (const { name, value } of fresh.attributes) {
        if (old.getAttribute(name) !== value) old.setAttribute(name, value);
    }
    for (const name of PROPERTIES) old[name] = fresh[name];

    const children = [...fresh.childNodes];
    // What is gone by its key goes first, for none of the rest to be drawn anew as they close up
    if (old.lastElementChild?.hasAttribute('data-key')) {
        const keys = new Set(children.map((child) => child.dataset?.key));
        [...old.children].filter(({ dataset: { key } }) => key && !keys.has(key)).forEach((node) => node.remove());
    }
    // What is drawn over a piece as it turns, and chips on their way, go by themselves
    const were = [...old.childNodes].filter((node) => !node.matches?.('.was, .thrown'));
    were.splice(children.length).forEach((node) => node.remove());
    children.forEach((child, index) => {
        if (were[index]) update(were[index], child);
        else old.append(child);
    });
}
