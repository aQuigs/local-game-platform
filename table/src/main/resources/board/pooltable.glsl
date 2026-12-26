// A pool table as it is seen, whatever its bed: that with the aiming line and what is called on it, its cushions, rails and pockets, and the room around it. It comes after
// pool.glsl and the files of its bed, which give what that is dyed at a point, with bedAt(), and how it is seen there, with bed().

// The line that the cue points along, and gold around the ball that is called
vec3 marked(vec3 seen, vec2 q, float pixel) {
    if (lines.x > 0.0) {
        vec2 way = aim.zw - aim.xy;
        float on = step(R, length(q - aim.xy)) * step(R, length(q - aim.zw));
        float ink = max(inked(stroke(q, aim.xy, aim.zw), 0.0011, pixel) * on * step(0.0001, dot(way, way)), inked(length(q - aim.zw) - R, 0.0011, pixel));
        seen = mix(seen, markedOn(seen, vec3(0.85), vec3(0.02)), ink * 0.75);
    }
    return mix(seen, markedOn(seen, GOLD, vec3(0.62, 0.14, 0.01)), ring(q, ringed[0], 0.0028, pixel) * 0.9);
}

// How wide a pixel that is so wide straight on is where a ray comes down to the table, taken over all its ways there
float pixelAt(vec3 ray, float wide) { return wide / sqrt(max(-ray.z, 0.05)); }

