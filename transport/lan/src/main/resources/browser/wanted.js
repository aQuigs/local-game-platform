import { ANYWHERE, SOUNDINGS } from './soundings.js';

/** All that may be heard at a table with those `piles`, its own first, as the app's `TableView.sounds`. */
export const wanted = (piles) => [...new Set([
    ...piles.flatMap(({ kind = 'CARD' }) => SOUNDINGS[kind]),
    ...ANYWHERE,
])];
