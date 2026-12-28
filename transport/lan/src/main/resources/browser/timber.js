import { FEEL } from './feel.js';

// How a tower of wooden blocks moves, a tick at a time, step for step as the app's Timber.kt, which says why: both come to the same to the last bit, since
// they add, take away, multiply, divide and take square roots in the same order, and do nothing else. A change to one is a change to both, and
// TowerAlikeTest fails where they part

export const [LONG, WIDE, THICK] = [75, 24.65, 15];
export const TICK = 1 / 60;
const STEPS = 48;
const STEP = TICK / STEPS;

// What a place, a turn and a speed are told in
export const FINE = 1000;
const [TURNED, FAST] = [100000, 10];

const [MASS, GRAVITY, ROLL] = [.015, 9810, 2.6];
const [STIFF, DAMP] = [1700, .65];
const [STANDS, FIRMS, FALLEN] = [8, .12, 2];
const [FALLS, LOSES, SPRINGS] = [160, .75, 250];
const [SLIPS, NEAR, STRIDE, STAYS, PARTS] = [3, .6, 2.5, .12, 4];
// Worked out here, since Safari drops the compiled `press` whenever a whole number out of a list of fractions is multiplied in it, eight times as slow
const SLIDES = SLIPS * SLIPS;
const [STILL, RESTS] = [.35, 24];
const [CREAKS, HARDLY] = [5, 40];
const [REACH, FLOOR] = [6700, 45];

const [GRIP, EASES, LEVEL, STEADIES, FIRM] = [500, 6, 350000, 1400, 60000];

export const length = (x, y, z = 0) => Math.sqrt(x * x + y * y + z * z);

/** One block, and how it goes. The table is one as well, which nothing moves. */
export class WoodBlock {
    constructor(at, thick) {
        this.at = at;
        this.half = [LONG / 2, WIDE / 2, thick / 2];
        this.axes = new Float64Array(9);
        this.inverse = new Float64Array(6);
        this.x = this.y = this.z = this.qx = this.qy = this.qz = 0;
        this.qw = 1;
        this.vx = this.vy = this.vz = this.wx = this.wy = this.wz = 0;
        this.fx = this.fy = this.fz = this.tx = this.ty = this.tz = 0;
        this.sx = this.sy = this.sz = 0;
        this.firm = STANDS;
        this.strayed = STAYS;
        this.turn();
    }

    /** Puts it where it is told to be, and has it go as fast. */
    put([x, y, z, qx, qy, qz, qw, vx = 0, vy = 0, vz = 0, wx = 0, wy = 0, wz = 0]) {
        const long = Math.sqrt(qx * qx + qy * qy + qz * qz + qw * qw) || 1;

        [this.x, this.y, this.z] = [x / FINE, y / FINE, z / FINE];
        [this.qx, this.qy, this.qz, this.qw] = [qx / long, qy / long, qz / long, qw / long];
        [this.vx, this.vy, this.vz] = [vx / FAST, vy / FAST, vz / FAST];
        [this.wx, this.wy, this.wz] = [wx / FINE, wy / FINE, wz / FINE];
        this.turn();
    }

    /** Where it is as it is told, and how fast it goes too if that `matters`. */
    told(matters) {
        const at = [this.x, this.y, this.z].map((each) => Math.round(each * FINE));
        const turned = [this.qx, this.qy, this.qz, this.qw].map((each) => Math.round(each * TURNED));
        const going = [this.vx, this.vy, this.vz].map((each) => Math.round(each * FAST));
        const spin = [this.wx, this.wy, this.wz].map((each) => Math.round(each * FINE));

        return [...at, ...turned, ...(matters ? [...going, ...spin] : [])];
    }

    /** Over what place of the table its middle is in so many `seconds`, as it goes now. */
    ahead(seconds) {
        return [this.x + this.vx * seconds, this.y + this.vy * seconds];
    }

    /** How fast any part of it goes at the most. */
    get speed() {
        return length(this.vx, this.vy, this.vz) + 30 * length(this.wx, this.wy, this.wz);
    }

    /** How far it reaches from its middle along a way. */
    reach(x, y, z) {
        const { half, axes } = this;

        return half[0] * Math.abs(axes[0] * x + axes[1] * y + axes[2] * z) + half[1] * Math.abs(axes[3] * x + axes[4] * y + axes[5] * z) + half[2] * Math.abs(axes[6] * x + axes[7] * y + axes[8] * z);
    }

