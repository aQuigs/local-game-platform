import { h } from './dom.js';
import { follow } from './drag.js';
import { monkeysHeard } from './heard.js';
import { clamp, live, mix } from './live.js';
import { BACK, BARREL, FINE, HIGH, MIDDLE, PARTS, PER_MM, STANDS, TICK, TIPPED, WIDE, barrel, held, isOfChain, reached, room, sight as sightOf } from './swing.js';
import { ZOOM } from './zoom.js';

// All as in the app's MonkeysBoard.kt, which says why, in millimeters to the right and up from the near left corner of the felt

// monkey.webp and barrel.webp: how large each is, how many of its pixels to a millimeter, and the point of it that its place is told by
const MONKEY = { name: 'monkey', size: [400, 215], perMm: PER_MM, middle: MIDDLE };
const KEG = { name: 'barrel', size: [390, 599], perMm: 599 / BARREL, middle: [195, 299.5] };

const [RING, LINE] = [8.5, 1];
const [SHADE, CAST] = [.35, [1, -2]];
const [CAST_FLAT, CAST_SHADE, FADES, FAINTEST] = [.25, .32, 1 / 570, .06];
const [FOOT_SHADE, FOOT] = [.3, [84, 18]];

// How many pixels of the canvas to a millimeter where it shows all the width of the felt, how soft the edge of a shadow is, in those, and how far off
// the canvas a picture is drawn for only its shadow to fall on it
const PIXELS = 3;
const SOFT = 4;
const OFF = 10000;

const PART_MILLIS = 1000 * TICK / PARTS;

const add = ([x, y], [aside, up]) => [x + aside, y + up];

const { glide, put, gliding } = live('.monkeys canvas', paint, (from, to, by) => ({
    // One poured out is there at once
    monkeys: from.monkeys.length !== to.monkeys.length ? to.monkeys : to.monkeys.map((now, at) => {
        const was = from.monkeys[at];
        const [x, y, turn, flat] = mix([...was.at, was.turn, was.flat], [...now.at, now.turn, now.flat], by);

        return { ...now, at: [x, y], turn, flat };
    }),
    arm: to.arm,
    hand: to.hand && (from.hand ? mix(from.hand, to.hand, by) : to.hand),
    tip: from.tip + (to.tip - from.tip) * by,
}));

// How many times as much as at its nearest is in sight, on its way there in and out, nearly as the app's InAndOut
const sight = gliding((from, to, by) => from + (to - from) * by * by * (3 - 2 * by), ZOOM);

// The most that have hung since the chain was picked up, how far up from the front edge of the felt is in sight at its nearest, where the pointer that
// holds is on the canvas, and which one it is
let longest = 0;
let high = HIGH;
let finger;
let pressed;

// The piece as the host shows it. While its seat is offered to hold it, how to say and hear what becomes of it, the toy as this page moves it
// by itself, what makes it tick, and up to when it has
let shows;
let offer;
let holding;
let ticking;
let upTo;

/** Where a pointer so far across and down the canvas holds, with so many times as much in sight as at its nearest: what is under it, or the nearest place in sight that a hand may be. */
const heldAt = ([across, down], times) => [clamp(WIDE / 2 + (across - .5) * times * WIDE, 0, WIDE), clamp((1 - down) * times * high, 0, times * high)];

/** Draws a picture with its middle at a place of the canvas, turned so many degrees counterclockwise and then so much flatter. */
function place(pen, { name, size, perMm, middle: [x, y] }, at, unit, turn, flat = 1) {
    pen.save();
    pen.translate(...at);
    pen.scale(unit / perMm, unit * flat / perMm);
    pen.rotate(-turn * Math.PI / 180);
    put(pen, name, [-x, -y, ...size]);
    pen.restore();
}

/** Only the shadow of what `draw` draws, so dark. */
function shadow(pen, shade, draw) {
    pen.save();
    pen.shadowColor = `rgba(0, 0, 0, ${shade})`;
    pen.shadowBlur = SOFT;
    pen.shadowOffsetX = OFF;
    pen.translate(-OFF, 0);
    draw();
    pen.restore();
}

