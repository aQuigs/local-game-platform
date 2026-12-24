// Which finger each pointer on this seat's mat is, and what that makes, as the app's Grips.kt has it for every seat at its phone: a change to one is a change to both

export const [ACROSS, ROWS] = [4, 6];
export const COLORS = ['RED', 'BLUE', 'YELLOW', 'GREEN'];

// How much of its cell a dot fills across, how much further a finger may roll before it has left the dot, and in milliseconds how long one has to be put back and one that slid must have stopped
const DOT = .8;
const SLACK = 1.35;
export const GRACE = 3_000;
const STOP = 200;

const apart = (one, other) => Math.hypot(one[0] - other[0], one[1] - other[1]);

/** The dots of a mat drawn `wide` by `high`, in its rows from the first seat's end at the foot. */
export function dotsOf(wide, high) {
    const radius = Math.min(wide / ACROSS, high / ROWS) * DOT / 2;
    const center = (spot) => [wide / ACROSS * (spot % ACROSS + .5), high - high / ROWS * (Math.floor(spot / ACROSS) + .5)];

    return {
        under: (at) => Array.from({ length: ACROSS * ROWS }, (_, spot) => spot).find((spot) => apart(at, center(spot)) <= radius),
        isOn: (at, spot) => apart(at, center(spot)) <= radius * SLACK,
    };
}

export class Grips {
    #seat;
    #slop;
    #pointers = new Map();
    #known = new Set();
    #grace = new Map();
    #spins;
    #spunAt;
    #sentFor;
    #sent = new Set();
    #landsAt;
    #triedAt;

    /** The dot that the finger called was last put on, though another seat has it, maybe only just. */
    taken;

    constructor(seat, slop) {
        this.#seat = seat;
        this.#slop = slop;
    }

    /** When to ask for `moves` again though no finger moves. */
    get due() {
        const all = [...this.#grace.values(), this.#landsAt].filter((at) => at !== undefined);

        return all.length ? Math.min(...all) : undefined;
    }

    down(id, at, now) {
        this.#pointers.set(id, { since: now, at, slidTo: at, restsFrom: now });
    }

    moved(id, at, now) {
        const pointer = this.#pointers.get(id);
        if (!pointer) return;

        pointer.at = at;
        if (apart(at, pointer.slidTo) > this.#slop) {
            pointer.slidTo = at;
            pointer.restsFrom = now + STOP;
        }
    }

    /** Lets go of a pointer, whose finger may be put back if it was `taken` by the system. */
    up(id, now, isTaken) {
        const finger = this.#pointers.get(id)?.finger;

        this.#pointers.delete(id);
        if (finger && isTaken) this.#grace.set(finger, now + GRACE);
    }

    /** The dots to put a finger on and those to let go of, now that `mat` is as it is after so many `spins`, where `live` are the touches this seat can make this moment: none while the game `isHolding`. */
    moves({ held, landing, call }, spins, live, dots, now, isHolding) {
        const written = JSON.stringify(live);
        if (written !== this.#sentFor) {
            this.#sentFor = written;
            this.#sent.clear();
        }
        if (spins !== this.#spins) {
            [this.#spins, this.#spunAt, this.#triedAt] = [spins, now, undefined];
        }

        const pointers = [...this.#pointers.values()];
        if (isHolding) {
            this.#known.clear();
            this.#grace.clear();
            this.#landsAt = undefined;
            for (const pointer of pointers) pointer.finger = undefined;
            return [];
        }

        const made = [];
        const make = (spot, isDown) => {
            const move = live.find((touch) => touch.spot === spot && (touch.isDown ?? true) === isDown);
            if (!move || this.#sent.has(move.spot)) return;

            this.#sent.add(move.spot);
            made.push(move);
        };
        const pointerOf = (finger) => pointers.find((pointer) => pointer.finger === finger);

        const mine = new Map(held.flatMap((tip, spot) => (tip?.seat === this.#seat ? [[tip.finger, spot]] : [])));
        for (const [finger, spot] of mine) {
            if (!this.#known.has(finger) && !pointerOf(finger)) this.#grace.set(finger, now + GRACE);
            this.#known.add(finger);
            const back = this.#grace.has(finger) && pointers.find((pointer) => !pointer.finger && dots.isOn(pointer.at, spot));
            if (back) back.finger = finger;
        }
        for (const [finger, until] of [...this.#grace]) {
            if (until <= now || !mine.has(finger) || pointerOf(finger)) this.#grace.delete(finger);
        }

        const called = landing.includes(this.#seat) ? call.finger : undefined;
        const free = called ? live.filter(({ isDown }) => isDown ?? true).map(({ spot }) => spot) : [];
        const isTaken = (spot) => held[spot] && held[spot].seat !== this.#seat;
        const onto = ({ at }) => [dots.under(at)].find((spot) => free.includes(spot) || (free.length && COLORS[spot % ACROSS] === call.dye && isTaken(spot)));

        const came = pointers.filter((pointer) => !pointer.finger && pointer.since >= this.#spunAt && onto(pointer) !== undefined);
        const putting = (called && pointerOf(called)) ?? came.find((pointer) => free.includes(onto(pointer))) ?? came[0];
        const spot = putting && onto(putting);
        this.#landsAt = undefined;
        if (spot !== undefined) {
            if (putting.restsFrom > now) {
                this.#landsAt = putting.restsFrom;
            } else {
                this.#triedAt = spot;
                if (free.includes(spot)) {
                    putting.finger = called;
                    make(spot, true);
                }
            }
        }
        this.taken = called && this.#triedAt !== undefined && isTaken(this.#triedAt) ? this.#triedAt : undefined;

        for (const [finger, spot] of mine) {
            const pointer = pointerOf(finger);
            if (finger !== called && !this.#grace.has(finger) && !(pointer && dots.isOn(pointer.at, spot))) make(spot, false);
        }

        return made;
    }
}
