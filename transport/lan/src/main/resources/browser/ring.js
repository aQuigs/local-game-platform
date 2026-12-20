import { h } from './dom.js';
import { FLICK_END, coalesced, flicked, follow } from './drag.js';
import { RING_LOOKS } from './glass.js';
import { camera, clamp, length, live, minus, mix, plus, shadow, times } from './live.js';
import { marblesDrawn } from './marbles.js';
import { ALONG, FASTEST, SLOWEST, isSame, toward } from './offer.js';
import { spinBetween, spunBetween } from './spin.js';

// All as in the app's RingBoard.kt, which says why, in meters east and north of the middle of the ring, and up

const ACROSS = 1000;
const HIGH = 1400;
const REACH = 120;
const SLOP = 20;
const FINELY = .5;
const FASTER = 1;
const SWING = 500;
const FOLLOW = 300;
const PULLS = 25;
const EDGE = .06;
const NEAR = .05;
const LEAST = 6;
const MOST = 3;

const BORDER = .038;
const WIDE = .089;
const LINE = .012;

// As in Ring.kt
const RING = 1.524;
const COURT = 1.8288;
const TARGET = .0079375;
const SHOOTER = .009525;
const FINE = 10000;

const SAND = '#d9c9a6';
const PAINT = '#86c9e6';
const CREAM = '#f1e7a8';
const WOOD = ['#8a3330', '#6e2724', '#5a1f1d'];
const SHADE = 'rgb(32 48 64 / .33)';

const AIMING = { back: 2.5, up: .9, ahead: .8, fov: 12 };
const LAGGING = { back: 2.5, up: .9, ahead: 1, fov: 14 };
const OVERALL = { back: 4.5, up: 7.8, ahead: 0, fov: 60 };

const way = (toward) => [Math.sin(toward), Math.cos(toward)];
const towardOf = (from, to) => Math.atan2(to[0] - from[0], to[1] - from[1]);
const atOf = ({ x, y }) => [x / FINE, y / FINE];
// Once `from` is made whole, as it is when the shot is sent, as the app's `spot`
const spot = (from) => times(way(Math.round(from) * 2 * Math.PI / ALONG), RING + SHOOTER);

/** The marble that is no one's in the ring nearest `at`, or else the middle. */
function nearest(marbles, at) {
    const inRing = marbles.filter(({ seat }) => seat === undefined).map(atOf).filter((each) => length(each) < RING);

    return inRing.reduce((best, each) => (best && length(minus(best, at)) <= length(minus(each, at)) ? best : each), undefined) ?? [0, 0];
}

// How far up and back the camera has pulled to keep what a shot set rolling in sight, held until the shot is seen, as the app's `Pulled`
let pulled = 0;

// Which way the last shot from here was aimed, whatever way it went
let aimed;

/** Where a camera looks while nobody here aims, as the app's `Ring.look`. */
function lookOf({ marbles, shooting }, seat) {
    const lens = shooting === undefined ? LAGGING : AIMING;
    const own = marbles.find((marble) => marble.shot && marble.seat === seat)?.shot;
    const shot = own ?? marbles.find((marble) => marble.shot)?.shot;
    const shooter = marbles.find((marble) => marble.seat !== undefined && marble.seat === (shooting ?? seat)) ?? marbles.find((marble) => shooting === undefined && marble.seat !== undefined);
    const along = shot && { at: atOf(shot), toward: (own && aimed) ?? shot.toward * Math.PI / 1800, lens };
    const rolling = marbles.filter(({ isRolling }) => isRolling).map(atOf);

    if (along && shooting === undefined) return framing(along, marbles.filter((marble) => marble.shot).flatMap((marble) => [atOf(marble), [atOf(marble)[0], RING]]));
    if (along) return framing(along, rolling);
    if (!shooter) return { at: spot(ALONG / 2), toward: 0, lens };
    if (shooting === undefined) return { at: atOf(shooter), toward: 0, lens };
    return { at: atOf(shooter), toward: towardOf(atOf(shooter), nearest(marbles, atOf(shooter))), lens };
}

