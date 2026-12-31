import { PRINTED } from './boards.js';
import { h, style } from './dom.js';
import { stillToy } from './draw.js';
import { stillOf } from './example.js';
import { keyOf } from './offer.js';
import { drawPiece, lookOf, marks } from './pieces.js';
import { slanted } from './slant.js';

// All as in the app's Lessons.kt
const LONGEST_UNDER = 14;
const BESIDE = .55;
const FANNED = .5;
const APART = 1.07;
const GAP = 8;
const BETWEEN = 12;
const ARROW = 24;
const FRAME = 10;
const MOST_ABREAST = 4;
const MOST_BOARDS_ABREAST = 3;
const MOST_WIDE_ABREAST = 2;
const WIDE = 4;
const LEAST = 13;
// Of what a small phone has, and of a letter, where the app measures both
const NARROWEST = 260;
const LETTER = 7.5;

/** A part of How to play, under its title, with what shows it, where any tables are of these `players`. */
export const lesson = ({ says, title, shows }, players = []) => [
    title && h('h3', {}, title),
    shows ? h('div', { class: 'lesson' }, illustrated(shows, players), h('p', {}, says)) : h('p', {}, says),
];

/** A few scenes that show a rule, `described` for whoever cannot see them. */
function illustrated({ scenes, described, inOrder }, players) {
    const isBeside = scenes.some(({ caption = '' }) => caption.length > LONGEST_UNDER);
    const between = isBeside ? 0 : inOrder ? ARROW + GAP : BETWEEN;
    const abreast = isBeside ? 1 : abreastOf(scenes, between);
    const all = scenes.map((scene, index) => h('div', { class: 'scene' }, inOrder && index % abreast > 0 && arrow('from-last'), drawn(scene, players), captioned(scene)));

    return h('div', { class: 'shows', role: 'img', 'aria-label': described }, h('div', {
        class: isBeside ? 'scenes beside' : 'scenes',
        style: style({ share: isBeside ? BESIDE : 1 / abreast, between: `${between}px`, each: `min(${scenes.map(roomOf).map(({ taken, across }) => `calc((var(--wide) - ${taken}px) / ${across})`)})`, widest: `min(var(--each) * ${WIDE}, 320px)` }),
    }, all));
}

/** How many scenes stand in a row, in rows as even as can be, for each word to stay whole and each piece to be large enough to tell. */
function abreastOf(scenes, between) {
    const most = scenes.some(({ table }) => isWide(table)) ? MOST_WIDE_ABREAST : scenes.some(({ table }) => table.piles.some(isOnBoard)) ? MOST_BOARDS_ABREAST : MOST_ABREAST;
    const word = LETTER * longestWord(scenes.map(({ caption = '' }) => caption));
    const smallest = Math.min(...scenes.map(({ table }) => smallestOf(table)));
    const isRoomy = (wide) => wide >= word && scenes.map(roomOf).every(({ taken, across }) => (wide - taken) / across * smallest >= LEAST);

    return [4, 3, 2, 1].slice(-most).map((many) => Math.ceil(scenes.length / Math.ceil(scenes.length / many))).find((many) => many === 1 || isRoomy((NARROWEST + between) / many - between));
}

/** How many letters the longest word among these has. */
export const longestWord = (texts) => Math.max(0, ...texts.flatMap((text) => text.split(' ')).map((word) => word.length));

const arrow = (looks = '') => h('span', { class: `then ${looks}` }, '→');

const captioned = ({ caption = '', isAllowed }) => (caption || isAllowed !== undefined) && h('span', { class: `caption ${isAllowed === undefined ? '' : isAllowed ? 'allowed' : 'not-allowed'}` }, caption);

const isOnBoard = ({ place }) => place?.type === 'cell';

const isToy = (pile) => (!lookOf(pile).draw || (lookOf(pile).isToy && !isOnBoard(pile))) && pile.layout !== 'ASIDE';

/** Whether a table has a toy, or a board that is a picture more than so many squares. */
const isWide = ({ board, closely, piles }) => Boolean(board || closely || piles.some(isToy));

const stepOf = ({ layout }) => ({ FAN: FANNED, STACK: 0 }[layout] ?? APART);

/** The piles on the board of a table, those that are toys, and those beside them. */
const partsOf = ({ piles }) => [piles.filter(isOnBoard), piles.filter(isToy), piles.filter((pile) => !isOnBoard(pile) && !isToy(pile) && pile.layout !== 'ASIDE')];

