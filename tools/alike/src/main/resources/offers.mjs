// Answers each line of OfferedAlikeTest with what the page would then offer

import { createInterface } from 'node:readline';
import { flipped, turned } from './laid.js';
import { Offer, isPlain, keyOf } from './offer.mjs';

let shown;
let picked = null;
let chosen = null;

const offered = () => new Offer(shown.view, shown.moves, picked, chosen, true);

function told(offer) {
    const { lay, withheld, fill, held, canLay, sources, lifts, says, resign, inPlace, keys, write, typed, written: whole, flick, presses, shoot, tilt, strikes, likes, hold, spots, pull, pressed, bid, scores, score, keeps, staysPicked, points, touchesPiles, pick, ready, played, counted, alone, tried, rolling, onlyTurn, turns, turn, wanted, touches } = offer;
    const piles = shown.view.piles.map(({ id, pieces }) => [keyOf(id), pieces]).filter(([pile]) => sources.has(pile));
    const ofEach = (member) => Object.fromEntries(piles.map(([pile, pieces]) => [pile, pieces.map((_, position) => offer[member](pile, position))]));

    return {
        sources: [...sources].sort(), lifts: [...lifts].sort(), says, resign, inPlace: Object.fromEntries(inPlace), keys: [...keys.values()], write, typed, written: whole, flick, presses, shoot, tilt, strikes, likes, hold, spots, pull, lay: [...lay.values()], withheld, fill, isPlain: typed && isPlain(typed), held, canLay, holding: [turned, flipped].map((changed) => offer.holding(changed)), pressed, bid, scores: [...scores.values()], score, keeps, staysPicked, points: [...points.values()], touchesPiles, rolling, onlyTurn, turns, turn, wanted,
        canPlay: ofEach('canPlay'), showsPiece: ofEach('showsPiece'), canTouch: ofEach('canTouch'), canMove: ofEach('canMove'), isPending: offer.isPending, dims: ofEach('dims'), isPicked: ofEach('isPicked'), swap: ofEach('swap'), turning: ofEach('turning'), playing: ofEach('playing'),
        pick: pick && { from: pick.from, positions: pick.positions, turn: pick.turn },
        ready: Object.fromEntries(ready), played, counted: counted.map(([, made]) => made ?? null), alone, tried, touches: Object.fromEntries(touches), shows: Object.fromEntries([...touches].map(([pile, move]) => [pile, offer.shows(move)])),
        nearest: bid && offer.bidKinds.map((kind) => offer.nearest(bid.bid.count, kind)),
        nextBid: bid && [false, true].map((higher) => offer.nextBid(higher) ?? null),
    };
}

function answer(asked) {
    const { view, fresh, touch, lift, choose, type, retype, between } = asked;

    if (view) {
        shown = asked;
        chosen = null;
        if (fresh) picked = null;
    }
    if (between) shown = { ...shown, moves: [] };
    if (touch) picked = offered().touch(...touch);
    if (lift) picked = offered().lift(lift);
    if (choose) chosen = choose;
    if (type) chosen = offered().type(type);
    if (retype !== undefined) chosen = offered().retype(retype);
    picked = offered().pick;

    return told(offered());
}

// As the app writes it: a roll that keeps no dice does not say so, nor does what has yet to be typed, or what lies as it was drawn or at an edge
const written = (key, value) => (((key === 'kept' || key === 'text') && value.length === 0) || (['lie', 'x', 'y'].includes(key) && value === 0) ? undefined : value ?? null);

for await (const line of createInterface({ input: process.stdin })) console.log(JSON.stringify(answer(JSON.parse(line)), written));
