import { h } from './dom.js';
import { coalesced, flicked, follow, twisted } from './drag.js';
import { BEDS, DISKS, FINE } from './lanes.js';
import { camera, clamp, live, mix } from './live.js';
import { FASTEST, SLOWEST, isSame, thousandths, toward, twist } from './offer.js';
import { spinBetween, spunBetween } from './spin.js';
import { pixelsOf, tracing } from './traced.js';

// All as in the app's LaneBoard.kt, which says why, in meters to the right of the middle of a bed, along it from its near end, and up

const [SWING, JUMP] = [700, .5];
const [ASIDE, OVER_WIDE, MARGIN, HIGH] = [.133, .267, .036, 60];
const PUSHES = 500;
// In radii of a disk from its middle
const [SWATCH_EYE, SWATCH_DEGREES, SWATCH_WIDE] = [[0, -6.8, 5.44], 24, .8];
// Where the scoreboard is, in pixels of the page from the upper left, and how wide for each side at the most, of two or of more
const [BOARD_IN, OF_TWO, OF_MORE] = [8, 48, 36];
// As much taller than wide as the app's LaneBoard
const TALL = 1.9;
const RIM = [1, 1, 1, .6];

// How many numbers each uniform of the shader takes
const TAKES = { eye: 3, forward: 3, right: 3, upward: 3, focal: 1, middle: 2, at: 4, turn: 4, look: 1, isBare: 1, aimed: 4 };

const eased = (from, to, at) => {
    const by = clamp((at - from) / (to - from), 0, 1);
    return by * by * (3 - 2 * by);
};

const posed = ({ back, up, toward: ahead, degrees }, at, aside) => ({ eye: [0, at + back, up], target: [0, at + ahead, 0], degrees, aside });
const between = (from, to, by) => ({ eye: mix(from.eye, to.eye, by), target: mix(from.target, to.target, by), degrees: from.degrees + (to.degrees - from.degrees) * by, aside: from.aside + (to.aside - from.aside) * by });

/** How a bed is seen while everyone looks so far `along` it, as the app's `pose`. */
function poseOf(bed, along) {
    const { long, sight: { aiming, after, last, follows, nears } } = bed;
    const near = between(posed(aiming, 0, ASIDE), posed(after, along, ASIDE), eased(follows.starts, follows.ends, along));

    return between(near, posed(last, long, 0), eased(long - nears.starts, long - nears.ends, along));
}

const cameraOf = ({ eye, target, degrees, aside }, [wide, high]) => camera(eye, target, degrees, [wide, high], [wide * (.5 - aside), high / 2]);
const isOverSeen = ({ aside }) => aside > ASIDE / 2;

/** Where the far end is seen from over it, in the upper right corner of a picture `wide`, as `[left, top, wide, high]`, and the camera there, as the app's. */
function corner({ long, gutter, sight: { over } }, wide) {
    const across = wide * OVER_WIDE;
    const area = [wide * (1 - MARGIN) - across, wide * MARGIN, across, across * (over.back + gutter) / over.wide];
    const middle = long - over.back / 2 + gutter / 2;
    const degrees = 2 * Math.atan(area[3] / 2 / (across / over.wide * HIGH)) * 180 / Math.PI;

    return [area, camera([0, middle, HIGH], [0, middle, 0], degrees, area.slice(2), undefined, [0, 1, 0])];
}

/** How wide the scoreboard of so many `sides` is at the most, in pixels of the page, and at the most of the picture less its margins, to stay clear of the corner. */
const mostWide = (sides) => sides * (sides > 2 ? OF_MORE : OF_TWO);
const CLEAR = 1 - MARGIN - OVER_WIDE;

/** Where on the scoreboard each side's disk is, as `[left, top, wide, high]` in pixels of the page, in a picture so `wide`. */
const swatchesOf = (scores = [], wide) => scores.map((_, side) => {
    const each = Math.min(mostWide(scores.length), wide * CLEAR - 2 * BOARD_IN) / scores.length;
    return [BOARD_IN + side * each, BOARD_IN, each, each / SWATCH_WIDE];
});

/** What each side has scored, under its disk there. */
function scoresOf(scores) {
    const wide = `min(${mostWide(scores.length)}px, ${CLEAR * 100}% - ${2 * BOARD_IN}px)`;

    return h('div', { class: 'lane-scores', style: `inset: ${BOARD_IN}px auto auto ${BOARD_IN}px; width: ${wide}; padding-top: calc(${wide} / ${scores.length * SWATCH_WIDE})` }, ...scores.map((score) => h('span', {}, `${score}`)));
}

