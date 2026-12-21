import { clamp } from './live.js';

// How a race of horses goes, as the app's HorseRace has it: a change to one is a change to both, as RacedAlikeTest makes sure. Times are in milliseconds, and how far
// one has come is in lengths of a horse
export const LENGTHS = 130;
export const GATE = 2900;
const SPEEDS_UP = 1300;
const SPEED = .0072;
const SLOWED = .35;
const NEAR = 3;
const EASES = 700;
const PICKS_UP = 800;
const SLOW_AFTER = 1100;
const PHOTO = 20;
export const SLOWS = Math.trunc(GATE + SPEEDS_UP / 2 - EASES * (1 + SLOWED) / 2 + (LENGTHS - NEAR) / SPEED);
export const WIRE = Math.trunc(SLOWS + EASES + NEAR / SPEED / SLOWED);
export const MILLIS = WIRE + 3700;
export const LOOKS = 1900;

/** Those that have run, from the first to the last. */
export const orderOf = ({ horses, ways = [] }) => (ways.length ? [...horses.keys()].sort((a, b) => ways[a].at(-1) - ways[b].at(-1)) : []);

/** Whether only a picture tells the first two apart. */
export function isPhoto(race) {
    const [winner, next] = orderOf(race);

    return next !== undefined && race.ways[next].at(-1) - race.ways[winner].at(-1) < PHOTO;
}

/** How long the horses have run after so many `millis` as they have it. */
export function ranFor(race, millis) {
    if (millis < SLOWS) return Math.max(millis - GATE, 0);

    const slow = (isPhoto(race) ? Math.min(millis, WIRE) : millis) - SLOWS;
    const easing = Math.min(slow, EASES);
    const again = slow - (WIRE - SLOWS) - SLOW_AFTER;
    const picking = clamp(again, 0, PICKS_UP);

    return SLOWS - GATE + SLOWED * slow + (1 - SLOWED) * (easing - easing ** 2 / EASES / 2 + picking ** 2 / PICKS_UP / 2 + Math.max(again - PICKS_UP, 0));
}

/** How far from the gate each horse has come after so many `millis`. */
export function lengths(race, millis) {
    const ran = ranFor(race, millis);
    const pace = SPEED * (ran < SPEEDS_UP ? ran ** 2 / SPEEDS_UP / 2 : ran - SPEEDS_UP / 2);

    return race.ways?.length ? race.ways.map((way) => pace - at(way, clamp(pace / LENGTHS, 0, 1) * (way.length - 1)) / 100) : race.horses.map(() => 0);
}

/** What a `way` comes to at a place between two of its marks. */
function at(way, place) {
    const from = Math.min(Math.trunc(place), way.length - 2);
    const by = place - from;
    const [a, b, c, d] = [-1, 0, 1, 2].map((mark) => way[clamp(from + mark, 0, way.length - 1)]);

    return b + by * (c - a + by * (2 * a - 5 * b + 4 * c - d + by * (3 * (b - c) + d - a))) / 2;
}

/** How far apart two horses are, as a caller says it. */
export function margin(apart) {
    const quarters = Math.round(apart * 4);
    const near = [[.095, 'nose'], [.215, 'head'], [.375, 'neck']].find(([most]) => apart < most);

    return near?.[1] ?? `${Math.trunc(quarters / 4) || ''}${['', '¼', '½', '¾'][quarters % 4]}`;
}
