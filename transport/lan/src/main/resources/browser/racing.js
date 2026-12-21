import { h } from './dom.js';
import { clamp, colored, live, outline } from './live.js';
import { GATE, LENGTHS, LOOKS, MILLIS, WIRE, isPhoto, lengths, margin, orderOf, ranFor } from './track.js';

// The screen that a race of horses is run on, as the app's RacingFace has it: a change to one is a change to both. Lengths are in squares of its board, of which it
// is so many wide, and as high between races

const [WIDE, REST] = [232, 40];

// From the top down: a bar with the title, what the camera sees, what the caller says, and a row for each horse
const [BAR, CAMERA, CALL, ROW] = [14, 148, 21, 14.75];
const HORSES = 8;
const HIGH = BAR + CAMERA + CALL + HORSES * ROW;

// How long it takes to come out over its board, and to go back
const COMES = 350;

// What shows less than this is left out, since Safari paints a shade white that is all but clear
const FAINT = .002;

// When it first says who leads, and what a horse's place is taken from, for its row to glide past another and never to stay over it: where it was at so many moments, so far apart
const SETTLES = GATE + 1200;
const [MOMENTS, MOMENT] = [8, 40];

// The pixels of its canvas to a square, and the pictures of each horse in racehorses.webp, one stride of so many milliseconds, that of one that stands, and where its nose and hooves are in them
const FINE = 5;
const [STRIDES, STRIDE, STANDS] = [12, 470, 10];
const [NOSE, HOOVES] = [.955, .935];
const SHAPE = 192 / 264;

// Of each number: its cloth, and the number on that
const CLOTHS = [['#f4f4f0', '#111'], ['#1b1b1d', '#fff'], ['#d3202a', '#fff'], ['#1f57c8', '#fff'], ['#f7d21e', '#111'], ['#18914a', '#fff'], ['#f07c1a', '#111'], ['#ee5fa7', '#111']];
const [GOLD, DARK, PALE, RED] = ['#ffd86b', '#0a1626', '#a9c2da', '#d3202a'];
const GILT = ['#ffe9a3', '#dca93a'];
const ON_GOLD = '#1c1503';
const GREENS = ['#1d7a4b', '#0d4a2c'];

// Of what the camera sees: how far down the far rail, the dirt, the lanes and the near rail are
const [RAIL, DIRT, FIRST_LANE, NEAR] = [45.4, 53, 79, 137.6];

// The pictures behind and under them: how wide and high each is, or how many lengths of the track the dirt goes on for before it is the same again, and how far the
// park and the stand go by with each length they run, since what is farther away goes by slower
const [PARK, STAND, SAME] = [{ wide: 620, high: 54, by: 4.7 }, { wide: 250, high: 50, by: 15 }, 6.4];

// Where the wire is on the screen once they are at it
const AT_WIRE = .7;

// How many of those in the stand may take a picture at once, and in which rows they are
const FLASHES = 34;
const SEATS = [23, 38, 41, 44];

const lerp = (a, b, by) => a + (b - a) * by;
const eased = (done) => clamp(done, 0, 1) ** 2 * (3 - 2 * clamp(done, 0, 1));
const uneven = (seed) => Math.abs(Math.sin(seed) * 43758.5453) % 1;

const { picture, put, redraw } = live('.horseRace canvas', () => {
    const screens = [...document.querySelectorAll('.horseRace canvas')];
    for (const canvas of screens) draw(canvas);
    if (screens.some((canvas) => canvas.getAnimations().length)) redraw();
});

/** A little lower than a canvas has the middle of a line, to be where the app has it. */
function text(pen, words, x, y, size, color, align = 'left', weight = 700, most) {
    Object.assign(pen, { fillStyle: color, textAlign: align, textBaseline: 'middle', font: `${weight} ${size}px Jost` });
    pen.fillText(words, x, y + size * .06, most);
}

function box(pen, x, y, wide, high, round, fill) {
    pen.fillStyle = fill;
    pen.beginPath();
    pen.roundRect(x, y, wide, high, round);
    pen.fill();
}

