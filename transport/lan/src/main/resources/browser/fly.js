import { WORTHS, fewest, sum } from './chips.js';
import { h } from './dom.js';
import { ADDED, GOES_ON } from './heard.js';
import { mod } from './live.js';
import { keyOf } from './offer.js';
import { drawBill, drawChips, drawPenny, short } from './pieces.js';
import { COUNTS_WINS } from './props.js';
import { shake } from './roll.js';

// How long a move takes, as in the app's Flight.kt
export const FLIGHT = 200;

// Chips are thrown farther than most cards go
const PAYMENT = 400;

// Bills and pennies take longer, to be told apart on their way, and each leaves so much after the one before
const CASH = 800;
const NEXT_ONE = 64;

// How long a win is seen, and how much of that later the chips of each bet come than those of the one before, but for any past so many, as in the app's Payout.kt
const PAYOUT = 2200;
const LATER = .04;
const MOST_LATER = 6;

// How long a piece takes to be turned over, and how much later each in a line is than the one before
const TURN = 400;
const NEXT = 90;

// How long a ball takes to open
const OPENING = 400;

// How long a piece takes to drop into an upright board
const DROP = 480;

// How long a piece takes on each of its cell's heights that it glides, as in the table's TableView.kt, and how many points of the curve it is drawn at between two places
const GLIDE = 200;
const BENDS = 12;

// How long ink takes to be drawn where it lies, which it is never seen to fly to
const INKING = 300;

// How long pieces take that are thrown up, and how they go, as in the app's Flight.kt
const THROWN = 1100;
const FIRST_LANDS = .6;
const THROWN_UP = 1.8;
const SPIN = 900;

/** The cards drawn of each pile, as they lie in it, or by number in a hand that is handled, and how many it holds, by its key. */
function look(page, played = []) {
    const piles = new Map();

    for (const node of page.querySelectorAll('[data-pile]:not(.preview *, .tried)')) {
        const { pile, count, face, first, of, kind, from, position } = node.dataset;
        const { classList, dataset: { place, number = place } } = node.parentElement;
        const turn = node.matches('.domino') ? parseFloat(getComputedStyle(node).rotate) || 0 : 0;

        if (!piles.has(pile)) piles.set(pile, { count: Number(count), of, kind, from, cards: [] });
        const cell = node.closest('.cell');
        piles.get(pile).cards.push({ node, place: number, face, first, glow: ['won', 'threatened'].find((glow) => classList.contains(glow)), position: Number(position), isPlayed: played.includes(`${pile}@${position}`), turn, lies: node.closest('.chains > div')?.style.cssText ?? (node.closest('.numbered') ? number : undefined), box: node.getBoundingClientRect(), cell, html: (cell || face) && node.outerHTML });
    }

    return piles;
}

/** Has a card go its way from where it was, seen as `html` if it was seen there and now lies hidden. */
function fly({ node, box, cell, first, turn }, { box: from, cell: left, first: was = first, turn: lay }, isTaking, html) {
    if (sourcesOf(cell).length) hush(cell, FLIGHT);

    const [x, y] = [from.x + from.width / 2 - box.x - box.width / 2, from.y + from.height / 2 - box.y - box.height / 2];
    // One that is turned on its side is as wide as it was high
    const scale = Math.max(from.width, from.height) / Math.max(box.width, box.height);

    if (cell?.matches('.holes')) {
        drop(node, box.bottom - cell.getBoundingClientRect().top);
        return;
    }

    // Not a transform, which would be turned with it
    const way = [{ translate: `${x}px ${y}px`, scale, zIndex: 2 }, { translate: '0 0', scale: 1, zIndex: 2 }];
    if (!cell) {
        // A domino sets out as it was seen to lie, though its halves may since have changed places, and turns no farther than it has to
        const by = mod(lay + (first === was ? 0 : 180) - turn + 180, 360) - 180;
        if (by) way.forEach((frame, at) => Object.assign(frame, { rotate: `${turn + (at ? 0 : by)}deg` }));
        node.closest('.chains > div')?.animate({ zIndex: [3, 3] }, FLIGHT);
        // A click as it sets off is for where it was
        if (!node.matches('button')) way.forEach((frame) => Object.assign(frame, { pointerEvents: 'none' }));
        if (html || node.closest('.seat-row')) return flyOver(node, box, way, html);
        node.animate(way, { duration: FLIGHT, easing: 'ease-out', ...(isTaking && left && { delay: FLIGHT, fill: 'backwards' }) });
        return;
    }

    // Raised by the hand that moves it, over the rest, unless one has already put it down here or it glides along the board. One that takes up where it was and more grows from its middle
    const glide = cell.dataset.via && glided(JSON.parse(cell.dataset.via), x, y, cell.getBoundingClientRect());
    if (glide) way.splice(0, 2, ...glide.way);
    else if (Math.hypot(x, y) > box.width) way.splice(1, 0, { translate: `${x / 2}px ${y / 2}px`, scale: (scale + 1) / 2 + .3, zIndex: 2 });
    else if (scale < .5) way[0].translate = '0 0';
    const duration = glide?.duration ?? FLIGHT;
    node.animate(way, { duration, easing: 'ease-in-out' });
    if (!glide) hold(node, duration);
    // Until what it takes is out from under it
    node.parentElement.animate([{ zIndex: 3 }, { zIndex: 3 }], duration * 2);
    // The glow of where it lands is drawn under it, and alone would look like a piece already there
    if (cell.matches('.moved')) for (const pseudoElement of ['::before', '::after']) cell.animate({ opacity: [0, 0] }, { duration, pseudoElement });
}

