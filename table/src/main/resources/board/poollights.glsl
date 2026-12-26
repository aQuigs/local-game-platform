// The northern lights over a night sky, printed on a cloth: ribbons that hang in folds, sharp on one side and fading to violet on the other, among stars

vec3 bedAt(vec2 q) {
    vec3 dye = FELT * (0.5 + noise(q * 4.0));
    for (int i = 0; i < 4; i++) {
        float which = float(i);
        float off = q.x + 0.45 - 0.30 * which - 0.13 * sin(q.y * (2.4 + which * 0.5) + which * 2.1) - 0.05 * sin(q.y * 7.0 + which);
        float rays = 0.65 + 0.35 * noise(vec2(q.y * 38.0, which * 7.0));
        float bright = (off > 0.0 ? exp(-off * 9.0) : exp(off * 60.0)) * rays * (0.35 + 0.65 * noise(vec2(q.y * 1.7 + which * 4.0, 1.0)));
        dye += mix(vec3(0.015, 0.270, 0.128), vec3(0.150, 0.023, 0.255), clamp(off * 6.0 + 0.12 * which, 0.0, 1.0)) * bright;
    }

    // Each somewhere in a square of its own, in one of four
    vec2 cell = floor(q * 30.0);
    float star = length(fract(q * 30.0) - 0.2 - 0.6 * vec2(hash2(cell + 3.0), hash2(cell + 20.3))) / 30.0;
    return dye + vec3(0.6, 0.7, 0.9) * step(0.75, hash2(cell)) * (1.0 - smoothstep(0.0004, 0.0020, star));
}
