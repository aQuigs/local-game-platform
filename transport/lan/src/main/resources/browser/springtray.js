import { h } from './dom.js';
import { live, mix } from './live.js';

// All as in the app's SpringTrayBoard.kt, which says why, in inches of the real tray from its outer far-left corner

const K = .35;
const INCH = .00031;
const [W, L, WALL, BAR, ROD_Z, DISC_T] = [8.75, 12, .7, .75, .45, .36];
const IW = W - 2 * WALL;

// From the left, from the top, and how wide and high
const PICTURE = [-1.1, -1.5, 10.95, 14.95];
const LOGO = [2.525, -1.5, 3.7, .95];
const TRAY = [-.4, -.45, 9.7, 13.9];
const BAR_AT = [WALL - .15, -.36, IW + .3, 1.56];
const COIL = [W / 2 - .2, .62];
const DISC = .7;

// In the order of the rows of springdiscs.webp
const SIZES = ['SMALL', 'MEDIUM', 'LARGE'];
const RADII = [.31, .3875, .496];
const VARIANTS = 6;

const SLAM = 250;
const GRAVITY = 386;
const RISE = 2;
const RISES = [4, 16];
const EYE = 30;
const SIDEWAYS = [.8, 1.8];
const SPIN = 5.2;
const FADE = 300;
const REACH = .12;
const DIM = .7;

// The glow around a piece found held, and the ring around one picked: how wide each stroke is, and its ink
const HELD = [[.3, '#ffe6781f'], [.2, '#ffe67833'], [.13, '#ffe67859'], [.088, '#fff4c2']];
const PICKED = [[.07, '#fff']];

// How many pixels to each, on a canvas that is shown smaller
const FINE = 60;

const { picture, redraw } = live('.springtray canvas', draw, (from, to) => to);

// What is shown and what it was on its way from since when, what flies out since when, how a disc looks and what touches it, and which is held
let shown;

const luck = (spot, a, b) => (spot.x * a + spot.y * b) % 1000 / 1000;

// How far from `from` the way `heading` leaves `bounds`
function out([x, y], [across, along], [left, top, wide, high]) {
    const to = (at, way, low, end) => (way > 0 ? (end - at) / way : way < 0 ? (low - at) / way : Infinity);

    return Math.min(to(x, across, left, left + wide), to(y, along, top, top + high));
}

// How each piece flies
function thrown(spots) {
    const rise = Math.min(Math.max(RISE * spots.length, RISES[0]), RISES[1]);

    return spots.map((spot) => {
        const { size, at } = placed(spot);
        const high = rise * (.7 + .6 * luck(spot, 37, 101));
        const way = 2 * Math.PI * luck(spot, 59, 23);
        const heading = [Math.cos(way), Math.sin(way)];
        const sideways = SIDEWAYS[0] + (SIDEWAYS[1] - SIDEWAYS[0]) * luck(spot, 11, 7);
        const r = RADII[size];

        return { spot, size, at, high, heading, time: 2000 * Math.sqrt(2 * high / GRAVITY), far: Math.max(sideways * high, out(at, heading, [TRAY[0] - r, TRAY[1] - r, TRAY[2] + 2 * r, TRAY[3] + 2 * r])) };
    });
}

const easeOut = (by) => 1 - (1 - by) ** 3;
const placed = (spot) => spot && { size: SIZES.indexOf(spot.size), at: [WALL + spot.x * INCH, WALL + spot.y * INCH] };
const between = (from, to, by) => ({ discs: to.discs.map((disc, index) => (disc && from.discs[index] ? { ...disc, at: mix(from.discs[index].at, disc.at, by) } : disc)), bar: from.bar + (to.bar - from.bar) * by });
const slammed = () => easeOut(Math.min((performance.now() - shown.since) / SLAM, 1));

