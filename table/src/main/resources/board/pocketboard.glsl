// A square board with a pocket in each corner, its rings and cue, after photos of Swedish couronne boards: a hard board in a frame of wood, printed with the lines to
// shoot from, on a dark table by a window. All is in meters from the middle of the board: to the right, up it as it is seen from above, and up from where the rings
// slide. The sizes that the rules go by and what it is made of come before it, as PocketBoard and PocketMake have them. It comes after cue.glsl.

// Where the middle of each ring's foot is, with 0 for the cue ring, 1 or 2 for its team, or less than 0 for one that is not there
uniform vec4 at[31];
// Whether it is shown where the cue ring would go
uniform float hasAim;

const float RIM = 0.021;
const float UNDER = -0.048;
const vec3 LAMP = vec3(-0.45, 0.75, 1.55);
const vec3 WARM = vec3(1.0, 0.955, 0.875);

// How far a ring reaches around its middle, how far its hole does, and how high it is
vec3 sized(float kind) { return kind < 0.5 ? vec3(CUE_RING, HOLLOW * CUE_RING / RING, TALL * 1.12) : vec3(RING, HOLLOW, TALL); }

vec3 grain(vec2 p, vec3 dark, vec3 light) {
    float g = noise(p * vec2(5.0, 210.0)) * 0.5 + noise(p * vec2(2.2, 64.0) + 9.0) * 0.5;
    return mix(dark, light, mix(g, 0.5 + 0.5 * sin(noise(p * vec2(2.6, 11.0) + 3.0) * 26.0), 0.22));
}

// What is mirrored that way: a room with a window
vec3 mirrored(vec3 ray) {
    vec2 w = ray.xy / max(ray.z, 0.05);
    float window = smoothstep(0.03, -0.03, max(abs(w.x + 0.55) - 0.34, abs(w.y - 0.75) - 0.42)) * step(0.05, ray.z);
    return mix(vec3(0.050, 0.042, 0.036), vec3(0.16, 0.155, 0.15), clamp(ray.z, 0.0, 1.0)) + vec3(3.2, 3.3, 3.4) * window * (1.0 - 0.8 * smoothstep(0.03, 0.015, abs(w.x + 0.55)));
}

// How much of the lamp a ring keeps from there, whose light comes so far aside for each meter up, and how open it leaves it to all else
vec2 dimmed(vec3 p, vec2 way, vec4 ring) {
    if (ring.w < 0.0) return vec2(0.0, 1.0);
    vec3 size = sized(ring.w);
    vec2 to = p.xy - ring.xy;
    float up = ring.z + size.z - p.z;
    vec2 top = to + way * up;
    vec2 foot = to + way * max(ring.z - p.z, 0.0);
    vec2 along = top - foot;
    float off = length(foot + along * clamp(-dot(foot, along) / max(dot(along, along), 0.0000001), 0.0, 1.0));
    float soft = 0.0006 + 0.10 * up;
    // From the edge of its wood, or less than 0 under that
    float gap = abs(length(to) - (size.x + size.y) * 0.5) - (size.x - size.y) * 0.5;
    return vec2(
        (1.0 - smoothstep(size.x - soft * 0.5, size.x + soft, off)) * smoothstep(size.y * 0.4, size.y + soft, length(top)),
        gap < 0.0 ? 0.20 : 1.0 - 0.60 * exp(-gap * 130.0) - 0.20 * exp(-gap * 1500.0)
    );
}

