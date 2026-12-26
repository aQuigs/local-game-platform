import { h, style } from './dom.js';
import { coalesced, flicked, follow, hasMoved } from './drag.js';
import { GLIDE, REPORTS, camera, clamp, eased, length, lerp, live, minus, mix, nearest, plus, times } from './live.js';
import { ALL, CUE, HALF_TURN } from './cueplan.js';
import { at, finely, off, placed, stroke, swept, towardOf, wayOf } from './cueing.js';
import { isSame } from './offer.js';
import { SEES, tracing, uniformsOf } from './traced.js';

// All as in the app's CueBoard.kt, which says why, with a look for each kind of thing that a cue is used on, as its CueLook

const [SWING, GONE] = [700, 2];
/** How near something still counts as clicked, in pixels of the page. */
export const NEAR = 26;
// How wide what the cue is handled with is, in pixels of the page, but for a lesson's table alone, which nobody plays at
const taking = () => (document.body.classList.contains('alone') ? 0 : 72);

const TAKES = { ...SEES, at: 4, tip: 4, butt: 3, aim: 4 };

/** As a place there is looked at that `way`. */
export const toward = ({ back, up, ahead, degrees, down }, place, way) => ({ at: place, heading: Math.atan2(...way), pitch: Math.atan2(up, back + ahead), far: Math.hypot(back + ahead, up), degrees, down });

/** As it is looked at along the way of the cue. */
export const along = (sight, cue) => toward(sight, times(plus(at(cue), times(wayOf(cue), sight.ahead)), 1 - sight.inward), wayOf(cue));

function above([wide, high], taken, heading) {
    const { WIDE, LONG, HIGH } = look.ABOVE;
    const scale = Math.min(high / 2 / LONG, (wide - taken) / 2 / WIDE);
    return { at: [0, 0], heading, pitch: Math.PI / 2, far: HIGH, degrees: 2 * Math.atan(high / 2 / (scale * HIGH)) * 180 / Math.PI, down: .5 };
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

/** Where something is `by` so much of the time between two views, on its way from where it `was` to where it is `now`, around every bend it took. */
export function onTheWay(was, now, by) {
    const stops = [{ after: 0, x: was.x, y: was.y }, ...(now.bends ?? []), { after: GLIDE, x: now.x, y: now.y }];
    const next = Math.max(stops.findIndex(({ after }) => after > by * GLIDE), 1);
    const [one, other] = [stops[next - 1], stops[next]];
    const part = clamp((by * GLIDE - one.after) / Math.max(other.after - one.after, 1), 0, 1);

    return { x: lerp(one.x, other.x, part), y: lerp(one.y, other.y, part), z: lerp(was.z ?? 0, now.z ?? 0, by), bends: undefined };
}

function cuesBetween(from, to, by) {
    if (!from || from.seat !== to.seat || Boolean(from.fast) !== Boolean(to.fast)) return to;
    const turns = nearest(((to.toward ?? 0) - (from.toward ?? 0)) * Math.PI / HALF_TURN);
    const between = ['drawn', 'aside', 'above', 'x', 'y'].map((name) => [name, lerp(from[name] ?? 0, to[name] ?? 0, by)]);

    return { ...to, ...Object.fromEntries(between), toward: towardOf((from.toward ?? 0) * Math.PI / HALF_TURN + turns * by) };
}

// How what it is used on is shown, that and the cue as their host has them, and while this seat may hold the cue, how to say so and how this page has it, from when it first holds it another way
let look;
let told;
let table;
let seat;
let offer;
let held;
let toldAt = 0;
let isAbove;
let isDragged = false;
// How far off its line the pointer is that pushes the cue on
let drifts = 0;
let struckAt;
// The camera as it was drawn last, the one it leaves to swing to another, and since when, and one that stays where it is while what the cue strikes is carried
let last;
let left;
let since = 0;
let still;

const { gliding, redraw, forgetLater } = live('.cue-board canvas', draw, undefined, (canvas) => canvas.getContext('webgl', { antialias: false, depth: false }));
const way = gliding((from, to, by) => (from?.type !== to.type || (from.tick ?? 0) > (to.tick ?? 0) || by >= 1 ? to : look.between(from, to, by)));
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
    const goes = isAbove ? above(size, taken, look.heading(table, cue, seat)) : cue.fast ? look.watching(table, cue) : along(look.aiming, cue);

    return still ?? (swungBy() < 1 ? posesBetween(left, goes, eased(swungBy())) : goes);
}

