import { h } from './dom.js';
import { follow } from './drag.js';
import { rubbed } from './heard.js';
import { AHEAD, camera, clamp, length, lerp, live, minus, mix, mod, plus, times } from './live.js';
import { PLAN, SHADER } from './contraptionplan.js';
import { TOKENS } from './prints.js';
import { drawSolid, linear, placed } from './solid.js';
import { CRANK, PARTS, SNAPS, aloft, goal, grounded, lasts, lying, posed, rolling, seenFrom, shot, viewOf, wind } from './trapscene.js';

// All as in the app's ContraptionBoard.kt, which says why, in centimeters to the right, up and near from the far left corner of the board, and in pixels on the screen

const { above, loose, solid, turns, under } = PLAN;
const PIECES = Object.keys(loose);
const [FINE, FRAMES, WORST] = [1000, 30, 2000];
const TURN = 2 * Math.PI;

// How often the host is told, how the pace of the crank is evened out, how fast it may be turned, in turns a second, how much a turn a second more than that
// jolts the board, and how much farther a finger goes for the same once it pulls the stop sign back
const [SAYS, EVENS, STEADY, JOLTS, HARD] = [100, .2, 1.2, 500, .22];
// How fast a marble rolls to be heard as recorded, in centimeters a second
const ROLLS = 15;

// How far a finger turns the trap, how fast it goes on by itself at most and how soon that is over, how near and far it is looked at, and how low and high
const [TURNS, SPINS, SLOWS, NEAR, FAR, LOW, HIGH] = [.0085, 5, 4, 3.5, .45, .06, 1.5];
// How soon the eye is where it is wanted, by itself and for a finger that waits for it, and what of a turned trap has it come back to a piece that is picked up
const [GOES, HASTES, ASTRAY] = [4, 7, .6];

// What is in the hand: how far from the bottom its tray is and how large, how near that a finger picks it up, how far over the finger it is carried, how near its place it goes on, or goes
// there by itself once let go, how large it is in its tray, and how near the piece that is set or the axle of the crank a finger moves those
const [PALM, TRAY, PICKS, OVER, ON, TOWARD, LARGE, REACH, AXLE] = [84, 66, 96, 54, 52, 210, 104, 110, 110];
// How quickly it comes to its tray and to a finger, and how much larger it is than it really is out of its place, at most
const [COMES, CARRIED] = [9, 24];

// How far a part is put on from, how fast it falls there, and how much of that it bounces back
const [DROPS, WEIGHS, BOUNCES] = [2.2, 160, -.28];
// How long one that was just put on is looked at, in milliseconds
const ADMIRED = 1000;
// Where the foot of the cage is as it hangs, as it is down and one tooth of its post from the next, how far it is pulled to come off, and how tall it is under its ring
const [HANGS, DOWN, TOOTH, PULLED, RING] = [16.2, .65, .75, 2.2, 6.4];

const [GHOST, DARK, RIM] = [[1, 1, 1, .32], [.03, .09, .06, .72], [1, 1, 1, .75]];

const { redraw, picture, gliding } = live('.contraption canvas', paint, undefined, (canvas) => canvas.getContext('webgl2', { antialias: true }));
const told = gliding((from, to, by) => ({
    turned: lerp(from.turned, to.turned, by),
    lies: Object.fromEntries(Object.entries(to.lies).map(([piece, at]) => [piece, from.lies[piece] ? mix(from.lies[piece], at, by) : at])),
}));

// The shapes of its parts, once this page has asked for those, as it does only where there is a trap to show
let isAsked = false;
let shapes;

// The piece as the host shows it, how it goes off and since when, and which mice are under its cage
let shows;
let going;
let since;
// How what this page alone moves is heard, and which game it is of
let act;
let played;
let mice = [];

// How to say what becomes of it while its seat is offered to hold it, it as this page moves it by itself, what that was as last told, and which of its pieces or its crank its player has turned to
let offer;
let own;
let said;
let turnedTo;

// From where it is looked at, on its way to what is wanted, and how far from that fingers have turned it and still do
let eye;
const turn = { yaw: 0, pitch: 0, zoom: 1, yaws: 0, pitches: 0 };
let isHasty = false;

// Every finger on it, and what the first of them holds: the piece in the hand, the one that is set or the crank
const fingers = new Map();
let holds;
let pinched;
let pace = 0;

