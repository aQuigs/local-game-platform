import { keyOf } from './offer.js';
import { dieAt, drawSpots } from './table.js';

// How long the first die of a roll takes to come to rest, how much longer each one after it, and how often it shows another face
const TUMBLE = 500;
const LATER = 100;
const FACE = 70;

// A browser that cannot play a recording is only silent
const audio = window.AudioContext && new AudioContext();
const recordings = [1, 2, 3, 4, 5, 6].map((take) => recording(`dice_${take}.ogg`).catch(() => null));

// Nor is any page heard before its first click
for (const touch of ['click', 'keydown']) addEventListener(touch, () => audio?.resume());

async function recording(file) {
    return audio.decodeAudioData(await (await fetch(file)).arrayBuffer());
}

/** Where the dice lie that have been rolled since the host showed `before`, as the app's `rolled` has it. */
export function rolled(before, now) {
    const was = before?.match === now?.match ? before : undefined;
    if (!now || (!was && now.version > 0)) return [];

    const were = new Map(was?.view.piles.map(({ id, rolls = [] }) => [keyOf(id), rolls]));
    const isRolled = ({ id, rolls }, position) => rolls[position] !== (were.get(keyOf(id))?.[position] ?? 0);

    return now.view.piles.flatMap((pile) => [...(pile.rolls ?? []).keys()].filter((position) => isRolled(pile, position)).map((position) => dieAt(pile, position)));
}

/** Lets dice at these `places` be heard, and those whose faces are seen tumble to rest. */
export function roll(page, places) {
    if (!places.length) return;

    clatter();
    if (matchMedia('(prefers-reduced-motion: reduce)').matches) return;

    [...page.querySelectorAll('[data-die][data-face]')].filter(({ dataset }) => places.includes(dataset.die)).forEach(tumble);
}

async function clatter() {
    const buffer = await recordings[Math.floor(Math.random() * recordings.length)];
    if (!buffer || audio.state !== 'running' || document.hidden) return;

    const source = new AudioBufferSourceNode(audio, { buffer });
    source.connect(audio.destination);
    source.start();
}

function tumble(die, position) {
    const duration = TUMBLE + LATER * position;
    const way = position % 2 ? -1 : 1;

    die.animate([
        { transform: `translateY(-60%) rotate(${540 * way}deg)`, easing: 'ease-in' },
        { transform: `rotate(${220 * way}deg)`, offset: .35, easing: 'ease-out' },
        { transform: `translateY(-20%) rotate(${90 * way}deg)`, offset: .6, easing: 'ease-in' },
        { transform: 'none' },
    ], { duration });
    turn(die, performance.now() + duration * .8);
}

/** Has a die show one face after another `until` then, and at last the one it has by now, if that is still seen. */
function turn(die, until, shown = Number(die.dataset.face)) {
    const face = Number(die.dataset.face);
    if (!face) return;

    const passing = performance.now() < until;
    const next = passing ? (shown + Math.floor(Math.random() * 5)) % 6 + 1 : face;

    die.replaceChildren(...drawSpots(next));
    if (passing) setTimeout(() => turn(die, until, next), FACE);
}
