const MOST = 30;

/** What has been said once a view is shown after one that said `before`, the last of it first, as the app's Told has it. */
export function hearing(told, before, view) {
    const { notice } = view;
    const [said, was, latest] = [notice, before, told[0]].map((each) => JSON.stringify(each));
    const isBack = was && said === latest;

    return !notice || said === was || isBack || tellsWhy(view) ? told : [notice, ...told.slice(told[0]?.isPassing ? 1 : 0)].slice(0, MOST);
}

/** Whether what is said is why a try was refused, as the app's `tellsWhy` has it. */
export const tellsWhy = ({ notice, hidesMoves }) => Boolean(notice && hidesMoves) && notice.seat === undefined;

const wordless = (view) => JSON.stringify({ ...view, notice: undefined });

/** Whether `now` is `before` but for what is said, as a try that was refused leaves it, which is no move. Only where moves are hidden can one be. As the app's `isRefused`. */
export const isRefused = (now, before) => Boolean(before && now.hidesMoves) && wordless(now) === wordless(before);

/** Whether the host answers with `now` a move its seat made on `tried`, and does not only tell it of someone else's, as the app's `answers` has it. */
export const answers = (now, tried) => now.version > tried.version && now.offeredSince === now.version;

/** Where the button is that says `word`, as the app's `Move.Say.button` has it. */
export const buttonOf = (word) => ({ name: `say ${word}` });

/** Where a try of `move` is made: the pile it goes to, or else the one it moves, or the button that says it, as the app's `Move.triedAt` has it. */
export const triedAt = ({ type, to, with: other, pile, word }) => ({ play: to, take: to, flip: to, swap: other, roll: pile, flick: pile, shoot: pile, strike: pile, pull: pile, lay: pile, say: buttonOf(word) })[type];