// What waits in the hand, a loose piece or the number of the next part: where on the screen, how large by now, and whether it goes on to its place by itself
let hand;
// When a part was last put on
let addedAt = -Infinity;
// What falls, a loose piece or the number of a part that is put on, how each piece sways, and how high the cage is on its post
let falling;
const sways = Object.fromEntries(PIECES.map((piece) => [piece, { x: 0, v: 0 }]));
const cage = { up: HANGS, v: 0 };

let large = [1, 1];
let ticked;

const placedAt = ({ along, aside = 0 }) => [along / FINE, aside / FINE];
const lay = ([along, aside]) => ({ along: Math.round(along * FINE), aside: Math.round(aside * FINE) });
const trapOf = () => own ?? shows;
const isWhole = (trap) => (trap.built ?? 0) >= PARTS;
const missing = (trap) => PIECES.find((piece) => !trap.lies?.[piece]);
const isSet = (trap) => !trap.held && !missing(trap);
const isOffPost = () => cage.up < HANGS;
const frame = () => (performance.now() - since) * FRAMES / 1000;

/** Whether a part was put on only now, and nothing else is in the hand yet. */
const isAdmired = () => !hand && performance.now() - addedAt < ADMIRED;

/** What there is to look at: a part that was just put on, the next one, or whatever its player holds or turned to, or else is missing, or the crank once nothing is. */
function step() {
    const trap = trapOf();
    if (isAdmired()) return trap.built;

    return isWhole(trap) ? trap.held ?? turnedTo ?? missing(trap) ?? CRANK : (trap.built ?? 0) + 1;
}

/** The part that is seen of a piece in the hand, and where the point is that it is held by once it is in its place. */
const seenOf = (piece) => loose[piece]?.hand ?? piece;
const homeOf = (piece, { at }) => loose[piece]?.home ?? at[piece]?.slice(0, 3) ?? [0, 0, 0];
const middleOf = (piece, scene) => plus(homeOf(piece, scene), solid.parts[seenOf(piece)].middle);

/** From where a part is put on, so that it and what is around it are in sight. */
function viewOfPart(number, scene) {
    const { size } = solid.parts[number];

    return { middle: middleOf(number, scene), toward: [-.15, .75, 1], wide: Math.max(size * 1.7, 18), tall: Math.max(size * 1.2, 15) };
}

/** All that there is to see, and from where. Its pieces lie as they are first put on until someone sets them, once it is whole. */
function scene() {
    const { turned, lies } = told.now();
    const lie = going || isWhole(shows) && (own || shows.told) ? lies : Object.fromEntries(PIECES.map((piece) => [piece, loose[piece].first]));
    const now = posed({ turned, lies: lie, sways }, going, going && frame());
    const at = step();
    const seen = going ? viewOf(shot(going, frame(), now.at)) : typeof at === 'number' ? viewOfPart(at, now) : viewOf(at);

    return { ...now, goal: goal(seen, now.at, large[0] / large[1]) };
}

/** Has the eye go on to where it is wanted for so many seconds, and the trap turn on as a finger left it. Says whether it is there. */
function gaze(to, seconds) {
    eye ??= to;
    const by = 1 - Math.exp(-seconds * (isHasty ? HASTES : GOES));
    eye = { look: mix(eye.look, to.look, by), ...Object.fromEntries(['yaw', 'pitch', 'far'].map((key) => [key, lerp(eye[key], to[key], by)])) };

    if (!fingers.size) {
        turn.yaw += turn.yaws * seconds;
        turn.pitch += turn.pitches * seconds;
        for (const key of ['yaws', 'pitches']) turn[key] *= Math.exp(-seconds * SLOWS);
    }
    turn.pitch = clamp(turn.pitch, LOW - eye.pitch, HIGH - eye.pitch);

    return Math.abs(turn.yaws) + Math.abs(turn.pitches) < .01 && length(minus(eye.look, to.look)) + Math.abs(eye.far - to.far) < .05 && Math.abs(eye.yaw - to.yaw) + Math.abs(eye.pitch - to.pitch) < .002;
}

const seenNow = () => seenFrom(camera, { ...eye, yaw: eye.yaw + turn.yaw, pitch: eye.pitch + turn.pitch, far: eye.far / turn.zoom }, large);

