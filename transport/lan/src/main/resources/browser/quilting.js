import { h, style } from './dom.js';
import { sizeOf, squaresOf } from './laid.js';
import { boxOf, farFrom, gridOf, hold, holderOf, outlined, pointOn, readied, same, shaded, slab } from './laying.js';
import { eased, live, mix, outline } from './live.js';
import { keyOf } from './offer.js';
import { END, LEATHER, LEATHERS, OFFERED, PATCHES, SIZE, SPOTS, STEP } from './patches.js';

// All as in the app's QuiltingBoard.kt, which says why, in pixels of the page

const [EDGE, GONE, FITS, AMISS] = ['rgba(35, 20, 5, .55)', 'rgba(255, 255, 255, .55)', '#fff', '#ff5a4a'];
const [TAG, PRICE, TIME, SHORT] = ['#f6efc9', '#2f6f98', '#3a1f10', '#b3261e'];

// What the buttons of a seat lie on, as its quilt is colored
const [SLIPS, INK, GAINED, PAID] = [['#b9c79a', '#ecc75c'], '#2a1c0c', '#ffe27a', '#ffb4a8'];

const [GAP, MARGIN, LABEL] = [7, 5, 22];
// How large the slip that a seat's buttons lie on is, where there is room for it
const PURSE = [58, 36];
// How wide the slip with what a patch costs is, at most
const SLIP = 62;
const [FAINT, LATER] = [.38, .85];

// How long patches take to get to where they now lie, and what a seat has gained or paid to be read
const [LAYING, GAINING] = [500, 1600];

// How many squares a sheet of patches, or of what the tags on their backs say, is across
const ACROSS = 19;
// How much of a quilt board its rim is on each side
const RIM = .0125;
// How wide the neutral token's place is before the patches for sale, in squares
const PAWN = 1.3;
// How far beside a patch a touch is still for it
const REACH = 12;

const SETS = new Map(PATCHES.map(({ name }, set) => [name, set]));

const { redraw, picture, put, gliding } = live('.quilting canvas', paint);

const done = (from, to, by) => by;
const sewing = gliding(done, LAYING);
const gaining = gliding(done, GAINING);
const tokens = gliding(mix);

// What the page shows: the quilting, whose quilt is near, whether that seat may touch it, what it holds and may lay, and what a touch does. Then the
// quilting before its last patch was laid, what each seat has gained since, and what was held last
let shown;
let before;
let gains = [];
let lastHeld;

/** A patch as it lies where it can be picked up. */
const lyingBy = (set) => ({ set, shape: PATCHES[set].shape });

const offeredOf = (quilting) => (quilting.hasLeather ? [LEATHER] : (quilting.ring ?? []).slice(0, OFFERED).map((name) => SETS.get(name)));
const laterOf = ({ ring = [], hasLeather }) => ring.slice(hasLeather ? 0 : OFFERED).map((name) => SETS.get(name));

/** The corners of `items`, each so many squares wide and high, one after another in rows that fill `box`, with their squares as large as that allows but for `most`. */
function flowing([left, top, wide, high], items, most, gap) {
    for (let unit = most; unit > 1; unit -= .25) {
        const rows = [[]];
        let along = 0;
        for (const item of items) {
            if (along && along + item[0] * unit > wide) {
                rows.push([]);
                along = 0;
            }
            rows.at(-1).push([along, item]);
            along += item[0] * unit + gap;
        }
        const talls = rows.map((row) => Math.max(0, ...row.map(([, [, tall]]) => tall * unit)));
        const all = talls.reduce((sum, tall) => sum + tall + gap, -gap);
        if (all > high) continue;

        let down = top + (high - all) / 2;
        return { unit, corners: rows.flatMap((row, at) => {
            const [last, [across]] = row.at(-1) ?? [0, [0]];
            const aside = left + (wide - last - across * unit) / 2;
            const corners = row.map(([x, [, tall]]) => [aside + x, down + (talls[at] - tall * unit) / 2]);
            down += talls[at] + gap;
            return corners;
        }) };
    }
    return { unit: 0, corners: items.map(() => [left, top]) };
}

