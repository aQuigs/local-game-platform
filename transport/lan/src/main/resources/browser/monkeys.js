import { h } from './dom.js';
import { follow } from './drag.js';
import { clamp, live, mix, ongoing } from './live.js';
import { ZOOM } from './zoom.js';

// All as in the app's MonkeysBoard.kt and Monkeys.kt, which say why, in millimeters to the right and up from the near left corner of the felt

const [WIDE, HIGH, BACK, FLAT, FINE] = [200, 280, 72, .72, 10];

// monkey.webp and barrel.webp: how large each is, how many of its pixels to a millimeter, and the point of it that its place is told by
const MONKEY = { name: 'monkey', size: [400, 215], perMm: 5.16, middle: [215, 125] };
const BARREL = { name: 'barrel', size: [390, 599], perMm: 599 / 121, middle: [195, 299.5] };
const REACH = Math.hypot(345 - 88, 108 - 85) / MONKEY.perMm;
const [TIPPED, POURS, STANDS] = [1600, [118, 208], [152, 147]];

const [RING, LINE] = [8.5, 1];
const [SHADE, CAST] = [.35, [1, -2]];
const [CAST_FLAT, CAST_SHADE, FADES, FAINTEST] = [.25, .32, 1 / 570, .06];
const [FOOT_SHADE, FOOT] = [.3, [84, 18]];

// How many pixels of the canvas to a millimeter where it shows all the width of the felt, how soft the edge of a shadow is, in those, and how far off
// the canvas a picture is drawn for only its shadow to fall on it
const PIXELS = 3;
const SOFT = 4;
const OFF = 10000;

const LET_GO = { isHeld: false };

const add = ([x, y], [aside, up]) => [x + aside, y + up];
const room = (hanging) => BACK + (hanging + 1) * REACH;
const isOfChain = ({ pose }) => pose === 'HOOKED' || pose === 'HANGING';

const { glide, put, gliding, redraw } = live('.monkeys canvas', paint, (from, to, by) => ({
    // One poured out is there at once
    monkeys: from.monkeys.length !== to.monkeys.length ? to.monkeys : to.monkeys.map((now, at) => {
        const [x, y, turn] = mix([...from.monkeys[at].at, from.monkeys[at].turn], [...now.at, now.turn], by);

        return { ...now, at: [x, y], turn };
    }),
    hand: to.hand && (from.hand ? mix(from.hand, to.hand, by) : to.hand),
    tip: from.tip + (to.tip - from.tip) * by,
}));

// How many times as much as at its nearest is in sight, on its way there in and out, nearly as the app's InAndOut
const sight = gliding((from, to, by) => from + (to - from) * by * by * (3 - 2 * by), ZOOM);

// The most that have hung since the chain was picked up, how far up from the front edge of the felt is in sight at its nearest, where the pointer that
// holds is on the canvas, which one it is, and what it asks for
let longest = 0;
let high = HIGH;
let finger;
let pressed;
const holding = ongoing();

/** Where a pointer so far across and down the canvas holds, with so many times as much in sight as at its nearest: what is under it, or the nearest place in sight that a hand may be. */
const heldAt = ([across, down], times) => [clamp(WIDE / 2 + (across - .5) * times * WIDE, 0, WIDE), clamp((1 - down) * times * high, 0, times * high)];

