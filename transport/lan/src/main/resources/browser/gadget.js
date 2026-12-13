import { h } from './dom.js';

// How large its pictures are, in what its parts are measured by
const HIGH = 1000;
const WIDE = 800;

// How far a hand moves each part for it to count, and at most, in degrees for one that twists, as the app's GadgetBoard has it
const MOTIONS = {
    PRESS: { far: 0, most: 22 },
    TWIST: { far: 45 },
    PULL: { far: 80, most: 160 },
    FLICK: { far: 60, most: 70 },
};

let parts = [];
let use;
let held;

const middle = ({ x, y, width, height }) => [x + width / 2, y + height / 2];
const isIn = ({ x, y, width, height }, [across, down]) => across >= x && across <= x + width && down >= y && down <= y + height;
const distance = ([x, y], [across, down]) => Math.hypot(across - x, down - y);
const degrees = ([x, y], [across, down]) => Math.atan2(down - y, across - x) * 180 / Math.PI;

function moved({ part, from }, at) {
    const { most } = MOTIONS[part.control];
    if (part.control === 'PRESS') return most;
    if (part.control === 'TWIST') return (degrees(middle(part), at) - degrees(middle(part), from) + 540) % 360 - 180;

    return Math.min(part.control === 'FLICK' ? distance(from, at) : Math.max(at[1] - from[1], 0), most);
}

function lies(part) {
    const by = held?.part.control === part.control ? held.by : 0;
    const [x, y] = middle(part);

    return part.control === 'TWIST' ? `transform-origin: ${x / WIDE * 100}% ${y / HIGH * 100}%; transform: rotate(${by}deg)` : `transform: translateY(${by / HIGH * 100}%)`;
}

const picture = (name, style) => h('img', { src: `gadget_${name.toLowerCase()}.webp`, alt: '', draggable: 'false', 'data-part': name, style });

/** A gadget whose parts go with the pointer on them, each used once a touch, as the app's GadgetBoard has it. */
export function gadget({ label, pieces: [{ parts: all }] }, uses, play) {
    parts = all.filter(({ control }) => MOTIONS[control]);
    use = (control) => uses.has(control) && play(uses.get(control));

    return h('div', { class: 'gadget', role: 'img', 'aria-label': label }, picture('body'), parts.map((part) => picture(part.control, lies(part))));
}

const placeOn = (board, { clientX, clientY }) => {
    const { left, top, height } = board.getBoundingClientRect();

    return [clientX - left, clientY - top].map((each) => each * HIGH / height);
};

function go(at) {
    held.by = moved(held, at);
    held.board.querySelector(`[data-part=${held.part.control}]`)?.setAttribute('style', lies(held.part));
    if (held.isUsed || Math.abs(held.by) < MOTIONS[held.part.control].far) return;

    held.isUsed = true;
    use(held.part.control);
}

addEventListener('pointerdown', (down) => {
    const board = down.target.closest?.('.gadget');
    if (!board || held) return;

    const from = placeOn(board, down);
    // Some are touched over one another, where the nearer is meant
    const [part] = parts.filter((each) => isIn(each, from)).sort((one, other) => distance(middle(one), from) - distance(middle(other), from));
    if (!part) return;

    down.preventDefault();
    held = { board, part, from, pointer: down.pointerId, by: 0, isUsed: false };
    go(from);
});

addEventListener('pointermove', (move) => {
    if (move.pointerId === held?.pointer) go(placeOn(held.board, move));
});

for (const end of ['pointerup', 'pointercancel']) {
    addEventListener(end, (up) => {
        if (up.pointerId !== held?.pointer) return;

        const { board, part } = held;
        held = undefined;
        board.querySelector(`[data-part=${part.control}]`)?.setAttribute('style', lies(part));
    });
}