const isFar = (was, now) => Math.hypot(was.x - now.x, was.y - now.y) / FINE > JUMP;

const mixed = (from, to, by) => {
    // One taken off or put back for the next round is there at once, as all are on another bed
    if (!from || from.bed !== to.bed || from.disks.length !== to.disks.length) return to;

    return {
        ...to,
        disks: to.disks.map((now, index) => {
            const was = from.disks[index];
            if (isFar(was, now)) return now;
            const [x, y, z] = mix([was.x, was.y, was.z ?? 0], [now.x, now.y, now.z ?? 0], by);
            return { ...now, x, y, z, turned: spunBetween(was, now, by), spin: spinBetween(was, now, by) };
        }),
    };
};

// The lane as its host says it is, what this seat may push and what plays it, and the next disk put down, or let go on the lane as it was then and shown
// where it was until its host has it pushed
let said;
let offered;
let play;
let held;
let swung = 0;
// Whether a pointer holds the next disk, which is drawn with less detail, or each move would wait on all of it, and the look of every disk
let isDragged = false;
let discs = 0;

const { gliding, redraw, forgetLater } = live('.lane-board canvas', draw, undefined, (canvas) => canvas.getContext('webgl', { antialias: false, depth: false }));
const way = gliding(mixed);
// The camera's, which eases out where it swings, as the app's EaseOutCubic
const look = gliding((from, to, by, lasts) => between(from, to, lasts === SWING ? 1 - (1 - by) ** 3 : by));
const picture = tracing(redraw);

/** Where a disk lies, in meters, by its underside. */
const placed = ({ x, y, z }) => [x / FINE, y / FINE, (z ?? 0) / FINE];

/** These disks, as the uniforms have them, and where the one [aimed] is, if any: any that is not there lies far under all. */
const disksOf = (disks, aimed) => ({
    at: Array.from({ length: DISKS }, (_, index) => (disks[index] ? [...placed(disks[index]), disks[index].side] : [0, 0, -99, 0])).flat(),
    // As the shader has a quaternion, from the host's, which leads with how far it is turned
    turn: Array.from({ length: DISKS }, (_, index) => {
        const [w, x, y, z] = disks[index]?.turned ?? [1000, 0, 0, 0];
        return [x, y, z, w].map((each) => each / 1000);
    }).flat(),
    look: [discs],
    aimed: disks[aimed] ? [...placed(disks[aimed]), 1] : [0, 0, 0, -1],
});

/** Each disk where it lies, with the next where it is held. */
function lying(lane) {
    const shown = held && ((!held.letGoOn && offered) || (held.letGoOn && isSame(held.letGoOn, said))) ? held.at : undefined;

    return lane.disks.map((disk, index) => (shown && index === lane.next ? { ...disk, x: shown[0] * FINE, y: shown[1] * FINE, z: 0 } : disk));
}

/** Whether the corner over the far end of a bed shows a disk there, or its shadow, as the app's `isOver`. */
const isOver = ({ long, radius, sight: { over } }, { y }) => y / FINE > long - over.back - radius * 4;

const uniformsOf = ({ eye, forward, right, upward, focal, middle }) => ({ eye, forward, right, upward, focal: [focal], middle });

/** Draws it all, as the app's LaneBoard. */
function draw(gl) {
    const lane = way.now();
    if (!lane) return;

    const [wide, high, isStill] = picture.sized(gl.canvas, way.isMoving() || look.isMoving() || isDragged, TALL);
    const bed = BEDS[lane.bed];
    const pose = look.now();
    const all = lying(lane);
    const [over, overCamera] = corner(bed, wide);
    const unit = wide / gl.canvas.clientWidth;
    const swatches = swatchesOf(lane.scores, gl.canvas.clientWidth).map((area) => area.map((each) => each * unit));
    const swatched = swatches.length && uniformsOf(camera(SWATCH_EYE.map((each) => each * bed.radius), [0, 0, bed.tall / 2], SWATCH_DEGREES, swatches[0].slice(2)));
    const areas = [
        [[0, 0, wide, high], { ...uniformsOf(cameraOf(pose, [wide, high])), ...disksOf(all, lane.next), isBare: [0] }],
        ...(isOverSeen(pose) ? [[over, { ...uniformsOf(overCamera), ...disksOf(all.filter((disk) => isOver(bed, disk))), isBare: [0] }]] : []),
        ...swatches.map((area, side) => [area, { ...swatched, ...disksOf([{ x: 0, y: 0, side }]), isBare: [1] }]),
    ];
    if (!picture.paint(gl, bed.shader, TAKES, areas, isStill) || !isOverSeen(pose)) return;

    // A thin rim around the corner, as the app draws it
    const [left, top, across, tall] = pixelsOf(over);
    const line = Math.max(1, Math.round(unit));
    gl.enable(gl.SCISSOR_TEST);
    gl.clearColor(...RIM.map((each, index) => (index < 3 ? each * RIM[3] : each)));
    for (const box of [[left, high - top - line, across, line], [left, high - top - tall, across, line], [left, high - top - tall, line, tall], [left + across - line, high - top - tall, line, tall]]) {
        gl.scissor(...box);
        gl.clear(gl.COLOR_BUFFER_BIT);
    }
    gl.disable(gl.SCISSOR_TEST);
}

