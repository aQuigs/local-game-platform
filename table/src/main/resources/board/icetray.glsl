// Don't Break the Ice as it stands on a table: the frame, its ice, the bear and a mallet, traced for each point of the picture. The app and the page both
// draw it with this, each with a main of its own around traced(), in what GLSL and Android's AGSL have in common: loops and places in a list are constant,
// there are no derivatives, and nothing is newer than WebGL 1. All is measured in sides of a small cube from the inner near-left corner at the top of the
// ice: to the right, away and up, and seen as IceView has it, which comes before this. The frame and the mallet are after a photo of a 2006 game
// (commons.wikimedia.org/wiki/File:Don't_Break_the_Ice.jpg, Jenni Schalk, CC BY 2.0), the hollow cubes and the tabs in the frame after films of the 1969 one, and
// the bear after films and photos of the one of 1999.

// The middle of each block with half its width, and how it is turned, as a quaternion: one that is not has its top up. The last is the big one
uniform vec4 at[33];
uniform vec4 turn[33];
// Where the foot of the mallet is, and how far it is tipped back, in radians, or less than none where there is no mallet
uniform vec4 mallet;
// Which block is aimed at, or less than none
uniform float aimed;
// Where on the ice the mallet last came down, and how fresh its mark there is
uniform vec3 mark;
// Where in the picture a finger is shown, and how plain it is
uniform vec3 finger;

const float FAR = 1000.0;
const float APRON = 1.2;
const float RIM = 0.65;
const float SPLAY = 0.35;
const float SHELL = 0.07;
const vec3 SUN = vec3(-0.2335, 0.2141, 0.9485);

const vec3 ICE = vec3(0.86, 0.87, 0.86);
const vec3 BLUE = vec3(0.004, 0.24, 0.66);
const vec3 RED = vec3(1.10, 0.026, 0.008);
const vec3 YELLOW = vec3(0.95, 0.58, 0.01);
const vec3 INK = vec3(0.75, 0.02, 0.01);

const float NOTHING = 0.0;
const float BLOCK = 1.0;
const float FRAME = 2.0;
const float BEAR = 3.0;
const float MALLET = 4.0;

vec3 turned(vec4 q, vec3 v) { return v + 2.0 * cross(q.xyz, cross(q.xyz, v) + q.w * v); }
vec3 unturned(vec4 q, vec3 v) { return v + 2.0 * cross(q.xyz, cross(q.xyz, v) - q.w * v); }
vec3 halves(float wide) { return vec3(wide, wide, 0.5); }

// How far a block reaches up or down from its middle at the most: half its height, or more once it is turned
float reaching(vec4 q, float wide) { return 0.5 + min(4.0 * (abs(q.x) + abs(q.y)), 1.0) * (wide - 0.12); }

float box(vec3 p, vec3 size) {
    vec3 d = abs(p) - size;
    return length(max(d, 0.0)) + min(max(d.x, max(d.y, d.z)), 0.0);
}

float rod(vec3 p, vec3 a, vec3 b, float r) {
    vec3 along = b - a;
    return length(p - a - along * clamp(dot(p - a, along) / dot(along, along), 0.0, 1.0)) - r;
}

float melted(float a, float b, float k) {
    float h = max(k - abs(a - b), 0.0) / k;
    return min(a, b) - h * h * k * 0.25;
}

// How far along a ray the edge of a rounded box is that runs along the x of what it is given, after Inigo Quilez
float edge(vec3 corner, vec3 ray, float from, float reach, float r) {
    float a = dot(ray.yz, ray.yz);
    float b = dot(corner.yz, ray.yz);
    float h = b * b - a * (dot(corner.yz, corner.yz) - r * r);
    if (h <= 0.0) return FAR;
    h = (-b - sqrt(h)) / a;
    return h > 0.0 && abs(from + ray.x * h) < reach ? h : FAR;
}

