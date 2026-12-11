// How far the pointer goes, in pixels, before it is no longer a click
const SLOP = 6;

// How long a piece stays where it was dropped for the host to say that it may lie there
const DROPPED = 1000;

// How large a space of a printed board is to a click or a drop, in pixels, if it is smaller than that
const TOUCHABLE = 48;

// How far from a set something is still dropped on it, in heights of a piece, as the app's RackGround has it
const NEAR = .37;

/** The piece of a cell that moves: its top one, unless it is spread out. */
const moverOf = (cell) => cell.querySelector('.card.picked') ?? cell.querySelector('.card.can') ?? cell.querySelector('.slot:last-child > .card');

function lay(piece, x, y) {
    if (!piece) return;

    piece.style.translate = x || y ? `${x}px ${y}px` : '';
    (piece.closest('.cell') ?? piece).style.zIndex = x || y ? 2 : '';
}

/** How far a point of the window is from a node. */
function farFrom(node, x, y) {
    const { left, right, top, bottom } = node.getBoundingClientRect();

    return Math.hypot(Math.max(left - x, x - right, 0), Math.max(top - y, y - bottom, 0));
}

// A board's piece lies in a button, and one on a rack is one. Where what else is picked can go, a click would be for that
const LIVE = ':is(button, button *):is(.picked, .can:not(.whole))';

const piecesOf = ({ own, piece }) => [...own.querySelectorAll('.slot > .card')].filter((card) => card === piece() || card.matches('.picked'));

/** The nearest space of a printed `board` that a piece can go to, if it is near enough. */
function nearTo(board, x, y) {
    const far = (cell) => farFrom(cell, x, y);
    const isNear = (cell) => far(cell) < (TOUCHABLE - Math.min(cell.offsetWidth, cell.offsetHeight)) / 2;

    return [...board?.querySelectorAll('button.whole') ?? []].filter(isNear).sort((a, b) => far(a) - far(b))[0];
}

addEventListener('click', ({ target, clientX, clientY, isTrusted }) => {
    if (isTrusted && !target.closest?.('button')) nearTo(target.closest?.('.board.printed'), clientX, clientY)?.click();
});

/** The piece of a cell of a board that moves. */
function onBoard(cell) {
    const isWhole = (at) => at?.matches('button.whole');

    return {
        own: cell,
        piece: () => moverOf(cell),

        // What is dragged is over where it goes, and not to be found there, and others may stand in front of it
        drop(up, by) {
            const cells = document.elementsFromPoint(up.clientX, up.clientY).map((node) => node.closest('.cell')).filter(Boolean);
            // A slip over a tower is no drag to what is behind it
            const to = !farFrom(cell, up.clientX, up.clientY) && by < cell.offsetWidth / 2 ? cell : cells.find(isWhole) ?? nearTo(document.querySelector('.board.printed'), up.clientX, up.clientY) ?? cells[0];

            return { to: (isWhole(to) || to !== cell && to && moverOf(to)?.matches('.swap')) && to, stays: to === cell };
        },
    };
}

