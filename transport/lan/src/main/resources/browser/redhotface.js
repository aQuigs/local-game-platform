import { clamp, colored, minus, nth, spaced } from './live.js';
import { BONUS, LINE_EVERY, STANDS, WILD, counted, letter, under } from './money.js';
import { gilt } from './screens.js';

// The screen of Triple Red Hot 7s, as the app's RedHotFace.kt has it: a change to one is a change to both. Lengths are in pixels of a film of it squared up, or on its reels
// of IGT's pictures of those, and times in milliseconds

export const [RED_WIDE, RED_HIGH] = [1920, 1200];

// Where the reels are, how much larger than in IGT's pictures, how wide all of them are and how high, how wide each is and how far apart, and how high a place on it
const [LEFT, TOP, LARGER] = [79, 190, 1.1];
const [ACROSS, DOWN, REEL, APART, CELL] = [1602, 624, 500, 552, 156];

// How many places go by in a second, how long a reel takes to settle once it stops and by how much, and how long a bonus that lands is lively
const [SPEED, SETTLES, OVERSHOOTS, LANDS] = [21, 200, .13, 900];

// How long after it is won the fire of the free games comes, and how long that takes, and in one how long after its reels set off the fire turns to its color, how long that takes, and when
// how much it pays bursts out
const [COMES, COMES_FOR, TURNS, TURNS_FOR, BURSTS] = [1600, 500, 500, 650, 150];

// How long a picture of anything that burns lasts, and how many a burst has, the last of which are over and over
const [FRAME, BURST, BURNS] = [66, 24, 12];

// The colors of a free game by how many times as much it pays, from that of what burns there at its edges to its middle: the fire around the reels, as in films of the machine in casinos,
// the burst, and the panel from its flames down
const COLORS = {
    2: { fire: [[10, 92, 120], [79, 230, 238]], burst: [[0, 207, 222], [255, 255, 255]], panel: [[56, 220, 214], [150, 248, 240]] },
    3: { fire: [[26, 106, 16], [60, 240, 36]], burst: [[0, 218, 0], [248, 255, 123]], panel: [[47, 212, 42], [184, 248, 76]] },
    4: { fire: [[236, 140, 30], [255, 250, 92]], burst: [[250, 213, 9], [255, 255, 149]], panel: [[255, 194, 58], [255, 244, 134]] },
    5: { fire: [[192, 26, 16], [255, 110, 48]], burst: [[231, 73, 0], [255, 207, 53]], panel: [[255, 90, 42], [255, 172, 104]] },
    6: { fire: [[112, 16, 106], [248, 28, 192]], burst: [[231, 0, 85], [255, 187, 85]], panel: [[212, 20, 184], [255, 78, 164]] },
    7: { fire: [[106, 4, 0], [242, 32, 22]], burst: [[218, 0, 1], [255, 214, 6]], panel: [[240, 32, 28], [255, 58, 34]] },
};
// Whatever another device says that it pays
const colorsOf = ({ times }) => COLORS[times] ?? COLORS[2];
const BLACK = [0, 0, 0];

// Sheets of what burns, in shades of gray for it to be colored: how large a picture is, and how many there are across and down
const FIRE = { name: 'redhotfire', size: [500, 230], sheet: [4, 3] };
const SPITFIRE = { name: 'redhotburst', size: [260, 180], sheet: [8, 3] };

// Where the fire is around the reels, and where the flames along its top are again over the panel, down to where that only glows
const FIRE_AT = [-146.5, -43.2, 2201, 1043];
const [FLAMES_AT, FLAMES_FROM, GLOWS, GLOWS_TO] = [[-90, 914, 2100, 653], 896, 1046, 1188];
const FLAMES = [0, FLAMES_FROM, RED_WIDE, 168];
const PANEL = [0, 900, RED_WIDE, 300];

const ORDER = 'T321bw*';
const [BANNER, SAYS_AT] = [['PAID', 'FREE', 'WON', 'MORE'], [500, 0, 1400, 150]];
const GOLD = { colors: ['#fff6a8', '#ffd21f', '#f79a10', '#e8640a'], edge: '#5c1600' };
const WHITE = { colors: ['#fff', '#fff'], edge: '#000' };
const LIT = { colors: ['#ff4a3a', '#ff4a3a'], edge: '#070205' };

