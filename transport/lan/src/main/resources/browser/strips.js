import { h } from './dom.js';
import { keyOf } from './offer.js';

// How far in from an edge the strips fade
const FADE = 28;

// For how many milliseconds they stay where someone scrolled them
const LEFT_ALONE = 2500;

// How the strips last faded, for a page drawn anew to leave that as it is, since a change of it has all its looks worked out again
let fading;

const HEART = 'M12 20.5C5 15 3 12 3 8.5A4.7 4.7 0 0 1 12 6.6A4.7 4.7 0 0 1 21 8.5C21 12 19 15 12 20.5Z';
const heart = () => h('svg', { viewBox: '0 0 24 24' }, h('path', { d: HEART }));

/**
 * The strips of paper of all these `piles`, with words on them, one under another, as the app's PaperStrips. `touch` says how the one at a position of a pile looks and what clicking it
 * does. Those that there are `likes` for have a heart to click, which has one made by `play`, and once it is told how many like them, that beside one.
 */
export function strips(piles, touch, likes, play) {
    const all = piles.flatMap((pile) => pile.pieces.map((piece, position) => ({ pile, piece, position })));
    const row = (at) => ({ style: `grid-row: ${at + 1}` });

    return h('div', { class: 'strips', style: fading },
        all.map(({ pile, piece: { words, lead, paper, isCrossed }, position }, at) => {
            const [looks = '', onclick] = touch(pile, position);
            const end = pile.liked || Object.keys(pile.likes ?? {}).length ? 'hearted' : '';

            return h(onclick ? 'button' : 'div', { class: `strip ${paper} ${end} ${isCrossed ? 'crossed' : ''} ${looks}`, 'data-paper': paper, onclick, ...row(at) }, h('b', {}, words), lead && h('small', {}, lead));
        }),
        // After them all, since a button can hold no other
        all.map(({ pile, piece, position }, at) => {
            const count = pile.likes?.[position];
            if (count) return h('span', { class: 'heart', role: 'img', 'aria-label': count === 1 ? '1 like' : `${count} likes`, ...row(at) }, heart(), `${count}`);

            const like = likes.find((each) => each.position === position && keyOf(each.pile) === keyOf(pile.id));
            const isLiked = pile.liked?.includes(position);

            return like && h('button', { class: 'heart', 'aria-pressed': `${isLiked}`, 'aria-label': `Like “${piece.words}”`, onclick: () => play({ ...like, isLiked: !isLiked }), ...row(at) }, heart());
        }));
}

/** Fades the strips where there are more of them than are in view, but never for more than there is. */
function fade(list) {
    const { scrollTop, clientHeight, scrollHeight } = list;
    fading = `--above: ${Math.min(scrollTop, FADE)}px; --below: ${Math.min(scrollHeight - clientHeight - scrollTop, FADE)}px`;

    if (list.getAttribute('style') !== fading) list.setAttribute('style', fading);
}

/** Leaves the strips where someone has just scrolled them. */
const moved = ({ currentTarget }) => { currentTarget.movedAt = Date.now(); };

/** Has the strips on the page scrolled to one that is on other paper now, as one that is read out is, and others to the first, as the app does. */
export function followStrips() {
    for (const list of document.querySelectorAll('#page .strips')) {
        const all = [...list.querySelectorAll('.strip')];
        const now = all.map((strip) => ({ words: strip.firstChild.textContent, paper: strip.dataset.paper }));
        const were = list.were ?? now;
        if (!list.were) for (const event of ['touchmove', 'wheel']) list.addEventListener(event, moved, { passive: true });
        list.were = now;
        list.onscroll = () => fade(list);

        // Never from under a finger
        const isHeld = Date.now() < list.movedAt + LEFT_ALONE;
        const turned = all.find((_, at) => now[at].words === were[at]?.words && now[at].paper !== were[at].paper);
        const to = areOthers(were, now) ? 0 : turned && !isHeld ? turned.offsetTop - (list.clientHeight - turned.offsetHeight) / 2 : list.scrollTop;

        if (to !== list.scrollTop) list.scrollTo({ top: to, behavior: matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth' });
        fade(list);
    }
}

/** Whether most of what these strips say was not there before. Some of it may be on both, as an answer left blank. */
function areOthers(before, strips) {
    const [said, says] = [before, strips].map((each) => new Set(each.map(({ words }) => words)));

    return [...says].filter((words) => said.has(words)).length * 2 <= says.size;
}
