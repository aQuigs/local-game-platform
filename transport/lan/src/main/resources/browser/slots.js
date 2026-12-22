import { h } from './dom.js';
import { FAINT, clamp, colored, eased, lerp, live, uneven } from './live.js';
import { BLOWS, HORNS, LINE, OPENS, SHOWN, SPEED, WILDS, gamesOf, lasts, timesOf, whole } from './reels.js';
import { sound } from './sound.js';

// The screen of an Ocean Magic cabinet, as the app's SlotFace has it: a change to one is a change to both. Lengths are in pixels of IGT's own film of it

// How the screen of each cabinet is drawn, as so many pixels wide and high: its reels from the left and top, in cells so wide and high, seen through a window, over what
// is won and bet from its foot down, with the badge of Bubble Boost at a place of its own, each of those two from its left and top, so wide and high, and pictures of its
// own, with the sea of its bonus where it is. Ocean Magic Grand's is measured from IGT's films of it, with reels and a sea of its own
const OCEAN_MAGIC = {
    wide: 1808, high: 1140, left: 66, top: 44, cellWide: 336, cellHigh: 224, foot: 962, window: [36, 30, 1740, 914], badgeAt: [1450, 969, 356, 169], seaAt: [-110, 0, 2027, 1140],
    symbols: 'slotsymbols', paid: 'slotreels', free: 'slotreelsfree', sea: 'slotsea', mermaids: 'slotmermaids', badge: 'slotbadge', big: 'slotbigbubble',
};
const LOOKS = {
    OCEAN_MAGIC,
    OCEAN_MAGIC_GRAND: {
        ...OCEAN_MAGIC, high: 1580, left: 51, foot: 1416, window: [21, 30, 1740, 1368], badgeAt: [1435, 1373, 373, 177], seaAt: [0, 0, 1808, 1580],
        paid: 'slotgrandreels', free: 'slotgrandreelsfree', sea: 'slotgrandsea',
    },
};
const SHEETS = ['symbols', 'paid', 'free', 'sea', 'mermaids', 'badge', 'big'];

/** The look of the cabinet of a `whole` screen, with so many reels across and cells down. */
const lookOf = ({ cabinet, reels }) => ({ ...LOOKS[cabinet], across: reels.length, down: reels[0].from.length });

// What is in the sheet of symbols, each so wide and high: a letter of a reel, or what is drawn over those
const SYMBOLS = ['L', 'S', 'J', 'F', 'T', 'H', 'Y', 'R', 'G', 'C', 'WILD', 'BUBBLE', 'FRAME', 'LIT', 'PICK'];
const [ACROSS, DOWN] = [5, 3];
const [SYMBOL_WIDE, SYMBOL_HIGH] = [448, 336];

// The pixels of its canvas to one of these, for a player's own and for a small one of another machine
const [FINE, FINE_ASIDE] = [.7, .28];

// How long bubbles take to go up a row, how far a bubble shows that is about to rise into the reels, how long before those that the horn blows leave it a big one swells
// there, and how long that takes to grow
const [RISES, PEEKS] = [900, 34];
const [BIG_BUBBLE, GROWS] = [420, 250];

// How wide the picture of a bubble two cells wide and high is
const BIG_WIDE = 600;

// How far a reel goes past where it stops, in cells, and how long it takes to come back
const [OVERSHOOTS, BOUNCES] = [.12, 140];

// How a bubble bursts over a logo, as in IGT's film, by how far it is from when it does: how large the logo is, its star of light and the flash after it, how far the
// bubbles that it makes have come out of it, and how far it is lit up. What turns wild does so as the first third of WILDS goes by, and is hot all of it
const SWELLS = [[0, 1], [130, 1], [300, 1.3], [380, 1.5], [545, 1.5], [630, 1.3], [710, 1]];
const SHINES = [[0, 0], [130, .6], [210, 1.6], [545, 1.6], [630, 1.1], [710, 0]];
const FLASHES = [[800, 0], [880, .6], [960, 1], [1300, .85], [1880, .7]];
const SPREADS = [880, 1300];
const LIGHTS = [1050, 1300];

// How long a big win stays once it is counted, and how long it goes away for. It ends with the first of its lines
const [STAYS, GOES] = [600, 500];

// Of the bubbles that are picked: how long one takes to the top, how often one comes, where across, and for how long they have come once they are first seen
const [RISING, EVERY, COME] = [7200, 850, 5100];
const LANES = [250, 640, 1030, 1420, 1600, 850, 440, 1220];

const [GOLD, WON, WHITE] = [['#fffbd0', '#ffd83a', '#e07a00'], ['#fff3b0', '#ffb62e', '#ff6a00'], ['#fffdf0', '#fff3bf', '#f0cf6a']];
const [BROWN, RUST, INK] = ['#4a1500', '#7a2500', '#1a1000'];

