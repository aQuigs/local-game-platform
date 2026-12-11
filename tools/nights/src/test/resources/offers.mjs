// Answers each line of OfferedAlikeTest with what the page would then offer

import { createInterface } from 'node:readline';
import { Offer, keyOf } from './offer.mjs';

let shown;
let picked = null;
let chosen = null;

const offered = () => new Offer(shown.view, shown.moves, picked, chosen);

function told(offer) {
    const { sources, lifts, says, pressed, bid, scores, score, keeps, points, touchesPiles, pick, ready, rolling, onlyTurn, turns, touches } = offer;
    const piles = shown.view.piles.map(({ id, pieces }) => [keyOf(id), pieces]).filter(([pile]) => sources.has(pile));
    const ofEach = (member) => Object.fromEntries(piles.map(([pile, pieces]) => [pile, pieces.map((_, position) => offer[member](pile, position))]));

    return {
        sources: [...sources].sort(), lifts: [...lifts].sort(), says, pressed, bid, scores: [...scores.values()], score, keeps, points: [...points.values()], touchesPiles, rolling, onlyTurn, turns,
        canPlay: ofEach('canPlay'), canTouch: ofEach('canTouch'), isPicked: ofEach('isPicked'), swap: ofEach('swap'),
        pick: pick && { from: pick.from, positions: [...pick.positions].sort((a, b) => a - b) },
        ready: Object.fromEntries(ready), touches: Object.fromEntries(touches),
        nearest: bid && [1, 2, 3, 4, 5, 6].flatMap((face) => [-1, 0, 1].map((by) => offer.nearest(bid.bid.count + by, face))),
    };
}

function answer(asked) {
    const { view, fresh, touch, lift, choose } = asked;

    if (view) {
        shown = asked;
        chosen = null;
        if (fresh) picked = null;
    }
    if (touch) picked = offered().touch(...touch);
    if (lift) picked = offered().lift(lift);
    if (choose) chosen = choose;
    picked = offered().pick;

    return told(offered());
}

// As the app writes it: a roll that keeps no dice does not say so
const written = (key, value) => (key === 'kept' && !value.length ? undefined : value ?? null);

for await (const line of createInterface({ input: process.stdin })) console.log(JSON.stringify(answer(JSON.parse(line)), written));
