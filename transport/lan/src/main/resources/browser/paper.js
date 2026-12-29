import { h } from './dom.js';

// As the app's Paper.kt, which says why: a sheet with a gallows in one corner, what missed beside it and the word under both
const WIDE = 100;
const HIGH = 90;
const GALLOWS = { x: 11, y: 4, size: 52 };
const MISSES = { x: 64, y: 12, width: 30, height: 44, letter: 6 };
const WORD = { x: 14, y: 60, width: 80, letter: 7, line: 14 };
const LONGEST = 13;
const LIST = { x: 12, y: 4, high: 42 };
const BESIDE = .5;
const ABOVE = .45;
const RULE = 7.5;

// How far apart letters are, and lines of them, and how tall they are, in their widths
const PITCH = 1.5;
const LINE = 2.3;
const TALL = 1.4;

const pen = (symbol, x, y, width, box = 10, tall = TALL) => h('use', { class: 'stroke', href: `#${symbol}`, x, y, width, height: width * tall, style: `stroke-width: ${Math.min(.8, width * .14) * box / width}` });

/** What is written as it reads where it is not drawn: a ^ stands for the Batman symbol, as the app's Move.Write has it. */
export const readable = (text) => text.replaceAll('^', '🦇');

/** A sign off the sheet. */
export const penned = (sign) => h('svg', { class: 'penned', viewBox: '0 0 10 14' }, h('use', { href: `#PEN_${sign}` }));

/** Each with its mark, if any, which is a blank that it is put on or a line that is put through it. What is new is last in its group, for it alone to be seen drawn. */
const letters = (text, x, y, size, mark) => [...text].map((each, at) => {
    const put = (symbol) => pen(`PEN_${symbol}`, x + at * size * PITCH, y, size);

    const drawn = [mark && put(mark), each !== '_' && put(each)];

    return each !== ' ' && h('g', {}, mark === 'BLANK' ? drawn : drawn.reverse());
});

/** In letters so `tall`, around a middle at `x` and `y`. */
export function centered(text, x, y, tall) {
    const size = tall / TALL;

    return letters(text, x - ((text.length - 1) * PITCH + 1) * size / 2, y - tall / 2, size);
}

/** The word in two lines if it is long, though never broken in the middle of one, whose end would look like another. */
function broken(text) {
    const spaces = [...text].map((letter, at) => (letter === ' ' ? at : -1)).filter((at) => at > 0);
    const at = spaces.sort((a, b) => Math.abs(a - text.length / 2) - Math.abs(b - text.length / 2))[0];

    return at && text.length > LONGEST ? [text.slice(0, at), text.slice(at + 1)] : [text];
}

function word(text) {
    const lines = broken(text);
    const size = Math.min(WORD.letter, WORD.width / Math.max(...lines.map(({ length }) => length)) / PITCH);

    return lines.flatMap((line, at) => letters(line, WORD.x + (WORD.width - line.length * size * PITCH) / 2, WORD.y + (lines.length > 1 ? at * WORD.line : WORD.line / 2), size, 'BLANK'));
}

/** Side by side while they fit, in letters no wider than `most`, if that leaves room for them all. */
function misses(texts, most = MISSES.letter) {
    let [x, y, line] = [0, 0, 0];

    const crossed = texts.flatMap((text) => {
        const size = Math.min(most, MISSES.width / text.length / PITCH);
        const width = text.length * size * PITCH;
        if (x + width > MISSES.width + .1) [x, y, line] = [0, y + line, 0];

        const left = MISSES.x + x;
        x += width;
        line = Math.max(line, size * LINE);

        return letters(text, left, MISSES.y + y, size, text.length > 1 ? 'STRUCK' : 'CROSSED');
    });

    return y + line > MISSES.height ? misses(texts, most * .9) : crossed;
}

/** In columns, on rules as far apart as leaves room for them all. `touch` says how the word at a position looks and what clicking it does. */
function listed(words, touch) {
    const rows = (rule) => Math.floor((LIST.high - LIST.y) / rule);
    // How far from the left each column starts, and the last ends
    const lefts = (rule) => words.reduce((all, _, at) => {
        const column = words.slice(at, at + rows(rule)).map(({ text }) => text.length);

        return at % rows(rule) ? all : [...all, all.at(-1) + (Math.max(...column) + 1) * rule / LINE * PITCH];
    }, [LIST.x]);

    let rule = RULE;
    while (lefts(rule).at(-1) > WIDE) rule *= .9;

    const size = rule / LINE;
    const starts = lefts(rule);
    const list = words.map(({ text, isCrossed }, at) => {
        const [x, y] = [starts[Math.floor(at / rows(rule))], LIST.y + at % rows(rule) * rule];
        const [looks = '', onclick] = touch(at);

        return h('g', { class: `word ${looks}`, 'data-key': text, onclick, ...(onclick && { role: 'button', 'aria-label': text, 'aria-pressed': `${looks.startsWith('picked')}` }) },
            h('rect', { x: x - BESIDE * size, y: y - ABOVE * size, width: (text.length * PITCH + BESIDE) * size, height: rule, rx: 1 }),
            letters(text, x, y, size, isCrossed && 'STRUCK'));
    });

    return sheet('list', undefined, LIST.high, LIST.y + size * 1.7, rule, words, list);
}

const sheet = (looks, onclick, high, firstRule, rule, written, ...drawn) => h('svg', { class: `paper ${looks} ${onclick ? 'can' : ''}`, onclick, viewBox: `0 0 ${WIDE} ${high}`, role: looks ? 'group' : 'img', 'aria-label': readable(['Paper', ...written.map(({ text, isCrossed }) => (isCrossed ? `no ${text}` : text))].join(', ')) },
    h('path', { class: 'rules', d: Array.from({ length: Math.ceil((high - 2 - firstRule) / rule) }, (_, at) => `M0 ${firstRule + at * rule}H${WIDE}`).join('') }),
    h('path', { class: 'margin', d: `M9 0V${high}` }),
    ...drawn.flat(),
);

/** A sheet of paper with all that is put down on it, which `touch` says what clicking does, or each word of a list. */
export function paper({ pieces }, touch) {
    const gallows = pieces.find(({ type }) => type === 'gallows');
    const written = pieces.filter(({ type }) => type === 'written');
    if (!gallows) return listed(written, touch);

    const [missed, shown] = [true, false].map((crossed) => written.filter(({ isCrossed = false }) => isCrossed === crossed).map(({ text }) => text));

    return sheet('', touch()[1], HIGH, 13, RULE, written,
        h('g', {}, Array.from({ length: gallows.strokes }, (_, at) => pen(`GALLOWS_${at + 1}`, GALLOWS.x, GALLOWS.y, GALLOWS.size, 100, 1))),
        h('g', {}, misses(missed)),
        h('g', {}, shown.flatMap(word)),
    );
}