// How much light comes there from the lamp past the rings, the cue and the board, and how open it is to all else, for a point of the ring with its foot at [own], if any
vec2 shaded(vec3 p, vec4 own) {
    vec3 light = normalize(LAMP - p);
    vec2 way = light.xy / light.z;

    // The nearest two in the way of the light, and only then what they do to it, or a phone would work that out for each of them
    vec4 first = vec4(0.0, 0.0, 0.0, -1.0);
    vec4 second = first;
    vec2 near = vec2(0.0025);
    vec2 toward = p.xy + way * TALL * 0.5;
    for (int i = 0; i < 31; i++) {
        vec4 ring = at[i];
        vec2 to = toward - ring.xy;
        float off = dot(to, to);
        // Nested, as some graphics chips take far longer to skip a turn
        if (off < near.y) {
            if (ring.w >= 0.0 && ring.z + TALL > p.z && distance(own.xyz, ring.xyz) > 0.0001) {
                if (off < near.x) {
                    near = vec2(off, near.x);
                    second = first;
                    first = ring;
                } else {
                    near.y = off;
                    second = ring;
                }
            }
        }
    }
    vec2 one = dimmed(p, way, first);
    vec2 other = dimmed(p, way, second);
    float dark = max(one.x, other.x);
    float open = one.y * other.y;

    float over = max(abs(p.x), abs(p.y));
    if (p.z < RIM - 0.0005 && over < INNER + 0.001) {
        vec2 out_ = abs(p.xy + way * (RIM - p.z));
        float soft = 0.0008 + 0.08 * (RIM - p.z);
        dark = max(dark, smoothstep(-soft, soft, max(out_.x, out_.y) - INNER));
        open *= 1.0 - 0.40 * exp((over - INNER) * 85.0);
    }
    if (p.z < -0.0005 && over < INNER) {
        vec2 mouth = sign(p.xy) * POCKET;
        float soft = 0.0008 - 0.10 * p.z;
        dark = max(dark, smoothstep(-soft, soft, length(p.xy - way * p.z - mouth) - HOLE));
        open *= mix(1.0, 0.42, clamp(-p.z / DEEP, 0.0, 1.0)) * (1.0 - 0.35 * exp((length(p.xy - mouth) - HOLE) * 90.0));
    }
    if (tip.w >= 0.0) {
        // Where the light passes nearest the cue
        vec3 across = cross(light, butt);
        float square = max(dot(across, across), 0.0001);
        vec3 to = tip.xyz - p;
        float s = dot(cross(to, light), across) / square;
        float up = dot(cross(to, butt), across) / square;
        float soft = 0.0008 + 0.09 * max(up, 0.0);
        dark = max(dark, (1.0 - smoothstep(0.0065 - soft, 0.0065 + soft, abs(dot(to, across)) / sqrt(square))) * min(0.0065 / soft, 1.0) * step(0.0, up) * step(0.0, s) * step(s, CUE));
    }
    return vec2(1.0 - dark, open);
}

vec3 polished(vec3 dye, float gloss, float metal, vec3 p, vec3 ray, vec3 n, vec2 light) {
    vec3 to = LAMP - p;
    float off = dot(to, to);
    float lit = max(dot(n, to), 0.0) * 2.30 / (off * sqrt(off)) * light.x;
    vec3 seen = dye * (WARM * lit + vec3(0.27, 0.275, 0.29) * light.y * (0.65 + 0.35 * n.z));
    vec3 room = mirrored(reflect(ray, n)) * light.y;
    float edge = pow(1.0 - clamp(-dot(ray, n), 0.0, 1.0), 5.0);
    seen = mix(seen, dye * (room * 2.2 + 0.08 + lit * 0.25), metal);
    return seen + room * (gloss + (1.0 - gloss) * 0.55 * edge) * step(0.001, gloss) + vec3(0.30, 0.29, 0.28) * (0.02 + 0.20 * edge) * light.y * step(gloss, 0.001);
}

float lined(vec2 p, float pixel) {
    vec2 q = abs(p);
    float on = min(q.x, q.y) < SPOT_AT ? inked(max(q.x, q.y) - LINE, 0.0017, pixel) : 0.0;
    return max(on, max(inked(length(q - SPOT_AT) - SPOT, 0.0017, pixel), inked(length(p) - MIDDLE, 0.0017, pixel)));
}