/** Has a token look for so many `ms` as it does while it is held, as the app's `Piece.inHand`. */
function hold(node, ms) {
    const token = node.matches('[data-held]') ? node : node.querySelector(':scope > [data-held]');

    token?.animate(Object.fromEntries(token.dataset.held.split('; ').map((each) => each.split(': ')).map(([what, is]) => [what, [is, is]])), ms);
}

/** Has a copy of a card go its way over the page, as to a row that scrolls, which would cut off the card itself until it is there, or as the `html` it was seen as. */
function flyOver(node, { x, y, width }, way, html) {
    const copy = drawnAgain(html ?? node.outerHTML).firstChild;
    copy.classList.remove('picked', 'can');
    const over = h('div', { class: 'thrown', style: `position: fixed; inset: ${y}px auto auto ${x}px; --card: ${width}px` }, copy);

    document.getElementById('page').append(over);
    send(over, way, { duration: FLIGHT, easing: 'ease-out' });
    node.animate({ opacity: [0, 0] }, FLIGHT);
}

/** The way from `x` and `y` along a curve through the places `via`, each so many of the `width` and `height` of the cell it goes to from there, as in the app's Flight.kt, and how long that takes. */
function glided(via, x, y, { width, height }) {
    const points = [[x, y], ...via.map(([across, down]) => [across * width, down * height]), [0, 0]];
    const at = (index) => points[Math.max(0, Math.min(points.length - 1, index))];
    const along = [points[0]];
    for (let index = 0; index < points.length - 1; index++) {
        const [start, end] = [at(index), at(index + 1)];
        const leaving = start.map((value, axis) => value + (end[axis] - at(index - 1)[axis]) / 6);
        const coming = end.map((value, axis) => value - (at(index + 2)[axis] - start[axis]) / 6);
        for (let step = 1; step <= BENDS; step++) {
            const t = step / BENDS;
            along.push(start.map((value, axis) => (1 - t) ** 3 * value + 3 * (1 - t) ** 2 * t * leaving[axis] + 3 * (1 - t) * t ** 2 * coming[axis] + t ** 3 * end[axis]));
        }
    }

    const far = (some) => some.map((point, index) => (index ? Math.hypot(point[0] - some[index - 1][0], point[1] - some[index - 1][1]) : 0));
    const steps = far(along);
    const total = sum(steps) || 1;
    let gone = 0;
    // Each point as far into the time as it is along the way
    const way = along.map(([across, down], index) => ({ translate: `${across}px ${down}px`, offset: (gone += steps[index]) / total, zIndex: 2 }));

    return { way, duration: GLIDE * sum(far(points)) / height };
}

