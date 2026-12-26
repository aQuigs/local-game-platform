// The light at the bottom of moving water, from 0 to 1
float rippled(vec2 q) {
    // Far from its middle, where it does not repeat
    vec2 p = q * 9.0 - 250.0;
    vec2 bent = p;
    float sum = 1.0;
    for (int i = 0; i < 4; i++) {
        float t = 2.3 * (1.0 - 3.5 / float(i + 1));
        bent = p + vec2(cos(t - bent.x) + sin(t + bent.y), sin(t - bent.y) + cos(t + bent.x));
        sum += 1.0 / length(vec2(p.x / (sin(bent.x + t) / 0.005), p.y / (cos(bent.y + t) / 0.005)));
    }
    return clamp(pow(abs(1.17 - pow(sum / 4.0, 1.4)), 8.0), 0.0, 1.0);
}

vec3 clothAt(vec2 q) { return mix(CLOTH, vec3(0.12, 0.46, 0.50), rippled(q) * 0.6) * (0.9 + 0.2 * noise(q * 5.0)); }
