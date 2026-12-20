import { h, style } from './dom.js';
import { follow, SLOP } from './drag.js';
import { lying, on, sizeOf, squaresOf, turned } from './laid.js';
import { live } from './live.js';
import { keyOf } from './offer.js';
import { SHAPES } from './polyominoes.js';

// All as in the app's TilingBoard.kt, which says why, in pixels of the page

const DYES = ['BLUE', 'YELLOW', 'RED', 'GREEN'];

const [PALE, FLOOR, RIM_COLOR, GROOVE] = ['#eceef1', '#eef0f3', '#fdfdfe', '#c4c8d0'];
const [SHADE, GONE, INK] = ['rgba(0, 0, 0, .28)', 'rgba(60, 70, 90, .55)', '#1e1b16'];

const RIM = .022;
const [OVER, BESIDE, LEAST] = [.09, .12, .2];
const [ABOVE_FINGER, BETWEEN, MARGIN, SMALL_MARGIN, RAISED] = [40, 7, 8, 4, 5];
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

const isIn = ([left, top, wide, high], [x, y]) => x >= left && x <= left + wide && y >= top && y <= top + high;
const farFrom = ([left, top, wide, high], [x, y]) => Math.hypot(Math.max(left - x, x - left - wide, 0), Math.max(top - y, y - top - high, 0));
const boxOf = (laid, [x, y], unit) => [x, y, ...sizeOf(laid).map((side) => side * unit)];
const hasTrays = (sets) => sets.some(({ left }) => left.length);
const same = (one, other) => ['set', 'shape', 'lie', 'x', 'y'].every((key) => (one?.[key] ?? 0) === (other?.[key] ?? 0));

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

    const rim = side * RIM;
    const unit = (side - 2 * rim) / size;
    const [left, top] = [board[0] + rim, board[1] + rim];
    const corner = ({ x = 0, y = 0 }) => [left + x * unit, top + y * unit];
    const around = ([x, y], laid) => {
        const [columns, rows] = sizeOf(laid);

        return on(size, { ...laid, x: Math.round((x - left) / unit - columns / 2), y: Math.round((y - top) / unit - rows / 2) });
    };

    return {
        board, trays, unit, corner, around, floor: [left, top, side - 2 * rim, side - 2 * rim],
        over: ([x, y], laid) => around([x, y - ABOVE_FINGER - sizeOf(laid)[1] / 2 * unit], laid),
        moved: (laid, [x, y]) => on(size, { ...laid, x: (laid.x ?? 0) + Math.round(x / unit), y: (laid.y ?? 0) + Math.round(y / unit) }),
        touches: (point, laid) => farFrom(boxOf(laid, corner(laid), unit), point) < unit / 2,
    };
}

/** All around these squares, and none of what is between two of them. */
function edges(squares, [x, y], unit) {
    const path = new Path2D();
    const has = (column, row) => squares.some((square) => square[0] === column && square[1] === row);

    for (const [column, row] of squares) {
        for (const [aside, down, from, to] of [[0, -1, [0, 0], [1, 0]], [0, 1, [0, 1], [1, 1]], [-1, 0, [0, 0], [0, 1]], [1, 0, [1, 0], [1, 1]]]) {
            if (has(column + aside, row + down)) continue;
            path.moveTo(x + (column + from[0]) * unit, y + (row + from[1]) * unit);
            path.lineTo(x + (column + to[0]) * unit, y + (row + to[1]) * unit);
        }
    }

    return path;
}

/** The squares of a piece from its corner, or only their place where it is gone from there. It is outlined if it was the last laid, and white where it is raised. */
function piece(pen, dye, squares, corner, unit, { isGone, isLast, isRaised, alpha = 1 } = {}) {
    const outline = (color, width, dashes = []) => {
        pen.setLineDash(dashes);
        pen.lineCap = 'square';
        pen.strokeStyle = color;
        pen.lineWidth = width;
        pen.stroke(edges(squares, corner, unit));
        pen.setLineDash([]);
    };
    if (isGone) return outline(GONE, 1, [3, 3]);

    const shade = new Path2D();
    const [aside, down] = isRaised ? [RAISED / 2, RAISED] : [unit * .03, unit * .08];
    for (const [column, row] of squares) shade.rect(corner[0] + column * unit + aside, corner[1] + row * unit + down, unit, unit);

    pen.save();
    pen.globalAlpha = alpha;
    pen.fillStyle = SHADE;
    if (isRaised) Object.assign(pen, { shadowColor: 'rgba(0, 0, 0, .5)', shadowBlur: 2 * RAISED * devicePixelRatio });
    pen.fill(shade);
    pen.shadowColor = 'transparent';
    for (const [column, row] of squares) put(pen, 'tiling', [corner[0] + column * unit, corner[1] + row * unit, unit, unit], DYES.length, 1, Math.max(DYES.indexOf(dye), 0));
    pen.restore();

    if (isRaised) outline('#fff', 2);
    else if (isLast) outline(INK, 1.5);
}

function round(pen, [left, top, wide, high], radius, color) {
    pen.beginPath();
    pen.roundRect(left, top, wide, high, radius);
    pen.fillStyle = color;
    pen.fill();
}