/** Lets a piece fall from above its column, so far, and bounce. */
function drop(node, far) {
    const at = (up, offset, easing) => ({ translate: `0 ${-far * up}px`, offset, easing });

    node.animate([at(1, 0, 'cubic-bezier(.33, 0, .67, .33)'), at(0, .7, 'ease-out'), at(.1, .85, 'ease-in'), at(0, 1)], DROP);
}

/** Throws a piece up from where it was, to land after so much of the time that they all take, spinning one way or the other. */
function throwUp({ node, box }, { box: from }, lands, way) {
    const [x, y] = [from.x + from.width / 2 - box.x - box.width / 2, from.y + from.height / 2 - box.y - box.height / 2];
    const duration = THROWN * lands;

    node.animate([{ translate: `${x}px ${y}px`, rotate: `${-SPIN * lands * way}deg` }, {}], { duration, easing: 'cubic-bezier(.4, 0, .2, 1)' });
    node.animate([{ scale: 1, easing: 'ease-out' }, { scale: 1 + THROWN_UP, easing: 'ease-in' }, { scale: 1 }], duration);
}

/** Draws in pen what is new on a sheet, from the start of each stroke, as paper.js has it seen written. */
function inkIn({ node }) {
    for (const stroke of node.querySelectorAll('.stroke')) stroke.animate({ strokeDasharray: ['1', '1'], strokeDashoffset: ['1', '0'] }, { duration: INKING, easing: 'ease-in-out' });
}

/** How many pieces of a line are turned before one, which starts from where the last move went. */
function ahead(page, { cell }) {
    const at = (node) => node.getBoundingClientRect();
    const [here, far] = [at(cell), [...page.querySelectorAll('.cell.moved')].map(at)];
    const steps = far.map(({ x, y }) => Math.round(Math.max(Math.abs(x - here.x), Math.abs(y - here.y)) / here.width));

    return steps.length ? Math.max(Math.min(...steps) - 1, 0) : 0;
}

/** What a piece was, as `html`, drawn again for looks alone. */
function drawnAgain(html) {
    const was = document.createElement('div');
    was.innerHTML = html;
    was.firstChild.removeAttribute('data-pile');
    was.firstChild.removeAttribute('data-panel');

    return was;
}

/** Draws what a piece was over it. */
function lay(node, html) {
    const was = drawnAgain(html);
    was.className = 'was';
    node.parentElement.append(was);

    return was;
}

/** Turns a piece over where it lies: what it was, which is drawn over it until halfway, and then what it is. */
function turnOver({ node }, html, later) {
    const was = lay(node, html);

    was.animate([{ transform: 'none' }, { transform: 'rotateY(90deg) scale(1.25)' }], { duration: TURN / 2, delay: later, easing: 'ease-in', fill: 'forwards' }).finished.then(() => was.remove(), () => {});
    node.animate([{ transform: 'rotateY(-90deg) scale(1.25)' }, { transform: 'none' }], { duration: TURN / 2, delay: later + TURN / 2, easing: 'ease-out', fill: 'backwards' });
}

/** Shakes a piece from side to side where it lies, as the app's `Turning` has one that is stuck. */
const wobble = ({ node }) => shake(node, 6, '12%', TURN);

/** Turns over each goal that is now won where it lay before, to come up lit, and shakes each that is now lost, as the app's `lit` has it. */
function light(before, now) {
    for (const [key, { cards }] of [...now].filter(([, { of }]) => of === 'GOALS')) {
        for (const card of cards) {
            const was = before.get(key)?.cards.find(({ position }) => position === card.position);
            if (!card.glow || card.glow === was?.glow || card.face !== was?.face) continue;

            if (card.glow === 'won') turnOver(card, was.html, 0);
            else wobble(card);
        }
    }
}

/** Rolls a ball where it lies: what was up goes to one edge of it and out of sight, and what is up now comes after it from the other. */
function rollOver({ node }, html, later) {
    const was = lay(node, html);
    const rolled = (from) => Array.from({ length: 9 }, (_, step) => (from + step / 8) * Math.PI / 2).map((angle) => ({ transform: `translateX(${Math.sin(angle) * 50}%) scaleX(${Math.cos(angle)})` }));
    const timing = { duration: TURN, delay: later, easing: 'ease-in-out', fill: 'both' };

    was.querySelector('i').animate(rolled(0), timing).finished.then(() => was.remove(), () => {});
    node.querySelector('i').animate(rolled(-1), { ...timing, fill: 'backwards' });
}

