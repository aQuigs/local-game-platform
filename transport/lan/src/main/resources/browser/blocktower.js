import { h } from './dom.js';
import { SLOP, follow } from './drag.js';
import { FEEL } from './feel.js';
import { rubbed, towerHeard } from './heard.js';
import { GLIDE, camera, clamp, live, minus, mix, plus, times } from './live.js';
import { DROPS, Stacking, topOf, without } from './stacking.js';
import { FINE, LONG, THICK, TICK, WIDE, WoodBlock, length } from './timber.js';
import { axisOf, drawWood, touched } from './wood.js';

// All as in the app's BlockTowerBoard.kt, which says why, in millimeters to the right, away and up from the middle of the table, and pixels on the screen

const NEARBY = 9;

const [ACROSS, TAKES, LAYS] = [106, .68, .56];
const [FOV, AROUND, LOW, HIGH, HEAP] = [24, .72, .3, .72, .45];
const [TURNS, MOVES, SWINGS] = [2.6, .12, .35];
const [SETS_OFF, LEADS] = [12, .2];
const LOUDEST = .3;
const [OFF, HEADROOM, SOONEST] = [34, 26, .002];
const TICK_MILLIS = 1000 * TICK;
const GLIDES = GLIDE / TICK_MILLIS;

const { redraw, picture, gliding } = live('.block-tower canvas', paint, undefined, (canvas) => canvas.getContext('webgl', { alpha: false, stencil: true }));
const told = gliding((from, to, by) => to.map((each, block) => mix(from[block], each, by)));

// The piece as the host shows it, how to hear what becomes of it and how loud and quick its wood slides, and while its seat is offered to hold it, how to
// say that
let shows;
let hear;
let keep;
let offer;

// The tower as this page moves it by itself, for its player or as it falls, and what was heard of it last, or else its blocks where the host shows them
let own;
let heard;
let blocks = [];

// How loud its wood is heard to slide, in percent, and for how many more ticks its blocks are on their way to where the host shows them
let rubs = 0;
let coming = 0;

// How it is looked at, now and on its way to: turned by `around`, from `above`, at the height `look` over `x` and `y`, so many pixels to a millimeter.
// A height is only wanted once a finger has asked for one
let sight;
let goal;
let wanted;

let finger;
let upTo;

// How many pixels the canvas is across and down, told each time the page is made, which would else clear it
let large = [1, 1];

const stageOf = () => own?.stage ?? shows.stage ?? 'TAKE';
const highOf = () => shows.levels.length * THICK;

/** How the tower is seen on a canvas so large. */
function viewed([wide, high]) {
    const { around, above, look, scale, x, y } = sight;
    const far = high / 2 / Math.tan(FOV / 2 * Math.PI / 180) / scale;

    return camera([x + Math.sin(around) * Math.cos(above) * far, y - Math.cos(around) * Math.cos(above) * far, look + Math.sin(above) * far], [x, y, look], FOV, [wide, high]);
}

/** Where it is to be looked at from: from the side, as near as fits, as a block is taken, at the one in hand if it is another player's; from above as it is laid; and once it falls all that still stands and all of the heap but the few that went the farthest, though never without any that fell, and never nearer again. */
function aim([wide, high]) {
    const across = Math.min(wide, high);
    const stage = stageOf();
    const top = highOf();

    if (stage === 'FELL') {
        const places = blocks.map((block) => block.ahead(LEADS));
        const [x, y] = [0, 1].map((c) => places.reduce((sum, place) => sum + place[c], 0) / places.length);
        const far = places.map((place) => length(place[0] - x, place[1] - y)).sort((one, other) => one - other);
        const fallen = blocks.filter(({ at, z }) => z < shows.rest[at][2] / FINE - DROPS).map((block) => length(block.x - x, block.y - y));
        const wide = Math.max(far.at(-7), fallen.length ? Math.min(...fallen) : 0);
        const tall = Math.max(...blocks.map(({ z }) => z));
        Object.assign(goal, { above: HEAP, look: Math.max(40, tall / 2), scale: Math.min(across / (1.8 * wide + 130), high / (tall + 130), sight?.scale ?? Infinity), x, y });
    } else if (stage === 'TAKE') {
        const scale = across * TAKES / ACROSS;
        const seen = high / scale / 2;
        const [least, most] = [Math.min(top / 2, seen - OFF), Math.max(top / 2, top + HEADROOM - seen)];
        const another = offer ? undefined : blocks[shows.held]?.z;
        Object.assign(goal, { above: LOW, look: clamp(wanted ?? another ?? most, least, most), scale, x: 0, y: 0 });
    } else {
        Object.assign(goal, { above: HIGH, look: top - 6, scale: across * LAYS / ACROSS, x: 0, y: 0 });
    }
}

/** Has what is seen go a tick further to where it is to be looked at from, and says whether it is there. */
function look() {
    const pace = stageOf() === 'FELL' ? Math.min(1, own.waited / SETS_OFF) : 1;
    for (const key of Object.keys(goal)) sight[key] += (goal[key] - sight[key]) * (key === 'around' ? SWINGS : MOVES * pace);
}

