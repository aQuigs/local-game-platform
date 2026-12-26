import { h, liked, style } from './dom.js';
import { coalesced, flicked, follow, hasMoved } from './drag.js';
import { GLIDE, REPORTS, camera, clamp, eased, length, lerp, live, minus, mix, nearest, plus, times } from './live.js';
import { ALL, BALL, BALLS, FACE, FARTHEST, FINE, HALF_TURN, POCKETS, SHADERS, TRAVELS, VIEW } from './poolplan.js';
import { at, called, finely, holding, marked, off, placed, sighted, slid, stick, stroke, struck, swept, tipOf, tipped, towardOf, turned, wayOf } from './pooling.js';
import { isSame } from './offer.js';
import { spinBetween, spunBetween } from './spin.js';
import { SEES, tracing, turnsOf, uniformsOf } from './traced.js';

// All as in the app's PoolBoard.kt, which says why

const [SWING, NEAR, GONE] = [700, 26, 2];
// How wide what the cue is handled with is, in pixels of the page, but for a lesson's table alone, which nobody plays at
const beside = () => (document.body.classList.contains('alone') ? 0 : 72);

const TAKES = { ...SEES, at: 4, turn: 4, tip: 4, butt: 3, aim: 4, lines: 2, ringed: 3 };

const fromSight = ({ back, up, ahead, degrees, down, inward }, cue) => {
    const way = wayOf(cue);
    return { at: times(plus(at(cue), times(way, ahead)), 1 - inward), heading: Math.atan2(...way), pitch: Math.atan2(up, back + ahead), far: Math.hypot(back + ahead, up), degrees, down };
};

function above([wide, high], taken) {
    const scale = Math.min(high / 2 / VIEW.HALF_LONG, (wide - taken) / 2 / VIEW.HALF_WIDE);
    return { at: [0, 0], heading: 0, pitch: Math.PI / 2, far: VIEW.ABOVE, degrees: 2 * Math.atan(high / 2 / (scale * VIEW.ABOVE)) * 180 / Math.PI, down: .5 };
}

const posesBetween = (from, to, by) => ({
    at: mix(from.at, to.at, by), heading: from.heading + nearest(to.heading - from.heading) * by,
    ...Object.fromEntries(['pitch', 'far', 'degrees', 'down'].map((name) => [name, lerp(from[name], to[name], by)])),
});

/** For a picture so large, in the middle of what is left of it with so much taken off its right side. */
function cameraOf({ at: [x, y], heading, pitch, far, degrees, down }, [wide, high], taken) {
    const [sin, cos] = [Math.sin(pitch), Math.cos(pitch)];
    const [east, north] = [Math.sin(heading), Math.cos(heading)];

    return camera([x - cos * east * far, y - cos * north * far, sin * far], [x, y, 0], degrees, [wide, high], [(wide - taken) / 2, high * down], [sin * east, sin * north, cos]);
}

/** Each ball on its way from where it was, around every bend it took. */
function tablesBetween(from, to, by) {
    if (!from || (from.tick ?? 0) > (to.tick ?? 0) || by >= 1) return to;

    return {
        ...to,
        balls: to.balls.map((now) => {
            const was = from.balls.find(({ number }) => number === now.number);
            if (!was) return now;

            const stops = [{ after: 0, x: was.x, y: was.y }, ...(now.bends ?? []), { after: GLIDE, x: now.x, y: now.y }];
            const next = Math.max(stops.findIndex(({ after }) => after > by * GLIDE), 1);
            const [one, other] = [stops[next - 1], stops[next]];
            const part = clamp((by * GLIDE - one.after) / Math.max(other.after - one.after, 1), 0, 1);

            return { ...now, x: lerp(one.x, other.x, part), y: lerp(one.y, other.y, part), z: lerp(was.z ?? 0, now.z ?? 0, by), turned: spunBetween(was, now, by), spin: spinBetween(was, now, by), bends: undefined };
        }),
    };
}

function cuesBetween(from, to, by) {
    if (!from || from.seat !== to.seat || Boolean(from.fast) !== Boolean(to.fast)) return to;
    const turns = nearest(((to.toward ?? 0) - (from.toward ?? 0)) * Math.PI / HALF_TURN);
    const between = ['drawn', 'aside', 'above', 'x', 'y'].map((name) => [name, lerp(from[name] ?? 0, to[name] ?? 0, by)]);

    return { ...to, ...Object.fromEntries(between), toward: towardOf((from.toward ?? 0) * Math.PI / HALF_TURN + turns * by) };
}