    /** Works out where its sides point, and how hard it is to turn, from how it is turned. */
    turn() {
        const { qx: x, qy: y, qz: z, qw: w, axes, inverse, half: [hx, hy, hz] } = this;

        axes[0] = 1 - 2 * (y * y + z * z);
        axes[1] = 2 * (x * y + z * w);
        axes[2] = 2 * (x * z - y * w);
        axes[3] = 2 * (x * y - z * w);
        axes[4] = 1 - 2 * (x * x + z * z);
        axes[5] = 2 * (y * z + x * w);
        axes[6] = 2 * (x * z + y * w);
        axes[7] = 2 * (y * z - x * w);
        axes[8] = 1 - 2 * (x * x + y * y);

        const ix = 3 / (ROLL * MASS * (hy * hy + hz * hz));
        const iy = 3 / (MASS * (hx * hx + hz * hz));
        const iz = 3 / (MASS * (hx * hx + hy * hy));
        for (let r = 0, k = 0; r < 3; r++) for (let c = r; c < 3; c++, k++) inverse[k] = ix * axes[r] * axes[c] + iy * axes[3 + r] * axes[3 + c] + iz * axes[6 + r] * axes[6 + c];
    }

    push(fx, fy, fz, tx, ty, tz) {
        this.fx += fx;
        this.fy += fy;
        this.fz += fz;
        this.tx += tx;
        this.ty += ty;
        this.tz += tz;
    }

    step() {
        const { inverse, vx, wx } = this;
        const time = STEP / this.firm;
        const push = time / MASS;
        const [tx, ty, tz] = [this.tx * time, this.ty * time, this.tz * time];

        this.vx = vx + this.fx * push;
        this.vy += this.fy * push;
        this.vz += this.fz * push - GRAVITY * time;
        this.wx = wx + (inverse[0] * tx + inverse[1] * ty + inverse[2] * tz);
        this.wy += inverse[1] * tx + inverse[3] * ty + inverse[4] * tz;
        this.wz += inverse[2] * tx + inverse[4] * ty + inverse[5] * tz;
        this.x += this.vx * STEP;
        this.y += this.vy * STEP;
        this.z += this.vz * STEP;
        this.sx += this.wx * STEP;
        this.sy += this.wy * STEP;
        this.sz += this.wz * STEP;
        this.fx = this.fy = this.fz = this.tx = this.ty = this.tz = 0;
    }

    /** Turns it by as much as it has since it was last looked at, and has it creak to a halt. */
    settle(time) {
        const fast = this.speed;

        this.strayed += fast * time;
        if (fast < HARDLY) {
            const left = 1 - CREAKS * time * (1 - fast / HARDLY);
            this.vx *= left;
            this.vy *= left;
            this.vz *= left;
            this.wx *= left;
            this.wy *= left;
            this.wz *= left;
        }

        const [x, y, z] = [this.sx / 2, this.sy / 2, this.sz / 2];
        const { qx, qy, qz, qw } = this;
        const nx = qx + x * qw + y * qz - z * qy;
        const ny = qy + y * qw + z * qx - x * qz;
        const nz = qz + z * qw + x * qy - y * qx;
        const nw = qw - x * qx - y * qy - z * qz;
        const long = 1 / Math.sqrt(nx * nx + ny * ny + nz * nz + nw * nw);

        this.qx = nx * long;
        this.qy = ny * long;
        this.qz = nz * long;
        this.qw = nw * long;
        this.sx = this.sy = this.sz = 0;
        this.turn();
    }
}

/** Where two blocks touch, or may: the way from the one to the other, and each point where they do. */
class Touch {
    constructor(one, two, nx, ny, nz) {
        this.one = one;
        this.two = two;
        this.pair = 100 * one.at + two.at;
        this.nx = nx;
        this.ny = ny;
        this.nz = nz;
        this.points = [];
    }

    /** Has them touch at a place as well, so far apart. */
    at(x, y, z, gap) {
        const { one, two } = this;

        this.points.push(new Contact(x - one.x, y - one.y, z - one.z, x - two.x, y - two.y, z - two.z, gap));
        return this;
    }

