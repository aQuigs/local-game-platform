import { h } from './dom.js';
import { follow } from './drag.js';
import { camera, clamp, cross, GLIDE, live, minus, mix, plus, shadow, times } from './live.js';
import { ALL } from './offer.js';

// All as in the app's HoopsBoard.kt, which says why, in millimeters across from the middle, toward the far end and up from the table, as seen from the near end

const FRAME = [720, 1280];
const { see, scale, depth, flatness, straightOn } = camera([0, -800, 430], [0, -40, 70], 42, FRAME);

const PICTURE = [50, 78, 620, 1116];
// How far above it a ball may fly, as high as a full pull goes, where the canvas reaches over what is above the board as the app draws there
const ABOVE = 120;
const [FAR, NEAR, FRONT] = [[166, 88, 485, 640], [145, 93, 526, 1088], [138, 206, 445, 521]];

const CELL = [140, 197];
const PRESSES = 6;
const RIM_CELL = PRESSES + 1;
const [BLADE_MIDDLE, RIM_MIDDLE] = [[360.5, 1030.5], [360, 507.5]];

const [FULL_PRESS, BARELY] = [110, .08];
const JUMP = 180;
const SPINNING = .5;
const [PUTS_FROM, PUTS_IN] = [100, 50];
const [SHADE, FELT_SHADE, FADES] = [[32, 24, 16, .4], [32, 24, 16, .8], 300];
const [SUN_X, SUN_Y] = [-260 / 900, -320 / 900];
const BLUR = 'rgba(214, 110, 44, .6)';
const [SEAM, SEAM_WIDE, SEAM_STEPS] = ['#3a2416', .045, 48];
const [COS, SIN] = [Math.cos, Math.sin].map((of) => [...Array(SEAM_STEPS + 1).keys()].map((step) => of(2 * Math.PI * step / SEAM_STEPS)));

// As in Hoops.kt
const [HALF_WIDE, HALF_LONG, WALL, END_HIGH, COURT_HIGH, TRAY_LOW] = [85, 245, 8, 44, 46, 24];
const [PEDESTAL_HALF, PEDESTAL_END, HINGE, PIVOT_HIGH, BLADE, BLADE_REST, PRESSED, CUP_IN, SWIVEL] = [42, 300, 278, 58, 92, 16, -6, 14, 15];
const [CAGE_FROM, CAGE_LOW, CAGE_HIGH, RIM_Y, RIM_Z, RIM, RIM_TUBE, NET_FOOT, NET_DOWN, BALL, TURNED, SPIN] = [115, 253, 280, 55, 175, 30, 2, 21, 50, 19, 1000, 10];
const REST = [[.516, .585, -.625], [-.160, .783, .601]];
const floor = (along) => TRAY_LOW + (COURT_HIGH - TRAY_LOW) * (HALF_LONG - WALL - Math.abs(along)) / (HALF_LONG - WALL);
const roof = (along) => CAGE_LOW + (CAGE_HIGH - CAGE_LOW) * (CAGE_FROM - Math.abs(along)) / CAGE_FROM;

// How many pixels of the canvas to each of the view's
const FINE = 1.5;

const centered = ([x, y], [wide, high]) => [x - wide / 2, y - high / 2, wide, high];

const PIVOT = [0, -HINGE, PIVOT_HIGH];
const [PIVOT_SEEN, PIVOT_DEPTH] = [see(PIVOT), depth(PIVOT)];
const pictureOf = (press) => Math.round(press * (PRESSES - 1));

function cupAt(press, turn = 0) {
    const angle = (BLADE_REST + (PRESSED - BLADE_REST) * pictureOf(press) / (PRESSES - 1)) * Math.PI / 180;
    const [reach, swivel] = [BLADE - CUP_IN, turn * Math.PI / 180];
    const out = reach * Math.cos(angle);
    return [-out * Math.sin(swivel), -HINGE - out * Math.cos(swivel), PIVOT_HIGH + reach * Math.sin(angle) + BALL];
}

