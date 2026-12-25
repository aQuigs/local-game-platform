// The set of a game show, as the app's PanelFace has it
import { h } from './dom.js';
import { keyOf } from './offer.js';
import { timed } from './tray.js';

// The share of each that is for its words: of its width, of its height, and of that above them. What leads up to them is over them, or
// with a `lead`, as large as they are and either beside them, in the `middle` with them or apart from them. How they are drawn is in style.css
const MAKES = {
    PLAIN: { across: .96, high: .96 },
    CASE: { across: .7, high: .6, above: .26 },
    OPEN_CASE: { across: .84, high: .46, above: .12 },
    SUM: { across: .94, high: .9, lead: 'apart' },
    CLOCK: { across: .7, high: .5 },
    SPARE_TILE: { across: .88, high: .8 },
    LETTER_TILE: { across: .88, high: .8 },
    LIT_TILE: { across: .88, high: .8 },
    CAPTION: { across: .9, high: .86 },
    SCREEN: { across: .96, high: .86 },
    PRICE: { across: .84, high: .62 },
    LIGHT: { across: 1, high: 1 },
    QUESTION: { across: .86, high: .8 },
    ANSWER: { across: .82, high: .78, lead: 'beside' },
    FINAL_ANSWER: { across: .82, high: .78, lead: 'beside' },
    RIGHT_ANSWER: { across: .82, high: .78, lead: 'beside' },
    WINNINGS: { across: .6, high: .62 },
    RUNG: { across: .88, high: .96, lead: 'apart' },
    SAFE_RUNG: { across: .88, high: .96, lead: 'apart' },
    LIT_RUNG: { across: .88, high: .96, lead: 'apart' },
    BAR: { across: 1, high: 1 },
    HELP: { across: .8, high: .6 },
    AUDIENCE: { across: .8, high: .6 },
    PHONE: { across: .8, high: .6 },
    CROSS: { across: 1, high: 1 },
    SLOT: { across: .3, high: .56 },
    OPEN_SLOT: { across: .94, high: .96, lead: 'beside' },
    COUNT: { across: .8, high: .64 },
    FRAME: { across: 1, high: 1 },
    STRIKE: { across: 1, high: 1 },
    BALL: { across: .6, high: .3 },
    YELLOW_BALL: { across: .66, high: .3, above: .245 },
    RED_BALL: { across: .63, high: .17, above: .31 },
    PLATE: { across: .78, high: .8 },
    DISH: { across: .9, high: .9 },
    STAGE: { across: .88, high: .6 },
    DOORS: { across: .9, high: .6 },
    RED_LECTERN: { across: .8, high: .72 },
    GREEN_LECTERN: { across: .8, high: .72 },
    GOLD_LECTERN: { across: .8, high: .72 },
    BLUE_LECTERN: { across: .8, high: .72 },
    TAG: { across: .74, high: .8 },
    SHELF: { across: .9, high: .46, above: .04 },
    CHIP: { across: 1, high: 1 },
    DARK_SCREEN: { across: .94, high: .9 },
    GREEN_SCREEN: { across: .94, high: .9 },
    RED_SCREEN: { across: .94, high: .9 },
    YELLOW_SCREEN: { across: .94, high: .9 },
    PRINT: { across: 1, high: 1 },
    DARK_PRINT: { across: 1, high: 1 },
    TRAPDOOR: { across: .7, high: .8 },
    GOLD_TAPE: { across: .76, high: .9 },
    BLUE_TAPE: { across: .76, high: .9 },
    STOPWATCH: { across: .86, high: .86 },
    TORN_PAPER: { across: .9, high: .8, lead: 'middle' },
    PICKED_PAPER: { across: .9, high: .8, lead: 'middle' },
    LIT_PAPER: { across: .9, high: .8, lead: 'middle' },
    JOURNAL: { across: .7, high: .5 },
    PAGE: { across: .86, high: .9 },
    WINDOW: { across: .94, high: 1 },
    TIMER: { across: 1, high: 1 },
    DIAL: { across: 1, high: 1 },
    ENTRY: { across: .92, high: .96, lead: 'beside' },
    ODDS: { across: .94, high: .86 },
};

/** Those that show how much of the table's time is left. */
export const TIMED = ['CLOCK', 'LIGHT', 'DIAL'];

// How many there are on a dial, which stands at as many as its words say while no timer runs
const DIAL_SECONDS = 60;

const LEAD = .3;
const LINE = 1.1;
const SPACE = .3;

// The letters of that print that are wider or narrower than most, by how wide they are at most, for its height
const WIDTHS = new Map(Object.entries({ W: 1.05, 'MQGHNOm%…—–': .9, 'ACDKUVXw4&@': .77, cksvxyz1: .55, "IJfijlrt.,:;'’!|()-": .4 }).flatMap(([letters, wide]) => [...letters].map((letter) => [letter, wide])));
const WIDE = .66;

// Of one that is as wide as it is tall, as emoji and those of Chinese are, which come from here on
const SQUARE = 1.25;
const SQUARES = '\u2e80';

const widthOf = (letter) => WIDTHS.get(letter) ?? (letter < SQUARES ? WIDE : SQUARE);
const lengthOf = (word) => [...word].reduce((sum, letter) => sum + widthOf(letter), 0);

function linesOf(words, wide) {
    const lengths = words.split(' ').map(lengthOf);
    if (Math.max(...lengths) > wide) return Infinity;

    let lines = 1;
    let used = -SPACE;
    for (const length of lengths) {
        const isNew = used + SPACE + length > wide;

        if (isNew) lines++;
        used = isNew ? length : used + SPACE + length;
    }

    return lines;
}

/** The size of the largest print in which `words` fit in a box so `wide` and `high`, in lines that end between them and leave room for what is `beside` them. */
function sizeOf(words, wide, high, beside = '') {
    const taken = beside && lengthOf(beside) + SPACE;
    let size = high / LINE;
    while (linesOf(words, wide / size - taken) * LINE * size > high && size >= high / 40) size *= .94;

    return size;
}

export const spokenPanel = ({ lead = '', words = '' }) => `${lead} ${words}`.trim();

/** A panel, which takes up all of its cell, and is clicked for with that. The table's timer comes with those that are `TIMED`. */
export function drawPanel(pile, position, looks = '') {
    const { make, lead = '', words = '', timer } = pile.pieces[position];
    const { across, high, above = (1 - high) / 2, lead: where = '' } = MAKES[make];
    const [wide, tall] = [pile.place.columns * across, pile.place.rows * high];
    const share = !lead ? 0 : words ? LEAD : 1;
    // Panels of a kind lie side by side, where one line must not dwarf another panel's two
    const whole = where && Math.min(sizeOf(words, wide, tall, lead), where === 'apart' ? tall : tall / 2);
    // In a picture of a table, where no time runs, a light is on
    const stopped = !timer && { DIAL: { style: `--left: ${1 - words / DIAL_SECONDS}` }, LIGHT: { style: '--left: 1' } }[make];
    const clock = stopped || (TIMED.includes(make) ? timed(timer) : { style: '' });
    const print = (text, part) => text && h('span', { style: `font-size: calc(var(--space) * ${whole || sizeOf(text, wide, tall * part)})` }, text);

    return h('div', { class: `card filling panel ${make} ${where} ${timer ? 'timed' : ''} ${looks}`, 'data-panel': keyOf(pile.id), 'data-says': [make, lead, words].join(' '), ...clock, style: `--across: ${across}; --high: ${high}; --above: ${above}; --space-high: ${pile.place.rows}; ${clock.style}` },
        h('div', {}, print(lead, share), print(words, 1 - share)),
    );
}