/** Where `along` is in a curve through these points, as one from each to the next. */
const curve = (points, along) => {
    const after = points.findIndex(([at]) => at > along);
    if (after < 0) return points.at(-1)[1];
    if (after === 0) return points[0][1];

    const [[from, value], [to, next]] = [points[after - 1], points[after]];

    return lerp(value, next, eased((along - from) / (to - from)));
};
const middle = ({ left, top, cellWide, cellHigh, across }, at) => [left + cellWide * (at % across + .5), top + cellHigh * (Math.floor(at / across) + .5)];

/** The middle of a big bubble by the cell of its lower left quarter. */
const middleOfBig = (look, at) => [middle(look, at)[0] + look.cellWide / 2, middle(look, at)[1] - look.cellHigh / 2];

/** Where the horn is on that screen. */
const hornOf = ({ left, top, cellWide, cellHigh }, cabinet) => [left + cellWide * (HORNS[cabinet][0] + .5), top + cellHigh * (HORNS[cabinet][1] + .5)];

/** The cells of a big bubble by that of its lower left quarter, as far as it is on the screen, as the rules have them. */
const cellsOfBig = ({ across }, at) => [at - across, at - across + 1, at, at + 1].filter((cell) => cell >= 0);
const spaced = (number) => number.toLocaleString('en-US');
const far = ([ax, ay], [bx, by]) => Math.hypot(ax - bx, ay - by);

const { picture, put, redraw } = live('.slotScreen canvas', () => {
    const screens = [...document.querySelectorAll('.slotScreen canvas')];
    for (const canvas of screens) draw(canvas);
    if (screens.some((canvas) => canvas.getAnimations().length || isPicking(canvas))) redraw();
});

function symbol(pen, look, name, [x, y], scale = 1, alpha = 1, isAdded = false) {
    if (alpha < FAINT) return;

    const at = SYMBOLS.indexOf(name);
    pen.save();
    pen.globalAlpha *= Math.min(alpha, 1);
    if (isAdded) pen.globalCompositeOperation = 'lighter';
    put(pen, look.symbols, [x - SYMBOL_WIDE * scale / 2, y - SYMBOL_HIGH * scale / 2, SYMBOL_WIDE * scale, SYMBOL_HIGH * scale], ACROSS, DOWN, at % ACROSS, Math.floor(at / ACROSS));
    pen.restore();
}

/** A bubble two cells wide and high about its middle. */
function bigBubble(pen, look, [x, y], alpha = 1) {
    if (alpha < FAINT) return;

    pen.save();
    pen.globalAlpha *= Math.min(alpha, 1);
    put(pen, look.big, [x - BIG_WIDE / 2, y - BIG_WIDE / 2, BIG_WIDE, BIG_WIDE]);
    pen.restore();
}

/** Letters shaded from their top down, with a dark edge. */
function gilt(pen, words, x, y, size, { colors = GOLD, edge = BROWN, weight = 900, align = 'center', most } = {}) {
    if (size < 2) return;

    Object.assign(pen, { font: `${weight} ${size}px Jost`, textAlign: align, textBaseline: 'middle', lineJoin: 'round', lineWidth: size * .14, strokeStyle: edge });
    pen.fillStyle = colored(pen.createLinearGradient(0, y - size * .4, 0, y + size * .4), ...colors);
    pen.strokeText(words, x, y + size * .06, most);
    pen.fillText(words, x, y + size * .06, most);
}

/** What shows on the reels after so many milliseconds. */
function reels(pen, look, { reels: all }, stops, millis) {
    const shown = all.flatMap(({ ring, at, from }, reel) => {
        const stop = stops[reel] ?? 0;
        const goes = Math.round(stop / 1000 * SPEED);
        const left = Math.max(stop - millis, 0) / 1000 * SPEED;
        // It goes a little past and comes back
        const past = millis - stop;
        const ahead = left >= goes ? goes : left > 0 ? left : past < BOUNCES ? -OVERSHOOTS * Math.sin(Math.PI * past / BOUNCES) : 0;

        return Array.from({ length: look.down + 1 }, (_, row) => {
            const place = Math.floor(ahead) + row;
            const letter = place >= goes && goes > 0 ? from[place - goes] : ring[((at + place) % ring.length + ring.length) % ring.length];

            return [letter, [look.left + look.cellWide * (reel + .5), look.top + look.cellHigh * (place - ahead + .5)]];
        });
        // Nothing is past the last of those that were there before
    }).filter(([letter]) => letter);

    // Those of the logo last, which are larger than their cells
    for (const isLogo of [false, true]) for (const [letter, place] of shown) if ((letter === 'L') === isLogo) symbol(pen, look, letter, place);
}

