import { FEEL } from './feel.js';
import { FINE, Hand, LONG, THICK, TICK, Timber, WIDE, length } from './timber.js';

// A turn at a tower of blocks in the hand of whoever has it, step for step as the app's Stacking.kt, which says why. A change to one is a change to both,
// and TowerAlikeTest fails where they part

const [LIFTS, LOWERS, SLIDES] = [420, 70, 90];
const [GENTLY, SETS] = [500, 120];
const [OVER, SPARE, AWAY] = [16, 8, 2];
const WAITS_AT = 72;
const FARTHEST = 95;
const [BESIDE, OUTMOST] = [WIDE + .45, 34];
const ROOM = 2 * BESIDE + 1;
const [WAITS, FALLS] = [300, 600];
const [HITS, LOUD_HIT, SOFTENS, MEETS, PARTS, MOST] = [150, 2500, .8, 20, 3, 3];
const [KNOCKS, LOUD_KNOCK, GIVES, STUCK] = [30, 80, .15, 59];
const [LOUD_RUB, HUSHES] = [1.6e9, .2];
const [EACH, AGAIN, SHIFTS] = [3, 60, 500];

/** What has come down this far since the turn began has dropped. */
export const DROPS = 10;

const clamp = (value, least, most) => Math.min(Math.max(value, least), most);
export const without = (levels, block) => levels.map((level) => level.filter((each) => each !== block));

/** Whether a block would lie on the top, rather than fall beside it, so far from the middle of that by its long side and across. */
const isOver = (along, across) => Math.abs(along) < LONG / 2 && Math.abs(across) < WIDE * 1.7;

/** What is told of a turn, and nothing else of a piece, for one to be compared with the next. */
const said = ({ turn, told, stage, held, moved, rubs, stuck, knocked }) => ({ type: 'blockTower', turn, told, stage, held, moved, rubs, stuck, knocked });

/** The levels with a block taken from its own and laid on top. */
export function stacked(levels, block) {
    const left = without(levels, block);

    return left.at(-1).length < 3 ? [...left.slice(0, -1), [...left.at(-1), block]] : [...left, [block]];
}

/** The level that a block laid now goes on or starts. */
const heightOf = (levels) => levels.length - (levels.at(-1).length < 3 ? 1 : 0);

/**
 * The top of the blocks that lie in such levels, but for one that is held: its middle as it stands, how high it is, how high the level under what is laid is,
 * which way a block lies across that, and whether one that is let down from where it is held lies there.
 */
export function topOf(levels, blocks) {
    const under = levels[heightOf(levels) - 1].map((block) => blocks[block]);
    const [first] = under;
    const sum = [0, 0, 0, 0];

    for (const { x, y, axes } of under) {
        const side = axes[0] * first.axes[0] + axes[1] * first.axes[1] < 0 ? -1 : 1;
        sum[0] += x;
        sum[1] += y;
        sum[2] += axes[0] * side;
        sum[3] += axes[1] * side;
    }
    const highest = (blocks) => blocks.reduce((most, { z }) => Math.max(most, z), 0) + THICK / 2;
    const long = length(sum[2], sum[3]);
    const mid = [sum[0] / under.length, sum[1] / under.length];

    return {
        mid,
        under: highest(under),
        high: highest([...under, ...levels.at(-1).map((block) => blocks[block])]),
        way: [-sum[3] / long, sum[2] / long],
        isUnder: ({ x, y, axes }) => isOver((x - mid[0]) * axes[0] + (y - mid[1]) * axes[1], (x - mid[0]) * axes[3] + (y - mid[1]) * axes[4]),
    };
}

/** How a tower that is told as `piece` goes on by itself, and in the hand of whoever's turn it is. */
export class Stacking {
    constructor(piece) {
        const { thick, levels, rest, moved = {}, stage = 'TAKE', held, turn = 0, told = 0, rubs = 0, stuck = 0, knocked = 0 } = piece;
        const at = rest.map((each, block) => moved[block] ?? each);
        // One that was in hand waits over all the rest
        if (stage === 'LAY') at[held] = at[held].with(2, Math.max(...at.map((each) => each[2])) + (THICK + OVER) * FINE);

        Object.assign(this, { stage, turn, told, stuck, knocked, rest, levels, block: held });
        this.last = said({ turn, told, stage, held, moved, rubs, stuck, knocked });
        this.tapped = this.waited = this.rubs = this.ticks = this.since = 0;
        [this.hits, this.met] = [[], new Map()];
        this.timber = new Timber(thick, at);
        this.began = rest.map(([, , z]) => z / FINE);
        if (stage === 'TAKE' && !Object.keys(moved).length) this.timber.stands();
        if (stage === 'FELL') this.timber.falls();
        if (stage === 'LEFT') this.leave();
        if (stage === 'LAY') this.carry(this.held.x - this.top.mid[0], this.held.y - this.top.mid[1]);
    }