/** Where a ball that a hand is putting on the near lever is drawn while that lever is held down, as the app's `puttingOn`. */
function puttingOn(at) {
    if (!held || held.ball !== undefined) return at;

    const near = clamp((PUTS_FROM - Math.hypot(...minus(at, cupAt(0)))) / (PUTS_FROM - PUTS_IN), 0, 1);
    return plus(at, times(minus(cupAt(held.press, held.turn), cupAt(0)), near));
}

const CUP = see(cupAt(0));
const REACH = Math.hypot(...minus(CUP, PIVOT_SEEN));
const turnFor = ([byX, byY]) => Math.atan2(-byX, REACH + byY) * 180 / Math.PI;

const GRABS = (() => {
    const corners = [-1, 1].flatMap((side) => [-(PEDESTAL_END + PEDESTAL_HALF), -HALF_LONG].flatMap((along) => [0, 140].map((up) => see([side * (PEDESTAL_HALF + 15), along, up]))));
    const [xs, ys] = [corners.map(([x]) => x), corners.map(([, y]) => y)];
    return [Math.min(...xs), Math.min(...ys), Math.max(...xs), Math.max(...ys)];
})();

// The toy as its host says it is, the end it is seen from, what this seat may pull and what plays and hears it, the game and the one it last pulled in,
// and the lever held, or let go while the ball it flung still shows in its cup
let said;
let end = 0;
let offered;
let here;
let match;
let pulledIn;
let held;

const seen = ([x, y, z]) => (end === 0 ? [x, y, z] : [-x, -y, z]);
const seenFrom = ({ x, y, z }) => seen([x, y, z]);

/** Which way a ball is turned, seen from this end: as it was molded, turned as its host says, or as molded if that makes no sense, as the app's `orientation`. */
function orientationOf({ turned }) {
    const told = turned?.length === 4 && turned.some((part) => part) ? turned : [TURNED, 0, 0, 0];
    const [w, ...axis] = times(told, 1 / Math.hypot(...told));
    const turn = (each) => {
        const twice = cross(axis, each);
        return seen(plus(plus(each, times(twice, 2 * w)), times(cross(axis, twice), 2)));
    };
    const [x, y] = REST.map(turn);
    return [x, y, cross(x, y)];
}

/** So far `by` the shortest way from one way a ball is turned to the next, as its host turns it, at an even pace, as the app's `turnBetween`. */
function turnBetween(from = [TURNED, 0, 0, 0], to = [TURNED, 0, 0, 0], by) {
    const cos = from.reduce((sum, each, at) => sum + each * to[at], 0) / (TURNED * TURNED);
    // A quaternion and its opposite turn alike, so the shorter way is to whichever is nearer
    const toward = cos < 0 ? -1 : 1;
    const angle = Math.acos(Math.min(Math.abs(cos), 1));
    const [part, rest] = angle < .001 ? [1 - by, by] : [Math.sin((1 - by) * angle) / Math.sin(angle), Math.sin(by * angle) / Math.sin(angle)];
    return from.map((each, at) => Math.round(each * part + to[at] * rest * toward));
}

// Quaternions as [w, x, y, z]: one turn after another, the opposite turn, and so much of a turn the short way round, as the app's `Turn`
const after = ([w, x, y, z], [ow, ox, oy, oz]) => [w * ow - x * ox - y * oy - z * oz, w * ox + x * ow + y * oz - z * oy, w * oy + y * ow + z * ox - x * oz, w * oz + z * ow + x * oy - y * ox];
const inverse = ([w, x, y, z]) => [w, -x, -y, -z];
const about = (axis, angle) => [Math.cos(angle / 2), ...times(axis, Math.sin(angle / 2))];
function part([w, ...axis], by) {
    const [sign, long] = [w < 0 ? -1 : 1, Math.hypot(...axis)];
    if (long < 1e-6) return [1, 0, 0, 0];

    const half = Math.acos(Math.min(w * sign, 1)) * by;
    return [Math.cos(half), ...times(axis, sign * Math.sin(half) / long)];
}
const turnOf = (told) => (told?.length === 4 && told.some((each) => each) ? times(told, 1 / Math.hypot(...told)) : undefined);

