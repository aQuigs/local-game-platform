import { h, style } from './dom.js';
import { stillOf } from './example.js';
import { keyOf } from './offer.js';
import { drawPiece } from './pieces.js';
import { slanted } from './slant.js';

// All as in the app's Lessons.kt
const LONGEST_UNDER = 14;
const BESIDE = .55;
const FANNED = .5;
const APART = 1.07;
const GAP = 8;
const ARROW = 24;
const FRAME = 10;
const MOST_ABREAST = 4;
const MOST_BOARDS_ABREAST = 3;
// Letters that fit across a small phone, where the app measures its words
const LETTERS = 34;

/** A part of How to play, under its title, with what shows it. */
export const lesson = ({ says, title, shows }) => [
    title && h('h3', {}, title),
    shows ? h('div', { class: 'lesson' }, illustrated(shows), h('p', {}, says)) : h('p', {}, says),
];

/** A few scenes that show a rule, `described` for whoever cannot see them. */
function illustrated({ scenes, described, inOrder }) {
    const isBeside = scenes.some(({ caption = '' }) => caption.length > LONGEST_UNDER);
    const most = Math.min(scenes.some(({ table }) => table.piles.some(isOnBoard)) ? MOST_BOARDS_ABREAST : MOST_ABREAST, Math.floor(LETTERS / longestWord(scenes.map(({ caption = '' }) => caption))));
    const abreast = isBeside ? 1 : Math.ceil(scenes.length / Math.ceil(scenes.length / most));
    const all = scenes.map((scene, index) => h('div', { class: 'scene' }, inOrder && index % abreast > 0 && arrow('from-last'), drawn(scene), captioned(scene)));

    return h('div', { class: 'shows', role: 'img', 'aria-label': described }, h('div', {
        class: isBeside ? 'scenes beside' : 'scenes',
        style: style({ share: isBeside ? BESIDE : 1 / abreast, between: isBeside ? '0px' : inOrder ? `${ARROW + GAP}px` : '12px', each: `min(${scenes.map(eachOf)})` }),
    }, all));
}

/** How many letters the longest word among these has. */
export const longestWord = (texts) => Math.max(0, ...texts.flatMap((text) => text.split(' ')).map((word) => word.length));

const arrow = (looks = '') => h('span', { class: `then ${looks}` }, '→');

const captioned = ({ caption = '', isAllowed }) => (caption || isAllowed !== undefined) && h('span', { class: `caption ${isAllowed === undefined ? '' : isAllowed ? 'allowed' : 'not-allowed'}` }, caption);

const isOnBoard = ({ place }) => place?.type === 'cell';

const stepOf = ({ layout }) => ({ FAN: FANNED, STACK: 0 }[layout] ?? APART);

/** The piles on the board of a table, and those beside it. */
const partsOf = ({ piles }) => [piles.filter(isOnBoard), piles.filter((pile) => !isOnBoard(pile))];

/** How many pieces wide a table is, a square of its board as wide as one. */
function acrossOf(table) {
    const [cells, loose] = partsOf(table);
    const columns = Math.max(0, ...cells.map(({ place }) => place.column + (place.columns ?? 1)));
    const isSheet = cells.some(({ place }) => place.shade === 'SHEET');

    return (isSheet ? slanted(columns, 1).size.columns : columns) + loose.reduce((all, pile) => all + 1 + Math.max(pile.pieces.length - 1, 0) * stepOf(pile), 0);
}

/** How wide a piece can be for a scene to fit in its width. */
function eachOf({ table, next }) {
    const shown = [table, next].filter(Boolean);
    const taken = shown.reduce((all, one) => {
        const [cells, loose] = partsOf(one);

        return all + (cells.length ? FRAME + loose.length * GAP : (loose.length - 1) * GAP);
    }, (shown.length - 1) * (ARROW + 2 * GAP));

    return `calc((var(--wide) - ${taken}px) / ${shown.reduce((all, one) => all + acrossOf(one), 0)})`;
}

/** What a scene shows, and after an arrow what comes of it, with a mark where a piece goes and on what it takes. */
const drawn = ({ table, next, goes = [], takes = [] }) => h('div', { class: 'drawn' }, laid(table, goes, takes), next && [arrow(), ...laid(next)]);

function laid({ deck = '', ...table }, goes = [], takes = []) {
    // Not of the deck at the table under this
    const piles = table.piles.map((pile) => ({ ...pile, deck: pile.deck ?? deck }));
    const [cells, loose] = partsOf({ piles });

    return [
        ...(cells.length ? [boardOf({ ...table, piles: cells }, goes, takes)] : []),
        ...loose.map((pile) => h('span', { class: 'pieces', style: style({ step: stepOf(pile) }) }, pile.pieces.length ? pile.pieces.map((_, position) => drawPiece(pile, position, pile.glow?.[position]?.toLowerCase())) : h('div', { class: 'card empty' }))),
    ].map(unfound);
}

/** `drawn` without what a table's pieces are found by, or those of the table under this would seem to come from it. */
function unfound(drawn) {
    for (const { dataset } of [drawn, ...drawn.querySelectorAll('*')]) {
        for (const name of Object.keys(dataset)) delete dataset[name];
    }

    return drawn;
}

function boardOf(view, goes, takes) {
    const board = stillOf({ view, players: ['', ''] }).querySelector('.board');

    for (const [ids, mark] of [[goes, 'goes'], [takes, 'takes']]) {
        for (const id of ids) board.querySelector(`[data-at="${keyOf(id)}"]`)?.classList.add(mark);
    }

    return board;
}
