import { clamp, mix } from './live.js';

// How a barrel of monkeys moves on the screen of whoever holds it, step for step as the app's Swing.kt, which says why: a change to one is a
// change to both, and SwingAlikeTest fails where they part. All in millimeters, seconds and radians, to the right and up from the near left
// corner of the felt. A piece tells where in thousandths of a millimeter and of a degree, and how fast, and a hook's lip, in whole ones

// All that the companion of the app's Monkeys has, and what its piece says of itself
export const [SECOND, HANGS] = [20, 30];
export const TICK = 1 / SECOND;
export const [WIDE, HIGH, BACK, FLAT, ALL, FINE] = [200, 280, 72, .72, 12, 1000];
export const PER_MM = 5.16;
export const MIDDLE = [215, 125];
const HOOKS = [[345, 85], [88, 108]].map(([x, y]) => [(x - MIDDLE[0]) / PER_MM, (MIDDLE[1] - y) / PER_MM]);
export const REACH = Math.hypot(HOOKS[0][0] - HOOKS[1][0], HOOKS[0][1] - HOOKS[1][1]);
export const [BARREL, TIPPED, POURS, STANDS] = [121, 160_000, [118, 208], [152, 147]];
export const barrel = (tip) => mix(STANDS, POURS, tip / TIPPED);
export const room = (hanging) => BACK + (hanging + 1) * REACH;

export const isOfChain = ({ link = 0 }) => link > 0;
export const isLying = ({ link = 0, floor }) => link === 0 && floor == null;
export const isAtRest = ({ monkeys, hand }) => !hand && monkeys.every(isLying);
const isOpen = ({ hangs = 0, kept }) => hangs === 0 && kept == null;

const STEPS = 40;

const [GRAVITY, GYRATION, RUB, AIR, FOLLOW] = [9810, 22.5, 8, 1, 30];
const [DEEP, TIP] = [50, 30].map((degrees) => degrees * Math.PI / 180);
const [CATCH, STILL, TOUCH, LIFTED, DOWN] = [8, 40, 13, .998, .5];
const [EDGE, SIDE, NEARER, APART, SLIDES, ROLL] = [27, 38, 8, 30, 3, 80];
const WAYS = [[-1, 0], [1, 0], [-.7, -.7], [.7, -.7], [0, -1]];
const UP = [0, 1];

const add = ([x, y], [aside, up]) => [x + aside, y + up];
const sub = ([x, y], [aside, up]) => [x - aside, y - up];
const times = ([x, y], by) => [x * by, y * by];
const dot = ([x, y], [aside, up]) => x * aside + y * up;
const cross = ([x, y], [aside, up]) => x * up - y * aside;
const length = ([x, y]) => Math.hypot(x, y);
const spun = ([x, y], radians) => [x * Math.cos(radians) - y * Math.sin(radians), x * Math.sin(radians) + y * Math.cos(radians)];
const to = (way, far) => (length(way) === 0 ? [0, far] : times(way, far / length(way)));
const mod = (value, by) => ((value % by) + by) % by;
const nearest = (turn, from) => from + mod(turn - from + Math.PI, 2 * Math.PI) - Math.PI;

const WEIGHT = times(add(HOOKS[0], HOOKS[1]), 1 / 3);
const ARMS = HOOKS.map((hook) => sub(hook, WEIGHT));
const HELD = [0, 1].map((hook) => to(sub(ARMS[hook], ARMS[1 - hook]), 1));

const within = ([x, y]) => [clamp(x, 0, WIDE), clamp(y, 0, room(ALL))];
const fine = (value) => Math.round(value * FINE);
const degrees = (radians, per = FINE) => Math.round(radians * 180 / Math.PI * per);
const radians = (told, per = FINE) => told * Math.PI / (180 * per);

// A monkey in the air: where its weight is, how it is turned, and how fast each changes
const arm = (body, hook) => spun(ARMS[hook], body.turn);
const hookOf = (body, hook) => add(body.at, arm(body, hook));
const middle = (body) => sub(body.at, spun(WEIGHT, body.turn));
const moved = (body, seconds) => ({ ...body, at: add(body.at, times(body.speed, seconds)), turn: body.turn + body.spin * seconds });
const pushed = (body, from, along, by) => ({ ...body, at: add(body.at, times(along, by)), turn: body.turn + cross(from, along) * by / GYRATION ** 2 });
const gives = (from, along) => 1 + cross(from, along) ** 2 / GYRATION ** 2;
const hung = (body, by, top, weight) => ({ at: weight, turn: nearest(Math.atan2(weight[1] - top[1], weight[0] - top[0]) - Math.atan2(-ARMS[by][1], -ARMS[by][0]), body.turn), speed: [0, 0], spin: 0 });
const free = (link) => hookOf(link.body, 1 - link.by);
const liftedOf = ({ body, by, floor }) => (floor == null ? 1 : clamp((hookOf(body, by)[1] - floor) / length(ARMS[by]), 0, 1));
const isBorne = ({ body, floor }) => floor != null || Math.min(body.at[1], hookOf(body, 0)[1], hookOf(body, 1)[1]) < DOWN;

