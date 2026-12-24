import { h } from './dom.js';
import { follow } from './drag.js';
import { clamp, live } from './live.js';
import { HIGH, Kept, SLACK, spotAt, WIDE } from './spots.js';

// All as in the app's FingerSpotsBoard.kt, in thousandths of the board's width
const [DART, FINGER, TIP, CLOSER] = [[130, 260], [230, 460], 100, 2.6];
const RUNS_ON = 2000;

let board;
let kept;
let keptOn;
let finger;
let waiting;
// For how many milliseconds the spots have been held, as this page has it, when that was drawn last, and when the dart was seen thrown
let held = 0;
let frame;
let thrown;

const told = () => (board.spots.seconds ?? 0) * 1000;

/** Whether the spots go on by themselves, or a dart does. */
const isRunning = () => !board.isHolding && (board.spots.seconds !== undefined && held < told() + RUNS_ON || board.darts?.flies && performance.now() - thrown < board.darts.flies.millis);

/** Where a spot is on this screen, whose own is at the foot. */
function placed(index) {
    const [x, y, radius] = spotAt(board.spots, index, held);

    return board.own === 1 ? [WIDE - x, WIDE - y, radius] : [x, y, radius];
}

function isOn([x, y], slack) {
    const [left, top, radius] = placed(board.own);

    return Math.hypot(x - left, y - top) <= radius + slack;
}

/** Makes what the finger on this seat's spot makes now, and looks again when it may make more. */
function settle() {
    clearTimeout(waiting);
    if (!board || board.own < 0) return;

    if (kept.pointer !== undefined && !isOn(finger, SLACK)) kept.letGo();
    const now = performance.now();
    const touches = board.touches.map((touch) => [touch, board.act.liveFrom(touch)]);
    const move = kept.move(Boolean(board.spots.spots[board.own].isDown), touches.filter(([, from]) => from <= now).map(([touch]) => touch), now, board.isHolding);
    if (move) board.act.play(move);

    const next = Math.min(...touches.map(([, from]) => from).filter((from) => from > now), kept.due ?? Infinity);
    if (next < Infinity) waiting = setTimeout(settle, next - now);
}

function dart(pen, [x, y], turn, larger = 1) {
    const [wide, high] = DART.map((size) => size * larger);

    pen.save();
    pen.translate(x, y);
    pen.rotate(turn);
    put(pen, 'dartandfinger', [-wide / 2, 0, wide, high], 2);
    pen.restore();
}

function circle(pen, [x, y, radius], fill, edge, line = 0) {
    pen.beginPath();
    pen.arc(x, y, radius, 0, 2 * Math.PI);
    if (fill) Object.assign(pen, { fillStyle: fill }).fill();
    if (line) Object.assign(pen, { strokeStyle: edge, lineWidth: line }).stroke();
}

/** A disc of its color, with room around it to roll off, or on something printed only a ring around where the finger goes. */
function spot(pen, { dye, isDown }, [x, y, radius]) {
    if (!dye) {
        if (!isDown) circle(pen, [x, y, radius], undefined, '#fffc', 9);
        return;
    }

    const paint = getComputedStyle(pen.canvas).getPropertyValue(`--${dye.toLowerCase()}`).trim();
    const shade = pen.createRadialGradient(x - radius * .3, y - radius * .3, 0, x - radius * .3, y - radius * .3, radius * 1.5);
    shade.addColorStop(0, '#fff');
    shade.addColorStop(.4, paint);
    circle(pen, [x, y, radius + SLACK], `${paint}4d`);
    circle(pen, [x, y, radius], shade, '#00000059', 6);
}

const { redraw, put } = live('.finger-spots canvas', (pen) => {
    if (!board) return;

    const { spots, darts, own } = board;
    const now = performance.now();
    held = clamp(held + now - (frame ?? now), told(), told() + RUNS_ON);
    frame = isRunning() ? now : undefined;

    const fine = pen.canvas.width / WIDE;
    pen.setTransform(fine, 0, 0, fine, 0, 0);
    pen.clearRect(0, 0, WIDE, HIGH);

    if (darts) put(pen, 'dartboard', [0, 0, WIDE, WIDE]);
    for (const { x, y, turn } of darts?.stuck ?? []) dart(pen, [x, y], turn * Math.PI / 180);
    spots.spots.forEach((each, index) => {
        const [x, y, radius] = placed(index);

        spot(pen, each, [x, y, radius]);
        if (each.isDown || index === own && kept.pointer !== undefined) put(pen, 'dartandfinger', [x - FINGER[0] / 2, y - TIP, ...FINGER], 2, 1, 1);
    });
    if (darts?.flies) {
        const { from, millis } = darts.flies;
        const gone = Math.min((now - thrown) / millis, 1);
        const start = [from, HIGH + DART[1]];
        const way = start.map((each) => WIDE / 2 - each);

        dart(pen, start.map((each, at) => each + way[at] * gone), Math.atan2(way[0], -way[1]), CLOSER + (1 - CLOSER) * gone);
    }

    if (frame === undefined) return;
    settle();
    redraw();
});

/** The spots of a pile to keep a finger on, and the dartboard under them if that is what they are on, for those at the table by name. What moves is moved by this page alone. */
export function fingerSpots({ id, label, pieces }, seat, players, { hold }, touches, act) {
    const spots = pieces.find(({ type }) => type === 'fingerSpots');
    const darts = pieces.find(({ type }) => type === 'dartboard');
    const own = spots.spots.findIndex((each) => each.seat === seat);
    const isHolding = Boolean(hold);

    const flight = JSON.stringify(darts?.flies);
    if (flight !== JSON.stringify(board?.darts?.flies) || board?.isHolding) thrown = performance.now();

    const on = JSON.stringify([id, own]);
    if (keptOn !== on) [keptOn, kept] = [on, new Kept()];
    board = { spots, darts, own, touches, isHolding, act };
    if (spots.seconds === undefined) held = 0;
    clearTimeout(waiting);
    // Once it is drawn
    waiting = setTimeout(settle);
    redraw();

    const near = own === 1 ? 1 : 0;

    return h('div', { class: `finger-spots live ${own < 0 ? '' : 'own'}`, role: 'img', 'aria-label': label },
        // Always there, or the canvas would be made anew under a finger as the count starts
        h('b', { class: 'held' }, `${spots.seconds ?? ''}`),
        !darts && spots.spots.map((each, index) => h('span', { class: index === near ? 'near' : 'far' }, players[each.seat])),
        h('canvas', { width: WIDE, height: HIGH }));
}

addEventListener('pointerdown', (down) => {
    const canvas = down.target.closest?.('.finger-spots.own canvas');
    if (!canvas || down.button) return;

    down.preventDefault();
    const at = ({ clientX, clientY }) => {
        const { left, top, width } = canvas.getBoundingClientRect();

        return [clientX - left, clientY - top].map((each) => each * WIDE / width);
    };

    if (kept.pointer === undefined) finger = at(down);
    kept.down(down.pointerId, isOn(at(down), 0));
    settle();
    redraw();

    follow(down, (move) => {
        if (move.pointerId === kept.pointer) finger = at(move);
        settle();
    }, ({ type }) => {
        kept.letGo(down.pointerId, type === 'pointercancel');
        settle();
        redraw();
    });
});