function columnsOf({ board, piles }) {
    const places = piles.filter(isOnBoard).map(({ place }) => place);
    const columns = PRINTED[board]?.columns ?? Math.max(0, ...places.map(({ column, columns = 1 }) => column + columns));

    return places.some(({ shade }) => shade === 'SHEET') ? slanted(columns, 1).size.columns : columns;
}

/** How many pieces wide a table is, a square of its board as wide as one. */
function acrossOf(table) {
    const loose = partsOf(table).at(-1);

    return (isWide(table) ? WIDE : columnsOf(table)) + loose.reduce((all, pile) => all + 1 + Math.max(pile.pieces.length - 1, 0) * stepOf(pile), 0);
}

/** How wide the smallest piece of a table is likewise: more than one only on a board of squares finer than its pieces, as Catan's. */
function smallestOf(table) {
    const [cells, , loose] = partsOf(table);

    return isWide(table) || loose.length || !cells.length ? 1 : Math.min(...cells.map(({ place: { columns = 1 } }) => columns));
}

/** How many pieces wide a scene is, and how much of its width is taken by what is between them. */
function roomOf({ table, next }) {
    const shown = [table, next].filter(Boolean);
    const taken = shown.reduce((all, one) => {
        const [cells, toys, loose] = partsOf(one);

        return all + (cells.length ? FRAME : 0) + (Math.min(cells.length, 1) + Math.min(toys.length, 1) + loose.length - 1) * GAP;
    }, (shown.length - 1) * (ARROW + 2 * GAP));

    return { taken, across: shown.reduce((all, one) => all + acrossOf(one), 0) };
}

/** What a scene shows, and after an arrow what comes of it, with a mark where a piece goes and on what it takes. */
const drawn = ({ table, next, goes = [], takes = [], drawings }, players) => h('div', { class: 'drawn' }, laid(table, players, goes, takes, drawings), next && [arrow(), ...laid(next, players)]);

function laid({ deck = '', ...table }, players, goes = [], takes = [], drawings = undefined) {
    // Not of the deck at the table under this
    const piles = table.piles.map((pile) => ({ ...pile, deck: pile.deck ?? deck }));
    const [cells, toys, loose] = partsOf({ piles });

    return [
        // A page draws only one toy of a kind, so each has a window to itself
        ...(toys.length ? [stillToy({ view: { ...table, deck, piles: toys }, players: seated(players, toys), drawings })] : []),
        ...(cells.length ? [unfound(boardOf({ ...table, piles: cells }, players, goes, takes))] : []),
        ...loose.map((pile) => unfound(h('span', { class: 'pieces', style: style({ step: stepOf(pile) }) }, pile.pieces.length ? pile.pieces.map((_, position) => h('span', { class: 'slot' }, drawPiece(pile, position, pile.glow?.[position]?.toLowerCase()), marks(pile, position))) : h('div', { class: 'card empty' })))),
    ];
}

/** `drawn` without what a table's pieces are found by, or those of the table under this would seem to come from it. What one with a screen of its own shows on it stays. */
function unfound(drawn) {
    for (const { dataset } of [drawn, ...drawn.querySelectorAll('*')]) {
        for (const name of Object.keys(dataset)) if (name !== 'prop') delete dataset[name];
    }

    return drawn;
}

/** These `players`, and someone in every other seat with a pile, since a scene may be of more than are here: at least two, as there is always someone across a table. */
const seated = (players, piles) => Array.from({ length: Math.max(players.length, 2, ...piles.map(({ id }) => (id.seat ?? 0) + 1)) }, (_, seat) => players[seat] ?? '');

function boardOf(view, players, goes, takes) {
    const table = stillOf({ view, players: seated(players, view.piles) });
    const board = table.querySelector('.part') ?? table.querySelector('.board');

    if (isWide(view)) board.style.setProperty('--square', `calc(var(--widest) / ${view.closely?.columns ?? columnsOf(view)})`);
    board.querySelector('.nearness')?.remove();
    for (const [ids, mark] of [[goes, 'goes'], [takes, 'takes']]) {
        for (const id of ids) board.querySelector(`[data-at="${keyOf(id)}"]`)?.classList.add(mark);
    }

    return board;
}
