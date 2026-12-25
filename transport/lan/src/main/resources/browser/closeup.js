import { h, tip } from './dom.js';
import { SLOP, follow, swallowClick } from './drag.js';
import { lookOf } from './pieces.js';

// How long the pointer is held still for, longer than a click takes
const HOLD = 450;

// How much of the window a piece takes up at most
const ROOM = { width: .92, height: .7 };

// How many times its size a board is, and how far over a finger that hides it, in pixels, what it is on is shown
const ZOOM = 2.5;
const LIFT = 80;

// How far from its size, as a part of that, a piece may come out as it is rounded
const OFF = .03;

// As the app's `Piece.isFaceSeen`
const FACE_SEEN = ':is(.card[data-face]:not(.orb, [data-face$=undefined]), .flap:not(.shut), .portrait:not(:has(> i)), .headshot:not(.faceless))';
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

/**
 * What lies under the pointer, large: a piece that is face up in the middle of the window, or a printed board about that point of it, unless that is a card. It is a
 * copy of the page with all else hidden, so it tells no more than that does. `aim` moves it along with the pointer, and `pileOf` finds a pile by its key.
 */
function enlarged({ clientX, clientY }, isRace, pileOf) {
    const page = document.getElementById('page');
    const found = under(page, clientX, clientY);
    const piece = found?.closest(FACE_UP);
    const board = piece && isCard(piece, pileOf) ? null : found?.closest('.board.printed');
    const held = board ?? piece;
    if (!held || isRace && !held.matches('.worded')) return null;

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
    const node = h('div', { class: 'closeup' }, h('div', {}, copy));
    document.body.append(node);

    // As it lies in the copy, since the one on the page may be on its way there
    const lies = looked.getBoundingClientRect();
    const size = board ? ZOOM : Math.min(innerWidth * ROOM.width / lies.width, innerHeight * ROOM.height / lies.height);
    const print = printOf(looked);
    // All of it is measured by how wide a card is there, which Safari zooms rightly only once it is in pixels, as any margin tells it
    looked.style.scrollMargin = 'var(--card)';
    looked.style.setProperty('--card', getComputedStyle(looked).scrollMarginTop);
    // Laid out anew at that size, or its small print would stay as roughly set as that is when it is too small to read
    copy.style.zoom = size;
    let is = looked.getBoundingClientRect();
    const isMisshapen = ['width', 'height'].some((way) => Math.abs(is[way] / lies[way] / size - 1) > OFF);
    // But Safari zooms twice what is measured by the container it is in, as the letter of a tile
    if (isMisshapen || printOf(looked).some((large, at) => large > print[at] * (1 + OFF))) {
        Object.assign(copy.style, { zoom: '', scale: size, transformOrigin: '0 0' });
        is = looked.getBoundingClientRect();
    }

    function aim(x, y) {
        const [across, down, toX, toY] = board ? [(x - box.left) / box.width, (y - box.top) / box.height, x, y - LIFT] : [.5, .5, innerWidth / 2, innerHeight / 2];

        copy.parentNode.style.translate = `${toX - is.left - across * is.width}px ${toY - is.top - down * is.height}px`;
    }

    aim(clientX, clientY);

    return { aim, close: () => node.remove() };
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
 * While seats race, as `isRace` tells, a click may be slow, and nothing lies over the table but a card with words to read.
 */
export function lookClosely(isRace, pileOf) {
    // Or the browser takes a finger that moves for one that scrolls the page, and lets it go
    addEventListener('touchmove', (event) => document.querySelector('.closeup') && event.preventDefault(), { passive: false });

    addEventListener('pointerdown', (down) => {
        // On a Mac a click with Ctrl opens a menu, and the page never hears of its end
        if (down.button || down.ctrlKey) return;
        // A finger that is kept there does something else
        if (down.target.closest?.('.cell.kept')) return;

        let at = down;
        let closeup = null;
        let hasLooked = false;

        function show() {
            closeup?.close();
            closeup = enlarged(at, isRace(), pileOf);
            hasLooked ||= Boolean(closeup);
        }

        const holding = setTimeout(show, HOLD);

        function move(event) {
            at = event;
            if (Math.hypot(at.clientX - down.clientX, at.clientY - down.clientY) < SLOP) return;

            clearTimeout(holding);
            closeup?.aim(at.clientX, at.clientY);
            if (document.querySelector('.dragged')) {
                closeup?.close();
                closeup = null;
            }
        }

        const signal = follow(down, move, () => {
            clearTimeout(holding);
            closeup?.close();
            if (hasLooked) swallowClick();
        });
        // What lies there now may be another, or face down
        addEventListener('drawn', () => closeup && show(), { signal });
    });
}