/** Goes on from how a finger had turned it, to be seen from the side that is best for what is at hand. */
function straighten() {
    eye = { look: eye.look, yaw: mod(eye.yaw + turn.yaw + Math.PI, TURN) - Math.PI, pitch: eye.pitch + turn.pitch, far: eye.far / turn.zoom };
    Object.assign(turn, { yaw: 0, pitch: 0, zoom: 1, yaws: 0, pitches: 0 });
}

/** Turns to a piece or the crank, which is then looked at from its own side. */
function turnTo(next) {
    if (turnedTo !== next) straighten();
    turnedTo = next;
    isHasty = true;
}

/** Where a place is on the screen. */
const pixel = (seen, at) => seen.see(aloft(at));

/** How far each of two ways goes in what a finger has moved from there. One that points at whoever looks goes nowhere. */
function solved(seen, from, ways, [dx, dy]) {
    const middle = pixel(seen, from);
    const [[a, c], [b, d]] = ways.map((way) => minus(pixel(seen, plus(from, way)), middle));
    const [one, both, two] = [a * a + c * c + 60, a * b + c * d, b * b + d * d + 60];
    const [first, second] = [a * dx + c * dy, b * dx + d * dy];
    const over = one * two - both * both;

    return [(two * first - both * second) / over, (one * second - both * first) / over];
}

/** Where around the axle of the crank a finger is, from its top, where its handle goes around. */
function around(seen, at) {
    const way = seen.toward(at);
    const [right, , up] = plus(seen.eye, times(way, (-turns.near - seen.eye[1]) / way[1]));

    return Math.atan2(right - turns.CRANK[0], up - turns.CRANK[1]);
}

const palm = () => [large[0] / 2, large[1] - PALM];

/** Has the next piece or part wait in the hand, or nothing if there is none, or it is on its post. */
function reach() {
    const trap = own;
    // Whether there is another part to put on is the host's to say
    const next = !trap || going || falling || trap.built !== shows.built ? undefined : !isWhole(trap) ? (trap.built ?? 0) + 1 : turnedTo && turnedTo !== CRANK && !trap.lies?.[turnedTo] ? turnedTo : missing(trap);

    if (next === undefined || next === 'CAGE' && isOffPost()) hand = undefined;
    else if (hand?.piece !== next) hand = { piece: next, at: palm(), grown: 0 };
}

/** What a finger there takes hold of, if anything: the piece in the hand, the crank, or the piece that is being set. */
function touched(seen, now, at) {
    if (!offer || !own || going || falling) return undefined;
    const near = (place, by) => length(minus(at, pixel(seen, place))) < by;

    if (hand && length(minus(at, hand.at)) < PICKS) return { carries: true };
    if (step() === CRANK) return isSet(own) && near(turns.CRANK, Math.max(AXLE, 1.6 * length(minus(pixel(seen, plus(turns.CRANK, [0, turns.arm, 0])), pixel(seen, turns.CRANK))))) ? { cranks: at } : undefined;

    const piece = step();
    const isOn = piece === 'CAGE' && isOffPost();
    if (!own.lies?.[piece] && !isOn) return undefined;
    const place = now.at[loose[piece].number];
    const middle = isOn ? [turns.POST[0], cage.up + RING / 2, turns.POST[2]] : plus(place.slice(0, 3), piece === 'BUCKET' ? [0, .8, 0] : solid.parts[loose[piece].number].middle);

    return near(middle, REACH) ? { sets: piece, from: at, was: isOn ? [0, 0] : placedAt(own.lies[piece]), up: cage.up } : undefined;
}

/** So much on a screen with room, and less where its tray is as near as that to its `place`, as on a phone turned sideways: at most so large a `part` of the way there. */
const within = (most, place, part = 1 / 3) => Math.min(most, length(minus(palm(), place)) * part);

/** Moves what is in the hand after the finger, as large there as it takes to be seen, and ever more as it really is the nearer it comes to its place. */
function carry(seen, now, seconds) {
    const { piece } = hand;
    const { middle, size } = solid.parts[seenOf(piece)];
    const home = middleOf(piece, now);
    const place = pixel(seen, home);
    const to = holds?.carries ? minus(holds.at, [0, within(OVER, place)]) : hand.goes ? place : palm();

    hand.at = mix(hand.at, to, 1 - Math.exp(-seconds * (holds?.carries ? CARRIED : COMES)));
    hand.grown = lerp(hand.grown, 1, 1 - Math.exp(-seconds * COMES));

    const off = length(minus(hand.at, place));
    const on = within(ON, place);
    const near = 1 - clamp((off - on) / Math.max(1, length(minus(palm(), place)) - on), 0, 1);
    const real = near * near * (3 - 2 * near);
    const way = seen.toward(hand.at);
    const far = length(minus(seen.eye, aloft(home)));
    const deep = lerp(far * .4, far, real);
    const grown = lerp(Math.min(LARGE * deep / (size * seen.focal), .9) * hand.grown, 1, real);
    const pose = [...minus(grounded(plus(seen.eye, times(way, deep))), times(middle, grown)), piece === 'BOOT' ? -sways.BOOT.x : 0, 0];

    if (off < (holds?.carries ? on : 6)) putOn(place);
    return { thing: { part: seenOf(piece), place: placed(pose, PLAN.yaws[seenOf(piece)] ?? now.yaws[piece], grown) }, real };
}

