// How a board goes from one look at it to another, all of it or a part of it to look at closely, as a camera zooms, as the app's Zoom.kt has it

export const ZOOM = 400;
const IN_AND_OUT = 'cubic-bezier(.65, 0, .35, 1)';

// How often it is measured on its way. In between, the browser has it go straight
const FRAMES = 20;

// Its way there, while it is on it
let going = [];

const cutOf = (board) => ['--near', '--past', '--x', '--y'].map((name) => board.style.getPropertyValue(name)).join();

/** What is to be done once `page` is as `fresh` is, for its board to zoom if another part of it is in sight. */
export function zooming(page, fresh) {
    const [was, is] = [page, fresh].map((main) => main.querySelector('.part > .board'));
    if (!was || !is || cutOf(was) === cutOf(is) || matchMedia('(prefers-reduced-motion: reduce)').matches) return () => {};

    const from = was.getBoundingClientRect();

    return () => {
        const board = page.querySelector('.part > .board');
        if (!board) return;

        going.forEach((each) => each.cancel());
        going = zoom(board, from);
    };
}

/** Has a `board` zoom to where it now lies from where it lay, `from`, after so many milliseconds. */
export function zoom(board, from, delay = 0) {
    const at = board.getBoundingClientRect();
    const timing = { duration: ZOOM, delay, easing: IN_AND_OUT, fill: 'backwards' };

    return [
        board.animate(Array.from({ length: FRAMES + 1 }, (_, frame) => ({ transformOrigin: '0 0', transform: seen(from, at, frame / FRAMES) })), timing),
        board.parentElement.animate({ clipPath: ['inset(0 round 6px)', 'inset(0 round 6px)'] }, { ...timing, easing: 'linear' }),
    ];
}

/** How a board that now lies `at` is seen `part` of the way from where it lay, about the one point that stays where it is, as many times larger or smaller with each step. */
function seen(from, at, part) {
    const grown = from.width / at.width;
    const isAsLarge = Math.abs(grown - 1) < .001;
    const scale = isAsLarge ? 1 : grown ** (1 - part);
    const [x, y] = ['x', 'y'].map((axis) => (isAsLarge ? (from[axis] - at[axis]) * (1 - part) : ((from[axis] - grown * at[axis]) / (1 - grown) - at[axis]) * (1 - scale)));

    return `translate(${x}px, ${y}px) scale(${scale})`;
}
