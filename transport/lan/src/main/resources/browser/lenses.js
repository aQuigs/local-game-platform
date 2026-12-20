import { h } from './dom.js';
import { live } from './live.js';

// All as in the app's LensesBoard.kt, which says why, in widths of simon.webp from its middle, to the right and down

const [INNER, OUTER] = [.187, .5];
const [START, START_AT, NEAR_START] = [4, [0, .079], .06];
const HELD = 90;

// How many pixels the canvas is across, as simon.webp, which is its background
const SIDE = 1200;

const { put, redraw } = live('.lenses canvas', draw);

// The lenses as last shown, the presses offered here and what plays them, what is lit from and until when, in the order lit, and what is pressed here,
// which of them is heard and since the buzz, and when a lens next lights or goes dark
let said;
let offered;
let here;
let lights = [];
const held = new Set();
let order = 0;
let buzzed = 0;
let heard;
let stop = () => {};
let edge;

/** Which button a pointer at `[x, y]` from the middle presses, if any: a lens by the quarter it is in, numbered as the app's `Lenses.DYES`. */
function buttonAt([x, y]) {
    if (Math.hypot(x - START_AT[0], y - START_AT[1]) <= NEAR_START) return START;
    const far = Math.hypot(x, y);

    return far >= INNER && far <= OUTER ? (x > 0 ? 1 : 0) + (y > 0 ? 2 : 0) : undefined;
}

/**
 * What lenses light once they are shown in place of `then`, one after another, each from and until so many milliseconds, as the app's `Lenses.lit`:
 * their signals where anything but their presses is new, and their presses made since, but those of `seat`, which lit as they were made.
 */
function lit(then, lenses, seat) {
    if (!then) return [];
    const rest = ({ signals = [], on = 0, off = 0, isBuzzing = false }) => JSON.stringify([signals, on, off, isBuzzing]);
    const { signals = [], on = 0, off = 0, presses = [], pressed = 0 } = lenses;
    const signaled = rest(lenses) === rest(then) ? [] : signals.map((lens) => ({ lens }));
    const fresh = presses.slice(presses.length - Math.min(Math.max(pressed - (then.pressed ?? 0), 0), presses.length));

    return [...signaled, ...fresh].flatMap(({ lens, seat: by }, at) => (by !== undefined && by === seat ? [] : [{ lens, from: at * (on + off), until: at * (on + off) + on }]));
}

/** Lights `spans` from `now` after those lit, one at a time, and a buzz that `starts` at once, as the app's `light`. */
function light(spans, now, off, starts, isHeard) {
    if (!spans.length && !starts) return;
    const last = lights.at(-1);
    const cut = starts ? now : last && (last.until > now ? Math.max(now, last.from + HELD) : last.until);

    if (cut !== undefined) {
        lights = lights.filter((one) => one.from <= cut);
        for (const one of lights) one.until = Math.min(one.until, cut);
    }
    if (!spans.length) return;
    const start = Math.max(now + spans[0].from, starts || cut === undefined ? now : cut + off);
    lights.push(...spans.map(({ lens, from, until }) => ({ lens, from: start + from - spans[0].from, until: start + until - spans[0].from, isHeard, order: 0 })));
}

/** Has the tone heard of the lens lit last, if any is lit since the buzz, as the app's `speak`. */
function speak(now) {
    const last = [...lights.filter((one) => one.isHeard && one.order && now < one.until), ...held].filter((one) => one.order > buzzed).sort((a, b) => b.order - a.order)[0];
    if (last === heard) return;

    stop();
    heard = last;
    stop = last ? here.tone(last.lens) : () => {};
}

/** Brings what is lit, and what is heard of it, up to now, and again when a lens next lights or goes dark, though the page is out of sight. */
function step() {
    const now = performance.now();
    // The last stays, for the next to keep a gap after it
    lights = lights.filter((one) => one.until > now || one === lights.at(-1));
    for (const one of lights) if (!one.order && one.from <= now) one.order = ++order;
    speak(now);
    clearTimeout(edge);
    const next = Math.min(...lights.filter(({ until }) => until > now).map(({ from, until }) => (from > now ? from : until)));
    if (next < Infinity) edge = setTimeout(onEdge, next - now);
    redraw();
}

// Nothing is lit or heard once the lenses are gone, as the app's are let go of
function onEdge() {
    if (!document.querySelector('.lenses')) lights = [];
    step();
}

/** Each lens of simonlit.webp lights its quarter of simon.webp. */
function draw(pen) {
    const now = performance.now();
    const shining = new Set([...lights.filter(({ from, until }) => from <= now && now < until), ...held].map(({ lens }) => lens));

    pen.clearRect(0, 0, SIDE, SIDE);
    for (const lens of shining) put(pen, 'simonlit', [(lens % 2) * SIDE / 2, Math.floor(lens / 2) * SIDE / 2, SIDE / 2, SIDE / 2], 4, 1, lens);
}

/** Presses `button` where it is offered, but a lens that is down, and lights its lens and has it heard from now until `pointer` is up, and at least `HELD`. */
function press(button, pointer) {
    // A pointer that comes down again was up, though the page missed it
    letGo(pointer);
    const move = offered.find((one) => (one.button ?? 0) === button);
    if ([...held].some(({ lens, isUp }) => lens === button && !isUp) || !move || !here.play(move) || button === START) return;

    held.add({ lens: button, pointer, since: performance.now(), order: ++order });
    step();
}

function letGo(pointer) {
    const holding = [...held].find((one) => one.pointer === pointer && !one.isUp);
    if (!holding) return;

    holding.isUp = true;
    setTimeout(() => {
        held.delete(holding);
        step();
    }, holding.since + HELD - performance.now());
}

/**
 * Lenses as `seat` sits at them, lit as each view says, but for its own presses, which lit as they were made, as the app's LensesBoard has them:
 * a pointer coming down on a button of `presses` presses it with `act`, and its lens is lit and heard from then until the pointer is up.
 */
export function lenses({ label, pieces: [piece] }, seat, presses, act) {
    // Lenses first seen, as in a game resumed, light nothing, as on the app
    if (!document.querySelector('.lenses')) [said, lights] = [undefined, []];
    // But for an example of a game, which opens on the lens lit last
    const last = lit({}, piece).at(-1)?.lens;
    if (!said && act.isExample && last !== undefined) lights = [{ lens: last, from: 0, until: Infinity }];
    const buzzes = !!(piece.isBuzzing && said && !said.isBuzzing);

    // A buzz takes the speaker from any tone
    if (buzzes) buzzed = ++order;
    // Nor did anyone here press what is pressed in one
    light(lit(said, piece, act.isExample ? undefined : seat), performance.now(), piece.off ?? 0, buzzes, !piece.isBuzzing);
    [said, offered, here] = [piece, presses, act];
    step();

    return h('div', { class: 'lenses live', role: 'img', 'aria-label': label }, h('canvas', { width: SIDE, height: SIDE }));
}

addEventListener('pointerdown', (down) => {
    const canvas = down.target.closest?.('.lenses')?.querySelector('canvas');
    if (!canvas || !offered?.length || down.button) return;

    down.preventDefault();
    const { left, top, width } = canvas.getBoundingClientRect();
    const button = buttonAt([(down.clientX - left) / width - .5, (down.clientY - top) / width - .5]);
    if (button !== undefined) press(button, down.pointerId);
});

for (const up of ['pointerup', 'pointercancel']) addEventListener(up, ({ pointerId }) => letGo(pointerId));
document.addEventListener('visibilitychange', () => document.hidden && [...held].forEach(({ pointer }) => letGo(pointer)));