    get blocks() {
        return this.timber.blocks;
    }

    get held() {
        return this.blocks[this.block];
    }

    /** Whether nothing in it moves by itself any more, and its host shows all it was told. */
    isSettled(shows) {
        return this.timber.isStill && ['TAKE', 'FELL'].includes(this.stage) && (shows.told ?? 0) >= this.told;
    }

    /** Whether a finger may take hold of a block, which is no other while one drops out by itself. */
    mayTake(block) {
        const level = this.levels.findIndex((each) => each.includes(block));

        return this.stage === 'TAKE' && level >= 0 && level < this.levels.findLastIndex((each) => each.length === 3) && (block === this.block || !this.dropped.length);
    }

    /** Has a finger take hold of a block, if it may, by a point of it. */
    hold(block, grip) {
        if (!this.mayTake(block)) return;

        this.block = block;
        this.tapped = 0;
        const hand = this.timber.hand = new Hand(this.held, grip);
        this.from = [...hand.to];
        this.at = [this.held.x, this.held.y];
    }

    /** Has the finger go so far from where it took hold. */
    drag(x, y) {
        const { hand } = this.timber;
        if (hand && this.stage === 'TAKE' && !this.tapped) hand.to = [this.from[0] + x, this.from[1] + y, this.from[2]];
    }

    /** Has the finger press the block it holds along a way, and let go. */
    tap(x, y) {
        const { hand } = this.timber;
        if (!hand || this.stage !== 'TAKE') return;

        hand.to = [this.from[0] + x * FEEL.TAP, this.from[1] + y * FEEL.TAP, this.from[2]];
        hand.push = FEEL.TAP_PUSH;
        this.tapped = FEEL.TAP_TICKS;
    }

    /** Has the finger lift, which lets go of a block, or sets down one that is over the top. */
    release() {
        if (this.stage === 'TAKE' && !this.tapped) this.timber.hand = undefined;
        if (this.isWaiting && this.isOver) this.isLowered = true;
    }

    /** Whether a finger has hold of a block, or still presses it. */
    get isHeld() {
        return Boolean(this.timber.hand);
    }

    /** Whether what is carried waits over the tower for a finger to lay it. */
    get isWaiting() {
        return this.stage === 'LAY' && !this.path && !this.isLowered;
    }

    /** Has what is carried go over a place, from the middle of the top. */
    aim(x, y) {
        if (this.isWaiting) this.over = [clamp(x, -FARTHEST, FARTHEST), clamp(y, -FARTHEST, FARTHEST)];
    }

    get isTurned() {
        return heightOf(this.levels) % 2 === 1;
    }

    get isOver() {
        const [x, y] = this.over;

        return this.isTurned ? isOver(y, x) : isOver(x, y);
    }

    /** Where a hand lays it that feels its way: beside what lies there already, close to it or with room for one between. */
    get place() {
        const c = this.isTurned ? 0 : 1;
        const top = this.levels.at(-1);
        if (!this.isOver || top.length === 3) return this.over;

        const { mid } = this.top;
        const wanted = this.over[c];
        const laid = top.map((block) => (c ? this.blocks[block].y : this.blocks[block].x) - mid[c]);
        const isFree = (at) => laid.every((each) => Math.abs(at - each) > BESIDE - .1) && (laid.length > 1 || Math.abs(at - laid[0]) < BESIDE + .1 || Math.abs(at - laid[0]) > ROOM - .1);
        const between = laid.reduce((sum, each) => sum + each, 0) / laid.length;
        const beside = laid.flatMap((each) => [each - ROOM, each - BESIDE, each + BESIDE, each + ROOM]).filter((at) => Math.abs(at) < OUTMOST);
        const at = [wanted, between, ...beside].filter(isFree).reduce((best, each) => (best === undefined || Math.abs(each - wanted) < Math.abs(best - wanted) ? each : best), undefined) ?? between;

        return c ? [this.over[0], at] : [at, this.over[1]];
    }

    get top() {
        return topOf(this.levels, this.blocks);
    }

    /** How what is held is turned when it lies along a level way, or against it if that is nearer. */
    lying([x, y]) {
        const { qz, qw } = this.held;
        const [one, two] = [[x, y], [-x, -y]].map(([a, b]) => [0, 0, (b < 0 ? -1 : 1) * Math.sqrt(Math.max(0, (1 - a) / 2)), Math.sqrt(Math.max(0, (1 + a) / 2))]);

        return Math.abs(one[2] * qz + one[3] * qw) >= Math.abs(two[2] * qz + two[3] * qw) ? one : two;
    }

