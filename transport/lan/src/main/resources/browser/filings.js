import { h } from './dom.js';
import { coalesced, follow } from './drag.js';
import { LIFT, MOST_HANDS, isFull } from './drawing.js';
import { COUNT, Groomed, HIGH, LONG, WIDE, pointAt } from './grooming.js';
import { rubbed } from './heard.js';
import { clamp, lerp, live, mix } from './live.js';

// All as in the app's FilingsBoard.kt, which says why, in millimeters across the window of the card and down it, or in widths of the card

const [WINDOW, TITLE] = [.955, 254 / 1080];
const AROUND = (1 - WINDOW) / 2;

// How many pixels the canvas is across, how many of those a millimeter is, where the window is on it, and how thick its frame is
const PIXELS = 1080;
const UNIT = PIXELS * WINDOW / WIDE;
const [LEFT, TOP, FRAME] = [PIXELS * AROUND, PIXELS * TITLE, 7];

const [THICK, SHADOW, CAST, SHADES] = [.26, 'rgba(40, 20, 20, .28)', [.18, .26], ['#121110', '#24221f', '#3b3833']];

const [OWN, OTHERS] = ['#c8202e', ['#1f62b5', '#2d8a46', '#e08a1e', '#7b3fa0', '#13808a', '#c2418c', '#6b4a2b']];
const [AROUND_IT, LONG_IT, LEANS, RIBS] = [3.2, 26, -24 * Math.PI / 180, 4];

const [ABOVE, APART, EASES] = [46, 2.4, .35];
const [IN_TIME, IN_TIME_BEHIND] = [5, 12];
const DRAWS = 1.5;
const [SWAYS, SWAY, LAST_FALLS, FALLS, LATER] = [.45, 1.6, .3, .42, 97];
const [DRAGGED, SOMEONE_ELSES, UNHEARD] = [150, .2, 3];

const { redraw, put } = live('.filings canvas', paint);

/** The filings of the card numbered `sheet` as they move on this page, whose player's magnet is that of `hand`. They drop from where they were on the card `before`, if that was just shaken. */
class CardInView {
    #groomed;
    #fall;
    #finger;
    #told;
    #magnets = new Map();
    #speed = 0;
    #at;
    #drawn = 0;
    #goal = 0;
    #pace = 0;

    constructor(sheet, hand, before) {
        this.sheet = sheet;
        this.hand = hand;
        this.#groomed = new Groomed(sheet, hand);
        this.#fall = before && fallen(before.#groomed, this.#groomed);
    }

