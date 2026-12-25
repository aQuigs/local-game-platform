// A shuffleboard court and its discs, after photos of real ones: painted concrete, pale green and worn, with lines an inch wide and a scoring triangle at both ends,
// a shooting area past each end, sunken alleys between it and other courts like it, and a walkway and a low wall past them all

const float FT = 0.3048;

// How far it is from the middle of one court to the next, and how many others are seen each side of it
const float APART = 2.0 * HALF + GUTTER;
const float OTHERS = 3.0;

// Where the scoring triangle meets the kitchen behind it, where its tip is, how far its sides are from the middle there, going on straight around the kitchen, and
// where the lines across it and the dead line are, all from the baseline
const float KITCHEN = 1.5 * FT;
const float TIP = 10.5 * FT;
const float SIDE = 2.5 * FT;
const float BACK8 = 4.5 * FT;
const float TOP8 = 7.5 * FT;
const float DEAD = 13.5 * FT;

// How high the wall past the walkway at either end is, and the dim covered place it all is in
const float WALL = 0.12;
const vec3 DARK = vec3(0.010, 0.022, 0.024);

// How far a disc is from a point so far from its axis and so far up it: a slab rounded at its edges, dished on top between its rim and a lower hub
float profile(vec2 p) {
    float body = slab(p - vec2(0.0, TALL / 2.0), vec2(R, TALL / 2.0), 0.0055);
    if (body > 0.011) return body;
    float dish = slab(p - vec2(0.045, TALL), vec2(0.016, TALL - 0.015), 0.004);
    float hub = slab(p - vec2(0.0, TALL), vec2(0.03, TALL - 0.019), 0.003);
    return max(body, -min(dish, hub));
}

// Each side's disc in the classic look, as sold for courts
vec3 discOf(float side) { return whose(side, vec3(0.86, 0.50, 0.012), vec3(0.016, 0.016, 0.018), vec3(0.62, 0.010, 0.012), vec3(0.008, 0.075, 0.52)); }

// What is at a point of a disc: its plastic, scuffed by the court and the cue, most at its rim
Stuff stuffOf(vec3 p, vec3 n, float side, float pixel) {
    Stuff stuff = made(discOf(side), side, p / R);
    float worn = noise(p.xy * 700.0 + p.z * 300.0) * smoothstep(0.05, R, length(p.xy) + 0.3 * (1.0 - n.z) * R);
    stuff.dye = mix(stuff.dye, vec3(0.30, 0.29, 0.26), 0.12 * worn * clamp(1.4 - pixel * 1500.0, 0.0, 1.0));
    return stuff;
}

// How far the sides of the triangle are from the middle, so far from the baseline
float sideAt(float y) { return SIDE * (TIP - y) / (TIP - KITCHEN); }

