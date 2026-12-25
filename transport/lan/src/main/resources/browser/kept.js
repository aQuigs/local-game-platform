import { follow } from './drag.js';
import { keyOf } from './offer.js';
import { Kept } from './spots.js';

// The fingers that this seat keeps on piles of its board, as the app's KeptOn has them: a change to one is a change to both

// How far, in pixels, one may roll off what it is kept on, and another may move that clicks meanwhile
const [SLACK, SLOP] = [24, 10];

/** By the pile it is on, each finger, the touches it can make, if any, and how. */
const fingers = new Map();

function settle(each) {
    clearTimeout(each.waiting);

    const now = performance.now();
    const offered = each.touches.map((touch) => [touch, each.act.liveFrom(touch)]);
    const move = each.finger.move(!each.touches.some(({ isDown = true }) => isDown), offered.filter(([, from]) => from <= now).map(([touch]) => touch), now, !offered.length);
    if (move) each.act.play(move);

    const next = Math.min(...offered.map(([, from]) => from).filter((from) => from > now), each.finger.due ?? Infinity);
    if (next < Infinity) each.waiting = setTimeout(settle, next - now, each);
}

/** Keeps this seat's fingers where they are on the `board`, its piles, as what it can do changes to `touches`. One that never left its place is still there after a line was down or a game paused. */
export function keep(board, touches, act) {
    const keys = new Set(board.map(({ id }) => keyOf(id)));

    for (const [key, { waiting }] of fingers) {
        if (keys.has(key)) continue;
        clearTimeout(waiting);
        fingers.delete(key);
    }
    for (const key of keys) {
        const own = touches.filter(({ pile }) => keyOf(pile) === key);
        if (own.length && !fingers.has(key)) fingers.set(key, { finger: new Kept() });
        if (fingers.has(key)) settle(Object.assign(fingers.get(key), { act, touches: own }));
    }
}

const cellOf = (key) => document.querySelector(`.cell[data-at="${CSS.escape(key)}"]`);

function isOff(key, { clientX, clientY }) {
    const { left, top, right, bottom } = cellOf(key)?.getBoundingClientRect() ?? {};

    return !(clientX >= left - SLACK && clientX <= right + SLACK && clientY >= top - SLACK && clientY <= bottom + SLACK);
}

addEventListener('pointerdown', (down) => {
    const key = down.target.closest?.('.cell.kept')?.dataset.at;
    const each = fingers.get(key);
    if (!each || down.button) return;

    down.preventDefault();
    const letGo = (id, isTaken) => {
        each.finger.letGo(id, isTaken);
        settle(each);
    };
    // A mouse has but one finger, which stays where it was put until the next click there
    const isMouse = down.pointerType === 'mouse';
    if (isMouse && each.finger.pointer !== undefined) return void letGo();

    each.finger.down(down.pointerId, true);
    settle(each);
    if (!isMouse) follow(down, (move) => isOff(key, move) && letGo(down.pointerId), ({ type }) => letGo(down.pointerId, type === 'pointercancel'));
});

/** The last finger put down while another is kept, a tap of which browsers make no click of, or not all of them. */
let beside;

addEventListener('touchstart', ({ changedTouches: [touch], target }) => {
    beside = [...fingers.values()].some(({ finger }) => finger.pointer !== undefined) && !target.closest?.('.cell.kept') ? touch : undefined;
}, { passive: true });

addEventListener('touchend', (event) => {
    const up = [...event.changedTouches].find(({ identifier }) => identifier === beside?.identifier);
    if (!up) return;

    const { clientX, clientY } = up;
    if (Math.hypot(clientX - beside.clientX, clientY - beside.clientY) > SLOP) return;

    event.preventDefault();
    document.elementFromPoint(clientX, clientY)?.dispatchEvent(new MouseEvent('click', { bubbles: true, cancelable: true, clientX, clientY }));
}, { passive: false });
