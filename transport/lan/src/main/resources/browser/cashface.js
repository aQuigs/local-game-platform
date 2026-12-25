import { colored, outline } from './live.js';
import { STANDS, counted, counts, letter, under } from './money.js';

// The reels of a Cash Machine, as the app's CashFace.kt has them: a change to one is a change to both. Lengths are in pixels of a sharp film of its glass, squared up, times
// in milliseconds, and places on a reel in its symbols

export const [CASH_WIDE, CASH_HIGH] = [1160, 586];

// How many places of its ring a symbol takes up
const FINE = 4;

// Where the frames are drawn, and the middle of the window in each, the second of which is a shield with these corners about its own
const FRAMES = [25, 8, 1110, 444];
const WINDOWS = [[229.3, 248], [580, 248], [930.7, 248]];
const SHIELD = [[-108, -150], [-112, -146], [-118, -125], [-132, -111], [-133, -105], [-118, -75], [-109, -44], [-104, -10], [-105, 32], [-115, 76], [-125, 102], [-138, 126], [-138, 133], [-110, 152], [-100, 147],
    [-8, 166], [6, 166], [94, 147], [108, 152], [133, 137], [137, 132], [137, 128], [121, 97], [111, 69], [102, 19], [102, -7], [108, -47], [118, -79], [131, -104], [131, -110], [115, -128], [111, -146], [102, -152],
    [15, -151], [0, -162], [-5, -161], [-16, -151]];
const SHAPES = WINDOWS.map(([x, y], reel) => {
    if (reel === 1) return outline(SHIELD.map(([across, down]) => [x + across, y + down]));

    const path = new Path2D();
    path.ellipse(x, y, 129, 154, 0, 0, 2 * Math.PI);
    return path;
});

// What is in a column each of cashdigits.webp, so wide and high, with its middle so far down: as it looks in white, green and red light
const SYMBOLS = '125T0Z-';
const [WIDE, HIGH, MIDDLE] = [320, 275, 122];

// What red light makes of the colors of one that turns, off the same film
const TURNING = [.69, 0, 0, 0, 0, 0, .53, 0, 0, 0, 0, 0, .56, 0, 0, 0, 0, 0, 1, 0];

// How far apart symbols are, how many go by in a second, how long a reel takes to set off, after which it is a blur, and how it springs as it stops
const [APART, SPEED, STARTS, BLURS, SPRINGS] = [249, 12, 150, 90, 130];

// How long after a stop the lights go red, and after the last stop they are green again
const [REDDENS, RED_ENDS] = [1180, 550];

// Which row of those pictures is for each light, and what the paper on the reels is like from its top to its foot in it, off a film that is not burnt out
const LIGHTS = {
    WHITE: [0, '#eca0d4', '#cca0de', '#a3b8e8', '#bacbee', '#c3d2f0', '#c2d3f2', '#c2d2f2', '#c2d2f3', '#c0d0ed', '#bfd0ee', '#c0d1ee', '#c2d3ee', '#bbd1ee', '#aec7f1', '#9fd2f9', '#8ffaf8', '#9cfcfa'],
    GREEN: [1, '#93f23b', '#27e935', '#12cd2c', '#06c125', '#08b523', '#0ea922', '#0b9c20', '#0e9020', '#10851e', '#138820', '#159321', '#119720', '#129a20', '#1ba620', '#15e231', '#22ff41', '#26fe41'],
    RED: [2, '#fff983', '#fc7435', '#ff2d27', '#ff2924', '#fc2624', '#ea2022', '#d51d20', '#b71b1e', '#a6181b', '#ac1b1e', '#bd1c20', '#ca1e20', '#d0201f', '#e4241f', '#ff7645', '#fdddea', '#fffaff'],
    OFF: [0, '#2c383f', '#35424a', '#2c383f'],
};

// Under the frames. Each digit of a number is a picture so wide and high with room around it, so far apart, back from where that ends
const METERS = [0, 440, CASH_WIDE, 146];
const [NUMBER_WIDE, NUMBER_HIGH, NUMBERS_APART, NUMBERS_AT] = [56, 76, 32, 487];
const [CREDITS_END, PAID_END, BET_END] = [368, 882, 1092];

