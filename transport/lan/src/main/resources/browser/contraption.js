import { h } from './dom.js';
import { SLOP, follow } from './drag.js';
import { rubbed } from './heard.js';
import { AHEAD, clamp, lerp, live, minus, mix, mod, outline, plus, times } from './live.js';
import { PLAN } from './contraptionplan.js';
import { TOKENS } from './prints.js';

// All as in the app's ContraptionBoard.kt, which says why, in centimeters to the right, up and near from the far left corner of the board, and pixels of its pictures

const { above, framings, loose, looks, rests, turns, under } = PLAN;
const PIECES = Object.keys(loose);
const CRANK = 'CRANK';

// How many pixels the canvas is across and down, and how far from its edges and around a piece the tray is
const [WIDE, HIGH] = [900, 1080];
const [MARGIN, PADDING, CORNER] = [16, 18, 26];

const [FINE, FRAMES, SNAPS, WORST] = [1000, 30, 540, 2000];
const TURN = 2 * Math.PI;
// How far the crank has gone, in degrees, when its lug meets the lever and begins to pull the stop sign back
const PULLS_FROM = 510;

// How fast what is in sight goes to where it is wanted, how often the host is told, how the pace of the crank is evened out, how fast it may be turned, in
// turns a second, how much a turn a second more than that jolts the board, and how near its axle no finger turns it
const [FOLLOWS, SAYS, EVENS, STEADY, JOLTS, NEAREST] = [8, 100, .2, 1.2, 500, 1.2];
// How fast a marble rolls to be heard as recorded, in centimeters a second
const ROLLS = 15;
const TICK = 1000 / 60;

const AXES = { right: 0, up: 1, near: 2 };

const { redraw, picture, gliding } = live('.contraption canvas', paint);
const lying = gliding((from, to, by) => ({
    turned: lerp(from.turned, to.turned, by),
    lies: Object.fromEntries(Object.entries(to.lies).map(([piece, at]) => [piece, from.lies[piece] ? mix(from.lies[piece], at, by) : at])),
}));

// The piece as the host shows it, how it goes off and since when, and which mice are under its cage
let shows;
let going;
let since;
// How what this page alone moves is heard, and which game it is of
let act;
let played;
let mice = [];

// How to say what becomes of it while its seat is offered to hold it, it as this page moves it by itself, and which of its pieces or its crank its player has turned to
let offer;
let own;
let turnedTo;

// What a finger drags, from where, what it was as last told, and how fast the crank goes
let finger;
let said;
let pace = 0;

// What is in sight: of which look, around where and how much of it, and when it was last seen
let sight;
let seenAt = 0;

// How many frames ago it went off
const frame = () => (performance.now() - since) * FRAMES / 1000;

const trapOf = () => own ?? shows;
const missing = (trap) => PIECES.find((piece) => !trap.lies?.[piece]);
const isSet = (trap) => !trap.held && !missing(trap);
const placed = ({ along, aside = 0 }) => [along / FINE, aside / FINE];
const pixels = (look, [right, up, near]) => plus(plus(times(look.right, right), times(look.up, up)), times(look.near, near));
const seen = (look, at) => plus(look.at, pixels(look, at));

/** Where a loose piece is as it lies so. */
const lies = ({ at: place, along, aside }, [a, b]) => place.map((each, at) => each + along[at] * a + (aside?.[at] ?? 0) * b);

/** The turn of a flat shape in its plane, as a picture has it. */
function turned({ right, up, near }, plane, angle) {
    if (plane === 'NONE' || !angle) return [1, 0, 0, 1];
    // Each plane by the way that the first of its two goes toward the second as it turns
    const [one, two] = { LEAN: [right, up], TIP: [up, times(near, -1)], TURN: [near, right] }[plane];
    const [cos, sin] = [Math.cos(angle), Math.sin(angle)];
    const [a, b] = [plus(times(one, cos), times(two, sin)), minus(times(two, cos), times(one, sin))];

    // Where a step to the right of the picture and one down it come to
    return [[1, 0], [0, 1]].flatMap((step) => {
        const [x, y] = solved([one, two], step);

        return plus(times(a, x), times(b, y));
    });
}