/** What the pointer asks for now: to hold where it is, or to let go. */
function asked() {
    if (!finger) return LET_GO;
    const [x, y] = heldAt(finger, sight.now());

    return { x: Math.round(x * FINE), y: Math.round(y * FINE) };
}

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
    const times = sight.now();
    const unit = width / (times * WIDE);
    const seen = ([x, y]) => [width / 2 + (x - WIDE / 2) * unit, height - y * unit];
    // How far the chain is drawn from where its host has it: with its top hook under the pointer that holds it, at once
    const ahead = finger && toy.hand ? heldAt(finger, times).map((held, way) => held - toy.hand[way]) : [0, 0];
    const at = (monkey) => (isOfChain(monkey) ? add(monkey.at, ahead) : monkey.at);
    const [lying, up] = [true, false].map((lies) => toy.monkeys.filter(({ pose }) => (pose === 'LYING') === lies));
    const barrel = () => place(pen, BARREL, seen(mix(STANDS, POURS, toy.tip / TIPPED)), unit, toy.tip / 10);

    // Again as more comes in sight under a pointer that keeps still, so that the top hook stays under it
    holding.want(asked());
    pen.setTransform(1, 0, 0, 1, 0, 0);
    pen.clearRect(0, 0, width, height);

    shadow(pen, FOOT_SHADE * (1 - toy.tip / TIPPED), () => {
        pen.beginPath();
        pen.ellipse(...seen(add(STANDS, [0, -BARREL.size[1] / BARREL.perMm / 2])), FOOT[0] * unit / 2, FOOT[1] * unit / 2, 0, 0, 2 * Math.PI);
        pen.fill();
    });
    for (const monkey of lying) shadow(pen, SHADE, () => place(pen, MONKEY, seen(add(monkey.at, CAST)), unit, monkey.turn, FLAT));
    for (const monkey of up) {
        const [x, y] = at(monkey);
        const under = Math.min(y, BACK);

        shadow(pen, Math.max(FAINTEST, CAST_SHADE - (y - under) * FADES), () => place(pen, MONKEY, seen([x, under]), unit, monkey.turn, CAST_FLAT));
    }

    // The barrel behind the monkeys while it stands and over them as it pours, and those that lie from the back to the front
    if (!toy.tip) barrel();
    for (const monkey of [...lying].sort((one, other) => other.at[1] - one.at[1])) place(pen, MONKEY, seen(monkey.at), unit, monkey.turn, FLAT);
    for (const monkey of up) place(pen, MONKEY, seen(at(monkey)), unit, monkey.turn);
    if (toy.tip) barrel();

    if (toy.hand) {
        pen.beginPath();
        pen.arc(...seen(add(toy.hand, ahead)), RING * unit, 0, 2 * Math.PI);
        pen.fillStyle = 'rgba(255, 255, 255, .28)';
        pen.fill();
        pen.strokeStyle = 'rgba(255, 255, 255, .85)';
        pen.lineWidth = LINE * unit;
        pen.stroke();
    }
}

/**
 * The toy as its pile has it, with more in sight once a longer chain needs it, until that is put down, as the app's MonkeysBoard has it. While
 * `hold` is offered, a pointer that comes down on it holds wherever it is until it lifts, which lets go.
 */
export function monkeysBoard({ label, pieces: [{ monkeys, hand, tip = 0 }] }, hold, play) {
    const toy = { monkeys: monkeys.map(({ x, y, turn = 0, pose = 'LYING' }) => ({ at: [x / FINE, y / FINE], turn: turn / 10, pose })), hand: hand && [hand.x / FINE, hand.y / FINE], tip };

    // A press holds through a while with nothing offered, as in a pause, but not past its chain being put down
    if (!hold && !hand) pressed = finger = undefined;
    // The pointer as it is once it is offered, and not once its player has left the table
    holding.offer(hold && ((made) => document.querySelector('.monkeys') && play({ ...hold, ...made })), asked());
    longest = hand ? Math.max(longest, toy.monkeys.filter(isOfChain).length) : 0;
    glide(toy);

    return h('div', { class: 'monkeys live', role: 'img', 'aria-label': label }, h('canvas', { width: WIDE * PIXELS, height: Math.round(high * PIXELS) }));
}

addEventListener('pointerdown', (down) => {
    const canvas = down.target.closest?.('.monkeys canvas');
    if (!canvas || !holding.wanted || down.button) return;

    down.preventDefault();
    pressed = down.pointerId;
    const { left, top, width, height } = canvas.getBoundingClientRect();

    // Until it lifts, or the browser takes it away, as when the page goes out of sight
    function point({ type, clientX, clientY }) {
        if (pressed !== down.pointerId) return;

        finger = type === 'pointerup' || type === 'pointercancel' ? undefined : [(clientX - left) / width, (clientY - top) / height];
        if (!finger) pressed = undefined;
        holding.want(asked());
        redraw();
    }

    point(down);
    follow(down, point, point);
});
