// How a chain of dominoes lies, in widths of one. The app's `Chain` has why each thing is as it is
export const REACH = 5.75;
const BETWEEN = .08;
const LOWERED = .5 + BETWEEN;

const boundsOf = ({ x, y, turn }) => (turn ? { left: x - 1, right: x + 1, top: y - .5, bottom: y + .5 } : { left: x - .5, right: x + .5, top: y - 1, bottom: y + 1 });
const touch = (one, other) => Math.max(one.left - other.right, other.left - one.right, one.top - other.bottom, other.top - one.bottom) < BETWEEN / 2;

function chainedToTheRight(doubles, start) {
    const laid = [];
    let [end, row, way, isCorner] = [start, 0, 1, false];

    function hasRoomForADoubleAfterNext() {
        const double = boundsOf({ x: end + way * (2 + BETWEEN + .5), y: row, turn: 0 });
        const back = row > 0 && row < 2 ? (1 + BETWEEN) / 2 : -REACH;

        return double.left >= back && double.right <= REACH && !laid.some((one) => touch(boundsOf(one), double));
    }

    doubles.forEach((isDouble, index) => {
        const goesOn = isDouble || hasRoomForADoubleAfterNext();

        if (isCorner || !goesOn && doubles[index - 1]) {
            const above = boundsOf(laid.at(-1));

            end = way > 0 ? above.right : above.left;
            row = above.bottom + BETWEEN + (isDouble ? 1 : .5);
            way = -way;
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

/** Whether the domino in the middle lies across the chains on both sides of it, as the place for it does too. */
export const isAcross = (middle) => !middle || middle.first === middle.second;

/** Where each domino of a pile has its middle, and how far it is turned clockwise, beside the one in the `middle`. Of an empty one, where its first goes. */
export function chained({ pieces, place }, middle) {
    const laid = chainedToTheRight(pieces.length ? pieces.map(({ first, second }) => first === second) : [false], (isAcross(middle) ? .5 : 1) + BETWEEN);

    return place.direction === 'LEFT' ? laid.map(({ x, y, turn }) => ({ x: -x, y: -y, turn: turn + 180 })) : laid;
}
