import { SIDE, byHand, doneBy, handOf } from './drawing.js';
import { clamp } from './live.js';

// All as in the app's Grooming.kt, which says why, and to the last bit: only + - * / and square roots, kept as the app's floats
export const [WIDE, HIGH, COUNT, LONG] = [77, 107.5, 11000, .7];

const [REACH, FORGETS, UNDER, PULL] = [9.5, 12.5, 4.2, 13000];
const [HOLDS, STAYS] = [6.5, .33];
const [STEP, MOST, GATHERS] = [.85, 4, 36];
const [NEAR, LOOKS, CELLS, PUSH, CLING] = [.8, 2, 36, 40, 35];
const [GRIP, SLIPS, FASTEST] = [5.2, .0133, 2.2];
const [TURNS, LEANS] = [.4, .9];
const [STRANDS, SHEDS, EASES] = [11, 7, .09];
const EACH = ['x', 'y', 'c', 's', 'by', 'stroke', 'stays', 'goes'];
const [LEAST, WITHIN] = [2, 3];
const FAR_BEHIND = 200;
const [GLIDES, UNSEEN] = [.8, .05];
const [NOSE_X, NOSE_Y, NOSE, RIM] = [34.6, 48.6, 1.7, .25];

/** So far across and down the card, as the point of it, for a place off it the nearest on it. */
export const pointAt = (x, y) => Math.floor(clamp(x / WIDE, 0, 1) * (SIDE - 1)) * SIDE + Math.floor(clamp(y / HIGH, 0, 1) * (SIDE - 1));

class Chance {
    constructor(seed) {
        this.state = Math.imul(seed ^ 0x5bd1e995, 0x9e3779b1);
    }

    next() {
        this.state = (this.state + 0x6d2b79f5) | 0;
        let mixed = Math.imul(this.state ^ (this.state >>> 15), this.state | 1);
        mixed ^= mixed + Math.imul(mixed ^ (mixed >>> 7), mixed | 61);

        return ((mixed ^ (mixed >>> 14)) >>> 0) / 4294967296;
    }
}

class Magnet {
    isDown = false;

    put(hand, x, y) {
        const seed = Math.floor(x * 16) * 4099 + Math.floor(y * 16) * 17 + hand + 1;

        Object.assign(this, { isDown: true, stroke: seed, chance: new Chance(seed), x, y, dx: 0, dy: 0, wayX: 0, wayY: 0, trails: 0, sheds: 0, back: 0, aside: 0, thick: 0, turn: 0 });
        this.until = SHEDS * this.chance.next();
    }
}

export class Grooming {
    constructor(sheet) {
        for (const each of ['x', 'y', 'c', 's', 'grip', 'tail', 'fan', 'goes']) this[each] = new Float32Array(COUNT);
        this.stroke = new Int32Array(COUNT);
        this.stays = new Uint8Array(COUNT);
        this.by = new Int8Array(COUNT).fill(-1);
        this.magnets = new Map();
        this.waiting = [];
        this.done = 0;
        this.left = 0;

        this.near = new Int32Array(COUNT);
        this.reached = 0;
        this.first = new Int32Array(CELLS * CELLS + 2);
        this.cell = new Int32Array(COUNT);
        for (const each of ['pullX', 'pullY', 'wasX', 'wasY']) this[each] = new Float64Array(COUNT);

        const chance = new Chance(sheet);
        const strands = Array.from({ length: STRANDS }, (_, at) => [3.5 + 6.5 * chance.next(), (at - 5) * .11 + (chance.next() - .5) * .12]);
        for (let i = 0; i < COUNT; i++) {
            const [long, lean] = strands[Math.floor(chance.next() * STRANDS)];
            const far = chance.next();
            this.tail[i] = far * Math.sqrt(Math.sqrt(far)) * long;
            this.fan[i] = this.tail[i] * lean + (chance.next() - .5) * 2.4;

            const across = chance.next();
            const slope = across * 2 - .8;
            this.x[i] = RIM + across * (WIDE - 2 * RIM);
            this.y[i] = HIGH - RIM - (12.5 - 3 * slope * slope) * chance.next();

            const [c, s] = [chance.next() * 2 - 1, chance.next() * 2 - 1];
            const size = Math.sqrt(c * c + s * s) || 1;
            this.c[i] = c / size;
            this.s[i] = s / size;

            const grip = chance.next();
            this.grip[i] = .6 + grip * Math.sqrt(grip) * .9;
        }
    }

