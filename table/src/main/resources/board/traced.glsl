// What the pictures traced for each of their points have in common, whatever is in them: the camera, and what surfaces are drawn with. It comes before the file of the
// picture itself, as lane.glsl, in what GLSL and Android's AGSL have in common, and all is in meters: to the right, away and up.

// The camera: where it is, which way it looks, with what is one meter off to the right and up there, how many pixels wide that is, and where in the picture it looks
uniform vec3 eye;
uniform vec3 forward;
uniform vec3 right;
uniform vec3 upward;
uniform float focal;
uniform vec2 middle;

const float FAR = 1000.0;

// The way from the camera to a point of the picture, in pixels from its upper left, one long
vec3 rayTo(vec2 point) { return normalize(forward * focal + right * (point.x - middle.x) + upward * (middle.y - point.y)); }

// What is seen so bright, as a screen shows it
vec4 exposed(vec3 color) { return vec4(pow(clamp(1.25 * color * (1.0 + color * 0.10) / (1.0 + color * 0.38), 0.0, 1.0), vec3(1.0 / 2.2)), 1.0); }

vec3 turned(vec4 q, vec3 v) { return v + 2.0 * cross(q.xyz, cross(q.xyz, v) + q.w * v); }
vec3 unturned(vec4 q, vec3 v) { return v + 2.0 * cross(q.xyz, cross(q.xyz, v) - q.w * v); }

float hash(float n) { return fract(sin(n * 127.1) * 43758.5453); }
float hash2(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }

// A point in a square of its own, one across, somewhere in the middle of it that is so wide
vec2 strewn(vec2 cell, float wide) { return 0.5 + wide * (vec2(hash2(cell), hash2(cell + 17.3)) - 0.5); }

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = p - i;
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash2(i), hash2(i + vec2(1.0, 0.0)), f.x), mix(hash2(i + vec2(0.0, 1.0)), hash2(i + vec2(1.0, 1.0)), f.x), f.y);
}

// How much of a pixel so wide lies within so far of a line that is so far off
float inked(float off, float wide, float pixel) { return clamp((wide - abs(off)) / pixel + 0.5, 0.0, 1.0); }

float stroke(vec2 p, vec2 a, vec2 b) {
    vec2 along = b - a;
    return length(p - a - along * clamp(dot(p - a, along) / dot(along, along), 0.0, 1.0));
}

// How far from an arc around the origin, from one way to another so much farther counterclockwise
float arc(vec2 p, float r, float from, float sweep) {
    float past = mod(atan(p.y, p.x) - from, 6.28318);
    if (past < sweep) return abs(length(p) - r);
    return min(length(p - r * vec2(cos(from), sin(from))), length(p - r * vec2(cos(from + sweep), sin(from + sweep))));
}

const float LETTER_O = 10.0;
const float LETTER_F = 11.0;

// The middle of the strokes of a painted digit, or a letter O or F, one high, about its middle
float glyph(vec2 p, float which) {
    if (which == 0.0) return abs(stroke(p, vec2(0.0, -0.2), vec2(0.0, 0.2)) - 0.3);
    if (which == 1.0) return min(stroke(p, vec2(0.04, -0.5), vec2(0.04, 0.5)), stroke(p, vec2(0.04, 0.5), vec2(-0.16, 0.36)));
    if (which == 2.0) return min(arc(p - vec2(0.0, 0.22), 0.28, -0.70, 3.70), min(stroke(p, vec2(0.214, 0.04), vec2(-0.28, -0.5)), stroke(p, vec2(-0.28, -0.5), vec2(0.30, -0.5))));
    if (which == 3.0) return min(arc(p - vec2(-0.02, 0.255), 0.245, -1.57, 4.2), arc(p - vec2(-0.02, -0.235), 0.265, -2.60, 4.17));
    if (which == 4.0) return min(stroke(p, vec2(0.12, -0.5), vec2(0.12, 0.5)), min(stroke(p, vec2(0.12, 0.5), vec2(-0.3, -0.17)), stroke(p, vec2(-0.3, -0.17), vec2(0.32, -0.17))));
    if (which == 5.0) return min(arc(p - vec2(-0.02, -0.19), 0.31, -2.5, 4.75), min(stroke(p, vec2(-0.21, 0.06), vec2(-0.17, 0.5)), stroke(p, vec2(-0.17, 0.5), vec2(0.26, 0.5))));
    if (which == 6.0) return min(abs(length(p - vec2(0.0, -0.21)) - 0.29), stroke(p, vec2(-0.265, -0.09), vec2(0.1, 0.5)));
    if (which == 9.0) return min(abs(length(p - vec2(0.0, 0.21)) - 0.29), stroke(p, vec2(0.265, 0.09), vec2(-0.1, -0.5)));
    if (which == 7.0) return min(stroke(p, vec2(-0.28, 0.5), vec2(0.30, 0.5)), stroke(p, vec2(0.30, 0.5), vec2(-0.06, -0.5)));
    if (which == 8.0) return min(abs(length(p - vec2(0.0, 0.26)) - 0.21), abs(length(p - vec2(0.0, -0.22)) - 0.27));
    if (which == LETTER_O) return abs(stroke(p, vec2(0.0, -0.08), vec2(0.0, 0.08)) - 0.42);
    return min(stroke(p, vec2(-0.24, -0.5), vec2(-0.24, 0.5)), min(stroke(p, vec2(-0.24, 0.5), vec2(0.30, 0.5)), stroke(p, vec2(-0.24, 0.04), vec2(0.20, 0.04))));
}

// How much of a pixel the paint of the glyph [which] covers, so [high] and centered [at], with strokes so much of that wide
float lettered(vec2 q, vec2 at, float high, float which, float weight, float pixel) {
    vec2 p = (q - at) / high;
    if (abs(p.x) > 0.7 || abs(p.y) > 0.7) return 0.0;
    return inked(glyph(p, which) * high, weight * high, pixel);
}
