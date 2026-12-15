// How a game that is over went, in numbers, as `GameStats.kt` has it in the app.
import { h } from './dom.js';

/** Told apart by anyone, colorblind or not, on any felt that is darkened. */
const COLORS = ['#bc8a28', '#4c8de8', '#e2604f', '#a073e0'];
/** For the players past those there is a color for. */
const DASHES = [undefined, '7 4', '2 4'];

const WIDTH = 460;
const LETTER = 8;
const LONGEST = 14;

const strokeOf = (line) => ({ stroke: COLORS[line % COLORS.length], 'stroke-dasharray': DASHES[Math.floor(line / COLORS.length) % DASHES.length], 'stroke-width': 2, fill: 'none', 'stroke-linejoin': 'round' });

/** Each measure of a number, as a person would write it. */
const WRITTEN = {
    COUNT: (number) => number.toLocaleString('en-US'),
    SECONDS: (number) => `${Math.floor(number / 60)}:${`${number % 60}`.padStart(2, '0')}`,
    MILLIS: (number) => `${(number / 1000).toFixed(2)} s`,
    DOLLARS: (number) => `${number < 0 ? '-' : ''}$${Math.abs(number).toLocaleString('en-US')}`,
};
export const written = (number, measure = 'COUNT') => (WRITTEN[measure] ?? WRITTEN.COUNT)(number);

/** The same, but for so many thousands or millions, which take less room. */
export function marked(number, measure) {
    if (number && number % 1e6 === 0) return `${written(number / 1e6, measure)}M`;
    return number && number % 1000 === 0 && Math.abs(number) >= 10000 ? `${written(number / 1000, measure)}k` : written(number, measure);
}

function lasting(seconds) {
    const minutes = Math.round(seconds / 60);

    if (seconds < 60) return `${seconds} s`;
    return minutes < 60 ? `${minutes} min` : `${Math.floor(minutes / 60)} h ${minutes % 60} min`;
}

/** Round numbers to mark on the way from `low` to `high`. */
function marksOf(low, high) {
    const least = (high - low) / 4;
    const ten = 10 ** Math.floor(Math.log10(least));
    const step = Math.max(1, [1, 2, 5, 10].find((times) => times * ten >= least) * ten);
    const first = Math.ceil(low / step);

    return Array.from({ length: Math.floor(high / step) - first + 1 }, (_, index) => (first + index) * step);
}

/** How far down each name goes to be beside its line's end and over no other, and none of them past the `bottom`. */
function apart(lows, high, bottom) {
    const order = lows.map((_, line) => line).sort((a, b) => lows[a] - lows[b]);
    const placed = [...lows];

    order.slice(1).forEach((line, index) => { placed[line] = Math.max(placed[line], placed[order[index]] + high); });
    placed[order.at(-1)] = Math.min(placed[order.at(-1)], bottom);
    order.slice(0, -1).reverse().forEach((line, index) => { placed[line] = Math.min(placed[line], placed[order[order.length - 1 - index]] - high); });

    return placed;
}

function plot({ label, rounds, courses, measure, isTimed }, players) {
    const names = courses.map(({ side }) => side.map((seat) => players[seat]).join(' & ')).map((name) => (name.length > LONGEST ? `${name.slice(0, LONGEST - 1)}…` : name));
    const all = courses.flatMap(({ points }) => points);
    const low = Math.min(0, ...all);
    const high = Math.max(low + 1, ...all);
    const marks = marksOf(low, high);
    const height = Math.max(210, names.length * 18);
    const left = 12 + LETTER * Math.max(...marks.map((points) => marked(points, measure).length));
    const right = WIDTH - 14 - LETTER * Math.max(...names.map((name) => name.length));
    const [top, bottom] = [10, height - 24];
    const last = courses[0].points.length - 1;

    const x = (step) => left + ((right - left) * step) / last;
    const under = (step) => {
        const round = Math.floor((step * rounds) / last);

        if (isTimed) return written(round, 'SECONDS');
        return step ? `${round}` : 'Deal';
    };
    const y = (points) => bottom - ((bottom - top) * (points - low)) / (high - low);
    const lows = apart(courses.map(({ points }) => y(points.at(-1))), 17, bottom);

    return h('figure', { class: 'plot' }, h('figcaption', {}, label),
        h('svg', { viewBox: `0 0 ${WIDTH} ${height}`, role: 'img', 'aria-label': `${label}: ${names.map((name, line) => `${name} ${courses[line].points.at(-1)}`).join(', ')}` },
            marks.flatMap((points) => [h('path', { class: 'grid', d: `M${left} ${y(points)}H${right}` }), h('text', { x: left - 7, y: y(points) + 4, 'text-anchor': 'end' }, marked(points, measure))]),
            [...new Set([0, Math.floor(last / 2), last])].map((step) => h('text', { x: x(step), y: height - 4, 'text-anchor': 'middle' }, under(step))),
            courses.flatMap(({ points }, line) => [
                h('path', { ...strokeOf(line), d: points.map((each, step) => `${step ? 'L' : 'M'}${x(step)} ${y(each)}`).join('') }),
                h('circle', { cx: right, cy: y(points.at(-1)), r: 4, fill: COLORS[line % COLORS.length] }),
                h('text', { class: 'name', x: right + 10, y: lows[line] + 4 }, names[line]),
            ]),
        ),
    );
}

/** All that the host told of it, for its `players`. */
export function stats({ totals, seconds, lines, chart }, players) {
    const keyOf = (seat) => chart?.courses.findIndex(({ side }) => side.includes(seat)) ?? -1;
    const key = (seat) => keyOf(seat) >= 0 && h('svg', { viewBox: '0 0 20 4', 'aria-hidden': 'true' }, h('path', { ...strokeOf(keyOf(seat)), 'stroke-width': 3, d: 'M0 2H20' }));

    return [
        h('p', { class: 'status' }, [...totals.map(({ count, one, many }) => `${count} ${count === 1 ? one : many}`), lasting(seconds)].join(' · ')),
        chart && plot(chart, players),
        lines.length > 0 && h('div', { class: 'numbers' }, h('table', {},
            h('tr', {}, h('th', {}), players.map((name, seat) => h('th', {}, key(seat), name))),
            lines.map(({ label, numbers, measure }) => h('tr', {}, h('th', {}, label), players.map((_, seat) => h('td', {}, numbers[seat] == null ? '–' : written(numbers[seat], measure))))),
        )),
    ];
}
