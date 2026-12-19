import { h } from './dom.js';
import { follow } from './drag.js';
import { camera, live, shadow } from './live.js';

// All as in the app's HoopsBoard.kt, which says why, in millimeters across from the middle, toward the far end and up from the table, as seen from the near end

const FRAME = [720, 1280];
const { see, scale, depth, flatness } = camera([0, -800, 430], [0, -40, 70], 42, FRAME);

const PICTURE = [50, 78, 620, 1116];
const [FAR, NEAR, FRONT] = [[166, 88, 485, 640], [145, 93, 526, 1088], [138, 206, 445, 521]];

const CELL = [140, 197];
const PRESSES = 6;
const RIM_CELL = PRESSES + 1;
const [BLADE_MIDDLE, RIM_MIDDLE] = [[360.5, 1030.5], [360, 507.5]];

const [FULL_PRESS, BARELY, AHEAD] = [110, .08, 1000];
const JUMP = 180;
const [SHADE, FADES] = [[32, 24, 16, .4], 300];
const [SUN_X, SUN_Y] = [-260 / 900, -320 / 900];

// As in Hoops.kt
const [HALF_WIDE, HALF_LONG, WALL, END_HIGH, COURT_HIGH, TRAY_LOW] = [85, 245, 8, 44, 46, 24];
const [PEDESTAL_HALF, PEDESTAL_END, HINGE, PIVOT_HIGH, BLADE, BLADE_REST, PRESSED, CUP_IN, SWIVEL] = [42, 300, 278, 58, 92, 16, -6, 14, 15];
const [CAGE_FROM, CAGE_LOW, CAGE_HIGH, RIM_Y, RIM_Z, RIM, RIM_TUBE, BALL] = [115, 253, 280, 55, 175, 30, 2, 19];
const floor = (along) => TRAY_LOW + (COURT_HIGH - TRAY_LOW) * (HALF_LONG - WALL - Math.abs(along)) / (HALF_LONG - WALL);
const roof = (along) => CAGE_LOW + (CAGE_HIGH - CAGE_LOW) * (CAGE_FROM - Math.abs(along)) / CAGE_FROM;

// How many pixels of the canvas to each of the view's
const FINE = 1.5;

const clamp = (value, least, most) => Math.min(Math.max(value, least), most);
const centered = ([x, y], [wide, high]) => [x - wide / 2, y - high / 2, wide, high];

const PIVOT = see([0, -HINGE, PIVOT_HIGH]);
const pictureOf = (press) => Math.round(press * (PRESSES - 1));

function cupAt(press) {
    const angle = (BLADE_REST + (PRESSED - BLADE_REST) * pictureOf(press) / (PRESSES - 1)) * Math.PI / 180;
    const reach = BLADE - CUP_IN;
    return [0, -HINGE - reach * Math.cos(angle), PIVOT_HIGH + reach * Math.sin(angle) + BALL];
}

const REACH = Math.hypot(see(cupAt(0))[0] - PIVOT[0], see(cupAt(0))[1] - PIVOT[1]);
const turnFor = ([byX, byY]) => Math.atan2(-byX, REACH + byY) * 180 / Math.PI;

const GRABS = (() => {
    const corners = [-1, 1].flatMap((side) => [-(PEDESTAL_END + PEDESTAL_HALF), -HALF_LONG].flatMap((along) => [0, 140].map((up) => see([side * (PEDESTAL_HALF + 15), along, up]))));
    const [xs, ys] = [corners.map(([x]) => x), corners.map(([, y]) => y)];
    return [Math.min(...xs), Math.min(...ys), Math.max(...xs), Math.max(...ys)];
})();

// The toy as its host says it is, the end it is seen from, what this seat may pull and what plays it, the game and the one it last pulled in,
// and the lever held, or let go while the ball it flung still shows in its cup
let said;
let end = 0;
let offered;
let play;
let match;
let pulledIn;
let held;

const { glide, put, redraw } = live('.hoops canvas', draw, (from, to, by) => {
    if (from.balls.length !== to.balls.length) return to;

    return { ...to, balls: to.balls.map((ball, at) => {
        const was = from.balls[at];
        const isGlide = (was.state ?? 'FREE') === (ball.state ?? 'FREE') && Math.hypot(...['x', 'y', 'z'].map((axis) => was[axis] - ball[axis])) < JUMP;
        return isGlide ? { ...ball, ...Object.fromEntries(['x', 'y', 'z'].map((axis) => [axis, Math.round(was[axis] + (ball[axis] - was[axis]) * by)])) } : ball;
    }) };
});

