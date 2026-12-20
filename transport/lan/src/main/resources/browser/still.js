import { h, update } from './dom.js';
import { stillOf } from './example.js';
import { fitTable } from './fit.js';
import { flying } from './fly.js';
import { keepPictures, pageLooks } from './pieces.js';
import { laySets } from './sets.js';

const pictures = keepPictures();

/** What of a table that shows only a toy there is to see. */
const TOY = '.live canvas, svg.live, .springtray canvas, .mat > *, .peg-board, .paper, .shaker, .pad, .word-card, .clues-card, .strip';

/** Where in the window that is. */
function seen() {
    const boxes = [...document.querySelectorAll(TOY)].map((each) => each.getBoundingClientRect());
    const [left, top] = ['left', 'top'].map((side) => Math.min(...boxes.map((box) => box[side])));
    const [right, bottom] = ['right', 'bottom'].map((side) => Math.max(...boxes.map((box) => box[side])));

    return { left, top, width: right - left, height: bottom - top };
}

/** Draws each example of a table that the page it is in sends, as the first of its `players` sees it there with the host's `look`, in a phone's window of its own, or only the toy of a `view`. */
addEventListener('message', async ({ origin, source, data }) => {
    if (origin !== location.origin || source !== parent || !data) return;

    const { dealt, look, view: isAlone } = data;
    const page = document.getElementById('page');
    const drawn = () => h('main', { id: 'page' }, stillOf(dealt));

    await pictures;
    // A table it cannot draw is left out, and How to play goes on without it
    try {
        document.body.classList.toggle('alone', Boolean(isAlone));
        Object.assign(document.documentElement.dataset, pageLooks(look, dealt.view, 0));
        // Its pieces go from one table to the next as the page's do, as one sent it after another is a replay
        flying(page, () => {
            update(page, drawn());
            if (fitTable()) {
                update(page, drawn());
                fitTable();
            }
            laySets();
        }, { played: [], won: [] });
        if (isAlone) frameElement.onseen(seen());
    } catch (error) {
        page.replaceChildren();
        console.error(error);
    }
});
