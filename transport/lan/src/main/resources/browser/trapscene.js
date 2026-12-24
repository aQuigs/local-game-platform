import { clamp, lerp, minus, plus, times } from './live.js';
import { PLAN } from './contraptionplan.js';

// Where every part of the trap is at one moment and from where it is looked at, all as in the app's TrapScene.kt, which says why: in centimeters to the right,
// up and near from the far left corner of the board, with how far a part is tipped and leans in radians. Parts go by their numbers

const { loose, rests, stands, turns, views } = PLAN;

export const CRANK = 'CRANK';
export const PARTS = 24;
const [FINE, FRAMES] = [1000, 30];
const TURN = 2 * Math.PI;

// How far the crank has gone, in degrees, when its lug meets the lever and begins to pull the stop sign back, and as it lets that go
export const [HEAVY, SNAPS] = [500, 540];

const [SIGN, BOOT, BUCKET, MARBLE, HAND, SECOND, BOARD, DIVER, POST, CAGE] = [6, 8, 10, 11, 15, 18, 19, 20, 23, 24];
const MOVES = { SIGN, BOOT, BUCKET, MARBLE, SECOND_MARBLE: SECOND, BOARD, DIVER, CAGE };
const [TIP, LEAN] = [3, 4];

// How far the hand is under the plate that it knocks, how many frames it falls for, and how far, how quickly and how long the post shakes as the diver lands
const [LIFTS, FALLS] = [.4, 8];
const [SHAKES, QUICK, FADES] = [.012, .5, .05];

// How many degrees the camera sees from top to bottom, how much room is left over and under what is in sight, and how far up the middle of that is
const [FOV, ROOM, MIDDLE] = [32, 1.35, .43];
const HALF = Math.tan(FOV * Math.PI / 360);

/** How far along the last of the crank's way, on which it pulls the stop sign back, it is. */
export const wind = (turned) => clamp((turned - HEAVY) / (SNAPS - HEAVY), 0, 1);

/** Where a loose piece is as it lies so, by the two numbers of that in whole ones. */
export const lying = ({ at, along, aside }, [a, b]) => at.map((each, k) => each + along[k] * a + (aside?.[k] ?? 0) * b);

/** Where the marble in the bucket is, which keeps to its lowest side as that tips. */
const inBucket = ([right, up, near, tip]) => [right, up + .4 * Math.cos(tip) - .4 * Math.sin(clamp(tip, 0, 1.6)), near - .4 * Math.sin(tip), 0, 0];

/** Where a part is so many frames into its way, which stays as in its first before that and in its last after it. */
export function along(way, frame) {
    const at = clamp(frame, 0, way.frames - 1);
    const [before, by] = [Math.floor(at), at % 1];
    const one = (numbers) => lerp(...[before, before + 1].map((each) => numbers[Math.min(each, numbers.length - 1)]), by);

    return [one(way.right) / 100, one(way.up) / 100, one(way.near) / 100, one(way.tip) / FINE, one(way.lean) / FINE];
}

/** How many frames it takes to go off. */
export const lasts = ({ ways }) => Math.max(...Object.values(ways).map(({ from, frames }) => from + frames));

/** How fast what rolls on something goes, in centimeters a second. */
export const rolling = ({ ways }, frame) => Math.max(...Object.values(ways).map((way) => {
    const [first, last] = way.rolls ?? [];
    const at = frame - way.from;

    return at >= first + 1 && at <= last ? Math.hypot(...minus(along(way, at).slice(0, 3), along(way, at - 1).slice(0, 3))) * FRAMES : 0;
}));

/**
 * Where each part is, by its number, and how those that are turned level are: as its crank is `turned` so many degrees, its loose pieces in place `lies` so and each `sways` a little,
 * or so many frames into how it is `going` off. A loose piece that is in no place is left out, but for the bucket, which waits empty.
 */