/** Where a seat starts to aim `shoot`, as the app's `Ring.aim`. */
function aimOf({ marbles, shooting }, seat, shoot) {
    const own = marbles.find((marble) => marble.seat === seat);
    const at = own && atOf(own);

    if (shoot.from !== undefined || !at) return { at: spot(ALONG / 2), toward: 0, from: ALONG / 2 };
    return { at, toward: shooting === undefined ? 0 : towardOf(at, nearest(marbles, at)) };
}

/** This look, pulled as little farther up and back toward the middle as shows all of `points` clear of the edges, up to the whole court, and no less than it was, as the app's `framing`. */
function framing(look, points) {
    const whole = { at: [0, 0], toward: look.toward, lens: OVERALL };
    const pulls = [...Array(PULLS + 1).keys()].map((pull) => pull / PULLS);

    pulled = pulls.filter((by) => by >= pulled).find((by) => {
        const view = courtCamera(between(look, whole, by));
        return points.every((point) => view.shows([...point, 0]));
    }) ?? 1;
    return between(look, whole, pulled);
}

/** Looks from behind where a shot starts at the court, as the app's `Sight.camera`, with its `shows` and `outline`. */
function courtCamera({ at, toward, lens: { back, up, ahead, fov } }) {
    const [x, y] = way(toward);
    const seen = camera([at[0] - x * back, at[1] - y * back, up], [at[0] + x * ahead, at[1] + y * ahead, 0], fov, [ACROSS, HIGH]);
    const { depth, see } = seen;

    return {
        ...seen,
        shows: (point, clear = EDGE) => {
            const [across, down] = see(point);
            return depth(point) > NEAR && across >= ACROSS * clear && across <= ACROSS * (1 - clear) && down >= HIGH * clear && down <= HIGH * (1 - clear);
        },

        /** Which way over the court a pointer goes that is seen to go `[x, y]` from `at`, as the app's `along`. */
        along([x, y], at) {
            const from = see(at);
            const [[eastX, eastY], [northX, northY]] = [[.001, 0, 0], [0, .001, 0]].map((way) => minus(see(plus(at, way)), from));
            const over = eastX * northY - eastY * northX;
            return Math.atan2((x * northY - y * northX) / over, (eastX * y - eastY * x) / over);
        },

        /** Of a flat shape, what is in front of the camera, as it is seen. */
        outline(points) {
            const kept = points.flatMap((one, index) => {
                const next = points[(index + 1) % points.length];
                const [near, nextNear] = [one, next].map((each) => depth(each) - NEAR);
                return [...(near >= 0 ? [one] : []), ...(near >= 0 !== nextNear >= 0 ? [plus(one, times(minus(next, one), near / (near - nextNear)))] : [])];
            });
            if (kept.length < 3) return undefined;

            const path = new Path2D();
            for (const point of kept) path.lineTo(...see(point));
            path.closePath();
            return path;
        },
    };
}

const turnOf = (from, to) => ((to - from) % (2 * Math.PI) + 3 * Math.PI) % (2 * Math.PI) - Math.PI;

/** So far from one look to another, as the app's `between` of two. */
const between = (from, to, by) => ({
    at: mix(from.at, to.at, by),
    toward: from.toward + turnOf(from.toward, to.toward) * by,
    lens: Object.fromEntries(Object.keys(to.lens).map((key) => [key, from.lens[key] + (to.lens[key] - from.lens[key]) * by])),
});

const { glide, gliding, redraw } = live('.ring-board canvas', draw, (from, to, by) => {
    // One picked up or put down is there at once
    if (!isSame(from.marbles.map(({ seat }) => seat), to.marbles.map(({ seat }) => seat))) return to;

    return { ...to, marbles: to.marbles.map((marble, at) => {
        const was = from.marbles[at];
        const [x, y] = mix([was.x, was.y], [marble.x, marble.y], by);
        return { ...marble, x, y, turned: spunBetween(was, marble, by), spin: spinBetween(was, marble, by) };
    }) };
});

