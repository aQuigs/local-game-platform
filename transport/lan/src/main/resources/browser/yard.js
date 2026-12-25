import { h } from './dom.js';
import { live, mix, tilt } from './live.js';
import { DYES } from './pieces.js';

// All as in the app's YardBoard.kt, which says why, in centimeters across the yard from its middle, up it from the near edge of the buttons, and up from the table

const { seen } = tilt(52);

// What yard.webp shows, as seen, from its left and top, and the side of a picture of yardparts.webp, which is put at its middle
const PICTURE = [-10.6, -39.8, 21.2, 41];
const CELL = 10;

const sides = ([x, ...rest]) => [[-x, ...rest], [x, ...rest]];

// As the app's `Yard`: how many presses take a racer from its start to the bowl, where it starts, how far it goes, how far each track is from the
// middle at its gate and how much further for each centimeter nearer the buttons, where the gates are, where the walls beside the tracks end, how far a racer
// reaches ahead to its nose, back to its tail and to either side, and a ball from its middle
const [STEPS, START, LENGTH, TRACK, SPREAD, GATE, WALL] = [24, 10, 28.7, 2.9, .125, 29.6, 17.3];
const [NOSE, TAIL, HALF, BALL] = [3.6, 2.5, 1.4, 1.85];

// Where a racer on `track` is, so far `up` the yard, how far to the right of the middle of `track` a point is, and the hinge of each gate
const racerAt = (track, up) => [(TRACK + SPREAD * (GATE - up)) * (track ? 1 : -1), up, .7];
const off = ([x, y], track) => x - racerAt(track, y)[0];
const HINGES = sides([TRACK + 1.95, GATE, 2.1]);

// Where each button is, how near the middle of its cap as drawn a finger presses it, and how near a press is hard, which alone flips a racer over
const CAPS = sides([5.6, 4.6, 2.6]);
const [CAP, HARD] = [2.75, 1.65];

const LAST = 6;
const SHUT = 3;

// The rows of yardparts.webp, after the racers', whose balls are in the order of their dyes, and how many pictures it is across and down
const [BALLS, GATES, BUTTONS] = [2, 3, 5];
const [COLUMNS, ROWS] = [7, 6];

const [FLIP, SWING, DOWN, AHEAD] = [240, 120, 90, 1000];

// How many pictures a head lifts, and in how many milliseconds it is back: as it nods a step, and as a press at an end fails to flip it over
const [NOD, FALL_BACK] = [[1, 120], [3, 200]];

// How far behind the middle of a racer, as seen, the tag with its player's name starts, how wide that may be at the most, and in pixels of the page,
// how large its letters are and how far it reaches past them, as in the app
const [TRAIL, TAG] = [2.1, 7.2];
const [LETTERS, PAST] = [16, 6];
const [INK, CREAM] = ['#1e1b16', '#fbf7ec'];

// How many pixels to each, as in yard.webp, which is the canvas's background
const FINE = 40;

const { gliding, put, redraw } = live('.yard canvas', draw);

// The yard as its host says it is, its players' names, the racer of this seat if it has one, the press of its button if it is offered and what plays it here, the racer
// as it will be once its host has the presses made here, until when its button is down, what ends that being shown, each head's nod, and the
// pointers holding the button down
let said;
let names;
let mine;
let offered;
let here;
let ahead;
let downUntil = 0;
let lapse;
let nods = [];
const holding = new Set();

const ys = gliding(mix);
const heads = gliding(mix, FLIP);
const gates = gliding(mix, SWING);
const balls = gliding((from, to, by) => to.map((at, index) => mix(from[index], at, by)));

// A racer as the app's `Yard.Racer`, with what the wire leaves out as it is by default
const racerOf = ({ step = 0, isComingBack = false, presses = 0 }) => ({ step, isComingBack, presses });

/** A racer after a press, as the app's `Yard.Racer.pressed`: a step along, and at either end it flips over only on a hard press. */
function pressed({ step, isComingBack, presses }, isHard) {
    const moved = Math.min(Math.max(step + (isComingBack ? -1 : 1), 0), STEPS);
    const flips = isHard && moved === (isComingBack ? 0 : STEPS);

    return { step: moved, isComingBack: isComingBack !== flips, presses: presses + 1 };
}

// A racer as drawn: as it will be `ahead` once its host has the presses made here, which depends on those alone, until it has
const drawn = (racer) => (ahead?.presses > racer.presses ? ahead : racer);