vec3 surfaced(vec2 p) {
    if (MADE == WOOD) return grain(p + 8.0, SURFACE_DARK, SURFACE_LIGHT);
    if (MADE == MARBLE) {
        float warp = noise(p * 5.0) * 2.2 + noise(p * 13.0 + 7.0) * 0.8;
        float vein = pow(1.0 - abs(sin((p.x * 1.1 + p.y * 0.8) * 7.0 + warp * 2.3)), 7.0) + 0.45 * pow(1.0 - abs(sin((p.x - p.y * 1.4) * 9.0 + warp * 3.1 + 2.0)), 12.0);
        return mix(SURFACE_DARK, SURFACE_LIGHT, clamp(vein * (0.35 + 0.65 * noise(p * 6.0 + 20.0)), 0.0, 1.0));
    }
    if (MADE == PAINT) return SURFACE_DARK * (0.97 + 0.06 * noise(p * 260.0)) * (0.95 + 0.10 * noise(p * 6.0));
    float blot = noise(p * 7.0) * 0.5 + noise(p * 19.0 + 4.0) * 0.3 + noise(p * 300.0) * 0.2;
    // Flour rubbed in, for the rings to slide
    return mix(mix(SURFACE_DARK, SURFACE_LIGHT, blot), vec3(0.86, 0.82, 0.74), 0.10 * smoothstep(0.35, 0.8, noise(p * 5.0 + 60.0)));
}

// What a ray meets, before any light falls on it, as that is worked out only for what is seen in the end, or a phone would work it out for all of these
struct Met {
    float t;
    vec3 n;
    vec3 dye;
    float gloss;
    float metal;
    // How much it keeps of the light from the lamp and of all else that comes there, and whether that is all of it, off the board
    vec2 light;
    bool isBeside;
    // The ring that it is of, if any
    vec4 own;
    // How much of the line that shows where the cue ring would go covers it
    float ink;
};

