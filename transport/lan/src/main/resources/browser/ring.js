import { h } from './dom.js';
import { follow } from './drag.js';
import { live, mix } from './live.js';
import { ALONG, AROUND, FASTEST, SLOWEST, isSame } from './offer.js';

// All as in the app's RingBoard.kt, which says why, in meters east and north of the middle of the ring, and up

const ACROSS = 1000;
const HIGH = 1400;
const REACH = 120;
const SLOP = 20;
const LAST = 90;
const FINELY = .5;
const FASTER = 1;
const SWING = 500;
const FOLLOW = 300;
const PULLS = 25;
const EDGE = .06;
const NEAR = .05;
const LEAST = 6;
const MOST = 3;
const TURNS = 6;
const SHOOTERS = 6;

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

const plus = (a, b) => a.map((each, at) => each + b[at]);
const minus = (a, b) => a.map((each, at) => each - b[at]);
const times = (a, by) => a.map((each) => each * by);
const dot = (a, b) => a.reduce((sum, each, at) => sum + each * b[at], 0);
const cross = ([ax, ay, az], [bx, by, bz]) => [ay * bz - az * by, az * bx - ax * bz, ax * by - ay * bx];
const length = (a) => Math.sqrt(dot(a, a));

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

/** Where a camera looks while nobody here aims, as the app's `Ring.look`. */
function lookOf({ marbles, shooting }, seat) {
    const lens = shooting === undefined ? LAGGING : AIMING;
    const shot = marbles.find((marble) => marble.shot && marble.seat === seat)?.shot ?? marbles.find((marble) => marble.shot)?.shot;
    const shooter = marbles.find((marble) => marble.seat !== undefined && marble.seat === (shooting ?? seat)) ?? marbles.find((marble) => shooting === undefined && marble.seat !== undefined);
    const along = shot && { at: atOf(shot), toward: shot.toward * Math.PI / 1800, lens };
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
        const view = camera(between(look, whole, by));
        return points.every((point) => view.shows([...point, 0]));
    }) ?? 1;
    return between(look, whole, pulled);
}