/** Water streams up a reel that is held for the chest that may come. */
function stream(pen, { left, top, cellWide, foot }, reel, millis) {
    const x = left + cellWide * reel;
    const glow = pen.createLinearGradient(x, 0, x + cellWide, 0);
    for (const [at, color] of [[0, '#8ff4ffcc'], [.12, '#2a9dff88'], [.5, '#1262ff44'], [.88, '#2a9dff88'], [1, '#8ff4ffcc']]) glow.addColorStop(at, color);

    pen.save();
    pen.globalCompositeOperation = 'lighter';
    pen.fillStyle = glow;
    pen.fillRect(x, top, cellWide, foot - top - 22);
    for (let drop = 0; drop < 46; drop++) {
        const [seed, across] = [uneven(drop * 91.7), uneven(drop * 37.3)];
        pen.fillStyle = `rgb(200 245 255 / ${.25 + seed * .5})`;
        pen.beginPath();
        pen.arc(x + 14 + across * (cellWide - 28) + Math.sin(millis / 200 + drop) * 5, foot - (millis * (.55 + seed * .6) + seed * 4000) % (foot - top), 3 + seed * 8, 0, 2 * Math.PI);
        pen.fill();
    }
    pen.restore();
}

/** What leads to more lights up. */
function lit(pen, look, screen, since) {
    const beat = .5 + .5 * Math.sin(since / 160);

    for (const at of screen.lit) {
        const [x, y] = middle(look, at);
        const glow = pen.createRadialGradient(x, y, 20, x, y, 230);
        glow.addColorStop(0, `rgb(255 240 140 / ${.55 + .4 * beat})`);
        glow.addColorStop(1, 'rgb(255 190 40 / 0)');
        symbol(pen, look, letterAt(screen, at), [x, y], 1.04 + .08 * beat);
        pen.save();
        pen.globalCompositeOperation = 'lighter';
        pen.fillStyle = glow;
        pen.fillRect(x - 230, y - 230, 460, 460);
        pen.restore();
    }
}

const letterAt = ({ reels: all }, at) => {
    const { ring, at: top } = all[at % all.length];

    return ring[(top + Math.floor(at / all.length)) % ring.length];
};

/** The star of light that a logo bursts in, so many cells across, which turns as it goes. */
function star(pen, { cellHigh }, [x, y], size, alpha, millis) {
    if (alpha < FAINT || size <= 0) return;

    pen.save();
    pen.globalCompositeOperation = 'lighter';
    pen.translate(x, y);
    pen.rotate(millis / 1600);
    for (let ray = 0; ray < 12; ray++) {
        const long = cellHigh * size * (ray % 2 ? .62 : 1);
        const light = pen.createLinearGradient(0, 0, 0, -long);
        for (const [at, color] of [[0, `rgb(255 250 210 / ${alpha})`], [.45, `rgb(255 214 80 / ${alpha * .8})`], [1, 'rgb(255 170 20 / 0)']]) light.addColorStop(at, color);
        pen.fillStyle = light;
        pen.beginPath();
        pen.moveTo(-cellHigh * .16, 0);
        pen.lineTo(0, -long);
        pen.lineTo(cellHigh * .16, 0);
        pen.fill();
        pen.rotate(Math.PI / 6);
    }
    const core = pen.createRadialGradient(0, 0, 0, 0, 0, cellHigh * .7 * size);
    core.addColorStop(0, `rgb(255 236 140 / ${alpha * .9})`);
    core.addColorStop(1, 'rgb(255 170 30 / 0)');
    pen.fillStyle = core;
    pen.fillRect(-cellHigh * size, -cellHigh * size, 2 * cellHigh * size, 2 * cellHigh * size);
    pen.restore();
}

/** A white flash behind a logo, so far out in cells. */
function flash(pen, { cellHigh }, [x, y], size, alpha) {
    if (alpha < FAINT) return;

    const glow = pen.createRadialGradient(x, y, 0, x, y, cellHigh * size);
    for (const [at, color] of [[0, `rgb(255 255 255 / ${alpha})`], [.55, `rgb(255 252 230 / ${alpha * .8})`], [1, 'rgb(255 240 190 / 0)']]) glow.addColorStop(at, color);
    pen.fillStyle = glow;
    pen.fillRect(x - cellHigh * size, y - cellHigh * size, 2 * cellHigh * size, 2 * cellHigh * size);
}