/** Draws it all, as the app's Shooting. */
function draw(gl) {
    const now = way.now();
    if (!now || !table) return;

    const cue = held ?? shown.now();
    const sinceStrike = cue.fast ? (performance.now() - (struckAt ?? 0)) / GLIDE : 1;
    const isMoving = way.isMoving() || shown.isMoving() || leaving.isMoving() || swungBy() < 1 || isDragged || (cue.fast && sinceStrike < 1);
    const [wide, high, isStill] = picture.sized(gl.canvas, isMoving, gl.canvas.clientHeight / Math.max(gl.canvas.clientWidth, 1));
    const taken = taking() * wide / Math.max(gl.canvas.clientWidth, 1);
    last = poseOf([wide, high], taken, cue);

    const aims = !cue.fast;
    const away = leaving.now();
    const pulled = cue.fast ? 1 - clamp(sinceStrike, 0, 1) ** 2 : 1;
    const [tip, butt] = away < GONE ? look.stick(now, cue, (cue.drawn ?? 0) * pulled * CUE.DRAWS / ALL + away) : [undefined, [0, -1, 0]];

    picture.paint(gl, look.SHADER, { ...TAKES, ...look.TAKES }, [[[0, 0, wide, high], {
        ...uniformsOf(cameraOf(last, [wide, high], taken)),
        tip: tip ? [...tip, 1] : [0, 0, 0, -1],
        butt,
        aim: aims ? [...at(cue), ...look.sighted(now, cue)[0]] : [0, 0, 0, 0],
        ...look.shows(now, cue, aims && now.hasLine !== false),
    }]], isStill);
}

const otherView = () => (isAbove ? 'Cue view' : 'Top view');

/** What of the cue shows beside the table, as its style: how far down it is drawn and off its line, and what else there is to handle. */
const handled = (cue) => style({ drawn: (cue.drawn ?? 0) / ALL * CUE.TRAVELS, off: drifts, ...look.handled?.(cue) });

/** Has the cue held so, which this page shows at once and tells others now and then, and once that `isDone`, but not one that nobody here may hold. */
export function hold(cue, isDone = false) {
    if (!offer || cueNow().fast) return false;

    held = cue;
    document.querySelector('.cue-hand')?.setAttribute('style', handled(cue));
    look.onHeld?.(cue);
    redraw();

    const now = performance.now();
    if (!isDone && now - toldAt < REPORTS) return true;
    toldAt = now;
    return offer.act({ ...offer.hold, held: cue });
}

