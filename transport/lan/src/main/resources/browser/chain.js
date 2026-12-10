// How a chain of dominoes lies, in widths of one. The app's `Chain` has why each thing is as it is
export const REACH = 5.75;
const BETWEEN = .08;
const ROW = 2 + 2 * BETWEEN;

function chainedToTheRight(doubles) {
    let [end, row, way, turning] = [.5 + BETWEEN, 0, 1, false];

    return doubles.map((isDouble) => {
        const length = isDouble && !turning ? 1 : 2;

        if (turning || end * way + length + BETWEEN + 1 <= REACH) {
            const laid = { x: end + way * length / 2, y: row, turn: length === 1 ? 0 : -90 * way };

            turning = false;
            end += way * (length + BETWEEN);
            return laid;
        }

        const laid = { x: end + way / 2, y: row + (ROW - 1) / 2, turn: 0 };

        turning = true;
        end += way;
        row += ROW;
        way = -way;
        return laid;
    });
}

/** Where each domino of a pile has its middle, and how far it is turned clockwise. Of an empty one, where its first goes. */
export function chained({ pieces, place }) {
    const laid = chainedToTheRight(pieces.length ? pieces.map(({ first, second }) => first === second) : [false]);

    return place.direction === 'LEFT' ? laid.map(({ x, y, turn }) => ({ x: -x, y: -y, turn: turn + 180 })) : laid;
}
