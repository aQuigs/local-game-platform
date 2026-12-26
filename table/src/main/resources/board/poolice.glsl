// The ice of a lake, printed on a cloth: pale and cloudy, with wide cracks, finer ones here and there between them, and bubbles caught in it

// How far a point is from the edge of the piece it is in, where everything is cut up into pieces of about one across, each around a point somewhere in a square of its own
float shard(vec2 p) {
    vec2 cell = floor(p);
    vec2 in_ = p - cell;
    vec2 nearest = vec2(9.0);
    for (int i = 0; i < 9; i++) {
        vec2 by = vec2(mod(float(i), 3.0), floor(float(i) / 3.0)) - 1.0;
        vec2 to = by + 0.15 + 0.7 * vec2(hash2(cell + by), hash2(cell + by + 17.3)) - in_;
        if (dot(to, to) < dot(nearest, nearest)) nearest = to;
    }
    float edge = 9.0;
    for (int i = 0; i < 25; i++) {
        vec2 by = vec2(mod(float(i), 5.0), floor(float(i) / 5.0)) - 2.0;
        vec2 to = by + 0.15 + 0.7 * vec2(hash2(cell + by), hash2(cell + by + 17.3)) - in_;
        vec2 across = to - nearest;
        if (dot(across, across) > 0.0001) edge = min(edge, dot(0.5 * (nearest + to), normalize(across)));
    }
    return edge;
}

float cloudy(vec2 p) { return noise(p) * 0.6 + noise(p * 2.3 + 5.0) * 0.4; }

vec3 bedAt(vec2 q) {
    vec3 dye = mix(FELT * 0.62, FELT * 1.25, cloudy(q * 3.0));
    float wide = 1.0 - smoothstep(0.002, 0.016, shard(q * 3.2 + 0.25 * cloudy(q * 9.0)));
    float fine = (1.0 - smoothstep(0.0, 0.022, shard(q * 8.0 + 3.0 + 0.3 * cloudy(q * 14.0)))) * smoothstep(0.45, 0.60, noise(q * 4.0));
    dye = mix(dye, vec3(0.74, 0.86, 0.91), max(0.75 * wide, 0.28 * fine));

    vec2 cell = floor(q * 26.0);
    float off = length(fract(q * 26.0) - 0.3 - 0.4 * vec2(hash2(cell), hash2(cell + 17.3))) / 26.0;
    float bubble = 1.0 - smoothstep(0.0005, 0.0020, abs(off - 0.003 - 0.007 * hash2(cell + 2.0)));
    return mix(dye, vec3(0.72, 0.86, 0.92), 0.5 * bubble * step(0.72, hash2(cell + 9.0)) * step(0.5, noise(q * 5.0 + 9.0)));
}
