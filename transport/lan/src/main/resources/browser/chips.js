// What each chip is worth, from the largest down, as in the app's Chips.kt
export const WORTHS = [100000, 25000, 5000, 1000, 500, 100, 25, 5, 1];

/** As few of these worths as come to so much, or of those only the first `most`, as the app's `fewest` has it. */
export function fewest(amount, worths, most = Infinity) {
    const worth = most && worths.find((each) => each <= amount);

    return worth ? [worth, ...fewest(amount - worth, worths, most - 1)] : [];
}

export const sum = (chips = []) => chips.reduce((all, each) => all + each, 0);

/** Whether it is a place to bet that is printed on a board. */
export const isToBetOn = ({ kind, pieces }) => kind === 'CASINO_CHIP' && !pieces.length;