/** Where each part that moves is, and how it is turned, by its name. One that is in no place is left out. */
function poses() {
    const { turned: degrees, lies: at } = lying.now();
    const angle = degrees * TURN / 360;
    const pulled = going ? 0 : clamp((degrees - PULLS_FROM) / (SNAPS - PULLS_FROM), 0, 1) * turns.pulls;
    const all = { ...rests, SIGN: plus(rests.SIGN, [0, 0, pulled, 0, 0]) };

    for (const [piece, one] of Object.entries(loose)) {
        const lie = at[piece] ?? (one.waits && [one.waits, 0]);
        if (lie) all[one.part] = lies(one, lie);
    }
    // The marble keeps to the lowest side of its bucket as that tips
    const [right, up, near, tip] = all.BUCKET;
    all.MARBLE = [right, up + .4 * Math.cos(tip) - .4 * Math.sin(clamp(tip, 0, 1.6)), near - .4 * Math.sin(tip), 0, 0];

    for (const [part, way] of Object.entries(going?.ways ?? {})) all[part] = along(way, frame() - way.from);

    const spin = (axle, lean) => [...axle, 0, lean];
    const [x, y, z] = turns.CRANK;
    // Where something so far from the middle of a gear is, by how far it has gone around: from the top of the red one, and from the near side of the yellow one, where they mesh
    const onGear = (far, around) => [...plus(turns.GEAR, [far * Math.sin(around), far * Math.cos(around), 0]), 0, 0];
    const onFlat = (far, around, lean = 0) => [...plus(turns.FLAT, [-far * Math.sin(around), 0, far * Math.cos(around)]), 0, lean];
    const pegs = Array.from({ length: turns.pegs }, (_, peg) => [
        [`GEAR_PEG_${peg}`, onGear(turns.reach, angle + peg * TURN / turns.pegs)],
        [`FLAT_PEG_${peg}`, onFlat(turns.reach, angle + (peg + .5) * TURN / turns.pegs)],
    ]);
    Object.assign(all, {
        CRANK: spin(turns.CRANK, -angle), GEAR: spin(turns.GEAR, -angle), FLAT: spin(turns.FLAT, -angle),
        LUG: onFlat(turns.lug, angle - turns.behind, turns.behind - angle),
        ...Object.fromEntries(pegs.flat()),
        HANDLE: [x + turns.arm * Math.sin(angle), y + turns.arm * Math.cos(angle), z, 0, 0],
        BAR: spin(turns.BAR, (all.SIGN[2] - rests.SIGN[2]) / turns.lever),
        CAGE_FRONT: all.CAGE,
        ...Object.fromEntries(mice.map((mouse, at) => [`MOUSE_${mouse}`, [...under[at], 0, at]])),
    });

    return all;
}

/** Where a part is so many frames into its way, which stays as in its first before that and in its last after it. */
function along(way, frame) {
    const at = clamp(frame, 0, way.frames - 1);
    const [before, by] = [Math.floor(at), at % 1];
    const one = (numbers) => lerp(...[before, before + 1].map((each) => numbers[Math.min(each, numbers.length - 1)]), by);

    return [one(way.right) / 100, one(way.up) / 100, one(way.near) / 100, one(way.tip) / FINE, one(way.lean) / FINE];
}

/** How fast what rolls on something goes, in centimeters a second. */
const rolling = () => Math.max(...Object.values(going.ways).map((way) => {
    const [first, last] = way.rolls ?? [];
    const at = frame() - way.from;

    return at >= first + 1 && at <= last ? Math.hypot(...minus(along(way, at).slice(0, 3), along(way, at - 1).slice(0, 3))) * FRAMES : 0;
}));

/** Keeps something heard, as loud and as quick as it goes so much of as fast as it was recorded. */
function keep(cue, fast) {
    const part = Math.min(fast, 1);
    act.keep(cue, part, rubbed(part));
}

/** What there is to see: whatever is in hand, or else is missing, or the crank once nothing is, and as it goes off what that has come to. */
function framed(at) {
    if (!going) {
        const trap = trapOf();
        return trap.held ?? turnedTo ?? missing(trap) ?? CRANK;
    }

    const goes = (part) => going.ways[part]?.from <= frame();
    if (goes('CAGE')) return 'DROP';
    if (goes('SECOND_MARBLE') && at.SECOND_MARBLE[1] > 22) return 'TOWER';
    if (goes('SECOND_MARBLE') || goes('DIVER')) return 'DIVE';

    return goes('MARBLE') && at.MARBLE[2] < 33.3 ? 'RUN' : 'KICK';
}

