// A bed of cloth, dyed as clothAt() has it, with its nap

vec3 bed(vec3 p, vec3 ray, float pixel) {
    vec2 q = p.xy;
    float near = clamp(1.4 - pixel * 700.0, 0.0, 1.0);
    vec3 dye = clothAt(q) * (1.0 + 0.30 * (noise(q * 900.0) - 0.5) * near + 0.10 * (noise(q * 24.0) - 0.5));

    // What stands around it keeps light from it
    vec2 light = shaded(p);
    float wall = room(q);
    light.y *= 0.45 + 0.55 * smoothstep(0.0, 0.045, wall);
    light.x *= 0.55 + 0.45 * smoothstep(0.0, 0.020, wall);
    return spotted(dye, q, pixel) * (vec3(1.0, 0.95, 0.86) * shone(p, vec3(0.0, 0.0, 1.0)) * light.x + vec3(0.16) * light.y);
}
