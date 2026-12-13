// How long what is in a pile that is live takes to get to where it is now, as in the app's Whole.kt
const GLIDE = 66;

export const mix = (a, b, by) => a.map((each, at) => each + (b[at] - each) * by);

/** What `paint` draws by itself on the canvas at `selector`, on its way to where it is now from wherever it was, as `between` has it. */
export function live(selector, paint, between) {
    const pictures = {};
    let from;
    let to;
    let since = 0;
    let isDue = false;

    const passed = () => Math.min((performance.now() - since) / GLIDE, 1);

    function draw() {
        isDue = false;
        const pen = document.querySelector(selector)?.getContext('2d');
        if (!pen) return;

        paint(pen, between(from, to, passed()));
        if (passed() < 1) redraw();
    }

    function redraw() {
        if (!isDue) requestAnimationFrame(draw);
        isDue = true;
    }

    return {
        redraw,

        /** A picture once it has been read, when all is drawn again. */
        picture(name) {
            pictures[name] ??= Object.assign(new Image(), { src: `${name}.webp`, onload: redraw });

            return pictures[name].complete && pictures[name].naturalWidth ? pictures[name] : undefined;
        },

        glide(now) {
            if (JSON.stringify(now) !== JSON.stringify(to)) [from, to, since] = [to ? between(from, to, passed()) : now, now, performance.now()];
            redraw();
        },
    };
}
