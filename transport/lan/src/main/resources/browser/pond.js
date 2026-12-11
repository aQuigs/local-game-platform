import { h } from './dom.js';

// How long a head may be out before the host has said so
const AHEAD = 250;

const NOSE = 145;

// The dye of each marble, and its row, among the orbs
const [WHITE, YELLOW, SOLID] = [6, 2, 1];

let chomp;
let aheadUntil = 0;

const lies = ({ reach = 0, isUp }) => `transform: translateY(${NOSE - reach}px) scale(${isUp ? 1.15 : 1})`;

/** A pond as `seat` sits at it, all of which is touched to chomp, as the app's PondBoard has it. */
export function pond({ label, pieces: [{ marbles, heads }] }, seat, onchomp) {
    const side = Math.max(heads.findIndex((head) => head.seat === seat), 0);

    chomp = onchomp;
    if (heads[side].reach) aheadUntil = 0;

    const turned = (quarters, ...children) => h('g', { transform: `rotate(${90 * quarters})` }, ...children);

    /** One of so many pictures across and down, so large from so far left of the middle and above it. */
    const picture = (file, [across, down], [column, row], [x, y, width, height]) => h('svg', { x, y, width, height, viewBox: `${column} ${row} 1 1`, preserveAspectRatio: 'none' },
        h('image', { href: `${file}.webp`, width: across, height: down, preserveAspectRatio: 'none' }));

    // Of which the first is at the top
    const part = (at, row, y) => picture('hippos', [4, 2], [(at + 2) % 4, row], [-100, y, 200, 280]);

    const hippo = (head, at) => turned(at,
        h('g', { class: `head ${at === side ? 'own' : ''}`, style: lies(at === side && performance.now() < aheadUntil ? { reach: 50, isUp: true } : head) }, part(at, 0, -10)),
        part(at, 1, 283));

    return h('svg', { class: 'pond', viewBox: '-500 -500 1000 1000', role: 'img', 'aria-label': label }, turned(-side,
        picture('pond', [1, 1], [0, 0], [-500, -500, 1000, 1000]),
        marbles.map(({ x, y, isGold }) => h('g', { class: 'marble', style: `transform: translate(${x}px, ${y}px)` }, picture('orbs', [8, 3], [isGold ? YELLOW : WHITE, SOLID], [-23.4, -23.4, 46.8, 46.8]))),
        heads.map(hippo),
    ));
}

addEventListener('pointerdown', (down) => {
    const own = down.target.closest?.('.pond')?.querySelector('.own');
    if (!own || !chomp) return;

    down.preventDefault();
    if (own.getAttribute('style') === lies({})) {
        aheadUntil = performance.now() + AHEAD;
        own.setAttribute('style', lies({ reach: 50, isUp: true }));
    }
    chomp();
});
