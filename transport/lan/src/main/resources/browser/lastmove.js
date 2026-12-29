import { isResigning, isSame } from './offer.js';

// How long the table is seen as it was before a move that is played again, as in the app's LastMove
const WAITING = 1000;

/**
 * Plays the last move again on this page alone, as the app's `LastMove` does and `LastMoveAlikeTest` checks: the views its table showed since just before
 * it, as far back and at the pace that the host says. All else stays as it now is, and it ends as soon as its seat is offered anything new, the game holds or it is over.
 * Says that the table has `changed` as it goes, by a clock that tells the time `now` and runs what comes `later`.
 */
export class LastMove {
    #changed;
    #now;
    #later;
    // What the host has had the table show since just before the last move, the newest last
    #kept = [];
    // That which is shown again, if any, and how often the table has gone to or from an earlier one at once
    #again;
    #times = 0;
    // What was last asked of `over`, with its answer, which is the same one for as long as nothing has changed
    #asked = [];

    constructor(changed, now = () => performance.now(), later = (then, wait) => setTimeout(then, wait)) {
        [this.#changed, this.#now, this.#later] = [changed, now, later];
    }

    /** What the table shows where it is to be `showing` that, which may be ahead of what the `host` has it show. */
    over(showing, host = showing) {
        this.#keep(showing && host);
        if (showing !== this.#asked[0] || this.#again !== this.#asked[1]) this.#asked = [showing, this.#again, this.#shown(showing)];

        return this.#asked[2];
    }

    #shown(showing) {
        if (!showing) return showing;

        const now = { ...showing, hasLastMove: showing.replaysFrom === undefined ? undefined : Boolean(this.#beforeLastMove()), replays: this.#times };
        const { version, view, handled } = this.#again ?? {};
        if (!view) return now;

        const seen = {
            ...view,
            ticks: showing.view.ticks,
            confides: showing.view.confides,
            piles: view.piles.map(({ secret, ...pile }) => pile),
            facts: view.facts?.filter(({ isSecret }) => !isSecret),
        };

        return { ...now, isReplay: true, version, view: seen, handled, moves: [], offeredSince: undefined, promptedSince: [], atOnce: [], unsure: undefined };
    }

    /** Plays it, until it is over or stopped. */
    play() {
        const first = this.#beforeLastMove();
        if (!first) return;

        this.#times += 1;
        this.#go(first, this.#now() + WAITING);
    }

    /** Takes in what the page `missed` of a `match`, as over a line that was slow or down, which may leave a move to see again where there was none. */
    fillIn(match, missed) {
        const last = this.#kept.at(-1);
        if (match !== last?.match) return;

        // Anything newer is still to be shown, which may end what is being played
        const others = missed.filter(({ version }) => version < last.version && this.#kept.every((one) => one.version !== version));
        this.#kept = [...this.#kept, ...others].sort((one, other) => one.version - other.version);
        this.#asked = [];
        this.#changed();
    }

    /** Goes back to what the table now shows, with nothing seen or heard on its way there. */
    stop() {
        if (!this.#again) return;

        this.#times += 1;
        this.#again = undefined;
        this.#changed();
    }

    /** Shows `then` again until so late, or nothing if no more came of it. */
    #go(then, until) {
        const next = this.#after(then);
        // Another each time, for whatever was to come after one that is no longer shown not to
        const again = next && { ...then };

        this.#again = again;
        if (next) this.#later(() => this.#again === again && this.#go(next, until + this.#lasts(next)), until - this.#now());
        this.#changed();
    }

    /** How long after `one` the next came. */
    #lasts(one) {
        return (this.#after(one)?.replaysAt ?? 0) - (one.replaysAt ?? 0);
    }

    /** From where to play it, unless nothing on the table has changed since. */
    #beforeLastMove() {
        const first = this.#kept.findLast(({ version }) => version <= this.#kept.at(-1).replaysFrom) ?? this.#kept[0];

        return first && this.#since(first).some(({ view }) => !isSame(view.piles, first.view.piles)) ? first : undefined;
    }

    #since(one) {
        return this.#kept.filter(({ version }) => version > one.version);
    }

    /** What came after `one`, unless the table and what is said of it have been the same since. */
    #after(one) {
        const later = this.#since(one);

        return later.some(({ view }) => !isSame(view.piles, one.view.piles) || !isSame(view.notice, one.view.notice)) ? later[0] : undefined;
    }

    #keep(showing) {
        const last = this.#kept.at(-1);
        if (showing?.match !== last?.match) {
            this.#again = undefined;
            this.#kept = [];
        }
        if (!showing) return;

        const isOffered = showing.offeredSince > last?.offeredSince && showing.moves.some((move) => !isResigning(move));
        if (showing.hold || isOffered || (showing.places && last && !last.places)) this.#again = undefined;
        if (this.#kept.length && showing.version <= last.version) return;

        this.#kept.push(showing);
        // What is being played goes on to whatever has come since
        const from = Math.min(showing.replaysFrom ?? showing.version, this.#again?.version ?? showing.version);
        this.#kept.splice(0, this.#kept.findLastIndex(({ version }) => version <= from));
    }
}
