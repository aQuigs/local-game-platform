// How far the cards of a table shrink at most, and at a time, and the words of its buttons
const LEAST = .6;
const STEP = .95;
const LEAST_WORDS = .6;

// What was last fitted to which window, and how large its cards were then
let last = {};

/** How wide what `row` holds is, whichever of its ends that goes over. */
function across(row) {
    const boxes = [...row.children].map((each) => each.getBoundingClientRect());

    return Math.max(...boxes.map(({ right }) => right)) - Math.min(...boxes.map(({ left }) => left));
}

/**
 * Shrinks the buttons until they are on one line, and the cards until the table is no taller than its window. The cards
 * do not grow again in the same game, so that they stay where they are as what is around them comes and goes, but for
 * what takes lines of its own, as a bid or dozens of dice to choose from do: the rest is not played with cards as small as that took.
 */
export function fitTable() {
    const table = document.querySelector('#page .table');
    if (!table) return;

    const { style, clientWidth, clientHeight } = document.documentElement;
    const buttons = table.querySelector('.buttons');
    const of = [table.dataset.match, clientWidth, clientHeight, buttons.children.length > 5, Boolean(table.querySelector('.bidder')), Boolean(table.querySelector('.shared .dice.spread'))].join();
    if (last.of !== of) last = { of, size: 1 };

    style.setProperty('--words', 1);
    if (across(buttons) > buttons.clientWidth) style.setProperty('--words', Math.max(LEAST_WORDS, buttons.clientWidth / across(buttons)));

    style.setProperty('--shrunk', last.size);
    // The height of the window as the table has it, which a phone's address bar changes and that of the page does not
    const most = Math.ceil(parseFloat(getComputedStyle(table).minHeight));
    while (last.size > LEAST && table.offsetHeight > most) {
        last.size *= STEP;
        style.setProperty('--shrunk', last.size);
    }
}

addEventListener('resize', fitTable);