float boxed(vec3 from, vec3 ray, vec3 size, float r) {
    vec3 m = 1.0 / ray;
    vec3 n = m * from;
    vec3 k = abs(m) * size;
    float near = max(max(-n.x - k.x, -n.y - k.y), -n.z - k.z);
    if (near > min(min(k.x - n.x, k.y - n.y), k.z - n.z) || near < 0.0) return FAR;

    vec3 p = from + near * ray;
    vec3 s = vec3(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0, p.z < 0.0 ? -1.0 : 1.0);
    vec3 inner = size - r;
    p = p * s - inner;
    p = max(p.xyz, p.yzx);
    if (min(min(p.x, p.y), p.z) < 0.0) return near;

    vec3 o = from * s;
    vec3 d = ray * s;
    vec3 c = o - inner;
    float b = dot(c, d);
    float h = b * b - dot(c, c) + r * r;
    float t = h > 0.0 ? -b - sqrt(h) : FAR;
    t = min(t, edge(c, d, o.x, inner.x, r));
    t = min(t, edge(c.yzx, d.yzx, o.y, inner.y, r));
    return min(t, edge(c.zxy, d.zxy, o.z, inner.z, r));
}

vec3 outOf(vec3 p, vec3 size, float r) { return sign(p) * normalize(max(abs(p) - size + r, 0.0001)); }

float egg(vec3 p, vec3 size) { return (length(p / size) - 1.0) * min(size.x, min(size.y, size.z)); }

// A skate from under the middle of its blade, with its toe along x
float skate(vec3 p) {
    float blade = box(p - vec3(-0.01, 0.0, 0.05), vec3(0.27, 0.018, 0.05));
    float sole = max(box(p - vec3(0.0, 0.0, 0.115), vec3(0.24, 0.035, 0.05)) - 0.085, abs(p.z - 0.115) - 0.018);
    float boot = melted(rod(p, vec3(0.22, 0.0, 0.20), vec3(-0.10, 0.0, 0.25), 0.115), rod(p, vec3(-0.12, 0.0, 0.24), vec3(-0.13, 0.0, 0.42), 0.145), 0.08);
    boot = min(boot, max(length(p.xy + vec2(0.13, 0.0)) - 0.170, abs(p.z - 0.45) - 0.03));
    return min(min(blade, sole), max(boot, 0.12 - p.z));
}

// The bear as he is molded, from between the ice and the skate he stands on, facing near: a leg kicked out, a thumb up, his other hand on his belly
float bear(vec3 p) {
    float skates = min(skate(vec3(-0.055 - p.x, p.y, p.z)), skate(vec3(0.355 - p.z, p.y - 0.12, 0.975 - p.x)));

    float belly = egg(p - vec3(0.15, -0.02, 0.94), vec3(0.35, 0.31, 0.45));
    float body = melted(belly, rod(p, vec3(0.02, 0.0, 1.23), vec3(0.27, 0.0, 1.25), 0.18), 0.10);
    body = melted(body, rod(p, vec3(0.075, 0.0, 0.38), vec3(0.09, 0.0, 0.70), 0.155), 0.08);
    body = melted(body, rod(p, vec3(0.28, 0.05, 0.68), vec3(0.56, 0.12, 0.49), 0.155), 0.10);
    body = melted(body, min(rod(p, vec3(-0.06, -0.02, 1.25), vec3(-0.38, -0.07, 1.46), 0.105), rod(p, vec3(0.38, 0.0, 1.27), vec3(0.59, -0.05, 1.04), 0.105)), 0.05);
    body = min(body, rod(p, vec3(0.59, -0.05, 1.04), vec3(0.36, -0.29, 0.97), 0.10));

    vec3 cuff = p - vec3(-0.41, -0.075, 1.48);
    float along = dot(cuff, vec3(-0.83, -0.13, 0.54));
    float hands = max(length(cuff - along * vec3(-0.83, -0.13, 0.54)) - 0.135, abs(along) - 0.03);
    hands = min(hands, min(egg(p - vec3(-0.58, -0.10, 1.62), vec3(0.165, 0.13, 0.155)), egg(p - vec3(0.20, -0.33, 0.95), vec3(0.19, 0.12, 0.16))));
    hands = melted(hands, rod(p, vec3(-0.47, -0.10, 1.62), vec3(-0.42, -0.10, 1.85), 0.055), 0.03);

    // A scarf, with an end that comes out from under his hand
    vec3 neck = p - vec3(0.10, -0.03, 1.42);
    vec2 end = vec2(p.x - 0.17, p.z - 0.76);
    end = vec2(end.x * 0.80 + end.y * 0.60, end.y * 0.80 - end.x * 0.60);
    float scarf = -melted(-max(belly - 0.045, p.y), 0.10 - length(max(abs(end) - vec2(0.12, 0.02), 0.0)), 0.03);
    scarf = min(scarf, length(vec2(length(neck.xy) - 0.20, neck.z + 0.25 * neck.y)) - 0.065);

    vec3 h = p - vec3(0.10, -0.02, 1.82);
    h = vec3(h.x * 0.99 + h.z * 0.13, h.y, h.z * 0.99 - h.x * 0.13);
    float head = melted(egg(h, vec3(0.255, 0.24, 0.30)), box(h - vec3(0.0, -0.17, -0.13), vec3(0.09, 0.08, 0.02)) - 0.14, 0.04);
    // He grins from ear to ear
    head += 0.02 * step(h.y, 0.02) * (1.0 - smoothstep(0.006, 0.024, abs(h.z + 0.215 - 1.3 * h.x * h.x)));
    head = min(head, min(length(h - vec3(0.02, -0.40, -0.06)) - 0.05, length(vec3(abs(h.x) - 0.085, h.y + 0.205, h.z - 0.075)) - 0.048));
    head = min(head, melted(egg(vec3(abs(h.x) - 0.265, h.y - 0.02, h.z - 0.11), vec3(0.09, 0.055, 0.09)), head, 0.03));

    return min(min(min(body, hands), skates), min(scarf, head));
}