// How much of a pixel the court's white paint covers there, seen from the end it is nearer, as nearer() has it
float marks(vec2 q, float pixel) {
    vec2 r = vec2(abs(q.x), q.y);
    if (q.y > DEAD + 0.1) return 0.0;

    float lines = min(min(stroke(r, vec2(0.0, 0.0), vec2(HALF, 0.0)), stroke(r, vec2(0.0, KITCHEN), vec2(SIDE, KITCHEN))), min(stroke(r, vec2(sideAt(0.0), 0.0), vec2(0.0, TIP)), stroke(r, vec2(0.0, DEAD), vec2(HALF, DEAD))));
    lines = min(lines, min(min(stroke(r, vec2(0.0, BACK8), vec2(sideAt(BACK8), BACK8)), stroke(r, vec2(0.0, TOP8), vec2(sideAt(TOP8), TOP8))), stroke(r, vec2(0.0, KITCHEN), vec2(0.0, TOP8))));
    float ink = inked(lines, INCH / 2.0, pixel);

    // The triangle that parts the kitchen
    ink = max(ink, clamp((3.0 * INCH * (1.0 - q.y / KITCHEN) - r.x) / pixel + 0.5, 0.0, 1.0) * step(0.0, q.y) * step(q.y, KITCHEN));

    if (q.y < KITCHEN) {
        float k = 8.0 * INCH;
        ink = max(ink, max(lettered(q, vec2(-1.7 * FT, 0.75 * FT), k, 1.0, 0.115, pixel), lettered(q, vec2(-1.2 * FT, 0.75 * FT), k, 0.0, 0.115, pixel)));
        ink = max(ink, max(lettered(q, vec2(0.8 * FT, 0.75 * FT), k, LETTER_O, 0.115, pixel), max(lettered(q, vec2(1.53 * FT, 0.75 * FT), k, LETTER_F, 0.115, pixel), lettered(q, vec2(2.1 * FT, 0.75 * FT), k, LETTER_F, 0.115, pixel))));
    } else if (q.y < TIP) {
        ink = max(ink, max(lettered(q, vec2(-1.05 * FT, 3.0 * FT), 9.0 * INCH, 7.0, 0.115, pixel), lettered(q, vec2(1.05 * FT, 3.0 * FT), 9.0 * INCH, 7.0, 0.115, pixel)));
        ink = max(ink, max(lettered(q, vec2(-0.55 * FT, 6.0 * FT), 7.0 * INCH, 8.0, 0.115, pixel), lettered(q, vec2(0.55 * FT, 6.0 * FT), 7.0 * INCH, 8.0, 0.115, pixel)));
        ink = max(ink, max(lettered(q, vec2(-0.16 * FT, 8.4 * FT), 5.0 * INCH, 1.0, 0.115, pixel), lettered(q, vec2(0.17 * FT, 8.4 * FT), 5.0 * INCH, 0.0, 0.115, pixel)));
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
    if (fine > 0.0) color *= 1.0 + (0.18 * (hash2(floor(w * 700.0)) - 0.5) + 0.10 * (noise(w * 160.0) - 0.5)) * fine;

    float worn = 0.72 + 0.28 * smoothstep(0.3, 0.7, noise(w * vec2(6.0, 5.0) + 3.0));
    return mix(color, vec3(0.80, 0.82, 0.78), marks(nearer(p), max(pixel.x, pixel.y)) * worn);
}

// Bare concrete, as the alleys, walkways and walls are, darker where dirt gathers
vec3 concrete(vec2 p, float pixel, float dirt) {
    float fine = clamp(1.4 - pixel * 500.0, 0.0, 1.0);
    vec3 color = mix(vec3(0.27, 0.26, 0.225), vec3(0.37, 0.36, 0.31), noise(p * 2.3) * 0.6 + noise(p * 9.0) * 0.4);
    if (fine > 0.0) color *= 1.0 + 0.2 * (hash2(floor(p * 600.0)) - 0.5) * fine;
    return color * (1.0 - 0.45 * dirt * (0.6 + 0.4 * noise(p * 5.0)));
}

// Which court a point so far across is beside, counted from the one played on, and how far from its middle it is
vec2 across(float x) {
    float court = floor(x / APART + 0.5);
    return vec2(court, x - court * APART);
}

// How far past either end of the courts, and the shooting areas beyond them, a point so far along is
float pastEnds(float y) { return abs(y - LONG / 2.0) - LONG / 2.0 - BEYOND; }

// The cue held behind the disc about to be pushed: its head, a ring that cradles the disc from behind, and its shaft, which runs back from that toward the hands
// of a player who stands behind it at the near end, six feet long in all
const float HEAD = R + 0.013;
const float BAR = 0.0125;
const vec3 SHAFT = vec3(0.24, -1.45, 1.04);

// How far a point is from the head of a cue, from the middle of the disc it cradles
float headAt(vec3 q) {
    float ring = q.y < 0.0 ? length(vec2(length(q.xy) - HEAD, q.z)) : length(vec3(abs(q.x) - HEAD, q.y, q.z));
    return ring - 0.009;
}

// How far along a ray it meets a rod so thick from [a] to [b], or FAR
float rod(vec3 from, vec3 ray, vec3 a, vec3 b) {
    vec3 ba = b - a;
    vec3 oa = from - a;
    float baba = dot(ba, ba);
    float bard = dot(ba, ray);
    float baoa = dot(ba, oa);
    float k = baba - bard * bard;
    float m = baba * dot(ray, oa) - baoa * bard;
    float h = m * m - k * (baba * dot(oa, oa) - baoa * baoa - BAR * BAR * baba);
    if (h < 0.0) return FAR;
    float t = (-m - sqrt(h)) / k;
    float y = baoa + t * bard;
    if (y > 0.0 && y < baba) return t > 0.0 ? t : FAR;

    // Or one of its rounded ends
    vec3 oc = y <= 0.0 ? oa : from - b;
    float c = dot(ray, oc);
    h = c * c - dot(oc, oc) + BAR * BAR;
    return h > 0.0 && -c - sqrt(h) > 0.0 ? -c - sqrt(h) : FAR;
}

vec4 cue(vec3 from, vec3 ray) {
    if (aimed.w < 0.0) return vec4(0.0, 0.0, 0.0, FAR);

    vec3 head = aimed.xyz + vec3(0.0, 0.0, 0.014);
    vec3 neck = head - vec3(0.0, HEAD, 0.0);
    float toShaft = rod(from, ray, neck, neck + SHAFT);

    // The head, by marching only within a ball around it
    vec3 off = from - head;
    float b = dot(off, ray);
    float h = b * b - dot(off, off) + (HEAD + 0.012) * (HEAD + 0.012);
    float toHead = FAR;
    if (h > 0.0) {
        float near = max(-b - sqrt(h), 0.0);
        for (int j = 0; j < 24; j++) {
            float d = headAt(off + ray * near);
            if (d < 0.0002) {
                toHead = near;
                break;
            }
            near += d;
            if (near > -b + sqrt(h)) break;
        }
    }
    if (min(toShaft, toHead) >= FAR) return vec4(0.0, 0.0, 0.0, FAR);

    // Its shaft of aluminum, and its head of plastic
    vec3 p = from + ray * min(toShaft, toHead);
    vec3 along = p - neck;
    vec3 n = normalize(along - SHAFT * clamp(dot(along, SHAFT) / dot(SHAFT, SHAFT), 0.0, 1.0));
    Stuff stuff = Stuff(vec3(0.62, 0.64, 0.67), 0.3, 40.0, 0.0);
    if (toHead < toShaft) {
        vec2 e = vec2(0.0004, 0.0);
        vec3 q = p - head;
        n = normalize(vec3(headAt(q + e.xyy) - headAt(q - e.xyy), headAt(q + e.yxy) - headAt(q - e.yxy), headAt(q + e.yyx) - headAt(q - e.yyx)));
        stuff = Stuff(vec3(0.020, 0.045, 0.11), 0.05, 140.0, 0.0);
    }
    return vec4(lit(stuff, ray, n, 1.0, 0.9), min(toShaft, toHead));
}

// Where the ground is met, by a ray that comes down to it: a court's painted top, or bare concrete, as the floor of an alley or the walkway, the side of a court,
// or the wall at the far end
vec4 ground(vec3 from, vec3 ray, float spread) {
    float wall = LONG + BEYOND + GUTTER;
    float t = -from.z / ray.z;
    vec3 p = from + ray * t;
    float toWall = ray.y > 0.0 ? (wall - from.y) / ray.y : FAR;
    vec2 court = across(p.x);
    bool isBeside = abs(court.x) <= OTHERS && pastEnds(p.y) < 0.0;

    if (toWall >= t && isBeside && abs(court.y) < HALF) {
        vec2 pixel = pixelOn(ray, spread, t);
        vec2 light = court.x == 0.0 ? shaded(p) : vec2(1.0);
        vec3 color = paint(vec2(court.y, p.y), court.x, pixel);
        // Worn round at its edges
        color *= 1.0 + 0.25 * inked(HALF - abs(court.y), 0.004, pixel.x);
        return vec4(lit(Stuff(color, 0.03, 90.0, 0.0), ray, vec3(0.0, 0.0, 1.0), light.x, light.y), t);
    }

    // Down into an alley or onto the walkway, unless the side of the court across it or the wall is met first
    float down = (-DEEP - from.z) / ray.z;
    float side = court.x * APART + sign(court.y) * HALF + (sign(ray.x) == sign(court.y) ? sign(court.y) * GUTTER : 0.0);
    float toSide = isBeside ? (side - from.x) / ray.x : FAR;
    float hit = down;
    vec3 n = vec3(0.0, 0.0, 1.0);
    vec3 face = from + ray * down;
    vec2 grain = face.xy;
    float dirt = 0.0;
    vec2 light = vec2(1.0);
    if (toWall < min(down, toSide > t ? toSide : FAR)) {
        // Seen over, or met
        if (from.z + ray.z * toWall > WALL) return vec4(DARK, FAR);
        hit = toWall;
        face = from + ray * hit;
        grain = face.xz * vec2(1.0, 3.0);
        n = vec3(0.0, -1.0, 0.0);
        dirt = 0.5 * smoothstep(0.1, -DEEP, face.z);
        light = vec2(0.5, 0.65);
    } else if (toSide > t && toSide < down) {
        hit = toSide;
        face = from + ray * hit;
        grain = face.yz * vec2(1.0, 3.0) + court.x;
        n = vec3(-sign(ray.x), 0.0, 0.0);
        dirt = 0.4 * smoothstep(-0.02, -DEEP, face.z);
        light = vec2(0.4, 0.5 + 0.5 * smoothstep(-DEEP, 0.0, face.z));
    } else {
        vec2 beside = across(face.x);
        float fromEdge = isBeside ? abs(beside.y) - HALF : 1.0;
        float open = 0.45 + 0.55 * smoothstep(0.0, 0.12, max(fromEdge, 0.0)) * smoothstep(0.0, 0.12, abs(wall - face.y));
        dirt = 1.0 - smoothstep(0.0, 0.1, max(min(fromEdge, pastEnds(face.y)), 0.0));
        light = abs(face.x) < HALF + GUTTER ? shaded(face) : vec2(1.0);
        light *= vec2(0.6 + 0.4 * open, open);
    }
    return vec4(lit(Stuff(concrete(grain, spread * hit, dirt), 0.015, 16.0, 0.0), ray, n, light.x, light.y), hit);
}

// What is met where there is no disc: its color, and how far off it is, fading into the dim place it is in with distance
vec4 bed(vec3 from, vec3 ray, float spread) {
    vec4 seen = ray.z < -0.0001 ? ground(from, ray, spread) : vec4(DARK, FAR);
    if (seen.w < FAR) seen.xyz = mix(seen.xyz, DARK, smoothstep(16.0, 34.0, length((ray * seen.w).xy)));

    vec4 held = cue(from, ray);
    return held.w < seen.w ? held : seen;
}
