import { draw } from './draw.js';
import { Line } from './line.js';
import { Offer } from './offer.js';

// A move newly offered, or made again, can be clicked once it has been on screen a moment, so that a click already on its
// way lands on nothing
const SETTLE = 400;

// For a move that seats race to make: less than anyone takes to see it and click
const GLIMPSE = 150;

const line = new Line(changed);
let picked = null;
let reading = false;
let offered = {};
let made = null;
// From when each move offered can be clicked, by how it is written
let live = new Map();

/** A choice of cards is one move, whichever are chosen. */
const write = (move) => JSON.stringify(move.most ? { ...move, positions: [] } : move);

const act = {
    join(name) {
        localStorage.setItem('name', name);
        sessionStorage.setItem('joined', name);
        line.join(name);
    },

    rejoin: () => act.join(sessionStorage.getItem('joined')),

    leave() {
        const { place, showing, parted } = line.state;
        const kept = showing && !showing.places ? '\n\nYour seat is kept until this game ends. To come back, join again.' : '';

        if (parted || !place || confirm(`Leave ${place.players[0]}'s table?${kept}`)) {
            sessionStorage.removeItem('joined');
            line.leave();
        }
    },

    play(move) {
        const written = write(move);
        // Kept back here and not from the offer, where the moves left would mean other things: a pile with two places to go, one
        if (!(live.get(written) <= performance.now())) return;

        made = written;
        line.play(move);
    },

    touch(pile, position) {
        const now = offer();
        const swap = now.swap(pile, position);

        if (swap) act.play(swap);
        else picked = now.touch(pile, position);
        show();
    },

    lift(pile) {
        picked = offer().lift(pile);
        show();
    },

    sort() {
        localStorage.setItem(`order:${line.state.place.game}`, order() === 'suit' ? 'rank' : 'suit');
        show();
    },

    read() {
        reading = !reading;
        show();
    },
};

function changed() {
    const { showing, returning } = line.state;
    const { match, offeredSince, moves, promptedSince = [] } = showing && !returning ? showing : { moves: [] };

    if (match !== offered.match || offeredSince !== offered.offeredSince) {
        const before = match === offered.match ? live : new Map();
        const now = performance.now();

        live = new Map(moves.map((move, index) => {
            const written = write(move);

            return [written, written === made ? now + SETTLE : (before.get(written) ?? now + (promptedSince[index] == null ? SETTLE : GLIMPSE))];
        }));
        offered = { match, offeredSince };
        made = null;
    }

    show();
}

function offer() {
    const { showing, returning } = line.state;

    return showing && new Offer(showing.view, returning ? [] : showing.moves, picked);
}

const order = () => localStorage.getItem(`order:${line.state.place?.game}`) ?? 'rank';

function show() {
    const { place, showing } = line.state;
    const now = offer();

    picked = now?.pick ?? null;
    Object.assign(document.documentElement.dataset, place?.look);
    document.title = showing?.toAct.includes(place.seat) ? 'Your turn · Game Night' : 'Game Night';
    draw(document.getElementById('page'), line.state, now, { reading, order: order() }, act);
}

// Kept in the page, since a card that fetched its own would be blank until it came, and for good if it did not
document.body.insertAdjacentHTML('beforeend', await (await fetch('pictures.svg')).text());

// A page loaded again goes back to the table it was at
if (sessionStorage.getItem('joined')) act.rejoin();
else show();