// A mallet whose foot is at the origin: a spool with a disc at either end, and its long handle from the middle of it to the hand, all of which is seen even
// over the front row
const vec3 HAND = vec3(4.5, -2.8, 1.5);
const float SPOOL = 1.5;

float hammer(vec3 p) {
    float r = length(p.xy);
    float discs = length(max(vec2(r - 0.19, abs(abs(p.z - SPOOL / 2.0) - SPOOL / 2.0 + 0.03) - 0.02), 0.0)) - 0.015;
    float shaft = max(max(abs(p.x), abs(p.y)) - 0.11, abs(p.z - SPOOL / 2.0) - SPOOL / 2.0 + 0.03);
    shaft = max(shaft, -max(abs(p.x) - 0.055, 0.085 - abs(p.y)));
    return min(min(discs, shaft - 0.01), rod(p, vec3(0.0, 0.0, SPOOL / 2.0), HAND, 0.075));
}

// Tipped back about its foot, as an arm that is raised tips it
vec3 tipped(vec3 v, float by) {
    vec3 axis = vec3(0.528, 0.849, 0.0);
    return v * cos(by) + cross(axis, v) * sin(by) + axis * dot(axis, v) * (1.0 - cos(by));
}

vec3 onMallet(vec3 p) { return tipped(p - mallet.xyz, -mallet.w); }
vec3 ofMallet(vec3 p) { return mallet.xyz + tipped(p, mallet.w); }

// On the big block, with the bear in the slot in its middle, turned a little to the right
vec3 onBear(vec3 p) {
    vec3 q = unturned(turn[32], p - at[32].xyz) - vec3(0.0, 0.0, 0.5);
    return vec3(q.x * 0.96 + q.y * 0.28, q.y * 0.96 - q.x * 0.28, q.z);
}

vec3 offBear(vec3 n) { return turned(turn[32], vec3(n.x * 0.96 - n.y * 0.28, n.y * 0.96 + n.x * 0.28, n.z)); }

// How far from the frame a place is, but for its legs
float fromFrame(vec3 p) {
    float wide = max(abs(p.x - 3.0), abs(p.y - 3.0));
    vec2 d = vec2(max(wide - 3.0 - RIM, 3.0 - wide), abs(p.z + APRON / 2.0) - APRON / 2.0);
    return length(max(d, 0.0)) + min(max(d.x, d.y), 0.0);
}

