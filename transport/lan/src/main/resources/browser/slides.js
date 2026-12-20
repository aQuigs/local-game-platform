// Which square of a board of slides is lit, and what each shows, all as in the app's SlideBoard.kt: a change to one is a change to both

export const SQUARES = 18;
const [ACROSS, DOWN] = [6, 5];
export const [JUMP, CHANGE, FADE, LONGEST] = [267, 744, 300, 30000];

export const isRunning = ({ after }) => after === null;

function mixed(seed, number) {
    let bits = seed ^ Math.imul(number, -1640531527);

    bits = Math.imul(bits ^ (bits >>> 16), -2048144789);
    bits = Math.imul(bits ^ (bits >>> 13), -1028477387);
    return (bits ^ (bits >>> 16)) & 0x7fffffff;
}

function shuffled(seed, number) {
    const order = [...Array(SQUARES).keys()];

    for (let last = SQUARES - 1; last > 0; last--) {
        const at = mixed(seed, number * SQUARES + last) % (last + 1);
        [order[last], order[at]] = [order[at], order[last]];
    }
    return order;
}

function round(seed, number) {
    const order = shuffled(seed, number);
    if (number > 0 && shuffled(seed, number - 1).at(-1) === order[0]) [order[0], order[1]] = [order[1], order[0]];

    return order;
}

/** Which square the light is on after so many `millis`. */
export function litAt({ seed = 0 }, millis) {
    const jump = Math.floor(millis / JUMP);

    return round(seed, Math.floor(jump / SQUARES))[jump % SQUARES];
}

/** Which of its slides a `square` shows after so many times that they `change`. */
export function shown(board, square, change) {
    const own = board.slides[square].length;
    const drawn = mixed(board.seed ?? 0, -1 - (change * SQUARES + square));
    if (change % 2 === 0) return drawn % own;
    const beside = [shown(board, square, change - 1), shown(board, square, change + 1)];
    const others = [...Array(own).keys()].filter((slide) => !beside.includes(slide));

    return others[drawn % others.length];
}

export const slideAt = (board, square, millis) => shown(board, square, Math.floor((millis + FADE / 2) / CHANGE));

/** `board` as it stands once stopped after so many milliseconds. */
export function stopped(board, millis) {
    const after = Math.min(Math.max(millis, 0), LONGEST);

    // As the app writes it, which leaves out none
    return { ...board, after: after || undefined, lit: [litAt(board, after)] };
}

/** Which column and row a `square` is in. */
export function at(square) {
    if (square < ACROSS) return [square, 0];
    if (square < ACROSS + DOWN - 1) return [ACROSS - 1, square - ACROSS + 1];
    if (square < SQUARES - DOWN + 2) return [SQUARES - DOWN + 1 - square, DOWN - 1];

    return [0, SQUARES - square];
}
