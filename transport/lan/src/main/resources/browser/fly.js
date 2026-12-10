const FLIGHT = 200;

// How long a move on a board takes, and how long after it has begun what it takes goes. The app's Flight.kt has the same
const BOARD = 320;
const TAKEN = 280;

// How long a piece takes to be turned over
const TURN = 400;

/** The cards drawn of each pile, and how many it holds, by its key. */
function look(page) {
    const piles = new Map();

    for (const node of page.querySelectorAll('[data-pile]')) {
        const { pile, count, face } = node.dataset;
        const { place } = node.parentElement.dataset;

        if (!piles.has(pile)) piles.set(pile, { count: Number(count), cards: [] });
        const cell = node.closest('.cell');
        piles.get(pile).cards.push({ node, place, face, box: node.getBoundingClientRect(), cell, html: cell && node.outerHTML });
    }

    return piles;
}

function fly({ node, box, cell }, { box: from, cell: left }, isTaking) {
    const [x, y] = [from.x + from.width / 2 - box.x - box.width / 2, from.y + from.height / 2 - box.y - box.height / 2];
    // One that is turned on its side is as wide as it was high
    const scale = Math.max(from.width, from.height) / Math.max(box.width, box.height);

    // Not a transform, which would be turned with it
    const way = [{ translate: `${x}px ${y}px`, scale, zIndex: 1 }, { translate: '0 0', scale: 1, zIndex: 1 }];
    if (!cell) {
        node.animate(way, { duration: FLIGHT, easing: 'ease-out', ...(isTaking && left && { delay: TAKEN, fill: 'backwards' }) });
        return;
    }

    // Raised by the hand that moves it, over the cells between, unless one has already put it down here
    if (Math.hypot(x, y) > box.width) way.splice(1, 0, { translate: `${x / 2}px ${y / 2}px`, scale: (scale + 1) / 2 + .3, zIndex: 1 });
    node.animate(way, { duration: BOARD, easing: 'ease-in-out' });
    cell.animate([{ zIndex: 2 }, { zIndex: 2 }], { duration: BOARD });
}

/** Turns a piece over where it lies: what it was, which is drawn over it until halfway, and then what it is. */
function turnOver({ node }, html) {
    const was = document.createElement('div');
    was.className = 'was';
    was.innerHTML = html;
    node.parentElement.append(was);

    was.animate([{ transform: 'none' }, { transform: 'rotateY(90deg) scale(1.25)' }], { duration: TURN / 2, easing: 'ease-in', fill: 'forwards' }).finished.then(() => was.remove(), () => {});
    node.animate([{ transform: 'rotateY(-90deg) scale(1.25)' }, { transform: 'none' }], { duration: TURN / 2, delay: TURN / 2, easing: 'ease-out', fill: 'backwards' });
}

/** Each card seen that has come to another pile, with where one like it lay. Of several alike, as many as can have stayed put. */
function moved(before, now) {
    const seen = (piles) => [...piles].flatMap(([key, { cards }]) => cards.filter(({ face }) => face).map((card) => ({ ...card, key })));
    const were = seen(before);
    const take = (isIt) => {
        const at = were.findIndex(isIt);
        return at < 0 ? undefined : were.splice(at, 1)[0];
    };

    const come = seen(now).filter(({ key, face }) => !take((card) => card.key === key && card.face === face));

    return new Map(come.map(({ node, face }) => [node, take((card) => card.face === face)]));
}

/**
 * Draws the page again by `change`, then shows each card that has come to another pile on its way there. One seen both
 * times is known by its face, and any other comes from a pile that has lost some, where one seen is now missing or a place is empty if it can.
 */
export function flying(page, change) {
    const before = look(page);
    change();
    if (matchMedia('(prefers-reduced-motion: reduce)').matches) return;

    const now = look(page);
    const come = moved(before, now);
    const [loser, lost] = [...before].find(([key, { count }]) => count > (now.get(key)?.count ?? 0)) ?? [];
    const missing = lost?.cards.find(({ face }) => face && !now.get(loser)?.cards.some((card) => card.face === face));
    const source = missing ?? lost?.cards.findLast(({ place }) => !now.get(loser)?.cards.some((card) => card.place === place)) ?? lost?.cards.at(-1);
    const isTaking = [...come].some(([node, from]) => from && node.closest('.cell'));

    for (const [key, { count, cards }] of now) {
        const was = before.get(key) ?? { count: 0, cards: [] };
        const gained = Math.max(count - was.count, 0);
        const fresh = cards.filter(({ node }) => come.has(node));

        for (const card of fresh.length || !gained ? fresh : cards.slice(-gained)) {
            // On a square, one that came from nowhere in place of another is that one, turned over
            const [turned] = card.cell?.matches('.squares .cell') && !gained && !come.get(card.node) ? was.cards : [];
            if (turned) {
                turnOver(card, turned.html);
                continue;
            }

            // A pile may lose a card as it gains one, but where every face was seen, a new one has come from elsewhere
            const came = key !== loser && (gained || was.cards.every(({ face }) => face));
            const from = come.get(card.node) ?? (came ? source : undefined);
            if (from) fly(card, from, isTaking);
        }
    }
}
