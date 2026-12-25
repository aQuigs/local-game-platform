import { camera, clamp, length, lerp, minus, mix, mod, plus, times } from './live.js';
import { FINE, FRAMES, PLAN, SNAPS } from './contraptionplan.js';

// Where every part of the trap is at one moment and from where it is looked at, all as in the app's TrapScene.kt, which says why: in centimeters to the right,
// up and near from the far left corner of the board, with how far a part is tipped and leans in radians. Parts go by their numbers

const { loose, rests, turns, views } = PLAN;

export const CRANK = 'CRANK';
// How far the crank has gone, in degrees, when its lug meets the lever and begins to pull the stop sign back
const HEAVY = 500;

export const MOVES = { SIGN: 6, BOOT: 8, BUCKET: 10, MARBLE: 11, HAND: 15, SECOND_MARBLE: 18, BOARD: 19, DIVER: 20, POST: 23, CAGE: 24 };
const { SIGN, BUCKET, MARBLE, SECOND_MARBLE: SECOND, BOARD, DIVER, CAGE } = MOVES;
const [TIP, LEAN] = [3, 4];

// How many degrees the camera sees from top to bottom, how much room is left over and under what is in sight, and how far up the middle of that is
const [FOV, ROOM, MIDDLE] = [32, 1.35, .43];
const HALF = Math.tan(FOV * Math.PI / 360);

/** As an `angle` in radians, but at most half a turn either way. */
export const nearest = (angle) => mod(angle + Math.PI, 2 * Math.PI) - Math.PI;

/** How far along the last of the crank's way, on which it pulls the stop sign back, it is. */
export const wind = (turned) => clamp((turned - HEAVY) / (SNAPS - HEAVY), 0, 1);

/** Where a loose piece is as it lies so, by the two numbers of that in whole ones. */
const lying = ({ at, along, aside }, [a, b]) => at.map((each, k) => each + along[k] * a + (aside?.[k] ?? 0) * b);

/** Where the marble in the bucket is, which keeps to its lowest side as that tips. */
const inBucket = ([right, up, near, tip], tipped = clamp(tip, 0, 1.6)) => [right, up + .4 * Math.cos(tip) - .4 * Math.sin(tipped) + .2 * Math.sin(2 * tipped), near - .4 * Math.sin(tip), 0, 0];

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
    const angle = turned * Math.PI / 180;
    const sway = (piece) => sways[piece]?.x ?? 0;
    const { ways = {} } = going ?? {};
    const pulled = ways.SIGN ? along(ways.SIGN, frame - ways.SIGN.from)[2] - rests.SIGN[2] : wind(turned) * turns.pulls;
    const at = { ...Object.fromEntries(Object.entries(rests).map(([part, rest]) => [MOVES[part], rest])), 4: [...turns.CRANK, 0, -angle], 3: [...turns.GEAR, 0, -angle], 5: turns.FLAT };
    at[BOARD] = at[BOARD].with(LEAN, at[BOARD][LEAN] - .15 * sway('DIVER'));

    for (const [piece, one] of Object.entries(loose)) {
        const lie = lies[piece] ?? (piece === 'BUCKET' && one.first);
        if (lie) at[one.number] = lying(one, piece === 'DIVER' ? lie : plus(lie, [sway(piece), 0]));
    }
    if (at[DIVER]) at[DIVER] = at[DIVER].with(LEAN, at[DIVER][LEAN] + sway('DIVER'));
    if (lies.BUCKET) at[MARBLE] = inBucket(at[BUCKET]);

    for (const [part, way] of Object.entries(ways)) at[MOVES[part]] = along(way, frame - way.from);
    at[SIGN] = turns.BAR;

    return { at, yaws: { ...PLAN.yaws, 5: -angle, [SIGN]: pulled / turns.lever } };
}

/** The loose piece that all there is to see of it is about, if that fell before the stop sign was let go. */
const shakenOff = ({ ways }) => (ways.SIGN ? undefined : Object.keys(loose).find((piece) => ways[loose[piece].part]));

/** How far that has gone by now, or the marble out of the bucket, for it to stay in sight. */
export function strayed(going, at) {
    const { hand } = loose[shakenOff(going)] ?? {};
    const way = going.ways[Object.keys(MOVES).find((part) => MOVES[part] === hand)];

    return way ? minus(at[hand], along(way, 0)).slice(0, 3) : [0, 0, 0];
}

/** What there is to see as it goes off, by the name of its view: what that has come to, and then what came of it. */
export function shot(going, frame, at) {
    const { ways } = going;
    const goes = (part) => ways[part]?.from <= frame;
    const isOver = (part) => ways[part] && frame >= ways[part].from + ways[part].frames - 1;

    if (!ways.SIGN) return shakenOff(going) ?? 'KICK';
    if (isOver('CAGE') && at[CAGE][1] < 9) return 'CAUGHT';
    if (goes('CAGE') || isOver('DIVER')) return 'DROP';
    if (goes('DIVER')) return 'THROWN';
    if (goes('SECOND_MARBLE')) return at[SECOND][1] > 23 ? 'TOWER' : at[SECOND][1] > 16.4 ? 'BATH' : 'DIVE';
    if (!goes('MARBLE') || !(at[BUCKET][TIP] > 1.5)) return 'KICK';

    // The gutter winds back as near as the last of the stairs, but only to the right of them
    return at[MARBLE][0] > 34.2 ? 'FOOT' : at[MARBLE][2] < 19 || at[MARBLE][0] > 18 ? 'GUTTER' : 'STAIRS';
}