/** Has what is in sight go on to where that is wanted, at once where it is of another look, and says whether it is there. */
function look(name, at) {
    const { look: from, middle, wide } = framings[name];
    const { size, fine } = looks[from];
    const across = wide * fine;
    const down = across * HIGH / WIDE;
    const about = seen(looks[from], name === 'RUN' ? at.MARBLE : middle);
    const goal = [clamp(about[0], across / 2, size[0] - across / 2), clamp(about[1], down / 2, size[1] - down / 2), across];
    const now = performance.now();
    const by = 1 - Math.exp(-Math.min(now - seenAt, 100) / 1000 * FOLLOWS);

    seenAt = now;
    sight = sight?.from === from ? { from, now: mix(sight.now, goal, by) } : { from, now: goal };

    return sight.now.every((each, which) => Math.abs(each - goal[which]) < .5);
}

/** The one of its `keys` that a part turned so far is drawn from, and how much further than that it is turned. */
function nearest({ keys, every = TURN }, angle) {
    return keys.map((key) => [key, mod(angle - key.angle + every / 2, every) - every / 2]).reduce((best, each) => (Math.abs(each[1]) < Math.abs(best[1]) ? each : best));
}

/** Where the tray is that `piece` waits in, in the picture, and where the point of it is that it is held by. */
function tray(piece) {
    const { sprites } = looks[sight.from];
    const [{ hold, cut: [, , wide, high] }] = nearest(sprites[loose[piece].part], 0);
    const [x, y, across] = sight.now;
    const pixel = across / WIDE;
    const [right, bottom] = [x + across / 2 - MARGIN * pixel, y + across * HIGH / WIDE / 2 - MARGIN * pixel];
    const box = [wide + 2 * PADDING * pixel, high + 2 * PADDING * pixel];

    return { box: [right - box[0], bottom - box[1], ...box], at: [right - box[0] + PADDING * pixel + hold[0], bottom - box[1] + PADDING * pixel + hold[1]] };
}

/** Lays one part over the picture, less what stands in front of it. One at `held` is there in the picture, in front of everything. */
function put(pen, images, part, pose, hide, held) {
    const from = looks[sight.from];
    const sprite = from.sprites[part];
    const angle = held ? 0 : sprite.plane === 'TIP' ? pose[3] : pose[4];
    const [key, off] = nearest(sprite, angle);
    const [x, y] = held ?? seen(from, pose);
    const lay = (onto) => {
        onto.save();
        onto.transform(...turned(from, sprite.plane, off), x, y);
        onto.drawImage(images.sprites, ...key.cut, -key.hold[0], -key.hold[1], key.cut[2], key.cut[3]);
        onto.restore();
    };
    if (held || !hide?.cut) return lay(pen);

    // As much of the canvas as the part may take up, since this costs as much as it is large
    const { a: large, e: right, f: down } = pen.getTransform();
    const far = Math.ceil((key.cut[2] + key.cut[3]) * large);
    const box = [Math.round(x * large + right) - far, Math.round(y * large + down) - far, 2 * far, 2 * far];

    const apart = scratch.getContext('2d');
    apart.setTransform(1, 0, 0, 1, 0, 0);
    apart.clearRect(...box);
    apart.setTransform(pen.getTransform());
    lay(apart);
    apart.globalCompositeOperation = 'destination-out';
    apart.drawImage(images.masks, ...hide.cut, ...hide.at, hide.cut[2], hide.cut[3]);
    apart.globalCompositeOperation = 'source-over';
    pen.save();
    pen.setTransform(1, 0, 0, 1, 0, 0);
    pen.drawImage(scratch, ...box, ...box);
    pen.restore();
}

const scratch = Object.assign(document.createElement('canvas'), { width: WIDE, height: HIGH });

