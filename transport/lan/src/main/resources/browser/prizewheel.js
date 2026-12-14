// A wheel of prizes, as the app's PrizeWheelFace has it
import { h } from './dom.js';
import { PINS } from './heard.js';

const COLORS = { RED: '#d3202f', ORANGE: '#f4571f', YELLOW: '#fbe61b', GREEN: '#43ad6b', BLUE: '#5fb0e2', PURPLE: '#9a6cc4', PINK: '#f093a6', BLACK: '#131313', WHITE: '#f7f7f5', SILVER: '#d2d1d4', GOLD: '#f3c62c' };

// Parts of it in thousandths of its radius: where wedges end and the hub begins, and what is on them starts and stops
const RADIUS = 1000;
const EDGE = 945;
const HUB = 400;
const TOP = 915;
const FOOT = 435;

// Each line but the last, across, and the letters of that at most
const LINE = 52;
const TALLEST = 150;

// There is no room for more
const LINES = 4;

// How high a capital is, for the size of its print
const CAPITAL = .7;

// How much thicker its strokes are than they are cut, for that height
const BOLDER = .04;

/** What is on a wedge, from its edge in: its last word down it, a letter at a time, and any others across it in smaller print. */
function lettering(words) {
    const before = words.split(' ');
    const letters = [...before.splice(Math.min(before.length, LINES) - 1).join(' ')];
    const isSum = letters[0] === '$';
    const shares = letters.map((letter, index) => (letter === '$' ? .66 : isSum ? 1 : .88 ** index));
    const top = TOP - LINE * before.length;
    const each = (top - FOOT) / shares.reduce((sum, share) => sum + share, 0);
    let at = top;

    return [
        ...before.map((text, index) => ({ text, at: TOP - LINE * (index + .5), high: LINE * .75, wide: 1 })),
        ...letters.map((text, index) => {
            const high = shares[index] * each;
            at -= high;

            return { text, at: at + high / 2, high: Math.min(high * .82, TALLEST), wide: isSum ? .88 : 1.4 };
        }),
    ];
}

const point = (radius, degrees) => [radius * Math.sin(degrees * Math.PI / 180), -radius * Math.cos(degrees * Math.PI / 180)].map((each) => each.toFixed(1)).join(' ');

/** A wheel as large as has its middle at the foot of its cell, under what points at the wedge it stopped at. */
export function drawPrizeWheel(pile, position, looks, die) {
    const { wedges, stop = 0, isOnEdge } = pile.pieces[position];
    if (isOnEdge) return drawOnEdge(pile.pieces[position], pile.place.rows, looks, die);

    const apart = 360 / wedges.length;

    const wedge = ({ words, color }, index) => {
        const print = (shade, off) => h('g', { class: shade, transform: `translate(${off} ${off})` }, lettering(words).map(({ text, at, high, wide }) =>
            h('text', { transform: `translate(0 ${-at}) scale(${wide} 1)`, y: high / 2, 'font-size': high / CAPITAL, 'stroke-width': high * BOLDER }, text)));

        return h('g', { class: color, transform: `rotate(${index * apart})` },
            h('path', { fill: COLORS[color], d: `M${point(HUB, -apart / 2)}L${point(EDGE, -apart / 2)}A${EDGE} ${EDGE} 0 0 1 ${point(EDGE, apart / 2)}L${point(HUB, apart / 2)}Z` }),
            print('shadow', 7),
            print('', 0));
    };

    return h('div', { class: `card filling prize-wheel ${looks}`, role: 'img' },
        h('svg', { viewBox: [-RADIUS, -RADIUS, 2 * RADIUS, 2 * RADIUS].join(' '), 'data-die': die, 'data-prop': JSON.stringify(pile.pieces[position]) },
            h('circle', { class: 'rim', r: RADIUS }),
            h('g', { transform: `rotate(${-stop * apart})` },
                wedges.map(wedge),
                Array.from({ length: wedges.length * PINS }, (_, pin) => h('circle', { class: 'pin', r: 9, transform: `rotate(${(pin / PINS - .5) * apart}) translate(0 ${-(RADIUS + EDGE) / 2})` }))),
            h('circle', { class: 'hub', r: HUB })),
        h('svg', { class: 'pointer', viewBox: '-50 0 100 200' }, h('path', { d: 'M0 200C-8 130 -44 100 -44 50A44 44 0 0 1 44 50C44 100 8 130 0 200Z' }), h('circle', { r: 9, cy: 48 })));
}

/** Likewise one seen from its edge, in a cell of so many `rows`, as the app's WheelOnEdge has it: a drum, whose far side is turned away. */
function drawOnEdge(wheel, rows, looks, die) {
    const { wedges, stop = 0 } = wheel;
    const apart = 360 / wedges.length;

    return h('div', { class: `card filling wheel-on-edge ${looks}`, role: 'img', style: `--rows: ${rows}; --half: ${apart / 2}deg` },
        h('div', { class: 'drum', 'data-die': die, 'data-prop': JSON.stringify(wheel) },
            wedges.map(({ words, color }, index) => h('b', { class: color, style: `--at: ${(stop - index) * apart}deg` }, words))));
}