function paint(pen, toy) {
    const { canvas } = pen;
    // As tall to its width as it is laid out, which is as tall as there is room
    const tall = Math.round(canvas.width * canvas.clientHeight / canvas.clientWidth) || canvas.height;
    if (canvas.height !== tall) canvas.height = tall;

    const { width, height } = canvas;
    high = WIDE * height / width;
    sight.glide(Math.max(1, room(longest) / high));
    const unit = width / (sight.now() * WIDE);
    const seen = ([x, y]) => [width / 2 + (x - WIDE / 2) * unit, height - y * unit];
    const [down, up] = [false, true].map((isUp) => toy.monkeys.filter((monkey) => monkey.isUp === isUp));
    const keg = () => place(pen, KEG, seen(barrel(toy.tip)), unit, toy.tip / FINE);

    pen.setTransform(1, 0, 0, 1, 0, 0);
    pen.clearRect(0, 0, width, height);

    shadow(pen, FOOT_SHADE * (1 - toy.tip / TIPPED), () => {
        pen.beginPath();
        pen.ellipse(...seen(add(STANDS, [0, -BARREL / 2])), FOOT[0] * unit / 2, FOOT[1] * unit / 2, 0, 0, 2 * Math.PI);
        pen.fill();
    });
    for (const monkey of down) shadow(pen, SHADE, () => place(pen, MONKEY, seen(add(monkey.at, CAST)), unit, monkey.turn, monkey.flat));
    for (const { at: [x, y], turn } of up) {
        const under = Math.min(y, BACK);

        shadow(pen, Math.max(FAINTEST, CAST_SHADE - (y - under) * FADES), () => place(pen, MONKEY, seen([x, under]), unit, turn, CAST_FLAT));
    }

    // The barrel behind the monkeys while it stands and over them as it pours, those on the felt from the back to the front, what falls, and the chain
    // from its end up, each in the hook that has it
    if (!toy.tip) keg();
    for (const { at, turn, flat } of [...down.sort((one, other) => other.at[1] - one.at[1]), ...up.sort((one, other) => other.link - one.link)]) place(pen, MONKEY, seen(at), unit, turn, flat);
    if (toy.tip) keg();

    if (toy.arm) ring(pen, seen(toy.arm), unit, getComputedStyle(canvas).getPropertyValue('--gold'), 2 * LINE);
    if (toy.hand) ring(pen, seen(toy.hand), unit, 'white', LINE);
}

/** The ring around the hand, or around the arm that lifting the chain hooks. */
function ring(pen, at, unit, color, line) {
    pen.save();
    pen.beginPath();
    pen.arc(...at, RING * unit, 0, 2 * Math.PI);
    pen.fillStyle = pen.strokeStyle = color;
    pen.globalAlpha = .28;
    pen.fill();
    pen.globalAlpha = .85;
    pen.lineWidth = line * unit;
    pen.stroke();
    pen.restore();
}

/** Draws the toy as this page moves it, or else as the host shows it, on its way there from how it was drawn. */
function show() {
    const piece = holding?.toy ?? shows;
    const { monkeys, hand, tip = 0 } = piece;
    const toy = {
        monkeys: monkeys.map((monkey) => ({ ...sightOf(monkey), turn: (monkey.turn ?? 0) / FINE, isUp: isOfChain(monkey) === (monkey.floor == null), link: monkey.link ?? 0 })),
        hand: hand && [hand.x / FINE, hand.y / FINE],
        arm: reached(piece),
        tip,
    };

    longest = hand ? Math.max(longest, monkeys.filter(isOfChain).length) : 0;
    glide(toy, holding && PART_MILLIS);
}

/** The toy a part of a tick on in the hand of this page's player, from the pointer: heard here as it does anything, and said to the host when it is to be. */
function tick() {
    // Not once its player has left the table
    if (!offer || !document.querySelector('.monkeys')) {
        clearInterval(ticking);
        ticking = holding = undefined;
        return;
    }

    holding = held(holding, shows, finger && heldAt(finger, sight.now()));
    for (const [cue] of monkeysHeard(holding.was, holding.toy)) offer.hear(cue);
    if (holding.isTold) offer.play({ ...offer.hold, held: holding.toy });
    show();
}

/** Has the toy go on, by more parts at once where this comes late, so that it goes as fast as on any other screen however busy this one is, as the app's everyTick. */
function ticks() {
    const now = performance.now();
    const due = clamp(Math.floor((now - upTo) / PART_MILLIS), 0, 2 * PARTS);

    upTo = clamp(upTo + due * PART_MILLIS, now - PART_MILLIS, now);
    for (let each = 0; each < due; each++) tick();
}

/**
 * The toy as its pile has it, with more in sight once a longer chain needs it, until that is put down, as the app's MonkeysBoard has it. While
 * `hold` is offered, this page moves it by itself, and a pointer that comes down on it holds wherever it is until it lifts, which lets go.
 */
export function monkeysBoard({ label, pieces: [piece] }, hold, play, hear) {
    shows = piece;
    offer = hold && { hold, play, hear };
    // A press holds through a while with nothing offered, as in a pause, but not past its chain being put down
    if (!hold && !piece.hand) pressed = finger = undefined;
    if (!hold) holding = undefined;
    if (hold && !ticking) {
        upTo = performance.now();
        ticking = setInterval(ticks, PART_MILLIS);
    }
    show();

    return h('div', { class: 'monkeys live', role: 'img', 'aria-label': label }, h('canvas', { width: WIDE * PIXELS, height: Math.round(high * PIXELS) }));
}

addEventListener('pointerdown', (down) => {
    const canvas = down.target.closest?.('.monkeys canvas');
    if (!canvas || !offer || down.button) return;

    down.preventDefault();
    pressed = down.pointerId;
    const { left, top, width, height } = canvas.getBoundingClientRect();

    // Until it lifts, or the browser takes it away, as when the page goes out of sight
    function point({ type, clientX, clientY }) {
        if (pressed !== down.pointerId) return;

        finger = type === 'pointerup' || type === 'pointercancel' ? undefined : [(clientX - left) / width, (clientY - top) / height];
        if (!finger) pressed = undefined;
    }

    point(down);
    follow(down, point, point);
});