// How much of the sun a place gets past the ice and the frame
float sunlit(vec3 p) {
    float sun = 1.0;
    for (int i = 0; i < 33; i++) {
        vec3 to = at[i].xyz - p;
        float along = dot(to, SUN);
        float reach = i == 32 ? 1.6 : 0.95;
        if (to.z + reaching(turn[i], at[i].w) < 0.01 || along < -reach || dot(to, to) - along * along > reach * reach) continue;

        vec3 m = 1.0 / (unturned(turn[i], SUN) + 0.0001);
        vec3 n = m * unturned(turn[i], -to);
        vec3 k = abs(m) * (halves(at[i].w) + vec3(0.03, 0.03, -0.02));
        float near = max(max(max(-n.x - k.x, -n.y - k.y), -n.z - k.z), 0.0);
        float far = min(min(k.x - n.x, k.y - n.y), k.z - n.z);
        // The longer the way through it, the deeper in its shadow, whose rim is the softer the farther off it is
        sun = min(sun, 1.0 - smoothstep(0.0, 0.10 + 0.22 * near, far - near));
    }
    for (int i = 0; i < 3; i++) {
        float up = -APRON * float(i) / 2.0 - p.z;
        if (up < 0.02) continue;
        vec2 on = abs(p.xy + SUN.xy * up / SUN.z - 3.0);
        float wide = max(on.x, on.y);
        float soft = 0.03 + 0.07 * up;
        sun = min(sun, 1.0 - smoothstep(-soft, soft, min(3.0 + RIM - wide, wide - 3.0)));
    }
    return sun;
}

// How near the way from a place comes to a rod, and how clear it is past one
float missing(vec3 p, vec3 way, vec3 a, vec3 b) {
    vec3 u = b - a;
    vec3 w = p - a;
    float us = dot(u, way);
    vec3 q = a + u * clamp((dot(u, w) - us * dot(way, w)) / (dot(u, u) - us * us), 0.0, 1.0) - p;
    return length(q - way * max(dot(q, way), 0.0));
}

float passing(vec3 p, vec3 way, vec3 a, vec3 b, float r) { return smoothstep(r - 0.05, r + 0.10, missing(p, way, a, b)); }

float byTheBear(vec3 p, vec3 way) {
    vec3 up = at[32].xyz + turned(turn[32], vec3(0.0, 0.0, 0.5));
    vec3 belly = up + offBear(vec3(0.1, 0.0, 1.0)) - p;
    belly -= way * max(dot(belly, way), 0.0);
    if (dot(belly, belly) > 1.7) return 1.0;

    float sun = min(passing(p, way, up + offBear(vec3(0.12, 0.0, 0.75)), up + offBear(vec3(0.14, 0.0, 1.25)), 0.27), passing(p, way, up + offBear(vec3(0.10, -0.08, 1.70)), up + offBear(vec3(0.10, 0.0, 1.85)), 0.24));
    sun = min(sun, min(passing(p, way, up + offBear(vec3(0.07, 0.0, 0.10)), up + offBear(vec3(0.08, 0.0, 0.60)), 0.14), passing(p, way, up + offBear(vec3(0.30, 0.05, 0.62)), up + offBear(vec3(0.80, 0.12, 0.42)), 0.16)));
    sun = min(sun, passing(p, way, up + offBear(vec3(-0.30, 0.0, 0.08)), up + offBear(vec3(0.18, 0.0, 0.08)), 0.09));
    return min(sun, passing(p, way, up + offBear(vec3(-0.05, 0.0, 1.25)), up + offBear(vec3(-0.60, -0.09, 1.62)), 0.12));
}

float byTheMallet(vec3 p) {
    if (mallet.w < 0.0) return 1.0;
    return min(passing(p, SUN, mallet.xyz, ofMallet(vec3(0.0, 0.0, SPOOL)), 0.15), passing(p, SUN, ofMallet(vec3(0.0, 0.0, SPOOL / 2.0)), ofMallet(HAND), 0.07));
}