/** Bubbles too small to pick that drift up from where one burst. */
function froth(pen, { cellWide, cellHigh }, [x, y], since) {
    pen.save();
    for (let drop = 0; drop < 9; drop++) {
        const seed = uneven(drop * 17.1 + x);
        const up = (since + seed * 900) % 900 / 900;
        pen.strokeStyle = `rgb(255 250 220 / ${.7 * (1 - up)})`;
        pen.lineWidth = 3;
        pen.beginPath();
        pen.arc(x + (uneven(drop * 7.7 + y) - .5) * cellWide * 1.4, y + cellHigh * (.5 - 1.3 * up), 5 + seed * 9, 0, 2 * Math.PI);
        pen.stroke();
    }
    pen.restore();
}

/** What turns wild from what was there, which is hot for a moment as it does. */
function turned(pen, look, at, since, was) {
    const { cellWide, cellHigh } = look;
    const done = clamp(since / (WILDS / 3), 0, 1);
    const hot = 1 - clamp(since / WILDS, 0, 1);
    const [x, y] = middle(look, at);

    symbol(pen, look, was, [x, y], 1, 1 - done);
    symbol(pen, look, 'WILD', [x, y], 1, done);
    if (hot < FAINT) return;

    symbol(pen, look, 'WILD', [x, y], 1.02, hot * done, true);
    pen.save();
    pen.globalCompositeOperation = 'lighter';
    const glow = pen.createRadialGradient(x, y, cellHigh * .2, x, y, cellHigh * .75);
    glow.addColorStop(0, 'rgb(255 90 20 / 0)');
    glow.addColorStop(.8, `rgb(255 80 10 / ${.55 * hot})`);
    glow.addColorStop(1, 'rgb(255 60 0 / 0)');
    pen.fillStyle = glow;
    pen.fillRect(x - cellWide / 2, y - cellHigh / 2, cellWide, cellHigh);
    pen.restore();
}

