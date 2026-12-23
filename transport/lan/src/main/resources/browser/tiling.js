import { h, style } from './dom.js';
import { sizeOf, squaresOf } from './laid.js';
import { boxOf, farFrom, gridOf, hold, holderOf, isIn, outlined, pointOn, readied, same, shaded, slab } from './laying.js';
import { live } from './live.js';
import { keyOf } from './offer.js';
import { SHAPES } from './polyominoes.js';

// All as in the app's TilingBoard.kt, which says why, in pixels of the page

const DYES = ['BLUE', 'YELLOW', 'RED', 'GREEN'];

const [PALE, FLOOR, RIM_COLOR, GROOVE] = ['#eceef1', '#eef0f3', '#fdfdfe', '#c4c8d0'];
const [GONE, INK] = ['rgba(60, 70, 90, .55)', '#1e1b16'];

const RIM = .022;
const [OVER, BESIDE, LEAST] = [.09, .12, .2];
const [BETWEEN, MARGIN, SMALL_MARGIN] = [7, 8, 4];
const LAYING = 500;
const FAINT = .3;

const PACKINGS = [false, true].flatMap((isTurned) => [{ size: [28, 7.8], name: 'wide' }, { size: [19.5, 11.4], name: 'tall' }].map(({ size, name }) => ({
    size: isTurned ? [...size].reverse() : size,
    lie: isTurned ? 1 : 0,
    corner(shape) {
        const [x, y] = SHAPES[shape][name];

        return isTurned ? [size[1] - y - sizeOf({ shape })[1], x] : [x, y];
    },
})));

const { redraw, put, gliding } = live('.tiling canvas', paint);

// How many of the pieces laid are at their places, with the next on its way there from its tray
const landed = gliding((from, to, by) => from + (to - from) * by, LAYING);

// What the page shows: the tiling, the first set of the seat nearest, the one whose tray is near, the one its seat lays from next, what it holds and may lay,
// whether it may touch anything, and what a touch does. Then what was held last, and the tray looked at on somebody's turn
let shown;
let lastHeld;
let looked = {};

const hasTrays = (sets) => sets.some(({ left }) => left.length);

/** A tray that fills `box` but for a margin, with its shapes as large as they fit. */
function trayIn(box, margin) {
    const [left, top, wide, high] = box;
    const unitOf = ({ size }) => Math.min((wide - 2 * margin) / size[0], (high - 2 * margin) / size[1]);
    const packing = PACKINGS.reduce((best, each) => (unitOf(each) > unitOf(best) ? each : best));
    const { lie, size } = packing;
    const unit = Math.max(unitOf(packing), 0);
    const corner = (shape) => packing.corner(shape).map((at, way) => [left + wide / 2, top + high / 2][way] + (at - size[way] / 2) * unit);

    return {
        box, unit, lie, corner,

        /** The one of these `shapes` under a pointer, or nearest to it. */
        at(point, shapes) {
            const [nearest] = shapes.map((shape) => [shape, farFrom(boxOf({ shape, lie }, corner(shape), unit), point)]).filter(([, far]) => far < unit * 1.5).sort(([, one], [, other]) => one - other);

            return nearest?.[0];
        },
    };
}

/** Where all of a tiling goes in so much room, with the trays of others in turn from the one at `home`, which is in place of any that is looked at. */
function planOf({ tiling: { size, sets }, near, home }, wide, high) {
    const far = [...sets.keys()].slice(1).map((after) => (home + after) % sets.length).map((set) => (set === near ? home : set));
    const isWide = wide > high;
    const [across, along] = isWide ? [high, wide] : [wide, high];
    const each = (across - BETWEEN * (far.length - 1)) / Math.max(far.length, 1);
    const small = far.length ? Math.min((each - 2 * SMALL_MARGIN) * (isWide ? 19.5 / 11.4 : 7.8 / 28), along * (isWide ? BESIDE : OVER)) + 2 * SMALL_MARGIN + BETWEEN : 0;
    const least = isWide ? along * LEAST : (across - 2 * MARGIN) * 7.8 / 28 + 2 * MARGIN;
    const has = hasTrays(sets);
    const start = has ? small : 0;
    const side = has ? Math.min(across, along - small - least - BETWEEN) : across;
    const strip = (from, to, start = 0, end = across) => (isWide ? [from, start, to - from, end - start] : [start, from, end - start, to - from]);

    const board = strip(start, start + side, (across - side) / 2, (across + side) / 2);
    const trays = has ? [...sets.keys()].map((set) => {
        const at = far.indexOf(set) * (each + BETWEEN);

        return set === near ? trayIn(strip(start + side + BETWEEN, along), MARGIN) : trayIn(strip(0, small - BETWEEN, at, at + each), SMALL_MARGIN);
    }) : [];

    return { trays, ...gridOf(board, size, side * RIM) };
}

/** A piece from its corner, or only its place where it is gone from there. It is outlined if it was the last laid, and white where it is raised. */
function piece(pen, dye, laid, corner, unit, { isGone, isLast, isRaised, alpha = 1 } = {}) {
    if (isGone) return outlined(pen, laid, corner, unit, GONE, 1, [3, 3]);

    pen.save();
    pen.globalAlpha = alpha;
    shaded(pen, laid, corner, unit, isRaised);
    for (const [column, row] of squaresOf(laid)) put(pen, 'tiling', [corner[0] + column * unit, corner[1] + row * unit, unit, unit], DYES.length, 1, Math.max(DYES.indexOf(dye), 0));
    pen.restore();

    if (isRaised) outlined(pen, laid, corner, unit, '#fff', 2);
    else if (isLast) outlined(pen, laid, corner, unit, INK, 1.5);
}