function paint(pen) {
    const at = poses();
    const name = framed(at);
    const isThere = look(name, at);
    const { away, sprites } = looks[sight.from];
    // All asked for at once, or the trap would vanish at each new sight of it until that has come
    const images = Object.fromEntries([...Object.keys(looks), 'sprites', 'masks'].map((each) => [each, picture(`mousetrap${each}`)]));
    for (const button of document.querySelectorAll('.contraption button')) button.setAttribute('aria-selected', button.dataset.piece === name);

    if (![sight.from, 'sprites', 'masks'].every((each) => images[each])) return;

    pen.setTransform(1, 0, 0, 1, 0, 0);
    pen.clearRect(0, 0, WIDE, HIGH);

    const [x, y, across] = sight.now;
    const large = WIDE / across;
    pen.setTransform(large, 0, 0, large, WIDE / 2 - x * large, HIGH / 2 - y * large);
    pen.drawImage(images[sight.from], 0, 0);

    const there = Object.keys(sprites).filter((part) => at[part]);
    const hides = Object.fromEntries(there.map((part) => [part, sprites[part].hides?.find(({ axis, over }) => !axis || at[part][AXES[axis]] > over)]));
    const far = (part) => at[part][0] * away[0] + at[part][1] * away[1] + at[part][2] * away[2] + (hides[part]?.back ?? 0);
    for (const part of there.sort((one, other) => far(other) - far(one))) put(pen, images, part, at[part], hides[part]);

    if (!going && loose[name] && !trapOf().lies?.[name] && !loose[name].waits) {
        const { box, at: waits } = tray(name);
        pen.beginPath();
        pen.roundRect(...box, CORNER / large);
        pen.fillStyle = 'rgba(8, 24, 16, .8)';
        pen.fill();
        pen.strokeStyle = 'rgba(255, 255, 255, .7)';
        pen.lineWidth = 3 / large;
        pen.stroke();
        const held = finger?.floats ?? waits;
        for (const part of name === 'CAGE' ? ['CAGE', 'CAGE_FRONT'] : [loose[name].part]) put(pen, images, part, undefined, undefined, held);
    }
    if (name === CRANK && offer && (trapOf().turned ?? 0) < 90) arrow(pen, large);

    if (going) keep('GUTTER_ROLLING', rolling() / ROLLS);
    if (!isThere || (going && frame() < lasts(going)) || finger) redraw();
}

/** Which way the crank goes. */
function arrow(pen, large) {
    const from = looks[sight.from];
    const at = (angle) => seen(from, plus(turns.CRANK, [5.6 * Math.sin(angle), 5.6 * Math.cos(angle), 0]));
    const way = Array.from({ length: 24 }, (_, each) => at(.35 + each * .06));

    pen.strokeStyle = pen.fillStyle = '#fff';
    pen.lineWidth = 14 / large;
    pen.lineCap = 'round';
    pen.beginPath();
    for (const point of way) pen.lineTo(...point);
    pen.stroke();
    const [end, before] = [way.at(-1), way.at(-3)];
    const on = times(minus(end, before), 44 / large / Math.hypot(...minus(end, before)));
    const aside = [-on[1] * .7, on[0] * .7];
    pen.fill(outline([plus(end, on), plus(end, aside), minus(end, aside)]));
}

/** How many frames it takes to go off. */
const lasts = ({ ways }) => Math.max(...Object.values(ways).map(({ from, frames }) => from + frames));

/** Draws the trap as it now is, on its way there in so many milliseconds. */
function show(taking) {
    const { lies: at = {}, turned: degrees = 0 } = trapOf();
    lying.glide({ turned: degrees, lies: Object.fromEntries(Object.entries(at).map(([piece, lie]) => [piece, placed(lie)])) }, taking);
    redraw();
}

/** Where a pointer is in the picture that is in sight. */
function pointed({ clientX, clientY }, { left, top, width, height }) {
    const [x, y, across] = sight.now;

    return [x + ((clientX - left) / width - .5) * across, y + ((clientY - top) / height - .5) * across * HIGH / WIDE];
}

/** How far each of two ways goes in what a finger has been dragged. */
function solved([[ax, ay], [bx, by]], [x, y]) {
    const over = ax * by - bx * ay;

    return [(x * by - y * bx) / over, (ax * y - ay * x) / over];
}

