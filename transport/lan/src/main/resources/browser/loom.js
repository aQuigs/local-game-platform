// A table of which nothing is seen but what looms over it and the board at its foot, as the app's Looming.kt has it
import { PRINTED } from './boards.js';
import { h, style } from './dom.js';
import { drawPiece, lookOf } from './pieces.js';
import { TOWER } from './tower.js';

// What a board is let into: how large the picture of that is, how wide and where in it the hollow for the board, and how much of the height it takes under what stands on it
const SURROUNDINGS = { TOWERPAD: { picture: 'url(towerbase.webp)', ...hollowIn(TOWER.base), under: (TOWER.base.under.bottom - TOWER.base.under.top) / (TOWER.base.under.bottom - TOWER.top) } };

function hollowIn({ width, height, keypad: { left, top, right, bottom } }) {
    return { across: width, down: height, hollow: right - left, x: (left + right) / 2, y: (top + bottom) / 2 };
}

/** What there is on that table: the `pile` that looms, with the `board` as it is `drawn` at its foot, what is `told` to a screen reader alone, and all that can be said or is to be waited for. */
export function loom(pile, board, { drawn, told, buttons, hint }) {
    const { columns, rows } = PRINTED[board];
    const spoken = pile.pieces.map(lookOf(pile).spoken);

    return [
        h('section', { class: 'looms', role: 'img', 'aria-label': [pile.label, ...spoken].join(', ') }, pile.pieces.map((_, position) => drawPiece(pile, position))),
        h('section', { class: 'foot', style: style({ columns, rows, ...SURROUNDINGS[board] }) },
            h('i', { class: 'stone' }),
            drawn,
            h('p', { class: 'notice', 'aria-live': 'polite' }, told),
            h('div', { class: 'words' }, h('span', { class: 'hint', 'aria-live': 'polite' }, hint), buttons)),
    ];
}

/** A button there, with the first of several words over what may be a name if it `isSaid`. */
export function wordButton(words, onclick, isSaid = false) {
    const [, over, under] = (isSaid && /^(\S+) (.+)$/.exec(words)) || [null, '', words];

    return h('button', { style: style({ letters: under.length }), onclick }, over && h('small', {}, over), h('span', {}, under));
}