/** So far `by` from one way a ball is turned to the next, spinning on as its host says it spun at the first, as the app's `spunBetween`. */
function spunBetween(from = [TURNED, 0, 0, 0], to = [TURNED, 0, 0, 0], spin = [0, 0, 0], by) {
    const [start, end] = [turnOf(from), turnOf(to)];
    const fast = spin.length === 3 ? Math.hypot(...spin) / SPIN : 0;
    if (!start || !end || !(fast >= SPINNING)) return turnBetween(from, to, by);

    const axis = times(spin, 1 / (fast * SPIN));
    const needed = after(end, inverse(start));
    const turned = 2 * Math.atan2(needed[1] * axis[0] + needed[2] * axis[1] + needed[3] * axis[2], needed[0]);
    const turns = Math.round((fast * GLIDE / 1000 - turned) / (2 * Math.PI));
    const aside = after(needed, inverse(about(axis, turned)));
    return after(after(part(aside, by), about(axis, (turned + turns * 2 * Math.PI) * by)), start).map((each) => Math.round(each * TURNED));
}
const isOnNearLever = (ball) => ball.state === 'CUP' && seenFrom(ball)[1] < 0;

const { glide, put, redraw, forgetLater } = live('.hoops canvas', draw, (from, to, by) => {
    if (from.balls.length !== to.balls.length) return to;

    return { ...to, balls: to.balls.map((ball, at) => {
        const was = from.balls[at];
        const [then, now] = [[was.x, was.y, was.z], [ball.x, ball.y, ball.z]];
        const [state, wasState] = [ball.state ?? 'FREE', was.state ?? 'FREE'];
        // One a hand takes up for a lever goes on into its hand, and on down into its cup
        const isGlide = (state === wasState || (wasState === 'FREE' && state === 'LOADING') || (wasState === 'LOADING' && state === 'CUP')) && Math.hypot(...minus(then, now)) < JUMP;
        const [x, y, z] = isGlide ? mix(then, now, by) : now;
        return isGlide ? { ...ball, x, y, z, turned: spunBetween(was.turned, ball.turned, was.spin, by) } : ball;
    }) };
});

function draw(pen, { balls }) {
    const [left, top, wide, high] = PICTURE;
    const part = (rect, column) => put(pen, 'hoopsparts', rect, PRESSES + 2, 1, column);
    const turned = balls.map((each) => ({ at: each.state === 'LOADING' ? puttingOn(seenFrom(each)) : seenFrom(each), orientation: orientationOf(each) }));
    const ball = ({ orientation }, at) => {
        part(centered(see(at), CELL.map((side) => side * 2 * BALL * scale(at) / CELL[0])), 0);
        seams(pen, at, orientation);
    };
    const shade = ({ on, up, isOnTable }) => {
        const [r, g, b, a] = isOnTable ? FELT_SHADE : SHADE;
        shadow(pen, see(on), 2.2 * BALL * scale(on), flatness(on), `rgba(${r}, ${g}, ${b}, ${a * clamp(1 - up / FADES, .3, 1)})`);
    };
    const overRim = (each) => within(pen, -FRAME[1], funnelOf(each.at).lip, () => ball(each, each.at));
    const throughFunnel = ({ at }) => within(pen, funnelOf(at).lip, funnelOf(at).foot, () => shadow(pen, see(at), 2.2 * BALL * scale(at), 1, BLUR));

    const lever = turned.find((each, index) => isOnNearLever(balls[index]));
    // A basket shows only while it sinks down its funnel
    const seen = turned.filter(({ at }, index) => !isOnNearLever(balls[index]) && (balls[index].state !== 'CHUTE' || isInFunnel(at))).sort((one, other) => depth(other.at) - depth(one.at));
    const far = seen.filter(({ at: [, y] }) => y > 0);
    const near = seen.filter(({ at: [, y] }) => y <= 0);
    const sinking = near.filter(({ at }) => isInFunnel(at));
    const caged = near.filter((each) => !sinking.includes(each) && Math.abs(each.at[0]) < HALF_WIDE && each.at[1] > -CAGE_FROM && each.at[2] < roof(each.at[1]));
    const outside = near.filter((each) => !sinking.includes(each) && !caged.includes(each));
    const shadows = seen.map(({ at }) => shadowOf(at)).filter(Boolean);
    const press = held?.press ?? 0;

    pen.setTransform(FINE, 0, 0, FINE, -left * FINE, -(top - ABOVE) * FINE);
    pen.clearRect(left, top - ABOVE, wide, high + ABOVE);
    shadows.filter(({ isOnTable }) => isOnTable).forEach(shade);
    put(pen, 'hoopsfar', FAR);
    shadows.filter(({ isOnTable, on }) => !isOnTable && on[1] > 0).forEach(shade);
    far.forEach((each) => {
        if (!isInFunnel(each.at)) return ball(each, each.at);

        overRim(each);
        throughFunnel(each);
    });
    put(pen, 'hoopsnear', NEAR);
    inside(pen, () => shadows.filter(({ isOnTable, on }) => !isOnTable && on[1] <= 0).forEach(shade));

    sinking.forEach(overRim);
    part(centered(RIM_MIDDLE, CELL), RIM_CELL);
    sinking.forEach(throughFunnel);
    caged.forEach((each) => ball(each, each.at));
    put(pen, 'hoopsfront', FRONT);

    outside.filter(({ at }) => depth(at) > PIVOT_DEPTH).forEach((each) => (isInside(each.at) ? inside(pen, () => ball(each, each.at)) : ball(each, each.at)));
    pen.save();
    pen.translate(...PIVOT_SEEN);
    pen.rotate((held?.turn ?? 0) * Math.PI / 180);
    pen.translate(-PIVOT_SEEN[0], -PIVOT_SEEN[1]);
    part(centered(BLADE_MIDDLE, CELL), 1 + pictureOf(press));
    // Where the cup is held, and above it as far as the host still has it on its way down into the cup
    if (lever) ball(lever, plus(cupAt(press), minus(lever.at, cupAt(0))));
    if (lever && offered && pulledIn !== match && !held) hint(pen, CUP, scale(cupAt(0)) * BALL);
    pen.restore();
    outside.filter(({ at }) => depth(at) <= PIVOT_DEPTH).forEach((each) => ball(each, each.at));
}

