import { goesOnWithout, isCalled, waitedOn } from './heard.js';
import { settings } from './settings.js';
import { sound } from './sound.js';

export const YOUR_TURN = sound('your_turn', undefined, { isCall: true });

// What was shown last, and what last while the game waited on someone, which says whose turn it was
let before = null;
let turn = null;
// Who has nudged this page's player to their turn, null for nobody and undefined until the host has said
let nudger;
// What the game has waited on this seat for, if it does, and what reminds its player each time that has lasted a while longer
let waited;
let reminding;

/** Starts the wait for a reminder again, as whenever its player does something, who is then at play. As the app's `remind`. */
function remind() {
    clearInterval(reminding);
    if (waited && settings.turnSound && settings.reminder) reminding = setInterval(YOUR_TURN, settings.reminder * 1000);
}

for (const event of ['set', 'pointerdown', 'keydown']) addEventListener(event, remind);

/** Calls this page's player to their turn where it is news that they were nudged `by` that seat, and says whether it is, as the app's `nudgedBy`. Most browsers let no page buzz, so that is only heard. */
export function nudged(by) {
    const isNews = by != null && nudger === null;
    if (by !== undefined) nudger = by;
    if (isNews && settings.turnSound) YOUR_TURN();
    return isNews;
}

/** Tells the player of `seat` that it is their turn as the host shows them `now`, and reminds them of it, but not while the line `isReturning`. */
export function callTo(seat, now, isReturning) {
    if (before?.match !== now?.match) before = turn = null;
    if (now && settings.turnSound && isCalled(before, now, seat, turn)) YOUR_TURN();
    if (now && !goesOnWithout(now, seat)) turn = now;
    before = now;

    const waits = now && !isReturning && waitedOn(now, seat);
    if (waits === waited) return;

    waited = waits;
    remind();
}