    /** Friction goes on from how far it was stretched where the same two touched at nearly the same place. */
    recall(before) {
        const { nx, ny, nz } = this;
        if (!before || before.nx * nx + before.ny * ny + before.nz * nz < .9) return;

        for (const point of this.points) {
            let nearest;
            let least = 16;

            for (const was of before.points) {
                const [x, y, z] = [was.ax - point.ax, was.ay - point.ay, was.az - point.az];
                const far = x * x + y * y + z * z;
                if (far < least) [nearest, least] = [was, far];
            }
            if (!nearest) continue;

            const along = nearest.dx * nx + nearest.dy * ny + nearest.dz * nz;
            point.dx = nearest.dx - along * nx;
            point.dy = nearest.dy - along * ny;
            point.dz = nearest.dz - along * nz;
            point.load = nearest.load;
            point.slack = nearest.slack;
        }
    }

    /** Pushes the two apart at each point, and drags at what slides. Tells how fast they came together, and how hard they rub. */
    press(heard) {
        const { one, two, nx, ny, nz } = this;
        const firm = Math.min(one.firm, two.firm);
        const stiff = STIFF * firm;
        const damp = DAMP * firm;
        const { vx, vy, vz, wx, wy, wz } = one;
        const ux = two.vx - vx;
        const uy = two.vy - vy;
        const uz = two.vz - vz;
        const { wx: ox, wy: oy, wz: oz } = two;
        let [fx, fy, fz, sx, sy, sz, tx, ty, tz] = [0, 0, 0, 0, 0, 0, 0, 0, 0];
        let hit = 0;

        for (const point of this.points) {
            const { ax, ay, az, bx, by, bz } = point;
            let x = ux + oy * bz - oz * by - (wy * az - wz * ay);
            let y = uy + oz * bx - ox * bz - (wz * ax - wx * az);
            let z = uz + ox * by - oy * bx - (wx * ay - wy * ax);

            const apart = x * nx + y * ny + z * nz;
            const wide = point.gap += apart * STEP;
            if (point.slack < 0) point.slack += PARTS * STEP;
            const gap = wide - (point.slack < 0 ? point.slack : 0);
            if (gap >= 0) {
                point.load = point.dx = point.dy = point.dz = 0;
                continue;
            }

            let push = -stiff * gap;
            if (apart > 0) push *= 1 - LOSES * (apart < SPRINGS ? apart / SPRINGS : 1);
            push -= damp * apart;
            if (push < 0) push = 0;
            if (point.load === 0 && -apart > hit) hit = -apart;
            point.load = push;

            x -= apart * nx;
            y -= apart * ny;
            z -= apart * nz;
            const dx = point.dx + x * STEP;
            const dy = point.dy + y * STEP;
            const dz = point.dz + z * STEP;
            let gx = -stiff * dx - damp * x;
            let gy = -stiff * dy - damp * y;
            let gz = -stiff * dz - damp * z;
            const slides = x * x + y * y + z * z;
            const isSliding = slides > SLIDES;
            const most = (isSliding ? FEEL.RUBS : FEEL.HOLDS) * push;
            const pull = gx * gx + gy * gy + gz * gz;
            if (pull > most * most) {
                const part = most / Math.sqrt(pull);
                gx *= part;
                gy *= part;
                gz *= part;
                point.dx = -gx / stiff;
                point.dy = -gy / stiff;
                point.dz = -gz / stiff;
                if (isSliding) heard.rub += most * slides;
            } else {
                point.dx = dx;
                point.dy = dy;
                point.dz = dz;
            }

            gx += push * nx;
            gy += push * ny;
            gz += push * nz;
            fx += gx;
            fy += gy;
            fz += gz;
            sx += ay * gz - az * gy;
            sy += az * gx - ax * gz;
            sz += ax * gy - ay * gx;
            tx += by * gz - bz * gy;
            ty += bz * gx - bx * gz;
            tz += bx * gy - by * gx;
        }
        one.push(-fx, -fy, -fz, -sx, -sy, -sz);
        two.push(fx, fy, fz, tx, ty, tz);
        if (hit) heard.hits.set(this.pair, Math.max(hit, heard.hits.get(this.pair) ?? 0));
    }
}