    add(entry) {
        this.waiting.push(entry);
    }

    /** One step of the first entry that is not over, if any, and whose that was once it is. */
    step() {
        const entry = this.waiting[this.done];
        const hand = handOf(entry);
        const point = doneBy(entry);
        if (!this.magnets.has(hand)) this.magnets.set(hand, new Magnet());
        const magnet = this.magnets.get(hand);

        this.reached = 0;
        if (point < 0) {
            this.lift(magnet);
        } else {
            const x = Math.floor(point / SIDE) * WIDE / (SIDE - 1);
            const y = point % SIDE * HIGH / (SIDE - 1);
            if (!magnet.isDown) {
                magnet.put(hand, x, y);
                this.left = GATHERS;
            } else if (!this.left) {
                const [dx, dy] = [x - magnet.x, y - magnet.y];
                this.left = clamp(Math.ceil(Math.sqrt(dx * dx + dy * dy) / STEP), 1, MOST);
            }

            magnet.dx = (x - magnet.x) / this.left;
            magnet.dy = (y - magnet.y) / this.left;
            magnet.x += magnet.dx;
            magnet.y += magnet.dy;
            this.shed(magnet);
            this.comb(magnet, hand);
            this.left--;
        }
        if (this.left) return undefined;

        // Let go of a few thousand at once, which a long queue is too long to do for each
        if (++this.done === this.waiting.length || this.done > 4096) this.waiting.splice(0, this.done), this.done = 0;
        return hand;
    }

    get isWaiting() {
        return this.done < this.waiting.length;
    }

    get waits() {
        return this.waiting.length - this.done;
    }

    /** Does as many steps as are due in a frame and in time, and has `afterStep` told whose entry each was the last of. */
    goOn(isInTime, afterStep) {
        let due = Math.max(LEAST, Math.ceil(this.waits / WITHIN));

        while (this.isWaiting && due-- > 0 && isInTime()) afterStep(this.step());
    }

    /** How surely the filing at `i` goes along with that magnet: all the way is 1. */
    goesWith(magnet, i) {
        return this.stroke[i] === magnet.stroke && !this.stays[i] ? this.goes[i] : 0;
    }

    isAs(other, i) {
        return this.x[i] === other.x[i] && this.y[i] === other.y[i] && this.c[i] === other.c[i] && this.s[i] === other.s[i] && this.stroke[i] === other.stroke[i] && this.stays[i] === other.stays[i];
    }

    take(other, i) {
        for (const each of EACH) this[each][i] = other[each][i];
    }

    lift(magnet) {
        if (magnet.isDown) for (let i = 0; i < COUNT; i++) if (this.stroke[i] === magnet.stroke) this.stroke[i] = 0;
        magnet.isDown = false;
    }

