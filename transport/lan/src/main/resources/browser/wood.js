import { dot, minus } from './live.js';
import { programmed } from './shader.js';
import { LONG, WIDE } from './timber.js';

// Draws blocks of wood on a table, all as in the app's Wood.kt: boxes with photos of real ones on them, the shadow of them all on the table, and where one
// that is carried would come down. Here a depth buffer has what is in front hide what is behind, and the graphics chip puts every block in its place

const LIGHT = [-.3115, -.5191, .796];
const TABLE = [.36, .23, .15];
const SHADE = [.05, .02, .01];
const [SHADOW, UNDER, FAR, OVER] = [.42, .5, 900, .4];

// How many blocks there are, each of so many corners. After them come the table, and where one that is carried would come down
const [BLOCKS, BOX] = [54, 36];

// jenga.webp: how large it is, and where on it each kind of face is, by its left, top, width and height
const SHEET = [1024, 512];
const SIDES = [[4, 4, 500, 100], [516, 4, 500, 100]];
const WIDES = [[4, 112, 500, 150], [516, 112, 500, 150]];
const ENDS = Array.from({ length: 8 }, (_, at) => [4 + at % 6 * 170, 272 + Math.floor(at / 6) * 110, 160, 100]);

// The six faces of a block: which of its axes each looks along and to which side, and the two that its picture goes across and up by
const FACES = [[0, 1, 2, ENDS], [1, 0, 2, SIDES], [2, 0, 1, WIDES]].flatMap(([axis, across, up, pictures]) => [1, -1].map((side) => ({ axis, across, up, side, pictures })));
const CORNERS = [[-1, -1], [1, -1], [1, 1], [-1, 1]];
const TRIANGLES = [0, 1, 2, 0, 2, 3];

// A corner of the one with that number: from its middle, in half thicknesses upward, the way its face looks, and where on the picture it is and how light.
// Of each there is where its middle is with half its thickness, and how it is turned. Its shadow lies on the table where the light has it
const VERTEX = `
attribute vec3 corner;
attribute vec3 way;
attribute vec3 on;
attribute float number;
uniform vec4 places[${2 * (BLOCKS + 2)}];
uniform mat4 seen;
uniform float pointedAt;
uniform bool isShadow;
varying vec2 picture;
varying float lit;
varying vec2 place;
const vec3 LIGHT = vec3(${LIGHT});

vec3 turned(vec3 at, vec4 by) {
    return at + 2.0 * cross(by.xyz, cross(by.xyz, at) + by.w * at);
}

void main() {
    vec4 middle = places[2 * int(number)];
    vec4 turn = places[2 * int(number) + 1];
    vec3 at = middle.xyz + turned(vec3(corner.xy, corner.z * middle.w), turn);

    if (isShadow) at = vec3(at.xy - LIGHT.xy * max(at.z, 0.0) / LIGHT.z, 0.05);
    picture = on.xy;
    lit = (0.66 + 0.5 * max(0.0, dot(turned(way, turn), LIGHT))) * on.z * (number == pointedAt ? 1.14 : 1.0);
    place = at.xy;
    gl_Position = seen * vec4(at, 1.0);
}`;

// Wood as its photo has it, or where it has a tone of its own, that: darker toward the end of the table, which is not see-through
const PIXEL = `
uniform sampler2D sheet;
uniform vec4 tone;
varying vec2 picture;
varying float lit;
varying vec2 place;

void main() {
    if (tone.a == 0.0) gl_FragColor = vec4(texture2D(sheet, picture).rgb * lit * vec3(1.03, 0.93 + 0.07 * lit, 0.8 + 0.2 * lit), 1.0);
    else gl_FragColor = vec4(tone.a < 1.0 ? tone.rgb : tone.rgb * mix(1.12, 0.35, min(length(place) / 800.0, 1.0)), tone.a);
}`;

/** The way an axis of a block points. */
export const axisOf = ({ axes }, k) => [axes[3 * k], axes[3 * k + 1], axes[3 * k + 2]];

const middle = ({ x, y, z }) => [x, y, z];

/** The corners of a face of the block with this number. */
function faceOf(number, { axis, across, up, side, pictures }) {
    const kind = number * 7919 + axis * 131 + (side > 0 ? 17 : 0);
    const [left, top, wide, tall] = pictures[(kind >> 1) % pictures.length];
    // The name stays upright, to be read from either side, and any other picture may be turned over
    const [flipped, over] = pictures === SIDES ? [side > 0 ? -1 : 1, 1] : [kind & 8 ? 1 : -1, kind & 16 ? 1 : -1];
    const way = [0, 1, 2].map((k) => (k === axis ? side : 0));

    return TRIANGLES.flatMap((each) => {
        const [u, v] = CORNERS[each];
        const at = way.with(across, u).with(up, v);

        return [at[0] * LONG / 2, at[1] * WIDE / 2, at[2], ...way, (left + (u * flipped + 1) / 2 * wide) / SHEET[0], (top + (1 - v * over) / 2 * tall) / SHEET[1], .93 + number * 37 % 16 / 110, number];
    });
}