/** Bubbles as they rise, are blown, burst and turn wild, big ones too. */
function bubbles(pen, look, screen, times, millis) {
    const { bubbles: { before, rose, blown, bursts, next, big }, wilds, isHurried, cabinet } = screen;
    const { top, cellHigh, across, down } = look;
    const under = (reel) => [middle(look, reel)[0], top + cellHigh * (down + .5) - PEEKS];
    if (!times) {
        for (const at of wilds) symbol(pen, look, 'WILD', middle(look, at));
        for (const reel of next) symbol(pen, look, 'BUBBLE', under(reel));
        return;
    }

    const horn = hornOf(look, cabinet);
    const up = isHurried ? 1 : eased(millis / RISES);
    const isWild = millis >= times.wild;
    const since = millis - times.stood;
    // Each logo that a bubble bursts over, and each under a big one that does
    const logos = [...bursts, ...big.bursts.flatMap((at) => cellsOfBig(look, at).filter((cell) => letterAt(screen, cell) === 'L'))];
    const isBursting = logos.length > 0 && since >= 0 && !isWild;
    // A bubble over a logo is gone as it bursts
    const shows = (at, isBig = false) => !(isBursting && (isBig ? big.bursts : bursts).includes(at));

    // Those that were there are wild until they set off, and what goes off the top is seen a little longer
    for (const at of before) {
        const [x, y] = middle(look, at);
        const place = [x, y - cellHigh * up];
        if (at < across) {
            if (!isHurried) symbol(pen, look, 'BUBBLE', place, 1, 1 - eased(millis / 1500 - .2));
        } else if (!isWild && shows(at - across)) symbol(pen, look, 'BUBBLE', place);
        if (!isHurried && !isWild) symbol(pen, look, 'WILD', place, 1, 1 - eased(millis / 260));
    }
    // Big ones likewise, as a block
    for (const at of big.before) {
        const [x, y] = middleOfBig(look, at);
        const place = [x, y - cellHigh * up];
        if (at < across) {
            if (!isHurried) bigBubble(pen, look, place, 1 - eased(millis / 1500 - .2));
        } else if (!isWild && shows(at - across, true)) bigBubble(pen, look, place);
        if (!isHurried && !isWild) for (const cell of cellsOfBig(look, at)) symbol(pen, look, 'WILD', [middle(look, cell)[0], middle(look, cell)[1] - cellHigh * up], 1, 1 - eased(millis / 260));
    }
    for (const reel of rose) {
        const at = (down - 1) * across + reel;
        if (!isWild && shows(at)) symbol(pen, look, 'BUBBLE', [middle(look, reel)[0], lerp(under(reel)[1], middle(look, at)[1], up)]);
    }
    for (const reel of next) symbol(pen, look, 'BUBBLE', [under(reel)[0], under(reel)[1] + 94 * (1 - eased((millis - times.stood) / 500))], 1, clamp((millis - times.stood) / 200, 0, 1));

    // A big one swells at the horn, and then all leave it at once, over and down, each into its own place, as do those two cells wide after them
    const swelling = millis - BLOWS + BIG_BUBBLE;
    if ((blown.length || big.blown.length) && !isHurried && swelling >= 0 && millis < BLOWS) symbol(pen, look, 'BUBBLE', horn, lerp(.29, 1, Math.min(swelling / GROWS, 1)));
    for (const [index, [at, isBig]] of [...blown.map((at) => [at, false]), ...big.blown.map((at) => [at, true])].entries()) {
        const done = isHurried ? 1 : clamp((millis - BLOWS) / times.flights[index], 0, 1);
        if (!done || isWild || !shows(at, isBig)) continue;

        const by = eased(done);
        const bend = Math.sin(by * Math.PI);
        const [x, y] = isBig ? middleOfBig(look, at) : middle(look, at);
        const place = [lerp(horn[0], x, by) + bend * 90, lerp(horn[1], y, by) - bend * 150 * (1 - y / 1200)];
        if (isBig) bigBubble(pen, look, place); else symbol(pen, look, 'BUBBLE', place);
    }

    if (isBursting) {
        const risenBig = big.before.map((at) => at - across).filter((at) => at >= 0);
        const settled = new Set([...before.map((at) => at - across), ...rose.map((reel) => (down - 1) * across + reel), ...blown, ...[...risenBig, ...big.blown].flatMap((at) => cellsOfBig(look, at))]);
        const spread = clamp((since - SPREADS[0]) / (SPREADS[1] - SPREADS[0]), 0, 1);
        const lights = clamp((since - LIGHTS[0]) / (LIGHTS[1] - LIGHTS[0]), 0, 1);
        for (const at of logos) {
            const swells = curve(SWELLS, since);
            star(pen, look, middle(look, at), curve(SHINES, since), clamp(curve(SHINES, since), 0, 1), since);
            flash(pen, look, middle(look, at), lerp(.9, 1.25, clamp((since - FLASHES[0][0]) / 400, 0, 1)), curve(FLASHES, since));
            if (since > SPREADS[0]) froth(pen, look, middle(look, at), since);

            pen.save();
            pen.translate(...middle(look, at));
            pen.rotate(-.12 * (swells - 1));
            symbol(pen, look, 'L', [0, 0], swells, 1 - lights);
            symbol(pen, look, 'LIT', [0, 0], swells, lights);
            pen.restore();
        }
        // Each comes out of the nearest that burst, over what is under it
        if (spread > 0) for (const at of wilds) {
            if (settled.has(at) || logos.includes(at)) continue;
            const to = middle(look, at);
            const from = middle(look, logos.reduce((near, each) => (far(middle(look, each), to) < far(middle(look, near), to) ? each : near)));
            const by = .35 + .65 * eased(spread);
            symbol(pen, look, 'BUBBLE', [lerp(from[0], to[0], by), lerp(from[1], to[1], by)], lerp(.8, 1, spread), .15 + .85 * spread ** 2);
        }
    }
    if (isWild) for (const at of wilds) turned(pen, look, at, millis - times.wild, logos.includes(at) ? 'LIT' : 'BUBBLE');
}

/** A line that won, with a frame around all that is on it, and so much lit up, from 0 to 1. */
function won(pen, look, screen, { rows, count }, beat) {
    const cells = [...rows].slice(0, count).map((row, reel) => row * look.across + reel);

    for (const at of cells) {
        if (screen.wilds.includes(at)) continue;
        const letter = letterAt(screen, at) === 'L' ? 'LIT' : letterAt(screen, at);
        symbol(pen, look, letter, middle(look, at), 1 + .06 * beat);
        if (letter !== 'LIT') symbol(pen, look, letter, middle(look, at), 1 + .06 * beat, .45 * beat, true);
    }
    for (const at of [...cells].reverse()) symbol(pen, look, 'FRAME', middle(look, at));
    for (const at of cells) if (screen.wilds.includes(at)) symbol(pen, look, 'WILD', middle(look, at), 1 + .05 * beat);
}

