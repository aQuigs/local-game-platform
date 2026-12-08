import { versions } from './versions.js';

// How often a lost seat is asked for, how long an answer is waited for, and how long before the seat is given up
const ASK_EVERY = 2_000;
const ANSWERED_WITHIN = 5_000;
const PATIENCE = 30_000;

// How often the host is asked whether it is still there, and how long it may take to say so
const CHECK_EVERY = 3_000;
const SILENCE = 6_000;

// The host closes a line in good order without a word only when its seat is taken up on another
const SEAT_TAKEN = 1000;

/**
 * The line to the host. Its `state` is how this browser stands with the table: `place` and `showing` are what the host
 * last said of the table and of the game dealt there, `parted` why it is no longer at the table, and `returning` since
 * when it has been asking for its seat back.
 */
export class Line {
    state = {};
    #onChange;
    #name;
    #socket;
    #nextCall;

    constructor(onChange) {
        this.#onChange = onChange;
        setInterval(() => this.#check(), CHECK_EVERY);
    }

    join(name) {
        this.#name = name;
        this.#become({ joining: true });
        this.#call();
    }

    play(move) {
        const { match, version } = this.state.showing;
        this.#send({ type: 'play', match, seen: version, move });
    }

    leave() {
        this.#hangUp();
        this.#become({});
    }

    #call() {
        const socket = new WebSocket(`ws://${location.host}/table`);
        const unanswered = setTimeout(() => this.#down(socket), ANSWERED_WITHIN);
        this.#socket = socket;

        // The key outlives this window, so that one closed by mistake does not cost its player the seat
        socket.onopen = () => this.#send({ type: 'join', ...versions, name: this.#name, key: localStorage.getItem('key') });
        socket.onmessage = ({ data }) => {
            clearTimeout(unanswered);
            if (socket === this.#socket) this.#heard(JSON.parse(data));
        };
        socket.onclose = ({ code }) => this.#down(socket, code);
    }

    #heard(message) {
        const { place, showing } = this.state;

        if (message.type === 'seated') {
            const sameGame = place?.key === message.key && showing?.match === message.match;

            localStorage.setItem('key', message.key);
            this.#become({ place: message, showing: sameGame ? showing : undefined });
        } else if (message.type === 'showing') {
            this.#become({ place, showing: message });
        } else if (message.type === 'parted') {
            this.#part(message.why);
        }
    }

    #down(socket, code) {
        if (socket !== this.#socket) return;

        const { place, returning = Date.now() } = this.state;

        if (code === SEAT_TAKEN) {
            this.#part('ELSEWHERE');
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
    #check() {
        const socket = this.#socket;

        if (socket?.readyState === WebSocket.OPEN) {
            fetch('versions.js', { signal: AbortSignal.timeout(SILENCE) }).catch(() => this.#down(socket));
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
        this.state = state;
        this.#onChange();
    }
}
