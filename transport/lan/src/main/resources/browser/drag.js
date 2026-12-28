import { farFromSpace } from './outlined.js';

// How far the pointer goes, in pixels, before it is no longer a click
export const SLOP = 6;

// How long the pointer is held still for, longer than a click takes
const HOLD = 450;

// How long a piece stays where it was dropped for the host to say that it may lie there
const DROPPED = 1000;

// How large a space of a printed board is to a click or a drop, in pixels, if it is smaller than that
const TOUCHABLE = 48;

// Those with spaces that are hard to hit
const SCANT = '.board:is(.printed, .triangular)';

// How far from a set something is still dropped on it, in heights of a piece, as the app's RackGround has it
const NEAR = .37;

// How far up a card is dragged to be raised, in heights of it, as the app's RackGround has it
const RAISED_BY = .2;

/** The piece of a cell that moves: its top one, unless it is spread out. */
const moverOf = (cell) => cell.querySelector('.card.picked') ?? cell.querySelector('.card:is(.can, .untold)') ?? cell.querySelector('.slot:last-child > .card');

/** What a click or a drop on is never for a cell beside it, even where they are small, as in the app. */
const SOLID = '.printed:not(.outlined) .cell:not(.small) .slot:not(:has(.die)), .cell > .space';

function lay(piece, x, y, size = '') {
    if (!piece) return;

    piece.style.translate = x || y ? `${x}px ${y}px` : '';
    piece.style.scale = size;
    (piece.closest('.cell') ?? piece).style.zIndex = x || y ? 2 : '';
}

/** What a cell is clicked by in place of all of it, where it has an outline. */
const spaceOf = (cell) => cell.querySelector(':scope > .space');

/** Whether a pointer is in the outline of a cell, whatever stands before that. */
const isOn = (cell, { clientX, clientY }) => document.elementsFromPoint(clientX, clientY).includes(spaceOf(cell));

/** How far a point of the window is from a node, if it is not in its outline. */
function farFrom(node, x, y) {
    if (spaceOf(node)) return farFromSpace(spaceOf(node), x, y);

    const { left, right, top, bottom } = node.getBoundingClientRect();

    return Math.hypot(Math.max(left - x, x - right, 0), Math.max(top - y, y - bottom, 0));
}

function middleOf(node) {
    const { left, top, width, height } = node.getBoundingClientRect();

    return [left + width / 2, top + height / 2];
}

/** Whether what is dragged can go there. */
const isGoal = (cell) => cell?.matches('button.goal');

// What is dragged is over where it goes, and not to be found there, and others may stand in front of it
const cellsAt = (x, y) => document.elementsFromPoint(x, y).map((node) => node.closest('.cell')).filter(Boolean);

// A board's piece lies in a button, and one on a rack is one. Where what else is picked can go, a click would be for that
const LIVE = ':is(button, button *):is(.picked, :is(.can, .untold):not(.whole))';

const piecesOf = ({ own, piece }) => [...own.querySelectorAll('.slot > .card')].filter((card) => card === piece() || piece()?.matches('.picked') && card.matches('.picked, .carried'));

/** The nearest of the `spaces` of a `board`, if it is near enough. */
function nearTo(board, x, y, spaces = 'button.goal') {
    // Each triangle's box lies over half of the next one's
    const isTriangular = board?.matches('.triangular');
    const far = (cell) => (isTriangular ? Math.hypot(middleOf(cell)[0] - x, middleOf(cell)[1] - y) : farFrom(cell, x, y));
    const isNear = (cell) => far(cell) < (TOUCHABLE - (isTriangular || spaceOf(cell) ? 0 : Math.min(cell.offsetWidth, cell.offsetHeight))) / 2;

    return [...board?.querySelectorAll(spaces) ?? []].filter(isNear).sort((a, b) => far(a) - far(b))[0];
}