/** The outline of the panel so far within its edge, with a step up in the middle of it. */
function outline(inset) {
    const [left, right, top, foot, step, corner] = [14 + inset, 1906 - inset, 940 + inset, 1188 - inset, 906 + inset, 26];
    const path = new Path2D();
    path.moveTo(left + corner, top);
    for (const [x, y] of [[690, top], [716, step], [1164, step], [1190, top], [right - corner, top]]) path.lineTo(x, y);
    path.quadraticCurveTo(right - corner, top + corner, right, top + corner);
    path.lineTo(right, foot - corner);
    path.quadraticCurveTo(right - corner, foot - corner, right - corner, foot);
    path.lineTo(left + corner, foot);
    path.quadraticCurveTo(left + corner, foot - corner, left, foot - corner);
    path.lineTo(left, top + corner);
    path.quadraticCurveTo(left + corner, top + corner, left + corner, top);
    path.closePath();

    return path;
}
const [EDGE, LINES] = [outline(0), [[outline(4), 9, '#ff2a22'], [outline(12), 5, '#39c8f0']]];

function clipped(pen, [x, y, wide, high], paint) {
    pen.save();
    pen.beginPath();
    pen.rect(x, y, wide, high);
    pen.clip();
    paint();
    pen.restore();
}

const rgb = (color) => `rgb(${color.join(' ')})`;

// A sheet of paper for each sheet of what burns, to color it on before it is put on the screen
const papers = new Map();

/** Puts a `picture` of what burns at `box`, once `color` has colored it, for which its `gray` can be laid on it again some way. */
function burnt(pen, put, { name, size: [wide, high], sheet }, picture, box, color) {
    if (!papers.has(name)) papers.set(name, Object.assign(document.createElement('canvas'), { width: wide, height: high }));
    const paper = papers.get(name).getContext('2d');
    const gray = (way) => {
        paper.globalCompositeOperation = way;
        return put(paper, name, [0, 0, wide, high], ...nth(...sheet, picture));
    };

    paper.clearRect(0, 0, wide, high);
    if (!gray('source-over')) return;

    color(paper, gray);
    gray('destination-in');
    pen.drawImage(paper.canvas, ...box);
}

/** The same, colored from its darkest to its lightest. */
const tinted = (pen, put, sheet, picture, box, [dark, light]) => burnt(pen, put, sheet, picture, box, (paper) => {
    for (const [way, color] of [['multiply', minus(light, dark)], ['lighter', dark]]) {
        Object.assign(paper, { globalCompositeOperation: way, fillStyle: rgb(color) });
        paper.fillRect(0, 0, ...sheet.size);
    }
});

/** All colors at once, which move down over so large a place, over and over, each time `over` the last by so much for no seam to show. */
function everyColor(pen, put, [x, y, wide, high], now, over = 1) {
    const tall = high * .8;
    const by = Math.round(now / 1000 * high * .55 % tall);
    for (const top of [by - tall, by, by + tall]) put(pen, 'redhotcolors', [x, y + top, wide, tall + over]);
}

/** The fire in all colors at once, twice as light. */
const manyColored = (pen, put, box, now) => burnt(pen, put, FIRE, Math.floor(now / FRAME), box, (paper, gray) => {
    gray('lighter');
    paper.globalCompositeOperation = 'multiply';
    everyColor(paper, put, [0, 0, ...FIRE.size], now, 0);
});

/** What burns in a `box`: in its own color as far up as that has `risen`, and above that in every color. */
function burning(pen, [x, y, wide, high], risen, inItsOwn, inEvery) {
    if (risen < 1) clipped(pen, [x, y, wide, high * (1 - risen)], inEvery);
    if (risen > 0) clipped(pen, [x, y + high * (1 - risen), wide, high * risen], inItsOwn);
}

/**
 * The fire of the free games after so many `millis`, if any: how much it shows, how far it has turned to the color of what this one pays, and for how long that has been bursting out, or
 * `Infinity` once it only burns on, as in one whose reels were stopped.
 */
function fireOf({ free, spins, rests }, millis) {
    if (!free || free.isOver && millis === Infinity) return undefined;
    if (free.isOver) return { alpha: 1, turned: 0 };
    if (!free.played) return millis > COMES ? { alpha: Math.min((millis - COMES) / COMES_FOR, 1), turned: 0 } : undefined;

    const since = rests ? millis - spins[0].from : Infinity;
    return { alpha: 1, turned: clamp((since - TURNS) / TURNS_FOR, 0, 1), burst: since - BURSTS };
}

function symbol(pen, put, which, x, y, alpha = 1) {
    if (!ORDER.includes(which)) return;

    pen.globalAlpha = alpha;
    put(pen, 'redhotsymbols', [x, y - CELL, REEL, CELL * 2], ORDER.length, 1, ORDER.indexOf(which));
    pen.globalAlpha = 1;
}