/** From a while after the stop that led to a spin in red light until a while after that one, or for good where its reels are yet to go. */
function isRedAt({ spins, rests }, millis) {
    const at = spins.findIndex(({ isRed }) => isRed);

    return at >= 0 && millis >= (at ? spins[at - 1].rests + REDDENS : 0) && (millis < rests + RED_ENDS || spins[at].stops.every((stop) => stop === STANDS));
}

/** What a letter stands for, so many symbols `down` from the middle of a window. */
const symbol = (pen, put, reel, each, row, down, by) => put(pen, 'cashdigits', [WINDOWS[reel][0] - WIDE / 2, WINDOWS[reel][1] + down * APART - MIDDLE, WIDE, HIGH], SYMBOLS.length, 3, SYMBOLS.indexOf(each), row, by);

function drawReel(pen, put, reels, reel, millis, isRed) {
    const [at, spin] = under(reels, millis);
    const stop = spin.stops[reel];
    const isTurning = millis < stop;
    const end = spin.at[reel] / FINE;
    const [since, past] = [millis - spin.from, millis - stop];
    let place = end;
    // It goes by whole symbols, though not all the way around: those in sight as it sets off, from this one up, are so many further along its ring than where it stood
    let [before, further] = [Infinity, 0];
    if (isTurning) {
        // It sets off a little slowly, and stops at once
        const apart = (at ? reels.spins[at - 1].at : reels.from)[reel] / FINE - end;
        const long = stop - spin.from;
        further = Math.round(long * SPEED / 1000 - .5 - apart);
        const goes = further + apart;
        before = Math.floor(end + goes) - 1;
        const gone = since < STARTS ? since * since / (2 * STARTS) : since - STARTS / 2;
        place += goes * (1 - gone / (long - STARTS / 2));
    } else if (past < SPRINGS && stop > 0) place -= .035 * Math.sin(Math.PI * past / SPRINGS) * (1 - past / 200);

    const isOff = reel >= reels.played;
    const [row, ...paper] = LIGHTS[isOff ? 'OFF' : isRed ? 'RED' : counts(reels, spin, reel, millis) ? 'GREEN' : 'WHITE'];
    const top = WINDOWS[reel][1];
    pen.save();
    pen.clip(SHAPES[reel]);
    pen.fillStyle = colored(pen.createLinearGradient(0, top - 152, 0, top + 160), ...paper);
    pen.fill(SHAPES[reel]);
    if (isOff) {
        pen.globalAlpha = .16;
        symbol(pen, put, reel, '-', row, 0);
    } else {
        const isBlurred = isTurning && since > BLURS;
        for (const [ahead, alpha] of isBlurred ? [[0, .62], [.09, .4], [-.09, .4]] : [[0, 1]]) {
            pen.globalAlpha = alpha;
            const middle = Math.floor(place + ahead);
            for (let each = middle - 1; each <= middle + 2; each++) symbol(pen, put, reel, letter(reels, reel, (each >= before ? each - further : each) * FINE), row, each - place - ahead, isBlurred && isRed ? TURNING : undefined);
        }
    }
    pen.restore();
}

const number = (pen, put, value, end) => [...`${value}`].reverse().forEach((digit, at) => put(pen, 'cashnumbers', [end - NUMBERS_APART * (at + 1) - 12, NUMBERS_AT, NUMBER_WIDE, NUMBER_HIGH], 10, 1, Number(digit)));

export function drawCash(pen, put, reels, millis) {
    const isRed = isRedAt(reels, millis);
    for (const reel of WINDOWS.keys()) drawReel(pen, put, reels, reel, millis, isRed);

    put(pen, isRed ? 'cashframesred' : 'cashframes', FRAMES);
    put(pen, 'cashmeters', METERS);
    const paid = counted(reels, millis);
    number(pen, put, reels.credits + paid, CREDITS_END);
    number(pen, put, paid, PAID_END);
    number(pen, put, reels.bet, BET_END);
}
