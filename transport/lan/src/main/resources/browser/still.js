import { h, update } from './dom.js';
import { fitTable } from './fit.js';
import { flying } from './fly.js';
import { Offer } from './offer.js';
import { keepPictures, pageLooks, usualOrder } from './pieces.js';
import { laySets } from './sets.js';
import { table } from './table.js';

// Nothing on it is clicked, which its window does not let through
const idle = { get: (made, name) => made[name] ?? (() => {}) };

const pictures = keepPictures();

/** Draws each example of a table that the page it is in sends, as the first of its `players` sees it there with the host's `look`, in a phone's window of its own. */
addEventListener('message', async ({ origin, source, data }) => {
    if (origin !== location.origin || source !== parent || !data) return;

    const { dealt: { view, players, drawings }, look } = data;
    const act = new Proxy({ isExample: true, drawings: () => drawings, tone: () => () => {} }, idle);
    const page = document.getElementById('page');
    const drawn = () => h('main', { id: 'page' }, table({ place: { game: '', players, seat: 0 }, showing: { view, moves: [], toAct: [] }, chat: {} }, new Offer(view, []), { order: usualOrder(view), told: [], played: [] }, act));

    await pictures;
    // A table it cannot draw is left out, and How to play goes on without it
    try {
        Object.assign(document.documentElement.dataset, pageLooks(look, view, 0));
        // Its pieces go from one table to the next as the page's do, as one sent it after another is a replay
        flying(page, () => {
            update(page, drawn());
            if (fitTable()) {
                update(page, drawn());
                fitTable();
            }
            laySets();
        }, { played: [], won: [] });
    } catch (error) {
        page.replaceChildren();
        console.error(error);
    }
});
