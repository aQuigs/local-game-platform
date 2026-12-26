import { h } from './dom.js';
import { colored, live } from './live.js';

/** Letters shaded from their top down, with a dark edge, and narrower where they would take up more than the `most`, as the app's `FilmPen.gilt`. */
export function gilt(pen, words, x, y, size, { colors = ['#fffbd0', '#ffd83a', '#e07a00'], edge = '#4a1500', weight = 900, align = 'center', most, isSlanted = false } = {}) {
    if (size < 2) return;

    Object.assign(pen, { font: `${isSlanted ? 'italic ' : ''}${weight} ${size}px Jost`, textAlign: align, textBaseline: 'middle', lineJoin: 'round', lineWidth: size * .14, strokeStyle: edge });
    pen.fillStyle = colored(pen.createLinearGradient(0, y - size * .4, 0, y + size * .4), ...colors);
    pen.strokeText(words, x, y + size * .06, most);
    pen.fillText(words, x, y + size * .06, most);
}

/** Whether nothing on that `canvas` is to go on moving by itself, as in How to play. */
export const isStillWanted = (canvas) => matchMedia('(prefers-reduced-motion: reduce)').matches || Boolean(canvas.closest('.shows'));

/**
 * The screens of machines at `selector`, each a canvas that shows a prop as `read` has it from what is told of that, and is drawn only as something moves on it or it comes to show something else. `lookOf`
 * has of a prop how it is drawn: in pixels of a film so `wide` and `high`, each so many of the canvas's for a player's own and for a small one beside it, as `fine`, and with which `sheets`. `draw` draws it
 * after so many milliseconds, or `Infinity` once nothing moves, for as long as it `lasts`, and by a clock of its own while something `goesOn` by itself, every so many milliseconds or 0 for never.
 */
export function screens(selector, { read, lookOf, lasts, draw, goesOn = () => 0 }) {
    const { picture, put, redraw } = live(selector, () => {
        const all = [...document.querySelectorAll(selector)];
        for (const canvas of all) paint(canvas);
        if (all.some((canvas) => canvas.getAnimations().length || everyOf(canvas))) redraw();
    });

    // What each canvas is told, read again only once that changes, since it is asked for every frame, and what it shows, for one where nothing moves not to be drawn again
    const known = new WeakMap();
    let drawn = new WeakMap();
    // With another font, which `live` then draws anew
    document.fonts?.addEventListener('loading', () => document.fonts.ready.then(() => (drawn = new WeakMap())));

    function propOf(canvas) {
        const told = canvas.parentElement.dataset.prop;
        if (known.get(canvas)?.told !== told) known.set(canvas, { told, prop: read(JSON.parse(told)) });

        return known.get(canvas).prop;
    }

    const everyOf = (canvas) => (isStillWanted(canvas) ? 0 : goesOn(propOf(canvas)));

    function paint(canvas) {
        const [going] = canvas.getAnimations();
        const prop = propOf(canvas);
        const { wide, high, sheets } = lookOf(prop);
        const every = everyOf(canvas);
        const now = every && Math.floor(performance.now() / every) * every;
        const key = `${sheets.filter(picture).length} ${canvas.width} ${now} ${known.get(canvas).told}`;
        if (!going && drawn.get(canvas) === key) return;

        const pen = canvas.getContext('2d');
        pen.setTransform(canvas.width / wide, 0, 0, canvas.height / high, 0, 0);
        pen.clearRect(0, 0, wide, high);
        const millis = going ? going.effect.getComputedTiming().progress * lasts(prop) : Infinity;
        draw(pen, prop, millis, canvas, every ? now : going ? millis : 0);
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