function dot(pen, x, y, radius, fill) {
    pen.fillStyle = fill;
    pen.beginPath();
    pen.arc(x, y, radius, 0, 7);
    pen.fill();
}

/** Those colors, evenly spread from so far down on over so much. */
const shaded = (pen, top, high, ...colors) => colored(pen.createLinearGradient(0, top, 0, top + high), ...colors);

function band(pen, x, y, wide, high, fill) {
    pen.fillStyle = fill;
    pen.fillRect(x, y, wide, high);
}

/** The number of a horse on its color, `size` wide about its middle. */
function cloth(pen, horse, x, y, size) {
    const [color, digit] = CLOTHS[horse];

    box(pen, x - size / 2, y - size / 2, size, size, size * .2, color);
    Object.assign(pen, { strokeStyle: '#0006', lineWidth: size * .05 }).stroke();
    text(pen, `${horse + 1}`, x, y, size * .8, digit, 'center', 900);
}

/** A horse with its nose and hooves there, in a picture so `wide`. */
const horseAt = (pen, horse, nose, hooves, wide, step) => put(pen, 'racehorses', [nose - wide * NOSE, hooves - wide * SHAPE * HOOVES, wide, wide * SHAPE], STRIDES, HORSES, step, horse);

/** How far down the hooves of a horse in its lane are, and how much nearer than most it is. */
const lane = (horse) => [lerp(FIRST_LANE, NEAR * .985, horse / (HORSES - 1)), lerp(.86, 1.08, horse / (HORSES - 1))];

/** What the camera sees after so many `millis`: from the front of the field back, and closer as the wire nears. */
function track(pen, race, millis) {
    const at = lengths(race, millis);
    const ran = ranFor(race, millis);
    const lead = Math.max(...at);
    const zoom = lerp(33, 47, eased((lead / LENGTHS - .72) / .2)) * lerp(1.14, 1, eased((millis - GATE) / 2500));
    const seen = WIDE / zoom;
    // The leader stays right of the middle, and so does the wire once they are at it
    const eye = Math.min(lead + lerp(.75, seen * .2, eased((millis - GATE) / 3000)), LENGTHS + seen * (1 - AT_WIRE)) - seen;
    const across = (length) => (length - eye) * zoom;
    const wire = across(LENGTHS);

    function rail(y, foot, thick, every, post) {
        band(pen, 0, foot - thick * .2, WIDE, thick * .8, '#2412044d');
        for (let i = Math.floor(eye / every); i <= (eye + seen) / every; i++) {
            band(pen, across(i * every), y, post, foot - y, '#c9ccd0');
            band(pen, across(i * every), y, post * .45, foot - y, '#fff');
        }
        band(pen, 0, y - thick / 2, WIDE, thick, shaded(pen, y - thick / 2, thick, '#fff', '#f3f4f5', '#a9afb6'));
    }

    for (let x = -(eye * PARK.by) % PARK.wide - PARK.wide; x < WIDE; x += PARK.wide) put(pen, 'racepark', [x, 0, PARK.wide + .3, PARK.high]);
    stand(pen, WIDE / 2 + (LENGTHS - eye - seen * AT_WIRE) * STAND.by, isPhoto(race) ? Math.min(millis, WIRE) : millis);
    for (let from = Math.floor(eye / SAME) * SAME; from < eye + seen; from += SAME) put(pen, 'racedirt', [across(from), DIRT, SAME * zoom + .3, CAMERA - DIRT]);
    band(pen, 0, DIRT, WIDE, CAMERA, shaded(pen, DIRT, CAMERA - DIRT, '#3a240e66', '#ffdba000', '#ffdba018', '#3a240e55'));
    rail(RAIL, DIRT + 1.6, 1.9, .9, 1.1);

    // The poles at each quarter of the way, the last of them red
    for (const quarter of [1, 2, 3]) {
        const x = across(LENGTHS * quarter / 4);
        for (let stripe = 0; stripe < 5; stripe++) band(pen, x, 28.4 + stripe * 4.6, 2.2, 4.8, stripe % 2 ? '#fff' : quarter === 3 ? RED : '#17764a');
        dot(pen, x + 1.1, 26.6, 2.6, '#fff');
        dot(pen, x + 1.1, 26.6, 1.9, GOLD);
    }
    if (wire < WIDE + 40) post(pen, wire);

    for (let horse = 0; horse < HORSES; horse++) runner(pen, horse, across(at[horse]), zoom, ran);
    // The numbers of those that are bet on, or of all where nobody is to know of any
    for (const horse of [...at.keys()].filter((horse) => !race.backed?.length || race.backed.includes(horse))) {
        const [hooves, near] = lane(horse);
        tag(pen, horse, across(at[horse]) - near * zoom * .6, hooves - near * zoom * 1.08);
    }
    if (across(.12) > -90) gate(pen, across(.12), clamp((millis - GATE) / 180, 0, 1));
    rail(CAMERA * .925, CAMERA * 1.06, 4, 1.55, 2.6);

    band(pen, 0, 0, WIDE, CAMERA, colored(pen.createRadialGradient(WIDE / 2, CAMERA / 2, 70, WIDE / 2, CAMERA / 2, 175), '#0000', '#0006'));

    around(pen, at);
    if (isPhoto(race) && millis > WIRE) {
        const since = millis - WIRE;
        pen.globalCompositeOperation = 'saturation';
        band(pen, 0, 0, WIDE, CAMERA, `rgb(128 128 128 / ${clamp(since / 200, 0, 1)})`);
        pen.globalCompositeOperation = 'source-over';
        band(pen, wire - .45, 0, .9, CAMERA, '#ff2a2a');
        band(pen, 0, 0, WIDE, CAMERA, `rgb(255 255 255 / ${clamp(1 - since / 450, 0, 1)})`);
    }
}

