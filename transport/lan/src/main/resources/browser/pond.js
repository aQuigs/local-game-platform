import { h } from './dom.js';
import { DYES } from './pieces.js';

// How long a head may be out before the host has said so
const AHEAD = 250;

const NOSE = 145;

// How many pictures each is across and down
const SHEETS = { hippos: [4, 2], orbs: [DYES.length, 5] };

let sheets;
let chomp;
let mine;
let aheadUntil = 0;

const lies = ({ reach = 0, isUp }) => `transform: translateY(${NOSE - reach}px) scale(${isUp ? 1.15 : 1})`;

/** A pond as `seat` sits at it, all of which is touched to chomp, as the app's PondBoard has it. */
export function pond({ label, pieces: [{ marbles, heads }] }, seat, onchomp) {
    const side = Math.max(heads.findIndex((head) => head.seat === seat), 0);

    chomp = onchomp;
    mine = heads[side];
    if (mine.reach) aheadUntil = 0;

    // Only once, since some browsers fetch what is in an image each time one is made
    sheets ??= document.body.appendChild(h('svg', { width: 0, height: 0, style: 'position: absolute' },
        Object.entries(SHEETS).map(([id, [width, height]]) => h('image', { id, href: `${id}.webp`, width, height, preserveAspectRatio: 'none' }))));

    /** One of the pictures on a sheet, so large from so far left of the middle and above it. */
    const picture = (sheet, column, row, [x, y, width, height]) => h('svg', { x, y, width, height, viewBox: `${column} ${row} 1 1`, preserveAspectRatio: 'none' }, h('use', { href: `#${sheet}` }));

    // Of which the first is at the top
    const part = (at, row, y) => picture('hippos', (at + 2) % 4, row, [-100, y, 200, 280]);

    const hippo = (head, at) => h('g', { transform: `rotate(${90 * at})` },
        h('g', { class: `head ${at === side ? 'own' : ''}`, style: lies(at === side && performance.now() < aheadUntil ? { reach: 50, isUp: true } : head) }, part(at, 0, -10)),
        part(at, 1, 283));

    return h('svg', { class: 'pond live', style: `rotate: ${-90 * side}deg`, viewBox: '-500 -500 1000 1000', role: 'img', 'aria-label': label },
        marbles.map(({ x, y, isGold }) => h('g', { class: 'marble', style: `transform: translate(${x}px, ${y}px)` }, picture('orbs', DYES.indexOf(isGold ? 'YELLOW' : 'WHITE'), 1, [-23.4, -23.4, 46.8, 46.8]))),
        heads.map(hippo),
    );
}

addEventListener('pointerdown', (down) => {
    const own = down.target.closest?.('.pond')?.querySelector('.own');
    if (!own || !chomp) return;

    down.preventDefault();
    // Nothing comes of one while its head is on its way out, so none is sent to everyone
    if (mine.isUp) return;

    if (!mine.reach && performance.now() >= aheadUntil) {
        aheadUntil = performance.now() + AHEAD;
        own.setAttribute('style', lies({ reach: 50, isUp: true }));
    }
    chomp();
});
