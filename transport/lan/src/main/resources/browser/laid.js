import { SHAPES } from './polyominoes.js';

// A piece as it lies on a tiling, as the app's `Laid`: a change to one is a change to both. It imports only what needs no page, since OfferedAlikeTest runs it without one

const QUARTERS = 4;
const LIES = 2 * QUARTERS;

const clamp = (value, most) => Math.min(Math.max(value, 0), most);

/** Its squares from its own corner, so many to the right and down. */
export const squaresOf = ({ shape, lie = 0 }) => SHAPES[shape].lies[lie];

/** How many squares wide and high it is. */
export const sizeOf = (laid) => [0, 1].map((way) => Math.max(...squaresOf(laid).map((square) => square[way])) + 1);

/** Moved no farther than onto a board of `size` squares each way. */
export function on(size, laid) {
    const [columns, rows] = sizeOf(laid);

    return { ...laid, x: clamp(laid.x ?? 0, size - columns), y: clamp(laid.y ?? 0, size - rows) };
}

/** Lying another way about the same middle. */
export function lying(laid, lie) {
    const [[columns, rows], [across, down]] = [laid, { ...laid, lie }].map(sizeOf);

    return { ...laid, lie, x: (laid.x ?? 0) + Math.trunc((columns - across) / 2), y: (laid.y ?? 0) + Math.trunc((rows - down) / 2) };
}

export const turned = (laid) => lying(laid, Math.floor((laid.lie ?? 0) / QUARTERS) * QUARTERS + ((laid.lie ?? 0) + 1) % QUARTERS);
export const flipped = (laid) => lying(laid, (LIES - (laid.lie ?? 0)) % QUARTERS + ((laid.lie ?? 0) < QUARTERS ? QUARTERS : 0));

/** Whether it covers only what of this `room` is not taken, and a start. */
export function fits(laid, room) {
    const covered = squaresOf(laid).map(([column, row]) => room[(laid.y ?? 0) + row]?.[(laid.x ?? 0) + column] ?? '#');

    return !covered.includes('#') && covered.includes('*');
}
