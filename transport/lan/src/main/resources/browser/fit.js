// How far the cards of a table shrink at most, and at a time, and the words of its buttons
const LEAST = .6;
const STEP = .95;
const LEAST_WORDS = .6;

// The height of the dots under words in pages, with the gap over them, as style.css draws them
const DOTS = 12;

// What was last fitted to which window, and how large its cards were then
let last = {};

// Which words to say, in a window so large, lie on each page if they lie in pages, with how high a page is, and the page shown
let paging = { at: 0 };

const keyOf = (words) => `${document.documentElement.clientWidth} ${document.documentElement.clientHeight} ${words.join('|')}`;

/** How wide what `row` holds is, whichever of its ends that goes over. */
function across(row) {
    const boxes = [...row.children].map((each) => each.getBoundingClientRect());

    return Math.max(...boxes.map(({ right }) => right)) - Math.min(...boxes.map(({ left }) => left));
}

/** How these `words` to say lie in pages in this window, as they were last fitted: `pages` of their indices and how `high` each is, or none where they need none or are yet to be fitted. */
export function wordPages(words) {
    return paging.key === keyOf(words) && paging.pages ? paging : null;
}

/**
 * Shrinks the buttons until they are on one line, and the cards until the table is no taller than its window. The cards
 * do not grow again in the same game, so that they stay where they are as what is around them comes and goes, but for
 * what takes lines of its own, as a bid or dozens of dice to choose from do: the rest is not played with cards as small as that took.
 * Whether words to say are newly found to need pages, in which they are to be drawn again before anything else is fitted.
 */
export function fitTable() {
    const table = document.querySelector('#page .table');
    if (!table) return false;

    const { style, clientWidth, clientHeight } = document.documentElement;
    const buttons = table.querySelector('.buttons');
    const of = [table.dataset.match, clientWidth, clientHeight, table.querySelectorAll('.buttons > :not(.pages, .dots), .pages button').length > 5, Boolean(table.querySelector('.bidder')), Boolean(table.querySelector('.shared .dice.spread'))].join();
    if (last.of !== of) last = { of, size: 1 };

    style.setProperty('--words', 1);
    style.setProperty('--shrunk', last.size);
    // The height of the window as the table has it, which a phone's address bar changes and that of the page does not
    const most = Math.ceil(parseFloat(getComputedStyle(table).minHeight));
    const asked = table.querySelector('.hint.asked');
    // Not by `remove`, which writes the class anew even without it, and so has Chrome lay out the whole page for each view
    asked?.classList.toggle('apart', false);
    // Too wide for a line even at their smallest, they take more, as more than five buttons do
    buttons.classList.toggle('wraps', across(buttons) * LEAST_WORDS > buttons.clientWidth);
    // A question that they would leave less than a letter of has a line of its own, and anywhere else stays as it is, cut short as it may be
    if (asked) asked.classList.toggle('apart', asked.clientWidth < parseFloat(getComputedStyle(asked).fontSize));
    if (paged(table, () => table.offsetHeight - most)) return true;
    // Again while they are too wide, since what is around the words stays as it is. A row as wide as they are may leave out a part of a pixel
    for (let words = 1; words > LEAST_WORDS && across(buttons) > buttons.clientWidth + 1;) {
        words = Math.max(LEAST_WORDS, words * (buttons.clientWidth - 1) / across(buttons));
        style.setProperty('--words', words);
    }

    while (last.size > LEAST && table.offsetHeight > most) {
        last.size *= STEP;
        style.setProperty('--shrunk', last.size);
    }

    return false;
}

/**
 * Works out, once the words to say or the window change, whether they lie in pages that scroll sideways, as the app's words do: where more than two
 * lines of them make the table taller than its window, by as much as `over` measures, as few pages as leave it no taller, of two lines at least, and
 * as even as they can be. Whether they are to be drawn in pages that they are not in yet. The page shown stays, however they are drawn again.
 */
function paged(table, over) {
    const said = [...table.querySelectorAll('[data-say]')];
    const key = keyOf(said.map((each) => each.textContent));
    const pages = table.querySelector('.pages');

    if (pages) {
        showing(pages);
        return false;
    }
    if (paging.key === key) return false;

    paging = { key, at: paging.at, ...linesOf(said, over) };

    return Boolean(paging.pages);
}

/** Which of the words `said` go on each page, by where they are among them, from the lines they lie in as they are: none where they need no pages. */
function linesOf(said, over) {
    // The foot of each, which those in a line share
    const feet = said.map((each) => each.offsetTop + each.offsetHeight);
    const lines = [...new Set(feet)].sort((a, b) => a - b);
    if (lines.length <= 2) return {};

    const excess = over();
    if (excess <= 0) return {};

    const line = lines[1] - lines[0];
    const count = Math.ceil(lines.length / Math.max(2, lines.length - Math.ceil((excess + DOTS) / line)));
    const rows = Math.ceil(lines.length / count);
    // To the fraction of a pixel, which a whole one short at each line would cut from the last
    const [first, second] = lines.slice(0, 2).map((foot) => said[feet.indexOf(foot)].getBoundingClientRect());
    const high = Math.ceil((rows - 1) * (second.bottom - first.bottom) + first.height);

    return { high, pages: Array.from({ length: count }, (_, page) => feet.flatMap((foot, at) => (Math.floor(lines.indexOf(foot) / rows) === page ? [at] : []))) };
}

/** Turns to the page of the dot nearest to where the dots are clicked, as they are smaller than a finger. */
export function turnPage({ currentTarget: { children, previousElementSibling: pages }, clientX }) {
    const far = [...children].map((dot) => Math.abs(dot.getBoundingClientRect().x + dot.offsetWidth / 2 - clientX));

    pages.scrollTo({ left: far.indexOf(Math.min(...far)) * pages.clientWidth, behavior: 'smooth' });
}

/** Keeps `pages` on the page last shown, where they are newly drawn, and follows which that is as they scroll, with the dot under them that stands for it. */
function showing(pages) {
    const width = pages.clientWidth;
    if (!width) return;

    const shown = () => {
        paging.at = Math.round(pages.scrollLeft / width);
        [...pages.nextElementSibling.children].forEach((dot, at) => dot.classList.toggle('at', at === paging.at));
    };
    if (!pages.isShowing) {
        pages.scrollLeft = Math.min(paging.at, pages.children.length - 1) * width;
        pages.isShowing = true;
        shown();
    }
    pages.onscroll = shown;
}