/** Draws with `pen` the seams of a ball `at` there, turned so, as the app's `seams`. */
function seams(pen, at, [x, y, z]) {
    const [middle, radius, seen] = [see(at), BALL * scale(at), straightOn(at)];
    pen.fillStyle = SEAM;
    for (const [one, other, axis] of [[x, y, z], [y, z, x], [z, x, y]]) {
        const [[a, aToward], [b, bToward]] = [seen(one), seen(other)];
        const edge = times(seen(axis)[0], SEAM_WIDE / 2);
        const isSeen = (step) => COS[step] * aToward + SIN[step] * bToward > 0;
        const reach = (step, side, how = 'lineTo') => {
            const [cos, sin] = [COS[step], SIN[step]];
            pen[how](middle[0] + (a[0] * cos + b[0] * sin + edge[0] * side) * radius, middle[1] + (a[1] * cos + b[1] * sin + edge[1] * side) * radius);
        };

        pen.beginPath();
        for (let step = 0; step <= SEAM_STEPS; step++) {
            const first = step;
            while (step < SEAM_STEPS && isSeen(step) && isSeen(step + 1)) step++;
            if (step === first) continue;

            reach(first, 1, 'moveTo');
            for (let each = first + 1; each <= step; each++) reach(each, 1);
            for (let each = step; each >= first; each--) reach(each, -1);
            pen.closePath();
        }
        pen.fill();
    }
}

/** Whether a ball there is inside the toy and low enough that the near end wall may hide some of it, as the app's `isInside`. */
const isInside = ([x, y, z]) => Math.abs(x) < HALF_WIDE && y > -HALF_LONG && z < END_HIGH + BALL;
const LIP = see([0, WALL - HALF_LONG, END_HIGH])[1];

/** Draws with `pen` what `draw` does, but where the near end wall's top hides what is inside the toy behind it, as the app's `inside`. */
const inside = (pen, draw) => within(pen, -FRAME[1], LIP, draw);

/** Draws with `pen` only what `draw` does between `top` and `bottom` of the view. */
function within(pen, top, bottom, draw) {
    pen.save();
    pen.beginPath();
    pen.rect(-FRAME[0], top, 3 * FRAME[0], bottom - top);
    pen.clip();
    draw();
    pen.restore();
}

