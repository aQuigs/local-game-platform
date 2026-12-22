// A shuffleboard court and its discs, after photos of real ones: painted concrete, pale green and worn, with lines an inch wide and a scoring triangle at both ends,
// a shooting area past each end, sunken alleys between it and other courts like it, and a walkway and a low wall past them all

const float FT = 0.3048;
const float INCH = 0.0254;

// How far it is from the middle of one court to the next, and how many others are seen each side of it
const float APART = 2.0 * HALF + GUTTER;
const float OTHERS = 3.0;

// Where the scoring triangle meets the kitchen behind it, where its tip is, how far its sides are from the middle there and the kitchen's at the baseline, and where
// the lines across it and the dead line are, all from the baseline
const float KITCHEN = 1.5 * FT;
const float TIP = 10.5 * FT;
const float SIDE = 2.5 * FT;
const float EDGE = 3.0 * FT;
const float BACK8 = 4.5 * FT;
const float TOP8 = 7.5 * FT;
const float DEAD = 13.5 * FT;

// How high the wall past the walkway at either end is, and the dim covered place it all is in
const float WALL = 0.12;
const vec3 DARK = vec3(0.010, 0.022, 0.024);

// How far a disc is from a point so far from its axis and so far up it: a slab rounded at its edges, dished on top between its rim and a lower hub
float profile(vec2 p) {
    float body = slab(p - vec2(0.0, TALL / 2.0), vec2(R, TALL / 2.0), 0.0055);
    float dish = slab(p - vec2(0.045, TALL), vec2(0.016, TALL - 0.015), 0.004);
    float hub = slab(p - vec2(0.0, TALL), vec2(0.03, TALL - 0.019), 0.003);
    return max(body, -min(dish, hub));
}

// Each side's disc in the classic look, as sold for courts
vec3 discOf(float side) { return side == 0.0 ? vec3(0.86, 0.50, 0.012) : vec3(0.016, 0.016, 0.018); }

// What is at a point of a disc: its plastic, scuffed by the court and the cue, most at its rim
Stuff stuffOf(vec3 p, vec3 n, float side, float pixel) {
    Stuff stuff = made(discOf(side), side, p / R);
    float worn = noise(p.xy * 700.0 + p.z * 300.0) * smoothstep(0.05, R, length(p.xy) + 0.3 * (1.0 - n.z) * R);
    stuff.dye = mix(stuff.dye, vec3(0.30, 0.29, 0.26), 0.12 * worn * clamp(1.4 - pixel * 1500.0, 0.0, 1.0));
    return stuff;
}

// How much of a pixel the paint of the glyph [which] covers, so [high] and centered [at], and so much wider its strokes are than a thin one
float lettered(vec2 q, vec2 at, float high, float which, float pixel) {
    vec2 p = (q - at) / high;
    if (abs(p.x) > 0.7 || abs(p.y) > 0.7) return 0.0;
    return inked(glyph(p, which) * high, 0.115 * high, pixel);
}

