import { printed, programmed, uniformsOf } from './shader.js';

// Draws the parts of a solid thing on a table with WebGL, all as in the app's SolidPicture.kt, by the one shader they share: solid.glsl

const SHADOWS = 2048;
// Which units the print and the shadows are in, and how many bytes of the file a corner takes
const [PRINT, SHADE] = [0, 1];
const CORNER = 12;

/** A color as light has it, not a screen. */
export const linear = (color) => [16, 8, 0].map((by) => ((color >> by & 255) / 255) ** 2.2);

/** Where a part is that is told by a point of it, `[right, up, near]`, is leaned to the left there, tipped away and then turned `yaw` counterclockwise as seen from above, and is so `large`. */
export function placed([x, y, z, tip = 0, lean = 0], yaw = 0, large = 1) {
    const [ct, st, cl, sl, cy, sy] = [Math.cos(tip), -Math.sin(tip), Math.cos(lean), Math.sin(lean), Math.cos(yaw), Math.sin(yaw)];
    const way = (a, b, c) => [cy * a + sy * c, b, cy * c - sy * a, 0].map((each) => each * large);

    return [...way(cl, ct * sl, st * sl), ...way(-sl, ct * cl, st * cl), ...way(0, -st, ct), x, y, z, 1];
}

function setUp(gl, program, solid, print) {
    const uniforms = uniformsOf(gl, program, ['fine', 'dyes', 'place', 'seen', 'isShadow', 'eye', 'tint', 'over', 'shaded', 'print', 'shadows']);

    gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer());
    gl.bufferData(gl.ARRAY_BUFFER, new Uint8Array(solid.file, 0, solid.corners * CORNER), gl.STATIC_DRAW);
    gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, gl.createBuffer());
    gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, new Uint8Array(solid.file, solid.corners * CORNER), gl.STATIC_DRAW);
    for (const at of [0, 1]) gl.enableVertexAttribArray(at);
    gl.vertexAttribPointer(0, 4, gl.SHORT, false, CORNER, 0);
    gl.vertexAttribPointer(1, 3, gl.BYTE, true, CORNER, 8);

    gl.activeTexture(gl.TEXTURE0 + PRINT);
    printed(gl, print);
    const sharp = gl.getExtension('EXT_texture_filter_anisotropic');
    if (sharp) gl.texParameteri(gl.TEXTURE_2D, sharp.TEXTURE_MAX_ANISOTROPY_EXT, 8);

    const shadows = gl.createTexture();
    const cast = gl.createFramebuffer();
    gl.activeTexture(gl.TEXTURE0 + SHADE);
    gl.bindTexture(gl.TEXTURE_2D, shadows);
    gl.texStorage2D(gl.TEXTURE_2D, 1, gl.DEPTH_COMPONENT24, SHADOWS, SHADOWS);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_COMPARE_MODE, gl.COMPARE_REF_TO_TEXTURE);
    for (const way of [gl.TEXTURE_MIN_FILTER, gl.TEXTURE_MAG_FILTER]) gl.texParameteri(gl.TEXTURE_2D, way, gl.LINEAR);
    for (const way of [gl.TEXTURE_WRAP_S, gl.TEXTURE_WRAP_T]) gl.texParameteri(gl.TEXTURE_2D, way, gl.CLAMP_TO_EDGE);
    gl.bindFramebuffer(gl.FRAMEBUFFER, cast);
    gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.DEPTH_ATTACHMENT, gl.TEXTURE_2D, shadows, 0);

    gl.uniform1f(uniforms.fine, solid.fine);
    gl.uniform4fv(uniforms.dyes, solid.dyes.flatMap(([color, kind]) => [...linear(color), kind]));
    gl.uniform1i(uniforms.print, PRINT);
    gl.uniform1i(uniforms.shadows, SHADE);
    gl.enable(gl.DEPTH_TEST);
    gl.depthFunc(gl.LEQUAL);
    gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_ALPHA);

    // And what the shadows that are there were cast by
    return { uniforms, shadows, cast, casts: [] };
}

/**
 * Draws with `gl` what a `camera` sees of a `solid`, whose `file` has all its corners and then its triangles, and whose board looks as its `print`: `things`, each a part with where that is `placed`, what `tint` it has if its color is not its own, and
 * what it is all drawn `over` in, as red, green, blue and how much of it, if nothing of its own is to be seen. Those `before` everything else are in front of that wherever they are, and in no shadow.
 */
export function drawSolid(gl, solid, print, camera, things, before, redraw) {
    const made = programmed(gl, `#version 300 es\n#define CORNERS\n${solid.shader}`, `#version 300 es\n${solid.shader}`, (program) => setUp(gl, program, solid, print), redraw);

    const { uniforms, shadows, cast } = made;

    function put({ part, place, tint = [1, 1, 1], over = [0, 0, 0, 0] }) {
        const { from, count } = solid.parts[part];

        gl.uniformMatrix4fv(uniforms.place, false, place);
        gl.uniform3fv(uniforms.tint, tint);
        gl.uniform4fv(uniforms.over, over);
        (part === 'FELT' || over[3] ? gl.enable : gl.disable).call(gl, gl.BLEND);
        gl.drawElements(gl.TRIANGLES, count, gl.UNSIGNED_SHORT, 2 * from);
    }

    /** Has them seen as the sun does, which nothing is shaded by while that is drawn. */
    function shade(casting) {
        gl.bindTexture(gl.TEXTURE_2D, null);
        gl.bindFramebuffer(gl.FRAMEBUFFER, cast);
        gl.viewport(0, 0, SHADOWS, SHADOWS);
        gl.clear(gl.DEPTH_BUFFER_BIT);
        gl.uniform1i(uniforms.isShadow, 1);
        casting.forEach(put);
        made.casts = casting;

        gl.bindTexture(gl.TEXTURE_2D, shadows);
        gl.bindFramebuffer(gl.FRAMEBUFFER, null);
        gl.uniform1i(uniforms.isShadow, 0);
    }

    const casting = things.filter(({ part, over }) => part !== 'FELT' && !over);
    if (casting.length !== made.casts.length || casting.some(({ part, place }, at) => part !== made.casts[at].part || place.some((each, k) => each !== made.casts[at].place[k]))) shade(casting);

    gl.viewport(0, 0, gl.canvas.width, gl.canvas.height);
    gl.clearColor(0, 0, 0, 0);
    gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
    gl.uniformMatrix4fv(uniforms.seen, false, camera.matrix);
    gl.uniform3fv(uniforms.eye, camera.eye);
    gl.uniform1f(uniforms.shaded, 1);
    things.forEach(put);

    gl.clear(gl.DEPTH_BUFFER_BIT);
    gl.uniform1f(uniforms.shaded, 0);
    before.forEach(put);
}