/** What was in the hand has come to its place: a part falls into it, and a piece is set from there on, still under the finger. */
function putOn(place) {
    const { piece } = hand;
    hand = undefined;

    if (!loose[piece]) {
        own = { ...own, built: piece };
        falling = { piece, up: DROPS, v: 0, bounces: 0 };
        addedAt = performance.now();
        holds &&= { isSpent: true, by: holds.by };
        say();
        stands();
        return;
    }

    const { first } = loose[piece];
    own = { ...own, held: piece, lies: { ...own.lies, [piece]: lay(first) } };
    Object.assign(sways[piece], { x: 0, v: piece === 'BUCKET' ? 2.2 : 1 });
    if (piece === 'CAGE') cage.up = HANGS;
    act.hear('PART_SET');
    if (holds) holds = { sets: piece, from: plus(place, [0, within(OVER, place)]), was: first, up: HANGS, at: holds.at, by: holds.by };
    else settle(piece);
    show(0);
}

/** Moves the piece that is set as far as the finger has gone since it took hold of that. */
function set(seen, now) {
    const { sets: piece, from, was, at } = holds;
    const one = loose[piece];
    const by = minus(at, from);
    if (piece === 'CAGE' && lift(seen, by)) return;

    const [a, b] = solved(seen, piece === 'CAGE' ? [turns.POST[0], HANGS + RING / 2, turns.POST[2]] : now.at[one.number].slice(0, 3), one.drags, by);
    const [[least, most], [low, high]] = one.reach;
    const lie = [clamp(was[0] + a, least, most), one.aside ? clamp(was[1] + b, low, high) : 0];

    // What is quickly moved sways after it
    if (own.lies?.[piece]) sways[piece].v -= clamp((lie[0] - own.lies[piece].along / FINE) * 3, -.5, .5);
    own = { ...own, held: piece, lies: { ...own.lies, [piece]: lay(lie) } };
}

/** The cage goes up its post with a click at each tooth, and at the tip it hangs to one side or the other until it is pulled well down. Says whether it is off the tip. */
function lift(seen, by) {
    const [, up] = solved(seen, [turns.POST[0], holds.up + RING / 2, turns.POST[2]], loose.CAGE.drags, by);
    const wants = holds.up + up;
    const before = cage.up;

    cage.v = 0;
    cage.up = wants > HANGS - (before >= HANGS ? PULLED : 0) ? HANGS : Math.max(DOWN, wants);
    if (Math.floor(cage.up / TOOTH) !== Math.floor(before / TOOTH)) act.hear('TOOTH_CAUGHT', 50);
    if (isOffPost()) {
        const { CAGE: _, ...others } = own.lies ?? {};
        own = { ...own, held: undefined, lies: others };
        return true;
    }
    // From where the finger is as it comes to the tip
    if (before < HANGS) Object.assign(holds, { from: holds.at, was: [0, 0], up: HANGS });

    return false;
}

/** Turns the crank by as much as a finger went around its axle in so many seconds, forward alone. Too fast, and that jolts the board. The last of it is heavy. */
function crank(seen, seconds) {
    // Both from where it is looked at now, since that may be on its way
    const by = Math.max(mod(around(seen, holds.at) - around(seen, holds.cranks) + Math.PI, TURN) - Math.PI, 0) / TURN;
    holds.cranks = holds.at;

    pace += (by / seconds - pace) * (1 - (1 - EVENS) ** (seconds * 60));
    const jolt = clamp(Math.round((pace - STEADY) * JOLTS), 0, WORST);
    const turned = own.turned ?? 0;
    own = { ...own, turned: Math.min(turned + by * 360 * lerp(1, HARD, Math.min(1, 6 * wind(turned))), SNAPS), jolt: Math.max(own.jolt ?? 0, jolt) };
    keep('CRANK_TURNING', pace);
}

