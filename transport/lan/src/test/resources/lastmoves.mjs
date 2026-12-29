// Answers each line of LastMoveAlikeTest with how many cards the page would show, whether as part of a replay and after how many cuts, and from when

import { createInterface } from 'node:readline';
import { LastMove } from './lastmove.js';

for await (const question of createInterface({ input: process.stdin })) {
    const { shown, missed, plays, stop } = JSON.parse(question);
    const seen = [];
    const due = [];
    let now = 0;
    let host;

    const lastMove = new LastMove(look, () => now, (then, wait) => due.push({ at: now + Math.max(wait, 0), then }));

    function look() {
        const { view, isReplay = false, replays } = lastMove.over(host);
        const shown = [view.piles[0].pieces.length, isReplay, replays];
        if (String(shown) !== String(seen.at(-1)?.slice(1))) seen.push([now, ...shown]);
    }

    const showing = ({ version, cards, from, offeredSince, replaysAt, said }) => ({
        match: 1, version, replaysFrom: from, replaysAt, offeredSince, moves: [{ type: 'say', word: 'Go' }], view: { piles: [{ id: { name: 'row' }, pieces: Array(cards).fill(null) }], notice: { text: said } },
    });

    for (const one of shown) {
        due.push({ at: one.at, then() {
            host = showing(one);
            look();
        } });
    }
    for (const { at, all } of missed) due.push({ at, then: () => lastMove.fillIn(1, all.map(showing)) });
    for (const at of plays) due.push({ at, then: () => lastMove.play() });
    due.push({ at: stop, then: () => lastMove.stop() });

    while (due.length) {
        const next = due.reduce((first, one) => (one.at < first.at ? one : first));
        due.splice(due.indexOf(next), 1);
        now = next.at;
        next.then();
    }
    console.log(JSON.stringify(seen));
}