/** A point where two touch: where it is from the middle of each, how far apart they are there, and how far friction is stretched. */
class Contact {
    constructor(ax, ay, az, bx, by, bz, gap) {
        this.ax = ax;
        this.ay = ay;
        this.az = az;
        this.bx = bx;
        this.by = by;
        this.bz = bz;
        this.gap = gap;
        this.slack = gap < 0 ? gap : 0;
        this.load = this.dx = this.dy = this.dz = 0;
    }
}

/** A finger on a block, at a point of it told from its middle along its sides, which takes that `to` a place and keeps the block `turned` as it is. */
export class Hand {
    constructor(block, grip, push = FEEL.PUSH) {
        Object.assign(this, { block, grip, push });
        const [x, y, z] = this.from;

        this.to = [block.x + x, block.y + y, block.z + z];
        this.turned = [block.qx, block.qy, block.qz, block.qw];
    }

    /** The point it has, from the middle of the block. */
    get from() {
        const { grip: [a, b, c], block: { axes } } = this;

        return [a * axes[0] + b * axes[3] + c * axes[6], a * axes[1] + b * axes[4] + c * axes[7], a * axes[2] + b * axes[5] + c * axes[8]];
    }

    hold() {
        const { block, push, to, turned: [ux, uy, uz, uw] } = this;
        const { qx, qy, qz, qw, wx, wy, wz } = block;
        const [x, y, z] = this.from;

        let fx = GRIP * (to[0] - block.x - x) - EASES * (block.vx + wy * z - wz * y);
        let fy = GRIP * (to[1] - block.y - y) - EASES * (block.vy + wz * x - wx * z);
        let fz = GRIP * (to[2] - block.z - z) - EASES * (block.vz + wx * y - wy * x);
        const hard = length(fx, fy, fz);
        const part = hard > push ? push / hard : 1;
        this.pressed = hard * part;
        fx *= part;
        fy *= part;
        fz *= part;

        const side = uw * qw + ux * qx + uy * qy + uz * qz < 0 ? -2 : 2;
        const tx = LEVEL * (side * (ux * qw - uw * qx - uy * qz + uz * qy) - block.sx) - STEADIES * wx;
        const ty = LEVEL * (side * (uy * qw - uw * qy - uz * qx + ux * qz) - block.sy) - STEADIES * wy;
        const tz = LEVEL * (side * (uz * qw - uw * qz - ux * qy + uy * qx) - block.sz) - STEADIES * wz;
        const firm = length(tx, ty, tz);
        const eased = firm > FIRM ? FIRM / firm : 1;

        block.push(fx, fy, fz, y * fz - z * fy + tx * eased, z * fx - x * fz + ty * eased, x * fy - y * fx + tz * eased);
    }
}

/** Blocks so many thousandths of a millimeter `thick`, each `put` where it is told to be. */
export class Timber {
    constructor(thick, told) {
        this.table = new WoodBlock(-1, 0);
        this.table.strayed = 0;
        this.blocks = thick.map((each, at) => new WoodBlock(at, each / FINE));
        this.blocks.forEach((block, at) => block.put(told[at]));
        this.touches = [];
        this.still = 0;
        this.firmest = STANDS;
        this.look();
        // Whatever presses into another here did as much before it was told, so none is eased apart
        for (const { points } of this.touches) for (const point of points) point.slack = 0;
    }

    /** How hard a block is borne by what is under it. */
    carries(block) {
        const under = this.touches.filter(({ one, two, nz }) => (two === block && nz > .7) || (one === block && nz < -.7));

        return under.reduce((sum, { points }) => sum + points.reduce((all, { load }) => all + load, 0), 0);
    }

    get isStill() {
        return this.still >= RESTS;
    }

    /** That it has stood all along, until something touches it. */
    stands() {
        this.still = RESTS;
    }

    /** That it falls, when nothing in it has to stand still to a hair any more, and it all goes as fast as it would. */
    falls() {
        this.firmest = FALLEN;
        this.hand = undefined;
    }

    /** Works out anew where any two touch, but for those that have hardly moved. */
    look() {
        const { blocks, table } = this;
        const last = this.touches;
        const touches = this.touches = [];
        let from = 0;

        for (const one of [table, ...blocks]) {
            for (let at = one.at + 1; at < blocks.length; at++) {
                const two = blocks[at];
                const [x, y, z] = [two.x - one.x, two.y - one.y, two.z - one.z];
                if (one === table ? z > FLOOR : x * x + y * y + z * z > REACH) continue;

                // Both lists are in the order of the two that touch
                while (from < last.length && (last[from].one.at < one.at || (last[from].one === one && last[from].two.at < at))) from++;
                const before = last[from]?.one === one && last[from].two === two ? last[from] : undefined;
                const stays = before && one.strayed < STAYS && two.strayed < STAYS;
                const touch = stays ? before : one === table ? onTable(table, two) : touching(one, two, x, y, z);
                if (!stays) touch?.recall(before);
                if (touch) touches.push(touch);
            }
        }
        for (const block of blocks) if (block.strayed >= STAYS) block.strayed = 0;
    }