/** Coins come up from below and down again. */
function coins(pen, { wide }, millis) {
    for (let coin = 0; coin < 26; coin++) {
        const seed = (by) => uneven(coin * 12.9898 + by * 78.233);
        const round = 1500 + seed(1) * 900;
        const flown = (millis + seed(2) * round) % round / round;
        const size = 52 + seed(7) * 34;
        pen.save();
        pen.translate(wide / 2 + (seed(3) - .5) * wide * 1.3 * flown + (seed(4) - .5) * 300, 760 - 900 * (.55 + seed(5)) * flown + 1500 * flown * flown);
        pen.rotate(seed(8) * 3 + millis / 700);
        pen.scale(1, .18 + .82 * Math.abs(Math.cos(millis / (70 + seed(6) * 60) + coin)));
        const gold = pen.createRadialGradient(-size * .3, -size * .3, 0, 0, 0, size);
        for (const [at, color] of [[0, '#fff7b0'], [.5, '#ffd21f'], [.85, '#d98f00'], [1, '#8a4d00']]) gold.addColorStop(at, color);
        pen.fillStyle = gold;
        pen.beginPath();
        pen.arc(0, 0, size, 0, 2 * Math.PI);
        pen.fill();
        Object.assign(pen, { lineWidth: 5, strokeStyle: '#a8690099' });
        pen.beginPath();
        pen.arc(0, 0, size * .76, 0, 2 * Math.PI);
        pen.stroke();
        pen.restore();
    }
}

/** How much of a big win is still seen, as it goes away after it is counted. */
const fading = (times, millis) => clamp(1 - (millis - times.done - STAYS) / GOES, 0, 1);

function bigWin(pen, look, { pays, bet }, times, millis) {
    const { wide, foot } = look;
    const since = millis - times.pays;
    const left = fading(times, millis);
    if (!times.isBig || since < 0 || left < FAINT) return;

    const glow = pen.createRadialGradient(wide / 2, 760, 0, wide / 2, 700, 900);
    for (const [at, color] of [[0, '#ffb02acc'], [.45, '#ff7a0055'], [1, '#3a120000']]) glow.addColorStop(at, color);
    pen.save();
    pen.globalAlpha = left;
    pen.fillStyle = glow;
    pen.fillRect(0, 0, wide, foot);
    coins(pen, look, millis);

    const beat = 1 - .28 * Math.abs(Math.cos(since / 900 * Math.PI / 2)) ** 6;
    gilt(pen, pays >= 10 * bet ? 'MASSIVE WIN!' : 'HUGE WIN!', wide / 2, 400, 330 * eased(since / 450) * beat, { most: wide - 40, edge: '#5a2a00', colors: ['#fffef0', '#ffef8a', '#ffc400', '#d98200'] });
    gilt(pen, spaced(counted(pays, times, millis)), wide / 2, 740, 270, { edge: RUST, colors: WON });
    pen.restore();
}

/** How much of what a spin `pays` has been counted. */
const counted = (pays, times, millis) => Math.round(pays * clamp((millis - times.pays) / Math.max(times.done - times.pays, 1), 0, 1));

/** Its player's credits, what this spin or these free games have won, and what is bet, with the badge of the horn over them. */
function meters(pen, { wide: width, high, foot, badge, badgeAt }, { credits, won: before, bet, free, bubbles: { isBoosted } }, sum, line) {
    pen.fillStyle = colored(pen.createLinearGradient(0, foot, 0, high), ...(free ? ['#5a3208', '#241002'] : ['#2b1150', '#0d0630']));
    pen.fillRect(0, foot, width, high - foot);

    const right = isBoosted ? badgeAt[0] + 12 : width - 24;
    const all = [
        ['CREDIT', spaced(credits), 24, 440],
        [line ? `LINE ${line.line} PAYS ${spaced(line.pays)}` : 'WIN', spaced(before + sum), 482, right - 482 - 324],
        [free ? 'FREE GAMES' : 'TOTAL BET', free ? `${free.played} of ${free.of}` : spaced(bet), right - 306, 306],
    ];
    all.forEach(([words, value, x, wide], place) => {
        const isWin = place === 1;
        Object.assign(pen, { fillStyle: isWin ? '#0a1f63' : '#07103a', strokeStyle: isWin ? '#ffd23a' : '#b98a2c', lineWidth: isWin ? 6 : 4 });
        pen.beginPath();
        pen.roundRect(x, foot + 14, wide, high - foot - 28, 16);
        pen.fill();
        pen.stroke();
        gilt(pen, value, x + wide / 2, foot + 68, isWin ? 104 : 80, { colors: WHITE, edge: INK, most: wide - 30 });
        gilt(pen, words, x + wide / 2, foot + 134, 42, { colors: ['#ffe9a0', '#ffd45a'], edge: INK, weight: 700, most: wide - 20 });
    });
    if (isBoosted) put(pen, badge, badgeAt);
}