/** A symbol that is lively for so long: one that wins turns in its fire, and a bonus splashes. */
function lively(pen, put, [which, x, y, since]) {
    const box = [x, y - CELL, REEL, CELL * 2];
    const frame = Math.floor(since / FRAME);
    const isRed = '321'.includes(which);

    if (which === WILD) return put(pen, 'redhotwild', [x - 125, y - 234, 750, 468], ...nth(8, 2, Math.min(frame, 15)));
    if (which === BONUS) return put(pen, 'redhotbonus', [x, y - CELL, 625, 391], ...nth(9, 3, frame));

    if (isRed) put(pen, 'redhotblaze', box, ...nth(6, 2, frame));
    put(pen, 'redhotturns', box, 12, 5, Math.min(Math.floor(since / 60), 11), ORDER.indexOf(which) - 1);
    if (isRed) put(pen, 'redhotribbon', box);
}

/** What shows on a reel, but for what is lively, which goes over its glass: each of those with where, and since when. */
function drawReel(pen, put, reels, reel, millis, line, isTelling) {
    const [, { at: stands, stops, from }] = under(reels, millis);
    const stop = stops[reel];
    const isTurned = stop !== STANDS;
    const x = APART * reel;
    const goes = isTurned ? Math.round((stop - from) * SPEED / 1000) : 0;
    const past = isTurned ? millis - stop : Infinity;
    // It settles as it stops
    const ahead = past < 0 ? goes * Math.min(-past / (stop - from), 1) : past < SETTLES ? -OVERSHOOTS * Math.sin(past / SETTLES * 2 * Math.PI) * (1 - past / SETTLES) : 0;
    const all = [];

    for (let row = -2; row <= 5; row++) {
        const at = Math.floor(ahead) + row;
        const y = CELL * (at - ahead + 1);
        const which = at < goes ? letter(reels, reel, stands[reel] + at) : letter(reels, reel, reels.from[reel] + at - goes);
        const isSeen = at >= 0 && at < 3 && past >= 0;
        if (isSeen && which === BONUS && (isTelling || past < LANDS)) all.push([which, x, y, isTelling ? millis : past]);
        else if (isSeen && line && Number(line.rows[reel]) === at && ORDER.includes(which)) all.push([which, x, y, line.since]);
        else if (ahead > .6 && ahead < goes) for (const by of [-.34, 0, .34]) symbol(pen, put, which, x, y + by * CELL, .42);
        else symbol(pen, put, which, x, y);
    }

    return all;
}

/** One of its five lines, across the glass. */
function across(pen, rows) {
    const y = (row) => CELL * (Number(row) + 1);
    const path = new Path2D();
    path.moveTo(-20, y(rows[0]));
    [...rows].forEach((row, reel) => path.lineTo(APART * reel + REEL / 2, y(row)));
    path.lineTo(ACROSS + 20, y(rows[2]));
    for (const [lineWidth, strokeStyle] of [[13, '#050a3c'], [7, '#4f8dff'], [2.5, '#d8e8ff']]) {
        Object.assign(pen, { lineWidth, strokeStyle, lineJoin: 'round' });
        pen.stroke(path);
    }
}

/** What the machine says on its panel. */
function saying({ free, spins, bet, isBonus, rests, waits }, millis) {
    if (free?.isOver) return 'GAME OVER';
    if (free) return free.played ? `FREE GAME ${free.played} OF ${free.of}` : millis < Infinity ? 'BONUS TRIGGERED!' : 'PRESS START';
    if (!spins.length) return `PLAY ${bet} CREDITS`;
    return millis < rests + waits ? 'GOOD LUCK!' : isBonus ? 'BONUS TRIGGERED!' : 'GAME OVER';
}

