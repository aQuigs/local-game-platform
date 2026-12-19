// How long a view that was slow to come is still waited for, how much longer than the quickest that is at most, and how much quicker
// than made views are shown while those held catch up, as in the app's Pacing
const LATELY = 10_000;
const MOST_HELD = 500;
const EASING = 0.06;

/**
 * How long from `now` to hold each view over one line that the host says when it was `made`, given when it `came`, as the app's Pacing
 * works out. One that its seat `canAct` on is held no longer than that, and only to as long after the one before was shown, or after it
 * came if sooner, as it was made after that one. One the host does not say when it made is shown as it comes, and so is the next one its
 * seat can act on.
 */
export function pacing() {
    const lately = [];
    let [behind, lastCame, lastMade, lastShown] = [-Infinity, 0, undefined, 0];

    return (made, came, canAct, now = performance.now()) => {
        if (made == null) {
            lastMade = undefined;
            return 0;
        }

        lately.push({ came, took: came - made });
        while (came - lately[0].came > LATELY) lately.shift();

        const took = lately.map((one) => one.took);
        behind = Math.min(Math.max(...took, behind - (came - lastCame) * EASING), Math.min(...took) + MOST_HELD);
        lastCame = came;

        const due = Math.min(made + behind, canAct ? Math.min(lastShown, came) + made - (lastMade ?? made) : Infinity);
        lastMade = made;
        lastShown = Math.max(due, now);
        return due - now;
    };
}