const flat = (number, x, y) => TRIANGLES.flatMap((each) => [CORNERS[each][0] * x, CORNERS[each][1] * y, 0, 0, 0, 1, 0, 0, 1, number]);

function setUp(gl, program, sheet) {
    const boxes = Array.from({ length: BLOCKS }, (_, number) => FACES.flatMap((face) => faceOf(number, face)));
    let from = 0;

    gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer());
    gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([...boxes.flat(), ...flat(BLOCKS, FAR, FAR), ...flat(BLOCKS + 1, LONG / 2, WIDE / 2)]), gl.STATIC_DRAW);
    for (const [name, size] of [['corner', 3], ['way', 3], ['on', 3], ['number', 1]]) {
        const place = gl.getAttribLocation(program, name);
        gl.enableVertexAttribArray(place);
        gl.vertexAttribPointer(place, size, gl.FLOAT, false, 40, from);
        from += 4 * size;
    }
    gl.bindTexture(gl.TEXTURE_2D, gl.createTexture());
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGB, gl.RGB, gl.UNSIGNED_BYTE, sheet);
    gl.generateMipmap(gl.TEXTURE_2D);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR_MIPMAP_LINEAR);
    for (const way of [gl.TEXTURE_WRAP_S, gl.TEXTURE_WRAP_T]) gl.texParameteri(gl.TEXTURE_2D, way, gl.CLAMP_TO_EDGE);
    gl.enable(gl.DEPTH_TEST);
    gl.depthFunc(gl.LEQUAL);
    gl.blendFunc(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA);
    gl.stencilOp(gl.KEEP, gl.KEEP, gl.INCR);
    gl.stencilFunc(gl.EQUAL, 0, 255);

    return Object.fromEntries(['places', 'seen', 'pointedAt', 'isShadow', 'tone'].map((name) => [name, gl.getUniformLocation(program, name)]));
}

/** Draws blocks with `gl` as a `camera` sees them, the one with the number `pointedAt` lighter, and if one is `carried` over the top, where that would come `down`, so high. */
export function drawWood(gl, sheet, camera, blocks, { pointedAt = -1, carried, down }, redraw) {
    const to = programmed(gl, VERTEX, PIXEL, (program) => setUp(gl, program, sheet), redraw);
    const placeOf = ({ half: [, , thick], qx, qy, qz, qw }, [x, y, z]) => [x, y, z, thick, qx, qy, qz, qw];
    const places = [...blocks.flatMap((block) => placeOf(block, middle(block))), 0, 0, 0, 0, 0, 0, 0, 1, ...(carried ? placeOf(carried, [carried.x, carried.y, down + OVER]) : [])];

    gl.viewport(0, 0, gl.canvas.width, gl.canvas.height);
    gl.depthMask(true);
    gl.clearColor(...TABLE.map((each) => each * .35), 1);
    gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT | gl.STENCIL_BUFFER_BIT);
    gl.uniform4fv(to.places, places);
    gl.uniformMatrix4fv(to.seen, false, camera.matrix);
    gl.uniform1f(to.pointedAt, pointedAt);

    function draw(from, count, tone, isShadow = false) {
        gl.uniform4fv(to.tone, tone);
        gl.uniform1i(to.isShadow, isShadow);
        (tone[3] % 1 ? gl.enable : gl.disable).call(gl, gl.BLEND);
        // It darkens the table once, however many blocks shade it there
        (isShadow ? gl.enable : gl.disable).call(gl, gl.STENCIL_TEST);
        gl.depthMask(tone[3] === 0);
        gl.drawArrays(gl.TRIANGLES, from, count);
    }

    draw(BLOCKS * BOX, 6, [...TABLE, 1]);
    draw(0, BLOCKS * BOX, [...SHADE, SHADOW], true);
    draw(0, BLOCKS * BOX, [0, 0, 0, 0]);
    if (carried) draw(BLOCKS * BOX + 6, 6, [...SHADE, UNDER]);
}

/** The block that is seen from an `eye` along a `way`, which of its axes the face there looks along, and where on it that is, from its middle along each. */
export function touched(blocks, eye, way) {
    let best;

    for (const block of blocks) {
        const [at, by] = [minus(eye, middle(block)), way].map((each) => [0, 1, 2].map((k) => dot(each, axisOf(block, k))));
        let [enters, leaves, face] = [-Infinity, Infinity, 0];

        for (let k = 0; k < 3; k++) {
            const [one, other] = [-1, 1].map((side) => (side * block.half[k] - at[k]) / by[k]);
            if (Math.min(one, other) > enters) [enters, face] = [Math.min(one, other), k];
            leaves = Math.min(leaves, Math.max(one, other));
        }
        if (enters < leaves && enters > 0 && !(enters >= best?.far)) best = { block: block.at, far: enters, face, grip: at.map((each, k) => each + by[k] * enters) };
    }

    return best;
}