// The cue and the table as their host has them, and while this seat may hold the cue, how to say so and how this page has it, from when it first holds it another way
let told;
let table;
let offer;
let held;
let toldAt = 0;
let isAbove = false;
let isDragged = false;
// How far off its line the pointer is that pushes the cue on
let drifts = 0;
let struckAt;
// The camera as it was drawn last, the one it leaves to swing to another, and since when, and one that stays where it is while the cue ball is carried
let last;
let left;
let since = 0;
let still;

const { gliding, redraw, forgetLater } = live('.pool-board canvas', draw, undefined, (canvas) => canvas.getContext('webgl', { antialias: false, depth: false }));
const way = gliding(tablesBetween);
const shown = gliding(cuesBetween, REPORTS);
const leaving = gliding((from, to, by) => lerp(from ?? to, to, by));
const picture = tracing(redraw);

const cueNow = () => held ?? told;

function swing() {
    [left, since] = [last, performance.now()];
    redraw();
}

const swungBy = () => (left ? clamp((performance.now() - since) / SWING, 0, 1) : 1);

/** Where the camera is for a picture `size` large, with so much taken off its right side. */
function poseOf(size, taken, cue) {
    const goes = isAbove ? above(size, taken) : fromSight(cue.fast ? VIEW.watching : VIEW.aiming, cue);

    return still ?? (swungBy() < 1 ? posesBetween(left, goes, eased(swungBy())) : goes);
}

const ringed = (place, radius) => (place ? [...place, radius] : [0, 0, 0]);

/** Draws it all, as the app's PoolBoard. */
function draw(gl) {
    const now = way.now();
    if (!now || !table) return;

    const cue = held ?? shown.now();
    const sinceStrike = cue.fast ? (performance.now() - (struckAt ?? 0)) / GLIDE : 1;
    const isMoving = way.isMoving() || shown.isMoving() || leaving.isMoving() || swungBy() < 1 || isDragged || (cue.fast && sinceStrike < 1);
    const [wide, high, isStill] = picture.sized(gl.canvas, isMoving, gl.canvas.clientHeight / Math.max(gl.canvas.clientWidth, 1));
    const taken = beside() * wide / Math.max(gl.canvas.clientWidth, 1);
    last = poseOf([wide, high], taken, cue);

    const aims = !cue.fast;
    const call = aims && called(now, cue);
    const ball = aims && marked(now, call);
    const away = leaving.now();
    const pulled = cue.fast ? 1 - clamp(sinceStrike, 0, 1) ** 2 : 1;
    const [tip, butt] = away < GONE ? stick(now.balls, cue, (cue.drawn ?? 0) * pulled * VIEW.DRAWS / ALL + away) : [undefined, [0, -1, 0]];
    const balls = now.inHand ? [...now.balls, { number: 0, x: cue.x, y: cue.y }] : now.balls;
    // Where it was called is still to be seen as the balls roll
    const pocket = POCKETS[aims ? call?.[1] : cue.pocket];

    picture.paint(gl, liked('pool', SHADERS), TAKES, [[[0, 0, wide, high], {
        ...uniformsOf(cameraOf(last, [wide, high], taken)),
        at: Array.from({ length: BALLS }, (_, index) => (balls[index] ? [...at(balls[index]), (balls[index].z ?? 0) / FINE + BALL, balls[index].number] : [0, 0, -9, -1])).flat(),
        turn: turnsOf(balls, BALLS),
        tip: tip ? [...tip, 1] : [0, 0, 0, -1],
        butt,
        aim: aims ? [...at(cue), ...sighted(now, cue)[0]] : [0, 0, 0, 0],
        lines: [aims && now.hasLine !== false ? 1 : 0, now.inHand === 'BEHIND_LINE' ? 1 : 0],
        ringed: [...ringed(ball && at(ball), BALL * 1.4), ...ringed(pocket?.at, (pocket?.radius ?? 0) + .007)],
    }]], isStill);
}