/** The board: a floor sunk within its rim, with a raised line on every side of each square, lit from the left and from above. */
function ground(pen, { board, floor: [left, top, side], unit }, size) {
    slab(pen, board, RIM_COLOR, (board[2] - side) / 2);
    pen.fillStyle = FLOOR;
    pen.fillRect(left, top, side, side);
    pen.lineWidth = 1;
    for (const [color, aside] of [[GROOVE, .9], ['#fff', 0]]) {
        pen.strokeStyle = color;
        pen.beginPath();
        for (let at = 0; at <= size; at++) {
            const along = at * unit + aside;

            pen.moveTo(left + along, top);
            pen.lineTo(left + along, top + side);
            pen.moveTo(left, top + along);
            pen.lineTo(left + side, top + along);
        }
        pen.stroke();
    }
}

function paint(pen) {
    const { wide, high, gold } = readied(pen);
    const { tiling: { size, sets, laid = [], turn }, held, open } = shown;
    const plan = planOf(shown, wide, high);

    plan.trays.forEach(({ box, unit, lie, corner }, index) => {
        const { dye, left, isOut } = sets[index];

        slab(pen, box, PALE, 8, 2);
        if (index === turn) Object.assign(pen, { strokeStyle: gold, lineWidth: 2 }).stroke();
        for (const shape of left) {
            const isOpen = !isOut && (open?.set !== index || open.shapes.includes(shape));

            piece(pen, dye, { shape, lie }, corner(shape), unit, { isGone: held?.set === index && held.shape === shape, alpha: isOpen ? 1 : FAINT });
        }
    });

    ground(pen, plan, size);
    open?.room.forEach((row, y) => [...row].forEach((square, x) => {
        if (square !== '*') return;
        const [left, top] = plan.corner({ x, y });

        pen.beginPath();
        pen.arc(left + plan.unit / 2, top + plan.unit / 2, plan.unit / 5, 0, 2 * Math.PI);
        Object.assign(pen, { fillStyle: GONE }).fill();
    }));

    const flying = landed.now();
    laid.slice(0, Math.floor(flying) + 1).forEach((each, index) => {
        const by = same(each, lastHeld) ? 1 : Math.min(Math.max(flying - index, 0), 1);
        const tray = plan.trays[each.set];
        const { dye } = sets[each.set];

        if (by === 1 || !tray) {
            piece(pen, dye, each, plan.corner(each), plan.unit, { isLast: index === laid.length - 1 });
            return;
        }
        const [from, to] = [[...tray.corner(each.shape), tray.unit], [...plan.corner(each), plan.unit]];
        const [x, y, unit] = from.map((at, way) => at + (to[way] - at) * by);
        piece(pen, dye, each, [x, y], unit, { isRaised: true });
    });

    if (held) piece(pen, sets[held.set].dye, held, plan.corner(held), plan.unit, { isRaised: true });
}

/** The tiling with a tray for each set, the one `seat` lays from next nearest to it, as the app's TilingBoard has it. */
export function tilingBoard({ id, label, pieces: [tiling] }, seat, offer, act) {
    const { sets, laid = [], turn } = tiling;
    const isOwn = (set) => sets[set].seat === seat;
    const next = turn == null ? undefined : [...sets.keys()].map((_, after) => (turn + after) % sets.length).find((set) => isOwn(set) && !sets[set].isOut);
    if (looked.turn !== turn) looked = {};
    const home = Math.max(sets.findIndex((of) => of.seat === (seat ?? 0)), 0);

    shown = {
        tiling, home, near: looked.set ?? next ?? home, next, open: [...offer.lay.values()].find(({ room }) => room?.length), isTouched: !act.isExample,
        ...holderOf(id, offer, act),
    };
    lastHeld = shown.held ?? lastHeld;
    landed.glide(laid.length, laid.length > landed.now() && !same(laid.at(-1), lastHeld) ? LAYING : 0);
    redraw();

    return h('div', { class: 'tiling laid-on live', role: 'img', 'aria-label': label, 'data-pile': keyOf(id), style: style({ aspect: hasTrays(sets) ? 3 : 1 }) }, h('canvas'));
}

addEventListener('pointerdown', (down) => {
    const canvas = down.target.closest?.('.tiling canvas');
    if (!canvas || !shown.isTouched || down.button) return;

    const { tiling: { sets, turn }, near, next, held, choose } = shown;
    const plan = planOf(shown, canvas.clientWidth, canvas.clientHeight);
    const pointAt = pointOn(canvas);
    const from = pointAt(down);
    const at = plan.trays.findIndex(({ box }) => isIn(box, from));

    down.preventDefault();
    if (at >= 0 && at !== near) {
        looked = { turn, set: at };
        choose(held);
        return;
    }

    const shape = at === next ? plan.trays[at]?.at(from, sets[at].left) : undefined;
    hold(down, pointAt, plan, shape && { set: at, shape, lie: plan.trays[at].lie }, () => shown);
});
