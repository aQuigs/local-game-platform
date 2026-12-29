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

// How far from a set something is still dropped on it, in heights of a piece, as the app's TableGround has it
const NEAR = .37;

// How far up a card is dragged to be raised, in heights of it, as the app's TableGround has it
const RAISED_BY = .2;

/** The piece of a cell that moves: its top one, unless it is spread out. */
const moverOf = (cell) => cell.querySelector('.card.picked') ?? cell.querySelector('.card:is(.can, .untold)') ?? cell.querySelector('.slot:last-child > .card');

/** What a click or a drop on is never for a cell beside it, even where they are small, as in the app. */
const SOLID = '.printed:not(.outlined) .cell:not(.small) .slot:not(:has(.die)), .cell > .space';

function lay(piece, x, y, size = '') {
    if (!piece) return;

    // Beside a pile that it lies around, all of a pile is turned, and what goes across the page is not across that
    const turn = (Number(piece.closest('.wheel > div')?.style.getPropertyValue('--turn')) || 0) * Math.PI / 180;
    const [across, down] = [x * Math.cos(turn) + y * Math.sin(turn), y * Math.cos(turn) - x * Math.sin(turn)];

    piece.style.translate = x || y ? `${across}px ${down}px` : '';
    piece.style.scale = size;
    // For the stylesheet, as one that looked for this style would have a browser work out all of the page again at every move
    piece.classList.toggle('lying', Boolean(x || y));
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

// What table.js says can go somewhere. Where what else is picked can go, a click would be for that
const LIVE = '.movable';

const piecesOf = ({ own, piece }) => [...own.querySelectorAll('.slot > .card')].filter((card) => card === piece() || piece()?.matches('.picked') && card.matches('.picked, .carried'));

/** The nearest of these, so `far` each, of those nearer than `within`. */
const nearestOf = (all, far, within) => [...all].filter((each) => far(each) < within).sort((a, b) => far(a) - far(b))[0];

/** How far a point is from the pieces of a pile that `node` is one of, or has, in heights of one. */
function inHeights(node, x, y) {
    const pieces = node.closest('.cards') ?? node.querySelector('.cards');

    return farFrom(pieces, x, y) / pieces.offsetHeight;
}

/** The piece under the pointer that what is dragged can trade places with. */
const swapAt = ({ clientX: x, clientY: y }) => [...document.querySelectorAll(':is(.pile, .cell) .swap')].findLast((card) => !farFrom(card, x, y));

/** What is clicked for what is dragged to go to a pile off a board, if one that takes it is near enough, or to trade places with a piece there. */
const goalNear = (at) => swapAt(at) ?? nearestOf(document.querySelectorAll('.pile .goal'), (goal) => inHeights(goal, at.clientX, at.clientY), NEAR);

/** Between two pieces that it can trade places with, the nearest. */
const swapNear = ({ clientX: x, clientY: y }) => nearestOf(document.querySelectorAll('.pile .swap'), (card) => farFrom(card, x, y) / card.offsetHeight, NEAR);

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
            if (mover?.matches('.model')) return { to: cornered(cell.closest('.board'), mover.getBoundingClientRect()) ?? goalNear(up), stays: true };

            const cells = cellsAt(up.clientX, up.clientY);
            const isSolid = document.elementsFromPoint(up.clientX, up.clientY).some((node) => node.matches(SOLID));
            const by = Math.hypot(up.clientX - down.clientX, up.clientY - down.clientY);
            // A slip over a tower is no drag to what is behind it
            // Spaces may be nearer to each other than a slip goes
            const slip = cells.some((each) => isGoal(each) && isOn(each, up)) ? Math.min(TOUCHABLE, cell.offsetWidth) : TOUCHABLE;
            const isSlip = spaceOf(cell) ? by < slip / 2 || isOn(cell, up) : !farFrom(cell, up.clientX, up.clientY) && by < cell.offsetWidth / 2;
            // A click that slid in the outline of where it can go is for that, though a pawn stands before it
            const space = farthest < TOUCHABLE / 2 && spaceOf(cell) && cells.find((each) => isGoal(each) && isOn(each, down) && isOn(each, up));
            const to = space || (isSlip ? cell : cells.find(isGoal) ?? (isSolid ? null : nearTo(document.querySelector(SCANT), up.clientX, up.clientY)) ?? cells[0]);

            return { to: (isGoal(to) || to !== cell && to && moverOf(to)?.matches('.swap')) ? to : !isSlip && goalNear(up), stays: to === cell };
        },
    };
}

