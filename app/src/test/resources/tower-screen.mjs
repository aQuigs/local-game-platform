// Plays each line of TowerHeardAlikeTest on the page's own screen of a tower, with nothing drawn, and answers with how loud its wood is kept heard to slide
// after each frame: `shown` is what the host has from each frame on, and `finger` where on the screen one is, if its seat is offered to hold the tower,
// whose host then shows at once what it is told

import { createInterface } from 'node:readline';

const FRAME = 16;
const [WIDE, HIGH] = [400, 800];
const listening = {};
let now = 0;
let due = [];

const anything = new Proxy(() => anything, { get: (_, name) => (name === Symbol.toPrimitive ? () => 0 : name === 'canvas' ? canvas : anything) });
const canvas = { clientWidth: WIDE, clientHeight: HIGH, getContext: () => anything, addEventListener() {}, closest: (selector) => selector.includes('block-tower') && canvas, getBoundingClientRect: () => ({ left: 0, top: 0, width: WIDE, height: HIGH }) };

Object.assign(globalThis, {
    innerWidth: WIDE,
    devicePixelRatio: 1,
    Image: class { complete = true; naturalWidth = 1; set src(_) { this.onload(); } },
    document: { querySelector: () => canvas, createElementNS: () => ({ setAttribute() {}, append() {} }) },
    addEventListener: (type, does, { signal } = {}) => (listening[type] ??= []).push({ does, signal }),
    requestAnimationFrame: (does) => due.push(does),
});
performance.now = () => now;

const { blockTowerBoard } = await import('./blocktower.js');

for await (const line of createInterface({ input: process.stdin })) {
    const { shown, finger, frames } = JSON.parse(line);
    const kept = [];
    let loud = 0;
    let place;
    let showing;

    const show = (piece) => blockTowerBoard({ label: '', pieces: [showing = piece] }, finger && { type: 'hold' }, { hear() {}, keep: (cue, volume) => (loud = volume), play: ({ held }) => show({ ...showing, ...held }) });
    const touch = (type) => listening[type].filter(({ signal }) => !signal?.aborted).forEach(({ does }) => does({ type, clientX: place[0], clientY: place[1], pointerId: 1, button: 0, target: canvas, preventDefault() {} }));

    for (let frame = 0; frame < frames; frame++) {
        if (shown[frame]) show(shown[frame]);
        if (finger?.[frame]) {
            const isDown = place;
            place = finger[frame];
            touch(isDown ? 'pointermove' : 'pointerdown');
        }
        now += FRAME;
        due.splice(0).forEach((does) => does(now));
        kept.push(loud);
    }
    if (place) touch('pointerup');
    console.log(JSON.stringify(kept));
}