/** Where a pointer at `[x, y]` holds a disk, as the app's `Lane.Bed.holding`. */
function holding({ half, radius, limit, start, aside, clear }, [x, y]) {
    const along = clamp(y, start, limit);
    const widest = Math.min(half - radius, aside + 2 * Math.max(along - clear, 0));

    return [clamp(x, -widest, widest), along];
}

/**
 * The bed as its host says it is, seen as the app's LaneBoard has it, where while `shoot` is offered, a pointer drags this seat's next disk and lets go of it going up
 * to push it with `act`, with its twist, or else leaves it where it is.
 */
export function laneBoard({ label, pieces: [lane] }, shoot, act) {
    const along = (lane.along ?? 0) / FINE;
    const isSwung = Math.abs(along - swung) >= JUMP;

    [said, offered, play, swung] = [lane, lane.next !== undefined ? shoot : undefined, act, along];
    discs = parseFloat(getComputedStyle(document.documentElement).getPropertyValue('--discs')) || 0;
    if (held?.letGoOn && !isSame(held.letGoOn, lane)) held = undefined;
    way.glide(lane);
    look.glide(poseOf(BEDS[lane.bed], along), isSwung ? SWING : undefined);
    redraw();

    return h(
        'div',
        { class: 'lane-board live', role: 'img', 'aria-label': label },
        h('canvas', { width: picture.size[0], height: picture.size[1] }),
        lane.scores && scoresOf(lane.scores),
    );
}

addEventListener('pointerdown', (down) => {
    const canvas = down.target.closest?.('.lane-board canvas');
    const start = said?.disks[said.next];
    if (!canvas || !offered || held?.letGoOn || !start || down.button) return;

    down.preventDefault();
    const bed = BEDS[said.bed];
    const { left, top, width, height } = canvas.getBoundingClientRect();
    const point = ({ timeStamp, clientX, clientY }) => [timeStamp, clientX - left, clientY - top];
    const seen = cameraOf(look.now(), [width, height]);
    const from = held?.at ?? [start.x / FINE, start.y / FINE];
    const [fromX, fromY] = seen.see([...from, 0]);
    const trail = [point(down)];
    const floorOf = ([, x, y]) => seen.onFloor([fromX + x - trail[0][1], fromY + y - trail[0][2]]);
    let isReached = false;
    isDragged = true;

    const push = (at) => {
        const [x, y] = flicked(trail).map((each) => each / width * 1000);
        if (-y < PUSHES || -y < Math.abs(x)) return;

        const made = {
            ...offered, toward: toward(seen.along([x, y], [...at, 0])), fast: clamp(Math.round(Math.hypot(x, y)), SLOWEST, FASTEST),
            from: thousandths(at[0] + bed.half - bed.radius, 2 * (bed.half - bed.radius)), behind: thousandths(bed.limit - at[1], bed.limit - bed.start),
            twist: twist(twisted(trail, width)),
        };
        const letGo = { at, letGoOn: said };
        held = letGo;
        if (!play(made)) held = { at };
        else {
            forgetLater(() => {
                if (held === letGo) held = undefined;
            });
        }
    };

    follow(down, (move) => {
        if (isReached) return;

        for (const each of coalesced(move).map(point)) {
            trail.push(each);
            const at = floorOf(each);
            held = { at: holding(bed, at) };
            if (at[1] >= bed.limit) {
                // As an arm lets go at its reach
                [isReached, isDragged] = [true, false];
                push(held.at);
                break;
            }
        }
        redraw();
    }, (up) => {
        isDragged = false;
        redraw();
        if (isReached || up.type !== 'pointerup' || !held) return;

        trail.push(point(up));
        push(held.at);
        redraw();
    });
});