/** The stand by the wire with its middle there, where more and more of them take a picture as the horses come in. */
function stand(pen, middle, millis) {
    if (middle > WIDE + STAND.wide / 2) return;

    put(pen, 'racestand', [middle - STAND.wide / 2, 0, STAND.wide, STAND.high]);
    for (let i = 0; i < FLASHES; i++) {
        const on = Math.floor(millis / 110) + i * 7;
        if (clamp((millis - WIRE + 3500) / 2500, 0, 1) * uneven(on * 3.17 + i * 9.1) < .62) continue;

        const [x, y] = [middle - 96 + 192 * uneven(on * 1.31 + i), SEATS[(on + i) % SEATS.length] + 2 * uneven(on + i * 5)];
        dot(pen, x, y, 2.6, '#ffffff45');
        dot(pen, x, y, 1.1, '#fff');
    }
}

function post(pen, at) {
    const [top, foot] = [13, DIRT + 2];
    const square = (NEAR - foot) / 22;

    for (let row = 0; row < 22; row++) for (const column of [0, 1, 2]) band(pen, at + (column - 1.5) * 2.2, foot + row * square, 2.25, square + .1, (row + column) % 2 ? '#1a1512' : '#fbf7ee');
    band(pen, at - .9, top, 1.8, foot - top, '#f6f6f2');
    for (let y = top + 11; y < foot - 4; y += 7) band(pen, at - .9, y, 1.8, 3.5, RED);
    dot(pen, at, top + 1, 7.2, '#fff');
    dot(pen, at, top + 1, 6.2, RED);
    text(pen, 'WIN', at, top + 1, 4.6, '#fff', 'center', 900);
}