/**
 * A piece of a pile, or a tile on a board that a rack's go to. One can be moved about a rack, or a hand that is kept in order or handled, where it may be raised too.
 * A tile dropped where no set is starts one.
 */
function onTable(tile, isTouch) {
    const held = tile.closest('.hand :is(.racked, .kept, .handled)');
    const own = tile.closest('.pile, .cell');
    const rack = document.querySelector('.hand .pile');
    const slotOf = (card) => [...own.querySelectorAll('.slot')].indexOf(card.parentElement);
    const at = slotOf(tile);
    // Of a card of a hand that is handled, which others may leave, or it itself, while it is dragged
    const { number } = tile.parentElement.dataset;
    // Looked up each time, since the page may have been drawn anew
    const slot = () => (number ? own.querySelector(`[data-number="${number}"]`) : own.querySelectorAll('.slot')[at]);
    // One pile may lie over another
    const piece = () => [...slot()?.children ?? []].find((card) => card.dataset.pile === tile.dataset.pile) ?? (number ? undefined : tile);
    const nameOf = (card) => (number ? Number(card.parentElement.dataset.number) : slotOf(card));
    // All that goes at once, or the piece as it lies in a hand, of which its slot has only what the next leaves in sight
    function isHome({ clientX: x, clientY: y }) {
        const place = slot();
        if (!place || tile.matches('.lifts')) return place && !farFrom(own, x, y);

        const { left, top } = place.getBoundingClientRect();
        return !farFrom(place, x, y) || !held && own.matches('.pile') && x >= left && x <= left + tile.offsetWidth && y >= top && y <= top + tile.offsetHeight;
    }

    // Held over a finger, for it to be seen on a board, whose cells are smaller than that, if there is room under the board
    const [rackEnd, boardEnd] = [rack, document.querySelector('.board')].map((node) => node?.getBoundingClientRect().bottom);
    const lift = isTouch ? Math.max(0, Math.min(document.querySelector('.hand .card')?.offsetHeight, rackEnd - boardEnd)) || 0 : 0;
    const cellAt = (at) => !isHome(at) && (cellsAt(at.clientX, at.clientY - lift).find(isGoal) ?? nearTo(document.querySelector(SCANT), at.clientX, at.clientY - lift));

    /** The end of a chain that it can go to, if it is near enough. */
    const endAt = ({ clientX: x, clientY: y }) => nearestOf(document.querySelectorAll(':is(.chains, .lanes) button.goal'), (end) => farFrom(end, x, y), tile.offsetWidth);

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
            const aimed = document.querySelector('.aimed');
            // Not at every move, which would have a browser work out all of the table again
            if (aimed !== (cell || null)) {
                aimed?.classList.remove('aimed');
                if (cell) cell.classList.add('aimed');
            }
            // Where it has to be turned, the cell shows it
            if (!cell || !slot() || cell.querySelector('.preview')) return [x, y - lift];

            const [to, from] = [cell, slot()].map(middleOf);
            return [to[0] - from[0], to[1] - from[1], cell.offsetWidth / tile.offsetWidth];
        },

        drop(up, down, farthest) {
            const cell = cellAt(up) ?? endAt(up);
            if (cell) return { to: cell };
            // A slip is no drag
            if (!held && isHome(up)) return { stays: true };

            const taking = (pile) => pile?.querySelector('.goal');
            const laid = held && arranged(up, down);
            const isFromHand = !held && own === rack;
            // Or a little over it, by a hand that was only to move along it
            const { left, right, top } = rack?.getBoundingClientRect() ?? {};
            const isOverRack = up.clientX > left && up.clientX < right && up.clientY > top - (document.querySelector('.hand :is(.racked, .kept, .handled)') ? tile.offsetHeight / 2 : 0);
            if (isFromHand && isOverRack) return {};

            const seen = { clientX: up.clientX, clientY: up.clientY - lift };
            const goal = isOverRack ? !held && swapAt(up) : goalNear(seen) ?? (farthest < TOUCHABLE / 2 ? undefined : swapNear(seen));
            if (goal) return { to: goal };
            if (own.matches('.handled, .kept')) return { stays: !laid.raised.length && !laid.isMoved, laid };

            const sets = [...document.querySelectorAll('.sets .pile')];
            // By a set that does not take it, it starts none
            const near = nearestOf(sets, (set) => inHeights(set, up.clientX, up.clientY), NEAR);
            const isOffBoard = own.matches('.cell') && !cellsAt(up.clientX, up.clientY - lift).length;
            const pile = isOverRack || isOffBoard ? rack : near ?? sets.find((set) => set.querySelector('.card.empty'));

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
 * Lets a piece be dragged as well as clicked, wherever it lies. It is the same two clicks: one on it as it is dragged off, if it is
 * not picked yet, and one on where it is dropped.
 */
addEventListener('pointerdown', (down) => {
    // By all of it, even where it stands over the outline of somewhere else
    const standing = down.target.closest?.('.space') && cellsAt(down.clientX, down.clientY).find((each) => moverOf(each)?.matches(LIVE));
    const cell = standing ?? down.target.closest?.('button.cell');
    const tile = down.target.closest?.(':is(.hand, .sets) .racked .card:not(.empty), .hand :is(.handled, .kept) .card, .table:has(.hand .racked) .cell .card');
    const apart = down.target.closest?.('div.cell button.card');
    const loose = down.target.closest?.('.pile .card.movable');
    const held = tile ? onTable(tile, down.pointerType === 'touch') : apart ? onItsOwn(apart) : cell ? onBoard(cell) : loose && onTable(loose, down.pointerType === 'touch');
    const isLive = () => held.piece()?.matches(LIVE);
    // Another finger drags nothing while one does
    if (!held || down.button || document.querySelector('.dragged') || !(held.canArrange || isLive())) return;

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
        // Where what else is picked could go, or would trade places with it at once, this can only be picked without it
        if (!isTouched && (held.canArrange && held.piece().matches('.whole') || held.piece().matches('.swap'))) document.querySelector('.table .card.picked')?.click();
        if (!isTouched && isLive()) {
            isTouched = true;
            hasPicked = !held.piece().matches('.picked, .tried');
            if (hasPicked) held.piece().click();
        }
        const [toX, toY, size] = isTouched && held.shownAt?.(move, x, y) || [x, y];
        const pieces = piecesOf(held);
        if (held.own.matches('.fan') || held.piece().matches('.lifts')) {
            pieces.forEach((piece) => lay(piece, toX, toY));
            return;
        }

        // Several gather about the one under the pointer, no farther apart than they lay
        const places = pieces.map((piece) => piece.parentElement.getBoundingClientRect());
        const first = pieces.indexOf(held.piece());
        const apart = Math.min(held.own.querySelector('.slot').offsetWidth, held.piece().offsetWidth);
        places.forEach(({ left, top }, at) => lay(pieces[at], toX + places[first].left - left + apart * (at - first), toY + places[first].top - top, size));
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
        const isHome = stays && !laid;
        const hasSlid = farthest < TOUCHABLE / 2;
        const plays = held.piece()?.matches('.plays');
        const isCalledOff = isHome ? plays && !hasSlid : !stays && (laid || !document.querySelector('.table.pending'));
        if (goes) goes.click();
        // Only what is still picked, as others may have come or gone since
        else if (hasPicked && isCalledOff && held.piece()?.matches('.picked')) held.piece().click();
        held.own.classList.remove('dragged');
        // A slip does what the click would have, which plays nothing that is still dragged
        if (isTouched && !goes && isHome && hasSlid && (plays || !hasPicked)) held.piece()?.click();
        if (!goes && !stays && laid) dispatchEvent(new CustomEvent('arrange', { detail: laid }));
    }

    const signal = follow(down, drag, drop);
    // Which puts back what is dragged
    addEventListener('drawn', () => isDragged && drag(last), { signal });
});
