import { ahead } from './atonce.js';
import { doneBy, handOf } from './drawing.js';
import { tablesOf } from './example.js';
import { over } from './handling.js';
import { moveTo } from './move.js';
import { covers, isResigning, isSame } from './offer.js';
import { invite, seat } from './opened.js';
import { pacing } from './pacing.js';
import { SealedSocket } from './seal.js';
import { versions } from './versions.js';

// How long the host may take to answer, which over a slow line waits behind all the pictures and sounds that are still coming.
// Far longer than that takes, since only a host that is gone without a word, as out of range, is found out by it
const ANSWERED_WITHIN = 120_000;

// How long it may take to be reached for a lost seat before it is tried again, and as much longer as the seat has been lost, for a line that is only slow.
// Over the internet that is longer: mobile data is at times silent for seconds
const REACHED_WITHIN = invite ? 10_000 : 6_000;

// How often a lost seat is asked for, and how long before it is given up
const ASK_EVERY = 2_000;
const PATIENCE = 30_000;

// How often the host is asked whether it is still there
const CHECK_EVERY = 3_000;

// How much of a drawing is sent at once
const MOST_DRAWN = 500;

// The host closes a line in good order without a word only when its seat is taken up on another
const SEAT_TAKEN = 1000;

// How long a move shows at once without an answer from the host, as in the app's Guest
const UNANSWERED = 5_000;

/** How this browser stands with the table, for the log. */
const standing = ({ parted, returning, joining, place }) => parted ?? (returning ? 'RETURNING' : joining ? 'JOINING' : place ? 'SEATED' : 'AWAY');

const withTables = (example) => example && { ...example, tables: tablesOf(example) };

/** What the host has written and `packed`, as the app's Packing has it. */
function unpacked(packed) {
    const deflated = new Blob([Uint8Array.from(atob(packed), (byte) => byte.charCodeAt(0))]).stream();

    return new Response(deflated.pipeThrough(new DecompressionStream('deflate'))).json();
}

/**
 * The line to the host. Its `state` is how this browser stands with the table: `place` and `showing` are what the host
 * last said of the table and of the game dealt there (with no `seat` in the first while it watches), `parted` why it is no longer at the table, and `returning` since
 * when it has been asking for its seat back. Its `remarks` are the latest of what has been said at the table, and its `confidences` of what its seat has
 * heard in private in that game, each once the host has told it. Its `nudges` are the app's `SeatLink.nudges`.
 */
export class Line {
    state = {};
    remarks;
    confidences;
    nudges;
    // What the host says is drawn, and what this browser has drawn itself, as the app's Guest has them
    #heard = {};
    #own = {};
    #onChange;
    #onDrawn;
    #onMissed;
    #name;
    #socket;
    #nextCall;
    // Whether the host has answered before, on a socket that was lost or left
    #isReturning = false;
    // When each version of the game being played was shown on this socket, oldest first
    #shown = [];
    // Since when the game has held, while it does, which time stands still for
    #heldAt;
    // What the host last showed, which `state.showing` is but for a move made here that shows at once until the host answers it
    #showing;
    // What the host says, heard in order, so that all after a view held back for its turn waits behind it
    #hearing = Promise.resolve();
    // What was made here that the host has yet to answer, in order
    #made = [];
    // How this seat last put its hand, whatever the host has yet to hear of that
    #put;
    // The example of the table last asked for, by the number it was asked under and what it was of
    #example = { asked: 0 };
    #overview = {};