/** Every panel there is, by the key of its pile, and how it looks now. */
const panels = (page) => new Map([...page.querySelectorAll('[data-panel]')].map((node) => [node.dataset.panel, { node, says: node.dataset.says, isBall: node.matches('.BALL'), html: node.outerHTML }]));

/** Fades what each panel was into what it is, which springs up out of it if that was a ball, as the app's `FillingFace` has it. */
function openPanels(before, page) {
    for (const [key, { node, says }] of panels(page)) {
        const old = before.get(key);
        if (!old || old.says === says) continue;

        const was = lay(node, old.html);
        was.animate({ opacity: [1, 0] }, { duration: OPENING / 2, fill: 'forwards' }).finished.then(() => was.remove(), () => {});
        if (old.isBall) node.animate({ scale: [.6, 1.12, 1], transformOrigin: Array(3).fill('50% 70%') }, { duration: OPENING, easing: 'ease-out' });
    }
}

/**
 * Each card seen that has come to another pile, with where one like it lay. Of several alike, as many as can have stayed put, and one that was played did not.
 * One on a pile that has grown and does not show every card has not left it, but is covered. One that came from nowhere may be seen in a source of its pile, which keeps that.
 */
function moved(before, now) {
    const seen = (piles) => [...piles].flatMap(([key, { cards }]) => cards.filter(({ face }) => face).sort((a, b) => a.position - b.position).map((card) => ({ ...card, key })));
    const isCovered = ({ key }) => {
        const { count, cards } = now.get(key) ?? { count: 0, cards: [] };
        return count > Math.max(before.get(key).count, cards.length);
    };
    const were = seen(before).sort((a, b) => a.isPlayed - b.isPlayed);
    const take = (isIt) => {
        const at = were.findIndex(isIt);
        return at < 0 ? undefined : were.splice(at, 1)[0];
    };

    // In a line of dominoes, one that stays may still lie elsewhere, where the line now goes out from another or it makes room for more, and in a row whose places are numbered, at another of them
    const come = seen(now).filter(({ key, face, lies }) => !take((card) => card.key === key && card.face === face && card.lies === lies));

    const copied = ({ key, node, position, face }) => (before.get(key)?.cards.some((was) => was.position === position) ? undefined : sourcesOf(node.closest('.cell, .pile')).flatMap((source) => before.get(source)?.cards ?? []).find((card) => card.face === face));

    return new Map(come.map((card) => [card.node, take(({ face, ...was }) => face === card.face && !isCovered(was)) ?? copied(card)]));
}

const sourcesOf = (cell) => JSON.parse(cell?.dataset.sources ?? '[]');

/** Has a cell say what is in it comes to only once that is seen there, after so many `ms`. */
const hush = (cell, ms) => cell?.querySelector(':scope > .tally')?.animate({ opacity: [0, 0] }, ms);

/** The dice that lie in cells, and those of any shape that are followed off a board, by where. */
const diceIn = (page) => new Map([...page.querySelectorAll('.cell .die[data-face], .odd[data-face]')].map((node) => [node.dataset.die, { node, cell: node.closest('.cell'), sources: sourcesOf(node.closest('.cell, .pile')), face: node.dataset.face, says: node.ariaLabel, box: node.getBoundingClientRect(), html: node.outerHTML }]));

/**
 * Has what each card says it adds, as "+1", fly into its die, which then turns over, or shakes where it can go no further. A die that lay elsewhere before goes its way from there.
 * Those just `rolled` tumble instead.
 */
