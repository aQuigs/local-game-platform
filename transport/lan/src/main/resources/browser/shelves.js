// How long after its last move a swipe is over, in milliseconds: not every browser says so
const STILL = 100;

// The shelves on the page, where they were last put, the tab that was then open, and what waits for a swipe of them to end
let shelves, put, lit, waiting;

const tabsOf = () => shelves.previousElementSibling;
const topOf = (node) => node.getBoundingClientRect().top;
const widthOf = () => shelves.getBoundingClientRect().width;
const openAt = () => [...shelves.children].findIndex((shelf) => !shelf.hasAttribute('inert'));

/** Where the first game of a shelf is in the window, if it is not further down: right under the tabs, which stay in view. */
const underTabs = () => tabsOf().getBoundingClientRect().bottom + parseFloat(getComputedStyle(shelves.parentElement).rowGap);

/** How far the games are scrolled under the tabs. */
const past = () => Math.max(0, underTabs() - topOf(shelves));

/** How tall the shelves have to be for the window to stay where it is once they begin at `top`. */
function heightToStay(top) {
    const below = document.documentElement.scrollHeight - scrollY - shelves.getBoundingClientRect().bottom;

    return scrollY > 0 ? innerHeight - top - below : 0;
}

/**
 * Has the games of a vote lie on a shelf for each tab, to swipe between as the app's pager does. Another one comes in with its first game under the tabs, however
 * far down the open one is scrolled.
 */
export function layShelves() {
    const found = document.querySelector('#page .shelves');
    if (found !== shelves) {
        clearTimeout(waiting);
        [shelves, lit, waiting] = [found];
        document.documentElement.style.removeProperty('--room');
        shelves?.addEventListener('scroll', swiped, { passive: true });
    }
    if (!shelves || waiting) return;

    shelves.scrollLeft = openAt() * widthOf();
    put = shelves.scrollLeft;
    const [tabs, tab] = [tabsOf(), tabsOf().children[openAt()]];
    // Not from under a finger that looks for another
    if (tab.textContent !== lit) tabs.scrollLeft = tab.offsetLeft - (tabs.clientWidth - tab.offsetWidth) / 2;
    lit = tab.textContent;
}

/** Has `open` show another shelf, from its first game. */
export function openShelf(open) {
    document.documentElement.style.setProperty('--room', `${heightToStay(Math.max(underTabs(), topOf(shelves)))}px`);
    open();
    scrollBy(0, -past());
}

/** As the shelves move under a finger, they are as tall as those in view between them, and the tab of the nearest is lit. */
function swiped() {
    if (shelves.scrollLeft === put) return;

    put = undefined;
    clearTimeout(waiting);
    waiting = setTimeout(settle, STILL);

    const at = Math.min(Math.max(shelves.scrollLeft / widthOf(), 0), shelves.children.length - 1);
    const tall = (index) => shelves.children[index].scrollHeight + (index === openAt() ? 0 : past());
    const between = tall(Math.floor(at)) * (1 - at % 1) + tall(Math.ceil(at)) * (at % 1);

    shelves.style.setProperty('--past', `${past()}px`);
    shelves.style.height = `${Math.max(between, heightToStay(topOf(shelves)))}px`;
    [...tabsOf().children].forEach((tab, index) => tab.setAttribute('aria-selected', `${index === Math.round(at)}`));
}

function settle() {
    const at = Math.round(shelves.scrollLeft / widthOf());
    // Held between two, it is let go of later
    if (Math.abs(shelves.scrollLeft - at * widthOf()) > 1) return;

    waiting = undefined;
    put = shelves.scrollLeft;
    if (at === openAt()) shelves.removeAttribute('style');
    else tabsOf().children[at].click();
}
