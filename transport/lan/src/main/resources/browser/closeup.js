import { h, style, tip } from './dom.js';
import { follow, hasMoved, onHold } from './drag.js';
import { deckOfPrint, lookOf } from './pieces.js';
import { HEADS } from './prints.js';

// How much of the window a piece takes up at most
const ROOM = { width: .92, height: .7 };

// How many times its size a board is, and how far over a finger that hides it, in pixels, what it is on is shown
const ZOOM = 2.5;
const LIFT = 80;

// How far from its size, as a part of that, a piece may come out as it is rounded
const OFF = .03;

// How large a note is written on a card, for how wide that is, and how much of its back all of it may take
const WRITTEN = { most: .12, least: .06, step: .004 };
const FILLED = .85;

// As the app's `Piece.isFaceSeen`
const FACE_SEEN = ':is(.card[data-face]:not(.orb, .model, [data-face$=undefined]), .flap:not(.shut), .portrait:not(:has(> i)), .headshot:not(.faceless))';
const FACE_UP = `.table ${FACE_SEEN}`;

// Flagged once the tip on holding a piece has been shown, as the app's `HOLD_TIP`
const HOLD_TIP = 'tip:hold';
let isTipped = Boolean(localStorage.getItem(HOLD_TIP));

// How long it shows, unless the pointer goes down first, as in the app
const TIP = 5_000;

const isCard = (piece, pileOf) => piece.dataset.die === undefined && lookOf(pileOf(piece.closest('[data-pile]')?.dataset.pile) ?? {}).isCard;

/** What is under that point of the page, even if clicks go through it. */
function under(page, x, y) {
    page.classList.add('sought');
    const found = document.elementFromPoint(x, y);
    page.classList.remove('sought');

    return found;
}

/** How large all that is written on a piece is, but for its zoom. */
const printOf = (piece) => [...piece.querySelectorAll('*')].map((node) => parseFloat(getComputedStyle(node).fontSize));

/** What lies over all of a card called `print` but its name once it is turned over, with a `note` to read, as in the app's NoteFace. */
const overleaf = (print, note) => h('span', { class: 'overleaf', style: style({ head: HEADS[deckOfPrint({ print })] ?? 0 }) }, note.map((said) => h('span', {}, said)));

/** Writes a note as large as all of it fits, as the app's NoteFace has it. */
function fill(note) {
    const isOver = () => note.lastChild.offsetTop + note.lastChild.offsetHeight - note.firstChild.offsetTop > note.offsetHeight * FILLED;

    for (let written = WRITTEN.most; written > WRITTEN.least; written -= WRITTEN.step) {
        note.style.setProperty('--written', written);
        if (!isOver()) return;
    }
}

/**
 * What lies under the pointer, large: a piece that is face up in the middle of the window, or a printed board about that point of it, unless that is a card. It is a
 * copy of the page with all else hidden, so it tells no more than that does. `aim` moves it along with the pointer, and `pileOf` finds a pile by its key. A piece with
 * a note, as `noteOn` has it, turns over to it, and `stay` keeps it there until the next click.
 */
function enlarged(at, isRace, pileOf, noteOn) {
    const page = document.getElementById('page');
    const found = under(page, at.clientX, at.clientY);
    const piece = found?.closest(FACE_UP);
    const board = piece && isCard(piece, pileOf) ? null : found?.closest('.board.printed');
    const held = board ?? piece;
    if (!held || isRace && !held.matches('.worded')) return null;
    const note = !board && noteOn(held);
    const { print } = held.dataset;

    const [{ width, height }, box] = [page, held].map((node) => node.getBoundingClientRect());
    const copy = page.cloneNode(true);
    const looked = copy.querySelectorAll('*')[[...page.querySelectorAll('*')].indexOf(held)];
    looked.classList.add('looked-at');
    // One that lies sideways is shown upright
    looked.classList.remove('can', 'dim', 'sideways', ...(looked.matches('.scanned.turned') ? ['broad', 'turned'] : []));
    Object.assign(copy.style, { width: `${width}px`, height: `${height}px` });
    const canvases = page.querySelectorAll('canvas');
    // A copy of one is blank
    copy.querySelectorAll('canvas').forEach((canvas, at) => canvas.getContext('2d')?.drawImage(canvases[at], 0, 0));
    const back = note && overleaf(print, note);
    if (back) looked.append(back);
    // With a listener of its own, or Safari on an iPhone tells the window of no click on it
    const node = h('div', { class: 'closeup', onclick() {} }, h('div', {}, copy));
    document.body.append(node);

    // All of it is measured by how wide a card is there, which Safari zooms rightly only once it is in pixels, as any margin tells it
    looked.style.scrollMargin = 'var(--card)';
    const card = parseFloat(getComputedStyle(looked).scrollMarginTop);
    // A piece in whole ones, or Chrome shows an edge of what is next to its picture on the sheet that it is from
    looked.style.setProperty('--card', `${board ? card : Math.round(card)}px`);

    // As it lies in the copy, since the one on the page may be on its way there
    const lies = looked.getBoundingClientRect();
    const size = board ? ZOOM : Math.min(innerWidth * ROOM.width / lies.width, innerHeight * ROOM.height / lies.height);
    const small = printOf(looked);
    // Laid out anew at that size, or its small print would stay as roughly set as that is when it is too small to read
    copy.style.zoom = size;
    let is = looked.getBoundingClientRect();
    const isMisshapen = ['width', 'height'].some((way) => Math.abs(is[way] / lies[way] / size - 1) > OFF);
    // But Safari zooms twice what is measured by the container it is in, as the letter of a tile
    if (isMisshapen || printOf(looked).some((large, at) => large > small[at] * (1 + OFF))) {
        Object.assign(copy.style, { zoom: '', scale: size, transformOrigin: '0 0' });
        is = looked.getBoundingClientRect();
    }

    function aim({ clientX: x, clientY: y }) {
        const [across, down, toX, toY] = board ? [(x - box.left) / box.width, (y - box.top) / box.height, x, y - LIFT] : [.5, .5, innerWidth / 2, innerHeight / 2];

        copy.parentNode.style.translate = `${toX - is.left - across * is.width}px ${toY - is.top - down * is.height}px`;
    }

    aim(at);
    // Once it has been measured
    if (back) {
        fill(back);
        looked.classList.add('turns-over');
    }

    return {
        aim,
        close: () => node.remove(),
        stay: note && (() => node.classList.add('stays')),
        isThere: () => note && held.isConnected && held.matches(FACE_SEEN) && held.dataset.print === print,
        // The page may have fitted all of its cards anew, those of the copy among them
        settle() {
            copy.parentNode.style.translate = '';
            is = looked.getBoundingClientRect();
            aim(at);
        },
    };
}

