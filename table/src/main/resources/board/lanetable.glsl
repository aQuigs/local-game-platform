// A shuffleboard table and its weights, after photos of real ones: a board of maple strips with the zones marked at both ends, wax strewn on it, and a gutter all
// around it that is lined with carpet, in a mahogany cradle

const float RAIL = 0.066;
const float HIGH = 0.0356;
const float INCH = 0.0254;

// How far a weight is from a point so far from its axis and so far up it: a base of steel, and a cap of plastic on it
float base(vec2 p) { return slab(p - vec2(0.0, 0.0072), vec2(R, 0.0072), 0.0032); }
float cap(vec2 p) { return slab(p - vec2(0.0, 0.0195), vec2(0.0284, 0.0057), 0.0034); }
float profile(vec2 p) { return min(base(p), cap(p)); }

// How high the steel of a weight is, under its cap, and the cap of each side in the classic look
const float STEEL = 0.0143;
vec3 capOf(float side) { return side == 0.0 ? vec3(0.62, 0.008, 0.012) : vec3(0.008, 0.060, 0.46); }

// What is at a point of a weight, with eight dimples around a badge with a star on its cap
Stuff stuffOf(vec3 p, vec3 n, float side, float pixel) {
    float r = length(p.xy);
    if (p.z < STEEL) return Stuff(vec3(0.80, 0.82, 0.85), 0.78, 90.0, 0.0);

    Stuff stuff = made(capOf(side), side, p / R);
    if (n.z < 0.8) return stuff;

    float around = atan(p.y, p.x);
    float slice = 0.7854;
    float off = mod(around + slice / 2.0, slice) - slice / 2.0;
    vec2 to = vec2(cos(off), sin(off)) * r - vec2(0.0175, 0.0);
    float dimple = length(to * vec2(1.0, 0.85));
    stuff.dye *= 1.0 - 0.55 * smoothstep(0.0045, 0.0022, dimple) + 0.25 * inked(dimple - 0.0045, 0.0004, pixel);

    float badge = inked(r, 0.0088, pixel);
    if (badge > 0.0) {
        float point = 1.2566;
        float turn = mod(around + point / 2.0, point) - point / 2.0;
        // From the edge of the star between a point and the notch beside it
        vec2 q = vec2(cos(turn), abs(sin(turn))) * r;
        float star = dot(q - vec2(0.0060, 0.0), vec2(0.4540, 0.8910));
        vec3 ink = look == NEON ? stuff.dye * 0.1 : vec3(0.02);
        vec3 card = mix(vec3(0.80, 0.77, 0.68), ink, clamp(0.5 - star / pixel, 0.0, 1.0));
        stuff = Stuff(mix(stuff.dye, mix(card, ink, inked(r - 0.0088, 0.0005, pixel)), badge), 0.04, 200.0, stuff.glows * (1.0 - badge));
    }
    return stuff;
}