// One that lies, seen flatter than it is
const seen = ({ at, turn }, part) => (([x, y]) => add(at, [x, y * FLAT]))(spun(part, turn));
const lyingHook = (lies, hook) => seen(lies, HOOKS[hook]);

function isUnder(lies, finger) {
    return [0, 1].some((hook) => {
        const from = lyingHook(lies, hook);
        const along = sub(lies.at, from);
        const part = clamp(dot(sub(finger, from), along) / dot(along, along), 0, 1);

        return length(sub(sub(finger, from), times(along, part))) < TOUCH;
    });
}

function hooked(lies, monkey, by, top, lip) {
    const weight = add(top, to(sub(seen(lies, WEIGHT), lyingHook(lies, by)), length(ARMS[by])));

    return { monkey, body: hung({ turn: lies.turn }, by, top, weight), by, lip, floor: weight[1] };
}

/** The toy that a piece tells of, by the numbers of its monkeys: those that lie, the chain from the hand down, and those that fall. */
function toy({ monkeys, hand, catches = 0, landings = 0, hangs = 0, kept = null }) {
    const [lying, links, falling] = [new Map(), [], []];

    monkeys.forEach(({ x, y, turn = 0, link = 0, by = 0, lip = 0, floor, dx = 0, dy = 0, spin = 0 }, monkey) => {
        const at = [x / FINE, y / FINE];
        const body = { at: add(at, spun(WEIGHT, radians(turn))), turn: radians(turn), speed: [dx, dy], spin: radians(spin, 1) };

        if (link > 0) links.push({ monkey, body, by: by & 1, lip: radians(lip, 1), floor: floor == null ? null : floor / FINE, link });
        else if (floor != null) falling.push({ monkey, body, floor: floor / FINE });
        else lying.set(monkey, { at, turn: radians(turn) });
    });

    return { lying, chain: links.sort((one, other) => one.link - other.link), falling, hand: hand ? { at: [hand.x / FINE, hand.y / FINE], speed: [hand.dx ?? 0, hand.dy ?? 0] } : null, catches, landings, hangs, kept };
}

/** The piece that tells of a toy, with whatever else `piece` tells. */
function shown(piece, { lying, chain, falling, hand, catches, landings, hangs, kept }) {
    const monkeys = [];
    const told = ([x, y], turn, more) => ({ x: fine(x), y: fine(y), turn: degrees(turn), ...more });
    const going = (body, more) => told(middle(body), body.turn, { ...more, dx: Math.round(body.speed[0]), dy: Math.round(body.speed[1]), spin: degrees(body.spin, 1) });

    for (const [monkey, lies] of lying) monkeys[monkey] = told(lies.at, lies.turn);
    chain.forEach(({ monkey, body, by, lip, floor }, at) => {
        monkeys[monkey] = going(body, { link: at + 1, by, lip: degrees(lip, 1), floor: floor == null ? undefined : fine(floor) });
    });
    for (const { monkey, body, floor } of falling) monkeys[monkey] = going(body, { floor: fine(floor) });

    return { ...piece, monkeys, hand: hand ? { x: fine(hand.at[0]), y: fine(hand.at[1]), dx: Math.round(hand.speed[0]), dy: Math.round(hand.speed[1]) } : undefined, catches, landings, hangs, kept };
}

const dropped = (it, from) => ({
    ...it,
    chain: it.chain.slice(0, from),
    falling: [...it.falling, ...it.chain.slice(from).map(({ monkey, body }) => ({ monkey, body, floor: clamp(middle(body)[1] - NEARER, EDGE, BACK) }))],
});

const putDown = (it, kept) => ({ ...dropped(it, 0), hand: null, hangs: 0, kept });

function grabbed(it, finger) {
    const [under] = [...it.lying].filter(([, lies]) => isUnder(lies, finger)).sort(([, one], [, other]) => one.at[1] - other.at[1]);
    if (!under) return it;

    const [monkey, lies] = under;
    const by = length(sub(lyingHook(lies, 0), finger)) <= length(sub(lyingHook(lies, 1), finger)) ? 0 : 1;
    const lying = new Map(it.lying);
    lying.delete(monkey);

    return { ...it, lying, chain: [hooked(lies, monkey, by, lyingHook(lies, by), DEEP)], hand: { at: lyingHook(lies, by), speed: [0, 0] } };
}