/** Where all of it goes in so much room: the time board, each seat's buttons and the quilt of the other in a strip, then the near quilt, then the patches. An example may have only some of it. */
function planOf({ quilts, ring }, wide, high) {
    const isWide = wide > high;
    const square = [(wide - Math.min(wide, high)) / 2 + MARGIN, (high - Math.min(wide, high)) / 2 + MARGIN, Math.min(wide, high) - 2 * MARGIN];
    if (!quilts.length) return { isWide: false, rest: [0, MARGIN, wide, high - MARGIN] };
    if (quilts.length === 1) return { near: square };
    if (!ring) return { time: square };

    const [across, along] = isWide ? [high, wide] : [wide, high];
    const purse = PURSE[isWide ? 1 : 0];
    // Two boards and the purses between them are as long as the strip is
    const most = Math.min((across - GAP * 2) / 2.36, (across - GAP * 2 - purse) / 2);
    const small = Math.min(along * .255, most);
    const band = Math.max(along * .2, 96);
    const side = Math.min(across, along - small - band - 2 * GAP);
    const top = Math.min(small + (along - small - band - side - 2 * GAP) / 3, most);
    const middle = Math.max(top * .36, purse);
    const edge = (across - 2 * top - middle - 2 * GAP) / 2;
    const start = top + GAP;
    const strip = (from, to, start, end) => (isWide ? [from, start, to - from, end - start] : [start, from, end - start, to - from]);

    return {
        isWide,
        time: strip(0, top, edge, edge + top),
        between: strip(0, top, edge + top + GAP, edge + top + GAP + middle),
        far: strip(0, top, across - edge - top, across - edge),
        near: strip(start, start + side, (across - side) / 2, (across + side) / 2),
        rest: strip(start + side + GAP, along, isWide ? 0 : MARGIN, isWide ? across : across - MARGIN),
    };
}

/** Where the patches that nobody has yet lie in what is left for them, each with its corner and how large a square of it is there: after the neutral token those for sale, with what they cost under them, then the others in turn, as large as they fit. */
function patchesIn(quilting, { isWide, rest: [left, top, wide, high] }) {
    const cut = high * (isWide ? .64 : .62);
    // How large what is written under them is: three abreast have room for it, and by themselves, as How to play shrinks them, they fill it
    const slips = isWide ? 1 : Math.min(quilting.quilts.length ? 1 : Infinity, wide / ((OFFERED + .7) * SLIP));
    const label = LABEL * slips;
    const [offered, later] = [offeredOf(quilting), laterOf(quilting)];
    const sizes = offered.map((set) => sizeOf(lyingBy(set)));
    // A leather patch is by itself, in the middle
    const before = quilting.hasLeather ? 0 : PAWN;
    const each = isWide ? cut / Math.max(offered.length, 1) : cut;
    // Each is given as much as what it costs takes, which is more than a narrow one does
    const widthOf = ([across], unit) => Math.max(across * unit, SLIP * slips);
    const freeOf = (unit) => sizes.reduce((left, size) => left - widthOf(size, unit), wide - before * unit);
    let unit = Math.min((each - label - 4) / 3, 40);
    if (isWide) unit = Math.min(unit, (wide - 6) / (5 + before));
    else while (unit >= 1 && freeOf(unit) < GAP * 2) unit -= .25;
    const free = freeOf(unit);
    const places = new Map();
    let along = left + (isWide ? 0 : free / 8);
    const pawn = [along - unit * .3, top + unit * .3, unit * 2];

    along = quilting.hasLeather ? left + free / 2 : along + before * unit + free / 4;
    offered.forEach((set, at) => {
        const [across, down] = sizes[at];

        places.set(set, isWide ? [left + before * unit + (wide - (before + across) * unit) / 2, top + at * each + (each - label - down * unit) / 2, unit] : [along + (widthOf(sizes[at], unit) - across * unit) / 2, top + (3 - down) * unit / 2, unit]);
        along += widthOf(sizes[at], unit) + free / 4;
    });
    const { unit: tiny, corners } = flowing([left, top + cut + 4, wide, high - cut - 4], later.map((set) => sizeOf(lyingBy(set))), unit * .6, 4);
    later.forEach((set, at) => places.set(set, [...corners[at], tiny]));

    return {
        pawn, places, slips,

        /** Where the middle of what it costs is, and the top of that. */
        slipOf(set) {
            const [[x, y], [across, down]] = [places.get(set), sizeOf(lyingBy(set))];

            return [x + across * unit / 2, isWide ? y + down * unit + 3 : top + 3 * unit + 4];
        },
    };
}

