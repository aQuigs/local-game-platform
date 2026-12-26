// A bed of clear glass, after photos of a Nottage G-1: it mirrors the balls, and through it is seen the white steel that it lies on, over a floor of gray tiles

// Of the cushions, as the glass itself has none
vec3 bedAt(vec2 q) { return FELT; }

// How far a point is from the steel, by its place in the upper right quarter, or less than 0 on it: the rim, the beams under that, and the thin braces and feet far below
float rimAt(vec2 a) { return min(HALF_WIDE - a.x, HALF_LONG - a.y) - 0.05; }
float beamAt(vec2 a) {
    float slanted = min(stroke(a, vec2(0.0, 0.36), vec2(HALF_WIDE, HALF_LONG)) - 0.030, stroke(a, vec2(0.0, 0.36), vec2(HALF_WIDE, 0.02)) - 0.024);
    return min(slanted, max(a.x - 0.030, a.y - 0.38));
}
float braceAt(vec2 a) { return min(stroke(a, vec2(0.0), vec2(0.40, 0.80)) - 0.011, length(a - vec2(0.40, 0.80)) - 0.055); }

// What is seen past steel that is so far off, painted and round, in so much light
vec3 past(vec3 seen, float off, float light, float pixel) {
    return mix(seen, vec3(0.60, 0.62, 0.64) * light * (0.45 + 0.55 * sqrt(clamp(-off / 0.028, 0.0, 1.0))), clamp(0.5 - off / pixel, 0.0, 1.0));
}

// What is seen through the glass at a point of it
vec3 through(vec3 p, vec3 ray, float pixel) {
    // Bent as it goes in, and so far across for each meter down
    vec3 in_ = normalize(vec3(ray.xy * 0.66, ray.z));
    vec2 goes = in_.xy / -in_.z;

    const vec2 TILE = vec2(0.60, 0.30);
    vec2 floor_ = p.xy - goes * FLOOR;
    vec2 tile = floor(floor_ / TILE);
    vec2 grout = min(fract(floor_ / TILE), 1.0 - fract(floor_ / TILE)) * TILE;
    vec3 seen = vec3(0.060, 0.066, 0.074) * (0.75 + 0.5 * hash2(tile)) * (0.85 + 0.3 * noise(floor_ * 9.0));
    seen = mix(seen, vec3(0.018), inked(min(grout.x, grout.y), 0.004, pixel * 1.5)) * (0.35 + 0.9 * exp(-dot(floor_, floor_) * 0.5));

    seen = past(seen, braceAt(abs(p.xy + goes * 0.42)), 0.45, pixel);
    seen = past(seen, beamAt(abs(p.xy + goes * 0.16)), 0.75, pixel);
    return past(seen, rimAt(abs(p.xy + goes * 0.02)), 1.0, pixel) * vec3(0.86, 0.97, 0.95);
}

vec3 bed(vec3 p, vec3 ray, float pixel) {
    vec3 back = vec3(ray.xy, -ray.z);
    float grazing = pow(1.0 - max(-ray.z, 0.0), 3.0);
    vec4 ball = ballAlong(p, back, FAR, pixel);
    vec4 stick = cue(p, back);
    vec3 seen = through(p, ray, pixel);
    // Faint, as the glass is not all clear
    vec3 dust = litBed(spotted(vec3(0.0), p.xy, pixel), p, room(p.xy));

    if (min(ball.w, stick.w) < FAR) return dust + seen * 0.5 + (ball.w < stick.w ? ball.xyz : stick.xyz) * (0.55 + 0.30 * grazing);

    // The lamps far dimmer than they are, or they would hide what lies there
    vec3 over = mirrored(p, back, 0.02);
    return dust + seen + (min(over, 0.05) + over * 0.014) * (0.35 + 0.65 * grazing);
}