function laid(link, top, seconds) {
    const reach = length(ARMS[link.by]);
    const up = clamp(top[1] - link.floor, -reach, reach);
    const aside = Math.sqrt(reach * reach - up * up) * (link.body.at[0] < hookOf(link.body, link.by)[0] ? -1 : 1);

    return { ...link, body: { ...hung(link.body, link.by, top, [top[0] + aside, top[1] - up]), speed: times(sub(top, hookOf(link.body, link.by)), 1 / seconds) } };
}

function swung({ chain }, hand, seconds) {
    const lies = chain.at(-1)?.floor != null ? chain.at(-1) : undefined;
    const aloft = lies ? chain.slice(0, -1) : chain;
    const air = Math.exp(-AIR * seconds);
    const bodies = aloft.map(({ body }) => moved({ ...body, speed: add(times(body.speed, air), [0, -GRAVITY * seconds]), spin: body.spin * air }, seconds));
    const last = bodies.length - 1;
    if (lies && aloft.length) bodies[last] = pushed(bodies[last], arm(bodies[last], 1 - aloft[last].by), UP, -liftedOf(lies) * GRAVITY * seconds * seconds);

    function join(at) {
        const from = arm(bodies[at], aloft[at].by);
        const above = bodies[at - 1];
        const fromAbove = above && arm(above, 1 - aloft[at - 1].by);
        const apart = sub(above ? add(above.at, fromAbove) : hand.at, add(bodies[at].at, from));
        const far = length(apart);
        if (far < 1e-9) return;

        const way = times(apart, 1 / far);
        const shared = far / (gives(from, way) + (above ? gives(fromAbove, way) : 0));

        bodies[at] = pushed(bodies[at], from, way, shared);
        if (above) bodies[at - 1] = pushed(above, fromAbove, way, -shared);
    }
    for (let at = 0; at < bodies.length; at++) join(at);
    for (let at = bodies.length - 2; at >= 0; at--) join(at);

    for (let at = 0; at < bodies.length; at++) {
        for (const from of [[0, 0], arm(bodies[at], 0), arm(bodies[at], 1)]) {
            const under = -(bodies[at].at[1] + from[1]);
            if (under > 0) bodies[at] = pushed(bodies[at], from, UP, under / gives(from, UP));
        }
    }

    const spins = bodies.map((body, at) => (body.turn - aloft[at].body.turn) / seconds);
    const rubbed = 1 - Math.exp(-RUB * seconds);
    for (let at = 0; at < spins.length; at++) {
        const lost = (spins[at] - (spins[at - 1] ?? 0)) * rubbed / (at === 0 ? 1 : 2);

        spins[at] -= lost;
        if (at > 0) spins[at - 1] += lost;
    }
    const swinging = aloft.map((link, at) => ({ ...link, body: { ...bodies[at], speed: times(sub(bodies[at].at, link.body.at), 1 / seconds), spin: spins[at] } }));

    return lies ? [...swinging, laid(lies, swinging.length ? free(swinging.at(-1)) : hand.at, seconds)] : swinging;
}

function lifted(it) {
    const last = it.chain.at(-1);
    if (last?.floor == null || liftedOf(last) < LIFTED || free(last)[1] < 0) return it;

    return { ...it, chain: [...it.chain.slice(0, -1), { ...last, floor: null }], hangs: it.chain.length === ALL ? HANGS : it.hangs };
}

function slipped(it) {
    const { chain } = it;
    let weights = [0, 0];
    let hanging = 0;
    let from;

    for (let at = chain.length - 1; at >= 1; at--) {
        if (!isBorne(chain[at])) {
            weights = add(weights, chain[at].body.at);
            hanging++;
        }
        if (hanging === 0) continue;

        const above = chain[at - 1];
        const pull = sub(times(weights, 1 / hanging), free(above));
        if (dot(pull, spun(HELD[1 - above.by], above.body.turn)) < length(pull) * Math.cos(chain[at].lip)) from = at;
    }

    return from == null ? it : { ...dropped(it, from), hangs: it.hangs || HANGS };
}