// How much of a pixel the court's white paint covers there, seen from the end it is nearer, whose player its numbers face: so far right of the middle and along
// from that end's baseline
float marks(vec2 q, float pixel) {
    vec2 r = vec2(abs(q.x), q.y);
    if (q.y > DEAD + 0.1) return 0.0;

    float hw4 = SIDE * (TIP - BACK8) / (TIP - KITCHEN);
    float hw7 = SIDE * (TIP - TOP8) / (TIP - KITCHEN);
    float lines = min(min(stroke(r, vec2(0.0, 0.0), vec2(EDGE, 0.0)), stroke(r, vec2(0.0, KITCHEN), vec2(SIDE, KITCHEN))), min(stroke(r, vec2(EDGE, 0.0), vec2(SIDE, KITCHEN)), stroke(r, vec2(SIDE, KITCHEN), vec2(0.0, TIP))));
    lines = min(lines, min(min(stroke(r, vec2(0.0, BACK8), vec2(hw4, BACK8)), stroke(r, vec2(0.0, TOP8), vec2(hw7, TOP8))), min(stroke(r, vec2(0.0, KITCHEN), vec2(0.0, TOP8)), stroke(r, vec2(0.0, DEAD), vec2(HALF, DEAD)))));
    float ink = inked(lines, INCH / 2.0, pixel);

    // The triangle that parts the kitchen
    ink = max(ink, clamp((3.0 * INCH * (1.0 - q.y / KITCHEN) - r.x) / pixel + 0.5, 0.0, 1.0) * step(0.0, q.y) * step(q.y, KITCHEN));

    if (q.y < KITCHEN) {
        float k = 8.0 * INCH;
        ink = max(ink, max(lettered(q, vec2(-1.7 * FT, 0.75 * FT), k, 1.0, pixel), lettered(q, vec2(-1.2 * FT, 0.75 * FT), k, 0.0, pixel)));
        ink = max(ink, max(lettered(q, vec2(0.8 * FT, 0.75 * FT), k, LETTER_O, pixel), max(lettered(q, vec2(1.53 * FT, 0.75 * FT), k, LETTER_F, pixel), lettered(q, vec2(2.1 * FT, 0.75 * FT), k, LETTER_F, pixel))));
    } else if (q.y < TIP) {
        ink = max(ink, max(lettered(q, vec2(-1.05 * FT, 3.0 * FT), 9.0 * INCH, 7.0, pixel), lettered(q, vec2(1.05 * FT, 3.0 * FT), 9.0 * INCH, 7.0, pixel)));
        ink = max(ink, max(lettered(q, vec2(-0.55 * FT, 6.0 * FT), 7.0 * INCH, 8.0, pixel), lettered(q, vec2(0.55 * FT, 6.0 * FT), 7.0 * INCH, 8.0, pixel)));
        ink = max(ink, max(lettered(q, vec2(-0.16 * FT, 8.4 * FT), 5.0 * INCH, 1.0, pixel), lettered(q, vec2(0.17 * FT, 8.4 * FT), 5.0 * INCH, 0.0, pixel)));
    }
    return ink;
}

// The painted top of the [court]th from the one played on, so far right of its middle and along it: pale green, a little uneven where it was rolled on, worn paler
// where discs slide, with stains, and its white lines, which are worn too
vec3 paint(vec2 p, float court, vec2 pixel) {
    float fine = clamp(1.4 - max(pixel.x, pixel.y) * 500.0, 0.0, 1.0);
    vec2 w = p + vec2(court * 17.3, 0.0);
    float rolled = noise(w * vec2(1.3, 0.7)) * 0.5 + noise(w * vec2(4.1, 3.3) + 4.0) * 0.3 + noise(w * vec2(14.0, 9.0)) * 0.2;
    vec3 color = mix(vec3(0.178, 0.296, 0.316), vec3(0.214, 0.346, 0.366), rolled);
    // Paler down the middle, where discs slide, and toward either end, where they stop
    float slid = (1.0 - smoothstep(0.25, 0.8, abs(p.x))) * 0.6 + 0.4 * smoothstep(LONG / 2.0 - 1.0, LONG / 2.0 + 3.0, abs(p.y - LONG / 2.0));
    color = mix(color, vec3(0.31, 0.41, 0.43), 0.3 * slid * noise(w * vec2(2.0, 0.35)));
    color *= 1.0 - 0.14 * smoothstep(0.66, 0.9, noise(w * 1.7 + 11.0));
    float grit = hash2(floor(w * 700.0)) - 0.5;
    color *= 1.0 + (0.18 * grit + 0.10 * (noise(w * 160.0) - 0.5)) * fine;

    bool isFar = p.y > LONG / 2.0;
    vec2 q = isFar ? vec2(-p.x, LONG - p.y) : p;
    float worn = 0.72 + 0.28 * smoothstep(0.3, 0.7, noise(w * vec2(6.0, 5.0) + 3.0));
    return mix(color, vec3(0.80, 0.82, 0.78), marks(q, max(pixel.x, pixel.y)) * worn);
}

