import { h } from './dom.js';
import { coalesced, flicked, follow } from './drag.js';
import { live, mix, outline, tilt } from './live.js';
import { ALONG, FASTEST, SLOWEST, isSame, toward } from './offer.js';

// All as in the app's AlleyBoard.kt, which says why, in millimeters across from the rib, along from the near wall and up from the floor of the alleys

const { seen, nearness, onFloor } = tilt(55);

// What alley.webp shows, as seen, from its left and top, and the side of a picture of alleyparts.webp, which is put at its middle
const PICTURE = [-150, -737, 300, 803];
const CELL = 36;

const [MIDDLE, SUNK, TABLE, HAND_X, HAND_Y, APART] = [5, -8, -15, 90, -46, 32];
const [SLIDE_X, WALL, ROUNDED] = [131.5, 18, 1.2];

// The pictures of alleyparts.webp: a puck of each dye, then the slide on each wall
const DYES = ['RED', 'BLUE'];

const AHEAD = 1000;

// As in Alley.kt, in millimeters, but for the pit's length, in the tenths of one that a puck lies at
const [RIB, PUCK, WIDE, FOUL, LONG, MOST, PIT, PLATE] = [3, 13.5, 245, 262, 686, 500, 660, 18];
const BACK = LONG + PLATE * Math.SQRT2;
const ACROSS = [RIB + PUCK, WIDE / 2 - PUCK];
const BEHIND = [PUCK, FOUL];

// The opening in the walls and plates around the alleys, as seen over their rounded tops
const OPENING = outline([[-WIDE / 2, 0], [WIDE / 2, 0], [WIDE / 2, BACK], [0, BACK + WIDE / 2], [-WIDE / 2, BACK]].map(([x, y]) => [x, seen([x, y, WALL])[1] - ROUNDED]));

// How many pixels to each, as in alley.webp, which is the canvas's background
const FINE = 2.5;

const clamp = (value, least, most) => Math.min(Math.max(value, least), most);
const isBehindFoul = ([x, y]) => x > RIB && x < WIDE / 2 && y > 0 && y < FOUL;
const holding = ([x, y]) => [clamp(x, ...ACROSS), clamp(y, ...BEHIND)];
const thousandths = (part, whole) => clamp(Math.round(part / whole * (ALONG - 1)), 0, ALONG - 1);
const along = (x) => thousandths(x - ACROSS[0], ACROSS[1] - ACROSS[0]);
const behind = (y) => thousandths(BEHIND[1] - y, BEHIND[1] - BEHIND[0]);

// The board as its host says it is, what this seat may push and what plays it, and the puck held, or let go on the board as it was then and
// shown where it was until its host has it pushed
let said;
let offered;
let play;
let held;

const { glide, put, redraw } = live('.alley canvas', draw, (from, to, by) => {
    // One pushed, or all taken up for the next round, is there at once
    if (from.pucks.length !== to.pucks.length) return to;

    return { ...to, pucks: to.pucks.map((puck, at) => {
        const [x, y] = mix([from.pucks[at].x, from.pucks[at].y], [puck.x, puck.y], by);
        return { ...puck, x, y };
    }) };
});

function draw(pen, { pucks, inHand = [], slides = [] }) {
    const [left, top, wide, high] = PICTURE;
    const puck = (x, y, under, dye) => [[x, y, under + MIDDLE], DYES.indexOf(dye)];
    const lying = pucks.map(({ dye, x, y }) => puck(x / 10, y / 10, x < 0 && y < PIT ? SUNK : 0, dye));
    const lifted = held && inHand.length ? [puck(...held.at, 0, inHand[0])] : [];
    const hand = inHand.map((dye, at) => puck(HAND_X - APART * at, HAND_Y, TABLE, dye)).slice(lifted.length);
    const sliding = slides.map((score, side) => [[(2 * side - 1) * SLIDE_X, FOUL + Math.min(score, MOST) * (LONG - FOUL) / MOST, WALL], DYES.length + side]);

    const putAll = (all) => {
        for (const [at, cell] of all) {
            const [x, y] = seen(at);
            put(pen, 'alleyparts', [x - CELL / 2, y - CELL / 2, CELL, CELL], 2 * DYES.length, 1, cell);
        }
    };

    pen.setTransform(FINE, 0, 0, FINE, -left * FINE, -top * FINE);
    pen.clearRect(left, top, wide, high);
    pen.save();
    pen.clip(OPENING);
    putAll([...lying, ...lifted].sort(([a], [b]) => nearness(a) - nearness(b)));
    pen.restore();
    putAll([...sliding, ...hand]);
}

/** The board as its host says it is, where while `shoot` is offered, a pointer pushes this seat's next puck with `act`, as the app's AlleyBoard has it. */
export function alleyBoard({ label, pieces: [alley] }, shoot, act) {
    [said, offered, play] = [alley, shoot, act];
    if (held?.letGoOn && !isSame(held.letGoOn, alley)) held = undefined;
    glide(alley);

    return h('div', { class: 'alley live', role: 'img', 'aria-label': label }, h('canvas', { width: PICTURE[2] * FINE, height: Math.round(PICTURE[3] * FINE) }));
}

addEventListener('pointerdown', (down) => {
    const canvas = down.target.closest?.('.alley canvas');
    if (!canvas || !offered || held || !said?.inHand?.length || down.button) return;

    const { left, top, width } = canvas.getBoundingClientRect();
    const point = ({ timeStamp, clientX, clientY }) => [timeStamp, ...onFloor([PICTURE[0] + (clientX - left) * PICTURE[2] / width, PICTURE[1] + (clientY - top) * PICTURE[2] / width])];
    const trail = [point(down)];
    if (!isBehindFoul(trail[0].slice(1))) return;

    down.preventDefault();
    // Another finger's picks up a puck of its own once this one's is fouled
    let mine = held = { at: holding(trail[0].slice(1)) };
    redraw();
    follow(down, (move) => {
        if (!mine || held !== mine) return;

        // Any of those a browser tells of at once may reach the foul line, which puts the puck back
        const points = coalesced(move).map(point);
        trail.push(...points);
        mine = held = points.every(([, , y]) => y < FOUL) ? { at: holding(points.at(-1).slice(1)) } : undefined;
        redraw();
    }, (up) => {
        if (!mine || held !== mine) return;
        const { at } = mine;

        trail.push(point(up));
        const [x, y] = flicked(trail);
        const push = { ...offered, toward: toward(Math.atan2(x, y)), fast: Math.min(Math.round(Math.hypot(x, y) / PICTURE[2] * 1000), FASTEST), from: along(at[0]), behind: offered.behind === undefined ? undefined : behind(at[1]) };
        const letGo = { at, letGoOn: said };

        // Played, it shows the table again at once, and with it this board
        held = letGo;
        if (up.type !== 'pointerup' || push.fast < SLOWEST || !play(push)) held = undefined;
        else {
            setTimeout(() => {
                if (held !== letGo) return;
                held = undefined;
                redraw();
            }, AHEAD);
        }
        redraw();
    });
});