// What is met where there is neither ring nor cue
Met board(vec3 from, vec3 ray, float spread) {
    const float OUTER = INNER + FRAME;
    Met met;
    met.n = vec3(0.0, 0.0, 1.0);
    met.gloss = 0.0;
    met.metal = 0.0;
    met.light = vec2(1.0);
    met.isBeside = false;
    met.own = vec4(FAR);
    met.ink = 0.0;

    float t = (RIM - from.z) / ray.z;
    vec3 p = from + ray * t;
    float slant = 1.0 / sqrt(max(-ray.z, 0.05));
    float over = max(abs(p.x), abs(p.y));

    if (over > OUTER) {
        vec2 sides = (-sign(ray.xy) * OUTER - from.xy) / ray.xy;
        t = max(sides.x, sides.y);
        p = from + ray * t;
        met.isBeside = true;
        if (t > 0.0 && p.z < RIM && p.z > UNDER && max(abs(p.x), abs(p.y)) < OUTER + 0.0005) {
            met.t = t;
            met.n = sides.x > sides.y ? vec3(-sign(ray.x), 0.0, 0.0) : vec3(0.0, -sign(ray.y), 0.0);
            met.dye = grain(vec2(p.x + p.y, p.z), FRAME_DARK, FRAME_LIGHT) * 0.35;
            met.light.y = smoothstep(UNDER - 0.02, RIM, p.z);
            return met;
        }
        // The table that it lies on, with its planks
        met.t = (UNDER - from.z) / ray.z;
        p = from + ray * met.t;
        float plank = floor(p.x / 0.17);
        met.dye = grain(vec2(p.y + plank * 3.1, p.x), vec3(0.013, 0.0060, 0.0032), vec3(0.028, 0.0135, 0.0070)) * (0.85 + 0.3 * hash(plank)) * (1.0 - 0.7 * inked(fract(p.x / 0.17) * 0.17, 0.0008, spread * met.t * slant));
        vec2 lit = abs(p.xy + (LAMP.xy - p.xy) * ((RIM - UNDER) * 0.6 / (LAMP.z - UNDER))) - OUTER;
        met.light = vec2(smoothstep(-0.012, 0.012, max(lit.x, lit.y)), 0.35 + 0.65 * smoothstep(0.0, 0.09, max(abs(p.x), abs(p.y)) - OUTER));
        return met;
    }
    if (over > INNER) {
        bool isSide = abs(p.x) > abs(p.y);
        met.t = t;
        met.dye = grain(isSide ? p.yx : p.xy, FRAME_DARK, FRAME_LIGHT) * (1.0 - 0.45 * inked(abs(p.x) - abs(p.y), 0.0004, spread * t * slant));
        // Dark and rounded at its edge
        met.dye *= over > OUTER - 0.003 ? 0.3 : 1.0;
        float lean = smoothstep(0.004, 0.0, over - INNER) * -0.6 + smoothstep(0.005, 0.0, OUTER - over) * 0.8;
        met.n = normalize(vec3((isSide ? vec2(sign(p.x), 0.0) : vec2(0.0, sign(p.y))) * lean, 1.0));
        return met;
    }

    // Down to where the rings slide, unless the frame is met before
    vec2 walls = (sign(ray.xy) * INNER - from.xy) / ray.xy;
    float wall = min(walls.x, walls.y);
    t = -from.z / ray.z;
    if (wall < t) {
        p = from + ray * wall;
        met.t = wall;
        met.n = walls.x < walls.y ? vec3(-sign(ray.x), 0.0, 0.0) : vec3(0.0, -sign(ray.y), 0.0);
        met.dye = grain(vec2(p.x + p.y, p.z), FRAME_DARK, FRAME_LIGHT);
        return met;
    }

    p = from + ray * t;
    float pixel = spread * t * slant;
    vec2 mouth = sign(p.xy) * POCKET;
    vec2 off = p.xy - mouth;
    if (dot(off, off) > HOLE * HOLE) {
        met.t = t;
        met.dye = mix(surfaced(p.xy), INK, lined(p.xy, pixel) * 0.94);
        if (hasAim > 0.0) {
            vec2 way = normalize(aim.zw - aim.xy);
            float on = step(CUE_RING * 1.15, dot(p.xy - aim.xy, way)) * step(CUE_RING, length(p.xy - aim.zw));
            met.ink = 0.9 * max(inked(stroke(p.xy, aim.xy, aim.zw), 0.0011, pixel) * on, inked(length(p.xy - aim.zw) - CUE_RING, 0.0011, pixel));
        }
        return met;
    }

    // Into a pocket: its wall, or its bottom
    float a = max(dot(ray.xy, ray.xy), 0.000001);
    float b = dot(off, ray.xy);
    float side = t + (-b + sqrt(max(b * b - a * (dot(off, off) - HOLE * HOLE), 0.0))) / a;
    float bottom = (-DEEP - from.z) / ray.z;
    met.t = min(side, bottom);
    p = from + ray * met.t;
    if (side < bottom) met.n = vec3((mouth - p.xy) / HOLE, 0.0);
    met.dye = side < bottom && p.z > -0.006 ? FRAME_DARK * 0.6 : CUP;
    return met;
}

float wide(float s) { return mix(0.0058, 0.0074, clamp(s / 0.6, 0.0, 1.0)) + smoothstep(0.628, 0.655, s) * 0.0035 + 0.0028 * smoothstep(0.69, 0.84, s); }

vec3 stained(float s, float around, vec3 p, vec3 ray, vec3 n) { return polished(grain(vec2(s, around * 0.02), vec3(0.62, 0.42, 0.20), vec3(0.80, 0.63, 0.40)), 0.012, 0.0, p, ray, n, vec2(1.0)); }

// Across and up from the middle of a ring's wood, whose edges are rounded, how far a point there is from it, and which way
vec3 rounded(vec3 p, vec4 ring) {
    vec3 size = sized(ring.w);
    vec2 q = vec2(length(p.xy - ring.xy) - (size.x + size.y) * 0.5, p.z - ring.z - size.z * 0.5);
    vec2 half_ = vec2(size.x - size.y, size.z) * 0.5;
    float r = min(half_.x, half_.y) * 0.80;
    vec2 d = abs(q) - half_ + r;
    vec2 out_ = min(d.x, d.y) > 0.0 ? normalize(d) : d.x > d.y ? vec2(1.0, 0.0) : vec2(0.0, 1.0);
    return vec3(length(max(d, 0.0)) + min(max(d.x, d.y), 0.0) - r, out_ * sign(q));
}