function turnDice(before, page, added, rolled) {
    const cellOf = (id) => page.querySelector(`.cell[data-at="${CSS.escape(keyOf(id))}"]`);
    const turned = added.map(({ to }) => cellOf(to));

    for (const { words, from, to } of added) {
        const said = cellOf(from).querySelector('.tally');
        const flying = h('b', { class: 'payout tally', style: `font-size: ${getComputedStyle(said).fontSize}` }, words);
        const [start, end] = [said, cellOf(to)].map((node) => at(node.getBoundingClientRect()));

        document.body.append(flying);
        send(flying, [{ ...start, scale: 1 }, { scale: 1.6, offset: .5 }, { opacity: 1, offset: .85 }, { ...end, scale: 1, opacity: 0 }], { duration: ADDED, easing: 'ease-in-out' });
    }

    const now = diceIn(page);
    for (const [place, die] of now) {
        const was = before.get(place);
        const [, source] = was ? [] : die.sources.flatMap((from) => [...before].filter(([other, { says }]) => other.startsWith(`${from}/`) && !now.has(other) && says === die.says))[0] ?? [];

        if (rolled.includes(place) || !die.sources.length) continue;
        if (turned.includes(die.cell)) hush(die.cell, ADDED + TURN);
        if (die.cell && was && was.face !== die.face) turnOver(die, was.html, turned.includes(die.cell) ? ADDED : 0);
        else if (turned.includes(die.cell)) setTimeout(() => wobble(die), ADDED);
        else if (source) fly(die, source);
    }
}

/** What lies in each place for chips, by its key. */
const purses = (page) => new Map([...page.querySelectorAll('[data-purse]')].map((node) => {
    const chips = node.dataset.chips.split(' ').map(Number);

    return [node.dataset.purse, { node, worth: sum(chips), most: Math.max(...chips), box: node.getBoundingClientRect() }];
}));

/** Moves something thrown, which is gone once it is there. */
const send = (thrown, way, timing) => thrown.animate(way, timing).finished.then(() => thrown.remove(), () => {});

/** What cash each has, and where, by whose it is. */
const cash = (page) => new Map([...page.querySelectorAll('[data-cash]')].map((node) => [node.dataset.purseOf, { worth: Number(node.dataset.cash), inPennies: 'pennies' in node.dataset, box: node.getBoundingClientRect() }]));

/** What each that has less than before has paid to each that has more. */
function payments(before, now) {
    const both = [...now].filter(([key]) => before.has(key)).map(([key, purse]) => ({ ...purse, was: before.get(key) }));
    const gained = both.filter(({ worth, was }) => worth > was.worth);

    return both.filter(({ worth, was }) => worth < was.worth).flatMap(({ worth, was }) => gained.map((to) => ({ from: was, to, amount: Math.min(was.worth - worth, to.worth - to.was.worth) })));
}

function payChips(before, page) {
    for (const { from, to: { node, box }, amount } of payments(before, purses(page))) {
        // Over the page to a row that scrolls, as a card is, and as large as there
        const isOver = node.closest('.seat-row');
        const style = isOver && `position: fixed; inset: ${box.y}px auto auto ${box.x}px; width: ${box.width}px; height: ${box.height}px; --card: ${getComputedStyle(node).getPropertyValue('--card')}`;
        const thrown = h('div', { class: 'thrown', ...(style && { style }) }, drawChips(fewest(amount, WORTHS.filter((worth) => worth <= from.most))));

        (isOver ? document.getElementById('page') : node).append(thrown);
        send(thrown, [{ translate: `${from.box.x - box.x}px ${from.box.y - box.y}px` }, { translate: '0 0' }], { duration: PAYMENT, easing: 'ease-out' });
    }
}

/** With its middle in that of a box. */
const at = ({ x, y, width, height }, up = 0) => ({ translate: `calc(${x + width / 2}px - 50%) calc(${y + height / 2 - up}px - 50%)` });

/**
 * Throws chips to each bet that won, and on to whoever bet them, and says how much that is in all over what is said of their chips, or where it is this
 * seat, large in the middle of the table, as the app's `Payout` has it.
 */