function draw(pen, { balls }) {
    const [left, top, wide, high] = PICTURE;
    const ball = (at) => put(pen, 'hoopsparts', centered(see(at), CELL.map((side) => side * 2 * BALL * scale(at) / CELL[0])), PRESSES + 2, 1, 0);
    const shade = (at) => {
        const ground = floor(at[1]);
        const up = at[2] - ground - BALL;
        const on = [at[0] - SUN_X * up, at[1] - SUN_Y * up, ground];
        if (Math.abs(on[0]) > HALF_WIDE - WALL || Math.abs(on[1]) > HALF_LONG - WALL) return;

        const [r, g, b, a] = SHADE;
        shadow(pen, see(on), 2.2 * BALL * scale(on), flatness(on), `rgba(${r}, ${g}, ${b}, ${a * clamp(1 - up / FADES, .3, 1)})`);
    };
    const byDepth = (points) => points.sort((one, other) => depth(other) - depth(one));

    const seen = balls.filter(({ state }) => state !== 'CHUTE').map(({ x, y, z, state = 'FREE' }) => ({ at: end === 0 ? [x, y, z] : [-x, -y, z], state }));
    const far = seen.filter(({ at }) => at[1] > 0);
    const near = seen.filter(({ at }) => at[1] <= 0);
    const loaded = near.some(({ state }) => state === 'CUP');
    const free = byDepth(near.filter(({ state }) => state !== 'CUP').map(({ at }) => at));
    const dropping = free.filter(([x, y, z]) => Math.hypot(x, y + RIM_Y) < RIM - RIM_TUBE && z < RIM_Z + RIM_TUBE + BALL);
    const caged = free.filter((at) => !dropping.includes(at) && Math.abs(at[0]) < HALF_WIDE && at[1] > -CAGE_FROM && at[2] < roof(at[1]));
    const outside = free.filter((at) => !dropping.includes(at) && !caged.includes(at));
    const pivot = depth([0, -HINGE, PIVOT_HIGH]);
    const press = held?.press ?? 0;

    pen.setTransform(FINE, 0, 0, FINE, -left * FINE, -top * FINE);
    pen.clearRect(left, top, wide, high);
    put(pen, 'hoopsfar', FAR);
    far.forEach(({ at }) => shade(at));
    byDepth(far.map(({ at }) => at)).forEach(ball);
    put(pen, 'hoopsnear', NEAR);
    inside(pen, () => near.forEach(({ at, state }) => state !== 'CUP' && shade(at)));

    dropping.forEach(ball);
    put(pen, 'hoopsparts', centered(RIM_MIDDLE, CELL), PRESSES + 2, 1, RIM_CELL);
    caged.forEach(ball);
    put(pen, 'hoopsfront', FRONT);

    outside.filter((at) => depth(at) > pivot).forEach((at) => (isInside(at) ? inside(pen, () => ball(at)) : ball(at)));
    pen.save();
    pen.translate(...PIVOT);
    pen.rotate((held?.turn ?? 0) * Math.PI / 180);
    pen.translate(-PIVOT[0], -PIVOT[1]);
    put(pen, 'hoopsparts', centered(BLADE_MIDDLE, CELL), PRESSES + 2, 1, 1 + pictureOf(press));
    if (loaded) ball(cupAt(press));
    if (loaded && offered && pulledIn !== match && !held) hint(pen, see(cupAt(0)), scale(cupAt(0)) * BALL);
    pen.restore();
    outside.filter((at) => depth(at) <= pivot).forEach(ball);
}

const isInside = ([x, y]) => Math.abs(x) < HALF_WIDE && y > -HALF_LONG;
const LIP = see([0, WALL - HALF_LONG, END_HIGH])[1];

/** Draws with `pen` what `draw` does, but where the near end wall's top hides what is inside the toy behind it, as the app's `inside`. */
function inside(pen, draw) {
    pen.save();
    pen.beginPath();
    pen.rect(-FRAME[0], -FRAME[1], 3 * FRAME[0], LIP + FRAME[1]);
    pen.clip();
    draw();
    pen.restore();
}

