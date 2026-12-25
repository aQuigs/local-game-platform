// How chains of dominoes lie, in widths of one, as in the app's Chain.kt, which has why each thing is as it is
export const REACH = 5.75;
const BETWEEN = .08;
const CLEAR = .4;
const QUARTER = 4.8;
const LOW = 3.7;
const LOWER = 1.04;
const LOWEST = 9;
const TAKEN_BACK = 3;
const HAIR = .01;

const RIGHT = { x: 1, y: 0, turn: -90 };
const LEFT = { x: -1, y: 0, turn: 90 };
const DOWN = { x: 0, y: 1, turn: 0 };

const seenBy = (isTurnedAbout, { x, y, turn }) => (isTurnedAbout ? { x: -x, y: -y, turn: turn + 180 } : { x, y, turn });
const boundsOf = ({ x, y, turn }) => (turn % 180 ? { left: x - 1, right: x + 1, top: y - .5, bottom: y + .5 } : { left: x - .5, right: x + .5, top: y - 1, bottom: y + 1 });
const gap = (one, other) => Math.max(one.left - other.right, other.left - one.right, one.top - other.bottom, other.top - one.bottom);

/** The last domino so far, as it is `laid`, with where the next goes on, the `way` the chain goes there, and the way of the `row` that it is in or came from. */
const end = (laid, isDouble, x, y, way, row) => ({ laid, bounds: boundsOf(laid), isDouble, x, y, way, row });

function on({ x, y, way, row }, isDouble) {
    const length = isDouble ? 1 : 2;
    const at = (far) => [x + way.x * far, y + way.y * far];
    const [across, down] = at(BETWEEN + length / 2);

    return end({ x: across, y: down, turn: !isDouble ? way.turn : way === DOWN ? 90 : 0 }, isDouble, ...at(BETWEEN + length), way, row);
}

function turned(last, way, past, aside) {
    const [x, y] = ['x', 'y'].map((axis) => last[axis] + last.way[axis] * past + way[axis] * aside);

    return end({ x: x + way.x, y: y + way.y, turn: way.turn }, false, x + way.x * 2, y + way.y * 2, way, way === DOWN ? last.row : way);
}

const around = (last, way) => turned(last, way, BETWEEN + .5, -.5);
const aside = (last, way) => turned(last, way, -.5, .5 + BETWEEN);

/** How the next can lie, the best way first. */
function waysOn(last, isDouble, turns) {
    const straight = on(last, isDouble);
    if (isDouble || last.isDouble) return turns && !isDouble && last.way !== DOWN ? [straight, turned(last, DOWN, -.5, 1 + BETWEEN)] : [straight];
    if (last.way !== DOWN) return [straight, around(last, DOWN), aside(last, DOWN)];

    return [...[last.row === LEFT ? RIGHT : LEFT, last.row].flatMap((way) => [aside(last, way), around(last, way)]), straight];
}

/** Whether a chain goes up or down from its middle. */
const isUpright = ({ place: { direction } }) => direction === 'UP' || direction === 'DOWN';

/** Whether the domino in the middle lies across the chains on both sides of it, as the place for it does too. */
export const isAcross = (middle) => !middle || middle.first === middle.second;

/** A chain with nothing laid of it yet, among four with a `quarter` so high to itself. */
function chaining(pile, middle, quarter) {
    const { pieces, place: { direction } } = pile;
    const isDown = isUpright(pile);
    const start = { x: 0, y: 0, turn: isAcross(middle) ? 0 : -90 };
    const { right, bottom } = boundsOf(start);
    const others = isDown ? { left: 1 + CLEAR, right: REACH, top: 0, bottom: quarter } : { left: -REACH, right: .5, top: 1 + BETWEEN, bottom: quarter };

    return {
        doubles: pieces.map(({ first, second }) => first === second),
        isTurnedAbout: direction === 'LEFT' || direction === 'UP',
        taken: quarter ? [others] : [],
        ends: [end(start, isAcross(middle), ...(isDown ? [0, bottom, DOWN] : [right, 0, RIGHT]), RIGHT)],
        low: LOW,
    };
}

const laidOf = ({ ends, isTurnedAbout }) => ends.slice(1).map(({ laid }) => seenBy(isTurnedAbout, laid));

/** What `what` gives of the first of `some` that it gives anything of. */
function first(some, what) {
    for (const each of some) {
        const it = what(each);
        if (it) return it;
    }

    return null;
}

/** Lays the next domino of a chain, clear of those of others. */
function layNext(chain, strangers) {
    const { doubles, ends: were, taken } = chain;
    const count = were.length;
    const turns = Array.from(doubles.slice(0, count - 1), (_, index) => count - 1 - index).filter((at) => at === 1 || !doubles[at - 1] && !doubles[at - 2]);
    const kept = [count, ...turns.slice(0, TAKEN_BACK)];

    function goneOn(ends, low, turnsOnDoubles) {
        const last = ends.at(-1);
        const others = [...ends.slice(0, -1).map(({ bounds }) => bounds), ...strangers, ...taken];
        const hasRoom = ({ bounds }) => bounds.left > -REACH - HAIR && bounds.right < REACH + HAIR && bounds.bottom < low + HAIR && others.every((other) => gap(other, bounds) >= CLEAR - HAIR);
        const next = (isDouble) => waysOn(last, isDouble, turnsOnDoubles).filter(hasRoom);

        if (ends.length <= count) return first(next(doubles[ends.length - 1]), (it) => goneOn([...ends, it], low, turnsOnDoubles));
        return last.isDouble && !next(false).length ? null : ends;
    }

    for (const turnsOnDoubles of [false, true]) {
        for (let lower = 0; lower < LOWEST; lower++) {
            const low = chain.low + lower * LOWER;
            const ends = first(kept, (it) => goneOn(were.slice(0, it), low, turnsOnDoubles));
            if (ends) return Object.assign(chain, { ends, low });
        }
    }

    return Object.assign(chain, { ends: [...were, on(were.at(-1), doubles[count - 1])], isStuck: true });
}

/** Where each domino of each of these piles has its middle, and how far it is turned clockwise, from the one in the `middle` that they go out from. Of an empty one, where its first goes. */
export function chained(piles, middle) {
    function within(quarter) {
        const chains = piles.map((pile) => chaining(pile, middle, piles.some(isUpright) && quarter));

        for (let position = 0; chains.some(({ doubles }) => position < doubles.length); position++) {
            for (const chain of chains.filter(({ doubles }) => position < doubles.length)) {
                layNext(chain, chains.filter((other) => other !== chain).flatMap((other) => laidOf(other).map((laid) => boundsOf(seenBy(chain.isTurnedAbout, laid)))));
            }
        }

        return chains;
    }

    const near = within(QUARTER);
    const chains = near.some(({ isStuck }) => isStuck) ? within(Infinity) : near;

    return chains.map((chain) => (chain.doubles.length ? laidOf(chain) : [seenBy(chain.isTurnedAbout, on(chain.ends[0], false).laid)]));
}
