// The ice of a lake, printed on a cloth: pale and cloudy, with wide cracks, finer ones here and there between them, and bubbles caught in it

// How far a point is from the edge of the piece it is in, where everything is cut up into pieces of about one across, each around a point somewhere in a square of its own
float shard(vec2 p) {
    vec2 cell = floor(p);
    vec2 nearest = vec2(9.0);
    vec2 next = vec2(9.0);
    for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) {
        vec2 by = vec2(float(i), float(j)) - 1.0;
        vec2 to = by + strewn(cell + by, 0.7) - (p - cell);
        if (dot(to, to) < dot(nearest, nearest)) {
            next = nearest;
            nearest = to;
        } else if (dot(to, to) < dot(next, next)) {
            next = to;
        }
    }
    return dot(0.5 * (nearest + next), normalize(next - nearest));
}

float cloudy(vec2 p) { return noise(p) * 0.6 + noise(p * 2.3 + 5.0) * 0.4; }

vec3 clothAt(vec2 q) {
    vec3 dye = mix(CLOTH * 0.62, CLOTH * 1.25, cloudy(q * 3.0));
    float wide = 1.0 - smoothstep(0.002, 0.016, shard(q * 3.2 + 0.25 * cloudy(q * 9.0)));
    float fine = smoothstep(0.45, 0.60, noise(q * 4.0));
    if (fine > 0.0) fine *= 1.0 - smoothstep(0.0, 0.022, shard(q * 8.0 + 3.0 + 0.3 * cloudy(q * 14.0)));
    dye = mix(dye, vec3(0.74, 0.86, 0.91), max(0.75 * wide, 0.28 * fine));

    vec2 cell = floor(q * 26.0);
    float off = length(fract(q * 26.0) - strewn(cell, 0.4)) / 26.0;
    float bubble = 1.0 - smoothstep(0.0005, 0.0020, abs(off - 0.003 - 0.007 * hash2(cell + 2.0)));
    return mix(dye, vec3(0.72, 0.86, 0.92), 0.5 * bubble * step(0.72, hash2(cell + 9.0)) * step(0.5, noise(q * 5.0 + 9.0)));
}