// How far off a ray meets that ring, from so far off where it comes to where that is
float reached(vec3 from, vec3 ray, vec4 ring, float start) {
    float t = start;
    for (int i = 0; i < 9; i++) t += rounded(from + ray * t, ring).x;
    vec3 p = from + ray * t;
    return ring.w >= 0.0 && rounded(p, ring).x < 0.0004 ? t : FAR;
}

// What is seen at a point of the picture, in pixels from its upper left
vec4 traced(vec2 point) {
    vec3 ray = rayTo(point);
    if (ray.z > -0.02) return exposed(vec3(0.020, 0.016, 0.013));

    Met met = board(eye, ray, 1.0 / focal);
    vec4 stick = cue(eye, ray);
    float most = min(met.t, stick.w);

    // The nearest two, as the first may be missed by a hair, and only then what they look like, or a phone would work that out for each of them
    vec4 first = vec4(0.0, 0.0, 0.0, -1.0);
    vec4 second = first;
    vec2 near = vec2(most);
    float a = max(dot(ray.xy, ray.xy), 0.000001);
    // None is met outside of the frame
    vec2 low = abs(eye.xy + ray.xy * ((TALL - eye.z) / ray.z));
    if (max(low.x, low.y) < INNER + 0.05) for (int i = 0; i < 31; i++) {
        vec4 ring = at[i];
        vec2 to = eye.xy - ring.xy;
        float reach = ring.w < 0.5 ? CUE_RING : RING;
        float b = dot(to, ray.xy);
        float h = b * b - a * (dot(to, to) - reach * reach);
        if (ring.w >= 0.0 && h > 0.0) {
            float start = max((-b - sqrt(h)) / a, (ring.z + TALL * 1.12 - eye.z) / ray.z);
            float stop = min((-b + sqrt(h)) / a, (ring.z - eye.z) / ray.z);
            vec2 in_ = to + ray.xy * start;
            vec2 out_ = to + ray.xy * stop;
            float hole = HOLLOW * HOLLOW * 0.95;
            if (start < stop && start < near.y && max(dot(in_, in_), dot(out_, out_)) > hole) {
                if (start < near.x) {
                    near = vec2(start, near.x);
                    second = first;
                    first = ring;
                } else {
                    near.y = start;
                    second = ring;
                }
            }
        }
    }

    if (first.w >= 0.0) {
        float t = reached(eye, ray, first, near.x);
        if (t >= most) {
            first = second;
            t = reached(eye, ray, second, near.y);
        }
        if (t < most) {
            vec3 p = eye + ray * t;
            vec3 up = rounded(p, first);
            vec2 out_ = normalize(p.xy - first.xy);
            vec3 size = sized(first.w);
            // Its own hole lets little in
            float deep = clamp((first.z + size.z - p.z) / size.z, 0.0, 1.0);
            met.light = up.y < 0.0 ? vec2(1.0 - deep * step(0.0, dot(out_, LAMP.xy - p.xy)), 1.0 - 0.6 * deep) : vec2(1.0);
            met.light.y *= 1.0 - 0.35 * deep;
            vec4 dye = first.w < 0.5 ? CUE_DYE : first.w < 1.5 ? FIRST_DYE : SECOND_DYE;
            met.t = t;
            met.n = normalize(vec3(out_ * up.y, up.z));
            met.dye = dye.rgb;
            met.gloss = 0.05;
            met.metal = dye.a;
            met.own = first;
            met.isBeside = false;
            met.ink = 0.0;
        }
    }
    if (stick.w < met.t) return exposed(stick.rgb * 0.92);

    vec3 p = eye + ray * met.t;
    vec2 light = met.isBeside ? met.light : met.light * shaded(p, met.own);
    vec3 seen = polished(met.dye, met.gloss, met.metal, p, ray, met.n, light);
    return exposed(mix(seen, vec3(1.6, 1.55, 1.45), met.ink) * 0.92);
}