    comb(magnet, hand) {
        const { x, y, c, s, grip, tail, fan, goes, stroke, stays, by, near, first, cell, pullX, pullY, wasX, wasY } = this;
        const { dx, dy, wayX, wayY, trails } = magnet;
        const [fromX, fromY] = [magnet.x - dx, magnet.y - dy];
        const left = Math.floor(fromX / NEAR) - CELLS / 2;
        const top = Math.floor(fromY / NEAR) - CELLS / 2;
        let count = 0;

        first.fill(0);
        for (let i = 0; i < COUNT; i++) {
            const overX = fromX - x[i];
            const overY = fromY - y[i];
            if (overX * overX + overY * overY > FORGETS * FORGETS) continue;

            const back = tail[i] * trails;
            const over = fan[i] * trails;
            const toX = overX - wayX * back - wayY * over;
            const toY = overY - wayY * back + wayX * over;
            const far = toX * toX + toY * toY;
            if (far > REACH * REACH) {
                if (stroke[i] === magnet.stroke) stroke[i] = 0;
                continue;
            }

            if (stroke[i] !== magnet.stroke) {
                stroke[i] = magnet.stroke;
                stays[i] = magnet.chance.next() < STAYS ? 1 : 0;
            }
            const depth = far + UNDER * UNDER;
            const pull = PULL / (depth * depth);
            pullX[count] = toX * pull;
            pullY[count] = toY * pull;
            goes[i] = clamp(HOLDS - Math.sqrt(far) * (.75 + .35 * grip[i]), 0, 1);
            cell[count] = Math.floor(x[i] / NEAR) - left + CELLS * (Math.floor(y[i] / NEAR) - top);
            first[cell[count] + 2]++;
            near[count++] = i;
        }
        this.reached = count;

        // Where each cell's begin among all of them, a cell at a time, as they lay before any of them moved
        for (let at = 2; at < first.length; at++) first[at] += first[at - 1];
        for (let k = 0; k < count; k++) {
            const at = first[cell[k] + 1]++;
            wasX[at] = x[near[k]];
            wasY[at] = y[near[k]];
        }

        magnet.turn ^= 1;
        for (let k = 0; k < count; k++) {
            const i = near[k];
            const pull = Math.sqrt(pullX[k] * pullX[k] + pullY[k] * pullY[k]);
            const ux = pull ? pullX[k] / pull : 0;
            const uy = pull ? pullY[k] / pull : 0;
            const strong = Math.min(1, pull / 12);

            if (pull > 1.5) {
                const lean = (grip[i] - 1) * LEANS;
                const [toC, toS] = [ux - uy * lean, uy + ux * lean];
                const share = toC * c[i] + toS * s[i] < 0 ? -strong * TURNS : strong * TURNS;
                const nowC = c[i] * (1 - strong * TURNS) + toC * share;
                const nowS = s[i] * (1 - strong * TURNS) + toS * share;
                const size = Math.sqrt(nowC * nowC + nowS * nowS) || 1;
                c[i] = nowC / size;
                s[i] = nowS / size;
            }
            if (stays[i]) continue;

            let [forceX, forceY] = [pullX[k], pullY[k]];
            if ((i & 1) === magnet.turn) {
                const column = Math.floor(x[i] / NEAR - .5) - left;
                const row = Math.floor(y[i] / NEAR - .5) - top;

                for (let at = 0; at < 4; at++) {
                    const beside = column + (at & 1) + CELLS * (row + (at >> 1));
                    const start = first[beside];
                    const end = first[beside + 1];
                    const each = Math.max(1, (end - start) / LOOKS);

                    for (let other = start; other < end && other < start + LOOKS; other++) {
                        const awayX = x[i] - wasX[other];
                        const awayY = y[i] - wasY[other];
                        const far = awayX * awayX + awayY * awayY;
                        if (far >= NEAR * NEAR || far < 1e-9) continue;

                        const long = Math.sqrt(far);
                        const close = 1 - long / NEAR;
                        const along = (awayX * ux + awayY * uy) / long;
                        const force = (close * close * PUSH + strong * (1 - 3 * along * along) * close * CLING) / long * each;
                        forceX += awayX * force;
                        forceY += awayY * force;
                    }
                }
            }

            const force = Math.sqrt(forceX * forceX + forceY * forceY);
            const slides = force > GRIP * grip[i] ? Math.min(FASTEST, (force - GRIP * grip[i]) * SLIPS / grip[i]) / force : 0;
            const [byX, byY] = [forceX * slides + dx * goes[i], forceY * slides + dy * goes[i]];
            if (byX || byY) {
                this.move(i, x[i] + byX, y[i] + byY);
                by[i] = hand;
            }
        }
    }

    shed(magnet) {
        const { dx, dy, chance } = magnet;
        const far = Math.sqrt(dx * dx + dy * dy);
        if (!far) return;

        const ease = Math.min(1, far * EASES);
        const [aheadX, aheadY] = [dx / far, dy / far];
        magnet.wayX += (aheadX - magnet.wayX) * ease;
        magnet.wayY += (aheadY - magnet.wayY) * ease;
        magnet.trails += (1 - magnet.trails) * ease;

        magnet.until -= far;
        if (magnet.until <= 0) {
            const long = chance.next();
            magnet.sheds = .8 + 4.5 * long * Math.sqrt(long);
            magnet.until = magnet.sheds + SHEDS * (.35 + 1.3 * chance.next());
            magnet.back = 4 + 3 * chance.next();
            magnet.aside = (chance.next() - .5) * 6;
            magnet.thick = .35 + .75 * chance.next();
        }
        if (magnet.sheds <= 0) return;

        magnet.sheds -= far;
        magnet.aside += (chance.next() - .5) * .5;
        const x = magnet.x - aheadX * magnet.back - aheadY * magnet.aside;
        const y = magnet.y - aheadY * magnet.back + aheadX * magnet.aside;
        for (let i = 0; i < COUNT; i++) {
            const [overX, overY] = [this.x[i] - x, this.y[i] - y];

            if (overX * overX + overY * overY < magnet.thick * magnet.thick && this.stroke[i] === magnet.stroke && chance.next() < .5) this.stays[i] = 1;
        }
    }