/** Takes hold of the piece in sight, or of the crank. */
function grab(piece, at) {
    if (piece === CRANK) {
        finger = { piece, was: at, at };
        pace = 0;
        return;
    }

    const from = looks[sight.from];
    const one = loose[piece];
    const ways = one.drags.map((way) => pixels(from, way));
    const lie = own.lies?.[piece] ? placed(own.lies[piece]) : one.waits && [one.waits, 0];
    const starts = lie ? plus(seen(from, one.at), plus(times(ways[0], lie[0]), times(ways[1], lie[1]))) : tray(piece).at;

    finger = { piece, ways, from: at, starts, isNew: !own.lies?.[piece], floats: lie ? undefined : starts };
}

/** Drags the piece in hand: where it goes in place it lies as it is held there, and anywhere else it is only in the hand. */
function drag(at) {
    const { piece, ways, from, starts } = finger;
    const { at: place, reach, swings, waits, aside } = loose[piece];
    const to = plus(starts, minus(at, from));
    const [a, b] = solved(ways, minus(to, seen(looks[sight.from], place)));
    const [[least, most], [low, high]] = reach;
    const isIn = waits || ((swings || (a > least && a < most)) && b > low && b < high);
    const { [piece]: _, ...others } = own.lies ?? {};

    finger.floats = isIn ? undefined : to;
    own = isIn
        ? { ...own, held: piece, lies: { ...others, [piece]: { along: Math.round(clamp(a, least, most) * FINE), aside: aside ? Math.round(b * FINE) : 0 } } }
        : { ...own, held: undefined, lies: others };
}

/** Turns the crank by as much as a finger went around its axle in so many seconds, forward alone. Too fast, and that jolts the board. */
function crank(seconds) {
    const { right, up } = looks[sight.from];
    const axle = seen(looks[sight.from], turns.CRANK);
    const [was, now] = [finger.was, finger.at].map((at) => solved([right, up], minus(at, axle)));
    finger.was = finger.at;
    const isNear = [was, now].some(([x, y]) => Math.hypot(x, y) < NEAREST);
    const by = isNear ? 0 : Math.max(Math.atan2(now[0] * was[1] - was[0] * now[1], was[0] * now[0] + was[1] * now[1]) / TURN, 0);

    pace += (by / seconds - pace) * (1 - (1 - EVENS) ** (seconds * 60));
    const jolt = clamp(Math.round((pace - STEADY) * JOLTS), 0, WORST);
    const degrees = Math.min((own.turned ?? 0) + by * 360, SNAPS);
    own = { ...own, turned: degrees, jolt: Math.max(own.jolt ?? 0, jolt) };
}

const written = ({ lies: at = {}, held, turned: degrees = 0, jolt = 0 }) => JSON.stringify([PIECES.map((piece) => at[piece] && placed(at[piece])), held, Math.floor(degrees), jolt]);

/** Tells the host how the trap is now, if that is news. */
function say() {
    const now = { ...own, turned: Math.floor(own.turned ?? 0) };
    if (!offer || written(now) === said) return;

    const before = [own, said];
    const told = (own.told ?? 0) + 1;
    // Already told as the table is drawn anew for it, or what the host shows would be taken for its answer
    [own, said] = [{ ...own, told }, written(now)];
    if (!act.play({ ...offer, held: { ...now, told } })) [own, said] = before;
}

let ticking;
let ticked = 0;
let saidAt = 0;

function tick() {
    const now = performance.now();
    if (!finger || !own || !offer) return stop();

    if (finger.piece === CRANK) {
        crank(Math.max(now - ticked, TICK) / 1000);
        keep('CRANK_TURNING', pace);
    }
    ticked = now;
    const isSnapped = own.turned >= SNAPS;
    if (isSnapped || now - saidAt > SAYS) {
        saidAt = now;
        say();
    }
    if (isSnapped) letGo();
    else show(TICK);
}

function stop() {
    clearInterval(ticking);
    ticking = undefined;
}

/** Goes on from what the host shows, once that has all that it was told, but for what is in hand. */
function take(shown) {
    if (own && (shown.told ?? 0) < (own.told ?? 0)) return;

    said = written(shown);
    if (!finger) { own = shown; return; }
    const { held, turned: degrees, jolt, lies: { [finger.piece]: mine } = {} } = own;
    const { [finger.piece]: _, ...others } = shown.lies ?? {};
    own = { ...shown, held, turned: degrees, jolt, lies: mine ? { ...others, [finger.piece]: mine } : others };
}