function payOut({ seat, bets, sum, words }, page) {
    const name = page.querySelector(`[data-purse-of="${seat}"]`);
    if (!name) return;

    const timing = { duration: PAYOUT, fill: 'both' };
    const boxOf = (of) => page.querySelector(of)?.getBoundingClientRect();
    const purse = name.getBoundingClientRect();
    // Not where a prop has just counted it up itself
    const isLarge = !words && name.matches('.near *') && !COUNTS_WINS.some((type) => page.querySelector(`.${type}`));

    bets.forEach(({ id, paid }, index) => {
        const box = boxOf(`[data-won-at="${CSS.escape(keyOf(id))}"]`);
        if (!box) return;

        const chips = h('div', { class: 'payout' }, drawChips(fewest(paid, WORTHS, 10), paid));
        const late = LATER * Math.min(index, MOST_LATER);
        const above = at({ ...box.toJSON(), y: 0, height: 0 }, 40);
        document.body.append(chips);
        send(chips, [
            above,
            { ...above, offset: late, easing: 'ease-out' },
            { ...at(box), offset: late + .2 },
            { ...at(box), opacity: 1, offset: GOES_ON / PAYOUT, easing: 'ease-in-out' },
            { ...at(purse), opacity: 1, offset: .85 },
            { ...at(purse), opacity: 0, offset: .86 },
            { ...at(purse), opacity: 0 },
        ], timing);
    });

    if (words) document.querySelectorAll(`[data-sum-of="${seat}"]`).forEach((last) => last.remove());

    const said = h('b', { class: `payout sum ${isLarge ? 'large' : ''}`, 'data-sum-of': seat }, words ?? `+${short(sum)}`);
    const rise = isLarge ? 36 : 0;
    const over = isLarge ? boxOf('[data-purse-of="bank"]') ?? boxOf('.table') : (name.querySelector('.facts') ?? name).getBoundingClientRect();
    document.body.append(said);
    send(said, [
        { ...at(over), scale: 0 },
        { ...at(over, rise * .12), scale: 0, offset: .12, easing: 'cubic-bezier(.34, 1.56, .64, 1)' },
        { ...at(over, rise * .3), scale: 1, offset: .3 },
        { ...at(over, rise * .85), scale: 1, opacity: 1, offset: .85 },
        { ...at(over, rise), scale: 1, opacity: 0 },
    ], timing);
}

/** Over the whole page, since what is at either end may be cut off. */
function payCash(before, page) {
    for (const { from, to, amount } of payments(before, cash(page))) {
        // At most as many as the app draws
        const paid = to.inPennies ? fewest(amount, [1], 6).map(drawPenny) : fewest(amount, [500, 100, 50, 20, 10, 5, 1], 6).map(drawBill);

        page.append(...paid);
        paid.forEach((one, index) => send(one, [at(from.box), at(to.box)], { duration: CASH - NEXT_ONE * (paid.length - 1), delay: NEXT_ONE * index, easing: 'ease-in-out', fill: 'both' }));
    }
}

/** Draws the page again by `change`, with nothing on its way to where it was or now is, by its own style either. */
function cut(page, change) {
    const { classList } = document.documentElement;

    for (const flight of page.getAnimations({ subtree: true })) if (!(flight instanceof CSSAnimation)) flight.finish();
    classList.add('cuts');
    change();
    // Read, for all of it to have got there before it moves again
    page.getBoundingClientRect();
    classList.remove('cuts');
}

/**
 * Draws the page again by `change`, then shows each card that has come to another pile on its way there, by a move made with those `played`, who has `won`, and what is `added` to dice that are not `rolled`. On a table that `isCut` from one moment to another, nothing goes anywhere. One seen both
 * times is known by its face, and any other comes from a pile of the same deck that has lost some others, where one seen is now missing or a place is empty if it can.
 */