// Its maple, strip by strip and board by board, with its marks and the wax on it
vec3 maple(vec2 p, vec2 pixel) {
    float across = (p.x + HALF) / (2.0 * HALF) * 14.0;
    float strip = floor(across);
    float each = 0.42 + 0.35 * hash(strip + 3.0);
    float along = p.y / each + hash(strip * 1.7) * 5.0;
    float board = floor(along);
    float tone = hash2(vec2(strip, board));
    vec3 color = mix(vec3(0.545, 0.300, 0.105), vec3(0.700, 0.455, 0.205), tone);
    color = mix(color, vec3(0.62, 0.30, 0.085), 0.55 * smoothstep(0.86, 0.95, hash2(vec2(board, strip + 9.0))));

    // Its grain, but for what is too fine to be seen from there
    float grain = noise(vec2(p.x * 420.0, p.y * 7.0 + tone * 40.0)) - 0.5;
    float broad = noise(vec2(p.x * 90.0 + tone * 30.0, p.y * 2.2)) - 0.5;
    color *= 1.0 + 0.16 * grain * clamp(1.0 - pixel.x * 300.0, 0.0, 1.0) + 0.18 * broad;
    float seam = min(fract(across), 1.0 - fract(across)) * 2.0 * HALF / 14.0;
    float joint = min(fract(along), 1.0 - fract(along)) * each;
    color *= 1.0 - 0.28 * inked(seam, 0.0003, pixel.x) - 0.42 * inked(joint, 0.0005, pixel.y);

    // From whichever end is nearer: its lines and numbers, which are for whoever stands there
    bool isFar = p.y > LONG / 2.0;
    vec2 q = isFar ? vec2(-p.x, LONG - p.y) : p;
    float ink = max(inked(q.y - 6.0 * INCH, 0.0013, pixel.y), max(inked(q.y - 12.0 * INCH, 0.0013, pixel.y), inked(q.y - LIMIT, 0.0013, pixel.y)));
    if (abs(q.x) < 0.05 && q.y < 0.56) {
        float which = q.y < 6.0 * INCH ? 3.0 : q.y < 12.0 * INCH ? 2.0 : 1.0;
        float middle = which == 1.0 ? 19.0 * INCH : which == 2.0 ? 9.0 * INCH : 3.0 * INCH;
        float off = digit((q - vec2(0.0, middle)) / 0.066, which) * 0.066;
        ink = max(ink, clamp((0.0066 - off) / max(pixel.x, pixel.y) + 0.5, 0.0, 1.0));
    }
    color = mix(color, vec3(0.012, 0.010, 0.009), ink * 0.93);

    // Grains of wax, each somewhere in a square of its own
    vec2 cell = p * 105.0;
    vec2 at_ = floor(cell);
    float grit = hash2(at_ + 0.5);
    float speck = length((fract(cell) - 0.15 - 0.7 * vec2(hash2(at_), hash2(at_ + 7.7))) / 105.0);
    float shown = step(0.62 + 0.25 * noise(p * vec2(9.0, 3.0)), grit) * inked(speck, 0.0007, max(pixel.x, pixel.y * 0.6)) * clamp(1.6 - pixel.y * 400.0, 0.0, 1.0);
    return mix(color, vec3(0.92, 0.90, 0.84), max(shown * 0.8, 0.03 * (1.0 - ink)));
}

vec3 carpet(vec2 p, float pixel) {
    float fine = hash2(floor(p * 620.0));
    float coarse = noise(p * 210.0);
    vec3 color = mix(vec3(0.115, 0.066, 0.026), vec3(0.33, 0.22, 0.10), mix(0.45, 0.6 * fine + 0.4 * coarse, clamp(1.3 - pixel * 500.0, 0.0, 1.0)));
    return mix(color, vec3(0.85, 0.83, 0.76), step(0.975, hash2(floor(p * 480.0) + 3.0)) * 0.7 * clamp(1.3 - pixel * 500.0, 0.0, 1.0));
}

vec3 mahogany(vec3 p) {
    float grain = noise(vec2(p.x * 160.0 + p.z * 190.0, p.y * 5.0)) * 0.6 + noise(vec2(p.x * 40.0 + p.z * 60.0, p.y * 1.7)) * 0.4;
    return mix(vec3(0.060, 0.010, 0.005), vec3(0.155, 0.032, 0.014), grain);
}

// How much light a place gets past the disks: their shadows, and the dark right under their edges
vec2 shaded(vec3 p) {
    vec2 light = vec2(1.0);
    for (int i = 0; i < 8; i++) {
        vec2 off = p.xy - at[i].xy;
        float up = at[i].z - p.z;
        if (up < -0.01 || dot(off, off) > 0.04) continue;
        float mid = up + TALL * 0.5;
        float soft = 0.004 + 0.16 * mid;
        light.x = min(light.x, smoothstep(R - soft, R + soft, length(off + SUN.xy / SUN.z * mid)));
        light.y = min(light.y, 1.0 - 0.55 * (1.0 - smoothstep(R * 0.8, R * 1.7, length(off))) * clamp(1.0 - up * 12.0, 0.0, 1.0));
    }
    return light;
}