/** Where a model, longer than where it goes, is dropped, wherever it is held: the place whose corner its own corner is within half of, nearest first, as in the app. */
function cornered(board, { left, top }) {
    const goals = [...board?.querySelectorAll('button.goal') ?? []].map((cell) => ({ cell, box: cell.getBoundingClientRect() }));
    const near = goals.filter(({ box }) => Math.abs(box.left - left) < box.width / 2 && Math.abs(box.top - top) < box.height / 2);

    return near.sort((a, b) => Math.hypot(a.box.left - left, a.box.top - top) - Math.hypot(b.box.left - left, b.box.top - top))[0]?.cell;
}

addEventListener('click', ({ target, clientX, clientY, isTrusted }) => {
    if (isTrusted && !target.closest?.(`button, ${SOLID}`)) nearTo(target.closest?.(SCANT), clientX, clientY, 'button.whole, .printed button.cell')?.click();
});

/** A piece that is clicked by itself, as a card of a fan is. Looked up each time, since the page may have been drawn anew. */
function onItsOwn(card) {
    const own = card.closest('.cell');
    const at = [...own.querySelectorAll('.card')].indexOf(card);

    return { ...onBoard(own), piece: () => own.querySelectorAll('.card')[at] };
}

/** The piece of a cell of a board that moves. */
function onBoard(cell) {
    return {
        own: cell,
        piece: () => moverOf(cell),

        drop(up, down, farthest) {
            const mover = moverOf(cell);
            if (mover?.matches('.model')) return { to: cornered(cell.closest('.board'), mover.getBoundingClientRect()), stays: true };

            const cells = cellsAt(up.clientX, up.clientY);
            const isSolid = document.elementsFromPoint(up.clientX, up.clientY).some((node) => node.matches(SOLID));
            const by = Math.hypot(up.clientX - down.clientX, up.clientY - down.clientY);
            // A slip over a tower is no drag to what is behind it
            const isSlip = spaceOf(cell) ? by < TOUCHABLE / 2 || isOn(cell, up) : !farFrom(cell, up.clientX, up.clientY) && by < cell.offsetWidth / 2;
            // A click that slid in the outline of where it can go is for that, though a pawn stands before it
            const space = farthest < TOUCHABLE / 2 && spaceOf(cell) && cells.find((each) => isGoal(each) && isOn(each, down) && isOn(each, up));
            const to = space || (isSlip ? cell : cells.find(isGoal) ?? (isSolid ? null : nearTo(document.querySelector(SCANT), up.clientX, up.clientY)) ?? cells[0]);

            return { to: (isGoal(to) || to !== cell && to && moverOf(to)?.matches('.swap')) && to, stays: to === cell };
        },
    };
}

/**
 * A tile of a rack, of a set, or on a board that they go to, or a card of a hand that is kept in order or handled. One can be moved about a rack, or such a hand, where it may be raised too.
 * What is dropped where no set is starts one.
 */