function draw(pen) {
    const { from, to, flying, flown, looks, held } = shown;
    const now = performance.now();
    const { discs, bar } = between(from, to, slammed());

    pen.setTransform(FINE, 0, 0, FINE, -PICTURE[0] * FINE, -PICTURE[1] * FINE);
    pen.clearRect(...PICTURE);

    const put = (name, [x, y, wide, high], columns = 1, rows = 1, column = 0, row = 0) => {
        const image = picture(name);
        if (image) pen.drawImage(image, column * image.width / columns, row * image.height / rows, image.width / columns, image.height / rows, x, y, wide, high);
    };
    const disc = (size, variant, [x, y]) => put('springdiscs', [x - DISC, y - DISC, 2 * DISC, 2 * DISC], VARIANTS, SIZES.length, variant, size);
    const ring = ({ size, at: [x, y] }, away, strokes) => strokes.forEach(([wide, ink]) => {
        pen.strokeStyle = ink;
        pen.lineWidth = wide;
        pen.beginPath();
        pen.arc(x, y - DISC_T * K, RADII[size] + away, 0, 7);
        pen.stroke();
    });
    const coilTop = WALL + bar + BAR - ROD_Z * K;
    const coilEnd = L - WALL - ROD_Z * K;

    put('boobytrap', LOGO);
    put('springtray', TRAY, 2);
    discs.map((each, index) => each && { ...each, index }).filter(Boolean).sort((a, b) => a.at[1] - b.at[1]).forEach(({ size, at, index }) => {
        pen.globalAlpha = looks(index)[0] === 'dim' ? DIM : 1;
        disc(size, index % VARIANTS, at);
    });
    pen.globalAlpha = 1;
    put('springbar', [BAR_AT[0], WALL + bar + BAR_AT[1], BAR_AT[2], BAR_AT[3]]);
    if (coilEnd > coilTop) put('springcoil', [COIL[0], coilTop, COIL[1], coilEnd - coilTop]);
    if (discs[held]) ring(discs[held], .12, HELD);
    discs.forEach((each, index) => each && looks(index)[0] === 'picked' && ring(each, .06, PICKED));
    put('springtray', TRAY, 2, 1, 1);

    for (const { spot, size, at: [x, y], high, heading, time, far } of flying) {
        const t = Math.min((now - flown) / time, 1);
        const z = 4 * high * t * (1 - t);
        const near = EYE / (EYE - z);

        pen.save();
        pen.globalAlpha = Math.min(Math.max(1 - (now - flown - time) / FADE, 0), 1);
        pen.translate(x + heading[0] * far * t, y + heading[1] * far * t - z * K);
        pen.rotate((heading[0] < 0 ? -1 : 1) * t * SPIN);
        pen.scale(near, near * (.55 + .45 * Math.abs(Math.cos(t * 2 * Math.PI))));
        disc(size, (spot.x + spot.y) % VARIANTS, [0, 0]);
        pen.restore();
    }

    if (slammed() < 1 || flying.some(({ time }) => now - flown < time + FADE)) redraw();
}

/** The disc whose top a click at `point` is on, if any. */
function discAt([x, y]) {
    const near = shown.to.discs.map((disc, index) => disc && [Math.hypot(x - disc.at[0], y - disc.at[1] + DISC_T * K) - RADII[disc.size], index]).filter((each) => each && each[0] < REACH);

    return near.sort(([a], [b]) => a - b)[0]?.[1];
}

/**
 * A tray of pieces held tight by a spring-loaded bar, with its logo above it. What moves between one view and the next gets there quickly,
 * and those that pop are thrown up and out every way, higher the more there are. A click on a piece touches it.
 */
export function springTray({ label, pieces: [tray] }, touch) {
    const to = { discs: tray.discs.map(placed), bar: tray.bar * INCH };
    const popped = tray.popped ?? [];
    const places = tray.discs.flatMap((disc, index) => (disc ? [index] : []));
    const looks = (index) => touch(places.indexOf(index) + 1);
    const now = performance.now();

    if (!shown) shown = { from: to, to, since: 0, flying: thrown(popped), flown: -Infinity };
    else if (JSON.stringify(to) !== JSON.stringify(shown.to)) shown = { ...shown, from: between(shown.from, shown.to, slammed()), to, since: now };
    // The next move clears what popped, which must not cut a throw short
    if (popped.length && JSON.stringify(popped) !== JSON.stringify(shown.flying.map(({ spot }) => spot))) shown = { ...shown, flying: thrown(popped), flown: now };
    shown = { ...shown, looks, held: tray.held };
    redraw();

    const onclick = ({ currentTarget, clientX, clientY }) => {
        const { left, top, width } = currentTarget.getBoundingClientRect();
        const index = discAt([(clientX - left) / width * PICTURE[2] + PICTURE[0], (clientY - top) / width * PICTURE[2] + PICTURE[1]]);
        if (index !== undefined) looks(index)[1]?.();
    };

    return h('div', { class: 'springtray', role: 'img', 'aria-label': label }, h('canvas', { width: PICTURE[2] * FINE, height: PICTURE[3] * FINE, onclick }));
}