function runner(pen, horse, nose, zoom, ran) {
    const [hooves, near] = lane(horse);
    const wide = near * zoom * 1.46;
    if (nose < -20 || nose > WIDE + wide * 1.3) return;

    // No two gallop in step
    horseAt(pen, horse, nose, hooves, wide, ran > 0 ? Math.floor((ran / STRIDE + horse * .37) * STRIDES) % STRIDES : STANDS);
    if (ran <= 0) return;

    const dust = colored(pen.createRadialGradient(0, 0, 0, 0, 0, 1), '#dcbf94', '#d3b48699', '#d3b48600');
    for (let puff = 0; puff < 7; puff++) {
        const gone = (ran / 460 + puff / 7 + horse * .13) % 1;
        const large = near * zoom * (.07 + gone * .22);

        pen.save();
        pen.globalAlpha *= .8 * (1 - gone) ** 1.3;
        pen.translate(nose - wide * (.66 + gone * .5 + .1 * uneven(puff)), hooves - wide * (.01 + gone * .07 * (1 + puff % 3)));
        pen.scale(large * 1.3, large);
        band(pen, -1, -1, 2, 2, dust);
        pen.restore();
    }
    // Clods, thrown up behind it
    for (let clod = 0; clod < 3; clod++) {
        const gone = (ran / 380 + clod / 3 + horse * .29) % 1;
        dot(pen, nose - wide * (.72 + gone * .3), hooves - wide * (.04 + (.5 + .2 * clod) * gone * (1 - gone)), .5 + .25 * (clod % 2), '#6d4a28');
    }
}

/** What points at a horse with its number. */
function tag(pen, horse, x, y) {
    pen.fillStyle = '#fff';
    pen.fill(outline([[x - 2.6, y + 4], [x + 2.6, y + 4], [x, y + 7.6]]));
    box(pen, x - 5.1, y - 5.1, 10.2, 10.2, 2.4, '#fff');
    cloth(pen, horse, x, y, 8.8);
}

/** A stall for each of them, with doors that swing toward whoever looks on as they `open`. */
function gate(pen, at, open) {
    for (let horse = 0; horse < HORSES; horse++) {
        const [hooves, near] = lane(horse);
        const tall = near * 38;
        const [back, top] = [at - tall * 1.6, hooves - tall * 1.12];

        band(pen, back, top, 1.8, tall * 1.12, shaded(pen, hooves - tall, tall, '#2a9a62', GREENS[1]));
        band(pen, back, top, tall * 1.6 + 1.8, 1.4, '#17764a');
        band(pen, at, top, 1.8, tall * 1.12, '#17764a');
        for (const bar of [.84, .5]) band(pen, at + 1.8, hooves - tall * bar, .7 + open * 3.4, .8, '#f2f2ee');
        band(pen, at + 1.8 + open * 3.4, hooves - tall * .84, .8, tall * .62, '#f2f2ee');
    }
    box(pen, at - 62, FIRST_LANE - 44, 66, 10, 1.5, shaded(pen, FIRST_LANE - 44, 10, ...GREENS));
    text(pen, 'GAME NIGHT DOWNS', at - 29, FIRST_LANE - 39, 5.8, '#fff', 'center', 900, 60);
}

/** How far around the track they are, on a map of it in a corner, the last of them first. */
function around(pen, at) {
    const place = (done) => [31 - 21 * Math.cos(Math.PI * (.32 + done * 1.9)), 13.5 + 5 * Math.sin(Math.PI * (.32 + done * 1.9))];

    box(pen, 4, 4, 54, 19, 3.5, '#0a1626cc');
    pen.beginPath();
    pen.ellipse(31, 13.5, 21, 5, 0, 0, 7);
    Object.assign(pen, { strokeStyle: '#c9a874', lineWidth: 3 }).stroke();
    const [x, y] = place(1);
    band(pen, x - .6, y - 3, 1.2, 6, '#fff');
    for (const horse of [...at.keys()].sort((a, b) => at[a] - at[b])) {
        const [left, top] = place(clamp(at[horse] / LENGTHS, 0, 1.03));
        dot(pen, left, top, 2.5, '#0009');
        dot(pen, left, top, 2, CLOTHS[horse][0]);
    }
}

