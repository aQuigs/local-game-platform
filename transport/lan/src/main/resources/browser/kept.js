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

/** Whether a finger is, or was, to be kept on this pile, though it may not be while a line is down or a game paused. */
export const hasFinger = (key) => fingers.has(key);

const isOff = ({ left, top, right, bottom }, { clientX, clientY }) => clientX < left - SLACK || clientX > right + SLACK || clientY < top - SLACK || clientY > bottom + SLACK;

addEventListener('pointerdown', (down) => {
    const cell = down.target.closest?.('.cell.kept');
    const each = fingers.get(cell?.dataset.at);
    if (!each || down.button) return;

    down.preventDefault();
    const letGo = (id, isTaken) => {
        each.finger.letGo(id, isTaken);
        settle(each);
    };
    // A mouse has but one finger, which stays where it was put until the next click there
    const isMouse = down.pointerType === 'mouse';
    if (isMouse && each.finger.pointer !== undefined) return void letGo();

    // Where it lies now, since the board may move under a finger that does not
    const lies = cell.getBoundingClientRect();
    each.finger.down(down.pointerId, true);
    settle(each);
    if (!isMouse) follow(down, (move) => isOff(lies, move) && letGo(down.pointerId), ({ type }) => letGo(down.pointerId, type === 'pointercancel'));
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
    const under = document.elementFromPoint(clientX, clientY);
    under?.closest('input, textarea')?.focus();
    under?.dispatchEvent(new MouseEvent('click', { bubbles: true, cancelable: true, clientX, clientY }));
}, { passive: false });