// How open a place is to the light from all around, by how near other things are along its normal
float open(vec3 p, vec3 n) {
    const vec3 STEPS = vec3(0.10, 0.30, 0.75);
    vec3 near = min(vec3(fromFrame(p + n * STEPS.x), fromFrame(p + n * STEPS.y), fromFrame(p + n * STEPS.z)), p.z + n.z * STEPS - TABLE);
    for (int i = 0; i < 33; i++) {
        vec3 to = p - at[i].xyz;
        float reach = i == 32 ? 2.2 : 1.6;
        if (dot(to, to) > reach * reach || n.z > 0.99 && to.z > reaching(turn[i], at[i].w) - 0.01) continue;
        vec3 q = unturned(turn[i], to);
        vec3 m = unturned(turn[i], n);
        vec3 size = halves(at[i].w);
        near = min(near, vec3(box(q + m * STEPS.x, size), box(q + m * STEPS.y, size), box(q + m * STEPS.z, size)));
    }
    return 1.0 - dot(clamp(1.0 - near / STEPS, 0.0, 1.0), vec3(0.28, 0.34, 0.30));
}

// What plastic mirrors: a room with a bright ceiling, and a window to the far left
vec3 room(vec3 ray) {
    float window = (1.0 - smoothstep(0.0, 0.30, max(abs(ray.x + 0.36) - 0.18, abs(ray.y - 0.60) - 0.10))) * step(0.0, ray.z);
    return mix(vec3(0.10, 0.10, 0.11), vec3(0.75, 0.78, 0.82), smoothstep(-0.2, 0.9, ray.z)) + vec3(2.6, 2.6, 2.5) * window;
}

float hash(float n) { return fract(sin(n * 127.1) * 43758.5453); }

vec3 plastic(vec3 color, vec3 ray, vec3 n, float sun, float sky, float gloss) {
    vec3 light = vec3(1.0, 0.97, 0.92) * 0.78 * max(dot(n, SUN), 0.0) * sun + mix(vec3(0.20, 0.19, 0.18), vec3(0.42, 0.44, 0.47), n.z * 0.5 + 0.5) * sky;
    vec3 back = reflect(ray, n);
    float mirrors = gloss * (0.04 + 0.5 * pow(1.0 - max(-dot(ray, n), 0.0), 5.0));
    return color * light + room(back) * mirrors * sky + 0.55 * gloss * sun * pow(max(dot(back, SUN), 0.0), 90.0);
}

