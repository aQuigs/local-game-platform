const made = new WeakMap();

/**
 * What `setUp` makes of a program of these two shaders for `gl`, once: made again after the browser has taken it away, as it may from a page in the
 * background, when the last `redraw` given is called, or once another is to be drawn there. One that names its version says how precise it is by itself.
 */
export function programmed(gl, vertex, fragment, setUp, redraw) {
    if (made.get(gl)?.fragment !== fragment) {
        const program = gl.createProgram();

        for (const [type, source] of [[gl.VERTEX_SHADER, vertex], [gl.FRAGMENT_SHADER, fragment.startsWith('#version') ? fragment : `precision highp float;\n${fragment}`]]) {
            const shader = gl.createShader(type);
            gl.shaderSource(shader, source);
            gl.compileShader(shader);
            gl.attachShader(program, shader);
        }
        gl.linkProgram(program);
        gl.useProgram(program);

        if (!made.has(gl)) {
            gl.canvas.addEventListener('webglcontextlost', (lost) => lost.preventDefault(), { once: true });
            gl.canvas.addEventListener('webglcontextrestored', () => {
                const { redraw } = made.get(gl);
                made.delete(gl);
                redraw();
            }, { once: true });
        }
        made.set(gl, Object.assign(setUp(program), { fragment }));
    }

    return Object.assign(made.get(gl), { redraw });
}

/** Where a `program` has the uniforms with these `names`. */
export const uniformsOf = (gl, program, names) => Object.fromEntries(names.map((name) => [name, gl.getUniformLocation(program, name)]));

/** Has the texture unit at hand hold a `picture`, smooth however small it is seen. */
export function printed(gl, picture) {
    gl.bindTexture(gl.TEXTURE_2D, gl.createTexture());
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGB, gl.RGB, gl.UNSIGNED_BYTE, picture);
    gl.generateMipmap(gl.TEXTURE_2D);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR_MIPMAP_LINEAR);
}

/**
 * What puts each uniform in a shader that covers all of `gl`'s viewport as `text` has it, each of which `takes` so many numbers for each thing it is a
 * list of, and what was last `drawn` with it, as `programmed` keeps it.
 */
export const painter = (gl, text, takes, redraw) => programmed(gl, 'attribute vec2 corner; void main() { gl_Position = vec4(corner, 0.0, 1.0); }', text, (program) => {
    gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer());
    gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 3, -1, -1, 3]), gl.STATIC_DRAW);
    gl.enableVertexAttribArray(gl.getAttribLocation(program, 'corner'));
    gl.vertexAttribPointer(gl.getAttribLocation(program, 'corner'), 2, gl.FLOAT, false, 0, 0);
    gl.enable(gl.BLEND);
    gl.blendFunc(gl.ONE, gl.ONE);

    return { put: Object.fromEntries(Object.entries(takes).map(([name, each]) => [name, gl[`uniform${each}fv`].bind(gl, gl.getUniformLocation(program, name))])) };
}, redraw);
