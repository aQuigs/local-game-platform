// A bed of cloth, dyed as bedAt() has it, with its nap

vec3 bed(vec3 p, vec3 ray, float pixel) {
    vec2 q = p.xy;
    float near = clamp(1.4 - pixel * 700.0, 0.0, 1.0);
    vec3 dye = bedAt(q) * (1.0 + 0.30 * (noise(q * 900.0) - 0.5) * near + 0.10 * (noise(q * 24.0) - 0.5));
    return litBed(spotted(dye, q, pixel), p, room(q));
}
