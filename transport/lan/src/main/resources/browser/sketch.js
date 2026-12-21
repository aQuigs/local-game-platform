import { h, style } from './dom.js';
import { follow } from './drag.js';
import { sandTimer } from './tray.js';

// As the app's Drawing: how many places a sheet has across and down, and what a pencil or a pen does besides go to one of them
const SIDE = 1000;
const LIFT = -1;
const UNDO = -2;
const CLEAR = -3;

/** Takes up the pen at that place among those of its sketch. The other way around, the place of the pen that this takes up. */
const penAt = (place) => CLEAR - 1 - place;

const colored = (dye) => dye && style({ pen: `var(--${dye.toLowerCase()})` });

let drawings = {};
let own;
let draw;

const isInHand = (place) => (drawings[own]?.findLast((each) => each < CLEAR) ?? penAt(0)) === penAt(place);

function linesOf(done = []) {
    const lines = [];
    let pen = 0;
    let isDown = false;

    for (const each of done) {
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

/** What is drawn on a sketch, with all that one of its pens draws in a row as one path. A dot too is a line, if one to where it is. */
function traced(sketch, pens) {
    const paths = [];

    for (const { pen, points } of linesOf(drawings[sketch])) {
        if (paths.at(-1)?.pen !== pen) paths.push({ pen, d: '' });
        paths.at(-1).d += `M${[points[0], ...points].map((point) => `${Math.floor(point / SIDE)} ${point % SIDE}`).join('L')}`;
    }

    return paths.map(({ pen, d }) => h('path', { style: colored(pens[pen]), d }));
}

/** Shows what is now drawn on each sketch, without drawing the rest of the table again. */
export function showDrawings(now) {
    drawings = now;
    for (const sheet of document.querySelectorAll('.pad')) sheet.replaceChildren(...traced(sheet.dataset.sketch, sheet.dataset.pens.split(' ')));
    document.querySelectorAll('.pens button').forEach((pen, place) => pen.setAttribute('aria-pressed', isInHand(place)));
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

        return h('svg', { class: `pad ${color}`, viewBox: `0 0 ${SIDE} ${SIDE}`, role: 'img', 'aria-label': label, 'data-own': number === draws, 'data-sketch': number, 'data-pens': pens.join(' ') }, traced(number, pens));
    }

    const [first, ...others] = piles.map(sheet);
    const button = (words, done) => h('button', { onclick: () => draw(done) }, words);
    const pens = piles.flatMap(({ pieces }) => pieces).find((piece) => piece?.number === draws)?.pens ?? [];
    const pen = (dye, place) => h('button', { style: colored(dye), 'aria-label': dye.toLowerCase(), 'aria-pressed': `${isInHand(place)}`, onclick: () => draw(penAt(place)) });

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
    follow(down, (move) => {
        // As many as there were since the last, for a quick line to be as round as it was drawn. A peek takes the sheet away, as does the end of a turn
        if (sheet.isConnected && sheet.dataset.own === 'true') draw(...points(move.getCoalescedEvents?.() ?? [move]));
    }, () => {});
});