const yOf = ({ step }) => START + step * LENGTH / STEPS;

/** How far up the yard a racer whose middle is `y` reaches, from its back to its front, as the app's `Yard.Racer.span`. */
const span = ({ isComingBack }, y) => (isComingBack ? [y - NOSE, y + TAIL] : [y - TAIL, y + NOSE]);

/** Where `spots` are drawn with `racer` drawn on `track`, as the app's `clearing`: coming back, each in its way just ahead of its front or of the ball before it, but held at the end of the wall. */
function clearing(spots, racer, track) {
    if (!racer.isComingBack) return spots;

    const drawn = [...spots];
    let [front, back] = span(racer, yOf(racer));
    for (const i of spots.map((_, i) => i).sort((a, b) => spots[b][1] - spots[a][1])) {
        const [, y, z] = spots[i];
        const across = off(spots[i], track);
        if (Math.abs(across) >= HALF || y > back) continue;

        const at = Math.min(y, Math.max(front, WALL) - BALL);
        drawn[i] = [racerAt(track, at)[0] + across, at, z];
        front = at - BALL;
    }

    return drawn;
}

/** How far the gate of `track` is swung, as the app's `gate`: the way its racer faces if it is in it, toward the start if a ball is, or else shut. */
function gate(racer, y, track, spots) {
    const [near, far] = span(racer, y);
    const { isComingBack } = racer;
    const isIn = near <= GATE && GATE <= far;
    if (isIn && !isComingBack) return LAST;

    return isIn || spots.some((spot) => Math.abs(off(spot, track)) < HALF + BALL && Math.abs(spot[1] - GATE) < BALL) ? 0 : SHUT;
}

/** How far a touch at `[x, y]` as seen is from the middle of `track`'s cap. */
function fromCap([x, y], track) {
    const [across, down] = seen(CAPS[track]);

    return Math.hypot(x - across, y - down);
}

/** Starts a head's nod where its racer has been pressed since, as the app's `nodding`: a step's, or at an end where it does not flip over, a lift. */
function nodded(racers) {
    nods = racers.map((racer, at) => {
        const nod = nods[at] ?? { was: racer };
        const { was } = nod;
        if (racer.presses < was.presses) return { was: racer };
        if (racer.presses === was.presses) return { ...nod, was: racer };
        // Where it flips over, its head stays as far as it had lifted, as the nod is cut short, and goes on over from there
        if (racer.isComingBack !== was.isComingBack) return { ...nod, was: racer, until: performance.now() };

        const [high, millis] = racer.step !== was.step ? NOD : FALL_BACK;
        return { was: racer, lift: racer.isComingBack ? -high : high, since: performance.now(), millis };
    });
}

const lifted = ({ lift = 0, since = 0, millis = 1, until = Infinity }) => lift * Math.sin(Math.PI * Math.min((Math.min(performance.now(), until) - since) / millis, 1));

function show() {
    const racers = said.racers.map(racerOf).map((racer, at) => (at === mine ? drawn(racer) : racer));
    const targets = racers.map(yOf);
    const at = said.balls.map(({ x, y, z }) => [x / 10, y / 10, z / 10]);
    const spots = racers[mine] ? clearing(at, racers[mine], mine) : at;

    nodded(racers);
    ys.glide(targets);
    heads.glide(racers.map(({ isComingBack }) => (isComingBack ? LAST : 0)));
    gates.glide(racers.map((racer, track) => gate(racer, targets[track], track, spots)));
    balls.glide(spots);
    redraw();
}

function draw(pen) {
    const [left, top, wide, high] = PICTURE;
    const [now, swung, faced] = [ys.now(), gates.now(), heads.now()];
    const part = (at, column, row) => {
        const [x, y] = seen(at);
        put(pen, 'yardparts', [x - CELL / 2, y - CELL / 2, CELL, CELL], COLUMNS, ROWS, column, row);
    };
    const far = [
        ...HINGES.map((hinge, track) => [GATE, () => part(hinge, Math.round(swung[track]), GATES + track)]),
        ...balls.now().map((at, index) => [at[1], () => part(at, DYES.indexOf(said.balls[index].dye), BALLS)]),
        ...now.map((y, track) => [y, () => part(racerAt(track, y), Math.min(Math.max(Math.round(faced[track] + lifted(nods[track])), 0), LAST), track)]),
    ];

    pen.setTransform(FINE, 0, 0, FINE, -left * FINE, -top * FINE);
    pen.clearRect(left, top, wide, high);
    far.sort(([a], [b]) => b - a).forEach(([, drawn]) => drawn());
    CAPS.forEach((cap, track) => part(cap, 2 * track + (track === mine && performance.now() < downUntil ? 1 : 0), BUTTONS));
    now.forEach((y, track) => tag(pen, names[track], track, seen(racerAt(track, y)), faced[track] / LAST));
    if (nods.some(({ since = 0, millis = 0 }) => performance.now() - since < millis)) redraw();
}