// Each hoop's funnel, near and far, as the app's `Funnel`
const funnel = (along) => ({ lip: see([0, along - RIM, RIM_Z])[1], foot: see([0, along - NET_FOOT, RIM_Z - NET_DOWN])[1] });
const [NEAR_FUNNEL, FAR_FUNNEL] = [funnel(-RIM_Y), funnel(RIM_Y)];
const funnelOf = ([, y]) => (y < 0 ? NEAR_FUNNEL : FAR_FUNNEL);
const isInFunnel = ([x, y, z]) => Math.hypot(x, Math.abs(y) - RIM_Y) < RIM - RIM_TUBE && z < RIM_Z + RIM_TUBE + BALL && z > RIM_Z - NET_DOWN - BALL;

/** The shadow of a ball `at` on a floor so high: where that of its middle falls, and how high over the floor the ball is, as the app's `Shadow`. */
function cast([x, y, z], ground) {
    const up = z - ground - BALL;
    return { on: [x - SUN_X * (z - ground), y - SUN_Y * (z - ground), ground], up, isOnTable: ground === 0 };
}

/** Its shadow on the court or tray it is over, or else on the table beside the toy, if on either, as the app's `shadowOf`. */
function shadowOf(at) {
    if (isInFunnel(at) && at[2] < RIM_Z) return undefined;

    const court = cast(at, floor(at[1]));
    if (Math.abs(court.on[0]) <= HALF_WIDE - WALL && Math.abs(court.on[1]) <= HALF_LONG - WALL) return court;

    const table = cast(at, 0);
    return isBesideToy(table.on) ? table : undefined;
}

const isBesideToy = ([x, y]) => (Math.abs(x) > HALF_WIDE || Math.abs(y) > HALF_LONG) && !(Math.abs(x) < PEDESTAL_HALF && Math.abs(y) < PEDESTAL_END + PEDESTAL_HALF);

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
    [said, end, offered, here, match] = [hoops, seat ?? 0, pull, act, game];
    if (held?.ball !== undefined && hoops.balls[held.ball]?.state !== 'CUP') held = undefined;
    glide(hoops);

    return h('div', { class: 'hoops live', role: 'img', 'aria-label': label }, h('canvas', { width: PICTURE[2] * FINE, height: (PICTURE[3] + ABOVE) * FINE }));
}

// On the board under the canvas, which lets a pointer through to what it reaches over above it
addEventListener('pointerdown', (down) => {
    const canvas = down.target.closest?.('.hoops')?.querySelector('canvas');
    if (!canvas || !offered || held || down.button) return;

    const { left, top, width } = canvas.getBoundingClientRect();
    const seen = ({ clientX, clientY }) => [PICTURE[0] + (clientX - left) * PICTURE[2] / width, PICTURE[1] - ABOVE + (clientY - top) * PICTURE[2] / width];
    const [x, y] = seen(down);
    if (x < GRABS[0] || x > GRABS[2] || y < GRABS[1] || y > GRABS[3]) return;

    down.preventDefault();
    const lever = (move) => {
        const [toX, toY] = seen(move);
        return { press: clamp((move.clientY - down.clientY) / FULL_PRESS, 0, 1), turn: clamp(turnFor([toX - x, toY - y]), -SWIVEL, SWIVEL) };
    };
    held = { press: 0, turn: 0 };
    redraw();
    follow(down, (move) => {
        held = lever(move);
        redraw();
    }, (up) => {
        const letGo = { ...lever(up), ball: said.balls.findIndex(isOnNearLever) };

        // Played, it shows the table again at once, and with it this board
        held = letGo;
        if (up.type !== 'pointerup' || letGo.press < BARELY || !here.play({ ...offered, turn: Math.round(letGo.turn * 10), far: Math.max(Math.round(letGo.press * ALL), 1) })) held = undefined;
        else {
            here.hear('LEVER_SNAPPED');
            pulledIn = match;
            forgetLater(() => {
                if (held === letGo) held = undefined;
            });
        }
        redraw();
    });
});