/** Keeps something heard, as loud and as quick as it goes so much of as fast as it was recorded. */
function keep(cue, fast) {
    const part = Math.min(fast, 1);
    act.keep(cue, part, rubbed(part));
}

const written = ({ built, lies = {}, held, turned = 0, jolt = 0 }) => JSON.stringify([built, PIECES.map((piece) => lies[piece] && placedAt(lies[piece])), held, Math.floor(turned), jolt]);

/** Tells the host how the trap is now, if that is news. */
function say() {
    const now = { ...own, turned: Math.floor(own.turned ?? 0) };
    if (!offer || written(now) === said) return;

    const before = [own, said];
    const count = (own.told ?? 0) + 1;
    // Already told as the table is drawn anew for it, or what the host shows would be taken for its answer
    [own, said] = [{ ...own, told: count }, written(now)];
    if (!act.play({ ...offer, held: { ...now, told: count } })) [own, said] = before;
}

/** Goes on from what the host shows, once that has all that it was told, but for what is in hand. */
function take(shown) {
    if (own && (shown.told ?? 0) < (own.told ?? 0)) return;

    said = written(shown);
    if (!holds || holds.isSpent || holds.carries) { own = shown; return; }
    const { held, turned, jolt, lies: { [holds.sets]: mine } = {} } = own;
    const { [holds.sets]: _, ...others } = shown.lies ?? {};
    own = { ...shown, held, turned, jolt, lies: mine ? { ...others, [holds.sets]: mine } : others };
}

/** Lets go of whatever is held. A piece that is in its place is the host's to say whether it stays, and one still in the hand goes back to its tray, or on if it is near. */
function letGo(seen, now) {
    const { carries, sets, cranks } = holds;
    holds = undefined;
    pace = 0;
    if (carries && hand) {
        const place = pixel(seen, middleOf(hand.piece, now));
        hand.goes = length(minus(hand.at, place)) < within(TOWARD, place, .6);
    }
    if (cranks) say();
    if (sets === 'CAGE' && isOffPost()) {
        cage.v = -1;
        say();
    } else if (sets) settle(sets);
}

/** It is out of the hand, and rocks for a while. */
function settle(piece) {
    own = { ...own, held: undefined };
    turnedTo ??= piece;
    sways[piece].v += loose[piece].sways[2] * 2;
    say();
    act.hear('PART_SET', 50);
    // On to the crank, once the last of them is seen to stay
    setTimeout(() => {
        if (own && isSet(own) && !holds && turnedTo === piece) turnTo(CRANK);
        redraw();
    }, AHEAD);
    stands();
}

/** Has what the host shows stand after a while, unless something else is done until then: it may not have taken what it was just told. */
function stands() {
    const { told: count } = own;

    setTimeout(() => {
        if (holds && !holds.isSpent || own?.told !== count) return;
        own = shows;
        said = written(own);
        reach();
        redraw();
    }, AHEAD);
}

/** What goes on by itself for so many seconds: how what was let go of sways, how the cage comes down its post, and how something falls. */
function move(seconds) {
    for (const [piece, sway] of Object.entries(sways)) {
        const [quick, slows] = loose[piece].sways;
        sway.v += (-quick * quick * sway.x - 2 * slows * sway.v) * seconds;
        sway.x = clamp(sway.x + sway.v * seconds, -.5, .5);
    }

    if (cage.v) {
        const before = Math.floor(cage.up / TOOTH);
        cage.v -= 500 * seconds;
        cage.up += cage.v * seconds;
        if (Math.floor(cage.up / TOOTH) !== before) {
            cage.v *= .62;
            act.hear('TOOTH_CAUGHT', 60);
        }
        if (cage.up <= DOWN) {
            Object.assign(cage, { up: DOWN, v: 0 });
            act.hear('CAGE_LANDED', 60);
        }
    }

    if (!falling) return;
    falling.v -= WEIGHS * seconds;
    falling.up += falling.v * seconds;
    if (falling.up > (falling.to ?? 0)) return;
    if (falling.to === undefined) act.hear('PART_SET', falling.bounces ? 30 : 100);
    falling.up = falling.to ?? 0;
    falling.v *= BOUNCES;
    if (++falling.bounces > 2) {
        falling = undefined;
        turnedTo = undefined;
        reach();
    }
}