/** Draws a `name` behind its player's racer on `track`, which is at `[x, y]` as seen, its head `turned` from not at all to all the way back, as the app's `behind`. */
function tag(pen, name, track, [x, y], turned) {
    const pixel = PICTURE[2] / (pen.canvas.clientWidth || pen.canvas.width);

    pen.save();
    pen.font = `700 ${LETTERS}px system-ui, sans-serif`;
    // A name too long for its tag is written smaller
    const written = pen.measureText(name).width;
    const fit = Math.min(1, (TAG / pixel - 2 * PAST) / written);
    const [wide, high] = [written * fit + 2 * PAST, LETTERS * 1.25];

    const half = (wide / 2 + PAST) * pixel;
    pen.translate(track ? Math.max(x, half) : Math.min(x, -half), y + (1 - 2 * turned) * (TRAIL + high * pixel / 2));
    pen.scale(pixel, pixel);
    pen.beginPath();
    pen.roundRect(-wide / 2, -high / 2, wide, high, PAST);
    pen.fillStyle = INK;
    pen.fill();
    pen.scale(fit, fit);
    pen.fillStyle = CREAM;
    [pen.textAlign, pen.textBaseline] = ['center', 'middle'];
    pen.fillText(name, 0, 1);
    pen.restore();
}

/** Makes this seat's press, `isHard` or not, where it is offered, and shows and hears it at once. */
function press(isHard) {
    const host = said?.racers[mine];
    if (!host || !offered) return;

    const [was, before] = [ahead, drawn(racerOf(host))];
    ahead = pressed(before, isHard);
    // Played, it shows the table again at once, and with it this yard
    if (!here.play({ ...offered, isHard })) {
        ahead = was;
        return;
    }

    here.hear('PRESS');
    if (ahead.isComingBack !== before.isComingBack) here.hear('FLIP');
    downUntil = performance.now() + DOWN;
    clearTimeout(lapse);
    lapse = setTimeout(() => {
        ahead = undefined;
        show();
    }, AHEAD);
    setTimeout(redraw, DOWN);
}

/**
 * A yard of these `players` as `seat` sits at it, where a pointer coming down on its button makes its `press` with `act`: hard near the middle of its cap, and
 * soft anywhere else on it, but only once every pointer that pressed it before is up. That shows and is heard at once, as the app's YardBoard
 * has it, which says why it does so itself rather than through atonce.js. While it is offered, the yard is a button, which a key or a screen
 * reader presses hard, as the app's yard is for TalkBack, but a key held down presses it only once.
 */
export function yard({ label, pieces: [piece] }, players, seat, offer, act) {
    [said, names, mine, offered, here] = [piece, players, seat, offer, act];
    show();

    // A click from a finger or the mouse has pressed already, as it came down
    const pressing = offer ? { onclick: ({ detail }) => detail || press(true) } : { role: 'img' };

    return h(offer ? 'button' : 'div', { class: 'yard live', 'aria-label': label, ...pressing }, h('canvas', { width: Math.round(PICTURE[2] * FINE), height: PICTURE[3] * FINE }));
}

addEventListener('pointerdown', (down) => {
    const canvas = down.target.closest?.('.yard')?.querySelector('canvas');
    if (!canvas || !CAPS[mine] || down.button) return;

    down.preventDefault();
    const { left, top, width } = canvas.getBoundingClientRect();
    const cm = PICTURE[2] / width;
    const off = fromCap([PICTURE[0] + (down.clientX - left) * cm, PICTURE[1] + (down.clientY - top) * cm], mine);
    if (off > CAP) return;

    // A pointer coming down again was up, whether or not its going up was seen
    holding.delete(down.pointerId);
    if (!holding.size) press(off <= HARD);
    holding.add(down.pointerId);
});

for (const up of ['pointerup', 'pointercancel']) addEventListener(up, ({ pointerId }) => holding.delete(pointerId));
addEventListener('keydown', (key) => key.repeat && key.target.closest?.('.yard') && key.preventDefault());
