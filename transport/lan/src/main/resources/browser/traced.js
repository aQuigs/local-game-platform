import { painter } from './shader.js';
import { turnOf } from './spin.js';

// All as in the app's TracedPicture.kt, which says why

/** How many numbers each uniform of the camera takes, which traced.glsl has. */
export const SEES = { eye: 3, forward: 3, right: 3, upward: 3, focal: 1, middle: 2 };

/** Those of a camera. */
export const uniformsOf = ({ eye, forward, right, upward, focal, middle }) => ({ eye, forward, right, upward, focal: [focal], middle });

/** How each of so many `things` is turned, as a shader has a quaternion, from the host's, which leads with how far it is turned. */
export const turnsOf = (things, many) => Array.from({ length: many }, (_, index) => {
    const [w, ...axis] = turnOf(things[index] ?? {});
    return [...axis, w];
}).flat();

const [SETTLED, MOVING, SLOWLY, LATE] = [100, .7, .45, 6];
// How many pixels wide a picture is drawn at the most
const FINEST = 1600;

/** The pixels that `[left, top, wide, high]` covers, by its edges, so that areas side by side leave no gap. */
export function pixelsOf([left, top, wide, high]) {
    const [west, north, east, south] = [left, top, left + wide, top + high].map(Math.round);

    return [west, north, east - west, south - north];
}

const MAIN = `
uniform vec3 frame;
uniform float scale;
uniform vec2 shift;
uniform float share;

void main() { gl_FragColor = traced((vec2(gl_FragCoord.x, frame.z - gl_FragCoord.y) - frame.xy + shift) * scale) * share; }
`;

const SHIFTS = [[-.25, -.25], [.25, -.25], [-.25, .25], [.25, .25]];

/**
 * Draws in a canvas what a shader that the app has too traces for each point of a picture, with its traced(), as the app's `TracedPicture`: smoothly once nothing
 * in it moves, or in a frame's time while something does, with less detail, and only once something has changed, since that is a lot of work. `redraw` draws it again,
 * and the canvas is so large until it is first drawn.
 */
export function tracing(redraw, size = [1, 1]) {
    let [detail, drawnAt, movedAt, late] = [MOVING, 0, 0, 0];

    return {
        /** How large the canvas was made last, as `[wide, high]`, for whatever makes it anew. */
        get size() {
            return size;
        },

        /** Sizes `canvas`, `tall` times as high as it is wide, for whether something in it `isMoving`, and says as `[wide, high, isStill]`. */
        sized(canvas, isMoving, tall) {
            const now = performance.now();
            const gap = now - drawnAt;

            if (isMoving) movedAt = now;
            drawnAt = now;
            const isStill = now - movedAt >= SETTLED;
            if (movedAt === now) redraw();
            else if (!isStill) setTimeout(redraw, SETTLED);
            late = !isStill && gap > 24 && gap < 200 ? late + 1 : 0;
            if (late > LATE) detail = SLOWLY;

            const fine = Math.min(Math.round(canvas.clientWidth * devicePixelRatio), FINEST);
            const wide = isStill ? fine : Math.round(fine * detail);
            const high = Math.round(wide * tall);
            if (canvas.width !== wide || canvas.height !== high) [canvas.width, canvas.height] = size = [wide, high];

            return [wide, high, isStill];
        },

        /**
         * Draws `shader` in each of `areas`, `[[left, top, wide, high], uniforms]` in pixels of the canvas from its upper left, with the uniforms it `takes`, as so
         * many `units` wide, or else as many as it has pixels, and says whether anything was drawn.
         */
        paint(gl, shader, takes, areas, isStill, units) {
            const by = painter(gl, shader + MAIN, { ...takes, frame: 3, scale: 1, shift: 2, share: 1 }, redraw);
            const all = JSON.stringify([areas, isStill]);
            if (all === by.drawn) return false;

            by.drawn = all;
            const high = gl.canvas.height;
            gl.enable(gl.SCISSOR_TEST);
            for (const [area, uniforms] of areas) {
                const [left, top, across] = area;
                const [west, north, ...large] = pixelsOf(area);
                const box = [west, high - north - large[1], ...large];
                gl.viewport(...box);
                gl.scissor(...box);
                gl.clearColor(0, 0, 0, 0);
                gl.clear(gl.COLOR_BUFFER_BIT);
                for (const [name, values] of Object.entries(uniforms)) by.put[name](values);
                by.put.frame([left, top, high]);
                by.put.scale([units ? units / across : 1]);
                by.put.share([isStill ? .25 : 1]);
                for (const shift of isStill ? SHIFTS : [[0, 0]]) {
                    by.put.shift(shift);
                    gl.drawArrays(gl.TRIANGLES, 0, 3);
                }
            }
            gl.disable(gl.SCISSOR_TEST);

            return true;
        },
    };
}
