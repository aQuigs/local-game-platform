import { CUE, FASTEST, FINE, HALF_TURN, SLOWEST } from './cueplan.js';
import { clamp, dot, length, minus, mod } from './live.js';

// How a cue is handled whatever it is used on, as the app's PoolCue.kt and CueView.kt have it, which say why: a change to one is a change to both, and PoolAlikeTest fails
// where they part. All in meters, to the right and up what it is used on as that is seen from above, and up from it

export const cross = ([x, y], [aside, up]) => x * up - y * aside;
const fine = (meters) => Math.round(meters * FINE);

export const at = ({ x = 0, y = 0 }) => [x / FINE, y / FINE];
export const wayOf = ({ toward = 0 }) => [Math.sin(toward * Math.PI / HALF_TURN), Math.cos(toward * Math.PI / HALF_TURN)];
export const towardOf = (radians) => mod(Math.round(radians / Math.PI * HALF_TURN), 2 * HALF_TURN);
export const placed = (cue, [x, y]) => ({ ...cue, x: fine(x), y: fine(y) });

/** The cue as it strikes so `fast`, so many radians clockwise `astray` of where it was aimed. */
export const shot = (cue, fast, astray) => ({ ...cue, fast, toward: towardOf((cue.toward ?? 0) * Math.PI / HALF_TURN + astray) });

/** Which way the butt of a cue is from its tip that goes that `way` and slopes so many meters up for each along the table, one long. */
export const buttOf = (way, slope) => [-way[0], -way[1], slope].map((each) => each / Math.hypot(1, slope));

/** How far something goes a `way` until it is so `near` what lies so far `off`, or Infinity. */
export function until(off, way, near) {
    const along = dot(off, way);
    const short = near * near - cross(off, way) ** 2;

    return along <= 0 || short < 0 ? Infinity : Math.max(along - Math.sqrt(short), 0);
}

/** How far to the right a pointer that is at `now` is of the line it drew the cue `back` along, from where it `began`, as it pushes it on, or as many hundredths of that as `strays`. */
export const off = (began, back, now, strays = 100) => (now[0] - back[0] - (began[0] - back[0]) * clamp((back[1] - now[1]) / Math.max(back[1] - began[1], 1), 0, 1)) * strays / 100;

/** How fast the cue strikes for a pointer that pushes it so fast, in pixels of the page a second, and is `now` so far down, from where it `began` and drew the cue `back` to. */
export function stroke(began, back, now, pushed) {
    const fast = Math.min(Math.round(pushed * CUE.BY_FINGER), FASTEST);
    return back - Math.max(began, now) >= CUE.BACKSWING && fast >= SLOWEST ? fast : undefined;
}

/** How much of its way a pointer turns the cue that goes so `fast`, in widths of the picture a second. */
export const finely = (fast) => CUE.FINELY + (1 - CUE.FINELY) * clamp(fast / CUE.FAST, 0, 1);

/** How far a pointer that goes from there to there turns the cue about what it strikes, which lies at `place`, in radians clockwise. */
export function swept(place, from, to) {
    const [was, now] = [minus(from, place), minus(to, place)];
    const turn = Math.atan2(cross(now, was), dot(was, now));

    return Math.abs(turn) > Math.PI / 2 ? 0 : turn * Math.min(Math.max(length(was), length(now), 1e-6) / CUE.ARM, 1);
}