const isThere = () => Object.keys(goal).every((key) => Math.abs(goal[key] - sight[key]) < SOONEST * Math.max(1, Math.abs(goal[key])));

/** What a finger there means: the block under it, or the nearest beside it, that may be taken. */
function meant(seen, [x, y]) {
    const spots = [[0, 0], ...Array.from({ length: 8 }, (_, each) => [Math.cos(each * Math.PI / 4) * NEARBY, Math.sin(each * Math.PI / 4) * NEARBY])];

    return spots.map(([aside, down]) => touched(blocks, seen.eye, seen.toward([x + aside, y + down]))).find((each) => each && own.mayTake(each.block));
}

/** Presses a block lightly where it was touched, straight in. */
function tap({ block, face, grip }) {
    // One that is touched on its top is pressed along
    const k = face === 2 ? 0 : face;
    const [x, y] = axisOf(blocks[block], k);
    const side = Math.sign(grip[k]) || 1;

    own.hold(block, grip);
    own.tap(-x * side, -y * side);
}

/** Begins to pull a block the way a finger sets off: along its long side, or out sideways by its long face. */
function grab(seen) {
    const { picked: { block, face, grip }, at, from, edges: [left, end] } = finger;
    const { x, y, z } = blocks[block];
    const point = grip.reduce((sum, by, k) => plus(sum, times(axisOf(blocks[block], k), by)), [x, y, z]);
    const drag = minus(at, from);
    const [along, aside] = [0, 1].map((k) => {
        const [x, y] = axisOf(blocks[block], k);
        const shown = minus(seen.see(plus(point, [x, y, 0])), seen.see(point));

        return { way: [x, y], shown, near: Math.abs(shown[0] * drag[0] + shown[1] * drag[1]) / length(...shown) };
    });
    const isAside = face === 1 && aside.near > along.near * 1.03;
    const ways = isAside ? [aside, along] : [along, aside];
    const [right, down] = ways[0].shown;
    const isRight = right * (right * drag[0] + down * drag[1]) > 0;
    const room = (isRight ? end - FEEL.BRINK - at[0] : at[0] - left - FEEL.BRINK) / Math.abs(right);

    Object.assign(finger, { ways, went: [0, 0], crept: 0, isDrag: true, from: at, gear: clamp((isAside ? WIDE : LONG) / Math.max(room, 1), 1, FEEL.GEARS) });
    own.hold(block, grip);
}

/** Has the block go with the finger, and on by itself while that rests at an edge of the screen. */
function pull() {
    const { ways: [main, other], at, from, gear, edges: [left, end] } = finger;
    const drag = minus(at, from);
    const part = ([x, y], [a, b]) => (x * a + y * b) / (a * a + b * b);
    const far = part(drag, main.shown);

    const edge = at[0] > end - FEEL.BRINK ? 1 : at[0] < left + FEEL.BRINK ? -1 : 0;

    finger.crept = clamp(finger.crept + edge * Math.sign(main.shown[0]) * FEEL.CREEP * TICK, -LONG, LONG);
    const along = far * gear + finger.crept;
    const aside = clamp(part(minus(drag, main.shown.map((each) => each * far)), other.shown) * FEEL.ASIDE, -FEEL.ASIDE_MOST, FEEL.ASIDE_MOST);

    finger.went = finger.went.map((each, c) => each + (main.way[c] * along + other.way[c] * aside - each) * FEEL.FOLLOWS);
    own.drag(...finger.went);
}

/** Has what is carried go as far over the top as the finger goes there. */
function carry(seen) {
    const way = seen.toward(finger.at);
    const by = (highOf() - seen.eye[2]) / way[2];
    const now = [seen.eye[0] + way[0] * by, seen.eye[1] + way[1] * by];

    finger.over ??= minus(own.over, now);
    finger.isDrag = true;
    own.aim(finger.over[0] + now[0], finger.over[1] + now[1]);
}

/** Turns the table under the finger, and looks higher up or lower down. */
function turn(wide) {
    const [aside, down] = minus(finger.at, finger.from);

    goal.around = finger.sight.around - aside / wide * TURNS;
    if (stageOf() === 'TAKE') wanted = finger.sight.look + down / sight.scale;
}

/** A tick on, of what the finger does and the tower, which is heard and told to the host. */
function tick(size) {
    const seen = viewed(size);
    const stage = stageOf();

    if (finger && !finger.picked && (stage !== 'LAY' || !offer)) turn(size[0]);
    else if (finger && own?.isWaiting) carry(seen);
    else if (finger?.ways && own?.stage === 'TAKE') pull();
    else if (finger && own?.stage === 'TAKE' && length(...minus(finger.at, finger.from)) > SLOP) grab(seen);

    if (own) {
        own.tick();
        for (const percent of own.hits) hear('BLOCK_KNOCKED', percent);
        for (const [cue, , percent] of towerHeard(heard, own.heard)) hear(cue, percent);
        heard = own.heard;

        const report = offer && own.report(shows);
        if (report) offer.play({ ...offer.hold, held: report });
        // It falls from where the host is told that it does, as on every other screen
        if (report?.stage === 'FELL' && stage !== 'FELL') begin({ ...shows, ...report });
    }
    slide();
    aim(size);
    look();
}