/** A patch from its corner, or only its place if it is gone from there. */
function patch(pen, laid, corner, unit, { isGone, ring, isRaised, alpha = 1 } = {}) {
    if (isGone) return outlined(pen, laid, corner, unit, GONE, 1, [3, 3]);

    const lie = laid.lie ?? 0;
    const isBack = lie >= 4;
    // Both are read at once, or its tag would be wrong for a moment as the first is flipped
    const [sheet, tags] = ['patches', 'patchtags'].map(picture);

    pen.save();
    pen.globalAlpha = alpha;
    shaded(pen, laid, corner, unit, isRaised);
    outlined(pen, laid, corner, unit, EDGE, Math.max(unit * .05, .8));
    if (sheet) {
        const [[wide, high], [across, tall]] = [sizeOf({ ...laid, lie: 0 }), sizeOf(laid)];
        const [square, [column, row]] = [sheet.width / ACROSS, PATCHES[laid.set].at];

        // Or the edges of those beside it on the sheet show
        pen.beginPath();
        pen.rect(...corner, across * unit, tall * unit);
        pen.clip();
        pen.translate(corner[0] + across * unit / 2, corner[1] + tall * unit / 2);
        pen.rotate(lie % 4 * Math.PI / 2);
        const cloth = (from) => pen.drawImage(from, column * square, row * square, wide * square, high * square, -wide * unit / 2, -high * unit / 2, wide * unit, high * unit);

        // The back is the same mirrored, but for what its tag says
        if (isBack) pen.scale(-1, 1);
        cloth(sheet);
        if (isBack && tags) cloth(tags);
    }
    pen.restore();
    if (ring) outlined(pen, laid, corner, unit, ring, 2);
}

const gridIn = (box) => gridOf(box, SIZE, box[2] * RIM);

function quilt(pen, box, seat, laid, ring) {
    const [x, y, side] = box;
    const { corner, unit } = gridIn(box);

    slab(pen, [x, y, side, side]);
    put(pen, 'quilts', [x, y, side, side], 2, 1, seat % 2);
    if (ring) Object.assign(pen, { strokeStyle: ring, lineWidth: 2.5 }).strokeRect(x - 1, y - 1, side + 2, side + 2);
    for (const each of laid) patch(pen, each, corner(each), unit);
}

/** Where a space of the time board is, of its width and height, or a place on the way from one to the next. */
const spotOf = (space) => mix(SPOTS[Math.floor(space)], SPOTS[Math.ceil(space)], space % 1);

