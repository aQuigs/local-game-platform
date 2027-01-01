import { h, style } from './dom.js';
import { follow } from './drag.js';
import { CLEAR, LIFT, SIDE, UNDO, handOf } from './drawing.js';
import { sandTimer } from './tray.js';

/** Takes up the pen at that place among those of its sketch. The other way around, the place of the pen that this takes up. */
const penAt = (place) => CLEAR - 1 - place;

const colored = (dye) => dye && style({ pen: `var(--${dye.toLowerCase()})` });

let drawings = {};
let own;
let draw;

/** The place of the pen in hand. */
const penInHand = () => penAt(drawings[own]?.findLast((each) => each < CLEAR) ?? penAt(0));

function linesOf(done = []) {
    const lines = [];
    let pen = 0;
    let isDown = false;

    for (const each of done) {
        // What many hands did at once is no line to see
        if (handOf(each) >= 0) continue;
        if (each === UNDO) lines.pop();
        // As a line with nothing to it, for that to be taken back too
        else if (each === CLEAR) lines.push(...(lines.at(-1)?.points.length ? [{ points: [] }] : []));
        else if (each < CLEAR) pen = penAt(each);
        else if (each >= 0 && isDown) lines.at(-1).points.push(each);
        else if (each >= 0) lines.push({ pen, points: [each] });
        isDown = each >= 0;
    }

    return lines.slice(lines.findLastIndex(({ points }) => !points.length) + 1);
}

/** The lines of a sketch. A dot too is one, if to where it is. */
const traced = (sketch, pens) => linesOf(drawings[sketch]).map(({ pen, points }) => h('path', { style: colored(pens[pen]), d: `M${[points[0], ...points].map((point) => `${Math.floor(point / SIDE)} ${point % SIDE}`).join('L')}` }));

/** Shows what is now drawn on each sketch, without drawing the rest of the table again. */
export function showDrawings(now) {
    drawings = now;
    for (const sheet of document.querySelectorAll('.pad')) sheet.firstChild.replaceChildren(...traced(sheet.dataset.sketch, sheet.dataset.pens.split(' ')));
    const inHand = penInHand();
    document.querySelectorAll('.pens button').forEach((pen, place) => pen.setAttribute('aria-pressed', place === inHand));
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
    own = draws;
    draw = (...done) => act.draw(draws, done);

    function sheet({ label, pieces: [top], secret }) {
        if (top?.type === 'wordCard') return card(top);
        if (!top) return h(secret ? 'button' : 'div', { class: 'word-card back', onclick: secret && act.peek }, secret && 'Peek at your word');

        const { number, color = '', pens = [] } = top;

        return h('div', { class: `pad ${color}`, role: 'img', 'aria-label': label, 'data-own': number === draws, 'data-sketch': number, 'data-pens': pens.join(' ') }, h('svg', { viewBox: `0 0 ${SIDE} ${SIDE}` }, traced(number, pens)));
    }

    const [first, ...others] = piles.map(sheet);
    const button = (words, done) => h('button', { onclick: () => draw(done) }, words);
    const pens = (draws !== undefined && piles[0].pieces[0]?.pens) || [];
    const inHand = penInHand();
    const pen = (dye, place) => h('button', { style: colored(dye), 'aria-label': dye.toLowerCase(), 'aria-pressed': `${place === inHand}`, onclick: () => draw(penAt(place)) });

    return h('div', { class: 'desk' }, first, h('div', { class: 'pencil' }, sandTimer(timer), draws !== undefined && h('div', {}, button('Undo', UNDO), button('New sheet', CLEAR)), pens.length > 0 && h('div', { class: 'pens' }, pens.map(pen))), others);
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

    let isOwn = true;
    follow(down, (move) => {
        // A peek takes the sheet away, as does the end of a turn, and either ends the line for good
        isOwn &&= sheet.isConnected && sheet.dataset.own === 'true';
        // As many as there were since the last, for a quick line to be as round as it was drawn
        if (isOwn) draw(...points(move.getCoalescedEvents?.() ?? [move]));
    }, () => {});
});
