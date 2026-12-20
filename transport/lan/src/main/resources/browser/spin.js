import { GLIDE, cross, mix, plus, times } from './live.js';

// How what its host's physics spins is turned, all as in Spin.kt, which says why

const [TURNED, SPIN] = [1000, 10];
const [MADE, STILL] = [[TURNED, 0, 0, 0], [0, 0, 0]];
const SLOWLY = .5;

// Quaternions as [w, x, y, z]: one turn after another, and so many radians about an axis that is one long
export const after = ([w, x, y, z], [ow, ox, oy, oz]) => [w * ow - x * ox - y * oy - z * oz, w * ox + x * ow + y * oz - z * oy, w * oy + y * ow + z * ox - x * oz, w * oz + z * ow + x * oy - y * ox];
const inverse = ([w, x, y, z]) => [w, -x, -y, -z];
export const about = (axis, angle) => [Math.cos(angle / 2), ...times(axis, Math.sin(angle / 2))];

/** So much of a turn, the short way. */
function part([w, ...axis], by) {
    const [sign, long] = [w < 0 ? -1 : 1, Math.hypot(...axis)];

    return long < 1e-9 ? [1, 0, 0, 0] : about(times(axis, sign / long), 2 * Math.atan2(long, w * sign) * by);
}

const quaternionOf = (told) => (told.length === 4 && told.some((each) => each) ? times(told, 1 / Math.hypot(...told)) : undefined);
const toldOf = (quaternion) => quaternion.map((each) => Math.round(each * TURNED));

/** How its host says it is turned, or as it was made if that makes no sense. */
export const turnOf = ({ turned: told = MADE }) => quaternionOf(told) ?? [1, 0, 0, 0];

/** Where a turn has a point. */
export function turned([w, ...axis], at) {
    const twice = cross(axis, at);
    return plus(plus(at, times(twice, 2 * w)), times(cross(axis, twice), 2));
}

/** How fast it spins, in radians a second about the way this points. */
export const spinsOf = ({ spin = STILL }) => (spin.length === 3 ? times(spin, 1 / SPIN) : STILL);

/** How it is turned so far `by` from one view to the next, as `spunBetween` in Spin.kt. */
export function spunBetween(from, to, by) {
    const fast = Math.hypot(...spinsOf(from));
    if (fast === 0 && String(from.turned) === String(to.turned)) return to.turned;

    const [start, end] = [quaternionOf(from.turned ?? MADE), quaternionOf(to.turned ?? MADE)];
    if (!start || !end) return to.turned;

    const needed = after(end, inverse(start));
    if (fast < SLOWLY) return toldOf(after(part(needed, by), start));

    const axis = times(spinsOf(from), 1 / fast);
    const around = 2 * Math.atan2(needed[1] * axis[0] + needed[2] * axis[1] + needed[3] * axis[2], needed[0]);
    const turns = Math.round((fast * GLIDE / 1000 - around) / (2 * Math.PI));
    const aside = after(needed, inverse(about(axis, around)));
    return toldOf(after(after(part(aside, by), about(axis, (around + turns * 2 * Math.PI) * by)), start));
}

/** How it spins so far `by` from one view to the next. */
export const spinBetween = (from, to, by) => times(mix(spinsOf(from), spinsOf(to), by), SPIN);