    /** Whether what is held is so far past everything over and under it, by its long side or across. */
    isPast(along, across) {
        const { held } = this;
        const [ux, uy, , vx, vy] = held.axes;

        return this.blocks.every((other) => {
            const up = Math.abs(other.z - held.z);
            if (other === held || up > 2.5 * THICK || up < THICK / 2) return true;

            const [x, y] = [other.x - held.x, other.y - held.y];
            const apart = (a, b, half) => Math.abs(x * a + y * b) - (half + other.reach(a, b, 0));
            return apart(ux, uy, held.half[0]) >= along || apart(vx, vy, held.half[1]) >= across;
        });
    }

    /** Which have dropped since the turn began, or it was laid, but for the one in hand. */
    get dropped() {
        return this.blocks.filter(({ at, z }) => z < this.began[at] - DROPS && !(this.stage === 'LAY' && at === this.block));
    }

    /** Has the hand take what is nearly out the rest of the way by itself, on as it has come since the turn began: out of the tower, up beside it, and over the top. */
    lift() {
        const { timber, held } = this;
        const { mid, high } = this.top;
        const [x, y] = [held.x - this.rest[held.at][0] / FINE, held.y - this.rest[held.at][1] / FINE];
        const out = Math.max(length(x, y), 1);
        const [ax, ay] = [x / out, y / out];
        const far = (block) => block.x * ax + block.y * ay;
        const most = this.blocks.reduce((sum, each) => (each === held || each.z <= held.z - 2 * THICK ? sum : Math.max(sum, far(each) + each.reach(ax, ay, 0) + held.reach(ax, ay, 0) + SPARE)), far(held));
        const free = [held.x + (most - far(held)) * ax, held.y + (most - far(held)) * ay];
        const turned = timber.hand?.turned;

        this.carry(free[0] - mid[0], free[1] - mid[1]);
        if (turned) timber.hand.turned = turned;
        this.path.unshift([...free, held.z, SLIDES], [...free, high + THICK / 2 + OVER + 24, LIFTS]);
    }

    /** Puts what is held in the hand, on its way to wait beside the middle of the top, out along a way. */
    carry(x, y) {
        const { mid, high, way } = this.top;
        const far = Math.max(length(x, y), 1);

        this.levels = without(this.levels, this.block);
        this.stage = 'LAY';
        this.tapped = 0;
        this.timber.hand = new Hand(this.held, [0, 0, 0]);
        this.over = [x / far * WAITS_AT, y / far * WAITS_AT];
        this.path = [[mid[0] + this.over[0], mid[1] + this.over[1], high + THICK / 2 + OVER, LIFTS]];
        this.laid = this.lying(way);
    }

    /** Has the hand go a tick further along its path, and turn what it has across the top once it is up. */
    bring() {
        const { timber, path, laid } = this;
        const { hand } = timber;
        const [next] = path;

        if (next) {
            const [x, y, z] = [next[0] - hand.to[0], next[1] - hand.to[1], next[2] - hand.to[2]];
            const part = next[3] * TICK / Math.max(length(x, y, z), 1e-6);

            if (part < 1) hand.to = [hand.to[0] + x * part, hand.to[1] + y * part, hand.to[2] + z * part];
            else hand.to = path.shift().slice(0, 3);
        }
        if (path.length < 3) timber.carried = this.held;
        if (path.length < 2) hand.turned = nearer(hand.turned, laid, .12);
        if (!path.length && hand.turned === laid) this.path = undefined;
    }

    /** Has the hand follow the finger over the top, or lower what it has until that lies. */
    put() {
        const { timber, held } = this;
        const { hand } = timber;
        const { mid, high, under } = this.top;

        if (!this.isLowered) {
            const [x, y] = this.place;
            const to = [mid[0] + x, mid[1] + y, high + THICK / 2 + OVER];
            hand.to = hand.to.map((each, c) => each + (to[c] - each) * .35);
            return;
        }

        hand.push = GENTLY;
        hand.to = [hand.to[0], hand.to[1], hand.to[2] - LOWERS * TICK];
        // Let go of once what is under it carries it, or where it hangs too low for anything to
        if (timber.carries(held) > SETS || hand.to[2] < under - THICK) {
            this.leave();
            timber.hand = timber.carried = undefined;
        }
    }

    /** Counts what is held as one that lies on top from now on. */
    leave() {
        this.began[this.block] = this.top.under + THICK / 2;
        this.levels = stacked(this.levels, this.block);
        this.stage = 'LEFT';
    }

