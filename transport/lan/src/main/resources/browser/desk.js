import { h } from './dom.js';
import { follow } from './drag.js';
import { live, mix } from './live.js';
import { FASTEST } from './offer.js';

// All as in the app's DeskBoard.kt, which says why, in meters to the right of the middle of the near edge, away from it and up

const ACROSS = 1000;
const HIGH = 1180;
const REACH = 260;
const LAST = 90;

// As in Desk.kt
const WIDE = .5;
const LONG = .8;
const LEG = .056;
const THICK = .0065;
const OUTLINE = [[0, 0], [.93, 0], [.93, .07], [.07, .93], [0, .93]].map((point) => point.map((each) => (each - 1 / 3) * LEG));

const GOAL = LONG + .012;
const FINGERTIP = .0785;
const BESIDE = LEG / Math.sqrt(18);
const MIDDLE = [0, LONG / 2, FINGERTIP];

const HANDS_AT = [283, 328, 434, 260];
const FINGER_AT = [-540, 346, 1066, 348];

const LINES = '#86abd3b0';
const FOLD = '#a39e8f';
const EDGES = ['#cfccc2', '#dedbd2', '#c2bfb4', '#e4e1d8', '#b9b6ab'];
const PAPER = ['#fffef9', '#f1eee4'];

/** Looks straight ahead and down: from a place so far away from the near edge and up, to another. */
function camera([y, z], [toY, toZ], fov) {
    const long = Math.hypot(toY - y, toZ - z);
    const [ahead, up] = [(toY - y) / long, (toZ - z) / long];
    const far = 650 / Math.tan(fov / 2 * Math.PI / 180);
    const size = ([, atY, atZ]) => far / ((atY - y) * ahead + (atZ - z) * up);

    return {
        size,
        see: (at) => [ACROSS / 2 + size(at) * at[0], 530 - size(at) * ((at[2] - z) * ahead - (at[1] - y) * up)],
        faces: (at, out) => -at[0] * out[0] + (y - at[1]) * out[1] + (z - at[2]) * out[2] > 0,
    };
}

const OVER_DESK = camera([-.42, .86], [.385, 0], 43);
const BEHIND_BALL = camera([-.3, .27], [.62, .07], 38);

const cameraOf = ({ isGoal }) => (isGoal ? BEHIND_BALL : OVER_DESK);
const atOf = ({ ball: { x, y, z } }) => [x, y, z].map((each) => each / 10000);

const { glide, picture } = live('.desk-board canvas', draw, (from, to, by) => {
    // A ball put back is there at once
    if (from.near !== to.near || from.isGoal !== to.isGoal || to.ball.z > from.ball.z + 3000) return to;

    return { ...to, ball: Object.fromEntries(Object.entries(to.ball).map(([key, value]) => [key, from.ball[key] + (value - from.ball[key]) * by])) };
});

// The desk as it is seen, and what makes a flick of so much to the right and ahead
let seen;
let onflick;

