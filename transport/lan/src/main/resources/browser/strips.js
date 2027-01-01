import { h } from './dom.js';

// In letters, the most that one line of a phone has room for
const LINE = 40;

const HEART = 'M12 20.5C5 15 3 12 3 8.5A4.7 4.7 0 0 1 12 6.6A4.7 4.7 0 0 1 21 8.5C21 12 19 15 12 20.5Z';
const heart = () => h('svg', { viewBox: '0 0 24 24' }, h('path', { d: HEART }));

/**
 * Strips of paper with words on them, one under another, as the app's PaperStrips. `touch` says how the one at a position looks and what clicking it does. Those that there are
 * `likes` for have a heart to click, which has one made by `play`, and once it is told how many like them, that beside one.
 */
export function strips({ pieces, liked, likes: told = {} }, touch, likes, play) {
    const row = (position) => ({ style: `grid-row: ${position + 1}` });

    return h('div', { class: `strips ${liked || Object.keys(told).length ? 'hearted' : ''}` },
        pieces.map(({ words, lead, paper, isCrossed }, position) => {
            const [looks = '', onclick] = touch(position);

            return h(onclick ? 'button' : 'div', { class: `strip ${paper} ${words.length > LINE ? 'long' : ''} ${isCrossed ? 'crossed' : ''} ${looks}`, onclick, ...row(position) }, h('b', { style: `--letters: ${words.length}` }, words), lead && h('small', { style: `--letters: ${lead.length}` }, lead));
        }),
        // After them all, since a button can hold no other
        likes.map((like) => {
            const isLiked = liked.includes(like.position);

            return h('button', { class: 'heart', 'aria-pressed': `${isLiked}`, 'aria-label': `Like “${pieces[like.position].words}”`, onclick: () => play({ ...like, isLiked: !isLiked }), ...row(like.position) }, heart());
        }),
        Object.entries(told).map(([position, count]) => h('span', { class: 'heart', role: 'img', 'aria-label': count === 1 ? '1 like' : `${count} likes`, ...row(Number(position)) }, heart(), `${count}`)));
}