const otherView = () => (isAbove ? 'Cue view' : 'Top view');

/** What of the cue shows beside the table, as its style: how far the tip is from the middle of the face, in halves of that, and how far down the cue is drawn and off its line. */
const handled = ({ aside = 0, above: up = 0, drawn = 0 }) => style({ face: FACE, aside: aside / FARTHEST * FACE, above: up / FARTHEST * FACE, drawn: drawn / ALL * TRAVELS, off: drifts });

const isCentered = (cue) => !cue.aside && !cue.above;

/** Has the cue held so, which this page shows at once and tells others now and then, and once that `isDone`. */
function hold(cue, isDone = false) {
    if (!offer || cueNow().fast) return false;

    held = cue;
    document.querySelector('.pool-hand')?.setAttribute('style', handled(cue));
    document.querySelector('.pool-center')?.toggleAttribute('disabled', isCentered(cue));
    redraw();

    const now = performance.now();
    if (!isDone && now - toldAt < REPORTS) return true;
    toldAt = now;
    return offer.act({ ...offer.hold, held: cue });
}

function strike(fast, astray) {
    const cue = cueNow();
    // Too soon after it was offered
    if (!hold(struck(table, cue, fast, astray), true)) {
        held = cue;
        return;
    }

    const now = held;
    struckAt = performance.now();
    swing();
    forgetLater(() => {
        if (held === now) held = undefined;
    });
}

/**
 * The table as its pile has it, seen as the app's PoolBoard has it, where while `hold` is offered, a pointer turns the cue, carries a cue ball in hand, or calls what it
 * clicks, and beside it moves the tip on the face of the cue ball, and draws the cue back and strikes with it, all with `act`.
 */
export function poolBoard({ label, pieces: [cue, lies] }, move, act) {
    const wasStruck = Boolean(table && cueNow().fast);

    offer = move && { hold: move, act };
    // Once the host has it struck, and then again once it is anyone's turn, or in another game
    if (!move || !isSame(lies, table)) held = undefined;
    [told, table] = [cue, lies];
    const now = cueNow();
    const isStruck = Boolean(now.fast);
    if (isStruck && !wasStruck) struckAt = performance.now();
    if (last && isStruck !== wasStruck) swing();
    way.glide(lies);
    shown.glide(cue);
    leaving.glide(cue.fast ? Math.max((lies.tick ?? 0) - VIEW.LEAVES, 0) * VIEW.LEAVING : 0);
    redraw();

    return h('div', { class: 'pool-board live' },
        h('canvas', { width: picture.size[0], height: picture.size[1], role: 'img', 'aria-label': label }),
        h('div', { class: 'pool-hand', style: handled(now) },
            h('button', {
                class: 'pool-look',
                onclick: ({ currentTarget }) => {
                    isAbove = !isAbove;
                    currentTarget.textContent = otherView();
                    swing();
                },
            }, otherView()),
            move && !isStruck && [
                h('div', { class: 'pool-face', role: 'img', 'aria-label': 'Where the cue strikes the ball' }, h('i')),
                h('button', { class: 'pool-center', disabled: isCentered(now), onclick: () => hold(tipped(cueNow(), [0, 0]), true) }, 'Center'),
                h('div', { class: 'pool-stroke', role: 'img', 'aria-label': 'Draw the cue back and push it through the ball' }, h('b'), h('i')),
            ]),
    );
}

/** How far a pointer is from the edge of something round there, as it is `seen`. */
const beyond = (seen, place, radius, point) => length(minus(seen.see(place), point)) - radius * seen.scale(place);

/** The cue with what a pointer clicks there called, or as it was. */
function named(cue, seen, point) {
    const touched = (all) => all.reduce((best, each) => (each[0] < best[0] ? each : best), [NEAR]);
    const [, ball] = touched(table.balls.filter(({ number }) => table.calls?.includes(number)).map((each) => [beyond(seen, [...at(each), BALL], BALL, point), each.number]));
    const [, pocket] = touched(POCKETS.map((each, index) => [beyond(seen, [...each.at, 0], each.radius, point), index]));
    const { pocket: _, ...rest } = cue;

    if (ball !== undefined) return { ...rest, ball };
    const call = pocket !== undefined && called(table, cue);
    return call ? { ...cue, ball: call[0], pocket } : cue;
}