    constructor(onChange, onDrawn, onMissed) {
        [this.#onChange, this.#onDrawn, this.#onMissed] = [onChange, onDrawn, onMissed];
        setInterval(() => this.#check(), CHECK_EVERY);
    }

    /** What the host last showed, without what a move made here shows at once. */
    get shown() {
        return this.#showing;
    }

    join(name) {
        this.#name = name;
        this.#become({ joining: true });
        this.#call();
    }

    play(move) {
        const { match, version, moves, offeredSince, promptedSince } = this.state.showing;
        // A play made from a pick is a copy of the one offered
        const shown = this.#shownAt(promptedSince?.[moves.findIndex((offered) => covers(offered, move))] ?? offeredSince);

        this.#send({ type: 'play', match, seen: version, move, after: shown && Math.round(performance.now() - shown) });

        const made = { match, move, seen: version };
        // Likes hold nothing back, so more may be made before the host answers one
        this.#made = [...this.#made.filter((each) => each.move.type === 'like'), made];
        this.#become({ ...this.state, showing: this.#ahead() });
        // As for a move lost on the way, which is not to keep its seat from playing on
        setTimeout(() => this.#takeBack([made]), UNANSWERED);
    }

    use(feature) {
        const { match, offeredSince } = this.state.showing;
        const shown = this.#shownAt(offeredSince);

        this.#send({ type: 'use', match, feature, after: shown && Math.round(performance.now() - shown) });
    }

    /** Shows the host's last view again, without those of what was made here that are `lost`. */
    #takeBack(lost) {
        const left = this.#made.filter((made) => !lost.includes(made));
        if (left.length === this.#made.length) return;

        this.#made = left;
        if (this.state.showing) this.#become({ ...this.state, showing: this.#ahead() });
    }

    /** Has the hand that this seat handles, if it does now, lie as `change` makes of how it lies, for everyone to see. */
    handle(change) {
        const { place, showing } = this.state;
        const lies = showing?.handled?.[place.seat];
        if (!lies) return;

        this.#put = change(lies);
        this.#become({ ...this.state, showing: this.#ahead() });
        this.#sendHandling();
    }

    /** Sends how this seat's hand lies, or `ifOther` only where the host has it otherwise, as where it heard of that only once a card had come or gone. */
    #sendHandling(ifOther) {
        const theirs = this.#showing.handled?.[this.state.place.seat];
        const handling = this.#put && theirs && over(this.#put, theirs);

        if (handling && !(ifOther && isSame(handling, over(theirs, theirs)))) this.#send({ type: 'handle', match: this.#showing.match, handling });
    }

    draw(sketch, more) {
        const { sent, done } = this.#own.sketch === sketch ? this.#own : { sent: 0, done: [] };
        const heard = this.#heardOf(sketch);

        this.#own = { sketch, sent, done: [...(done.length < heard.length ? heard : done), ...more] };
        this.#sendDrawing();
        this.#onDrawn(this.drawings);
    }

    /** What the host is known to have of what was drawn here. */
    #heardOf(sketch) {
        return (this.#heard[sketch] ?? []).filter((entry) => handOf(entry) < 0 || handOf(entry) === this.state.place.seat).map(doneBy);
    }

    /** What is drawn on each sketch, as the app's Drawing has it: what is drawn here at once, but on one that everyone draws on at once only as the host has it. */
    get drawings() {
        const { sketch, done = [] } = this.#own;
        const { view } = this.state.showing ?? {};
        const isByAll = view?.piles.some(({ pieces }) => pieces.some((piece) => piece?.type === 'filings' && piece.number === sketch));
        const isAhead = sketch === view?.draws && !isByAll && done.length > this.#heardOf(sketch).length;

        return isAhead ? { ...this.#heard, [sketch]: done } : this.#heard;
    }

    /** The host's example of its table as it now is, for How to play: asked for the first time it is wanted, and undefined until it comes and where there is none. */
    example() {
        const { game, players, guide } = this.state.place;
        const of = JSON.stringify([game, players.length, guide?.rules]);

        if (this.#example.of !== of && this.#socket?.readyState === WebSocket.OPEN) {
            this.#example = { of, asked: this.#example.asked + 1 };
            this.#send({ type: 'askExample', asked: this.#example.asked });
        }
        return this.#example.of === of ? this.#example.dealt : undefined;
    }

    /** Reads what the host has `packed` of an `example`, if it has one. In a browser that cannot, How to play is in words alone. */
    async #deals(example, packed) {
        if (!packed) return;

        try {
            example.dealt = withTables(await unpacked(packed));
            this.#onChange();
        } catch (error) {
            console.warn('No example', error);
        }
    }

    /** What the host says of a `game` on the ballot, with a few moves of it: asked for as the example is. */
    overview(game) {
        if (this.#overview.game !== game && this.#socket?.readyState === WebSocket.OPEN) {
            this.#overview = { game };
            this.#send({ type: 'askOverview', game });
        }
        return this.#overview.game === game ? this.#overview.said : undefined;
    }

    vote(game, isFor) {
        this.#send({ type: 'vote', game, isFor });
    }

    pick(game, pick) {
        this.#send({ type: 'picks', game, pick });
    }

    say(text) {
        this.#send({ type: 'say', text });
    }

    /** Says `text` to those alone whom this seat confides in, as the app's `SeatLink.confide`. */
    confide(text) {
        const { match, view } = this.state.showing;

        this.#send({ type: 'confide', match, text, to: view.confides });
    }

    /** Nudges those the game waits on, as the app's `SeatLink.nudge`. */
    nudge() {
        this.#send({ type: 'nudge', match: this.state.showing.match });
    }

    leave() {
        this.#hangUp();
        this.#become({});
    }

    #call() {
        const address = `ws://${location.host}/table`;
        const socket = invite ? new SealedSocket(address) : new WebSocket(address);
        const { returning } = this.state;
        const unanswered = setTimeout(() => this.#down(socket), ANSWERED_WITHIN);
        if (returning) setTimeout(() => socket.readyState === WebSocket.CONNECTING && this.#down(socket), REACHED_WITHIN + Date.now() - returning);
        const toWait = pacing();
        // How many races have come, and how to cut short a view held meanwhile, since a race holds up nothing, as in the app's Pacing
        let [races, cut] = [0, undefined];
        let isAnswered = false;
        this.#socket = socket;
        this.#shown = [];
        this.#heldAt = undefined;
        this.#own.sent = 0;
        // As an answer lost with the line
        this.#example = { asked: this.#example.asked };
        this.#overview = {};
        // What was made here before the line dropped goes back, as in the app's Guest
        this.#takeBack(this.#made);

        // The key outlives this window, so that one closed by mistake does not cost its player the seat
        socket.onopen = () => this.#send({ type: 'join', ...versions, name: this.#name, key: localStorage.getItem('key'), pass: this.state.place ? undefined : seat });
        socket.onmessage = ({ data }) => {
            // Throws at the greeting of a table elsewhere, if this page is there without an invite
            const [message, came, racesBefore] = [JSON.parse(data), performance.now(), races];

            clearTimeout(unanswered);
            if (!isAnswered && this.#isReturning) dispatchEvent(new Event('returned'));
            isAnswered = this.#isReturning = true;
            if (socket !== this.#socket) return;

            if (message.type === 'showing' && message.promptedSince?.length > 0) {
                races += 1;
                cut?.();
            }
            this.#inTurn(async () => {
                const wait = this.#holdFor(message, came, toWait);
                if (wait > 0 && races === racesBefore) {
                    await new Promise((go) => {
                        cut = go;
                        setTimeout(go, wait);
                    });
                }
                if (socket === this.#socket) this.#hear(message);
            });
        };
        // After all that came before it, as a host that closes the table says so first
        socket.onclose = ({ code, isOldInvite }) => {
            note(`a line closed: ${code ?? 'refused'}`);
            this.#inTurn(() => this.#down(socket, isOldInvite ? 'OLD_INVITE' : isAnswered && code === SEAT_TAKEN && 'ELSEWHERE'));
        };
    }

    #hear(message) {
        const { place, showing } = this.state;

        if (message.type === 'seated') {
            const sameGame = place?.key === message.key && showing?.match === message.match;

            if (!sameGame) [this.#heard, this.#own, this.confidences, this.nudges] = [{}, {}, undefined, undefined];
            localStorage.setItem('key', message.key);
            // A watcher is sent the first seat, which it watches from
            this.#become({ place: message.watching == null ? message : { ...message, seat: undefined }, showing: sameGame ? showing : undefined });
            if (message.moved) moveTo(message.moved);
        } else if (message.type === 'showing') {
            const { timer, hold } = message;
            const now = performance.now();
            this.#holdTime(hold !== undefined, now);
            // Whatever came up before is timed from it too, as the host does
            if (message.isFirst) this.#shown = [{ version: 0, at: now }];
            this.#shown.push({ version: message.version, at: now });
            // A timer stands still while the game holds
            if (timer && !hold) timer.end = now + timer.left;
            if (hold?.goesOn) hold.goesOn.end = now + hold.goesOn.left;
            // The host took nothing for a sheet after it was no longer this seat's to draw on, which it may be again
            if (message.view.draws !== showing?.view.draws) this.#own.sent = 0;
            this.#showing = message;
            // What it put of a card is forgotten with that, whose number may be the next one's
            const theirs = message.match === showing?.match && message.handled?.[place.seat];
            this.#put &&= theirs ? over(this.#put, theirs) : undefined;
            this.#become({ place, showing: this.#ahead() });
            this.#sendDrawing();
            this.#sendHandling(true);
        } else if (message.type === 'missed') {
            unpacked(message.packed).then((missed) => this.#onMissed(message.match, missed)).catch(console.warn);
        } else if (message.type === 'said') {
            this.remarks = message.remarks;
            this.#onChange();
        } else if (message.type === 'confided') {
            this.confidences = message.confidences;
            this.#onChange();
        } else if (message.type === 'nudges') {
            this.nudges = message.by;
            this.#onChange();
        } else if (message.type === 'drawn') {
            this.#draws(message);
        } else if (message.type === 'call') {
            this.#answer(message);
        } else if (message.type === 'parted') {
            this.#part(message.why);
        } else if (message.type === 'exampleFor' && message.asked === this.#example.asked) {
            this.#deals(this.#example, message.packed);
        } else if (message.type === 'overviewOf' && message.game === this.#overview.game) {
            this.#overview.said = { words: message.overview, glimpse: withTables(message.glimpse) };
            this.#onChange();
        }
    }

    #inTurn(then) {
        this.#hearing = this.#hearing.then(then).catch(console.error);
    }

    /** How long to hold a view, as [toWait] works out and the app's `Guest` does. */
    #holdFor({ type, match, made, moves }, came, toWait) {
        return type === 'showing' && match === this.#showing?.match ? toWait(made, came, moves?.some((move) => !isResigning(move))) : 0;
    }

    /** What the host last showed, or what a move made here shows at once while the host has yet to answer it, which is then forgotten, with this seat's own hand as it was last put. */
    #ahead() {
        let now = this.#showing;
        this.#made = this.#made.filter(({ match, move, seen }) => {
            const shown = match === now?.match && ahead(now, move, seen);
            now = shown || now;

            return shown;
        });
        const [lies, { seat }] = [this.#put, this.state.place];

        return lies && now?.handled?.[seat] ? { ...now, handled: { ...now.handled, [seat]: over(lies, now.handled[seat]) } } : now;
    }

    /** Told apart from the rest, which is not to be drawn again with every stroke. */
    #draws({ sketch, from, more }) {
        this.#heard = { ...this.#heard, [sketch]: [...(this.#heard[sketch] ?? []).slice(0, from), ...more] };
        this.#sendDrawing();
        this.#onDrawn(this.drawings);
    }