    /** Shows all of a `drawing` at once. */
    catchUp(drawing) {
        this.#drawn = this.#goal = drawing.length;
        this.#groomed.tell(drawing);
        while (this.#groomed.isMoving) this.#groomed.tick();
    }

    put(at, draw) {
        if (this.#groomed.isFarBehind || this.#fall) return;

        this.#finger = at;
        // First, since the last stroke may have been cut short
        this.#go(at, [LIFT, pointAt(...at)], draw);
    }

    move(to, draw) {
        if (!this.#finger) return;

        this.#finger = to;
        if (Math.hypot(to[0] - this.#told[0], to[1] - this.#told[1]) >= APART) this.#go(to, [pointAt(...to)], draw);
    }

    lift(draw) {
        if (!this.#finger) return;

        const at = this.#finger;
        this.#finger = undefined;
        this.#go(at, [...(`${at}` === `${this.#told}` ? [] : [pointAt(...at)]), LIFT], draw);
    }

    #go(to, entries, draw) {
        this.#told = to;
        for (const entry of entries) this.#groomed.draw(entry);
        draw(entries);
    }

    /** Nothing more is drawn on it. */
    end() {
        this.#finger = undefined;
        this.#groomed.forget();
    }

    /** Goes on to `now`, with as much of the `drawing` as the host has told, or for an example at the pace that it was drawn, and `keep`s what is heard of it going. Says whether there is more to come. */
    tick(now, drawing, isExample, keep) {
        const passed = this.#at === undefined ? 0 : (now - this.#at) / 1000;
        this.#at = now;

        if (isExample) {
            if (drawing.length > this.#goal) this.#pace = (drawing.length - this.#drawn) / DRAWS;
            this.#goal = drawing.length;
            this.#drawn = Math.min(this.#drawn + Math.ceil(this.#pace * passed), this.#goal);
        } else {
            this.#drawn = this.#goal = drawing.length;
        }
        this.#groomed.tell(this.#drawn === drawing.length ? drawing : drawing.slice(0, this.#drawn));

        const since = performance.now();
        const inTime = this.#groomed.isFarBehind ? IN_TIME_BEHIND : IN_TIME;
        this.#groomed.tick(() => performance.now() - since < inTime);

        this.#speed += (this.#follow(passed) - this.#speed) * EASES;
        if (this.#speed < UNHEARD) this.#speed = 0;
        keep(this.#speed / DRAGGED);

        if (this.#fall && (this.#fall.since += passed) >= LAST_FALLS + FALLS) this.#fall = undefined;
        const goesOn = this.#groomed.isMoving || this.#drawn < this.#goal || this.#speed > 0 || Boolean(this.#fall);
        if (!goesOn) this.#at = undefined;
        return goesOn;
    }

    /** Moves each magnet that is down, and says how fast the loudest went for as long as has `passed`. */
    #follow(passed) {
        let fastest = 0;

        for (let one = 0; one < MOST_HANDS; one++) {
            const isOwn = one === this.hand;
            const magnet = this.#groomed.magnet(one);
            const goes = isOwn ? this.#finger : magnet?.isDown && [magnet.x, magnet.y];

            if (!goes) {
                this.#magnets.delete(one);
                continue;
            }
            const was = this.#magnets.get(one);
            const seen = !was || isOwn ? goes : mix(was, goes, EASES);
            this.#magnets.set(one, seen);
            if (was && passed > 0) fastest = Math.max(fastest, Math.hypot(seen[0] - was[0], seen[1] - was[1]) / passed * (isOwn ? 1 : SOMEONE_ELSES));
        }

        return fastest;
    }

    /** How far aside the card is, as it is shaken. */
    get aside() {
        const { since } = this.#fall ?? {};

        return since === undefined ? 0 : SWAY * Math.sin(since * 40) * Math.max(0, 1 - since / SWAYS);
    }

    /** Draws them with a pen whose units are millimeters. */
    drawFilings(pen) {
        const [groomed, fall] = [this.#groomed, this.#fall];
        const { shown } = groomed;
        const shifts = [...this.#magnets].map(([hand, at]) => [groomed.magnet(hand), at]).filter(([magnet]) => magnet?.isDown).map(([magnet, [x, y]]) => [magnet, x - magnet.x, y - magnet.y]);

        for (let i = 0; i < COUNT; i++) {
            let [x, y] = [groomed.x(i), groomed.y(i)];

            for (const [magnet, shiftX, shiftY] of shifts) {
                const goes = shown.goesWith(magnet, i);
                x += shiftX * goes;
                y += shiftY * goes;
            }
            if (fall) {
                const done = clamp((fall.since - i % LATER / LATER * LAST_FALLS) / FALLS, 0, 1) ** 2;
                x = lerp(fall.x[i], x, done);
                y = lerp(fall.y[i], y, done);
            }
            acrossOf[i] = x;
            downOf[i] = y;
        }

        pen.lineWidth = THICK;
        hairs(pen, shown, SHADOW, 0, 1, CAST);
        SHADES.forEach((shade, at) => hairs(pen, shown, shade, at, SHADES.length));
    }

    /** Whose magnets are down and where, with the one here last, over the others. */
    get wands() {
        return [...this.#magnets].sort(([one], [other]) => (one === this.hand) - (other === this.hand));
    }
}

const [acrossOf, downOf] = [new Float32Array(COUNT), new Float32Array(COUNT)];

function hairs(pen, { c, s }, color, from, by, [aside, under] = [0, 0]) {
    pen.strokeStyle = color;
    pen.beginPath();
    for (let i = from; i < COUNT; i += by) {
        const [x, y, alongX, alongY] = [acrossOf[i] + aside, downOf[i] + under, c[i] * LONG / 2, s[i] * LONG / 2];

        pen.moveTo(x - alongX, y - alongY);
        pen.lineTo(x + alongX, y + alongY);
    }
    pen.stroke();
}

/** How the filings drop from where they were on one card to where they are on the next: each to about as far across as it was. */
function fallen(from, to) {
    const inOrder = (card) => Array.from({ length: COUNT }, (_, i) => i).sort((a, b) => card.x(a) - card.x(b));
    const [were, are] = [from, to].map(inOrder);
    const fall = { since: 0, x: new Float32Array(COUNT), y: new Float32Array(COUNT) };

    are.forEach((i, rank) => {
        fall.x[i] = from.x(were[rank]);
        fall.y[i] = from.y(were[rank]);
    });
    return fall;
}

// The card in view, what is drawn on it as the host has it, who is at the table, whether it is this page's to draw on, and how to do that and have it heard
let card;
let drawing = [];
let names = [];
let isOwn = false;
let act;

const colorOf = (hand) => (hand === (card.hand ?? 0) ? OWN : OTHERS[hand % OTHERS.length]);

const onCard = ([x, y]) => [LEFT + x * UNIT, TOP + y * UNIT];

function paint(pen) {
    if (card.tick(performance.now(), drawing, act.isExample, (part) => act.keep('FILINGS_DRAGGED', Math.sqrt(Math.min(part, 1)), rubbed(Math.min(part, 1))))) redraw();

    const { width, height } = pen.canvas;
    pen.setTransform(1, 0, 0, 1, 0, 0);
    pen.fillStyle = '#e2d51d';
    pen.fillRect(0, 0, width, height);
    pen.translate(card.aside * UNIT, 0);
    put(pen, 'willytitle', [0, 0, PIXELS, TOP]);
    pen.fillStyle = '#23221f';
    pen.fillRect(LEFT - FRAME, TOP - FRAME, WIDE * UNIT + 2 * FRAME, HIGH * UNIT + 2 * FRAME);
    put(pen, 'willyface', [LEFT, TOP, WIDE * UNIT, HIGH * UNIT]);

    pen.save();
    pen.translate(LEFT, TOP);
    pen.scale(UNIT, UNIT);
    card.drawFilings(pen);
    pen.restore();

    pen.setTransform(1, 0, 0, 1, 0, 0);
    for (const [hand, at] of card.wands) wand(pen, onCard(at), colorOf(hand));
    for (const [hand, at] of card.wands) if (hand !== card.hand && names[hand]) nameTag(pen, names[hand], onCard(at), colorOf(hand));
}

/** A ribbed magnet of the toy, with its near end `at` that place. */
function wand(pen, at, color) {
    pen.save();
    pen.translate(...at);
    pen.rotate(LEANS);
    pen.scale(UNIT, UNIT);
    pen.beginPath();
    pen.ellipse(0, LONG_IT, AROUND_IT, AROUND_IT * .45, 0, Math.PI, 0, true);
    pen.ellipse(0, 0, AROUND_IT, AROUND_IT * .45, 0, 0, Math.PI, true);
    pen.closePath();
    pen.fillStyle = color;
    pen.fill();
    pen.clip();
    for (let rib = -RIBS; rib <= RIBS; rib++) {
        pen.fillStyle = rib % 2 ? 'rgba(255, 255, 255, .13)' : 'rgba(0, 0, 0, .16)';
        pen.fillRect(AROUND_IT * (Math.sin(rib / (RIBS + .5) * Math.PI / 2) - .06), -AROUND_IT, AROUND_IT * .13, LONG_IT + 2 * AROUND_IT);
    }
    const shade = pen.createLinearGradient(-AROUND_IT, 0, AROUND_IT, 0);
    for (const [at, dark] of [[0, 'rgba(0, 0, 0, .4)'], [.35, 'rgba(255, 255, 255, .3)'], [1, 'rgba(0, 0, 0, .45)']]) shade.addColorStop(at, dark);
    pen.fillStyle = shade;
    pen.fillRect(-AROUND_IT, -AROUND_IT, 2 * AROUND_IT, LONG_IT + 2 * AROUND_IT);
    pen.restore();
}

/** The name of whoever has the magnet `at` that place, beside it. */
function nameTag(pen, name, [x, y], color) {
    // In pixels of the window, for it to be read on a small screen too
    const to = PIXELS / pen.canvas.clientWidth;
    const [high, most] = [22 * to, PIXELS / 3];
    pen.font = `700 ${13 * to}px ${getComputedStyle(pen.canvas).fontFamily}`;
    const wide = Math.min(pen.measureText(name).width, most) + 14 * to;
    const [left, top] = [Math.min(x + AROUND_IT * UNIT + 5 * to, PIXELS - wide), clamp(y + 14 * to, 0, pen.canvas.height - high)];

    pen.fillStyle = color;
    pen.beginPath();
    pen.roundRect(left, top, wide, high, high / 2);
    pen.fill();
    pen.fillStyle = '#fff';
    pen.textBaseline = 'middle';
    pen.fillText(name, left + 7 * to, top + high / 2, most);
}

/** Wooly Willy's card, with the hair that everyone's magnets move. */
export function filingsBoard({ label, pieces: [{ number }] }, { place, showing: { view } }, does) {
    const hand = does.isExample ? undefined : place.seat;

    [act, names] = [does, place.players];
    drawing = does.drawings()[number] ?? [];
    isOwn = hand !== undefined && view.draws === number;
    if (card?.sheet !== number || card.hand !== hand) {
        card = new CardInView(number, hand, card?.hand === hand ? card : undefined);
        if (does.isExample) card.catchUp(drawing);
    }
    if (hand !== undefined && !isOwn) card.end();
    redraw();

    return h('div', { class: 'filings live', role: 'img', 'aria-label': label }, h('canvas', { width: PIXELS, height: Math.round(TOP + HIGH * UNIT + LEFT) }));
}

/** Shows what is now drawn on it, without drawing the rest of the table again. */
export function showCombed(drawings) {
    if (!card) return;

    drawing = drawings[card.sheet] ?? [];
    redraw();
}

addEventListener('pointerdown', (down) => {
    const canvas = down.target.closest?.('.filings canvas');
    if (!canvas || !isOwn || isFull(drawing) || down.button || !down.isPrimary) return;

    down.preventDefault();
    const { left, top, width } = canvas.getBoundingClientRect();
    const to = PIXELS / width;
    const above = down.pointerType === 'touch' ? ABOVE : 0;
    const held = ({ clientX, clientY }) => [clamp(((clientX - left) * to - LEFT) / UNIT, 0, WIDE), clamp(((clientY - top - above) * to - TOP) / UNIT, 0, HIGH)];
    const combed = card;
    const draw = (entries) => act.draw(combed.sheet, entries);
    // Its card may have been shaken since
    const isStill = () => card === combed && isOwn;

    combed.put(held(down), draw);
    redraw();
    follow(down, (move) => {
        if (!isStill()) return;
        for (const each of coalesced(move)) combed.move(held(each), draw);
        redraw();
    }, () => {
        if (!isStill()) return;
        combed.lift(draw);
        redraw();
    });
});