/** The horses in the order they are in, each in a row that glides past another's as it goes by that. */
function rows(pen, race, millis) {
    const at = lengths(race, millis);
    const lead = Math.max(...at);
    const told = WIRE + (isPhoto(race) ? LOOKS : 0);
    // Nobody tells the first two of a photo finish apart until everyone has looked at it
    const isOpenAt = (then) => isPhoto(race) && then > WIRE - 700 && then < told;
    // By their lanes while it can't be told who is ahead
    const orders = Array.from({ length: MOMENTS }, (_, back) => {
        const then = millis - back * MOMENT;
        const were = lengths(race, then);
        const order = [...at.keys()].sort((a, b) => (then > SETTLES ? were[b] - were[a] : 0));

        return isOpenAt(then) ? [...order.slice(0, 2).sort(), ...order.slice(2)] : order;
    });
    const isOpen = isOpenAt(millis);

    function behind(horse, rank) {
        if (millis < SETTLES) return '';
        if (isOpen && rank < 1.5) return '?';
        if (lead - at[horse] >= .02) return `+${margin(lead - at[horse])}`;
        if (rank >= .5) return '';

        return millis < told ? 'leads' : 'wins';
    }

    for (const horse of at.keys()) {
        const rank = orders.reduce((sum, order) => sum + order.indexOf(horse), 0) / MOMENTS;
        const isFirst = rank < .5 && !isOpen && millis > SETTLES;
        const middle = BAR + CAMERA + CALL + (rank + .5) * ROW;
        const [top, high] = [middle - ROW / 2 + .5, ROW - 1];

        box(pen, 17, top, WIDE - 19, high, 2, shaded(pen, top, high, ...(isFirst ? ['#2f69a8', '#1d4876'] : ['#1b3452', '#13263d'])));
        box(pen, 17, top, 17, high, 2, CLOTHS[horse][0]);
        text(pen, `${horse + 1}`, 25.5, middle, 10.4, CLOTHS[horse][1], 'center', 900);
        text(pen, race.horses[horse], 39, middle, 9.6, '#fff', 'left', 700, 130);
        if (race.backed?.includes(horse)) chip(pen, WIDE - 52, middle);
        text(pen, behind(horse, rank), WIDE - 7, middle, 8.4, isFirst ? GOLD : PALE, 'right');
    }
    for (let place = 0; place < HORSES; place++) text(pen, isOpen && place < 2 ? '?' : `${place + 1}`, 9, BAR + CAMERA + CALL + (place + .5) * ROW, 9.4, GOLD, 'center', 900);
}

/** What marks a horse that is bet on. */
function chip(pen, x, y) {
    dot(pen, x, y, 5, '#fff');
    dot(pen, x, y, 4.4, '#c4161f');
    Object.assign(pen, { strokeStyle: '#fff', lineWidth: 1.2 });
    for (let edge = 0; edge < 6; edge++) {
        pen.beginPath();
        pen.arc(x, y, 3.8, edge * Math.PI / 3, edge * Math.PI / 3 + .4);
        pen.stroke();
    }
    dot(pen, x, y, 2, '#fff');
}

/** All of the screen while they run. */
function running(pen, race, millis) {
    band(pen, 0, 0, WIDE, HIGH, '#060d18');

    pen.save();
    pen.translate(0, BAR);
    pen.beginPath();
    pen.rect(0, 0, WIDE, CAMERA);
    pen.clip();
    track(pen, race, millis);
    pen.restore();

    band(pen, 0, 0, WIDE, BAR, shaded(pen, 0, BAR, '#1b3b60', DARK));
    pen.fillStyle = shaded(pen, 0, BAR, ...GILT);
    pen.fill(outline([[0, 0], [41, 0], [36, BAR], [0, BAR]]));
    text(pen, `RACE ${race.number}`, 5, BAR / 2, 8, ON_GOLD, 'left', 900, 32);
    text(pen, race.title, 45, BAR / 2, 8.4, '#fff', 'left', 700, WIDE - 80);
    box(pen, WIDE - 29, 3, 25, BAR - 6, 1.6, '#d81f2c');
    dot(pen, WIDE - 24.6, BAR / 2, 1.5, `rgb(255 255 255 / ${Math.floor(millis / 600) % 2 ? 1 : .35})`);
    text(pen, 'LIVE', WIDE - 6.6, BAR / 2, 6.4, '#fff', 'right', 900);

    // It lights up with each thing said, and stays lit once there is a winner
    const call = race.calls?.findLast(({ at }) => at <= millis);
    const isTold = call === race.calls?.at(-1);
    const fresh = call ? Math.exp((call.at - millis) / 90) : 0;
    const lit = isTold ? 1 : fresh;
    band(pen, 0, BAR + CAMERA, WIDE, CALL, shaded(pen, BAR + CAMERA, CALL, '#16304f', DARK));
    if (lit > FAINT) {
        pen.globalAlpha = lit;
        band(pen, 0, BAR + CAMERA, WIDE, CALL, shaded(pen, BAR + CAMERA, CALL, ...GILT));
        pen.globalAlpha = 1;
    }
    for (const y of [0, CALL - .9]) band(pen, 0, BAR + CAMERA + y, WIDE, .9, GOLD);
    if (call) text(pen, call.words, WIDE / 2, BAR + CAMERA + CALL / 2, 11.2 * (1 + .12 * fresh), lit > .5 ? ON_GOLD : '#fff', 'center', 900, WIDE - 12);

    rows(pen, race, millis);
}