    /** A tick on, of 1/60 s. */
    tick() {
        const { timber } = this;

        if (this.tapped && --this.tapped === 0) timber.hand = undefined;
        if (this.stage === 'TAKE' && timber.hand && !this.tapped && this.isPast(FEEL.FREE_ALONG, FEEL.FREE_ACROSS)) this.lift();
        else if (this.path) this.bring();
        else if (this.stage === 'LAY') this.put();
        else if (this.stage === 'LEFT' && (timber.isStill || ++this.waited > WAITS)) this.stage = 'STOOD';
        if (this.stage === 'STOOD') {
            this.rubs = 0;
            return;
        }

        timber.tick();
        this.ticks++;
        if (this.stage === 'FELL') return this.fall();
        const { dropped } = this;
        if (dropped.some(({ at }) => this.stage !== 'TAKE' || at !== this.block)) this.stage = 'FELL';
        // One that dropped out by itself is taken in hand once it is clear of the tower
        else if (dropped.length && this.held.speed < 300 && this.isPast(AWAY, AWAY)) this.lift();
        this.listen();
    }

    /** Has the tower heard as it falls, each two blocks as they come together, but of many in a tick only the hardest, and lie still in the end. */
    fall() {
        this.hits = this.struck(HITS, LOUD_HIT, SOFTENS).slice(0, MOST);
        if (++this.waited > FALLS) this.timber.stands();
    }

    /** How loud each two blocks are that came together in the last tick and were apart before, the loudest first. */
    struck(least, loudest, softens) {
        const { ticks, met, timber: { hits } } = this;
        const fresh = [...hits].filter(([pair, fast]) => fast > least && !(ticks <= met.get(pair)));

        for (const [pair, fast] of hits) if (fast > MEETS) met.set(pair, ticks + PARTS);
        return fresh.map(([, fast]) => loud((fast / loudest) ** softens)).toSorted((one, other) => other - one);
    }

    /** Has the tick heard: wood just as it slides on wood, what comes down on wood as it does, and a tap as the finger strikes, on a block that does not give. */
    listen() {
        this.rubs = Math.round(Math.min(100 * (this.timber.rub / LOUD_RUB) ** HUSHES, 100));
        this.knocked += this.struck(KNOCKS, LOUD_KNOCK, 1)[0] ?? 0;
        if (this.tapped === FEEL.TAP_TICKS - 1 && length(this.held.x - this.at[0], this.held.y - this.at[1]) < GIVES) this.stuck += STUCK;
    }

    /** What there is to hear of the turn now, as a piece tells it. */
    get heard() {
        const { turn, stage, rubs, stuck, knocked } = this;

        return { turn, stage, rubs, stuck, knocked };
    }

    /** What there is to tell the host now, if anything: as it changes and for as long as wood slides, every few ticks and at once as a stage ends, and again each second while what it `shows` is older. */
    report(shows) {
        const { last, stage, block, turn, rubs, stuck, knocked } = this;
        const isOver = stage === last.stage && ['STOOD', 'FELL'].includes(stage);
        this.since++;

        if (!isOver && (stage !== last.stage || this.since >= EACH)) {
            const isExact = ['STOOD', 'FELL'].includes(stage);
            const moved = {};
            for (const each of this.blocks) {
                const now = each.told(stage === 'FELL');
                const before = isExact ? undefined : last.moved?.[each.at];
                const from = before ?? this.rest[each.at];
                const least = isExact || rubs && each.at === block ? 0 : SHIFTS;
                const at = now.some((value, c) => Math.abs(value - (from[c] ?? 0)) > least) ? now : before;
                if (at) moved[each.at] = at;
            }
            const next = said({ turn, told: this.told, stage, held: block, moved, rubs, stuck, knocked });

            if (rubs || JSON.stringify(next) !== JSON.stringify(last)) {
                this.last = { ...next, told: ++this.told };
                this.since = 0;
                return this.last;
            }
        }
        if (this.since < AGAIN || (shows.told ?? 0) >= this.told) return undefined;

        this.since = 0;
        return last;
    }
}

/** How loud, from 10 to 100, for so much of what is as loud as it gets. */
const loud = (part) => Math.round(clamp(100 * part, 10, 100));

/** So far of the way from one turn to another, or all of it once it is as good as there. */
function nearer(from, to, by) {
    const alike = from[0] * to[0] + from[1] * to[1] + from[2] * to[2] + from[3] * to[3];
    if (1 - Math.abs(alike) < 1e-6) return to;

    const mixed = from.map((each, c) => each + ((alike < 0 ? -to[c] : to[c]) - each) * by);
    const long = Math.sqrt(mixed[0] * mixed[0] + mixed[1] * mixed[1] + mixed[2] * mixed[2] + mixed[3] * mixed[3]);
    return mixed.map((each) => each / long);
}