// The camera's look, which eases out as the app's EaseOutCubic
const swing = gliding((from, to, by) => between(from, to, 1 - (1 - by) ** 3));

// The court as last shown, what this browser's seat may shoot, how it aims it, what that aim was made for, and what makes the shot
let court;
let seat;
let shoot;
let aim;
let aimedFor;
let onshoot;
let isFollowing = false;

const lookNow = (ring) => (aim ? { at: aim.at, toward: aim.toward, lens: ring.shooting === undefined ? LAGGING : AIMING } : lookOf(ring, seat));

const flat = (x, y) => [x, y, 0];

// The ring's line, as many points around it as make it look round
const RIM = [...Array(180).keys()].map((at) => flat(...times(way(at * 2 * Math.PI / 180), RING)));

function draw(pen, ring) {
    const { see, depth, scale, shows, faces, outline, flatness, straightOn } = courtCamera(swing.now());

    const fill = (points, ink) => {
        const path = outline(points);
        if (!path) return;
        pen.fillStyle = ink;
        pen.fill(path);
    };

    /** A length of the border along the side of the court that is `out` that way, as the app's. */
    const border = (out) => {
        const along = times([-out[1], out[0], 0], COURT + WIDE);
        const corner = (far, end, up) => plus(plus(times(out, far), times(along, end)), [0, 0, up]);
        const face = (far, up, otherFar, otherUp) => [corner(far, -1, up), corner(far, 1, up), corner(otherFar, 1, otherUp), corner(otherFar, -1, otherUp)];

        if (faces(times(out, COURT + WIDE), out)) fill(face(COURT + WIDE, 0, COURT + WIDE, BORDER), WOOD[2]);
        else fill(face(COURT, 0, COURT, BORDER), WOOD[1]);
        fill(face(COURT, BORDER, COURT + WIDE, BORDER), WOOD[0]);
    };

    // As the app's LEAST, in pixels of the page
    const least = LEAST * ACROSS / (pen.canvas.clientWidth || ACROSS);
    pen.fillStyle = SAND;
    pen.fillRect(0, 0, ACROSS, HIGH);
    fill([flat(-COURT, -COURT), flat(COURT, -COURT), flat(COURT, COURT), flat(-COURT, COURT)], PAINT);
    fill(RIM, CREAM);
    for (const y of [-RING, RING]) fill([flat(-COURT, y - LINE / 2), flat(COURT, y - LINE / 2), flat(COURT, y + LINE / 2), flat(-COURT, y + LINE / 2)], CREAM);

    const sides = [[0, 1, 0], [1, 0, 0], [0, -1, 0], [-1, 0, 0]];
    const isNear = (out) => faces(times(out, COURT), out);
    const isAimed = (each) => aim && each.seat === seat;
    const placed = [
        ...ring.marbles.filter((each) => !isAimed(each)).map((each) => [atOf(each), each]),
        ...(aim ? [[aim.at, ring.marbles.find(isAimed) ?? { seat }]] : []),
    ];
    // Each in the picture as large as it is drawn, from the farthest to the nearest
    const lying = placed.map(([place, spun]) => {
        const isShooter = spun.seat !== undefined;
        const size = isShooter ? SHOOTER : TARGET;
        const at = [...place, size];

        return { at, spun, seen: straightOn(at), look: RING_LOOKS[isShooter ? 1 + spun.seat % (RING_LOOKS.length - 1) : 0], radius: size * scale(at) * clamp(least / (scale(at) * TARGET * 2), 1, MOST) };
    }).filter(({ at }) => shows(at, -EDGE)).sort((a, b) => depth(b.at) - depth(a.at));
    const putMarble = marblesDrawn(lying, redraw);
    const marble = (each) => {
        const { at, radius } = each;
        const [groundX, groundY] = see([at[0], at[1], 0]);
        shadow(pen, [groundX + radius * .6, groundY], radius * 2.48, flatness(at), SHADE);
        putMarble(pen, each, see(at));
    };

    sides.filter((out) => !isNear(out)).forEach(border);
    lying.forEach(marble);
    sides.filter(isNear).forEach(border);
}

