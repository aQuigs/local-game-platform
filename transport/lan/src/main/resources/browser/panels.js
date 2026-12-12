// The set of a game show, as the app's PanelFace has it
import { h } from './dom.js';
import { timed } from './tray.js';

// The share of each that is for its words: of its width, of its height, and of that above them. What leads up to them is over them, or if
// those are `apart`, as large and at the other end. How they are drawn is in style.css
const MAKES = {
    PLAIN: { across: .96, high: .96 },
    CASE: { across: .7, high: .6, above: .26 },
    OPEN_CASE: { across: .84, high: .46, above: .12 },
    SUM: { across: .94, high: .9, apart: true },
    CLOCK: { across: .7, high: .5 },
    SPARE_TILE: { across: .88, high: .8 },
    LETTER_TILE: { across: .88, high: .8 },
    LIT_TILE: { across: .88, high: .8 },
    CAPTION: { across: .9, high: .86 },
    SCREEN: { across: .96, high: .86 },
    PRICE: { across: .84, high: .62 },
    LIGHT: { across: 1, high: 1 },
};

/** Those that show how much of the table's time is left. */
export const TIMED = ['CLOCK', 'LIGHT'];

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

function linesOf(words, wide) {
    const lengths = words.split(' ').map((word) => [...word].reduce((sum, letter) => sum + widthOf(letter), 0));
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

/** The size of the largest print in which `words` fit in a box so `wide` and `high`, in lines that end between them. */
function sizeOf(words, wide, high) {
    let size = high / LINE;
    while (linesOf(words, wide / size) * LINE * size > high && size >= high / 40) size *= .94;

    return size;
}

export const spokenPanel = ({ lead = '', words = '' }) => `${lead} ${words}`.trim();

/** A panel, which takes up all of its cell, and is clicked for with that. The table's timer comes with those that are `TIMED`. */
export function drawPanel(pile, position, looks = '') {
    const { make, lead = '', words = '', timer } = pile.pieces[position];
    const { across, high, above = (1 - high) / 2, apart } = MAKES[make];
    const [wide, tall] = [pile.place.columns * across, pile.place.rows * high];
    const share = !lead ? 0 : words ? LEAD : 1;
    const whole = apart && sizeOf(`${lead} ${words}`, wide, tall);
    const clock = TIMED.includes(make) ? timed(timer) : { style: '' };
    const print = (text, part) => text && h('span', { style: `font-size: calc(var(--space) * ${whole || sizeOf(text, wide, tall * part)})` }, text);

    return h('div', { class: `card filling panel ${make} ${apart ? 'apart' : ''} ${timer ? 'timed' : ''} ${looks}`, ...clock, style: `--across: ${across}; --high: ${high}; --above: ${above}; --space-high: ${pile.place.rows}; ${clock.style}` },
        h('div', {}, print(lead, share), print(words, 1 - share)),
    );
}
