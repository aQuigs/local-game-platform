// A pool table with its balls and cue, after photos of real ones: rails with sights let into them, pockets lined with black leather, and three lamps in a row over it.
// All is in meters from the middle of the table: to the right, up it as it is seen from above, and up from the bed. The sizes that the rules go by and the colors of
// its make come before it, as PoolTable and PoolMake have them. It comes after traced.glsl, and before the two files that its make adds: a print and a bed.

// Where the middle of each ball is, with its number, or less than 0 for one that is not there, and how it is turned, as a quaternion
uniform vec4 at[16];
uniform vec4 turn[16];
// Where the tip of the cue is, with a w below 0 for no cue, and which way its butt is from there, one long
uniform vec4 tip;
uniform vec3 butt;
// From where to where the cue ball would go, and whether that is shown, and the line that a break is shot from behind
uniform vec4 aim;
uniform vec2 lines;
// The ball that is called and its pocket, each by where it is and how far around that it is ringed, or 0 for none
uniform vec3 ringed[2];

// How high the rails are, how wide with their cushions, and how high the lamps hang
const float HIGH = 0.039;
const float RAIL = 0.133;
const float HANGS = 0.86;
const float FLOOR = -0.78;
const float CUE = 1.47;

const vec3 GOLD = vec3(1.0, 0.62, 0.10);

// How the cloth of the bed and of the cushions is dyed at a point of the table, which the print says
vec3 clothAt(vec2 q);

// What is seen at a point of the bed without what is called or aimed at, which the bed says
vec3 bed(vec3 p, vec3 ray, float pixel);

vec3 lampAt(float i) { return vec3(0.0, (i - 1.0) * 0.62, HANGS); }

// The middle of the hole nearest a point of the upper right quarter, and how far it reaches
vec3 hole(vec2 q) { return q.y > HALF_LONG / 2.0 ? vec3(CORNER_X, CORNER_Y, CORNER_HOLE) : vec3(SIDE_X, 0.0, SIDE_HOLE); }

// How far a point there is from what stands around the cloth, or less than 0 within that: the cushions, and the backs of the pockets
float room(vec2 p) {
    vec2 q = abs(p);
    float mouth = CORNER_MOUTH * 0.70711;
    float right_ = max(HALF_WIDE - q.x, max(dot(q - vec2(HALF_WIDE, HALF_LONG - mouth), vec2(-CORNER_FACE.x, CORNER_FACE.y)), dot(q - vec2(HALF_WIDE, SIDE_MOUTH / 2.0), -SIDE_FACE)));
    float top = max(HALF_LONG - q.y, dot(q - vec2(HALF_WIDE - mouth, HALF_LONG), CORNER_FACE.yx * vec2(1.0, -1.0)));
    vec3 pocket = hole(q);
    vec2 out_ = q.y > HALF_LONG / 2.0 ? vec2(0.70711) : vec2(1.0, 0.0);
    return min(min(right_, top), max(pocket.z - length(q - pocket.xy), dot(pocket.xy - q, out_)));
}

// What a point of the table is lit by: how much light the balls and the cue let through to it from the lamps, and how open it is to all else
vec2 shaded(vec3 p) {
    float dark = 0.0;
    float open = 1.0;
    for (int i = 0; i < 16; i++) {
        vec3 to = at[i].xyz - p;
        float off = dot(to, to);
        // Nested, as some graphics chips take far longer to skip a turn
        if (at[i].w >= 0.0 && off <= 0.09 && at[i].z >= 0.0) {
            open *= 1.0 - clamp(to.z * R * R / (off * sqrt(off)), 0.0, 1.0);
            for (int j = 0; j < 3; j++) {
                vec3 light = lampAt(float(j)) - p;
                float along = dot(to, light) / dot(light, light);
                float soft = 0.004 + 0.13 * sqrt(off);
                dark += (1.0 - smoothstep(R - soft, R + soft, length(to - light * along))) * step(0.0, along) / 3.0;
            }
        }
    }
    if (tip.w >= 0.0) {
        float along = clamp(dot(p.xy - tip.xy, butt.xy) / dot(butt.xy, butt.xy), 0.0, CUE);
        vec3 on = tip.xyz + butt * along;
        float soft = 0.006 + 0.35 * max(on.z - p.z, 0.0);
        dark += 0.8 * (1.0 - smoothstep(0.0, soft + 0.006, length(on.xy - p.xy))) * clamp(0.02 / soft, 0.0, 1.0);
    }
    return vec2(1.0 - min(dark, 1.0), open);
}

// How brightly the lamps shine there on what faces that way
float shone(vec3 p, vec3 n) {
    float sum = 0.0;
    for (int i = 0; i < 3; i++) {
        vec3 light = lampAt(float(i)) - p;
        float off = length(light);
        sum += max(dot(n, light) / off, 0.0) * 0.55 / (off * off);
    }
    return sum;
}

