// How a tower gets up from the table to loom over it, and lies down again, as the app's Rising.kt and TowerFace.kt have it. The table can be clicked from the start, and
// the tower once it stands
import { h } from './dom.js';
import { AWAY, GETS_UP, LIES_DOWN, TOWER } from './tower.js';
import { ZOOM, zoom } from './zoom.js';

const { anchor: ANCHOR, rise: VIEWS, base: { under: UNDER } } = TOWER;

// From here on its way up it stands: its own pictures come over the last of its views, which has the top of it as well, and its base is what looms stands on
const UPRIGHT = 1 - 1 / VIEWS.views;
const ABOVE_BASE = `inset(0 0 ${VIEWS.height - VIEWS.anchor.y - (UNDER.top - ANCHOR.y) / VIEWS.larger}px)`;

// Where each of its views is all there is of it, one turning into the next in between
const TURNS = Array.from({ length: VIEWS.views }, (_, view) => UPRIGHT * view / (VIEWS.views - 1));

// How far on its way from its first view to the next one that gets up has come over the picture of it lying on its board, which is not quite the same
const COMES = TURNS[1] / 2;

const IN_AND_OUT = 'cubic-bezier(.65, 0, .35, 1)';

// How flat the table is at least. A browser that meets one with no height at all leaves out every drawing on it, for good
const FLAT = .01;

// How often each way is measured. In between, the browser has it go straight
const FRAMES = 40;

// What is hidden now until the tower is there
let hidden = [];

/** Where the tower of a `table` is: where on the page its anchor is, and how large a pixel of its views is there. */
function standOf(table) {
    const standing = table.querySelector('.looms .standing')?.getBoundingClientRect();

    if (standing) {
        const scale = standing.width / TOWER.width;

        return { x: standing.x + ANCHOR.x * scale, y: standing.y + ANCHOR.y * scale, scale: scale * VIEWS.larger };
    }

    const cell = table.querySelector('.cell:has(.prop.tower)');
    if (!cell) return null;

    const [{ x, y, width, height }, board] = [cell, cell.closest('.board')].map((node) => node.getBoundingClientRect());

    return { x: x + width / 2, y: y + height / 2, scale: board.width / getComputedStyle(cell).getPropertyValue('--columns') / VIEWS.cell };
}

/** Where it is part of the way up, growing as many times larger with each step, and where it meets the table, for an eye that has come so far down to that. */
function between(lies, stands, part) {
    const scale = lies.scale * (stands.scale / lies.scale) ** part;
    const [x, y] = ['x', 'y'].map((at) => lies[at] + (stands[at] - lies[at]) * part);

    return { part, x, y, scale, foot: y + VIEWS.over * scale * Math.sin(part * Math.PI / 2) };
}

/** Where the picture of its base is on its way, once it is upright. */
function baseOf({ x, y, scale }) {
    const pixel = scale / VIEWS.larger;

    return { x: x + (UNDER.left - ANCHOR.x) * pixel, y: y + (UNDER.top - ANCHOR.y) * pixel, width: (UNDER.right - UNDER.left) * pixel };
}

/** How far what looms stands on has come from the base of the tower, once that is upright, to where it lies. */
const settled = (part) => Math.max(part - UPRIGHT, 0) / (1 - UPRIGHT);

/** How one of two views is seen as each turns into the next: the one that is `going`, or the one that is coming, which is the last once it is upright. Added together, they are as solid as either. */
function turning(isGoing) {
    const frames = TURNS.slice(1).flatMap((end, view) => {
        const backgroundPosition = `${(isGoing ? view : view + 1) * 100 / (VIEWS.views - 1)}% 0`;

        return [{ offset: TURNS[view], backgroundPosition, opacity: isGoing ? 1 : 0, clipPath: 'inset(0)' }, { offset: end, backgroundPosition, opacity: isGoing ? 0 : 1, clipPath: 'inset(0)' }];
    });

    return [...frames, { ...frames.at(-1), clipPath: ABOVE_BASE }, { ...frames.at(-1), clipPath: ABOVE_BASE, offset: 1 }];
}

/** A copy of a table, where that is, with all of its board, and where the part of that was that was looked at closely, if any. */
function copyOf(table) {
    const { x, y, width } = table.getBoundingClientRect();
    const copy = table.cloneNode(true);
    const part = copy.querySelector('.part.cut');

    copy.querySelectorAll('.over').forEach((over) => over.remove());
    Object.assign(copy.style, { left: `${x}px`, top: `${y}px`, width: `${width}px` });
    part?.classList.remove('cut');
    part?.querySelector('.board').style.removeProperty('--near');
    part?.querySelector('.board').style.removeProperty('--past');

    return { copy, x, y, closely: part && table.querySelector('.part > .board').getBoundingClientRect() };
}

/** What is to be done once `page` is as `fresh` is, for its tower to be seen on its way if it has got up or lain down. */
export function rising(page, fresh) {
    const isUp = Boolean(fresh.querySelector('.loom'));
    const before = page.querySelector(isUp ? '.table' : '.loom');
    const from = before && standOf(before);
    if (!from || matchMedia('(prefers-reduced-motion: reduce)').matches) return () => {};

    const was = copyOf(before);

    return () => {
        const table = page.querySelector(isUp ? '.loom' : '.table');
        const to = table && standOf(table);
        if (!to) return;

        if (isUp) go({ millis: GETS_UP, stands: to, open: was, loom: table });
        else go({ millis: LIES_DOWN, stands: from, open: copyOf(table), loom: was.copy, table });
    };
}