function strike(fast, astray) {
    const cue = cueNow();
    // Too soon after it was offered
    if (!hold(look.struck(table, cue, fast, astray), true)) {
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

/** The cue as it is held on this page, unless it has struck or nobody here may hold it. */
export const heldCue = () => (offer && !cueNow().fast ? cueNow() : undefined);

/** Drawn at its best again only once a pointer that has the cue lets go. */
export function dragged(is) {
    isDragged = is;
}

/**
 * What a cue is used on as its pile has it, shown as `as` has it and as the app's Shooting does, from the seat `here`, where while `move`, which holds the cue, is offered, a
 * pointer turns that, carries what it strikes where that may be put down, or names what it clicks, and beside it draws the cue back and strikes with it, all with `act`. What is told `beside` it is over that.
 */
export function cueBoard(as, { label, pieces: [cue, lies] }, here, move, act, beside) {
    const wasStruck = Boolean(table && cueNow().fast);
    isAbove ??= as.pictured !== undefined && document.body.classList.contains('alone');

    offer = move && { hold: move, act };
    // Once the host has it struck, and then again once it is anyone's turn, or in another game
    if (!move || !isSame(lies, table)) held = undefined;
    [look, seat, told, table] = [as, here, cue, lies];
    const now = cueNow();
    const isStruck = Boolean(now.fast);
    if (isStruck && !wasStruck) struckAt = performance.now();
    if (last && isStruck !== wasStruck) swing();
    way.glide(lies);
    shown.glide(cue);
    leaving.glide(cue.fast ? Math.max((lies.tick ?? 0) - CUE.LEAVES, 0) * CUE.LEAVING : 0);
    redraw();

    return h('div', { class: 'cue-board live', style: as.pictured && style({ pictured: as.pictured }) },
        h('canvas', { width: picture.size[0], height: picture.size[1], role: 'img', 'aria-label': label }),
        h('div', { class: 'cue-hand', style: handled(now) },
            h('button', {
                class: 'cue-look',
                onclick: ({ currentTarget }) => {
                    isAbove = !isAbove;
                    currentTarget.textContent = otherView();
                    swing();
                },
            }, otherView()),
            beside,
            move && !isStruck && h('div', { class: 'cue-held' },
                look.handles?.(now),
                h('div', { class: 'cue-stroke', role: 'img', 'aria-label': 'Draw the cue back and push it through' }, h('b', look.struckAs ?? {}), h('i')),
            )),
    );
}

/** How far a pointer is from the edge of something round there, as it is `seen`. */
export const beyond = (seen, place, radius, point) => length(minus(seen.see(place), point)) - radius * seen.scale(place);

addEventListener('pointerdown', (down) => {
    const canvas = down.target.closest?.('.cue-board canvas');
    if (!canvas || !offer || cueNow().fast || down.button) return;

    down.preventDefault();
    const { left: x, top: y, width, height } = canvas.getBoundingClientRect();
    const point = ({ clientX, clientY }) => [clientX - x, clientY - y];
    const pose = poseOf([width, height], taking(), cueNow());
    const seen = cameraOf(pose, [width, height], taking());
    const from = at(cueNow());
    const start = point(down);
    const isOnStruck = look.isInHand(table) && beyond(seen, [...from, look.RADIUS], look.RADIUS, start) < NEAR;
    const grip = minus(seen.see([...from, 0]), start);
    let toward = (cueNow().toward ?? 0) * Math.PI / HALF_TURN;
    let before;
    isDragged = true;

    follow(down, (move) => {
        if (!before && !hasMoved(down, move)) return;

        for (const each of coalesced(move)) {
            const now = point(each);
            const cue = cueNow();
            if (isOnStruck) {
                still = pose;
                hold(look.turned(table, cue, placed(cue, look.holding(table, seen.onFloor(plus(now, grip))))));
            } else if (before) {
                const [time, was] = before;
                const fine = finely(length(minus(now, was)) / width * 1000 / Math.max(each.timeStamp - time, 1));
                toward += fine * (isAbove ? swept(from, seen.onFloor(was), seen.onFloor(now)) : CUE.TURNS * (now[0] - was[0]) / width);
                hold(look.turned(table, cue, { ...cue, toward: towardOf(toward) }));
            }
            before = [each.timeStamp, now];
        }
    }, (up) => {
        isDragged = false;
        if (still) {
            still = undefined;
            swing();
        }
        hold(before || up.type !== 'pointerup' ? cueNow() : (look.named?.(table, cueNow(), seen, start) ?? cueNow()), true);
        redraw();
    });
});

// The cue goes where the pointer does, and strikes once that has pushed it back to what it strikes, or lets it go on its way there
addEventListener('pointerdown', (down) => {
    const groove = down.target.closest?.('.cue-stroke');
    if (!groove || !offer || cueNow().fast || down.button) return;

    down.preventDefault();
    const travels = groove.clientHeight * CUE.TRAVELS;
    // From where the cue last was at what it strikes
    let trail = [];
    let isOver = false;
    isDragged = true;

    const push = ({ timeStamp, clientX, clientY }, isLetGo = false) => {
        if (isOver) return;

        trail.push([timeStamp, clientX, clientY]);
        const [[, ...began], [, ...now]] = [trail[0], trail.at(-1)];
        const turn = trail.reduce((farthest, [, , y], index) => (y > trail[farthest][2] ? index : farthest), 0);
        const [, ...back] = trail[turn];
        const isAtRest = now[1] <= began[1];
        const fast = isAtRest || isLetGo ? stroke(began[1], back[1], now[1], -flicked(trail.slice(turn))[1]) : undefined;
        drifts = off(began, back, now, table.strays);

        isOver = isLetGo || fast !== undefined;
        if (fast !== undefined) strike(fast, drifts * CUE.ASTRAY);
        if (isAtRest) trail = trail.slice(-1);
        if (isOver) [isDragged, drifts] = [false, 0];
        hold({ ...cueNow(), drawn: isOver ? 0 : Math.round(clamp((now[1] - began[1]) / travels * ALL, 0, ALL)) }, isOver);
    };

    push(down);
    follow(down, (move) => coalesced(move).forEach((each) => push(each)), (up) => {
        if (up.type !== 'pointerup') trail = [];
        push(up, true);
    });
});