// What is mirrored that way from there by something so rough: the shades of the lamps, the dark room, and the cloth under what is over it
vec3 mirrored(vec3 p, vec3 ray, float rough) {
    float over_ = step(max(abs(p.x) - HALF_WIDE, abs(p.y) - HALF_LONG), 0.0);
    if (ray.z < 0.0) return mix(vec3(0.020, 0.018, 0.016), CLOTH * 0.75, smoothstep(0.0, 0.12, -ray.z) * over_);
    vec3 seen = mix(vec3(0.020, 0.018, 0.016), vec3(0.055, 0.050, 0.045), ray.z);
    vec2 over = (p + ray * ((HANGS - p.z) / max(ray.z, 0.001))).xy;
    over.y = abs(over.y) > 0.31 ? abs(over.y) - 0.62 : over.y;
    float lamp = length(over);
    return seen + vec3(1.0, 0.93, 0.80) * (15.0 * (1.0 - smoothstep(max(0.085 - rough, 0.0), 0.10 + rough, lamp)) + 2.2 * (1.0 - smoothstep(max(0.17 - rough, 0.0), 0.18 + rough, lamp))) / (1.0 + 20.0 * rough);
}

vec3 polished(vec3 dye, float gloss, float rough, vec3 p, vec3 ray, vec3 n, vec2 light) {
    float edge = pow(1.0 - clamp(-dot(ray, n), 0.0, 1.0), 5.0);
    vec3 warm = vec3(1.0, 0.95, 0.86) * shone(p, n) * light.x;
    vec3 around = mix(CLOTH * 1.1, vec3(0.12, 0.115, 0.11), 0.5 + 0.5 * n.z) * light.y;
    return dye * (warm + around) + mirrored(p, reflect(ray, n), rough) * (gloss + (1.0 - gloss) * 0.7 * edge);
}

vec3 colorOf(float number) {
    float each = number > 8.0 ? number - 8.0 : number;
    if (each == 1.0) return vec3(0.930, 0.480, 0.010);
    if (each == 2.0) return vec3(0.012, 0.050, 0.350);
    if (each == 3.0) return vec3(0.640, 0.020, 0.016);
    if (each == 4.0) return vec3(0.085, 0.020, 0.190);
    if (each == 5.0) return vec3(0.900, 0.155, 0.012);
    if (each == 6.0) return vec3(0.006, 0.130, 0.055);
    if (each == 7.0) return vec3(0.210, 0.014, 0.018);
    return vec3(0.008);
}

// What a ball is dyed at a point of it, as it was made, one long: ivory with six red spots for the cue ball, and the rest with their number in a white circle on two
// sides, on a band around a white ball for the stripes
vec3 dyed(vec3 q, float number, float pixel) {
    const vec3 IVORY = vec3(0.84, 0.80, 0.69);
    if (number == 0.0) {
        float spot = acos(clamp(max(abs(q.x), max(abs(q.y), abs(q.z))), 0.0, 1.0));
        return mix(IVORY, vec3(0.62, 0.012, 0.018), clamp((0.17 - spot) / pixel + 0.5, 0.0, 1.0));
    }

    vec3 dye = colorOf(number);
    float white = number > 8.0 ? clamp((abs(q.z) - 0.56) / pixel + 0.5, 0.0, 1.0) : 0.0;
    vec2 face = vec2(q.x > 0.0 ? q.y : -q.y, q.z);
    white = max(white, step(0.0, abs(q.x) - 0.5) * clamp((0.41 - length(face)) / pixel + 0.5, 0.0, 1.0));
    dye = mix(dye, IVORY, white);

    if (length(face) < 0.41 && abs(q.x) > 0.5) {
        float ink = 0.0;
        if (number > 9.0) ink = max(lettered(face, vec2(-0.13, 0.0), 0.36, 1.0, 0.075, pixel), lettered(face, vec2(0.10, 0.0), 0.36, number - 10.0, 0.075, pixel));
        else ink = lettered(face, vec2(0.0, 0.0), 0.42, number, 0.075, pixel);
        // Told apart by the line under them
        if (number == 6.0 || number == 9.0) ink = max(ink, inked(stroke(face, vec2(-0.12, -0.29), vec2(0.12, -0.29)), 0.022, pixel));
        dye = mix(dye, vec3(0.010), ink);
    }
    return dye;
}

vec3 wooden(vec2 p, vec3 dark, vec3 light) {
    float grain = noise(p * vec2(150.0, 6.0)) * 0.55 + noise(p * vec2(46.0, 2.2) + 7.0) * 0.45;
    return mix(dark, light, grain);
}

// Gold as a ring around a point so far off, in paint so wide
float ring(vec2 p, vec3 about, float wide, float pixel) { return about.z > 0.0 ? inked(length(p - about.xy) - about.z, wide, pixel) : 0.0; }

// What is marked on something so bright: as light as chalk, or dark where that would be lost, as on ice
vec3 markedOn(vec3 under, vec3 light, vec3 dark) { return mix(light, dark, smoothstep(0.28, 0.34, under.g)); }