// What is met where there is no disk: its color, and how far off it is
vec4 bed(vec3 from, vec3 ray, float spread) {
    vec3 middle_ = vec3(0.0, LONG / 2.0, 0.0);
    vec2 outer = vec2(HALF + GUTTER, LONG / 2.0 + GUTTER);

    // The top of the rail, or down past it
    float t = (HIGH - from.z) / ray.z;
    vec2 over = abs((from + ray * t - middle_).xy) - outer;
    float past = max(over.x, over.y);
    if (ray.z >= 0.0 || past > RAIL) {
        // The room it is in: a dark floor, and a wall far behind it
        float down = ray.z < 0.0 ? (-0.85 - from.z) / ray.z : FAR;
        vec2 floor_ = (from + ray * down).xy;
        vec3 wall = mix(vec3(0.020, 0.013, 0.009), vec3(0.0075, 0.0055, 0.0045), clamp(ray.z * 4.0 + 0.3, 0.0, 1.0));
        vec3 ground = vec3(0.016, 0.010, 0.007) * (1.0 + 1.6 * exp(-abs(abs(floor_.x) - 0.5) * 2.5));
        return vec4(down > 14.0 ? wall : mix(ground, wall, smoothstep(6.0, 14.0, down)), min(down, FAR));
    }
    if (past > 0.0) {
        vec3 p = from + ray * t;
        // Rounded off at both its edges
        float lean = (past / RAIL - 0.5) * 2.0;
        vec3 out_ = over.x > over.y ? vec3(sign(p.x), 0.0, 0.0) : vec3(0.0, sign(p.y - middle_.y), 0.0);
        vec3 n = normalize(vec3(0.0, 0.0, 1.0) + out_ * lean * lean * lean * 1.3);
        return vec4(lit(Stuff(mahogany(p), 0.05, 60.0, 0.0), ray, n, 0.8, 1.0), t);
    }

    // The top of the board
    t = -from.z / ray.z;
    vec3 p = from + ray * t;
    if (abs(p.x) < HALF && p.y > 0.0 && p.y < LONG) {
        vec2 pixel = vec2(1.0, 1.0 / max(-ray.z, 0.05)) * spread * t;
        vec2 light = shaded(p);
        // Worn round at its edges, where it catches the light
        float edge = min(HALF - abs(p.x), min(p.y, LONG - p.y));
        vec3 n = vec3(0.0, 0.0, 1.0);
        vec3 color = lit(Stuff(maple(p.xy, pixel), 0.022, 260.0, 0.0), ray, n, light.x, light.y);

        // Polished under its wax, it shows a disk that stands on it
        vec3 back = vec3(ray.xy, -ray.z);
        float shows = 0.05 + 0.75 * pow(1.0 - max(-ray.z, 0.0), 5.0);
        for (int i = 0; i < 8; i++) {
            vec2 off = p.xy - at[i].xy;
            if (at[i].z < -0.001) continue;
            float a = dot(back.xy, back.xy);
            float b = dot(off, back.xy);
            float h = b * b - a * (dot(off, off) - R * R);
            if (h <= 0.0 || b > 0.0) continue;
            float up = (-b - sqrt(h)) / a * back.z;
            float within = smoothstep(0.0, 0.004, sqrt(h / a) - 0.001) * (1.0 - smoothstep(TALL * 0.75, TALL, up));
            vec3 dye = up < STEEL ? vec3(0.42, 0.43, 0.45) : made(capOf(at[i].w), at[i].w, vec3(off / R, 0.5)).dye;
            color = mix(color, dye * 0.8, within * shows);
        }
        return vec4(color * (1.0 + 0.35 * inked(edge, 0.0016, pixel.x)), t);
    }

    // The gutter: its carpet, or the inside of the cradle
    t = (-DEEP - from.z) / ray.z;
    p = from + ray * t;
    over = abs((p - middle_).xy) - outer;
    past = max(over.x, over.y);
    if (past > 0.0) {
        vec2 walls = (sign(ray.xy) * outer + middle_.xy - from.xy) / ray.xy;
        t = min(walls.x, walls.y);
        p = from + ray * t;
        vec3 n = walls.x < walls.y ? vec3(-sign(ray.x), 0.0, 0.0) : vec3(0.0, -sign(ray.y), 0.0);
        return vec4(lit(Stuff(mahogany(p), 0.04, 40.0, 0.0), ray, n, 0.25, 0.45 + 0.4 * smoothstep(-DEEP, HIGH, p.z)), t);
    }
    vec2 light = shaded(p);
    float from_ = max(abs(p.x) - HALF, max(-p.y, p.y - LONG));
    float open = 0.35 + 0.65 * smoothstep(0.0, 0.06, from_) * smoothstep(0.0, 0.035, -past);
    float sun = smoothstep(0.010, 0.040, p.x > 0.0 && abs(p.x) > HALF ? from_ : from_ + 0.02);
    return vec4(lit(Stuff(carpet(p.xy, spread * t), 0.0, 10.0, 0.0), ray, vec3(0.0, 0.0, 1.0), light.x * sun, light.y * open), t);
}
