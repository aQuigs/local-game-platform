// The nearest disk on the way from the eye, if there is one before so far off: its color, how far it is, and how much of the pixel it covers
vec4 disk(vec3 from, vec3 ray, float before, float spread) {
    // Where on the nearest so far it is met, as that is made, and how far off, how that is turned, and whose it is
    vec4 met = vec4(0.0, 0.0, 0.0, FAR);
    vec4 lies = vec4(0.0, 0.0, 0.0, 1.0);
    float side = 0.0;
    float reach = length(vec2(R, TALL / 2.0));
    for (int i = 0; i < DISKS; i++) {
        if (at[i].z < NONE) break;
        vec3 up = turned(turn[i], vec3(0.0, 0.0, 1.0));
        vec3 to = at[i].xyz + up * (TALL / 2.0) - from;
        float along = dot(to, ray);
        if (along < 0.0 || along - reach > min(before, met.w) || dot(to, to) - along * along > reach * reach) continue;

        // Walked up to from where the ball around it begins, as it is made
        vec3 start = unturned(turn[i], from - at[i].xyz);
        vec3 way = unturned(turn[i], ray);
        float t = along - reach;
        float near = FAR;
        for (int j = 0; j < 28; j++) {
            vec3 p = start + way * t;
            near = profile(vec2(length(p.xy), p.z));
            if (near < 0.00006 || t > along + reach) break;
            t += near * 0.97;
        }
        if (near > 0.0004 || t > along + reach || t > min(before, met.w)) continue;

        met = vec4(start + way * t, t);
        lies = turn[i];
        side = at[i].w;
    }
    if (met.w >= FAR) return met;

    // Only the nearest is lit, and after the loop, since Android 14 and 15 refuse a shader that is too long with its loops written out
    vec3 p = met.xyz;
    float r = max(length(p.xy), 0.00001);
    vec2 e = vec2(0.0003, 0.0);
    vec2 slope = vec2(profile(vec2(r, p.z) + e.xy) - profile(vec2(r, p.z) - e.xy), profile(vec2(r, p.z) + e.yx) - profile(vec2(r, p.z) - e.yx));
    vec3 n = normalize(vec3(p.xy / r * slope.x, slope.y));
    Stuff stuff = stuffOf(p, n, side, spread * met.w * 1.3);
    // Darker the nearer it is to what it stands on
    float open = 0.55 + 0.45 * smoothstep(0.0, TALL * 0.7, p.z + 0.3 * TALL * max(n.z, 0.0));
    return vec4(lit(stuff, ray, turned(lies, n), 1.0, open), met.w);
}

// What is seen at a point of the picture, in pixels from its upper left, and how much of it that covers
vec4 traced(vec2 point) {
    vec3 ray = normalize(forward * focal + right * (point.x - middle.x) + upward * (middle.y - point.y));
    float spread = 1.0 / focal;
    vec4 seen = isBare > 0.0 ? vec4(0.0, 0.0, 0.0, FAR) : bed(eye, ray, spread);
    vec4 found = disk(eye, ray, seen.w, spread);
    if (isBare > 0.0 && found.w >= FAR) return vec4(0.0);

    vec3 color = found.w < seen.w ? found.xyz : seen.xyz;
    color = color * (1.0 + color * 0.10) / (1.0 + color * 0.38);
    return vec4(pow(clamp(color * 1.25, 0.0, 1.0), vec3(1.0 / 2.2)), 1.0);
}