// Bare concrete, as the alleys, walkways and walls are, darker where dirt gathers
vec3 concrete(vec2 p, float pixel, float dirt) {
    float fine = clamp(1.4 - pixel * 500.0, 0.0, 1.0);
    vec3 color = mix(vec3(0.27, 0.26, 0.225), vec3(0.37, 0.36, 0.31), noise(p * 2.3) * 0.6 + noise(p * 9.0) * 0.4);
    color *= 1.0 + 0.2 * (hash2(floor(p * 600.0)) - 0.5) * fine;
    return color * (1.0 - 0.45 * dirt * (0.6 + 0.4 * noise(p * 5.0)));
}

// Which court a point so far across is beside, counted from the one played on, and how far from its middle it is
vec2 across(float x) {
    float court = floor(x / APART + 0.5);
    return vec2(court, x - court * APART);
}

// The cue held behind the disc about to be pushed: its head cradles the disc from behind, and its shaft runs back toward the hands of a player who stands
// behind it at the near end, how far it is from a point, and which of the two that is nearer
const float HEAD = R + 0.013;
const vec3 HANDS = vec3(0.25, -1.6, 1.1);

vec2 cueAt(vec3 p, vec3 disc, vec3 shaft) {
    vec3 q = p - disc - vec3(0.0, 0.0, 0.014);
    float ring = q.y < 0.0 ? length(vec2(length(q.xy) - HEAD, q.z)) : length(vec3(abs(q.x) - HEAD, q.y, q.z));
    vec3 neck = vec3(0.0, -HEAD, 0.0);
    float rod = length(q - neck - shaft * clamp(dot(q - neck, shaft) / dot(shaft, shaft), 0.0, 1.0)) - 0.0125;
    return vec2(min(ring - 0.009, rod), ring - 0.009 < rod ? 0.0 : 1.0);
}

vec4 cue(vec3 from, vec3 ray) {
    vec3 disc = vec3(0.0, 0.0, -99.0);
    for (int i = 0; i < 8; i++) {
        if (float(i) == aimed) disc = at[i].xyz;
    }
    if (disc.z < -1.0) return vec4(0.0, 0.0, 0.0, FAR);

    // Only where the ray passes near it
    vec3 start = disc + vec3(0.0, -HEAD, 0.014);
    vec3 way = HANDS + vec3(disc.x, 0.0, 0.0) - start;
    vec3 off = start - from;
    float b = dot(ray, way);
    float c = dot(way, way);
    float d = 1.0 - b * b / c;
    float s = clamp(d > 0.0001 ? (b * dot(ray, off) - dot(way, off)) / (c - b * b) : 0.0, 0.0, 1.0);
    float t = dot(ray, off + way * s);
    if (length(from + ray * t - start - way * s) > 0.2) return vec4(0.0, 0.0, 0.0, FAR);

    float near = max(t - 0.3, 0.0);
    vec2 found = vec2(FAR);
    for (int j = 0; j < 64; j++) {
        found = cueAt(from + ray * near, disc, way);
        if (found.x < 0.0002 || near > t + 0.3) break;
        near += found.x;
    }
    if (found.x > 0.001) return vec4(0.0, 0.0, 0.0, FAR);

    vec3 p = from + ray * near;
    vec2 e = vec2(0.0004, 0.0);
    vec3 n = normalize(vec3(cueAt(p + e.xyy, disc, way).x - cueAt(p - e.xyy, disc, way).x, cueAt(p + e.yxy, disc, way).x - cueAt(p - e.yxy, disc, way).x, cueAt(p + e.yyx, disc, way).x - cueAt(p - e.yyx, disc, way).x));
    // Its head of plastic, and its shaft of aluminum
    Stuff stuff = Stuff(vec3(0.62, 0.64, 0.67), 0.3, 40.0, 0.0);
    if (found.y == 0.0) stuff = Stuff(vec3(0.020, 0.045, 0.11), 0.05, 140.0, 0.0);
    return vec4(lit(stuff, ray, n, 1.0, 0.9), near);
}

