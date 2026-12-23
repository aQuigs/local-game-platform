import { on } from './laid.js';
import { LEATHER, PATCHES, SIZE } from './patches.js';

// The boards that shapes are laid on, as the app's `LayingBoard`: a change to one is a change to both. It imports only what needs no page, as laid.js does

const BOARDS = {
    tiling: {
        size: ({ size }) => size,
        has: ({ sets }, { set, shape }) => sets[set] && !sets[set].isOut && sets[set].left.includes(shape),
        laying: (tiling, piece) => ({
            ...tiling,
            sets: tiling.sets.map((set, at) => (at === piece.set ? { ...set, left: set.left.filter((shape) => shape !== piece.shape) } : set)),
            laid: [...tiling.laid ?? [], piece],
        }),
    },
    quilting: {
        size: () => SIZE,
        has: ({ turn, hasLeather, ring = [] }, { set, shape }) => turn != null && PATCHES[set]?.shape === shape && (set === LEATHER ? hasLeather : ring.includes(PATCHES[set].name)),
        laying({ hasLeather, ring = [], ...quilting }, piece) {
            const from = ring.indexOf(PATCHES[piece.set].name);

            return {
                ...quilting,
                // The neutral token goes to where the patch was
                ring: [...ring.slice(from + 1), ...ring.slice(0, Math.max(from, 0))],
                quilts: quilting.quilts.map((quilt, seat) => (seat === quilting.turn ? { ...quilt, buttons: quilt.buttons - PATCHES[piece.set].price, laid: [...quilt.laid ?? [], piece] } : quilt)),
            };
        },
    },
};

/** What a `board` is once `piece` has been laid on it. */
export const laying = (board, piece) => BOARDS[board?.type]?.laying(board, piece);

/** `piece` where it can be held over a `board`, no farther than onto it, if there is one left to lay. */
export function holding(board, piece) {
    const kind = BOARDS[board?.type];

    return kind?.has(board, piece) ? on(kind.size(board), piece) : undefined;
}