// What the eye meets at a point of the picture, as its color and how much it covers of what is behind the whole
vec4 met(vec2 point) {
    vec2 aside = vec2(point.x - MIDDLE.x, MIDDLE.y - point.y) / FOCAL;
    vec3 ray = normalize(vec3(aside.x, aside.y * SIN + COS, aside.y * COS - SIN));
    float t = (TABLE - EYE.z) / ray.z;
    float kind = NOTHING;
    vec3 n = vec3(0.0, 0.0, 1.0);
    vec3 dye = BLUE;
    vec3 local = vec3(0.0);
    float which = 0.0;
    vec4 place = vec4(0.0);
    vec4 q = vec4(0.0, 0.0, 0.0, 1.0);

    for (int i = 0; i < 33; i++) {
        vec3 to = at[i].xyz - EYE;
        float along = dot(to, ray);
        float reach = i == 32 ? 1.51 : 0.87;
        if (along - reach > t || dot(to, to) - along * along > reach * reach) continue;
        float hit = boxed(unturned(turn[i], -to), unturned(turn[i], ray), halves(at[i].w), 0.06);
        if (hit < t) {
            t = hit;
            kind = BLOCK;
            which = float(i);
            place = at[i];
            q = turn[i];
        }
    }

    float inside = 1.0;
    if (kind == BLOCK) {
        vec3 size = halves(place.w);
        vec3 from = unturned(q, EYE - place.xyz);
        vec3 way = unturned(q, ray);
        vec2 hole = size.xy - SHELL;
        local = from + way * t;
        n = outOf(local, size, 0.06);
        if (local.z < -0.44 && max(abs(local.x) - hole.x, abs(local.y) - hole.y) < 0.0) {
            // In at its open side, and on to a wall of the hollow or the inside of its top
            vec3 walls = (sign(way) * vec3(hole, 0.5 - SHELL) - from) / way;
            t = min(walls.x, min(walls.y, walls.z));
            local = from + way * t;
            n = -sign(way) * vec3(t == walls.x ? 1.0 : 0.0, t == walls.y ? 1.0 : 0.0, t == walls.z ? 1.0 : 0.0);
            inside = mix(0.90, 0.55, clamp(local.z + 0.5, 0.0, 1.0));
        }
        n = turned(q, n);
    }

    // The frame: its rim and apron, or a wall of its opening
    vec3 middle = vec3(3.0, 3.0, -APRON / 2.0);
    vec3 size = vec3(3.0 + RIM, 3.0 + RIM, APRON / 2.0);
    float slots = 0.0;
    float hit = boxed(EYE - middle, ray, size, 0.10);
    if (hit < FAR) {
        vec3 on = EYE + ray * hit - middle;
        vec3 side = abs(on.x) > abs(on.y) ? vec3(sign(on.x), 0.0, 0.0) : vec3(0.0, sign(on.y), 0.0);
        float past = max(abs(on.x), abs(on.y)) - 3.0;
        vec3 m = outOf(on, size, 0.10);
        // Rounded where it turns down into its opening
        if (on.z > 0.5 && past < 0.06) m = normalize(vec3(0.0, 0.0, 1.0) - side * (1.0 - past / 0.06));
        if (on.z > 0.5 && past < 0.0) {
            vec2 walls = (sign(ray.xy) * 3.0 + 3.0 - EYE.xy) / ray.xy;
            hit = min(walls.x, walls.y);
            on = EYE + ray * hit;
            m = walls.x < walls.y ? vec3(-sign(ray.x), 0.0, 0.0) : vec3(0.0, -sign(ray.y), 0.0);
            if (on.z < -APRON) hit = FAR;
            // Slots cut the wall into a springy tab for each line of blocks
            float along = abs(fract((walls.x < walls.y ? on.y : on.x) + 0.5) - 0.5);
            slots = (1.0 - smoothstep(0.02, 0.05, along)) * smoothstep(0.16, 0.20, -on.z);
        }
        if (hit < t) {
            t = hit;
            kind = FRAME;
            dye = BLUE * (1.0 - 0.75 * slots);
            n = m;
        }
    }

    // Its legs, each of two plates that lean out a little farther the lower they are, wide under the apron and narrow above the foot
    for (int i = 0; i < 8; i++) {
        if (EYE.z + ray.z * t > -APRON + 0.2) break;
        float k = float(i);
        vec2 s = vec2(mod(k, 2.0), mod(floor(k / 2.0), 2.0)) * 2.0 - 1.0;
        bool isSide = i > 3;
        vec3 from = isSide ? EYE.yxz : EYE;
        vec3 way = isSide ? ray.yxz : ray;
        float lean = SPLAY / (-TABLE - APRON);
        float leg = (3.0 + s.y * (3.0 + RIM) - from.y + s.y * lean * (-from.z - APRON)) / (way.y + s.y * lean * way.z);
        vec3 on = from + way * leg;
        float low = (-on.z - APRON) / (-TABLE - APRON);
        float in_ = 3.0 + RIM - 0.01 + SPLAY * low - (on.x - 3.0) * s.x;
        if (leg > 0.0 && leg < t + 0.02 && low > -0.05 && low < 1.0 && in_ > 0.0 && in_ < mix(1.15, 0.80, low) + 0.12 * (1.0 - smoothstep(0.0, 0.12, low))) {
            t = leg;
            kind = FRAME;
            dye = BLUE;
            n = normalize(vec3(0.0, s.y, lean)) * (s.y * way.y > 0.0 ? -1.0 : 1.0);
            if (isSide) n = n.yxz;
        }
    }

    // The bear and the mallet are walked up to, where the ray comes near them at all
    vec2 e = vec2(0.006, -0.006);
    vec3 belly = at[32].xyz + turned(turn[32], vec3(0.1, 0.0, 1.5)) - EYE;
    float along = dot(belly, ray);
    if (dot(belly, belly) - along * along < 1.65) {
        float far = along - 1.3;
        for (int i = 0; i < 40; i++) {
            float d = bear(onBear(EYE + ray * far));
            if (d < 0.004 || far > along + 1.3) break;
            far += d * 0.9;
        }
        if (far < min(t, along + 1.3)) {
            vec3 p = onBear(EYE + ray * far);
            t = far;
            kind = BEAR;
            dye = RED;
            n = offBear(normalize(e.xyy * bear(p + e.xyy) + e.yyx * bear(p + e.yyx) + e.yxy * bear(p + e.yxy) + e.xxx * bear(p + e.xxx)));
        }
    }
    if (mallet.w >= 0.0 && min(missing(EYE, ray, mallet.xyz, ofMallet(vec3(0.0, 0.0, SPOOL))) - 0.13, missing(EYE, ray, ofMallet(vec3(0.0, 0.0, SPOOL / 2.0)), ofMallet(HAND))) < 0.09) {
        float far = 5.0;
        for (int i = 0; i < 48; i++) {
            float d = hammer(onMallet(EYE + ray * far));
            if (d < 0.004 || far > t) break;
            far += d * 0.95;
        }
        if (far < t) {
            vec3 p = onMallet(EYE + ray * far);
            t = far;
            kind = MALLET;
            dye = YELLOW;
            n = tipped(normalize(e.xyy * hammer(p + e.xyy) + e.yyx * hammer(p + e.yyx) + e.yxy * hammer(p + e.yxy) + e.xxx * hammer(p + e.xxx)), mallet.w);
        }
    }

    vec3 p = EYE + ray * t + n * 0.003;
    float sky = open(p, n);
    float sun = min(sunlit(p), min(kind == BEAR ? 1.0 : byTheBear(p, SUN), kind == MALLET ? 1.0 : byTheMallet(p)));
    if (kind == NOTHING) return vec4(0.0, 0.0, 0.0, 1.0 - (0.45 + 0.55 * sky) * (0.55 + 0.45 * sun));

    vec3 color;
    if (kind == BLOCK) {
        bool isIn = inside < 1.0;
        // No two sit quite alike, so each mirrors the room its own way
        vec3 askew = isIn ? vec3(0.0) : (vec3(hash(which + 0.3), hash(which + 7.7), 0.5) - 0.5) * 0.22;
        // Light goes a little way into it, so that its shade is never dark
        color = plastic(ICE, ray, normalize(n + askew), isIn ? 0.0 : sun, sky * inside, 1.8) + ICE * 0.06 * inside;
        if (which == 32.0 && local.z > 0.49) color = mix(RED * 0.7, color, 0.8 + 0.2 * byTheBear(p, reflect(ray, n)));
        if (which == aimed && local.z > 0.49) {
            float from = length(local.xy);
            color = mix(color, INK * (0.4 + 0.6 * sun), 1.0 - smoothstep(0.018, 0.028, min(abs(from - 0.33), abs(from - 0.17))));
        }
        if (mark.z > 0.0 && local.z > 0.49 && p.z > -1.0) {
            float from = length(p.xy - mark.xy);
            color *= 1.0 - mark.z * (0.10 * (1.0 - smoothstep(0.17, 0.20, from)) + 0.28 * (1.0 - smoothstep(0.01, 0.04, abs(from - 0.19))));
        }
    } else {
        color = plastic(dye, ray, n, sun, sky, 1.2);
    }

    color = color * (1.0 + color * 0.12) / (1.0 + color * 0.35);
    // Its handle may reach out of the picture, which nothing else does
    float seen = kind == MALLET ? smoothstep(0.0, 40.0, 1000.0 - point.x) : 1.0;
    return vec4(pow(clamp(color * 1.05, 0.0, 1.0), vec3(1.0 / 2.2)), 1.0) * seen;
}

// The whole with a finger over it, as a phone shows touches
vec4 traced(vec2 point) {
    vec4 color = met(point);
    if (finger.z <= 0.0) return color;
    float from = length(point - finger.xy);
    color = mix(color, vec4(0.1, 0.1, 0.12, 1.0), finger.z * 0.35 * (1.0 - smoothstep(36.0, 40.0, from)));
    return mix(color, vec4(1.0), finger.z * 0.9 * (1.0 - smoothstep(2.0, 4.0, abs(from - 38.0))));
}