function draw(pen, desk) {
    const { see, size, faces } = cameraOf(desk);
    const at = atOf(desk);
    const [turned, tipped, rolled] = [desk.ball.turned, desk.ball.tipped, desk.ball.rolled].map((degrees) => degrees * Math.PI / 180);
    const turn = (a, b, angle) => [a * Math.cos(angle) + b * Math.sin(angle), b * Math.cos(angle) - a * Math.sin(angle)];

    const put = (name, where) => {
        const image = picture(name);
        if (image) pen.drawImage(image, ...where);
    };
    const outline = (points) => {
        const path = new Path2D();
        for (const point of points) path.lineTo(...point);
        path.closePath();
        return path;
    };
    const fill = (path, ink) => {
        pen.fillStyle = ink;
        pen.fill(path);
    };
    const line = (from, to, ink, wide) => {
        pen.strokeStyle = ink;
        pen.lineWidth = wide;
        pen.beginPath();
        pen.moveTo(...from);
        pen.lineTo(...to);
        pen.stroke();
    };

    // Its sharp points are one above the other while it stands
    const placed = ([a, b], up) => {
        let [x, y, z] = desk.isGoal ? [BESIDE - (a + b) * Math.SQRT1_2, -up, (b - a) * Math.SQRT1_2] : [a, b, up];
        [x, y] = turn(x, y, -turned);
        [y, z] = turn(y, z, tipped);
        [x, z] = turn(x, z, rolled);

        return [x + at[0], y + at[1], z + at[2]];
    };

    /** What falls on the desk under the ball, softer the higher that is. */
    const shade = (under) => {
        const cast = outline(under.map(([x, y, z]) => see([x + z * .4 + .002, Math.min(y - z * .25 - .002, LONG), 0])));

        fill(cast, `rgb(40 20 5 / ${.14 / (1 + at[2] * 12)})`);
        pen.strokeStyle = pen.fillStyle;
        for (const wide of [1, 2, 3]) {
            pen.lineWidth = (4 + at[2] * 60) * wide;
            pen.stroke(cast);
        }
    };

    const ball = () => {
        const [under, over] = [-THICK / 2, THICK / 2].map((up) => OUTLINE.map((point) => placed(point, up)));
        const isOver = faces(over[0], over[0].map((each, index) => each - under[0][index]));
        const shown = outline((isOver ? over : under).map(see));
        const fine = size(at) / 900;
        const on = (a, b) => see(placed([(a - 1 / 3) * LEG, (b - 1 / 3) * LEG], isOver ? THICK / 2 : -THICK / 2));
        const ruled = (until, each) => {
            for (let far = .08; far < until; far += .127) line(...each(far), LINES, 1.05 * fine);
        };

        if (at[2] > 0 && Math.abs(at[0]) < WIDE / 2 && at[1] >= 0 && at[1] <= LONG) shade(under);
        // The layers of the sheet show along each side
        EDGES.forEach((ink, index) => {
            const next = (index + 1) % EDGES.length;
            const [a, b, c, d] = [under[index], under[next], over[next], over[index]].map(see);

            fill(outline([a, b, c, d]), ink);
            for (const up of [.35, .68]) line(mix(a, d, up), mix(b, c, up), '#8f8b8055', 1);
        });

        const paper = pen.createLinearGradient(...on(0, 0), ...on(.5, .5));
        PAPER.forEach((ink, index) => paper.addColorStop(index, ink));
        fill(shown, paper);
        pen.save();
        pen.clip(shown);
        ruled(1, (far) => [on(0, far), on(1 - far, far)]);

        // The flap that is tucked in, with the lines of the other side of the sheet
        const flap = outline([on(0, 0), on(.36, 0), on(.36, .7), on(0, 1.1)]);
        for (const soft of [1, 2, 3]) line(on(.36, 0), on(.36, .64), `${FOLD}29`, soft * 3.5 * fine);
        fill(flap, PAPER[0]);
        pen.save();
        pen.clip(flap);
        ruled(.36, (far) => [on(far, 0), on(far, 1)]);
        pen.restore();
        line(on(.36, 0), on(.36, .66), FOLD, 1.3 * fine);
        pen.restore();
        pen.strokeStyle = '#8f8b8099';
        pen.lineWidth = 1.2 * fine;
        pen.stroke(shown);
    };

    /** On top of the ball, whose picture is of one in the middle of the desk. */
    const finger = () => {
        const tip = [at[0], at[1], FINGERTIP];
        const by = size(tip) / size(MIDDLE);
        const [[x, y], [fromX, fromY]] = [tip, MIDDLE].map(see);

        put('deskfinger', [x + (FINGER_AT[0] - fromX) * by, y + (FINGER_AT[1] - fromY) * by, FINGER_AT[2] * by, FINGER_AT[3] * by]);
    };

    const isUnder = at[2] < 0 && at[1] > 0;
    const isPast = !isUnder && at[1] > GOAL;

    pen.clearRect(0, 0, ACROSS, HIGH);
    if (isUnder) ball();
    put(desk.isGoal ? 'deskgoal' : 'desk', [0, 0, ACROSS, HIGH]);
    if (isPast) ball();
    if (desk.isGoal) put('deskhands', HANDS_AT);
    if (!isUnder && !isPast) ball();
    if (desk.isGoal && !desk.ball.tipped) finger();
}

const across = ({ ball: { x, y, z, turned, tipped, rolled }, ...desk }) => ({ ...desk, ball: { x: -x, y: LONG * 10000 - y, z, turned: turned + 180, tipped: -tipped, rolled: -rolled } });

/** The desk as `seat` sees it, but a kick as whoever kicks does. A pointer that starts near the ball and is let go on its way flicks it. */
export function deskBoard({ label, pieces: [{ near, ball, isGoal = false }] }, seat, flick) {
    const desk = { near, isGoal, ball: { z: 0, turned: 0, tipped: 0, rolled: 0, ...ball } };

    seen = near === seat || isGoal ? desk : across(desk);
    onflick = flick;
    glide(seen);

    return h('div', { class: 'desk-board live', role: 'img', 'aria-label': label }, h('canvas', { width: ACROSS, height: HIGH }));
}

addEventListener('pointerdown', (down) => {
    const canvas = down.target.closest?.('.desk-board canvas');
    if (!canvas || !onflick) return;

    down.preventDefault();
    const { left, top, width } = canvas.getBoundingClientRect();
    const point = ({ timeStamp, clientX, clientY }) => [timeStamp, (clientX - left) * ACROSS / width, (clientY - top) * ACROSS / width];
    const [, startX, startY] = point(down);
    const [x, y] = cameraOf(seen).see(atOf(seen));
    if (Math.hypot(startX - x, startY - y) > REACH) return;

    const trail = [point(down)];

    follow(down, (move) => {
        // A browser tells of several at once
        const all = move.getCoalescedEvents?.() ?? [];
        trail.push(...(all.length ? all : [move]).map(point));
    }, (up) => {
        if (up.type !== 'pointerup' || !onflick) return;

        trail.push(point(up));
        const [last] = trail.slice(-1);
        const first = trail.find(([time]) => last[0] - time < LAST);
        const speed = (to, from) => Math.round(Math.min(Math.max((to - from) * 1000 / Math.max(last[0] - first[0], 12), -FASTEST), FASTEST));

        onflick(speed(last[1], first[1]), speed(first[2], last[2]));
    });
});