/** The board: a floor sunk within its rim, with a raised line on every side of each square, lit from the left and from above. */
function ground(pen, { board, floor: [left, top, side], unit }, size) {
    const radius = (board[2] - side) / 2;

    round(pen, [board[0], board[1] + 3, board[2], board[3]], radius, SHADE);
    round(pen, board, radius, RIM_COLOR);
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
    const { canvas } = pen;
    const [wide, high] = [canvas.clientWidth, canvas.clientHeight];
    const { tiling: { size, sets, laid = [], turn }, held, open } = shown;
    const plan = planOf(shown, wide, high);
    const gold = getComputedStyle(canvas).getPropertyValue('--gold');

    Object.assign(canvas, { width: Math.round(wide * devicePixelRatio), height: Math.round(high * devicePixelRatio) });
    pen.scale(devicePixelRatio, devicePixelRatio);

    plan.trays.forEach(({ box, unit, lie, corner }, index) => {
        const { dye, left, isOut } = sets[index];

        round(pen, [box[0], box[1] + 2, box[2], box[3]], 8, SHADE);
        round(pen, box, 8, PALE);
        if (index === turn) Object.assign(pen, { strokeStyle: gold, lineWidth: 2 }).stroke();
        for (const shape of left) {
            const isOpen = !isOut && (open?.set !== index || open.shapes.includes(shape));

            piece(pen, dye, squaresOf({ shape, lie }), corner(shape), unit, { isGone: held?.set === index && held.shape === shape, alpha: isOpen ? 1 : FAINT });
        }
    });

    ground(pen, plan, size);
    open?.room.forEach((row, y) => [...row].forEach((square, x) => {
        if (square !== '*') return;
        const [left, top] = plan.corner({ x, y });

        round(pen, [left + plan.unit * .3, top + plan.unit * .3, plan.unit * .4, plan.unit * .4], plan.unit * .2, GONE);
    }));

    const flying = landed.now();
    laid.slice(0, Math.floor(flying) + 1).forEach((each, index) => {
        const by = same(each, lastHeld) ? 1 : Math.min(Math.max(flying - index, 0), 1);
        const tray = plan.trays[each.set];
        const { dye } = sets[each.set];

        if (by === 1 || !tray) {
            piece(pen, dye, squaresOf(each), plan.corner(each), plan.unit, { isLast: index === laid.length - 1 });
            return;
        }
        const [from, to] = [[...tray.corner(each.shape), tray.unit], [...plan.corner(each), plan.unit]];
        const [x, y, unit] = from.map((at, way) => at + (to[way] - at) * by);
        piece(pen, dye, squaresOf(each), [x, y], unit, { isRaised: true });
    });

    if (held) piece(pen, sets[held.set].dye, squaresOf(held), plan.corner(held), plan.unit, { isRaised: true });
}

/** The tiling with a tray for each set, the one `seat` lays from next nearest to it, as the app's TilingBoard has it. */
export function tilingBoard({ id, label, pieces: [tiling] }, seat, offer, act) {
    const { held, lay } = offer;
    const { sets, laid = [], turn } = tiling;
    const isOwn = (set) => sets[set].seat === seat;
    const next = turn == null ? undefined : [...sets.keys()].map((_, after) => (turn + after) % sets.length).find((set) => isOwn(set) && !sets[set].isOut);
    if (looked.turn !== turn) looked = {};
    const home = Math.max(sets.findIndex((of) => of.seat === (seat ?? 0)), 0);

    shown = {
        tiling, home, near: looked.set ?? next ?? home, next, held: held?.laid, open: lay?.room?.length ? lay : undefined, isTouched: !act.isExample,
        choose: (piece) => act.choose(piece && { type: 'lay', pile: id, set: piece.set, laid: piece }),
        turnHeld: () => act.choose(offer.holding(turned)),
    };
    lastHeld = shown.held ?? lastHeld;
    landed.glide(laid.length, laid.length > landed.now() && !same(laid.at(-1), lastHeld) ? LAYING : 0);
    redraw();

    return h('div', { class: 'tiling live', role: 'img', 'aria-label': label, 'data-pile': keyOf(id), style: style({ aspect: hasTrays(sets) ? 3 : 1 }) }, h('canvas'));
}

addEventListener('pointerdown', (down) => {
    const canvas = down.target.closest?.('.tiling canvas');
    if (!canvas || !shown.isTouched || down.button) return;

    const { left, top } = canvas.getBoundingClientRect();
    const { tiling: { sets, turn }, near, next, held, choose } = shown;
    const plan = planOf(shown, canvas.clientWidth, canvas.clientHeight);
    const pointAt = ({ clientX, clientY }) => [clientX - left, clientY - top];
    const from = pointAt(down);
    const at = plan.trays.findIndex(({ box }) => isIn(box, from));
    // A mouse hides nothing of what it holds
    const lifted = down.pointerType === 'mouse' ? plan.around : plan.over;

    down.preventDefault();
    if (at >= 0 && at !== near) {
        looked = { turn, set: at };
        choose(held);
        return;
    }

    const shape = at === next ? plan.trays[at]?.at(from, sets[at].left) : undefined;
    const touched = shape && { set: at, shape, lie: plan.trays[at].lie };
    const isNew = Boolean(touched) && (held?.shape !== shape || held.set !== at);
    const moved = isNew ? touched : held;
    if (!moved || (!touched && !isIn(plan.board, from))) return;

    if (isNew) choose(lifted(from, moved));

    let isDragged = false;
    follow(down, (move) => {
        const by = pointAt(move).map((each, way) => each - from[way]);
        // Another finger may have turned it since
        const now = shown.held?.set === moved.set && shown.held.shape === moved.shape ? shown.held : moved;

        isDragged ||= Math.hypot(...by) > SLOP;
        if (isDragged) choose(touched ? lifted(pointAt(move), now) : plan.moved(lying(moved, now.lie), by));
    }, ({ type }) => {
        if (type !== 'pointerup' || isDragged || isNew) return;
        if (!touched && plan.touches(from, moved)) shown.turnHeld();
        else choose(touched ? null : plan.around(from, moved));
    });
});