function onRack(tile, isTouch) {
    const held = tile.closest('.hand');
    const own = tile.closest('.pile, .cell');
    const slotOf = (card) => [...own.querySelectorAll('.slot')].indexOf(card.parentElement);
    const at = slotOf(tile);
    // Of a card of a hand that is handled, which others may leave, or it itself, while it is dragged
    const { number } = tile.parentElement.dataset;
    // Looked up each time, since the page may have been drawn anew
    const slot = () => (number ? own.querySelector(`[data-number="${number}"]`) : own.querySelectorAll('.slot')[at]);
    const piece = () => slot()?.querySelector('.card') ?? (number ? undefined : tile);
    const nameOf = (card) => (number ? Number(card.parentElement.dataset.number) : slotOf(card));
    const isHome = ({ clientX, clientY }) => slot() && !farFrom(slot(), clientX, clientY);

    // Held over a finger, for it to be seen on a board, whose cells are smaller than that, if there is room under the board
    const [rackEnd, boardEnd] = ['.hand .pile', '.board'].map((at) => document.querySelector(at)?.getBoundingClientRect().bottom);
    const lift = isTouch ? Math.max(0, Math.min(document.querySelector('.hand .card')?.offsetHeight, rackEnd - boardEnd)) || 0 : 0;
    const cellAt = (at) => !isHome(at) && (cellsAt(at.clientX, at.clientY - lift).find(isGoal) ?? nearTo(document.querySelector(SCANT), at.clientX, at.clientY - lift));

    /** The end of a chain that it can go to, if it is near enough. */
    function endAt({ clientX: x, clientY: y }) {
        const far = (end) => farFrom(end, x, y);

        return [...document.querySelectorAll(':is(.chains, .lanes) button.goal')].filter((end) => far(end) < tile.offsetWidth).sort((a, b) => far(a) - far(b))[0];
    }

    function far(set, { clientX: x, clientY: y }) {
        const tiles = set.querySelector('.cards');

        return farFrom(tiles, x, y) / tiles.offsetHeight;
    }

    /** The places of the rack, or the numbers of the cards, in the order they would be in if it were dropped here, at the place it is nearest to, whether that is another, and those raised by that. */
    function arranged(up, down) {
        const cards = [...own.querySelectorAll('.slot > .card')];
        const moved = piecesOf({ own, piece });
        const others = cards.filter((card) => !moved.includes(card));
        const { offsetLeft: left, offsetTop: top } = slot() ?? tile.parentElement;
        const [byX, byY] = [up.clientX - down.clientX, up.clientY - down.clientY];
        const away = ({ parentElement: place }) => Math.hypot(place.offsetLeft - left - byX, place.offsetTop - top - byY);
        const [nearest] = cards.toSorted((a, b) => away(a) - away(b));

        others.splice(Math.max(cards.indexOf(nearest) - moved.indexOf(piece()), 0), 0, ...moved);
        return { order: others.map(nameOf), isMoved: others.some((card, at) => card !== cards[at]), raised: byY < -tile.offsetHeight * RAISED_BY ? moved.map(nameOf) : [] };
    }

    return {
        own,
        piece,
        canArrange: held,

        /** How far from where it was it is shown, and how large, which over a cell of a board that it can go to is in that. */
        shownAt(move, x, y) {
            const cell = cellAt(move);
            document.querySelector('.aimed')?.classList.remove('aimed');
            if (cell) cell.classList.add('aimed');
            // Where it has to be turned, the cell shows it
            if (!cell || !slot() || cell.querySelector('.preview')) return [x, y - lift];

            const [to, from] = [cell, slot()].map(middleOf);
            return [to[0] - from[0], to[1] - from[1], cell.offsetWidth / tile.offsetWidth];
        },

        drop(up, down) {
            const cell = cellAt(up) ?? endAt(up);
            if (cell) return { to: cell };
            // A slip is no drag
            if (!held && isHome(up)) return { stays: true };

            const taking = (pile) => pile?.querySelector('button.whole');
            const laid = held && arranged(up, down);

            if (own.matches('.handled, .kept')) {
                const over = document.elementsFromPoint(up.clientX, up.clientY - lift).map((node) => node.closest('.pile')).find((pile) => pile && pile !== own);

                return { to: taking(over), stays: !laid.raised.length && !laid.isMoved, laid };
            }

            const rack = document.querySelector('.hand .pile');
            // Or a little over it, by a hand that was only to move along it
            const { left, right, top } = rack?.getBoundingClientRect() ?? {};
            const isOverRack = up.clientX > left && up.clientX < right && up.clientY > top - tile.offsetHeight / 2;
            const sets = [...document.querySelectorAll('.sets .pile')];
            const near = sets.filter((set) => far(set, up) < NEAR).sort((a, b) => far(a, up) - far(b, up));
            const isOffBoard = own.matches('.cell') && !cellsAt(up.clientX, up.clientY - lift).length;
            // Between two sets, it is for the one it can join
            const pile = isOverRack || isOffBoard ? rack : near.find(taking) ?? near[0] ?? sets.find((set) => set.querySelector('.card.empty'));

            return { to: taking(pile), stays: pile === own && !held, laid: isOverRack && laid };
        },
    };
}

/** Keeps the browser's own click, where the pointer is let go now, from anything, however late it comes. One from the keyboard, which counts none, is no such click. */
export function swallowClick() {
    const over = new AbortController();
    addEventListener('click', (click) => click.isTrusted && click.detail && click.stopPropagation(), { capture: true, signal: over.signal });
    addEventListener('pointerdown', () => over.abort(), { capture: true, signal: over.signal });
}