/** Lets go: a piece that is in place is the host's to say whether it stays, and one that is not goes back to its tray. */
function letGo() {
    const { piece, isNew } = finger;
    const isIn = own.lies?.[piece];
    finger = undefined;
    stop();
    own = { ...own, held: undefined };
    say();
    if (isIn) act.hear('PART_SET');
    // On to the next that is missing, once this one is seen to stay
    if (isNew && isIn) setTimeout(() => { if (turnedTo === piece) turnedTo = undefined; redraw(); }, AHEAD / 2);
    const { told } = own;
    setTimeout(() => {
        if (finger || own?.told !== told) return;
        own = shows;
        said = written(own);
        show();
    }, AHEAD);
    show(0);
}

/**
 * The trap by itself, as its pile has it: how it goes off, if it does, seen here from when it comes, or else once it has. While `hold` is offered, this page moves its
 * pieces and its crank by itself, and tells the host. The row of those keeps its place while it is not, for the trap to stay where it is.
 */
export function contraptionBoard({ label, pieces: [piece, ...beside] }, hold, acts, match) {
    if (match !== played) shows = going = own = finger = turnedTo = undefined;
    [act, played] = [acts, match];
    const reaction = beside.find(({ type }) => type === 'chainReaction');
    // Seen from its start only by those who saw the trap before it
    if (!reaction) going = undefined;
    else if (JSON.stringify(reaction) !== JSON.stringify(going)) [going, since] = [reaction, shows && document.querySelector('.contraption') ? performance.now() : performance.now() - lasts(reaction) * 1000 / FRAMES];

    shows = piece;
    mice = beside.filter(({ type }) => type === 'token').map(({ picture: mouse }) => mouse % TOKENS.room);
    offer = hold;
    if (!hold) own = finger = turnedTo = undefined;
    else take(piece);
    show(!own ? undefined : finger ? TICK : 200);

    const tabs = [...PIECES, CRANK].map((name) => h('button', { role: 'tab', 'data-piece': name, disabled: name === CRANK && !isSet(trapOf()), onclick: () => { turnedTo = name; redraw(); } }, name[0] + name.slice(1).toLowerCase()));

    return h('div', { class: 'contraption live' }, h('canvas', { width: WIDE, height: HIGH, role: 'img', 'aria-label': label }), h('div', { class: `tabs ${hold ? '' : 'idle'}`, role: 'tablist' }, tabs));
}

addEventListener('pointerdown', (down) => {
    const canvas = down.target.closest?.('.contraption canvas');
    if (!canvas || !offer || !own || going || finger || down.button) return;

    down.preventDefault();
    const box = canvas.getBoundingClientRect();
    const piece = framed(poses());
    if (piece === CRANK && !isSet(own)) return;

    const start = pointed(down, box);
    let isDragged = piece === CRANK;
    if (isDragged) grab(piece, start);
    follow(down, (move) => {
        if (!isDragged && Math.hypot(move.clientX - down.clientX, move.clientY - down.clientY) > SLOP) {
            isDragged = true;
            turnedTo = piece;
            grab(piece, start);
        }
        if (!finger) return;

        if (piece === CRANK) finger.at = pointed(move, box);
        else drag(pointed(move, box));
        if (!ticking) {
            ticked = performance.now();
            ticking = setInterval(tick, TICK);
        }
    }, () => finger && letGo());
});

/** The trap as it is on its board, from straight above: the parts it has, and once it has been handled, those that lie loose where they come down. */
export function contraptionOn(pile, position, how = '') {
    const { built = 0, lies: at = {}, told = 0 } = pile.pieces[position];
    const down = Object.fromEntries(Object.entries(loose).filter(([piece]) => told && !at[piece]).map(([, { number }]) => [number, above.fallen[number]]));
    const cuts = above.parts.slice(0, built).map((cut, index) => down[index + 1] ?? cut).sort((one, other) => one.high - other.high);

    return h('div', { class: `card filling contraption-on ${how}`, role: 'img', 'aria-label': `The trap, ${built} parts of it` }, h('svg', { viewBox: `0 0 ${50 * above.fine} ${50 * above.fine}` },
        cuts.map(({ at: [right, near], cut: [x, y, wide, high] }) => h('svg', { x: right * above.fine, y: near * above.fine, width: wide, height: high, viewBox: `${x} ${y} ${wide} ${high}` }, h('image', { href: 'mousetrapsprites.webp' })))));
}