/** Has its wood heard as it slides here, or as its host was told for as long as it is seen on its way to there, though it may catch for a tick. */
function slide() {
    const now = own ? own.rubs : coming > 0 ? shows.rubs ?? 0 : 0;
    coming--;
    if (!rubs && !now) return;

    rubs = Math.max(now, rubs >> 2);
    keep(LOUDEST * Math.sqrt(rubs / 100), rubbed(rubs / 100));
}

/** Has this page move the tower by itself from now on, from how it is told. */
function begin(piece) {
    own = new Stacking(piece);
    heard = own.heard;
    blocks = own.blocks;
}

function paint(gl) {
    const { canvas } = gl;
    const size = [canvas.clientWidth, canvas.clientHeight];
    const sheet = picture('jenga');
    const now = performance.now();
    if (!shows || !sheet || !size[0]) return;

    const dense = Math.min(devicePixelRatio, 3);
    large = size.map((each) => Math.round(each * dense));
    if (canvas.width !== large[0] || canvas.height !== large[1]) [canvas.width, canvas.height] = large;

    if (!own) told.now().forEach((at, block) => blocks[block].put(at));
    aim(size);
    sight ??= { ...goal };
    // No more than a few at once where this page was held up
    upTo = Math.max(upTo ?? now, now - 4 * TICK_MILLIS);
    for (; upTo + TICK_MILLIS <= now; upTo += TICK_MILLIS) tick(size);

    const held = stageOf() === 'LAY' ? blocks[own?.block ?? shows.held] : undefined;
    const top = held && topOf(without(shows.levels, held.at), blocks);
    drawWood(gl, sheet, viewed(size), blocks, { pointedAt: stageOf() === 'TAKE' ? finger?.picked?.block : undefined, carried: top?.isUnder(held) && held, down: top?.under }, redraw);

    if (finger || rubs || coming > 0 || own && !own.isSettled(shows) || !isThere()) redraw();
    else upTo = undefined;
}

/**
 * The tower as its pile has it. While `hold` is offered, this page moves it by itself, in the hand of its player, and so it does as it falls, which is not
 * told. Anyone may turn their own view of it.
 */
export function blockTowerBoard({ label, pieces: [piece] }, hold, act) {
    const { thick, rest, moved = {}, stage, turn = 0, told: count = 0 } = piece;
    const isNew = JSON.stringify(shows?.thick) !== JSON.stringify(thick);

    if (isNew) {
        [goal, sight, own] = [{ around: AROUND }];
        blocks = thick.map((each, block) => new WoodBlock(block, each / FINE));
    }
    if (isNew || turn !== (shows.turn ?? 0)) [wanted, finger] = [];
    // Nothing slides as a board opens, or as the same is shown once more, as after a line was down
    if (isNew) coming = 0;
    else if (count !== (shows.told ?? 0) || turn !== (shows.turn ?? 0)) coming = GLIDES;
    [shows, hear, keep, offer] = [piece, act.hear, (volume, pace) => act.keep('BLOCK_SLIDING', volume, pace), hold && { hold, play: act.play }];

    if (!hold && stage !== 'FELL') own = undefined;
    else if (!own || turn !== own.turn || count > own.told) begin(piece);
    told.glide(rest.map((at, block) => moved[block]?.slice(0, at.length) ?? at));
    redraw();

    return h('div', { class: 'block-tower live', role: 'img', 'aria-label': label }, h('canvas', { width: large[0], height: large[1] }));
}

addEventListener('pointerdown', (down) => {
    const canvas = down.target.closest?.('.block-tower canvas');
    // Another finger does nothing while one is down
    if (!canvas || finger || !sight || down.button) return;

    down.preventDefault();
    const { left, top, width, height } = canvas.getBoundingClientRect();
    const at = ({ clientX, clientY }) => [clientX - left, clientY - top];
    const isTaking = offer && own?.stage === 'TAKE' && !own.isHeld;
    const mine = { from: at(down), at: at(down), edges: [-left, innerWidth - left], sight: { around: goal.around, look: goal.look }, picked: isTaking && meant(viewed([width, height]), at(down)) };

    finger = mine;
    redraw();
    follow(down, (move) => (mine.at = at(move)), ({ type }) => {
        if (finger !== mine) return;

        const isLifted = type === 'pointerup';
        finger = undefined;
        // One that is taken away, as by another app, lays nothing down
        if (mine.isDrag && (isLifted || own?.stage === 'TAKE')) own?.release();
        else if (mine.picked && own && isLifted) tap(mine.picked);
        redraw();
    });
});