/** Each pointer event that a browser tells of at once in `move`, in order. */
export function coalesced(move) {
    const all = move.getCoalescedEvents?.() ?? [];
    return all.length ? all : [move];
}

// How long the end of a flick is, in milliseconds, which is as fast as the whole of it, the least a flick is taken to last, and how far it goes before its twist
// is read, in thousandths of the screen's width, as in the app's Whole.kt
export const FLICK_END = 90;
const SHORTEST_FLICK = 12;
const TWIST_FROM = 40;

const endOf = (trail) => trail.slice(trail.findIndex(([time]) => trail.at(-1)[0] - time < FLICK_END));
const lasted = (part) => Math.max(part.at(-1)[0] - part[0][0], SHORTEST_FLICK);
const sum = (all) => all.reduce((total, each) => total + each, 0);

// The widest a phone's picture is, in heights of it
const WIDEST = .7;

/** How wide a picture `wide` and `high` counts as for a flick over it: no more than a phone's would be, or in a wider window it would take a hand as much quicker. */
export const spanOf = (wide, high) => Math.min(wide, high * WIDEST);

/** How fast a pointer went over the end of a flick, from the `[time, x, y]` on its `trail`, in what those are measured in each second, as the app's `flicked`. */
export function flicked(trail) {
    const end = endOf(trail);
    const [[, startX, startY], [, endX, endY]] = [end[0], end.at(-1)];
    const by = 1000 / lasted(end);

    return [(endX - startX) * by, (endY - startY) * by];
}

/** How fast the way a pointer went turned over a flick, from its `trail` on a screen `across` wide, in radians a second clockwise as seen, as the app's `twisted`. */
export function twisted(trail, across) {
    const end = endOf(trail);
    const steps = end.slice(1).map(([, x, y], step) => Math.hypot(x - end[step][1], y - end[step][2]));
    const pace = sum(steps) / lasted(end);
    const isSlow = (step) => steps[step] < pace * 0.75 * (end[step + 1][0] - end[step][0]);
    const lastFast = steps.findLastIndex((way, step) => way > 0 && !isSlow(step));
    if (lastFast < 0) return 0;
    const begins = steps.slice(0, lastFast).findLastIndex((_, step) => isSlow(step)) + 1;
    const [flick, ways] = [end.slice(begins, lastFast + 2), steps.slice(begins, lastFast + 1)];
    const length = sum(ways);
    if (length < across * TWIST_FROM / 1000) return 0;

    let [gone, step] = [0, 0];
    while (gone + ways[step] < length / 2) gone += ways[step++];
    const by = (length / 2 - gone) / ways[step];
    const [[, fromX, fromY], [, toX, toY]] = [flick[step], flick[step + 1]];
    const [middleX, middleY] = [fromX + (toX - fromX) * by, fromY + (toY - fromY) * by];
    const [[, startX, startY], [, endX, endY]] = [flick[0], flick.at(-1)];
    const [firstX, firstY, secondX, secondY] = [middleX - startX, middleY - startY, endX - middleX, endY - middleY];

    return Math.atan2(firstX * secondY - firstY * secondX, firstX * secondX + firstY * secondY) * 2000 / lasted(flick);
}

/** Whether the pointer that went `down` has gone too far by `at` for a click. */
export const hasMoved = (down, at) => Math.hypot(at.clientX - down.clientX, at.clientY - down.clientY) >= SLOP;

/** Tells `drag` of each move of the pointer that went `down`, and `drop` of its end, up to which what it returns is not aborted. */
export function follow(down, drag, drop) {
    const over = new AbortController();
    const hear = (type, heard) => addEventListener(type, (event) => event.pointerId === down.pointerId && heard(event), { signal: over.signal });

    hear('pointermove', drag);
    for (const type of ['pointerup', 'pointercancel']) {
        hear(type, (event) => {
            over.abort();
            drop(event);
        });
    }

    return over.signal;
}

