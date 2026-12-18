import { h } from './dom.js';
import { isPushed } from './heard.js';
import { live, mix, tilt } from './live.js';
import { DYES } from './pieces.js';

// All as in the app's YardBoard.kt, which says why, in centimeters across the yard from its middle, up it from the near edge of the buttons, and up from the table

const { seen } = tilt(52);

// What yard.webp shows, as seen, from its left and top, and the side of a picture of yardparts.webp, which is put at its middle
const PICTURE = [-10.6, -39.8, 21.2, 41];
const CELL = 10;

const sides = ([x, ...rest]) => [[-x, ...rest], [x, ...rest]];

// How many presses take a racer from its start to the bowl, as Yard.STEPS, where it starts, and how far it goes
const STEPS = 24;
const START = 10;
const STARTS = sides([3.8, START, .7]);
const LENGTH = 26;

const BOWL = [[-6.9, 34.6, 3], [-3.9, 40.6, 3.4], [0, 41, 3.4], [3.9, 40.6, 3.4], [6.9, 34.6, 3]];
const PUSHED = [0, -5.4, 3.1];
const HOMES = sides([7.3, 25.4, 2.85]);
const APART = 3.9;

const GATE = 29.6;
const HINGES = sides([5.75, GATE, 2.1]);
const [TAIL, NOSE] = [2.5, 3.6];
const BALL_REACH = 1.85;

// Where each button is, and how near the middle of its cap as drawn a press is hard, which alone flips a racer over
const CAPS = sides([5.6, 4.6, 2.6]);
const HARD = 1.65;

const LAST = 6;
const SHUT = 3;

// The rows of yardparts.webp, after the racers', whose balls are in the order of their dyes, and how many pictures it is across and down
const [BALLS, GATES, BUTTONS] = [2, 3, 5];
const [COLUMNS, ROWS] = [7, 6];

const [FLIP, ROLL, SWING, DOWN, AHEAD] = [240, 300, 120, 90, 1000];

// How many pictures a head lifts, and in how many milliseconds it is back: as it nods a step, and as a press at an end fails to flip it over
const [NOD, FALL_BACK] = [[1, 120], [3, 200]];

// How many pixels to each, as in yard.webp, which is the canvas's background
const FINE = 40;

const { gliding, put, redraw } = live('.yard canvas', draw);

// The yard as its host says it is, the racer of this seat if it has one, the press of its button if it is offered and what plays it here, the racer
// as it will be once its host has the presses made here, until when its button is down, what ends that being shown, and each head's nod
let said;
let mine;
let offered;
let here;
let ahead;
let downUntil = 0;
let lapse;
let nods = [];

const up = ({ track }, ys) => ys[track] ?? 0;
const where = (place, ys) => [place.at[0], place.at[1] + up(place, ys), place.at[2]];

const ys = gliding(mix);
const heads = gliding(mix, FLIP);
const gates = gliding(mix, SWING);
// One pushed goes along with its racer as it rolls to it
const balls = gliding((from, to, by) => {
    const now = ys.now();

    return to.map((place, at) => {
        const [x, y, z] = where(from[at], now);

        return { ...place, at: mix([x, y - up(place, now), z], place.at, by) };
    });
}, ROLL);

function place(ball, index) {
    const { track, home } = ball;
    if (track === undefined) return { at: BOWL[index] };
    if (isPushed(ball)) return { at: [STARTS[track][0], ...PUSHED.slice(1)], track };

    const [x, y, z] = HOMES[track];
    return { at: [x, y - home * APART, z] };
}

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

/** Whether a touch at `[x, y]` as seen is near enough the middle of `track`'s cap to press it hard. */
function isHard([x, y], track) {
    const [across, down] = seen(CAPS[track]);

    return Math.hypot(x - across, y - down) <= HARD;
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
    const targets = racers.map(({ step }) => START + step * LENGTH / STEPS);
    const swung = racers.map(({ isComingBack }, track) => {
        const y = targets[track];
        const front = said.balls.some((ball) => ball.track === track && isPushed(ball)) ? BALL_REACH - PUSHED[1] : NOSE;
        const [near, far] = isComingBack ? [y - front, y + TAIL] : [y - TAIL, y + front];
        if (GATE < near || GATE > far) return SHUT;

        return isComingBack ? 0 : LAST;
    });

    nodded(racers);
    ys.glide(targets);
    heads.glide(racers.map(({ isComingBack }) => (isComingBack ? LAST : 0)));
    gates.glide(swung);
    balls.glide(said.balls.map(place));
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
        ...balls.now().map((place) => where(place, now)).map((at, index) => [at[1], () => part(at, DYES.indexOf(said.balls[index].dye), BALLS)]),
        ...now.map((y, track) => [y, () => part([STARTS[track][0], y, STARTS[track][2]], Math.min(Math.max(Math.round(faced[track] + lifted(nods[track])), 0), LAST), track)]),
    ];

    pen.setTransform(FINE, 0, 0, FINE, -left * FINE, -top * FINE);
    pen.clearRect(left, top, wide, high);
    far.sort(([a], [b]) => b - a).forEach(([, drawn]) => drawn());
    CAPS.forEach((cap, track) => part(cap, 2 * track + (track === mine && performance.now() < downUntil ? 1 : 0), BUTTONS));
    if (nods.some(({ since = 0, millis = 0 }) => performance.now() - since < millis)) redraw();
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
 * A yard as `seat` sits at it, all of which is touched to make the `press` of its button with `act`: hard near the middle of its cap, and soft
 * anywhere else. That shows and is heard at once, as the app's YardBoard has it, which says why it does so itself rather than through atonce.js.
 * While it is offered, the yard is a button, which a key or a screen reader presses hard, as the app's yard is for TalkBack.
 */
export function yard({ label, pieces: [piece] }, seat, offer, act) {
    [said, mine, offered, here] = [piece, seat, offer, act];
    show();

    // A click from a finger or the mouse has pressed already, as it came down
    const pressing = offer ? { onclick: ({ detail }) => detail || press(true) } : { role: 'img' };

    return h(offer ? 'button' : 'div', { class: 'yard live', 'aria-label': label, ...pressing }, h('canvas', { width: Math.round(PICTURE[2] * FINE), height: PICTURE[3] * FINE }));
}

addEventListener('pointerdown', (down) => {
    const canvas = down.target.closest?.('.yard')?.querySelector('canvas');
    if (!canvas || !offered) return;

    down.preventDefault();
    const { left, top, width } = canvas.getBoundingClientRect();
    const cm = PICTURE[2] / width;
    press(isHard([PICTURE[0] + (down.clientX - left) * cm, PICTURE[1] + (down.clientY - top) * cm], mine));
});