/** The reels after so many `millis`, once they are at rest with the best line it won. */
function spun(pen, look, screen, millis, isAtRest) {
    const { wide, foot } = look;
    const { free, lines, credits, won: before } = screen;
    const times = timesOf(screen);
    const since = times ? millis - times.wild : -1;
    const line = since >= 0 && lines[isAtRest ? 0 : Math.floor(since / LINE) % lines.length];
    const sum = times ? counted(screen.pays, times, millis) : 0;

    put(pen, free ? look.free : look.paid, [0, 0, wide, foot]);
    pen.save();
    pen.beginPath();
    pen.rect(...look.window);
    pen.clip();
    if (times?.isBig && millis > times.pays) {
        const near = 1 + .07 * eased((millis - times.pays) / GOES) * fading(times, millis);
        pen.translate(wide / 2, foot / 2);
        pen.scale(near, near);
        pen.translate(-wide / 2, -foot / 2);
    }
    reels(pen, look, screen, times?.stops ?? [], millis);
    if (times) for (const reel of screen.held) if (millis > times.stops[reel - 1] && millis < times.stops[reel]) stream(pen, look, reel, millis);
    if (since > 0) lit(pen, look, screen, isAtRest ? 0 : since);
    bubbles(pen, look, screen, times, millis);
    if (line) won(pen, look, screen, line, isAtRest ? 0 : Math.sin(since / LINE % 1 * Math.PI));
    pen.restore();
    if (times) bigWin(pen, look, screen, times, millis);

    // What leads to more is only added once that is over, as is what free games win
    meters(pen, look, { ...screen, credits: credits + (free || screen.lit.length ? 0 : sum) }, sum, line);

    // Safari paints gilt words white at the faintest
    const by = isAtRest ? 1 : eased(millis / 450);
    if (free?.isOver && by >= FAINT) {
        pen.save();
        pen.globalAlpha = by;
        pen.fillStyle = '#3a1500b0';
        pen.fillRect(0, 0, wide, foot);
        gilt(pen, 'FREE GAMES WON', wide / 2, 330, 190 * by, { most: wide - 80 });
        gilt(pen, spaced(before), wide / 2, 590, 300 * by, { edge: RUST, colors: WON });
        pen.restore();
    }
}

/** What each canvas has of the bubbles that its player picks: since when they rise, those that are gone, and what they hid, where and since when. */
const picks = new WeakMap();

// As in How to play, where nothing goes on moving by itself
const isStillWanted = (canvas) => matchMedia('(prefers-reduced-motion: reduce)').matches || Boolean(canvas.closest('.shows'));
// Each canvas's screen, read again only once it changes, since it is asked for every frame
const read = new WeakMap();
const propOf = (canvas) => {
    const told = canvas.parentElement.dataset.prop;
    if (read.get(canvas)?.told !== told) read.set(canvas, { told, prop: JSON.parse(told) });

    return read.get(canvas).prop;
};
const canPick = (canvas) => {
    const { bonus, isAside } = propOf(canvas);

    return bonus && !bonus.isOver && !isAside;
};
const isPicking = (canvas) => canPick(canvas) && !isStillWanted(canvas);

/** How long bubbles have risen for by now: where nothing is to move, only as others are picked. */
const riseOf = ({ since, gone }, canvas) => COME + (isStillWanted(canvas) ? EVERY * gone.size : performance.now() - since);

/** The bubbles seen on a screen of that `look` after they have come for so many milliseconds, each by its number, with where it is. */
function risen({ high }, millis, gone) {
    const last = Math.floor(millis / EVERY);

    return Array.from({ length: Math.ceil(RISING / EVERY) + 1 }, (_, back) => last - back).filter((bubble) => bubble >= 0 && !gone.has(bubble)).map((bubble) => {
        const x = LANES[bubble % LANES.length] + (uneven(bubble + 1) - .5) * 120;

        return [bubble, [x + 26 * Math.sin(millis / 700 + x), lerp(high + 150, -150, (millis - bubble * EVERY) / RISING)]];
    });
}

// Heard as it is tapped, as the app's SlotFace has it, and not once the host has it
const popped = sound('slot_popped', 1);

/** Pops the bubble nearest to there, if there is one, which is gone at once, before what it hid is known. */
function pop(canvas, x, y) {
    const seen = picks.get(canvas);
    const look = lookOf(whole(propOf(canvas)));
    const near = seen && risen(look, propOf(canvas).isAside ? COME : riseOf(seen, canvas), seen.gone).filter(([, [, down]]) => down > 0 && down < look.high).sort(([, a], [, b]) => far(a, [x, y]) - far(b, [x, y]))[0];
    if (!near) return;

    seen.gone.add(near[0]);
    seen.taps.push(near[1]);
    return true;
}