    /** Moves one there, but not off the card nor where its lid is pinched down to it. */
    move(i, toX, toY) {
        const [overX, overY] = [toX - NOSE_X, toY - NOSE_Y];
        const far = overX * overX + overY * overY;
        const out = far < NOSE * NOSE && far > 0 ? NOSE / Math.sqrt(far) : 1;

        this.x[i] = clamp(NOSE_X + overX * out, RIM, WIDE - RIM);
        this.y[i] = clamp(NOSE_Y + overY * out, RIM, HIGH - RIM);
    }
}

/**
 * The filings of a `sheet` as this page shows them, as the app's Groomed: as the drawing that the host tells of leaves them, but for those that the
 * magnet of the `hand` at this page, if it has one, has touched since, which move at once.
 */
export class Groomed {
    #sheet;
    #told;
    #hand;
    #read;
    #last;
    #touched = new Int32Array(COUNT);
    #drawn;
    #done;
    #toldOf;
    #heard;
    #awayX = new Float32Array(COUNT);
    #awayY = new Float32Array(COUNT);
    #isGliding = false;

    constructor(sheet, hand) {
        this.#sheet = sheet;
        this.#hand = hand;
        this.#startOver();
    }

    #startOver() {
        this.shown = new Grooming(this.#sheet);
        this.#told = new Grooming(this.#sheet);
        this.#read = this.#drawn = this.#done = this.#toldOf = this.#heard = 0;
        for (const each of [this.#touched, this.#awayX, this.#awayY]) each.fill(0);
    }

    get isMoving() {
        return this.shown.isWaiting || this.#told.isWaiting || this.#isGliding;
    }

    get isFarBehind() {
        return this.#told.waits > FAR_BEHIND;
    }

    magnet(hand) {
        return (hand === this.#hand ? this.shown : this.#told).magnets.get(hand);
    }

    x(i) {
        return this.shown.x[i] + this.#awayX[i];
    }

    y(i) {
        return this.shown.y[i] + this.#awayY[i];
    }

    tell(drawing) {
        if (this.#read > 0 && drawing[this.#read - 1] !== this.#last) this.#startOver();

        while (this.#read < drawing.length) {
            const entry = this.#last = drawing[this.#read++];
            this.#told.add(entry);
            if (handOf(entry) === this.#hand) this.#toldOf++;
        }
    }

    draw(each) {
        if (this.#drawn < this.#toldOf) this.#drawn = this.#done = this.#toldOf;
        this.shown.add(byHand(this.#hand, each));
        this.#drawn++;
    }

    forget() {
        this.#heard = Math.max(this.#heard, this.#drawn);
    }

    tick(isInTime = () => true) {
        const [shown, told, touched, awayX, awayY] = [this.shown, this.#told, this.#touched, this.#awayX, this.#awayY];

        shown.goOn(isInTime, (whose) => {
            for (let k = 0; k < shown.reached; k++) touched[shown.near[k]] = this.#done + 1;
            if (whose !== undefined) this.#done++;
        });
        told.goOn(isInTime, (whose) => {
            if (whose === this.#hand) this.#heard++;
        });

        this.#isGliding = false;
        for (let i = 0; i < COUNT; i++) {
            awayX[i] = glided(awayX[i]);
            awayY[i] = glided(awayY[i]);
            if (touched[i] <= this.#heard && !shown.isAs(told, i)) this.#goBack(i);
            if (awayX[i] !== 0 || awayY[i] !== 0) this.#isGliding = true;
        }
    }

    #goBack(i) {
        const [shown, told] = [this.shown, this.#told];

        if (this.#touched[i] > 0) {
            this.#awayX[i] += shown.x[i] - told.x[i];
            this.#awayY[i] += shown.y[i] - told.y[i];
            this.#touched[i] = 0;
        }
        shown.take(told, i);
    }
}

const glided = (away) => (Math.abs(away * GLIDES) < UNSEEN ? 0 : away * GLIDES);