/** A ring around the ball in a lever's cup, `radius` across as drawn at its middle `[x, y]`, an arrow down from it and one around the pivot both ways, as the app's. */
function hint(pen, [x, y], radius) {
    const head = radius * .35;
    const tip = [x, y + radius * 2.6];
    const [middleX, middleY, wideX, wideY] = [x, y + radius * .3, radius * 2.2, radius * 1.5];
    const arrow = ([tipX, tipY], [alongX, alongY]) => {
        pen.moveTo(tipX + (alongY - alongX) * head, tipY + (-alongX - alongY) * head);
        pen.lineTo(tipX, tipY);
        pen.lineTo(tipX - (alongY + alongX) * head, tipY - (-alongX + alongY) * head);
    };

    Object.assign(pen, { strokeStyle: '#fff', lineWidth: radius * .09, lineCap: 'round', lineJoin: 'round' });
    pen.beginPath();
    pen.arc(x, y, radius * 1.05, 0, 2 * Math.PI);
    pen.stroke();

    pen.setLineDash([radius * .25, radius * .2]);
    pen.beginPath();
    pen.moveTo(x, y + radius * 1.05);
    pen.lineTo(...tip);
    pen.stroke();
    pen.setLineDash([]);

    pen.beginPath();
    arrow(tip, [0, 1]);
    pen.moveTo(middleX + Math.cos(Math.PI / 6) * wideX, middleY + Math.sin(Math.PI / 6) * wideY);
    pen.ellipse(middleX, middleY, wideX, wideY, 0, Math.PI / 6, Math.PI * 5 / 6);
    for (const angle of [30, 150]) {
        const radians = angle * Math.PI / 180;
        // Each pointing on around its way
        arrow([middleX + Math.cos(radians) * wideX, middleY + Math.sin(radians) * wideY], angle < 90 ? [Math.sin(radians), -Math.cos(radians)] : [-Math.sin(radians), Math.cos(radians)]);
    }
    pen.stroke();
}

/** The toy as its host says it is in `game`, seen from `seat`'s end, where while `pull` is offered, a pointer on its pedestal pulls its lever with `act`, as the app's HoopsBoard has it. */
export function hoopsBoard({ label, pieces: [hoops] }, seat, pull, act, game) {
    [said, end, offered, play, match] = [hoops, seat ?? 0, pull, act, game];
    if (held?.ball !== undefined && hoops.balls[held.ball]?.state !== 'CUP') held = undefined;
    glide(hoops);

    return h('div', { class: 'hoops live', role: 'img', 'aria-label': label }, h('canvas', { width: PICTURE[2] * FINE, height: PICTURE[3] * FINE }));
}

addEventListener('pointerdown', (down) => {
    const canvas = down.target.closest?.('.hoops canvas');
    if (!canvas || !offered || held || down.button) return;

    const { left, top, width } = canvas.getBoundingClientRect();
    const seen = ({ clientX, clientY }) => [PICTURE[0] + (clientX - left) * PICTURE[2] / width, PICTURE[1] + (clientY - top) * PICTURE[2] / width];
    const [x, y] = seen(down);
    if (x < GRABS[0] || x > GRABS[2] || y < GRABS[1] || y > GRABS[3]) return;

    down.preventDefault();
    const lever = (move) => {
        const [toX, toY] = seen(move);
        return { press: clamp((move.clientY - down.clientY) / FULL_PRESS, 0, 1), turn: clamp(turnFor([toX - x, toY - y]), -SWIVEL, SWIVEL) };
    };
    let mine = held = { press: 0, turn: 0 };
    redraw();
    follow(down, (move) => {
        if (held !== mine) return;
        mine = held = lever(move);
        redraw();
    }, (up) => {
        if (held !== mine) return;
        const { press, turn } = lever(up);
        const letGo = { press, turn, ball: said.balls.findIndex(({ y, state }) => state === 'CUP' && (end === 0 ? y : -y) < 0) };

        // Played, it shows the table again at once, and with it this board
        held = letGo;
        if (up.type !== 'pointerup' || press < BARELY || !play({ ...offered, turn: Math.round(turn * 10), far: Math.max(Math.round(press * 1000), 1) })) held = undefined;
        else {
            pulledIn = match;
            setTimeout(() => {
                if (held !== letGo) return;
                held = undefined;
                redraw();
            }, AHEAD);
        }
        redraw();
    });
});