/** A tile of a rack or of a set. One can be moved about a rack, and what is dropped where no set is starts one. */
function onRack(tile) {
    const held = tile.closest('.hand');
    const own = tile.closest('.pile');
    const slotOf = (card) => [...own.querySelectorAll('.slot')].indexOf(card.parentElement);
    const at = slotOf(tile);
    // Looked up each time, since the page may have been drawn anew
    const piece = () => own.querySelectorAll('.slot')[at]?.querySelector('.card') ?? tile;

    function far(set, { clientX: x, clientY: y }) {
        const tiles = set.querySelector('.cards');

        return farFrom(tiles, x, y) / tiles.offsetHeight;
    }

    /** The places of the rack in the order they would be in if it were dropped here. */
    function arranged(up) {
        const moved = piecesOf({ own, piece });
        const others = [...own.querySelectorAll('.slot > .card')].filter((card) => !moved.includes(card));
        const middle = (card) => {
            const { left, top, width, height } = card.getBoundingClientRect();
            return [left + width / 2, top + height / 2];
        };
        const away = (card) => Math.hypot(middle(card)[0] - up.clientX, middle(card)[1] - up.clientY);
        const nearest = others.toSorted((a, b) => away(a) - away(b))[0];

        if (nearest) others.splice(others.indexOf(nearest) + (up.clientX > middle(nearest)[0] ? 1 : 0), 0, ...moved);
        return others.map(slotOf);
    }

    return {
        own,
        piece,
        canArrange: held,

        drop(up) {
            const rack = document.querySelector('.hand .pile');
            // Or a little over it, by a hand that was only to move along it
            const isOverRack = rack && up.clientY > rack.getBoundingClientRect().top - tile.offsetHeight / 2;
            const sets = [...document.querySelectorAll('.sets .pile')];
            const near = sets.filter((set) => far(set, up) < NEAR).sort((a, b) => far(a, up) - far(b, up));
            const taking = (set) => set?.querySelector('button.whole');
            // Between two sets, it is for the one it can join
            const pile = isOverRack ? rack : near.find(taking) ?? near[0] ?? sets.find((set) => set.querySelector('.card.empty'));

            return { to: taking(pile), stays: pile === own && !held, places: isOverRack && held && arranged(up) };
        },
    };
}

/** Tells `drag` of each move of the pointer that went `down`, and `drop` of its end. */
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
}

/**
 * Lets a piece be dragged as well as clicked, on a board, a rack or among sets. It is the same two clicks: one on it as it is dragged off, if it is
 * not picked yet, and one on where it is dropped.
 */
addEventListener('pointerdown', (down) => {
    const cell = down.target.closest?.('button.cell');
    const tile = down.target.closest?.(':is(.hand, .sets) .racked .card:not(.empty)');
    const held = cell ? onBoard(cell) : tile && onRack(tile);
    const isLive = () => held.piece()?.matches(LIVE);
    if (!held || down.button || !(held.canArrange || isLive())) return;

    let isDragged = false;
    let isTouched = false;
    let hasPicked = false;

    function drag(move) {
        const [x, y] = [move.clientX - down.clientX, move.clientY - down.clientY];
        if (!isDragged && Math.hypot(x, y) < SLOP) return;

        isDragged = true;
        if (!isTouched && isLive()) {
            isTouched = true;
            hasPicked = !held.piece().matches('.picked');
            if (hasPicked) held.piece().click();
        }
        // Again each time, since the page may have been drawn anew
        held.own.classList.add('dragged');
        // Several gather about the one under the pointer
        const pieces = piecesOf(held);
        const places = pieces.map((piece) => piece.parentElement.getBoundingClientRect());
        const first = pieces.indexOf(held.piece());
        places.forEach(({ left, top }, at) => lay(pieces[at], x + places[first].left - left + pieces[at].offsetWidth * (at - first), y + places[first].top - top));
    }

    function drop(up) {
        if (!isDragged) return;

        // The browser's own click, where it is dropped, is not one of the two
        const swallow = (click) => click.isTrusted && click.stopPropagation();
        addEventListener('click', swallow, true);
        setTimeout(() => removeEventListener('click', swallow, true));

        const { to, stays, places } = up.type === 'pointerup' ? held.drop(up, Math.hypot(up.clientX - down.clientX, up.clientY - down.clientY)) : {};
        // What else is picked is not what was dragged
        const goes = isTouched && to;
        const laid = piecesOf(held);

        held.own.classList.remove('dragged');
        setTimeout(() => laid.forEach((piece) => lay(piece, 0, 0)), goes ? DROPPED : 0);
        if (goes) goes.click();
        // Dropped where it was, it was only touched
        else if (hasPicked && !stays) held.piece()?.click();
        if (!goes && places?.length) dispatchEvent(new CustomEvent('arrange', { detail: places }));
    }

    follow(down, drag, drop);
});
