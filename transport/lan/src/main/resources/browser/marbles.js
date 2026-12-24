import { SHADER } from './glass.js';
import { times } from './live.js';
import { painter } from './shader.js';
import { spinsOf, turnOf, turned } from './spin.js';

// All as in the app's MarblePicture.kt

const FRAME = 1 / 60;
const AXES = [[1, 0, 0], [0, 1, 0], [0, 0, 1]];

// How many of them are drawn side by side, and what each uniform takes
const ABREAST = 8;
const TAKES = { axes: 3, blur: 3, glass: 3, inks: 3, isClear: 1, middle: 2, pixels: 1 };

const MAIN = `
uniform vec2 middle;
uniform float pixels;

void main() {
    gl_FragColor = marble((gl_FragCoord.xy - middle) / pixels, pixels);
}
`;

let canvas;

/** Of the `looks` of a game's marbles by their make, those of the make that the host likes. */
export const made = (looks) => looks[document.documentElement.dataset.marbles] ?? looks.CLASSIC;

/**
 * Draws glass marbles, however they are turned, with the shader that the app has too, all at once for the sake of a slow device: each looks as its `look`
 * has it, as its host has `spun` it, in a picture where it is `radius` pixels, and `seen` is how a way in its game shows there: to the right, up and toward
 * the eye. Gives what puts one of them on a picture that `pen` draws, with its middle there. A browser without WebGL shows a disk of its color.
 * `redraw` draws them again once the browser gives back what it took away.
 */
export function marblesDrawn(all, redraw) {
    canvas ??= document.createElement('canvas');
    const gl = canvas.getContext('webgl');
    if (!gl || gl.isContextLost()) {
        return (pen, { look: { glass, inks, isClear }, radius }, [x, y], scale = 1) => {
            pen.fillStyle = `rgb(${times(isClear ? inks : glass, 255).slice(0, 3).join(' ')})`;
            pen.beginPath();
            pen.arc(x, y, radius * scale, 0, 2 * Math.PI);
            pen.fill();
        };
    }

    const cell = Math.ceil(2 * Math.max(...all.map(({ radius }) => radius), 1)) + 2;
    const cornerOf = (index) => [index % ABREAST * cell, Math.floor(index / ABREAST) * cell];

    const { put } = painter(gl, SHADER + MAIN, TAKES, redraw);
    const [wide, high] = [ABREAST * cell, Math.ceil(all.length / ABREAST) * cell];
    // Only ever larger, since a canvas made anew each frame is slow
    if (canvas.width < wide || canvas.height < high) Object.assign(canvas, { width: Math.max(canvas.width, wide), height: Math.max(canvas.height, high) });

    gl.clear(gl.COLOR_BUFFER_BIT);
    all.forEach(({ look: { glass, inks, isClear }, spun, radius, seen }, index) => {
        const [left, top] = cornerOf(index);
        const turn = turnOf(spun);
        const bottom = canvas.height - top - cell;

        gl.viewport(left, bottom, cell, cell);
        put.axes(AXES.flatMap((axis) => seen(turned(turn, axis))));
        put.blur(seen(times(spinsOf(spun), FRAME)));
        put.glass(glass);
        put.inks(inks);
        put.isClear([isClear ? 1 : 0]);
        put.middle([left + cell / 2, bottom + cell / 2]);
        put.pixels([radius]);
        gl.drawArrays(gl.TRIANGLES, 0, 3);
    });

    return (pen, marble, [x, y], scale = 1) => pen.drawImage(canvas, ...cornerOf(all.indexOf(marble)), cell, cell, x - cell / 2 * scale, y - cell / 2 * scale, cell * scale, cell * scale);
}
