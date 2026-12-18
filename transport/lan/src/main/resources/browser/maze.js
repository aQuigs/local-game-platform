import { h, style } from './dom.js';
import { follow } from './drag.js';
import { live, mix } from './live.js';
import { MOST } from './offer.js';

// Of maze.webp, the board from straight above: so many pixels to a millimeter, and so many of frame on every side of the playing area
const PER_MM = 4;
const FRAME = 56;
const WIDE = 1216;
const HIGH = 1036;

// Of each picture on mazeballs.webp, the ball and then the ball sunk in a hole: so many millimeters around its middle
const AROUND = 24;

// How much smaller than the picture the boards shown small are drawn
const SMALL = .5;

// All as in the app's MazeBoard.kt: how far a full tilt leans the board, in degrees, and how far from the middle a pointer tilts it fully, in parts of half the playing area
const LEAN = 8;
const REACH = .75;

// As in the app's MazeBoard.kt: a tilt is sent as it is first offered and once either way of it has changed by more than this, at most once in so many
// milliseconds, and as it stays the same so many times more, so long apart, for one lost on the way
const STEP = 40;
const EVERY = 50;
const AGAIN = 2;
const RESEND = 1000;

const LEVEL = { aside: 0, ahead: 0 };

// One for every board, for each picture to be read only once
const { glide, put } = live('.maze canvas', (_, balls) => {
    for (const canvas of document.querySelectorAll('.maze canvas')) {
        if (balls[canvas.dataset.seat]) draw(canvas, balls[canvas.dataset.seat]);
    }
}, (from, to, by) => Object.fromEntries(Object.entries(to).map(([seat, ball]) => {
    const was = from[seat];
    if (!was || was.hole !== ball.hole || was.round !== ball.round) return [seat, ball];

    const [x, y] = mix([was.x, was.y], [ball.x, ball.y], by);
    return [seat, { ...ball, x, y }];
})));

// The ball alone, over the board that lies behind the canvas
function draw(canvas, { x, y, hole }) {
    const pen = canvas.getContext('2d');
    const size = AROUND * PER_MM;

    pen.setTransform(canvas.width / WIDE, 0, 0, canvas.width / WIDE, 0, 0);
    pen.clearRect(0, 0, WIDE, HIGH);
    put(pen, 'mazeballs', [FRAME + x * PER_MM / 10 - size / 2, HIGH - FRAME - y * PER_MM / 10 - size / 2, size, size], 2, 1, hole == null ? 0 : 1);
}

// What was last sent and when, what the pointer asks for, and what sends it while it is offered
let sent = LEVEL;
let sentAt = -Infinity;
let wanted = LEVEL;
let ontilt;
let waiting;
let healing;
let again = 0;

function send(isAgain = false) {
    clearTimeout(waiting);
    clearTimeout(healing);
    // Not once its player has left the table
    if (!document.querySelector('.maze .own')) ontilt = undefined;
    if (!ontilt) return;

    sent = wanted;
    sentAt = performance.now();
    ontilt(sent.aside, sent.ahead);
    again = isAgain ? again - 1 : AGAIN;
    if (again > 0) healing = setTimeout(() => send(true), RESEND);
}

/** How this seat's board leans: as its player's hand has it while it is theirs to tilt, without waiting on the host, and level otherwise. */
function leaning() {
    const { aside, ahead } = ontilt ? wanted : LEVEL;

    return style({ aside: `${aside / MOST * LEAN}deg`, ahead: `${ahead / MOST * LEAN}deg` });
}

/** Sends a tilt that has changed enough, as soon as it may, or one that levels the board at once. */
function tiltTo(aside, ahead, isLetGo = false) {
    wanted = { aside, ahead };
    clearTimeout(waiting);
    document.querySelector('.maze .own canvas')?.setAttribute('style', leaning());

    const moved = Math.max(Math.abs(aside - sent.aside), Math.abs(ahead - sent.ahead));
    if (isLetGo ? !moved : moved <= STEP) return;

    const wait = isLetGo ? 0 : sentAt + EVERY - performance.now();
    if (wait > 0) waiting = setTimeout(send, wait);
    else send();
}

/**
 * Every seat's maze with how far it got: `seat`'s large under all the others' small, in the order of `piles`, or all alike and named for one without
 * a seat, as the app's MazeBoard has it. While `tilt` is offered, its own leans toward where it is pressed and held.
 */
export function mazeBoards(piles, players, seat, tilt) {
    const own = piles.find(({ id }) => id.seat === seat);
    const others = piles.filter((pile) => pile !== own);
    const across = piles.length > 4 ? 3 : piles.length > 1 ? 2 : 1;

    const board = ({ id, label }, isOwn = false) => h('figure', { class: isOwn ? 'own' : '' },
        h('canvas', { width: WIDE * (isOwn ? 1 : SMALL), height: HIGH * (isOwn ? 1 : SMALL), 'data-seat': id.seat, role: 'img', 'aria-label': `${players[id.seat]} ${label}`, style: isOwn ? leaning() : undefined }),
        // Whose it is only to one without a seat, as for everyone else the names over the boards already tell
        h('figcaption', {}, !own && h('span', {}, players[id.seat]), h('span', {}, label)));

    const offered = own && tilt;
    if (offered && !ontilt) waiting = setTimeout(send);
    // Nothing is waited for while it is not offered
    if (!offered) {
        clearTimeout(waiting);
        clearTimeout(healing);
        sent = wanted = LEVEL;
    }
    ontilt = offered;
    glide(Object.fromEntries(piles.map(({ id, pieces: [{ x, y, hole, round }] }) => [id.seat, { x, y, hole, round }])));

    if (!own) return h('div', { class: 'maze live watched', style: style({ across, down: Math.ceil(piles.length / across) }) }, piles.map((pile) => board(pile)));

    return h('div', { class: 'maze live', style: style({ others: others.length }) },
        others.length > 0 && h('div', { class: 'others' }, others.map((pile) => board(pile))),
        board(own, true));
}

addEventListener('pointerdown', (down) => {
    // On the board, not its caption
    if (!down.target.closest?.('.maze .own canvas') || !ontilt || down.button) return;

    down.preventDefault();
    const tilting = (along, length) => Math.min(Math.max(Math.round(along / (REACH * length / 2) * MOST), -MOST), MOST);

    // By where it lies level, which is all the board leans around: where its figure is, over the caption, and as high as it is laid out, which its lean leaves be
    function toward({ clientX, clientY }) {
        const own = document.querySelector('.maze .own');
        if (!own) return;

        const { left, top, width } = own.getBoundingClientRect();
        const height = own.querySelector('canvas').offsetHeight;
        tiltTo(tilting(clientX - left - width / 2, width * (1 - 2 * FRAME / WIDE)), tilting(top + height / 2 - clientY, height * (1 - 2 * FRAME / HIGH)));
    }

    toward(down);
    follow(down, toward, () => tiltTo(0, 0, true));
});
