import { h } from './dom.js';
import { live } from './live.js';

/**
 * The screens of machines at `selector`, each a canvas that shows a prop as `read` has it from what is told of that, and is drawn only as something moves on it or it comes to show something else. `lookOf`
 * has of a prop how it is drawn: in pixels of a film so `wide` and `high`, each so many of the canvas's for a player's own and for a small one beside it, as `fine`, and with which `sheets`. `draw` draws it
 * after so many milliseconds, or `Infinity` once nothing moves, for as long as it `lasts`, or while it `goesOn` by itself.
 */
export function screens(selector, { read, lookOf, lasts, draw, goesOn = () => false }) {
    const { picture, put, redraw } = live(selector, () => {
        const all = [...document.querySelectorAll(selector)];
        for (const canvas of all) paint(canvas);
        if (all.some((canvas) => canvas.getAnimations().length || goesOn(canvas))) redraw();
    });

    // What each canvas is told, read again only once that changes, since it is asked for every frame, and what it shows, for one where nothing moves not to be drawn again
    const known = new WeakMap();
    const drawn = new WeakMap();

    function propOf(canvas) {
        const told = canvas.parentElement.dataset.prop;
        if (known.get(canvas)?.told !== told) known.set(canvas, { told, prop: read(JSON.parse(told)) });

        return known.get(canvas).prop;
    }

    function paint(canvas) {
        const [going] = canvas.getAnimations();
        const prop = propOf(canvas);
        const { wide, high, sheets } = lookOf(prop);
        const key = `${sheets.filter(picture).length} ${canvas.width} ${known.get(canvas).told}`;
        if (!going && !goesOn(canvas) && drawn.get(canvas) === key) return;

        const pen = canvas.getContext('2d');
        pen.setTransform(canvas.width / wide, 0, 0, canvas.height / high, 0, 0);
        pen.clearRect(0, 0, wide, high);
        draw(pen, prop, going ? going.effect.getComputedTiming().progress * lasts(prop) : Infinity, canvas);
        drawn.set(canvas, going ? undefined : key);
    }

    return {
        put,
        propOf,

        /** Draws that `canvas` again, though it shows the same. */
        again(canvas) {
            drawn.delete(canvas);
            redraw();
        },

        /** The canvas of a prop as it is told, on which nothing moves until it is `going`. */
        screen(told) {
            redraw();
            const prop = read(told);
            const { wide, high, fine } = lookOf(prop);

            return h('canvas', { width: Math.round(wide * fine[prop.isAside ? 1 : 0]), height: Math.round(high * fine[prop.isAside ? 1 : 0]) });
        },

        /** Has what is on that `canvas` go, for as long as an animation of it lasts that shows nothing itself. */
        going(canvas) {
            for (const each of canvas.getAnimations()) each.cancel();
            canvas.animate([], { duration: lasts(propOf(canvas)) });
            redraw();
        },
    };
}