    get fastest() {
        return this.blocks.reduce((most, { speed }) => (speed > most ? speed : most), 0);
    }

    tick() {
        const { blocks } = this;
        this.hits = new Map();
        this.rub = 0;
        if (this.hand) this.still = 0;
        if (this.isStill) return;

        for (let done = 0; done < STEPS; ) {
            const needs = this.fastest * TICK / STRIDE;
            const steps = Math.min(STEPS - done, STEPS / (needs > 4 ? 8 : needs > 2 ? 4 : needs > 1 ? 2 : 1));
            for (let step = 0; step < steps; step++) {
                for (const touch of this.touches) touch.press(this);
                this.hand?.hold();
                for (const block of blocks) block.step();
            }
            done += steps;
            for (const block of blocks) block.settle(steps * STEP);
            this.look();
        }
        for (const block of blocks) block.firm = block === this.carried || block.speed > FALLS ? 1 : Math.min(this.firmest, block.firm + FIRMS);
        this.still = this.fastest < STILL && blocks.every(({ firm }) => firm === this.firmest) ? this.still + 1 : 0;
    }
}

/** The corners of a block that touch the table, or may. */
function onTable(table, block) {
    const { x, y, z, axes, half } = block;
    const touch = new Touch(table, block, 0, 0, 1);

    for (let corner = 0; corner < 8; corner++) {
        const a = (corner & 1 ? 1 : -1) * half[0];
        const b = (corner & 2 ? 1 : -1) * half[1];
        const c = (corner & 4 ? 1 : -1) * half[2];
        const up = z + a * axes[2] + b * axes[5] + c * axes[8];

        if (up < NEAR) touch.at(x + a * axes[0] + b * axes[3] + c * axes[6], y + a * axes[1] + b * axes[4] + c * axes[7], up, up);
    }
    return touch.points.length ? touch : undefined;
}

/** Where one block touches another that is so far from it, or may: by a face of either, or by an edge of each only where that is plainly the shorter way out. */
function touching(one, two, x, y, z) {
    const [a, b] = [one.axes, two.axes];
    let best = -1e9;
    let which = -1;
    let side = 1;

    for (let k = 0; k < 6; k++) {
        const [of, other, axes, o] = k < 3 ? [one, two, a, 3 * k] : [two, one, b, 3 * (k - 3)];
        const far = x * axes[o] + y * axes[o + 1] + z * axes[o + 2];
        const apart = Math.abs(far) - (of.half[k % 3] + other.reach(axes[o], axes[o + 1], axes[o + 2]));
        if (apart > NEAR) return undefined;
        // One face is kept to over another that is as good, or a block would flicker between the two
        if (apart > best + .05) [best, which, side] = [apart, k, far < 0 ? -1 : 1];
    }

    let edge;
    let least = best * .9 + .2;
    for (let u = 0; u < 9; u += 3) {
        for (let v = 0; v < 9; v += 3) {
            let nx = a[u + 1] * b[v + 2] - a[u + 2] * b[v + 1];
            let ny = a[u + 2] * b[v] - a[u] * b[v + 2];
            let nz = a[u] * b[v + 1] - a[u + 1] * b[v];
            const long = length(nx, ny, nz);
            if (long < .05) continue;

            const sign = x * nx + y * ny + z * nz < 0 ? -long : long;
            nx /= sign;
            ny /= sign;
            nz /= sign;
            const apart = x * nx + y * ny + z * nz - (one.reach(nx, ny, nz) + two.reach(nx, ny, nz));
            if (apart > NEAR) return undefined;
            if (apart > least) [least, edge] = [apart, [nx, ny, nz, u, v]];
        }
    }

    if (edge) return crossing(one, two, ...edge, least);
    return which < 3 ? facing(one, two, which, side, 1) : facing(two, one, which - 3, -side, -1);
}