export function flying(page, change, { played, won, added = [], rolled = [], isCut }) {
    const [shown, dice] = [panels(page), diceIn(page)];
    const [before, held, had, told] = [look(page, played), purses(page), cash(page), page.querySelector('.notice')?.textContent];
    const cells = () => [...page.querySelectorAll('.cell[data-at]')].map(({ dataset }) => dataset.at);
    const left = cells();
    const isChoosing = () => Boolean(page.querySelector('.choices'));
    const wasChoosing = isChoosing();
    if (isCut) return cut(page, change);
    change();
    if (matchMedia('(prefers-reduced-motion: reduce)').matches) return;

    payChips(held, page);
    payCash(had, page);
    turnDice(dice, page, added, rolled);
    for (const win of won) payOut(win, page);
    openPanels(shown, page);
    // Nothing has come from a board to the cards that take its place
    if (isChoosing() !== wasChoosing) return;

    // Nor from one board to another that takes its place, as another player's, which has none of its places, as the app's `sharesBoardWith` has it
    const lies = cells();
    if (left.length && lies.length && !lies.some((key) => left.includes(key))) return;

    const now = look(page);
    light(before, now);

    // Where hands change seats whole, nothing else goes anywhere, as the app's `handedOn` has it
    const handedOn = [...now].filter(([key, { from }]) => before.has(from) && before.get(key)?.from !== from);
    for (const [, { from, cards }] of handedOn) {
        const lay = before.get(from).cards;
        cards.forEach((card, at) => fly(card, lay[at] ?? lay.at(-1)));
    }
    if (handedOn.length) return;

    const come = moved(before, now);
    const known = new Set([...come.values()].map((from) => from?.node));
    const isKnown = ({ node }) => known.has(node) || come.get(node);
    const others = (pile) => (pile ? pile.count - pile.cards.filter(isKnown).length : 0);

    // Of the same kind and deck, as the app's `sortOf`, so that no board comes out of a token
    function sourceOf({ of, kind }) {
        const [loser, lost] = [...before].find(([key, pile]) => pile.of === of && pile.kind === kind && others(pile) > others(now.get(key))) ?? [];
        const left = lost?.cards.filter((card) => !isKnown(card)) ?? [];
        const stay = now.get(loser)?.cards ?? [];
        const missing = left.filter(({ face }) => face && !stay.some((card) => card.face === face));

        return { loser, missing, source: missing[0] ?? left.find(({ isPlayed }) => isPlayed) ?? left.findLast(({ place }) => !stay.some((card) => card.place === place)) ?? lost?.cards.at(-1) };
    }

    // Where more than one pile hides more than it did, as when a deck is made anew, nobody can tell which went where, as the app's `facesOnTheWay` has it
    const hidden = (pile) => (pile ? pile.count - pile.cards.filter(({ face }) => face).length : 0);
    const isPlain = [...now].filter(([key, pile]) => hidden(pile) > hidden(before.get(key))).length <= 1;

    // Not cards, for them to be grabbed at once
    const thrown = [...come.keys()].filter((node) => node.matches('.strewn .man'));
    const isTaking = [...come].some(([node, from]) => from && node.closest('.cell'));
    // What a move on a board has come to is not told before it has been made
    const notice = page.querySelector('.notice');
    if (notice?.textContent !== told && (added.length || [...come.keys()].some((node) => node.closest('.cell')))) notice?.animate({ opacity: [0, 0] }, added.length ? ADDED + TURN : thrown.length ? THROWN : page.querySelector('.holes') ? DROP : FLIGHT);

    for (const [key, pile] of now) {
        const { count, of, cards } = pile;
        const { loser, source, missing } = sourceOf(pile);
        const was = before.get(key) ?? { count: 0, cards: [] };
        const gained = Math.max(count - was.count, 0);
        const fresh = cards.filter(({ node }) => come.has(node));

        // Where every face was there before, what has come lies under them, unless the deck has two of a face
        for (const card of fresh.length || !gained ? fresh : cards.slice(-gained).filter(({ face }) => !face || of || source?.face === face)) {
            // Ink is drawn in where it lies, though not all of a sheet that has only now been shown
            if (card.cell && card.node.matches('.ink')) {
                if (before.size) inkIn(card);
                continue;
            }

            // On a square, one that came from nowhere in place of another is that one, turned over, unless it is from a rack
            const [turned] = card.cell?.matches('.table:not(:has(.hand .racked)) .squares .cell') && !gained && !come.get(card.node) ? was.cards : [];
            if (turned) {
                (pile.kind === 'BALL' ? rollOver : turnOver)(card, turned.html, ahead(page, card) * NEXT);
                continue;
            }

            // A pile may lose a card as it gains one, but where every face was seen, a new one has come from elsewhere
            const came = key !== loser && (gained || was.cards.every(({ face }) => face));
            const seen = came && isPlain && !card.face ? missing.shift() : undefined;
            const from = come.get(card.node) ?? seen ?? (came ? source : undefined);
            const at = thrown.indexOf(card.node);
            if (from && at >= 0) throwUp(card, from, FIRST_LANDS + (1 - FIRST_LANDS) * (at + 1) / thrown.length, at % 2 ? -1 : 1);
            else if (from) fly(card, from, isTaking, seen?.html);
            else if (sourcesOf(card.cell).length) card.node.animate({ opacity: [0, 1] }, FLIGHT);
        }
    }
}