function timeBoard(pen, [x, y, side], { quilts, turn }, landing, gold) {
    const cell = side * .119;
    const at = (space) => spotOf(space).map((each, way) => [x, y][way] + each * side);

    slab(pen, [x, y, side, side]);
    put(pen, 'timeboard', [x, y, side, side]);
    for (const space of LEATHERS.filter((each) => quilts.every(({ at: there = 0 }) => there < each))) {
        pen.save();
        pen.translate(...at(space - .5));
        pen.rotate(space % 4 * .08 - .12);
        patch(pen, lyingBy(LEATHER), [-cell * .42, -cell * .42], cell * .84);
        pen.restore();
    }
    if (landing !== undefined) {
        for (const [color, width] of [['#000', 4], [gold, 2.5]]) {
            pen.beginPath();
            pen.arc(...at(landing), cell * .46, 0, 2 * Math.PI);
            Object.assign(pen, { strokeStyle: color, lineWidth: width }).stroke();
        }
    }

    // Whoever's turn it is lies on top
    const spaces = tokens.now();
    [...quilts.keys()].sort((one, other) => (one === turn) - (other === turn)).forEach((seat, order) => {
        const isOver = order > 0 && Math.abs(spaces[seat] - spaces[1 - seat]) < .5;
        const [left, top] = at(spaces[seat]);
        const wide = cell * 1.02;

        put(pen, 'quiltparts', [left - wide / 2, top - wide / 2 - (isOver ? cell * .22 : 0), wide, wide], 5, 1, 1 + seat % 2);
    });
}

const write = (pen, words, x, y, font, color) => {
    Object.assign(pen, { font: `${font} system-ui, sans-serif`, fillStyle: color, textBaseline: 'middle' }).fillText(words, x, y);

    return pen.measureText(words).width;
};

/** What a patch costs, as its tag has it, so that it can be read however small that is, under the middle of it and so many times as large as usual. */
function slip(pen, [middle, y], { price, time }, canPay, size) {
    pen.save();
    pen.translate(middle, y);
    pen.scale(size, size);
    pen.font = '700 13px system-ui, sans-serif';
    const wide = pen.measureText(`${price}${time}`).width + 40;
    let left = 6 - wide / 2;

    slab(pen, [-wide / 2, 0, wide, 18], TAG, 4, 1.5);
    left += write(pen, `${price}`, left, 9.5, '700 13px', canPay ? PRICE : SHORT) + 2;
    put(pen, 'quiltparts', [left, 3, 12, 12], 5, 1, 3);
    left += 17;
    left += write(pen, `${time}`, left, 9.5, '700 13px', TIME) + 2;
    pen.fill(outline([[0, 0], [8, 0], [0, 11], [8, 11]].map(([column, row]) => [left + column, 3.5 + row])));
    pen.restore();
}

/** How many buttons a seat has, and how many are sewn on its quilt, and for a while over it, or under one at the top, what it has gained or paid, so many times as large as usual. */
function purse(pen, corner, { buttons, laid = [] }, seat, size, isAtTop) {
    const sewn = laid.reduce((sum, { set }) => sum + PATCHES[set].buttons, 0);
    const [wide, high] = PURSE;
    const by = gaining.now();

    pen.save();
    pen.translate(...corner);
    pen.scale(size, size);
    slab(pen, [0, 0, wide, high], SLIPS[seat % 2], 5, 2);
    pen.font = '700 17px system-ui, sans-serif';
    const start = (wide - pen.measureText(`${buttons}`).width - 21) / 2;
    put(pen, 'quiltparts', [start, 3, 18, 18], 5, 1, 3);
    write(pen, `${buttons}`, start + 21, 13, '700 17px', INK);
    pen.textAlign = 'center';
    write(pen, `+${sewn}`, wide / 2, 28.5, '600 11.5px', INK);

    if (gains[seat] && by < 1) {
        const away = 2 + 10 * eased(by * 3);
        const y = isAtTop ? high + away : -away;

        pen.globalAlpha = Math.min((1 - by) * 3, 1);
        slab(pen, [wide / 2 - 20, y - 11, 40, 22], INK, 11, 1);
        write(pen, `${gains[seat] > 0 ? '+' : '−'}${Math.abs(gains[seat])}`, wide / 2, y + .5, '700 15px', gains[seat] > 0 ? GAINED : PAID);
    }
    pen.restore();
}