addEventListener('pointerdown', ({ clientX, clientY }) => {
    const canvas = document.elementsFromPoint(clientX, clientY).find((element) => element.matches('.slotScreen canvas'));
    if (!canvas || !canPick(canvas)) return;

    const { left, top, width, height } = canvas.getBoundingClientRect();
    const { wide, high } = lookOf(whole(propOf(canvas)));
    if (!pop(canvas, (clientX - left) * wide / width, (clientY - top) * high / height)) return;

    popped();
    // Where nothing moves by itself, it is drawn again only now
    drawn.delete(canvas);
    redraw();
}, true);

/** The bubbles to pick, each of which hides free games, and what those picked hid. */
function picking(pen, look, canvas, { bonus, isAside }, millis) {
    const { wide: all, high } = look;
    const { picks: most, popped = [], isOver } = bonus;
    if (!picks.has(canvas)) picks.set(canvas, { since: performance.now(), gone: new Set(), taps: [], told: popped.slice(0, -1).map(() => undefined) });
    const seen = picks.get(canvas);
    while (seen.told.length < popped.length) {
        // One picked by a key is any of them
        if (!seen.taps.length) pop(canvas, all / 2, high / 2);
        seen.told.push({ place: seen.taps.shift() ?? [all / 2, high / 2], since: performance.now() });
    }

    const games = gamesOf(bonus);
    put(pen, look.sea, look.seaAt);
    if (isOver && millis > SHOWN) {
        const by = Math.max(eased((millis - SHOWN) / OPENS), FAINT);
        const wide = 1500 * lerp(.7, 1, by);
        const tall = wide * 492 / 900;
        pen.globalAlpha = by;
        put(pen, look.mermaids, [(all - wide) / 2, (high - tall) / 2, wide, tall]);
        gilt(pen, `${games}`, all / 2 - 4, high / 2, 205 * wide / 1500, { edge: '#6a2500', colors: ['#ffe9a0', '#ffb62e', '#ff7a00'] });
        pen.globalAlpha = 1;
    } else {
        const rise = isAside ? COME : riseOf(seen, canvas);
        for (const [bubble, place] of risen(look, rise, seen.gone)) symbol(pen, look, 'PICK', place, 1.12 + .02 * Math.sin(rise / 260 + bubble));
        seen.told.forEach((told, at) => {
            const by = told && (performance.now() - told.since) / SHOWN;
            if (!told || by > 1 || isAside) return;

            const { games: more, picks: extra } = popped[at];
            const words = extra ? [`+${extra}`, 'EXTRA', extra > 1 ? 'PICKS' : 'PICK'] : [`+${more}`, 'FREE', more > 1 ? 'GAMES' : 'GAME'];
            words.forEach((word, row) => gilt(pen, word, clamp(told.place[0], 200, all - 200), Math.max(told.place[1], 340) - 110 * by + (row - 1) * 92, 96 * eased(by * 5), { edge: extra ? '#5b1a80' : RUST }));
        });
    }
    gilt(pen, `FREE GAMES: ${games}`, 40, 62, 92, { align: 'left', edge: RUST });
    gilt(pen, `Pick ${Math.min(popped.length + 1, most)} of ${most}`, all - 40, 62, 92, { align: 'right', edge: '#4a1a80', colors: ['#fff', '#e8c8ff', '#c88aff'] });
}

/** What each canvas shows, for one where nothing moves not to be drawn again. */
const drawn = new WeakMap();

function draw(canvas) {
    const [going] = canvas.getAnimations();
    const screen = whole(propOf(canvas));
    const look = lookOf(screen);
    const key = `${SHEETS.filter((sheet) => picture(look[sheet])).length} ${canvas.width} ${canvas.parentElement.dataset.prop}`;
    if (!going && !isPicking(canvas) && drawn.get(canvas) === key) return;

    const all = lasts(screen);
    const millis = going ? going.effect.getComputedTiming().progress * all : all;
    const pen = canvas.getContext('2d');

    pen.setTransform(canvas.width / look.wide, 0, 0, canvas.width / look.wide, 0, 0);
    pen.clearRect(0, 0, look.wide, look.high);
    if (screen.bonus) picking(pen, look, canvas, screen, millis);
    else {
        picks.delete(canvas);
        spun(pen, look, screen, millis, !going);
    }
    drawn.set(canvas, going ? undefined : key);
}

/** The screen of a slot machine, on which nothing moves until it is `spinning`. */
export function slotted(prop) {
    redraw();
    const fine = prop.isAside ? FINE_ASIDE : FINE;
    const { wide, high } = lookOf(whole(prop));

    return h('canvas', { width: Math.round(wide * fine), height: Math.round(high * fine) });
}

/** Has the machine on that `canvas` go, for as long as an animation of it lasts that shows nothing itself. */
export function spinning(canvas) {
    for (const each of canvas.getAnimations()) each.cancel();
    canvas.animate([], { duration: lasts(whole(propOf(canvas))) });
    redraw();
}
