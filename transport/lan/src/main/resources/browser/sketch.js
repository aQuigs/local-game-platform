import { h } from './dom.js';
import { follow } from './drag.js';
import { sandTimer } from './tray.js';

// As the app's Drawing: how many places a sheet has across and down, and what a pencil does besides go to one of them
const SIDE = 1000;
const LIFT = -1;
const UNDO = -2;
const CLEAR = -3;

let drawings = {};
let draw;

function linesOf(done = []) {
    const lines = [];
    let isDown = false;

    for (const each of done) {
        if (each === UNDO) lines.pop();
        // As a line with nothing to it, for that to be taken back too
        else if (each === CLEAR) lines.push(...(lines.at(-1)?.length ? [[]] : []));
        else if (each >= 0 && isDown) lines.at(-1).push(each);
        else if (each >= 0) lines.push([each]);
        isDown = each >= 0;
    }

    return lines.slice(lines.findLastIndex((line) => !line.length) + 1);
}

/** A dot too is a line, if one to where it is. */
const traced = (sketch) => linesOf(drawings[sketch]).map((line) => `M${[line[0], ...line].map((point) => `${Math.floor(point / SIDE)} ${point % SIDE}`).join('L')}`).join('');

/** Shows what is now drawn on each sketch, without drawing the rest of the table again. */
export function showDrawings(now) {
    drawings = now;
    for (const line of document.querySelectorAll('.pad path')) line.setAttribute('d', traced(line.dataset.sketch));
}

/** How many lines there are to see. */
export const countLines = (now) => Object.values(now).flatMap(linesOf).length;

const card = ({ lines, at }) => h('div', { class: 'word-card' }, lines.map(({ mark, color, word }, index) => h('div', { class: `printed-${color} ${index === at ? 'chosen' : ''}` }, h('b', {}, mark), word)));

/** Each clue under its heading, on white, under the name of the game; any but the one that is read faded. */
const clues = ({ lines, at }) =>
    h('div', { class: 'clues-card' }, h('img', { src: 'balderdashlogo.webp', alt: '' }), h('div', {}, lines.map(({ mark, color, word }, index) => h('div', { class: `${color} ${at >= 0 && index !== at ? 'faded' : ''}` }, h('b', {}, mark), h('span', {}, word)))));

/** A card of words that lies on its own, as its [deck] prints it. */
export const wordCard = (piece, deck) => (deck === 'CLUES' ? clues : card)(piece);

/** Pads, of which the first is the one to look at, with the sand timer by it. Its owner draws on it while that is their sketch, and has their card on it while they peek. */
export function pads(piles, { timer, view: { draws } }, act) {
    drawings = act.drawings();
    draw = (...done) => act.draw(draws, done);

    function sheet({ label, pieces: [top], secret }) {
        if (top?.type === 'wordCard') return card(top);
        if (!top) return h(secret ? 'button' : 'div', { class: 'word-card back', onclick: secret && act.peek }, secret && 'Peek at your word');

        return h('svg', { class: `pad ${top.color ?? ''}`, viewBox: `0 0 ${SIDE} ${SIDE}`, role: 'img', 'aria-label': label, 'data-own': top.number === draws }, h('path', { 'data-sketch': top.number, d: traced(top.number) }));
    }

    const [first, ...others] = piles.map(sheet);
    const button = (words, done) => h('button', { onclick: () => draw(done) }, words);

    return h('div', { class: 'desk' }, first, h('div', { class: 'pencil' }, sandTimer(timer), draws !== undefined && h('div', {}, button('Undo', UNDO), button('New sheet', CLEAR))), others);
}

addEventListener('pointerdown', (down) => {
    const sheet = down.target.closest?.('.pad[data-own=true]');
    if (!sheet || down.button || !down.isPrimary) return;

    function points(events) {
        const { left, top, width, height } = sheet.getBoundingClientRect();
        const isOn = (part) => part >= 0 && part <= 1;
        const place = (part) => Math.floor(part * (SIDE - 1));

        // Off the sheet there is nothing to draw on
        return new Set(events.map(({ clientX, clientY }) => [(clientX - left) / width, (clientY - top) / height]).map(([x, y]) => (isOn(x) && isOn(y) ? place(x) * SIDE + place(y) : LIFT)));
    }

    down.preventDefault();
    // First, since the last line may have been cut short
    draw(LIFT, ...points([down]));
    follow(down, (move) => {
        // As many as there were since the last, for a quick line to be as round as it was drawn. A peek takes the sheet away, as does the end of a turn
        if (sheet.isConnected && sheet.dataset.own === 'true') draw(...points(move.getCoalescedEvents?.() ?? [move]));
    }, () => {});
});