/**
 * Over the first piece that can be held to see it large, one in the hand if there is any, the first time this browser has one to show, says that it can be, for a
 * while or until the next touch. `pileOf` finds a pile by its key.
 */
export function tipHold(pileOf) {
    const held = !isTipped && (document.querySelector(`.table .hand ${FACE_SEEN}`) ?? document.querySelector(FACE_UP));
    if (!held) return;

    isTipped = true;
    localStorage.setItem(HOLD_TIP, 'shown');
    const putAway = tip(held.getBoundingClientRect(), `Hold a ${isCard(held, pileOf) ? 'card' : 'piece'} to see it large`, TIP);
    // Or it would lie over whatever comes in its place
    addEventListener('drawn', function drawn() {
        if (held.isConnected && held.matches(FACE_SEEN)) return;

        putAway();
        removeEventListener('drawn', drawn);
    });
}

/**
 * Lets the pointer be held on a piece or a printed board to see it large until it is let go, which is then no click. One that moves is a drag wherever it can be.
 * While seats race, as `isRace` tells, a click may be slow, and nothing lies over the table but a card with words to read. One with a note, as `noteOn` has it, comes
 * up at a click too, where that does nothing else, and stays until the next. While a move `isAhead` of the host, that cannot be told.
 */
export function lookClosely(isRace, isAhead, pileOf, noteOn) {
    let read = null;

    function putBack() {
        read.close();
        read = null;
    }

    function keep(closeup) {
        // Another finger may have held one too
        read?.close();
        read = closeup;
        read.stay();
    }

    // Or the browser takes a finger that moves for one that scrolls the page, and lets it go
    addEventListener('touchmove', (event) => document.querySelector('.closeup') && event.preventDefault(), { passive: false });

    addEventListener('drawn', () => read && (read.isThere() ? read.settle() : putBack()));

    addEventListener('click', (click) => {
        if (read) return putBack();

        // Most clicks do something else, and to look for what lies there has the whole page laid out
        if (isRace() || isAhead() || !click.target.closest('#page > .table') || click.target.closest('button')) return;

        const piece = under(document.getElementById('page'), click.clientX, click.clientY)?.closest(FACE_UP);
        if (!piece || !noteOn(piece) || document.querySelector(`#page :is(button, button *)[data-pile="${CSS.escape(piece.dataset.pile)}"]`)) return;

        keep(enlarged(click, false, pileOf, noteOn));
    });

    onHold((down) => {
        // A finger that is kept there does something else
        if (read || down.target.closest?.('.cell.kept')) return false;

        let at = down;
        let closeup = null;

        function show() {
            closeup?.close();
            closeup = enlarged(at, isRace(), pileOf, noteOn);
        }

        show();
        if (!closeup) return false;

        const signal = follow(down, (event) => {
            at = event;
            if (!hasMoved(down, at)) return;

            closeup?.aim(at);
            if (document.querySelector('.dragged')) {
                closeup?.close();
                closeup = null;
            }
        }, () => (closeup?.stay ? keep(closeup) : closeup?.close()));
        // What lies there now may be another, or face down
        addEventListener('drawn', () => closeup && (closeup.isThere() ? closeup.settle() : show()), { signal });

        return true;
    });
}