/** Does `hold`, with where that is, once the pointer is held still anywhere on the page. That returns whether it did anything, and then letting go is no click. */
export function onHold(hold) {
    addEventListener('pointerdown', (down) => {
        // On a Mac a click with Ctrl opens a menu, and the page never hears of its end
        if (down.button || down.ctrlKey) return;

        const holding = setTimeout(() => hold(down) && follow(down, () => {}, swallowClick), HOLD);
        const stop = () => clearTimeout(holding);

        follow(down, (at) => hasMoved(down, at) && stop(), stop);
    });
}

/**
 * Lets a piece be dragged as well as clicked, on a board, a rack or among sets. It is the same two clicks: one on it as it is dragged off, if it is
 * not picked yet, and one on where it is dropped.
 */
addEventListener('pointerdown', (down) => {
    // By all of it, even where it stands over the outline of somewhere else
    const standing = down.target.closest?.('.space') && cellsAt(down.clientX, down.clientY).find((each) => moverOf(each)?.matches(LIVE));
    const cell = standing ?? down.target.closest?.('button.cell');
    const tile = down.target.closest?.(':is(.hand, .sets) .racked .card:not(.empty), .hand :is(.handled, .kept) .card, .table:has(.hand .racked) .cell .card');
    const apart = down.target.closest?.('div.cell button.card');
    const held = tile ? onRack(tile, down.pointerType === 'touch') : apart ? onItsOwn(apart) : cell && onBoard(cell);
    const isLive = () => held.piece()?.matches(LIVE);
    if (!held || down.button || !(held.canArrange || isLive())) return;

    let isDragged = false;
    let isTouched = false;
    let hasPicked = false;
    let last;
    let farthest = 0;

    function drag(move) {
        last = move;
        const [x, y] = [move.clientX - down.clientX, move.clientY - down.clientY];
        farthest = Math.max(farthest, Math.hypot(x, y));
        if (!isDragged && farthest < SLOP) return;

        isDragged = true;
        if (!held.piece()) return;
        // Again each time, since the page may have been drawn anew
        held.own.classList.add('dragged');
        // Where what else is picked could go, this can only be picked without it
        if (!isTouched && held.canArrange && held.piece()?.matches('.whole')) document.querySelector(':is(.cell, .sets) .picked')?.click();
        if (!isTouched && isLive()) {
            isTouched = true;
            hasPicked = !held.piece().matches('.picked');
            if (hasPicked) held.piece().click();
        }
        const [toX, toY, size] = isTouched && held.shownAt?.(move, x, y) || [x, y];
        const pieces = piecesOf(held);
        if (held.own.matches('.fan')) {
            pieces.forEach((piece) => lay(piece, toX, toY));
            return;
        }

        // Several gather about the one under the pointer
        const places = pieces.map((piece) => piece.parentElement.getBoundingClientRect());
        const first = pieces.indexOf(held.piece());
        places.forEach(({ left, top }, at) => lay(pieces[at], toX + places[first].left - left + pieces[at].offsetWidth * (at - first), toY + places[first].top - top, size));
    }

    function drop(up) {
        if (!isDragged) return;

        const { to, stays, laid } = up.type === 'pointerup' && held.piece() ? held.drop(up, down, farthest) : {};
        // It is not one of the two, but for a slip where nothing was picked
        if (isTouched || !stays) swallowClick();

        // What else is picked is not what was dragged
        const goes = isTouched && to;
        const pieces = piecesOf(held);

        setTimeout(() => {
            pieces.forEach((piece) => lay(piece, 0, 0));
            document.querySelector('.aimed')?.classList.remove('aimed');
        }, goes ? DROPPED : 0);
        if (goes) goes.click();
        // Dropped where it was, it was only touched
        else if (hasPicked && !stays) held.piece()?.click();
        held.own.classList.remove('dragged');
        if (!goes && !stays && laid) dispatchEvent(new CustomEvent('arrange', { detail: laid }));
    }

    const signal = follow(down, drag, drop);
    // Which puts back what is dragged
    addEventListener('drawn', () => isDragged && drag(last), { signal });
});