/** Where an edge of the one crosses an edge of the other, halfway between the two. */
function crossing(one, two, nx, ny, nz, u, v, gap) {
    // The middle of the edge of a block that is the farthest along a way, of those along one of its axes
    const middle = ({ x, y, z, axes, half }, along, sign) => {
        const at = [x, y, z];
        for (let c = 0; c < 9; c += 3) {
            if (c === along) continue;
            const out = (axes[c] * nx + axes[c + 1] * ny + axes[c + 2] * nz > 0 ? sign : -sign) * half[c / 3];
            for (let d = 0; d < 3; d++) at[d] += out * axes[c + d];
        }
        return at;
    };
    const [from, to] = [middle(one, u, 1), middle(two, v, -1)];
    const [ux, uy, uz] = one.axes.subarray(u, u + 3);
    const [vx, vy, vz] = two.axes.subarray(v, v + 3);
    const [x, y, z] = [to[0] - from[0], to[1] - from[1], to[2] - from[2]];
    const uv = ux * vx + uy * vy + uz * vz;
    const along = x * ux + y * uy + z * uz;
    const beside = x * vx + y * vy + z * vz;
    const s = (along - uv * beside) / (1 - uv * uv);
    const t = (uv * along - beside) / (1 - uv * uv);

    return new Touch(one, two, nx, ny, nz).at((from[0] + s * ux + to[0] + t * vx) / 2, (from[1] + s * uy + to[1] + t * vy) / 2, (from[2] + s * uz + to[2] + t * vz) / 2, gap);
}

/** Where the face of one that looks at the other has a face of that over it: the corners of what the two share. */
function facing(one, two, k, side, order) {
    const [a, b] = [one.axes, two.axes];
    const [nx, ny, nz] = [side * a[3 * k], side * a[3 * k + 1], side * a[3 * k + 2]];

    // The face of the other that looks back the most
    let back = 0;
    let most = 0;
    for (let c = 0; c < 9; c += 3) {
        const part = b[c] * nx + b[c + 1] * ny + b[c + 2] * nz;
        if (Math.abs(part) > Math.abs(most)) [most, back] = [part, c];
    }

    // Its corners from the middle of this one, cut off where this one ends
    const [right, up] = [(back + 3) % 9, (back + 6) % 9];
    const out = (most < 0 ? 1 : -1) * two.half[back / 3];
    let shape = [[1, 1], [-1, 1], [-1, -1], [1, -1]].map(([r, u]) => {
        const [far, high] = [r * two.half[right / 3], u * two.half[up / 3]];

        return [
            two.x - one.x + out * b[back] + far * b[right] + high * b[up],
            two.y - one.y + out * b[back + 1] + far * b[right + 1] + high * b[up + 1],
            two.z - one.z + out * b[back + 2] + far * b[right + 2] + high * b[up + 2],
        ];
    });
    for (const c of [(k + 1) % 3, (k + 2) % 3]) {
        shape = within(shape, a[3 * c], a[3 * c + 1], a[3 * c + 2], one.half[c]);
        shape = within(shape, -a[3 * c], -a[3 * c + 1], -a[3 * c + 2], one.half[c]);
    }

    const touch = order > 0 ? new Touch(one, two, nx, ny, nz) : new Touch(two, one, -nx, -ny, -nz);
    for (const [x, y, z] of shape) {
        const gap = x * nx + y * ny + z * nz - one.half[k];

        if (gap <= NEAR) touch.at(one.x + x - nx * gap / 2, one.y + y - ny * gap / 2, one.z + z - nz * gap / 2, gap);
    }
    return touch.points.length ? touch : undefined;
}

/** What is left of a shape no farther than `most` along a way. */
function within(shape, x, y, z, most) {
    const left = [];
    let from = shape.at(-1);
    let inside = from ? most - (x * from[0] + y * from[1] + z * from[2]) : 0;

    for (const to of shape) {
        const next = most - (x * to[0] + y * to[1] + z * to[2]);
        const by = inside / (inside - next);

        if (inside * next < 0) left.push([from[0] + (to[0] - from[0]) * by, from[1] + (to[1] - from[1]) * by, from[2] + (to[2] - from[2]) * by]);
        if (next >= 0) left.push(to);
        [from, inside] = [to, next];
    }
    return left;
}
