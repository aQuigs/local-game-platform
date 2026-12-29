// How long after its last move a swipe is over, in milliseconds: not every browser says so
const STILL = 100;

// The shelves on the page, where they were last put, the tab that was then open, what waits for a swipe of them to end, and whether a tab was clicked meanwhile
let shelves, put, lit, waiting, isAsked;

// How tall the shelves are at the least, for the window to stay where it was as a shorter one was opened
let room = 0;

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

function keepRoom(high) {
    room = Math.max(0, high);
    document.documentElement.style.setProperty('--room', `${room}px`);
}

// What is out of sight of it goes as the window is scrolled back up
addEventListener('scroll', () => { if (room && shelves) keepRoom(Math.min(room, heightToStay(topOf(shelves)))); }, { passive: true });

/**
 * Has the games of a vote lie on a shelf for each tab, to swipe between as the app's pager does. Another one comes in with its first game under the tabs, however
 * far down the open one is scrolled.
 */
export function layShelves() {
    const found = document.querySelector('#page .gameshelves');
    if (found !== shelves) {
        clearTimeout(waiting);
        [shelves, lit, waiting, isAsked] = [found];
        keepRoom(0);
        shelves?.addEventListener('scroll', swiped, { passive: true });
    }
    if (!shelves) return;
    if (waiting) {
        stretch();
        return;
    }

    shelves.scrollLeft = openAt() * widthOf();
    put = shelves.scrollLeft;
    const [tabs, tab] = [tabsOf(), tabsOf().children[openAt()]];
    // Not from under a finger that looks for another
    if (tab.textContent !== lit) tabs.scrollLeft = tab.offsetLeft - (tabs.clientWidth - tab.offsetWidth) / 2;
    lit = tab.textContent;
}

/** Has `open` show another shelf, from its first game. */
export function openShelf(open) {
    isAsked = Boolean(waiting);
    keepRoom(heightToStay(Math.max(underTabs(), topOf(shelves))));
    open();
    scrollBy(0, -past());
}

function swiped() {
    if (!shelves || shelves.scrollLeft === put) return;

    put = undefined;
    clearTimeout(waiting);
    waiting = setTimeout(settle, STILL);
    stretch();
}

/** As the shelves move under a finger, they are as tall as those in view between them, and the tab of the nearest is lit. */
function stretch() {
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
    // A browser goes on to where a swipe was headed, whatever was clicked since
    if (isAsked) tabsOf().children[openAt()].click();
    else if (at === openAt()) shelves.removeAttribute('style');
    else tabsOf().children[at].click();
}