addEventListener('pointerdown', (down) => {
    const canvas = down.target.closest?.('.pool-board canvas');
    if (!canvas || !offer || cueNow().fast || down.button) return;

    down.preventDefault();
    const { left: x, top: y, width, height } = canvas.getBoundingClientRect();
    const point = ({ clientX, clientY }) => [clientX - x, clientY - y];
    const pose = poseOf([width, height], beside(), cueNow());
    const seen = cameraOf(pose, [width, height], beside());
    const from = at(cueNow());
    const start = point(down);
    const isOnBall = table.inHand && beyond(seen, [...from, BALL], BALL, start) < NEAR;
    const grip = minus(seen.see([...from, 0]), start);
    let toward = (cueNow().toward ?? 0) * Math.PI / HALF_TURN;
    let before;
    isDragged = true;

    follow(down, (move) => {
        if (!before && !hasMoved(down, move)) return;

        for (const each of coalesced(move)) {
            const now = point(each);
            const cue = cueNow();
            if (isOnBall) {
                still = pose;
                hold(turned(table, cue, placed(cue, holding(table, seen.onFloor(plus(now, grip))))));
            } else if (before) {
                const [time, was] = before;
                const fine = finely(length(minus(now, was)) / width * 1000 / Math.max(each.timeStamp - time, 1));
                toward += fine * (isAbove ? swept(from, seen.onFloor(was), seen.onFloor(now)) : VIEW.TURNS * (now[0] - was[0]) / width);
                hold(turned(table, cue, { ...cue, toward: towardOf(toward) }));
            }
            before = [each.timeStamp, now];
        }
    }, (up) => {
        isDragged = false;
        if (still) {
            still = undefined;
            swing();
        }
        hold(before || up.type !== 'pointerup' ? cueNow() : named(cueNow(), seen, start), true);
        redraw();
    });
});

addEventListener('pointerdown', (down) => {
    const face = down.target.closest?.('.pool-face');
    if (!face || !offer || cueNow().fast || down.button) return;

    down.preventDefault();
    const reach = face.clientWidth / 2 * FACE;
    let tip = tipOf(cueNow());
    let was = down;
    isDragged = true;
    follow(down, (move) => {
        tip = slid(tip, [(move.clientX - was.clientX) / reach, (was.clientY - move.clientY) / reach]);
        was = move;
        hold(tipped(cueNow(), tip));
    }, () => {
        isDragged = false;
        hold(cueNow(), true);
    });
});

// The cue goes where the pointer does, and strikes once that has pushed it back to the ball, or lets it go on its way there
addEventListener('pointerdown', (down) => {
    const groove = down.target.closest?.('.pool-stroke');
    if (!groove || !offer || cueNow().fast || down.button) return;

    down.preventDefault();
    const travels = groove.clientHeight * TRAVELS;
    // From where the cue was last at the ball
    let trail = [];
    let isOver = false;
    isDragged = true;

    const push = ({ timeStamp, clientX, clientY }, isLetGo = false) => {
        if (isOver) return;

        trail.push([timeStamp, clientX, clientY]);
        const [[, ...began], [, ...now]] = [trail[0], trail.at(-1)];
        const turn = trail.reduce((farthest, [, , y], index) => (y > trail[farthest][2] ? index : farthest), 0);
        const [, ...back] = trail[turn];
        const isAtBall = now[1] <= began[1];
        const fast = isAtBall || isLetGo ? stroke(began[1], back[1], now[1], -flicked(trail.slice(turn))[1]) : undefined;
        drifts = off(began, back, now, table.strays);

        isOver = isLetGo || fast !== undefined;
        if (fast !== undefined) strike(fast, drifts * VIEW.ASTRAY);
        if (isAtBall) trail = trail.slice(-1);
        if (isOver) [isDragged, drifts] = [false, 0];
        hold({ ...cueNow(), drawn: isOver ? 0 : Math.round(clamp((now[1] - began[1]) / travels * ALL, 0, ALL)) }, isOver);
    };

    push(down);
    follow(down, (move) => coalesced(move).forEach((each) => push(each)), (up) => {
        if (up.type !== 'pointerup') trail = [];
        push(up, true);
    });
});