/** Between races: who won, with those after them, or before the first the gate, and what is about to be run. */
function resting(pen, race, hasRun) {
    const order = hasRun ? orderOf(race) : [];

    put(pen, 'racepark', [-375, -5.5, PARK.wide, PARK.high]);
    put(pen, 'racedirt', [0, REST * .62, 180, 57]);
    // The winner, or all of them side by side
    const shown = order.length ? [[order[0], 57, REST * .94, 53]] : Array.from({ length: HORSES }, (_, horse) => [horse, 35 + horse * 8.5, REST * (.72 + horse * .03), 37]);
    for (const [horse, nose, hooves, wide] of shown) horseAt(pen, horse, nose, hooves, wide, STANDS);

    band(pen, 72, 0, WIDE - 72, REST, colored(pen.createLinearGradient(72, 0, 99, 0), '#0a162600', DARK));
    if (!order.length) {
        text(pen, `RACE ${race.number}`, 102, 10, 8, GOLD, 'left', 900);
        text(pen, race.title, 102, 20.2, 10.4, '#fff', 'left', 700, WIDE - 106);
        text(pen, 'Place your bets', 102, 30.6, 7.4, PALE, 'left', 500);
        return;
    }

    text(pen, `RACE ${race.number} RESULT`, 100, 5.8, 6.4, PALE);
    order.slice(0, 3).forEach((horse, at) => {
        const middle = 14.8 + at * 9.8;
        text(pen, ['1st', '2nd', '3rd'][at], 100, middle, 7.8, GOLD, 'left', 900);
        cloth(pen, horse, 121, middle, 9);
        text(pen, race.horses[horse], 129, middle, 9, '#fff', 'left', at ? 500 : 900, 100);
    });
}

/** How far it is out over its board after so many `millis`, from its place there to all of it. */
const come = (millis) => eased(Math.min(millis, MILLIS - millis) / COMES);

function draw(canvas) {
    const race = JSON.parse(canvas.parentElement.dataset.prop);
    const [going] = canvas.getAnimations();
    const millis = going && going.effect.getComputedTiming().progress * MILLIS;
    const pen = canvas.getContext('2d');
    const out = going ? come(millis) : 0;

    pen.setTransform(canvas.width / WIDE, 0, 0, canvas.width / WIDE, 0, 0);
    pen.clearRect(0, 0, WIDE, HIGH);
    pen.save();
    pen.beginPath();
    pen.roundRect(0, 0, WIDE, lerp(REST, HIGH, out), 2);
    pen.clip();
    if (out) running(pen, race, millis);
    pen.globalAlpha = 1 - out;
    if (1 - out > FAINT) resting(pen, race, !going || millis > GATE);
    pen.restore();
}

/** The screen of a race, on which nothing moves until it is `raced`. */
export function racing() {
    redraw();
    // Or it would pop up beside the horses, where a line is slow
    picture('racestand');

    return h('canvas', { width: WIDE * FINE, height: HIGH * FINE });
}

/** Has the horses on that `canvas` run, for as long as an animation of it lasts that shows nothing itself. */
export function raced(canvas) {
    canvas.animate([], { duration: MILLIS });
    redraw();
}