/** The panel under the reels, on `fire` in a free game, with how much that pays bursting out of it. */
function drawPanel(pen, put, reels, millis, now, fire, line) {
    const { free, spins, bet, credits, pays, won, isBonus, rests, waits } = reels;
    if (fire) {
        const frame = Math.floor(now / FRAME);
        pen.save();
        pen.clip(EDGE);
        pen.fillStyle = '#3a0a78';
        pen.fillRect(...PANEL);
        burning(pen, [0, FLAMES_FROM, RED_WIDE, 300], Math.min(fire.turned * 2, 1), () => {
            pen.fillStyle = colored(pen.createLinearGradient(0, GLOWS, 0, GLOWS_TO), ...colorsOf(free).panel.map(rgb));
            pen.fillRect(0, GLOWS, RED_WIDE, 200);
            clipped(pen, FLAMES, () => tinted(pen, put, FIRE, frame, FLAMES_AT, [BLACK, colorsOf(free).panel[0]]));
        }, () => {
            clipped(pen, [0, GLOWS, RED_WIDE, 200], () => everyColor(pen, put, [0, FLAMES_FROM, RED_WIDE, 300], now));
            clipped(pen, FLAMES, () => manyColored(pen, put, FLAMES_AT, now));
        });
        pen.restore();
        for (const [path, lineWidth, strokeStyle] of LINES) {
            Object.assign(pen, { lineWidth, strokeStyle });
            pen.stroke(path);
        }

        if (fire.burst >= 0) {
            const at = Math.floor(fire.burst / FRAME);
            const goes = at < BURST ? at : BURNS + frame % BURNS;
            // The number bursts out with it
            const out = clamp((fire.burst - 120) / 380, 0, 1);
            const size = out < 1 ? out * (1 + .35 * Math.sin(out * Math.PI)) : 1 + .025 * Math.sin(now / 160);
            tinted(pen, put, SPITFIRE, goes, [505, 764, 1030, 713], colorsOf(free).burst);
            put(pen, 'redhottimes', [944 - 268 * size, 1048 - 145 * size, 536 * size, 290 * size], ...nth(3, 2, free.times - 2));
        }
    }
    put(pen, 'redhotpanel', PANEL, 1, 2, 0, fire ? 1 : 0);

    const paid = counted(reels, millis);
    const isDone = free?.isOver && millis === Infinity;
    [5, bet / 5, bet].forEach((much, at) => gilt(pen, `${much}`, 150 + 190 * at, 1047, 50, LIT));
    gilt(pen, `$${spaced(credits + (isDone || !free && !isBonus ? paid : 0))}`, 1330, 1047, 50, { ...LIT, most: 232 });
    gilt(pen, saying(reels, millis), 340, 1132, 54, { ...WHITE, isSlanted: true, most: 610 });
    gilt(pen, spaced(free?.isOver ? pays : won + paid), 1682, 1088, 132, { ...GOLD, most: 360 });
    if (pays && spins.length && millis >= rests + waits) {
        [`GAME PAYS ${spaced(pays)}`, ...(line ? [`LINE ${line.line} PAYS ${spaced(line.pays)}`] : [])].forEach((text, row) => gilt(pen, text, 1330, 1108 + 40 * row, 34, { ...WHITE, most: 270 }));
    }
}

export function drawRedHot(pen, put, reels, millis, now) {
    const { free, lines, rests, waits, isBonus } = reels;
    const since = millis - rests - waits;
    const shown = since >= 0 && lines.length ? { ...lines[millis === Infinity ? 0 : Math.floor(since / LINE_EVERY) % lines.length], since: since % LINE_EVERY } : undefined;
    // Once nothing moves, those of a line are as they stand
    const line = millis === Infinity ? undefined : shown;
    const isTelling = reels.isTelling && millis < Infinity;
    const fire = fireOf(reels, millis);

    const onReels = (paint) => {
        pen.save();
        pen.translate(LEFT, TOP);
        pen.scale(LARGER, LARGER);
        paint();
        pen.restore();
    };
    const moves = [];
    onReels(() => clipped(pen, [0, 0, ACROSS, DOWN], () => {
        pen.fillStyle = '#fff';
        pen.fillRect(0, 0, ACROSS, DOWN);
        for (const reel of reels.from.keys()) moves.push(...drawReel(pen, put, reels, reel, millis, line, isTelling));
    }));
    put(pen, 'redhotglass', [0, 0, RED_WIDE, RED_HIGH]);
    onReels(() => {
        if (shown) across(pen, shown.rows);
        for (const each of moves) lively(pen, put, each);
        // The last reel is awaited behind two bonuses
        const [, { stops }] = under(reels, millis);
        if (reels.isHeld && millis > stops[1] + SETTLES && millis < stops[2]) put(pen, 'redhotring', [APART * 2 - 70, -78, 645, 765], ...nth(11, 2, Math.floor(millis / FRAME)));
    });

    if (fire) {
        pen.save();
        pen.globalAlpha = fire.alpha;
        burning(pen, FIRE_AT, fire.turned, () => tinted(pen, put, FIRE, Math.floor(now / FRAME), FIRE_AT, colorsOf(free).fire), () => manyColored(pen, put, FIRE_AT, now));
        pen.restore();
    }
    put(pen, 'redhotlogo', [6, 2, 418, 250]);
    const says = reels.isTelling && free.played ? 'MORE' : free && !free.played || isBonus && !free && since >= 0 ? 'WON' : fire ? 'FREE' : 'PAID';
    put(pen, 'redhotheads', SAYS_AT, 1, BANNER.length, 0, BANNER.indexOf(says));
    drawPanel(pen, put, reels, millis, now, fire, shown);

    const over = [LEFT + 8, TOP + 6, ACROSS * LARGER - 16, DOWN * LARGER - 12];
    if (free && !free.played && millis === Infinity) put(pen, 'redhotsign', over);
    if (free?.isOver && millis < Infinity) {
        pen.fillStyle = 'rgb(4 2 24 / .62)';
        pen.beginPath();
        pen.roundRect(...over, 20);
        pen.fill();
        gilt(pen, spaced(counted(reels, millis)), RED_WIDE / 2, TOP + DOWN * LARGER / 2, 440, { ...GOLD, most: 1700 });
    }
}
