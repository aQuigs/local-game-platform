import { GRACE } from './grips.js';

// Where the spots to keep a finger on are, as FingerSpots.kt has it, and whether this seat's finger is on its own, as the app's FingerKept.kt has it: a change to one is a change to both

// How far a finger may roll past the edge of its spot, how wide what they lie on is, and how high
export const [SLACK, WIDE, HIGH] = [45, 1000, 1250];

const [MIDDLE, LARGE] = [WIDE / 2, 130];
const [STILL, FAR_AFTER, FASTEST_AFTER] = [4000, 12, 40];

/** Where the spot numbered `index` is, `[x, y, radius]`, once they have been held for so many `millis`. */
export function spotAt({ spots, phase = 0 }, index, millis) {
    const gone = Math.max((millis - STILL) / 1000, 0);
    const way = phase + index * 2.4 + (gone <= FASTEST_AFTER ? gone * (.5 + .02 * gone) : 52 + 2.1 * (gone - FASTEST_AFTER));
    const far = Math.min(gone / FAR_AFTER, 1);

    return [MIDDLE + Math.sin(way * 1.1) * 330 * far, (spots[index].y ?? MIDDLE) + Math.sin(way * 1.7) * 130 * far, LARGE - 45 * Math.min(gone / FASTEST_AFTER, 1)];
}

export class Kept {
    #wasHere = false;
    #madeOf;
    #made;

    /** The pointer that is on the spot, if any. */
    pointer;

    /** When to ask for its `move` again though no finger moves. */
    due;

    down(id, isOn) {
        if (this.pointer === undefined && isOn) this.pointer = id;
    }

    letGo(id = this.pointer, isTaken = false) {
        if (id !== this.pointer) return;

        this.pointer = undefined;
        if (isTaken) this.#wasHere = false;
    }

    /** What its seat makes now, where the host has its finger down or not and `live` are the touches it can make this moment: nothing while the game `isHolding`. */
    move(isDown, live, now, isHolding) {
        const written = JSON.stringify(live);
        if (written !== this.#madeOf) [this.#madeOf, this.#made] = [written, undefined];
        if (isHolding) {
            [this.#wasHere, this.due] = [false, undefined];
            return undefined;
        }

        const isOn = this.pointer !== undefined;
        if (isOn) this.#wasHere = true;
        if (isOn || !isDown) this.due = undefined;
        else if (!this.#wasHere) this.due ??= now + GRACE;
        if (this.due > now) return undefined;

        const move = live.find((touch) => (touch.isDown ?? true) === isOn);
        if (isOn === isDown || !move || isOn === this.#made) return undefined;

        [this.due, this.#wasHere, this.#made] = [undefined, true, isOn];
        return move;
    }
}