const isMoving = () => falling || cage.v || Object.values(sways).some(({ x, v }) => Math.abs(x) > .001 || Math.abs(v) > .01);

/** Has a piece fall that the host says did not stay: the cage down its post, and any other to the board. */
function fell(piece) {
    if (piece === 'CAGE') Object.assign(cage, { up: HANGS - .02, v: -1 });
    else {
        const [, up] = lying(loose[piece], loose[piece].first);
        falling = { piece, up: 0, v: 0, bounces: 0, to: 1 - up };
    }
    hand = undefined;
}

/** All that is seen of the trap, each part where it is. */
function things(now, { thing, real } = {}) {
    const trap = trapOf();
    const built = going ? PARTS : trap.built ?? 0;
    const isOn = !going && isWhole(trap) && isOffPost() && !trap.lies?.CAGE;
    const at = { ...now.at, ...(isOn && { 24: [turns.POST[0], cage.up + RING, turns.POST[2], 0, .02 * Math.sin(cage.up * 4.2)] }) };
    const fallen = falling && (loose[falling.piece]?.hand ?? falling.piece);
    if (falling) at[fallen] = plus(at[fallen] ?? [...homeOf(falling.piece, now), 0, 0], [0, falling.up, 0, 0, 0]);

    const put = (part, pose, more) => ({ part, place: placed(pose, now.yaws[part]), ...more });
    // Those that never move are where they are modeled
    const parts = Array.from({ length: PARTS + 1 }, (_, part) => part).filter((part) => part <= built && (at[part] || solid.parts[part] && !solid.moves.includes(part)));
    const shown = parts.map((part) => put(part, at[part] ?? [0, 0, 0]));
    const ghost = hand && (hand.piece === step()) && put(seenOf(hand.piece), [...homeOf(hand.piece, now), ...(at[hand.piece]?.slice(3) ?? [])], { over: GHOST });

    return [
        ...shown,
        ...(built >= 6 ? [band(now.yaws[6])] : []),
        ...mice.map((mouse, spot) => ({ part: 'MOUSE', place: placed(under[spot].slice(0, 3), under[spot][3]), tint: linear(solid.mice[mouse]) })),
        ...(thing && real >= .55 ? [thing] : []),
        { part: 'FELT', place: placed([25, -.55, 25]) },
        ...(ghost ? [ghost] : []),
    ];
}

/** The rubber band, from the hook on the lever, which is turned so far, to its peg. */
function band(yaw) {
    const [x, y, z] = turns.hook;
    const from = plus(turns.BAR, [x * Math.cos(yaw) + z * Math.sin(yaw), y, z * Math.cos(yaw) - x * Math.sin(yaw)]);
    const way = minus(turns.peg, from);
    const [side, up] = [[way[2], 0, -way[0]], [0, 1, 0]].map((each) => times(each, 1 / length(each)));

    return { part: 'BAND', place: [...way, 0, ...up, 0, ...times(side, .42), 0, ...from, 1] };
}

/** The tray that what is in the hand waits in, before everything else. */
function tray(seen) {
    const deep = length(minus(seen.eye, aloft(eye.look)));
    const size = TRAY * deep / seen.focal * hand.grown;
    const [right, up, toward] = [seen.right, seen.upward, times(seen.forward, -1)].map(grounded);
    const middle = grounded(plus(seen.eye, times(seen.toward(palm()), deep)));
    const place = [...times(right, size), 0, ...times(up, size), 0, ...times(toward, size), 0, ...middle, 1];

    return [{ part: 'TRAY', place, over: DARK }, { part: 'RIM', place, over: RIM }];
}