/** Looks from behind where a shot starts at the court, as the app's `CourtCamera`. */
function camera({ at, toward, lens: { back, up, ahead, fov } }) {
    const [x, y] = way(toward);
    const eye = [at[0] - x * back, at[1] - y * back, up];
    const forward = minus([at[0] + x * ahead, at[1] + y * ahead, 0], eye);
    const unit = times(forward, 1 / length(forward));
    const right = [y, -x, 0];
    const upward = cross(right, unit);
    const focal = HIGH / 2 / Math.tan(fov / 2 * Math.PI / 180);
    const depth = (point) => dot(minus(point, eye), unit);
    const see = (point) => {
        const from = minus(point, eye);
        return [ACROSS / 2 + focal * dot(from, right) / depth(point), HIGH / 2 - focal * dot(from, upward) / depth(point)];
    };

    return {
        eye,
        depth,
        see,
        across: 2 * Math.atan(ACROSS / 2 / focal),
        scale: (point) => focal / depth(point),
        faces: (point, out) => dot(minus(eye, point), out) > 0,
        shows: (point) => {
            const [x, y] = see(point);
            return depth(point) > NEAR && x >= ACROSS * EDGE && x <= ACROSS * (1 - EDGE) && y >= HIGH * EDGE && y <= HIGH * (1 - EDGE);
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

const { glide, gliding, picture, redraw } = live('.ring-board canvas', draw, (from, to, by) => {
    // One picked up or put down is there at once
    if (!isSame(from.marbles.map(({ seat }) => seat), to.marbles.map(({ seat }) => seat))) return to;

    return { ...to, marbles: to.marbles.map((marble, at) => {
        const [x, y] = mix([from.marbles[at].x, from.marbles[at].y], [marble.x, marble.y], by);
        return { ...marble, x, y };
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
    const { see, depth, scale, faces, outline, eye } = camera(swing.now());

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
    const marble = ({ at, radius, look }) => {
        const size = radius * 2 * scale(at) * Math.min(Math.max(least / (scale(at) * TARGET * 2), 1), MOST);
        const [x, y] = see(at);
        const [groundX, groundY] = see([at[0], at[1], 0]);
        const squash = Math.min(Math.max(eye[2] / length(minus(at, eye)), .1), 1);
        const shade = pen.createRadialGradient(0, 0, 0, 0, 0, size * .62);
        shade.addColorStop(0, SHADE);
        shade.addColorStop(1, 'transparent');

        pen.save();
        pen.translate(groundX + size * .3, groundY);
        pen.scale(1, squash);
        pen.fillStyle = shade;
        pen.beginPath();
        pen.arc(0, 0, size * .62, 0, 2 * Math.PI);
        pen.fill();
        pen.restore();

        const sheet = picture('ringmarbles');
        if (sheet) pen.drawImage(sheet, look * sheet.height, 0, sheet.height, sheet.height, x - size / 2, y - size / 2, size, size);
    };

    pen.fillStyle = SAND;
    pen.fillRect(0, 0, ACROSS, HIGH);
    fill([flat(-COURT, -COURT), flat(COURT, -COURT), flat(COURT, COURT), flat(-COURT, COURT)], PAINT);
    fill(RIM, CREAM);
    for (const y of [-RING, RING]) fill([flat(-COURT, y - LINE / 2), flat(COURT, y - LINE / 2), flat(COURT, y + LINE / 2), flat(-COURT, y + LINE / 2)], CREAM);

    const sides = [[0, 1, 0], [1, 0, 0], [0, -1, 0], [-1, 0, 0]];
    const isNear = (out) => faces(times(out, COURT), out);
    const placed = [
        ...ring.marbles.filter((each) => !aim || each.seat !== seat).map((each) => [atOf(each), each.seat, each.number]),
        ...(aim ? [[aim.at, seat]] : []),
    ];
    const lying = placed.map(([at, owner, number = 0]) => {
        const radius = owner === undefined ? TARGET : SHOOTER;
        return { at: [...at, radius], radius, look: owner === undefined ? number % TURNS : TURNS + owner % SHOOTERS };
    });

    sides.filter((out) => !isNear(out)).forEach(border);
    lying.sort((a, b) => depth(b.at) - depth(a.at)).forEach(marble);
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
    const view = camera(swing.now());
    const [, startX, startY] = point(down);
    const [x, y] = view.see([...aim.at, SHOOTER]);
    const onShooter = Math.hypot(startX - x, startY - y) < REACH;
    const trail = [point(down)];
    // Which way a pointer on the shooter went, once it clearly went somewhere: sideways slides it, and only up flicks it
    let going;

    isFollowing = true;
    follow(down, (move) => {
        // A browser tells of several at once
        const all = move.getCoalescedEvents?.() ?? [];
        for (const each of (all.length ? all : [move]).map(point)) {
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
                const [, thenX] = trail.find(([time]) => each[0] - time < LAST);
                const fast = Math.abs(each[1] - thenX) / ACROSS * 1000 / LAST;
                aim = { ...aim, toward: aim.toward - movedX / ACROSS * view.across * (FINELY + FASTER * fast) };
            }
        }
        swing.glide(lookNow(court), 0);
        redraw();
    }, (up) => {
        isFollowing = false;
        if (up.type !== 'pointerup' || !going || -going[1] < Math.abs(going[0]) || !shoot || !onshoot) return;

        trail.push(point(up));
        const [until, , endY] = trail.at(-1);
        const [from, , fromY] = trail.find(([time]) => until - time < LAST);
        const fast = Math.round((fromY - endY) * 1000 / Math.max(until - from, 12));
        if (fast < SLOWEST) return;

        onshoot({ ...shoot, toward: ((Math.round(aim.toward * 1800 / Math.PI) % AROUND) + AROUND) % AROUND, fast: Math.min(fast, FASTEST), ...(aim.from !== undefined && { from: Math.round(aim.from) % ALONG }) });
    });
});
