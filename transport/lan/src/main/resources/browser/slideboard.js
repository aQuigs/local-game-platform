import { h } from './dom.js';
import { colored, live } from './live.js';
import { CHANGE, FADE, LONGEST, SQUARES, at, isRunning, litAt, shown, slideAt } from './slides.js';

// All as in the app's SlideBoardFace.kt and SlideBoardCell.kt
const [WIDE, HIGH] = [1274, 970];
const [FIRST, APART] = [[158, 110], [191, 187.2]];
const [SLIDE, BULBS] = [148, 200];
const [BUTTON, DOME] = [[637, 584], 118];

// How many pictures showslides.webp has across and down, the last of which is the bulbs around a lit one, and what a picture is told by past its sheet
const [COLUMNS, ROWS, ROOM] = [10, 8, 1000];

const { put, redraw } = live('.slideboard canvas', draw);

// How long the light that a press stops had run when it was last drawn, which is when it stops, and what does that
let drawn = 0;
let stop;

// The board whose light last ran in a game that is only watched, and the timer it runs by there
let watched = {};

const middleOf = (square) => at(square).map((place, side) => FIRST[side] + APART[side] * place);

/** How much of a timer is gone, which stands still while the game holds. */
const gone = ({ lasts, left, end }) => Math.min(Math.max(Math.trunc(lasts - (end ? end - performance.now() : left)), 0), LONGEST);

/** Every board on the page, as How to play has some too, each by what it is told to be, but not among its data, which How to play takes from what it shows. */
function draw() {
    for (const canvas of document.querySelectorAll('.slideboard canvas')) face(canvas.getContext('2d'), JSON.parse(canvas.getAttribute('board')), canvas.timer, canvas.parentElement.matches('button'));
}

function face(pen, board, timer, isOffered) {
    const running = isRunning(board);
    const millis = running && timer ? gone(timer) : board.after ?? 0;
    if (isOffered) drawn = millis;

    put(pen, 'bigboard', [0, 0, WIDE, HIGH]);
    for (let square = 0; square < SQUARES; square++) {
        const slide = (which, alpha = 1) => picture(pen, board.slides[square][which] % ROOM, middleOf(square), SLIDE, alpha);
        const change = Math.floor(millis / CHANGE);
        const next = 1 - (CHANGE - millis % CHANGE) / FADE;

        slide(running ? shown(board, square, change) : slideAt(board, square, millis));
        if (running && next > 0) slide(shown(board, square, change + 1), next);
    }
    for (const square of running ? [litAt(board, millis)] : board.lit ?? []) picture(pen, COLUMNS * ROWS - 1, middleOf(square), BULBS);
    if (isOffered) button(pen);
    if (running && timer?.end && millis < LONGEST) redraw();
}

function picture(pen, number, [x, y], wide, alpha = 1) {
    pen.globalAlpha = alpha;
    put(pen, 'showslides', [x - wide / 2, y - wide / 2, wide, wide], COLUMNS, ROWS, number % COLUMNS, Math.floor(number / COLUMNS));
    pen.globalAlpha = 1;
}

function button(pen) {
    const [x, y] = BUTTON;
    const round = (fill, across, down = 0) => {
        pen.fillStyle = fill;
        pen.beginPath();
        pen.arc(x, y + down, DOME * across, 0, 2 * Math.PI);
        pen.fill();
    };

    round('#0009', 1.32, DOME * .1);
    round(colored(pen.createLinearGradient(0, y - DOME * 1.26, 0, y + DOME * 1.26), '#ffe27a', '#e0a21c', '#8a5a08'), 1.26);
    round('#0007', 1.05);
    round(colored(pen.createRadialGradient(x - DOME * .3, y - DOME * .45, 0, x - DOME * .3, y - DOME * .45, DOME * 1.5), '#ff8a78', '#e81c1c', '#8e0808'), 1);
    pen.fillStyle = colored(pen.createLinearGradient(0, y - DOME * .9, 0, y - DOME * .3), '#ffffffa6', '#fff0');
    pen.beginPath();
    pen.ellipse(x, y - DOME * .6, DOME * .6, DOME * .3, 0, 0, 2 * Math.PI);
    pen.fill();
    pen.fillStyle = '#fff';
    pen.font = `900 ${DOME * .62}px jost, sans-serif`;
    pen.textAlign = 'center';
    pen.textBaseline = 'middle';
    pen.fillText('STOP', x, y + DOME * .04);
}

/** The timer of a `board` that is only watched, from when it is first seen to run. */
function timerOf(board) {
    if (watched.board !== board) watched = { board, timer: { lasts: LONGEST, end: performance.now() + LONGEST } };

    return watched.timer;
}

/**
 * A board of slides, whose light runs by the table's timer. A pointer that comes down anywhere on it stops that, as a key does where it is the button
 * with the focus, and each square where the light may go is a button. A game that is only watched has no timer, so there the light runs from when it
 * is first seen to.
 */
export function slideBoard(pile, presses, timer, act) {
    const [board] = pile.pieces;
    const told = JSON.stringify(board);
    const canvas = Object.assign(h('canvas', { width: WIDE, height: HIGH, board: told }), { timer: document.body.classList.contains('played') ? timerOf(told) : timer });
    const isStopped = isRunning(board) && presses.length > 0;

    if (isStopped) stop = () => act.play({ ...presses[0], after: drawn });
    redraw();

    return h(isStopped ? 'button' : 'div', { class: 'slideboard', 'aria-label': pile.label, onclick: isStopped && (({ detail }) => detail || stop()) }, canvas, !isStopped && presses.map((press) => {
        const [x, y] = middleOf(press.button - 1);

        return h('button', { style: `left: ${x / WIDE * 100}%; top: ${y / HIGH * 100}%`, 'aria-label': `Square ${press.button}`, onclick: () => act.play(press) });
    }));
}

addEventListener('pointerdown', (down) => {
    if (down.button || !down.target.closest?.('button.slideboard')) return;

    down.preventDefault();
    stop();
});