function paint(gl) {
    const { canvas } = gl;
    const print = picture('mousetrap');
    if (!shows || !shapes || !print || !canvas.clientWidth) return;

    large = [canvas.clientWidth, canvas.clientHeight];
    const dense = Math.min(devicePixelRatio, 2.5);
    const pixels = large.map((each) => Math.round(each * dense));
    if (canvas.width !== pixels[0] || canvas.height !== pixels[1]) [canvas.width, canvas.height] = pixels;

    const now = performance.now();
    const passed = Math.max((now - (ticked ?? now)) / 1000, .001);
    const seconds = Math.min(passed, .05);
    ticked = now;

    if (!holds?.cranks) for (let part = 0; part < 4; part++) move(seconds / 4);
    const all = scene();
    const isThere = gaze(all.goal, seconds);
    const seen = seenNow();
    if (holds?.sets) set(seen, all);
    else if (holds?.cranks) crank(seen, passed);
    if (holds && !holds.isSpent) tell();

    const carried = hand && carry(seen, all, seconds);
    drawSolid(gl, shapes, print, seen, things(all, carried), hand && carried.real < .55 ? [...(holds?.carries || hand.goes ? [] : tray(seen)), carried.thing] : [], redraw);

    if (going) keep('GUTTER_ROLLING', rolling(going, frame()) / ROLLS);
    const isWaiting = hand && !hand.goes && !holds && hand.grown > .99 && length(minus(hand.at, palm())) < .5;
    if (!isThere || fingers.size || isMoving() || isAdmired() || hand && !isWaiting || going && frame() < lasts(going) + 60) redraw();
    else ticked = undefined;
}

let saidAt = 0;

/** Has what a finger moves seen at once, and told every so often. Once the crank has snapped, it is out of the hand. */
function tell() {
    const isSnapped = own.turned >= SNAPS;
    show(0);
    if (!isSnapped && performance.now() - saidAt < SAYS) return;

    saidAt = performance.now();
    say();
    if (isSnapped) holds = { isSpent: true, by: holds.by };
}

/** Draws the trap as it now is, on its way there in so many milliseconds. */
function show(taking) {
    const { lies = {}, turned = 0 } = trapOf();
    told.glide({ turned, lies: Object.fromEntries(Object.entries(lies).map(([piece, lie]) => [piece, placedAt(lie)])) }, taking);
    redraw();
}

/** Has the shapes of its parts sent, and again as long as that fails. */
async function ask() {
    isAsked = true;
    try {
        const answer = await fetch('contraption.bin');
        if (!answer.ok) throw new Error(answer.status);
        shapes = { ...solid, file: await answer.arrayBuffer(), shader: SHADER };
        redraw();
    } catch {
        setTimeout(ask, AHEAD);
    }
}

/**
 * The trap by itself, as its pile has it: how it goes off, if it does, seen here from when it comes, or else once it has. While `hold` is offered, this page builds it, or moves its
 * pieces and its crank by itself, and tells the host. Anyone may turn their own view of it. The row of its pieces keeps its place while they are not offered, for the trap to stay where it is.
 */
export function contraptionBoard({ label, pieces: [piece, ...beside] }, hold, acts, match) {
    if (match !== played) shows = going = own = holds = hand = falling = turnedTo = eye = undefined;
    [act, played] = [acts, match];
    if (!isAsked) ask();

    const reaction = beside.find(({ type }) => type === 'chainReaction');
    // Seen from its start only by those who saw the trap before it
    if (!reaction) going = undefined;
    else if (JSON.stringify(reaction) !== JSON.stringify(going)) {
        [going, since] = [reaction, shows && document.querySelector('.contraption') ? performance.now() : performance.now() - lasts(reaction) * 1000 / FRAMES];
        cage.up = HANGS;
        isHasty = true;
        turnedTo = hand = falling = undefined;
    }

    const before = trapOf();
    const lost = !going && before && piece.falls > (before.falls ?? 0) && PIECES.find((each) => before.lies?.[each] && !piece.lies?.[each]);
    if (before && !own && (piece.built ?? 0) > (before.built ?? 0)) {
        falling = { piece: piece.built, up: DROPS, v: 0, bounces: 0 };
        addedAt = performance.now();
    }
    shows = piece;
    mice = beside.filter(({ type }) => type === 'token').map(({ picture: mouse }) => mouse % TOKENS.room);
    offer = hold;
    if (!hold) own = holds = hand = turnedTo = undefined;
    else take(piece);
    if (lost) fell(lost);
    reach();
    show(!own ? undefined : holds ? 0 : 200);

    const tabs = [...PIECES, CRANK].map((name) => h('button', { role: 'tab', 'data-piece': name, 'aria-selected': step() === name, disabled: name === CRANK && !isSet(trapOf()), onclick: () => { turnTo(name); reach(); redraw(); mark(); } }, name[0] + name.slice(1).toLowerCase()));

    return h('div', { class: 'contraption live' }, h('canvas', { width: large[0], height: large[1], role: 'img', 'aria-label': label }), h('div', { class: `tabs ${hold && isWhole(piece) ? '' : 'idle'}`, role: 'tablist' }, tabs));
}