/** From where a view is looked at, on a canvas so many times as wide as high: at what, from how far around and up, and how far off. One that `follows` a part has its middle so far from that, and it goes on `by` so much. */
export function goal({ middle, follows, toward: [x, y, z], wide, tall }, at, aspect, by = [0, 0, 0]) {
    const part = at[MOVES[follows]];

    return { look: plus(part ? plus(part.slice(0, 3), middle) : middle, by), yaw: Math.atan2(x, z), pitch: Math.atan2(y, Math.hypot(x, z)), far: Math.max(wide / HALF / aspect, tall * ROOM / HALF) / 2 };
}

// The camera counts to the right, away and up
export const aloft = ([right, up, near]) => [right, -near, up];
export const grounded = ([right, away, up]) => [right, up, -away];

/** What looks so, onto a canvas so large. */
export function seenFrom({ look, yaw, pitch, far }, [wide, high]) {
    const eye = plus(look, times([Math.sin(yaw) * Math.cos(pitch), Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch)], far));

    return camera(aloft(eye), aloft(look), FOV, [wide, high], [wide / 2, high * MIDDLE]);
}

// How far a finger turns what it looks at, how fast that goes on by itself at most and how soon that is over, how near and far it is looked at, and how low and high
const [TURNS, SPINS, SLOWS, NEAR, FAR, LOW, HIGH] = [.0085, 5, 4, 3.5, .45, .06, 1.5];
// How soon the eye is where it is wanted, and from how far turned from there it is well away
const [GOES, ASTRAY] = [7, .6];

const STRAIGHT = { yaw: 0, pitch: 0, zoom: 1, yaws: 0, pitches: 0 };

/** From where a player looks at something solid: on the way to where that is wanted, and as far from that as their fingers have turned it, which goes on for a while as they let go. */
export class Onlooker {
    #gaze;
    #turned = { ...STRAIGHT };

    /** From where it looks now, once it has been told where to. */
    get seen() {
        const { yaw, pitch, zoom } = this.#turned;

        return this.#gaze && { look: this.#gaze.look, yaw: this.#gaze.yaw + yaw, pitch: this.#gaze.pitch + pitch, far: this.#gaze.far / zoom };
    }

    get isAstray() {
        const { yaw, pitch, zoom } = this.#turned;

        return Math.abs(yaw) + Math.abs(pitch) > ASTRAY || zoom < .8 || zoom > 1.6;
    }

    /** Goes on to where it is wanted for so many `seconds`, and as it was turned if no finger `holds` it. Says whether it is there. */
    goOn(to, seconds, holds) {
        const from = this.#gaze ?? to;
        const by = 1 - Math.exp(-seconds * GOES);
        const now = { look: mix(from.look, to.look, by), ...Object.fromEntries(['yaw', 'pitch', 'far'].map((key) => [key, lerp(from[key], to[key], by)])) };
        const turned = this.#turned;
        this.#gaze = now;

        if (!holds) {
            turned.yaw += turned.yaws * seconds;
            turned.pitch += turned.pitches * seconds;
            for (const key of ['yaws', 'pitches']) turned[key] *= Math.exp(-seconds * SLOWS);
        }
        turned.pitch = clamp(turned.pitch, LOW - now.pitch, HIGH - now.pitch);

        return Math.hypot(turned.yaws, turned.pitches) < .01 && length(minus(now.look, to.look)) + Math.abs(now.far - to.far) < .05 && Math.abs(now.yaw - to.yaw) + Math.abs(now.pitch - to.pitch) < .002;
    }

    /** Turns with fingers that moved so much in so many `seconds`. */
    turn(moved, seconds) {
        const [aside, up] = times(moved, TURNS);

        this.#turned.yaw -= aside;
        this.#turned.pitch += up;
        Object.assign(this.#turned, { yaws: clamp(-aside / seconds, -SPINS, SPINS), pitches: clamp(up / seconds, -SPINS, SPINS) });
    }

    /** Has what it looks at look so many times as large. */
    zoom(by) {
        this.#turned.zoom = clamp(this.#turned.zoom * by, FAR, NEAR);
    }

    /** Turns no further by itself. */
    rest() {
        Object.assign(this.#turned, { yaws: 0, pitches: 0 });
    }

    /** Goes on from how it was turned to where it is wanted. */
    straighten() {
        const { seen } = this;
        this.#gaze = seen && { ...seen, yaw: nearest(seen.yaw) };
        this.#turned = { ...STRAIGHT };
    }
}
