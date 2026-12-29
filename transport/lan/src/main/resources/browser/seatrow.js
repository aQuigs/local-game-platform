import { FLIGHT } from './fly.js';

// How long the row is left where a finger has put it, in milliseconds, as in the app's SeatRow
const LEFT_ALONE = 2500;

// The row on the page, or the sheet with a column for each, whom it is to show, where that is if it is yet to go there, and who was the last in it to be shown, with whether the turn was then going back
let row, to, goal, last, isBack = false;

// When it may move again, and what waits for that
let freeAt = 0, waiting;

/**
 * Has a row of seats that scrolls go to whoever there is to look at, as that changes, but never from under a finger, and holds whoever is up at its edge
 * as it is scrolled on, all as the app's SeatRow does. So it does with the columns of a sheet that scrolls, as the app's ScoreSheet.
 */
export function followSeats() {
    const found = document.querySelector('#page :is(.seat-row, .columns)');
    if (found !== row) {
        [row, to, goal, last] = [found];
        for (const [event, listener] of LISTENERS) row?.addEventListener(event, listener, { passive: true });
    }
    if (!row) return;

    hold();
    const place = row.dataset.to && Number(row.dataset.to);
    const touched = place < 0 ? placesOf('button.card') : [];
    // Not whom else a move could be about, which changes with every card picked
    const [only] = touched.length === 1 ? touched : [];
    const now = place === undefined ? undefined : `${place} ${only}`;
    if (now === to) return;
    to = now;
    goal = to && toSee(place, only);
    // A card that is on its way to someone there arrives first
    freeAt = Math.max(freeAt, Date.now() + FLIGHT);
    go();
}

/** What there is of each seat along it. */
const seatsIn = () => [...(row.matches('.columns') ? row.querySelectorAll('tr:first-child td') : row.children)];

/** The places in the row of those with any such piece. */
const placesOf = (piece) => seatsIn().flatMap((seat, at) => (seat.querySelector(piece) ? [at] : []));

/** The place in the row of who there is to see, or for the near seat, which has none there, of the `only` one that its move is about, or else of the next past it with anything left, as in the app's `TurnAround`. */
function toSee(place, only) {
    const isThere = place >= 0;
    if (isThere && last !== undefined && place !== last) isBack = place < last;
    last = isThere ? place : undefined;

    return isThere ? place : only ?? placesOf('[data-pile]').at(isBack ? -1 : 0) ?? 0;
}

/** Goes there once nobody has touched it for long enough. */
function go() {
    clearTimeout(waiting);
    if (goal === undefined || !row) return;
    if (Date.now() < freeAt) {
        if (freeAt < Infinity) waiting = setTimeout(go, freeAt - Date.now());
        return;
    }

    row.scrollTo({ left: startOf(goal) - (row.clientWidth - seatsIn()[goal].offsetWidth) / 2, behavior: matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth' });
    goal = undefined;
}

/** Where that seat is in the row, wherever it is held. */
function startOf(index) {
    return edgeOf() + index * seatsIn()[index].getBoundingClientRect().width;
}

/** How far in from the window's edges its seats are, and one is held. */
const edgeOf = () => parseFloat(getComputedStyle(row).getPropertyValue('--edge'));

/** Tells whoever is up from the rest where they are held over them. */
function hold() {
    const up = row.querySelector(':scope > .up');
    if (!up) return;

    const edge = edgeOf();
    const start = startOf(seatsIn().indexOf(up)) - row.scrollLeft;
    up.classList.toggle('held', start < edge - 1 || start + up.offsetWidth > row.clientWidth - edge + 1);
}

const leave = () => {
    freeAt = Date.now() + LEFT_ALONE;
    go();
};

/** A finger that moves, as a tap does not, has the row until it is up. What it is on hears of that even if it is no longer in the row by then. */
function swiped({ target }) {
    freeAt = Infinity;
    for (const end of ['touchend', 'touchcancel']) target.addEventListener(end, leave, { once: true });
}

// Only a press on its scrollbar is one on the row itself
const LISTENERS = Object.entries({ scroll: hold, touchmove: swiped, wheel: leave, mousedown: ({ target }) => target === row && leave() });