// The bed with the spot that the rack is put on, and the line
vec3 spotted(vec3 dye, vec2 q, float pixel) {
    dye = mix(dye, vec3(0.004), inked(length(q - vec2(0.0, FOOT_SPOT)), 0.005, pixel) * 0.8);
    return mix(dye, markedOn(dye, vec3(0.75), vec3(0.02)), inked(q.y - HEAD_STRING, 0.0012, pixel) * 0.55 * lines.y);
}

// The line that the cue points along, and a ring around the ball that is called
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
            seen = clothAt(p.xy) * 1.05 * (vec3(1.0, 0.95, 0.86) * shone(p, n) + 0.16) * (1.0 - 0.6 * smoothstep(DEEP - 0.004, DEEP, over));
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

    // Down past the edge of the cushions, to the bed or to what stands around it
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
    pixel = pixelAt(ray, spread * t);
    if (t >= ends && in_ <= 0.0) return vec4(marked(bed(p, ray, pixel), p.xy, pixel), t);

    if (t < ends && in_ < -0.002) {
        // The face of a cushion, which is cut back under its nose
        float up = clamp(p.z / HIGH, 0.0, 1.0);
        return vec4(CLOTH * mix(0.10, 0.85, smoothstep(0.45, 1.0, up)) * (0.35 + 0.65 * shone(p, vec3(0.0, 0.0, 1.0))), t);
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

// The cue, if a ray meets it: its color, and how far off it is
vec4 cue(vec3 from, vec3 ray) {
    vec3 to = from - tip.xyz;
    float b = dot(ray, butt);
    float e = dot(butt, to);
    float s = clamp((e - b * dot(ray, to)) / max(1.0 - b * b, 0.0001), 0.0, CUE);
    float wide = mix(0.0064, 0.0148, s / CUE);
    vec3 way = ray - butt * b;
    vec3 off = to - butt * e;
    float a = dot(way, way);
    float c = dot(off, way);
    float h = c * c - a * (dot(off, off) - wide * wide);
    if (tip.w < 0.0 || h <= 0.0) return vec4(0.0, 0.0, 0.0, FAR);
    float t = (-c - sqrt(h)) / a;
    s = e + b * t;
    if (t < 0.02 || s < 0.0 || s > CUE) return vec4(0.0, 0.0, 0.0, FAR);

    vec3 p = from + ray * t;
    vec3 n = (off + way * t) / wide;
    float around = atan(n.z, dot(n, vec3(-butt.y, butt.x, 0.0)));
    vec3 dye = wooden(vec2(around * 0.012, s), vec3(0.52, 0.33, 0.14), vec3(0.70, 0.50, 0.26));
    float gloss = 0.03;
    if (s < 0.007) dye = vec3(0.030, 0.150, 0.330);
    else if (s < 0.030) dye = vec3(0.80, 0.77, 0.68);
    else if (s > 0.742) dye = wooden(vec2(around * 0.015, s) + 3.0, vec3(0.045, 0.010, 0.006), vec3(0.130, 0.030, 0.014));
    if (abs(s - 0.742) < 0.006) dye = vec3(0.75, 0.70, 0.58);
    if (s > 0.99 && s < 1.31) {
        dye = mix(vec3(0.020), vec3(0.42, 0.40, 0.36), step(0.72, hash2(floor(vec2(around * 9.0, s * 900.0)))));
        gloss = 0.01;
    }
    return vec4(polished(dye, gloss, 0.0, p, ray, n, vec2(1.0)), t);
}

// The nearest ball that a ray meets short of so far: its color, and how far off it is. A pixel is so wide where the ray starts, and so much wider each meter on
vec4 ballAlong(vec3 from, vec3 ray, float far, vec2 pixel) {
    // What it looks like only once it is known which, or a phone would work that out for each of them
    float near = far;
    float nearest = -1.0;
    for (int i = 0; i < 16; i++) {
        vec3 to = at[i].xyz - from;
        float along = dot(to, ray);
        float h = R * R - dot(to, to) + along * along;
        if (at[i].w >= 0.0 && h > 0.0) {
            float t = along - sqrt(h);
            if (t >= 0.0 && t < near) {
                near = t;
                nearest = float(i);
            }
        }
    }
    if (nearest < 0.0) return vec4(0.0, 0.0, 0.0, FAR);

    vec4 ball = at[0];
    vec4 lies = turn[0];
    for (int i = 1; i < 16; i++) {
        if (float(i) == nearest) {
            ball = at[i];
            lies = turn[i];
        }
    }
    vec3 p = from + ray * near;
    vec3 n = (p - ball.xyz) / R;
    // What the others and the cloth keep from it, and the dark of a pocket
    vec2 light = vec2(1.0, 0.55 + 0.45 * smoothstep(-1.0, 0.4, n.z)) * smoothstep(-2.5 * R, 0.8 * R, ball.z);
    return vec4(polished(dyed(unturned(lies, n), ball.w, max((pixel.x + pixel.y * near) / R / max(-dot(ray, n), 0.15), 0.004)), 0.045, 0.0, p, ray, n, light) * smoothstep(-3.0 * R, 0.6 * R, ball.z), near);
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