// Where the ground is met, by a ray that comes down to it: a court's painted top, the floor of an alley or the walkway, the side of a court, or the wall at the far end
vec4 ground(vec3 from, vec3 ray, float spread) {
    float ends = LONG + BEYOND;
    float wall = ends + GUTTER;
    float t = -from.z / ray.z;
    vec3 p = from + ray * t;
    float toWall = ray.y > 0.0 ? (wall - from.y) / ray.y : FAR;

    // The wall past the walkway, met before the ground, or seen over
    if (toWall < t || p.y > wall) {
        float up = from.z + ray.z * toWall;
        if (up > WALL) return vec4(DARK, FAR);
        vec3 face = from + ray * toWall;
        return vec4(lit(Stuff(concrete(face.xz * vec2(1.0, 3.0), spread * toWall, 0.3 * smoothstep(0.1, -DEEP, face.z)), 0.02, 20.0, 0.0), ray, vec3(0.0, -1.0, 0.0), 0.5, 0.7), toWall);
    }

    vec2 court = across(p.x);
    bool isOn = abs(court.x) <= OTHERS && abs(court.y) < HALF && abs(p.y - LONG / 2.0) < LONG / 2.0 + BEYOND;
    if (isOn) {
        vec2 pixel = vec2(1.0, 1.0 / max(-ray.z, 0.05)) * spread * t;
        vec2 light = court.x == 0.0 ? shaded(p) : vec2(1.0);
        vec3 color = paint(vec2(court.y, p.y), court.x, pixel);
        // Worn round at its edges
        float edge = HALF - abs(court.y);
        color *= 1.0 + 0.25 * inked(edge, 0.004, pixel.x);
        return vec4(lit(Stuff(color, 0.03, 90.0, 0.0), ray, vec3(0.0, 0.0, 1.0), light.x, light.y), t);
    }

    // Down into an alley or onto the walkway, unless the side of the court across it is met first
    float down = (-DEEP - from.z) / ray.z;
    vec3 low = from + ray * down;
    bool isBeside = abs(p.y - LONG / 2.0) < LONG / 2.0 + BEYOND && abs(court.x) <= OTHERS;
    if (isBeside) {
        float side = court.x * APART + sign(court.y) * HALF + (sign(ray.x) == sign(court.y) ? sign(court.y) * GUTTER : 0.0);
        float toSide = (side - from.x) / ray.x;
        if (toSide > t && toSide < down) {
            vec3 face = from + ray * toSide;
            float shade = 0.5 + 0.5 * smoothstep(-DEEP, 0.0, face.z);
            return vec4(lit(Stuff(concrete(face.yz * vec2(1.0, 3.0) + court.x, spread * toSide, 0.4 * smoothstep(-0.02, -DEEP, face.z)), 0.02, 20.0, 0.0), ray, vec3(-sign(ray.x), 0.0, 0.0), 0.4, shade), toSide);
        }
    }
    if (toWall < down) {
        vec3 face = from + ray * toWall;
        return vec4(lit(Stuff(concrete(face.xz * vec2(1.0, 3.0), spread * toWall, 0.5), 0.02, 20.0, 0.0), ray, vec3(0.0, -1.0, 0.0), 0.5, 0.6), toWall);
    }

    vec2 beside = across(low.x);
    float fromEdge = isBeside ? abs(beside.y) - HALF : 1.0;
    float fromEnd = min(fromEdge, abs(low.y - LONG / 2.0) - LONG / 2.0 - BEYOND);
    vec2 light = shaded(low);
    float open = 0.45 + 0.55 * smoothstep(0.0, 0.12, max(fromEdge, 0.0)) * smoothstep(0.0, 0.12, abs(wall - low.y));
    vec3 color = concrete(low.xy, spread * down, 1.0 - smoothstep(0.0, 0.1, max(fromEnd, 0.0)));
    return vec4(lit(Stuff(color, 0.01, 12.0, 0.0), ray, vec3(0.0, 0.0, 1.0), light.x * (0.6 + 0.4 * open), light.y * open), down);
}

// What is met where there is no disc: its color, and how far off it is, fading into the dim place it is in with distance
vec4 bed(vec3 from, vec3 ray, float spread) {
    vec4 seen = ray.z < -0.0001 ? ground(from, ray, spread) : vec4(DARK, FAR);
    if (seen.w < FAR) seen.xyz = mix(seen.xyz, DARK, smoothstep(16.0, 34.0, length((ray * seen.w).xy)));

    vec4 held = cue(from, ray);
    return held.w < seen.w ? held : seen;
}