function caught(it) {
    const last = it.chain.at(-1);
    if (!last || last.floor != null) return it;

    const end = free(last);
    const [aside, up] = sub(end, last.body.at);
    const speed = add(last.body.speed, times([-up, aside], last.body.spin));
    if (length(speed) > STILL) return it;

    let best;
    for (const [monkey, lies] of it.lying) {
        for (const by of [0, 1]) {
            const far = length(sub(lyingHook(lies, by), end));
            if (!best || far < best.far) best = { monkey, lies, by, far };
        }
    }
    if (!best || best.far > CATCH || dot(sub(lyingHook(best.lies, best.by), end), speed) > 0) return it;

    const lying = new Map(it.lying);
    lying.delete(best.monkey);

    return { ...it, lying, chain: [...it.chain, hooked(best.lies, best.monkey, best.by, end, TIP + (DEEP - TIP) * (1 - best.far / CATCH))], catches: it.catches + 1 };
}

function lain({ lying }, { body, floor }) {
    const down = [clamp(middle(body)[0], SIDE, WIDE - SIDE), floor];
    const space = (at) => Math.min(...[...lying.values()].map((lies) => Math.hypot(lies.at[0] - at[0], (lies.at[1] - at[1]) / FLAT)), lying.size ? Infinity : APART);
    const places = [down];
    for (let far = 1; far <= SLIDES; far++) for (const [x, y] of WAYS) places.push([clamp(down[0] + x * far * APART, SIDE, WIDE - SIDE), clamp(down[1] + y * far * APART * FLAT, EDGE, down[1])]);
    const at = places.find((place) => space(place) >= APART) ?? places.reduce((best, place) => (space(place) > space(best) ? place : best));

    return { at, turn: body.turn + (at[0] - down[0]) / ROLL * 2 * Math.PI };
}

function landed(it) {
    const down = it.falling.filter(({ body, floor }) => middle(body)[1] <= floor);
    if (!down.length) return it;

    return down.reduce((next, faller) => ({ ...next, lying: new Map([...next.lying, [faller.monkey, lain(next, faller)]]) }), { ...it, falling: it.falling.filter((faller) => !down.includes(faller)), landings: it.landings + down.length });
}

function stepped(it, seconds, goal) {
    let { hand } = it;
    if (hand) {
        const faster = add(hand.speed, times(sub(times(sub(goal, hand.at), FOLLOW * FOLLOW), times(hand.speed, 2 * FOLLOW)), seconds));

        hand = { at: add(hand.at, times(faster, seconds)), speed: faster };
    }
    const falling = it.falling.map((faller) => ({ ...faller, body: moved({ ...faller.body, speed: add(faller.body.speed, [0, -GRAVITY * seconds]) }, seconds) }));
    const next = { ...it, chain: swung(it, hand, seconds), falling, hand };
    const loose = slipped(it.hangs ? next : lifted(next));

    return landed(loose.hangs ? loose : caught(loose));
}

/** Whether two pieces tell the same of the toy, however each is written. */
const same = (one, other) => JSON.stringify(shown({}, toy(one))) === JSON.stringify(shown({}, toy(other)));

/** What a piece tells a tick on, with a finger on it at a point of the felt, or with none: the same piece where nothing moves. Only a finger that `isNew` there picks up a monkey. */
export function ticked(piece, finger, isNew) {
    const told = toy(piece);
    let held = told;
    if (isOpen(told)) {
        if (!told.hand && finger && isNew) held = grabbed(told, finger);
        else if (told.hand && !finger) held = putDown(told, 0);
    }
    if (!held.hand && !held.falling.length) return held === told ? piece : shown(piece, held);

    const goal = held.hand && (finger ? within(finger) : held.hand.at);
    let next = held;
    for (let step = 0; step < STEPS; step++) next = stepped(next, TICK / STEPS, goal);
    if (held.hangs) next = held.hangs > 1 ? { ...next, hangs: held.hangs - 1 } : putDown(next, next.chain.length);

    return shown(piece, next);
}

/**
 * The toy in the hand of this page's player a tick on, as the app's `Holding.ticked` has it, which says why: from their own toy, or from the
 * piece its host `shows` where that is ahead, with their finger on it or none, and whether to tell its host of it now.
 */
export function held(holding, shows, finger) {
    const { toy: own } = holding ?? {};
    const more = (shows.landings ?? 0) - (own?.landings ?? 0);
    const isAhead = own && ((shows.catches ?? 0) > (own.catches ?? 0) || more > 0 ||
        (isOpen(own) ? !isOpen(shows) || (shows.hand && !own.hand) : isAtRest(own) && isOpen(shows) && more === 0));
    const was = own && !isAhead ? own : shows;
    const next = isOpen(was) ? ticked(was, finger, Boolean(finger) && !holding?.isFingered) : was;
    const still = same(next, was) ? (holding?.still ?? 0) + 1 : 0;

    return { toy: next, was, still, isTold: still === 0 || (still % SECOND === 0 && !same(next, shows)), isFingered: Boolean(finger) };
}