// What is met where there is neither ball nor cue: its color, and how far off it is
vec4 table(vec3 from, vec3 ray, float spread) {
    vec2 outer = vec2(HALF_WIDE, HALF_LONG) + RAIL;
    const vec3 WALL = vec3(0.010, 0.008, 0.007);
    if (ray.z > -0.001) return vec4(WALL, FAR);
    float t = (HIGH - from.z) / ray.z;
    vec3 p = from + ray * t;
    vec2 past = abs(p.xy) - outer;

    // Rounded at its corners
    if (length(max(past + 0.06, 0.0)) > 0.06) {
        // The side of the table, or the dark floor of the room
        vec2 sides = (-sign(ray.xy) * outer - from.xy) / ray.xy;
        float side = max(sides.x, sides.y);
        vec3 on = from + ray * side;
        if (side > 0.0 && on.z < HIGH && on.z > -0.14 && abs(on.x) < outer.x + 0.001 && abs(on.y) < outer.y + 0.001) {
            vec3 n = sides.x > sides.y ? vec3(-sign(ray.x), 0.0, 0.0) : vec3(0.0, -sign(ray.y), 0.0);
            return vec4(wooden(on.yz + on.xz, RAIL_DARK, RAIL_LIGHT) * 0.7 * (0.35 + 0.65 * smoothstep(-0.14, HIGH, on.z)), side);
        }
        float down = (FLOOR - from.z) / ray.z;
        if (down > 7.0) return vec4(WALL, down);
        vec2 q = (from + ray * down).xy;
        vec3 ground = wooden(q.yx * 0.35, vec3(0.016, 0.010, 0.007), vec3(0.030, 0.019, 0.012)) * (0.25 + 1.1 * exp(-dot(q, q) * 0.45)) * smoothstep(-0.35, 0.35, length(max(abs(q) - outer + 0.25, 0.0)));
        return vec4(mix(ground, WALL, smoothstep(3.0, 7.0, down)), down);
    }

    float pixel = pixelAt(ray, spread * t);
    float away = room(p.xy);
    vec2 q = abs(p.xy);
    vec3 pocket = hole(q);
    if (away <= 0.0) {
        float over = max(q.x - HALF_WIDE, q.y - HALF_LONG);
        float off = length(q - pocket.xy) - pocket.z;
        vec3 seen;
        if (off < 0.017 && over > 0.0) {
            // Leather around the pocket, rounded at its edges
            vec2 out_ = normalize(q - pocket.xy) * sign(p.xy);
            float lean = off / 0.0085 - 1.0;
            seen = polished(vec3(0.014, 0.012, 0.011), 0.03, 0.1, p, ray, normalize(vec3(out_ * lean * 0.8, 1.0)), vec2(1.0));
        } else if (over < DEEP) {
            // The cloth of a cushion, which falls off to its nose
            vec2 e = vec2(0.0008, 0.0);
            vec2 down = vec2(room(p.xy + e.xy) - room(p.xy - e.xy), room(p.xy + e.yx) - room(p.xy - e.yx)) / (2.0 * e.x);
            float nose = 1.0 - smoothstep(0.0, 0.011, -away);
            vec3 n = normalize(vec3(down * nose * 0.9, 1.0));
            seen = bedAt(p.xy) * 1.05 * (vec3(1.0, 0.95, 0.86) * shone(p, n) + 0.16) * (1.0 - 0.6 * smoothstep(DEEP - 0.004, DEEP, over));
        } else {
            vec2 along = q.x - HALF_WIDE > q.y - HALF_LONG ? p.xy : p.yx;
            vec3 dye = wooden(along, RAIL_DARK, RAIL_LIGHT);
            // Its sights, an eighth of the way along from one to the next
            float eighth = HALF_LONG / 4.0;
            vec2 sight = q.x - HALF_WIDE > q.y - HALF_LONG ? vec2(q.x - HALF_WIDE - 0.092, q.y - eighth * clamp(floor(q.y / eighth + 0.5), 1.0, 3.0)) : vec2(q.y - HALF_LONG - 0.092, q.x - eighth * floor(q.x / eighth + 0.5));
            float diamond = abs(sight.x) + abs(sight.y) * 0.55;
            float pearl = clamp((0.0085 - diamond) / pixel + 0.5, 0.0, 1.0);
            dye = mix(dye, SIGHTS * (0.85 + 0.3 * noise(p.xy * 260.0)), pearl);
            float rim = smoothstep(RAIL - 0.016, RAIL, max(over, length(max(past + 0.06, 0.0)) - 0.06 + RAIL));
            vec2 out_ = q.x - HALF_WIDE > q.y - HALF_LONG ? vec2(sign(p.x), 0.0) : vec2(0.0, sign(p.y));
            seen = polished(dye, 0.045, 0.25, p, ray, normalize(vec3(out_ * rim * 0.9, 1.0)), vec2(shaded(p).x, 1.0));
        }
        return vec4(mix(seen, GOLD, ring(p.xy, ringed[1], 0.0045, pixel)), t);
    }

    // Down past the edge of the cushions, to the cloth or to what stands around it
    float flat_ = length(ray.xy);
    float ends = -from.z / ray.z;
    for (int i = 0; i < 24; i++) {
        if (away < 0.0004 || t >= ends) break;
        t = min(t + max(away, 0.0004) / max(flat_, 0.0001), ends);
        away = room((from + ray * t).xy);
    }
    p = from + ray * t;
    q = abs(p.xy);
    pocket = hole(q);
    float in_ = pocket.z - length(q - pocket.xy);
    if (t >= ends && in_ <= 0.0) return vec4(marked(bed(p, ray, pixelAt(ray, spread * t)), p.xy, pixelAt(ray, spread * t)), t);

    if (t < ends && in_ < -0.002) {
        // The face of a cushion, which is cut back under its nose
        float up = clamp(p.z / HIGH, 0.0, 1.0);
        return vec4(FELT * mix(0.10, 0.85, smoothstep(0.45, 1.0, up)) * (0.35 + 0.65 * shone(p, vec3(0.0, 0.0, 1.0))), t);
    }

    // Into a pocket, whose lining is darker the deeper it is, up from the cloth too where its back is met over that
    vec2 center = pocket.xy * vec2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);
    vec2 off = p.xy - center;
    float a = max(dot(ray.xy, ray.xy), 0.000001);
    float b = dot(off, ray.xy);
    float h = max(b * b - a * (dot(off, off) - pocket.z * pocket.z), 0.0);
    float on = t + max((-b + sqrt(h)) / a, 0.0);
    float deep = HIGH - from.z - ray.z * on;
    return vec4(vec3(0.034, 0.029, 0.026) * exp(-max(deep, 0.0) * 34.0) + 0.0012, min(on, (-0.2 - from.z) / ray.z));
}

// What is seen at a point of the picture, in pixels from its upper left, and how much of it that covers
vec4 traced(vec2 point) {
    vec3 ray = rayTo(point);
    float spread = 1.0 / focal;
    vec4 seen = table(eye, ray, spread);
    vec4 stick = cue(eye, ray);
    if (stick.w < seen.w) seen = stick;

    vec4 ball = ballAlong(eye, ray, seen.w, vec2(0.0, spread));
    return exposed(ball.w < seen.w ? ball.xyz : seen.xyz);
}
