// How a chain of dominoes lies, in widths of one. The app's `Chain` has why each thing is as it is
export const REACH = 5.75;
const BETWEEN = .08;
const LOWERED = .5 + BETWEEN;
const TWO = 3 + BETWEEN;
const QUARTER = (1 + BETWEEN) / 2;

const boundsOf = ({ x, y, turn }) => (turn ? { left: x - 1, right: x + 1, top: y - .5, bottom: y + .5 } : { left: x - .5, right: x + .5, top: y - 1, bottom: y + 1 });
const touch = (one, other) => Math.max(one.left - other.right, other.left - one.right, one.top - other.bottom, other.top - one.bottom) < BETWEEN / 2;

function chainedToTheRight(doubles, { start, back }) {
    const laid = [];
    let [end, row, way, isCorner] = [start, 0, 1, false];

    const least = () => (row > 0 && row < 2 ? Math.max(back, QUARTER) : back);

    function hasRoomForADoubleAfterNext() {
        const double = boundsOf({ x: end + way * (2 + BETWEEN + .5), y: row, turn: 0 });

        return double.left >= least() && double.right <= REACH && !laid.some((one) => touch(boundsOf(one), double));
    }

    doubles.forEach((isDouble, index) => {
        const goesOn = isDouble || hasRoomForADoubleAfterNext();

        if (isCorner || !goesOn && doubles[index - 1]) {
            const above = boundsOf(laid.at(-1));

            row = above.bottom + BETWEEN + (isDouble ? 1 : .5);
            if (way > 0 ? above.right - TWO >= least() : above.left + TWO <= REACH) way = -way;
            end = way > 0 ? above.left : above.right;
            isCorner = false;
        } else {
            isCorner = !goesOn;
        }

        const length = isDouble || isCorner ? 1 : 2;

        laid.push({ x: end + way * length / 2, y: isCorner ? row + LOWERED : row, turn: length === 1 ? 0 : -90 * way });
        end += way * (length + BETWEEN);
    });

    return laid;
}

function chainedDown(doubles) {
    const corner = { x: 0, y: 2 + BETWEEN, turn: 0 };
    const row = boundsOf(corner).bottom - .5;

    return [corner, ...chainedToTheRight(doubles.slice(1), { start: .5 + BETWEEN, back: -QUARTER }).map(({ x, y, turn }) => ({ x: -x, y: row + y, turn: -turn }))];
}

/** Whether a chain goes up or down from its middle, where each has a quarter of the table to itself. */
export const isUpright = ({ direction }) => direction === 'UP' || direction === 'DOWN';

/** Whether the domino in the middle lies across the chains on both sides of it, as the place for it does too. */
export const isAcross = (middle) => !middle || middle.first === middle.second;

/** Where each domino of a pile has its middle, and how far it is turned clockwise, from the one in the `middle` on, with a quarter of the table to itself if it is `amongFour`. Of an empty one, where its first goes. */
export function chained({ pieces, place }, middle, amongFour) {
    const doubles = pieces.length ? pieces.map(({ first, second }) => first === second) : [false];
    const laid = isUpright(place) ? chainedDown(doubles) : chainedToTheRight(doubles, { start: (isAcross(middle) ? .5 : 1) + BETWEEN, back: amongFour ? QUARTER : -REACH });

    return place.direction === 'LEFT' || place.direction === 'UP' ? laid.map(({ x, y, turn }) => ({ x: -x, y: -y, turn: turn + 180 })) : laid;
}
