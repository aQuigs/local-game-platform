// Answers each line of AtOnceAlikeTest with what the page would show at once

import { createInterface } from 'node:readline';
import { ahead, atOnce, placesOf } from './atonce.js';
import { keyOf, pieceAt } from './offer.js';

let shown;

const sorted = (list = []) => [...list].sort((a, b) => a - b);
const told = ({ id, pieces, chips = [], gaps, faded, rolls = [], counts = [], spaces, liked }) => ({ pile: keyOf(id), pieces, chips, gaps: sorted(gaps), faded: sorted(faded), rolls, counts, places: placesOf({ pieces, gaps, spaces }), liked: liked ? sorted(liked) : null });
// Only those that changed, which are few of all a board has
const changed = ({ piles }) => piles.map(told).filter((pile, at) => JSON.stringify(pile) !== JSON.stringify(told(shown.view.piles[at])));
const places = (unsure = []) => unsure.map(({ pile, position }) => pieceAt(pile, position)).sort();

function answer({ showing, move, made, seen }) {
    if (showing) {
        shown = showing;
        return null;
    }
    if (move) {
        const once = atOnce(shown.view, move);
        return once ? { piles: changed(once.view), unsure: places(once.unsure) } : null;
    }

    const now = ahead(shown, made, seen);
    return now ? { piles: changed(now.view), unsure: places(now.unsure), moves: now.moves } : null;
}

for await (const line of createInterface({ input: process.stdin })) console.log(JSON.stringify(answer(JSON.parse(line))));