/**
 * Has the tower go from where it lies on a copy of the `open` table, which shows all of its board, to where it `stands`, or if there is a `table` to lie on, the other way, with
 * that hidden and a copy of the `loom` gone once it is not upright. A board looked at closely zooms out first, or back in after. Its keys are dark and cannot be clicked until
 * it stands.
 */
function go({ millis, stands, open, loom, table }) {
    hidden.forEach((each) => each.cancel());
    document.querySelector('.rising')?.remove();

    const views = [0, 1].map(() => h('i', { class: 'views', style: `width: ${VIEWS.width}px; height: ${VIEWS.height}px; background-size: ${VIEWS.views * 100}%` }));
    const turns = h('div', { class: 'turning' }, views);
    const layers = h('div', { class: 'rising', 'aria-hidden': 'true', inert: '' }, open.copy, turns, table && loom);
    document.body.append(layers);
    if (table) loom.querySelectorAll('.foot > :is(.board, .words)').forEach((keys) => keys.remove());

    const [lies, board] = [standOf(open.copy), open.copy.querySelector('.board')];
    const wait = open.closely && !table ? ZOOM : 0;
    const timing = { duration: millis, delay: wait, fill: 'backwards', easing: IN_AND_OUT, direction: table ? 'reverse' : 'normal' };
    const zooms = !open.closely ? [] : table ? zoom(table.querySelector('.part > .board'), board.getBoundingClientRect(), millis) : [...zoom(board, open.closely), turns.animate({ visibility: ['hidden', 'hidden'] }, wait)];
    const marks = [open.copy.querySelector('.nearness')?.animate({ opacity: [1, 0] }, { duration: ZOOM, fill: 'forwards' }), table?.querySelector('.nearness')?.animate({ opacity: [0, 1] }, { duration: ZOOM, delay: millis, fill: 'backwards' })];
    const onWay = (node, look) => node.animate(Array.from({ length: FRAMES + 1 }, (_, frame) => look(between(lies, stands, frame / FRAMES))), timing);
    const about = (node, { x, y }, box) => Object.assign(node.style, { transformOrigin: `${x - box.x}px ${y - box.y}px` });

    about(open.copy, lies, open);
    onWay(open.copy, ({ part, x, foot, scale }) => ({
        transform: `translate(${x - lies.x}px, ${foot - lies.y}px) scale(${scale / lies.scale}, ${scale / lies.scale * Math.max(Math.cos(part * Math.PI / 2), FLAT)})`,
    }));
    // All on it but its board fades before it can leave the screen
    for (let kept = board; kept && kept !== open.copy; kept = kept.parentElement) {
        for (const other of kept.parentElement.children) if (other !== kept && !other.matches('.nearness')) onWay(other, ({ scale }) => ({ opacity: Math.max(1 - (scale / lies.scale - 1) / AWAY, 0) }));
    }
    turns.animate([{ opacity: 0 }, { opacity: 1, offset: COMES }, { opacity: 1 }], timing);
    views.forEach((view, at) => {
        onWay(view, ({ x, y, scale }) => ({ transform: `translate(${x - VIEWS.anchor.x * scale}px, ${y - VIEWS.anchor.y * scale}px) scale(${scale})` }));
        view.animate(turning(at === 0), timing);
    });

    const looms = loom.querySelector('.looms');
    about(looms.firstChild, stands, looms.getBoundingClientRect());

    const foot = loom.querySelector('.foot');
    const stone = foot.querySelector('.stone');
    const [at, box] = [stone, foot].map((node) => node.getBoundingClientRect());
    const under = baseOf(stands);
    const upright = [{ opacity: 0, easing: 'step-end' }, { opacity: 1, offset: UPRIGHT }, { opacity: 1 }];
    hidden = [
        ...zooms,
        ...marks.filter(Boolean),
        onWay(looms.firstChild, ({ x, y, scale }) => ({ transform: `translate(${x - stands.x}px, ${y - stands.y}px) scale(${scale / stands.scale})` })),
        // As far from the tower's base as it is to lie once that stands, and growing with the tower, so that a stone that is that base never leaves it
        onWay(foot, (way) => {
            const [base, come] = [baseOf(way), settled(way.part)];
            const [x, y] = ['x', 'y'].map((side) => base[side] + (at[side] - under[side]) * way.scale / stands.scale * come);
            const grown = base.width * (1 + (at.width / under.width - 1) * come) / at.width;

            return { transform: `translate(${x - box.x - (at.x - box.x) * grown}px, ${y - box.y - (at.y - box.y) * grown}px) scale(${grown})` };
        }),
        stone.animate([{ clipPath: 'inset(0)' }, { clipPath: 'inset(0)', offset: UPRIGHT }, { clipPath: `inset(0 ${Math.max(at.right - box.right, 0)}px 0 ${Math.max(box.x - at.x, 0)}px)` }], timing),
        foot.animate([{ opacity: 0 }, { opacity: 0, offset: UPRIGHT }, { opacity: 1 }], { ...timing, pseudoElement: '::before' }),
        looms.animate([{ opacity: 0 }, { opacity: 0, offset: UPRIGHT }, { opacity: 1 }], timing),
        (table ? loom : foot).animate(upright, timing),
    ];
    if (!table) hidden.push(...[...loom.querySelectorAll('.foot > :is(.board, .words)')].map((keys) => keys.animate({ visibility: ['hidden', 'hidden'] }, wait + millis)));
    if (table) hidden.push(...[...table.querySelectorAll(':scope > :not(header, .over), header > :not(button)')].map((node) => node.animate({ opacity: [0, 0] }, millis)));
    Promise.all(layers.getAnimations({ subtree: true }).map(({ finished }) => finished)).then(() => layers.remove(), () => {});
}
