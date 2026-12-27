import { h, update } from './dom.js';
import { stillOf } from './example.js';
import { fitTable } from './fit.js';
import { flying } from './fly.js';
import { keepPictures, pageLooks } from './pieces.js';
import { bringPictures } from './pictures.js';
import { laySets } from './sets.js';

keepPictures();

/** What of a table that shows only a toy there is to see: its canvas, but for one that reaches over what is above it, for tweezers that lie still there. */
const TOY = '.live:not(.tissue-hoop) canvas, .tissue-hoop, svg.live, .springtray canvas, .mat > *, .peg-board, .paper, .shaker, .pad, .word-card, .clues-card, .strip, .form';

/** Where in the window that is. */
function seen() {
    const boxes = [...document.querySelectorAll(TOY)].map((each) => each.getBoundingClientRect());
    const [left, top] = ['left', 'top'].map((side) => Math.min(...boxes.map((box) => box[side])));
    const [right, bottom] = ['right', 'bottom'].map((side) => Math.max(...boxes.map((box) => box[side])));

    return { left, top, width: right - left, height: bottom - top };
}

/** Draws the example of a table that the page it is in has its frame show, as the first of its `players` sees it there with the host's `look`, in a phone's window of its own, or only its `toy`. */
window.show = () => {
    const { dealt, look, toy, isPlayed } = frameElement.shown;
    const page = document.getElementById('page');
    const drawn = () => h('main', { id: 'page' }, stillOf(dealt));

    // A table it cannot draw is left out, and How to play goes on without it
    try {
        document.body.classList.toggle('alone', Boolean(toy));
        document.body.classList.toggle('played', Boolean(isPlayed));
        Object.assign(document.documentElement.dataset, pageLooks(look, dealt.view, 0));
        // Its pieces go from one table to the next as the page's do, as one sent it after another is a replay
        flying(page, () => {
            update(page, drawn());
            if (fitTable()) {
                update(page, drawn());
                fitTable();
            }
            laySets();
            bringPictures();
        }, { played: [], won: [] });
        if (toy) frameElement.onseen(seen());
    } catch (error) {
        page.replaceChildren();
        console.error(error);
    }
};
if (frameElement.shown) show();