export function posed({ turned = 0, lies, sways = {} }, going, frame = 0) {
    const angle = turned * TURN / 360;
    const sway = (piece) => sways[piece]?.x ?? 0;
    const at = { [BOARD]: rests.BOARD.with(LEAN, rests.BOARD[LEAN] - .15 * sway('DIVER')), 4: [...turns.CRANK, 0, -angle], 3: [...turns.GEAR, 0, -angle], 5: turns.FLAT, [HAND]: stands[HAND], [POST]: stands[POST] };
    let sign = plus(rests.SIGN, [0, 0, going ? 0 : wind(turned) * turns.pulls, 0, 0]);

    for (const [piece, one] of Object.entries(loose)) {
        const lie = lies[piece] ?? (piece === 'BUCKET' && one.first);
        if (lie) at[one.number] = lying(one, piece === 'DIVER' ? lie : plus(lie, [sway(piece), 0]));
    }
    if (at[DIVER]) at[DIVER] = at[DIVER].with(LEAN, at[DIVER][LEAN] + sway('DIVER'));
    if (lies.BUCKET) at[MARBLE] = inBucket(at[BUCKET]);

    const { SIGN: swung, ...ways } = going?.ways ?? {};
    if (swung) sign = along(swung, frame - swung.from);
    for (const [part, way] of Object.entries(ways)) at[MOVES[part]] = along(way, frame - way.from);
    if (ways.MARBLE && at[MARBLE][0] > 34.2) at[HAND] = plus(stands[HAND], [0, lifted(ways, frame), 0]);
    if (ways.DIVER && ways.CAGE) at[POST] = [...stands[POST], 0, shaken(frame - ways.DIVER.from - ways.DIVER.frames)];

    at[SIGN] = turns.BAR;
    return { at, yaws: { ...PLAN.yaws, 5: -angle, [SIGN]: (sign[2] - rests.SIGN[2]) / turns.lever } };
}

/** How high the first marble has knocked the hand, which lifts the second out of its dent, or falls short of that. */
function lifted({ MARBLE: came, SECOND_MARBLE: goes }, frame) {
    const knocked = came.from + came.frames - 1;
    const top = goes?.from ?? knocked + FALLS / 2;
    const high = goes ? LIFTS : LIFTS / 2;

    return high * (frame < top ? clamp((frame - knocked) / Math.max(top - knocked, 1), 0, 1) : clamp(1 - (frame - top) / FALLS, 0, 1));
}

const shaken = (since) => (since > 0 ? SHAKES * Math.sin(QUICK * since) * Math.exp(-FADES * since) : 0);

/** What there is to see as it goes off, by the name of its view: what that has come to, and then what came of it. */
export function shot({ ways }, frame, at) {
    const goes = (part) => ways[part]?.from <= frame;
    const isOver = (part) => ways[part] && frame >= ways[part].from + ways[part].frames - 1;

    // A piece that is shaken off before the stop sign is let go is all there is to see
    if (!ways.SIGN) return Object.keys(loose).find((piece) => ways[loose[piece].part]) ?? 'KICK';
    if (isOver('CAGE') && at[CAGE][1] < 9) return 'CAUGHT';
    if (goes('CAGE') || isOver('DIVER')) return 'DROP';
    if (goes('DIVER')) return 'THROWN';
    if (goes('SECOND_MARBLE')) return at[SECOND][1] > 23 ? 'TOWER' : at[SECOND][1] > 16.4 ? 'BATH' : 'DIVE';
    if (!goes('MARBLE') || !(at[BUCKET][TIP] > 1.5)) return 'KICK';

    // The gutter winds back as near as the last of the stairs, but only to the right of them
    return at[MARBLE][0] > 34.2 ? 'FOOT' : at[MARBLE][2] < 19 || at[MARBLE][0] > 18 ? 'GUTTER' : 'STAIRS';
}

/** From where a view is looked at, on a canvas so many times as wide as high: at what, from how far around and up, and how far off. One that `follows` a part has its middle so far from that. */
export function goal({ middle, follows, toward: [x, y, z], wide, tall }, at, aspect) {
    const part = at[MOVES[follows]];

    return { look: part ? plus(part.slice(0, 3), middle) : middle, yaw: Math.atan2(x, z), pitch: Math.atan2(y, Math.hypot(x, z)), far: Math.max(wide / HALF / aspect, tall * ROOM / HALF) / 2 };
}

export const viewOf = (name) => views[name];

// The camera counts to the right, away and up
export const aloft = ([right, up, near]) => [right, -near, up];
export const grounded = ([right, away, up]) => [right, up, -away];

/** A `camera` that looks so, onto a canvas so large. */
export function seenFrom(camera, { look, yaw, pitch, far }, [wide, high]) {
    const eye = plus(look, times([Math.sin(yaw) * Math.cos(pitch), Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch)], far));

    return camera(aloft(eye), aloft(look), FOV, [wide, high], [wide / 2, high * MIDDLE]);
}