    /** Sends what the host lacks of what was drawn here, once it has what was sent before. */
    #sendDrawing() {
        const { sketch, sent, done = [] } = this.#own;
        const from = this.#heardOf(sketch).length;

        if (sketch === this.state.showing?.view.draws && from >= sent && from < done.length) {
            const more = done.slice(from, from + MOST_DRAWN);

            this.#own.sent = from + more.length;
            this.#send({ type: 'draw', match: this.state.showing?.match, sketch, from, more });
        }
    }

    /** Time stands still while the game holds, as it does for the host, so a version shown before then is as if shown that much later. */
    #holdTime(isHeld, now) {
        if (isHeld) {
            this.#heldAt ??= now;
        } else if (this.#heldAt !== undefined) {
            for (const shown of this.#shown) shown.at = shown.at < this.#heldAt ? shown.at + now - this.#heldAt : now;
            this.#heldAt = undefined;
        }
    }

    /** Says when this end is past a moment of a race, so that every move made here up to then has been sent. */
    #answer({ match, call, upTo }) {
        const shown = match === this.state.showing?.match ? this.#shownAt(upTo.since) : undefined;
        const wait = shown === undefined ? 0 : shown + upTo.after - performance.now();
        const answer = () => this.#send({ type: 'heard', call });

        // A window out of sight is kept waiting far longer than it asks to be
        if (wait > 0) setTimeout(answer, wait);
        else answer();
    }

    /** A version never shown here, since another soon followed it, was as good as shown with the next. Undefined until the host has shown any on this socket. */
    #shownAt(since) {
        if (this.#shown.length > 0) return this.#shown.find(({ version }) => version >= since)?.at ?? performance.now();
    }

    /** The line has gone, for good when there is a `why`. */
    #down(socket, why) {
        if (socket !== this.#socket) return;

        const { place, returning = Date.now() } = this.state;

        if (why) {
            this.#part(why);
        } else if (!place) {
            this.#part('UNREACHABLE');
        } else if (Date.now() - returning > PATIENCE) {
            this.#part('LOST');
        } else {
            this.#hangUp();
            this.#nextCall = setTimeout(() => this.#call(), ASK_EVERY);
            this.#become({ ...this.state, returning });
        }
    }

    /** A page cannot ping over its socket, and a phone that has gone out of range says nothing, so it is asked for a file. */
    async #check() {
        const socket = this.#socket;
        // Nothing, for the host to hear that this page is there, as its answers to pings wait behind all that it loads. A host back from
        // out of range has let go of this line, and says so only once something comes over it
        if (socket?.isReached ?? socket?.readyState === WebSocket.OPEN) socket.send('');
        // One at a time, as each takes up one of the few lines that a browser loads pictures over
        if (socket?.readyState !== WebSocket.OPEN || socket.isAsked) return;

        socket.isAsked = true;
        try {
            await (await fetch('app.js', { signal: AbortSignal.timeout(ANSWERED_WITHIN) })).text();
        } catch {
            this.#down(socket);
        } finally {
            socket.isAsked = false;
        }
    }

    #part(why) {
        this.#hangUp();
        this.#become({ place: this.state.place, parted: why });
    }

    #hangUp() {
        const socket = this.#socket;

        clearTimeout(this.#nextCall);
        this.#socket = null;
        socket?.close();
    }

    #send(message) {
        if (this.#socket?.readyState === WebSocket.OPEN) this.#socket.send(JSON.stringify(message));
    }

    #become(state) {
        if (standing(state) !== standing(this.state)) note(standing(state));
        this.state = state;
        this.#onChange();
    }
}
