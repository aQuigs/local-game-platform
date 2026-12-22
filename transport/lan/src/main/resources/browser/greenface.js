import { colored, spaced } from './live.js';
import { BLANK, GROWS_EVERY, ROWS, WORTHS, column, counted, lasts, letter, under } from './money.js';

// The screen of a Green Machine, as the app's GreenFace.kt has it: a change to one is a change to both. Lengths are in pixels of a film of it, squared up, with its meters
// closer under its reels, and times in milliseconds

export const [GREEN_WIDE, GREEN_HIGH] = [1840, 944];

// The middle of the first cell, how far it is to the next across and down, and how wide one is
const [LEFT, TOP, ACROSS, DOWN, CELL] = [291, 224, 315, 212, 294];

// What each picture of greenbills.webp is of, along its rows, and how large they are
const [BILLS, BILLS_ACROSS, BILL_WIDE, BILL_HIGH] = ['125TWFHDM', 3, 240, 120];

// How many cells of a reel go by in a second: half of one each time the machine draws its screen
const SPEED = 30;

// How long a bill takes to grow and go back, and by how much it does
const [GROWS_FOR, GROWS] = [750, .32];

// The line of the meters, where each of them is along it, and the end of what the machine says over that
const [METERS, AT, SAYS_END, SAYS_AT] = [906, [325, 900, 1150, 1500], 1618, 800];

/** The bill that grows by then, if any, the largest first, with its reel and row, and how far it has, from 0 to 1. */
function growing(reels, millis) {
    const { spins, played, rests } = reels;
    const since = millis - rests;
    if (since < 0 || millis >= lasts(reels) || since % GROWS_EVERY > GROWS_FOR) return [];

    const all = spins.at(-1).at.slice(0, played).flatMap((at, reel) => column(reels, reel, at).map((bill, row) => ({ reel, row, bill }))).filter(({ bill }) => bill !== BLANK).sort((one, other) => WORTHS[other.bill] - WORTHS[one.bill]);
    return [all[Math.floor(since / GROWS_EVERY) % all.length], Math.sin(Math.PI * (since % GROWS_EVERY) / GROWS_FOR)];
}

function drawBill(pen, put, bill, x, y, size = 1) {
    const at = BILLS.indexOf(bill);
    pen.save();
    pen.globalCompositeOperation = 'multiply';
    put(pen, 'greenbills', [x - BILL_WIDE * size / 2, y - BILL_HIGH * size / 2, BILL_WIDE * size, BILL_HIGH * size], BILLS_ACROSS, 3, at % BILLS_ACROSS, Math.floor(at / BILLS_ACROSS));
    pen.restore();
}

function drawReel(pen, put, reels, reel, millis, grows) {
    const [, spin] = under(reels, millis);
    const stop = Math.max(spin.stops[reel], 0);
    const goes = Math.round(stop * SPEED / 1000);
    // Half a cell at a time, as the machine itself draws it
    const ahead = Math.min(Math.ceil(Math.max(stop - millis, 0) * SPEED / 500) / 2, goes);
    const x = LEFT + ACROSS * reel;
    const room = [x - CELL / 2 - 1, TOP - DOWN / 2, CELL + 2, DOWN * ROWS];
    pen.save();
    pen.beginPath();
    pen.rect(...room);
    pen.clip();
    // What a phone shows while they spin is two of its places at once, as in the films
    for (const [by, alpha] of ahead > 0 && ahead < goes ? [[0, 1], [.5, .36]] : [[0, 1]]) {
        const place = ahead + by;
        pen.globalAlpha = alpha;
        for (let row = -1; row <= ROWS; row++) {
            const at = Math.floor(place) + row;
            const y = TOP + DOWN * (at - place);
            const bill = letter(reels, reel, at < goes ? spin.at[reel] + at : reels.from[reel] + at - goes);
            put(pen, 'greencell', [x - CELL / 2, y - DOWN / 2, CELL, DOWN + .5]);
            if (bill !== BLANK && !(grows?.reel === reel && grows.row === at)) drawBill(pen, put, bill, x, y);
        }
    }
    pen.globalAlpha = 1;
    // What a reel that is not played is dimmed by
    if (reel >= reels.played) {
        pen.globalCompositeOperation = 'multiply';
        pen.fillStyle = '#7f9a80';
        pen.fillRect(...room);
    }
    pen.restore();
}

export function drawGreen(pen, put, reels, millis) {
    const { from, spins, played, bet, credits, done } = reels;
    const [grows, beat] = growing(reels, millis);
    put(pen, 'greenscreen', [0, 0, GREEN_WIDE, GREEN_HIGH]);
    for (const reel of from.keys()) drawReel(pen, put, reels, reel, millis, grows);

    if (grows) {
        const [x, y] = [LEFT + ACROSS * grows.reel, TOP + DOWN * grows.row];
        // A light goes over its paper as it does
        pen.fillStyle = colored(pen.createRadialGradient(x, y, 0, x, y, 130), `rgb(255 255 255 / ${.7 * beat})`, 'rgb(255 255 255 / 0)');
        pen.fillRect(x - CELL / 2, y - DOWN / 2, CELL, DOWN);
        drawBill(pen, put, grows.bill, x, y, 1 + GROWS * beat);
    }

    const paid = counted(reels, millis);
    Object.assign(pen, { fillStyle: '#fff', textAlign: 'center', textBaseline: 'middle', font: '900 44px Jost' });
    [`$${spaced(credits + paid)}.00`, played, bet, spaced(paid)].forEach((words, at) => pen.fillText(words, AT[at], METERS));
    Object.assign(pen, { textAlign: 'right', font: '900 36px monospace' });
    pen.fillText(spins.length ? (millis < done ? '' : 'Game Over') : `Play ${played} ${played === 1 ? 'Credit' : 'Credits'}`, SAYS_END, SAYS_AT);
}