/** Each seat's buttons beside its own quilt, and between them the tile for filling seven by seven, which goes to whoever has it. */
function between(pen, { isWide, between: [x, y, across, down] }, quilts, near) {
    const owner = quilts.findIndex(({ hasTile }) => hasTile);
    const pull = owner < 0 ? 0 : owner === near ? 1 : -1;
    // As large as leaves room for the tile
    const size = Math.min(1, isWide ? Math.min(across * .4 / PURSE[0], down / PURSE[1]) : Math.min(across / PURSE[0], down * .3 / PURSE[1]));
    const [wide, high] = PURSE.map((side) => side * size);
    const [mine, theirs] = isWide ? [x, x + across - wide].map((left) => [left, y + (down - high) / 2]) : [y + down - high, y].map((top) => [x + (across - wide) / 2, top]);
    const room = isWide ? across - 2 * wide : down - 2 * high;
    const side = isWide ? Math.min(down, room - 6) : Math.min(across, (room - 6) / .75);
    const [left, top] = [x + (across - side) / 2 - (isWide ? pull * (room - side) / 2 : 0), y + (down - side) / 2 + (isWide ? 0 : pull * (room - side * .75) / 2)];

    put(pen, 'quiltparts', [left, top, side, side], 5, 1, 4);
    if (owner >= 0) Object.assign(pen, { strokeStyle: SLIPS[owner % 2], lineWidth: 2 }).strokeRect(left + side * .0375, top + side * .158, side * .925, side * .684);
    purse(pen, mine, quilts[near], near, size);
    purse(pen, theirs, quilts[1 - near], 1 - near, size, !isWide);
}

function paint(pen) {
    const { wide, high, gold } = readied(pen);
    const { quilting, near, held, open, isOwn } = shown;
    const { quilts, turn } = quilting;
    const plan = planOf(quilting, wide, high);
    const by = eased(sewing.now());

    const unsewn = plan.rest && patchesIn(quilting, plan);
    const placesBefore = before && plan.rest && by < 1 ? patchesIn(before, plan).places : new Map();
    // The last patch that another has sewn on is still on its way there, from where it lay
    const flying = quilts.flatMap(({ laid = [] }, seat) => (laid.length > (before?.quilts[seat]?.laid ?? []).length && placesBefore.has(laid.at(-1).set) && !same(laid.at(-1), lastHeld) ? [{ seat, piece: laid.at(-1) }] : []))[0];
    const sewn = (seat) => (quilts[seat].laid ?? []).filter((each) => each !== flying?.piece);

    if (plan.time) timeBoard(pen, plan.time, quilting, held && Math.min((quilts[near].at ?? 0) + PATCHES[held.set].time, END), gold);
    if (plan.far) quilt(pen, plan.far, 1 - near, sewn(1 - near), turn === 1 - near && gold);
    if (plan.near) quilt(pen, plan.near, near, sewn(near), turn === near && gold);

    if (unsewn) {
        const [x, y, size] = unsewn.pawn;
        const offered = offeredOf(quilting);
        // Of whoever plans here, even as the other plays
        const purse = quilts[isOwn ? near : turn ?? near]?.buttons ?? Infinity;

        if (!quilting.hasLeather) put(pen, 'quiltparts', [x, y, size, size * 1.1], 5, 1, 0);
        for (const [set, place] of unsewn.places) {
            const isOffered = offered.includes(set);
            const canPay = PATCHES[set].price <= purse;
            const [left, top, unit] = placesBefore.has(set) ? mix(placesBefore.get(set), place, by) : place;

            patch(pen, lyingBy(set), [left, top], unit, { isGone: held?.set === set, alpha: !isOffered ? LATER : canPay ? 1 : FAINT, ring: open.has(set) && gold });
            if (isOffered && set !== LEATHER) slip(pen, unsewn.slipOf(set), PATCHES[set], canPay, unsewn.slips);
        }
    }
    if (plan.between) between(pen, plan, quilts, near);

    if (flying) {
        const { corner, unit } = gridIn(flying.seat === near ? plan.near : plan.far);
        const [left, top, size] = mix(placesBefore.get(flying.piece.set), [...corner(flying.piece), unit], by);

        patch(pen, flying.piece, [left, top], size, { isRaised: true });
    }
    if (held) {
        const { corner, unit } = gridIn(plan.near);
        const covered = new Set((quilts[near].laid ?? []).flatMap((each) => squaresOf(each).map(([column, row]) => `${(each.x ?? 0) + column} ${(each.y ?? 0) + row}`)));
        const isClear = squaresOf(held).every(([column, row]) => !covered.has(`${held.x + column} ${held.y + row}`));

        patch(pen, held, corner(held), unit, { isRaised: true, ring: isClear ? FITS : AMISS });
    }
}