/** Marks what is turned to in the row of the pieces, and has the crank wait for all of those. */
function mark() {
    for (const button of document.querySelectorAll('.contraption button')) {
        button.setAttribute('aria-selected', button.dataset.piece === step());
        if (button.dataset.piece === CRANK) button.disabled = !isSet(trapOf());
    }
}

addEventListener('pointerdown', (down) => {
    const canvas = down.target.closest?.('.contraption canvas');
    if (!canvas || !eye || down.button) return;

    down.preventDefault();
    const { left, top } = canvas.getBoundingClientRect();
    const at = ({ clientX, clientY }) => [clientX - left, clientY - top];
    const spread = () => length(minus(...[...fingers.values()].slice(0, 2)));

    fingers.set(down.pointerId, at(down));
    Object.assign(turn, { yaws: 0, pitches: 0 });
    if (fingers.size > 1) pinched = spread();
    else {
        const now = scene();
        const found = touched(seenNow(), now, at(down));
        holds = found && { ...found, at: at(down), by: down.pointerId };
        if (holds?.carries) pickUp();
    }
    mark();
    redraw();

    let last = performance.now();
    follow(down, (move) => {
        const [was, now] = [fingers.get(down.pointerId), at(move)];
        const seconds = Math.max((performance.now() - last) / 1000, .008);

        last = performance.now();
        fingers.set(down.pointerId, now);
        redraw();
        if (holds) {
            if (holds.by === down.pointerId) holds.at = now;
            return;
        }
        if (fingers.size > 1) {
            turn.zoom = clamp(turn.zoom * spread() / pinched, FAR, NEAR);
            pinched = spread();
        }
        const [aside, by] = times(minus(now, was), TURNS / fingers.size);
        turn.yaw -= aside;
        turn.pitch += by;
        Object.assign(turn, { yaws: clamp(-aside / seconds, -SPINS, SPINS), pitches: clamp(by / seconds, -SPINS, SPINS) });
    }, () => {
        fingers.delete(down.pointerId);
        if (fingers.size > 1) pinched = spread();
        redraw();
        // Another may rest on it meanwhile
        if (holds ? holds.by !== down.pointerId : fingers.size) return;
        // One that rested before it was lifted leaves the trap where it is
        if (performance.now() - last > 90) Object.assign(turn, { yaws: 0, pitches: 0 });
        // What it did last may be yet to be seen
        if (holds?.sets) set(seenNow(), scene());
        if (holds && !holds.isSpent && own) letGo(seenNow(), scene());
        holds = undefined;
        reach();
        mark();
    });
});

addEventListener('wheel', (wheel) => {
    if (!wheel.target.closest?.('.contraption canvas')) return;

    wheel.preventDefault();
    turn.zoom = clamp(turn.zoom * Math.exp(-wheel.deltaY * .0015), FAR, NEAR);
    redraw();
}, { passive: false });

/** Has the view go to where what is in the hand belongs, unless that is well in sight. */
function pickUp() {
    hand.goes = false;
    isHasty = true;
    if (loose[hand.piece] && step() !== hand.piece) turnTo(hand.piece);
    else if (Math.abs(turn.yaw) + Math.abs(turn.pitch) > ASTRAY || turn.zoom < .8 || turn.zoom > 1.6) straighten();
}

/** The trap as it is on its board, from straight above: the parts it has, and once it has been handled, those that lie loose where they come down. */
export function contraptionOn(pile, position, how = '') {
    const { built = 0, lies: at = {}, told = 0 } = pile.pieces[position];
    const down = Object.fromEntries(Object.entries(loose).filter(([piece]) => told && !at[piece]).map(([, { number }]) => [number, above.fallen[number]]));
    const cuts = above.parts.slice(0, built).map((cut, index) => down[index + 1] ?? cut).sort((one, other) => one.high - other.high);

    return h('div', { class: `card filling contraption-on ${how}`, role: 'img', 'aria-label': `The trap, ${built} parts of it` }, h('svg', { viewBox: `0 0 ${50 * above.fine} ${50 * above.fine}` },
        cuts.map(({ at: [right, near], cut: [x, y, wide, high] }) => h('svg', { x: right * above.fine, y: near * above.fine, width: wide, height: high, viewBox: `${x} ${y} ${wide} ${high}` }, h('image', { href: 'mousetrapabove.webp' })))));
}