/**
 * The court as `seat` sees it, from behind its shooter along its aim while it may shoot, or else along a shot that is rolling or behind whoever
 * shoots next, as the app's RingBoard: dragging the court turns the aim, dragging the shooter along the line slides it, and a flick up from it shoots.
 */
export function ringBoard({ label, pieces: [ring] }, near, offered, play) {
    const key = [near, offered, ring.marbles.find((marble) => marble.seat === near)];

    seat = near;
    shoot = offered;
    onshoot = play;
    if (!isSame(key, aimedFor)) [aim, aimedFor] = [offered && aimOf(ring, near, offered), key];
    const isRolling = ring.marbles.some((marble) => marble.isRolling);
    if (!ring.marbles.some((marble) => marble.shot)) pulled = 0;
    // It keeps up with a finger, and soon with what rolls
    court = ring;
    swing.glide(lookNow(ring), isFollowing ? 0 : isRolling ? FOLLOW : SWING);
    glide(ring);

    return h('div', { class: 'ring-board live', role: 'img', 'aria-label': label }, h('canvas', { width: ACROSS, height: HIGH }));
}

addEventListener('pointerdown', (down) => {
    const canvas = down.target.closest?.('.ring-board canvas');
    if (!canvas || !aim) return;

    down.preventDefault();
    const { left, top, width } = canvas.getBoundingClientRect();
    const point = ({ timeStamp, clientX, clientY }) => [timeStamp, (clientX - left) * ACROSS / width, (clientY - top) * ACROSS / width];
    const view = courtCamera(swing.now());
    const [, startX, startY] = point(down);
    const [x, y] = view.see([...aim.at, SHOOTER]);
    const onShooter = Math.hypot(startX - x, startY - y) < REACH;
    const trail = [point(down)];
    // Which way a pointer on the shooter went, once it clearly went somewhere: sideways slides it, and only up flicks it
    let going;

    isFollowing = true;
    follow(down, (move) => {
        for (const each of coalesced(move).map(point)) {
            const movedX = each[1] - trail.at(-1)[1];
            trail.push(each);

            if (onShooter) {
                const went = [each[1] - startX, each[2] - startY];
                going ??= Math.hypot(...went) > SLOP ? went : undefined;
                if (going && Math.abs(going[0]) > Math.abs(going[1]) && aim.from !== undefined) {
                    // Right along the line is counterclockwise where its player stands, and it is made whole only as the shot is, as in the app,
                    // so that a slow drag still adds up
                    const from = ((aim.from - movedX / view.scale([...aim.at, 0]) / (2 * Math.PI * (RING + SHOOTER)) * ALONG) % ALONG + ALONG) % ALONG;
                    aim = { at: spot(from), toward: towardOf(spot(from), [0, 0]), from };
                }
            } else {
                // Over the last moment rather than one step, which a busy page may deliver all at once, as the app has it
                const [, thenX] = trail.find(([time]) => each[0] - time < FLICK_END);
                const fast = Math.abs(each[1] - thenX) / ACROSS * 1000 / FLICK_END;
                aim = { ...aim, toward: aim.toward - movedX / ACROSS * view.across * (FINELY + FASTER * fast) };
            }
        }
        swing.glide(lookNow(court), 0);
        redraw();
    }, (up) => {
        isFollowing = false;
        if (up.type !== 'pointerup' || !going || -going[1] < Math.abs(going[0]) || !shoot || !onshoot) return;

        trail.push(point(up));
        const flick = flicked(trail);
        if (-flick[1] < SLOWEST) return;

        aimed = aim.toward;
        // As seen once it has swung around to the aim, so that straight up is always along that
        onshoot({ ...shoot, toward: toward(courtCamera(lookNow(court)).along(flick, [...aim.at, 0])), fast: Math.min(Math.round(Math.hypot(...flick)), FASTEST), ...(aim.from !== undefined && { from: Math.round(aim.from) % ALONG }) });
    });
});