/** Notes what has changed since the quilting was last shown, if it is the same game a step on, for it to be seen. */
function follow(quilting) {
    const last = shown?.quilting;
    const count = ({ quilts }) => quilts.reduce((sum, { laid = [] }) => sum + laid.length, 0);
    const spaces = quilting.quilts.map(({ at = 0 }) => at);
    const isOnward = last && quilting.quilts.length === last.quilts.length && [0, 1].includes(count(quilting) - count(last)) && last.quilts.every(({ at = 0 }, seat) => at <= spaces[seat]);
    const gone = isOnward ? Math.max(0, ...last.quilts.map(({ at = 0 }, seat) => spaces[seat] - at)) : 0;

    tokens.glide(spaces, gone * STEP);
    if (!isOnward) [before, gains] = [undefined, []];
    else if (count(quilting) > count(last) || Boolean(quilting.hasLeather) !== Boolean(last.hasLeather)) {
        before = last;
        sewing.glide([count(quilting), quilting.hasLeather]);
    }
    if (isOnward && last.quilts.some(({ buttons }, seat) => buttons !== quilting.quilts[seat].buttons)) {
        gains = quilting.quilts.map(({ buttons }, seat) => buttons - last.quilts[seat].buttons);
        gaining.glide([count(quilting), ...spaces, ...gains]);
    }
}

/** The quilts of both seats, with that of `seat` near it, as the app's QuiltingBoard has it. */
export function quiltingBoard({ id, label, pieces: [quilting] }, seat, offer, act) {
    const { quilts, ring } = quilting;

    follow(quilting);
    shown = { quilting, near: quilts.length > 1 ? seat ?? 0 : 0, isOwn: !act.isExample && seat !== undefined && quilting.turn != null, open: offer.lay, ...holderOf(id, offer, act) };
    lastHeld = shown.held ?? lastHeld;
    redraw();

    return h('div', { class: 'quilting laid-on live', role: 'img', 'aria-label': label, 'data-pile': keyOf(id), style: style({ aspect: !quilts.length ? .62 : quilts.length > 1 && ring ? 3 : 1 }) }, h('canvas'));
}

addEventListener('pointerdown', (down) => {
    const canvas = down.target.closest?.('.quilting canvas');
    if (!canvas || !shown.isOwn || down.button) return;

    const { quilting, near } = shown;
    const plan = planOf(quilting, canvas.clientWidth, canvas.clientHeight);
    const pointAt = pointOn(canvas);
    const from = pointAt(down);
    // The nearest patch, if it is near enough
    const [[set, far] = []] = [...patchesIn(quilting, plan).places]
        .filter(([each]) => each !== LEATHER || quilting.turn === near)
        .map(([each, [x, y, unit]]) => [each, farFrom(boxOf(lyingBy(each), [x, y], unit), from)])
        .sort(([, one], [, other]) => one - other);

    down.preventDefault();
    hold(down, pointAt, gridIn(plan.near), far < REACH ? lyingBy(set) : undefined, () => shown);
});
