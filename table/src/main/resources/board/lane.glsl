// The disks on a long lane, whatever they are slid on, traced for each point of a picture. The app and the page both draw a lane with this, each with a main of its
// own around traced(), in what GLSL and Android's AGSL have in common, as icetray.glsl does. What the lane itself looks like and how its disks are shaped comes
// after this, in the bed's own file, as lanetable.glsl, and before it how many DISKS there may be, and the sizes that the rules go by too: how LONG the lane is, half as wide as it, how far a disk
// reaches from its middle, R, and how TALL it is. All is in meters: to the right of the middle of the lane, along it from the near end, and up from it.
// Each bed's own file defines what lanetraced.glsl calls: profile(), the disk's shape across and up from its middle, its stuffOf() at a point, and bed(), all else seen.

// Where the middle of the underside of each disk is, and whose it is, from 0 to 3, and how it is turned, as a quaternion
uniform vec4 at[DISKS];
uniform vec4 turn[DISKS];
// How far down the first is of those that are not there, which come last
const float NONE = -9.0;
// Which look the disks have, as DiscSet counts them, whether nothing is drawn but the disks, and where the one about to be pushed is, with a w below 0 while none is
uniform float look;
uniform float isBare;
uniform vec4 aimed;

const float INCH = 0.0254;
const vec3 SUN = vec3(-0.2747, 0.1831, 0.9440);

float slab(vec2 p, vec2 size, float r) {
    vec2 d = abs(p) - size + r;
    return length(max(d, 0.0)) + min(max(d.x, d.y), 0.0) - r;
}

// A point of the bed as it is from whichever end is nearer, whose player its marks face: so far to their right and along from their end
vec2 nearer(vec2 p) { return p.y > LONG / 2.0 ? vec2(-p.x, LONG - p.y) : p; }

// How wide and how long a pixel is on the ground so far along a ray that comes down to it
vec2 pixelOn(vec3 ray, float spread, float t) { return vec2(1.0, 1.0 / max(-ray.z, 0.05)) * spread * t; }

// What disks and rails mirror: a dim room with a row of lamps over the lane, and the lane itself
vec3 room(vec3 ray) {
    vec2 over = ray.xy / max(ray.z, 0.02);
    float lamp = smoothstep(0.55, 0.25, abs(over.x + 0.3)) * smoothstep(0.62, 0.30, abs(fract(over.y * 0.45) - 0.5) * 2.2) * smoothstep(0.02, 0.25, ray.z);
    vec3 walls = mix(vec3(0.06, 0.05, 0.042), vec3(0.22, 0.19, 0.16), smoothstep(0.0, 0.8, ray.z));
    return mix(UNDER, walls, smoothstep(-0.10, 0.06, ray.z)) + vec3(2.3, 2.1, 1.8) * lamp;
}

// What a thing is made of: its color, how much it mirrors head on, how sharply, and how much it glows by itself
struct Stuff {
    vec3 dye;
    float mirrors;
    float gloss;
    float glows;
};

vec3 lit(Stuff stuff, vec3 ray, vec3 n, float sun, float sky) {
    vec3 back = reflect(ray, n);
    float edge = pow(1.0 - clamp(-dot(ray, n), 0.0, 1.0), 5.0);
    vec3 light = vec3(1.0, 0.94, 0.84) * (0.85 * max(dot(n, SUN), 0.0) * sun) + mix(vec3(0.13, 0.10, 0.08), vec3(0.34, 0.31, 0.28), n.z * 0.5 + 0.5) * sky;
    vec3 seen = room(back) * sky + vec3(5.0, 4.6, 4.0) * sun * pow(max(dot(back, SUN), 0.0), stuff.gloss);

    // A metal has no color but what it mirrors
    vec3 dull = stuff.dye * light * (1.0 - smoothstep(0.3, 0.6, stuff.mirrors));
    vec3 tint = mix(vec3(1.0), stuff.dye, smoothstep(0.3, 0.6, stuff.mirrors));
    return dull + seen * tint * (stuff.mirrors + (1.0 - stuff.mirrors) * 0.5 * edge) + stuff.dye * stuff.glows;
}

// How much light a place gets past the disks: their shadows, and the dark right under their edges
vec2 shaded(vec3 p) {
    vec2 light = vec2(1.0);
    for (int i = 0; i < DISKS; i++) {
        if (at[i].z < NONE) break;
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

const float WOOD = 1.0;
const float MARBLE = 2.0;
const float NEON = 3.0;
const float GOLD = 4.0;

// Whichever of four belongs to a side
vec3 whose(float side, vec3 a, vec3 b, vec3 c, vec3 d) { return side < 0.5 ? a : side < 1.5 ? b : side < 2.5 ? c : d; }

// What the colored part of a disk of any side is made of, at a point of it in its radii, whose usual color is that
Stuff made(vec3 dye, float side, vec3 p) {
    if (look == WOOD) {
        float rings = length(p.xz * vec2(1.0, 0.6) + vec2(2.4 + 0.15 * noise(p.yx * vec2(1.3, 3.0)), 0.3)) * 13.0;
        float grain = 0.55 * abs(fract(rings) - 0.5) + 0.35 * noise(vec2(p.x * 38.0, p.y * 4.0 + 7.0 * p.z));
        // Cherry and walnut, then holly and purpleheart
        vec3 pale = whose(side, vec3(0.52, 0.175, 0.058), vec3(0.135, 0.055, 0.024), vec3(0.90, 0.84, 0.70), vec3(0.30, 0.055, 0.23));
        vec3 deep = whose(side, vec3(0.27, 0.070, 0.022), vec3(0.045, 0.016, 0.008), vec3(0.70, 0.62, 0.46), vec3(0.13, 0.018, 0.10));
        return Stuff(mix(pale, deep, grain), 0.05, 160.0, 0.0);
    }
    if (look == MARBLE) {
        vec2 q = p.xy * 1.7 + p.z + side * 4.0;
        float bent = noise(q * 1.6) + 0.5 * noise(q * 3.7);
        float vein = pow(1.0 - abs(sin(q.x * 2.1 + q.y * 1.3 + 4.5 * bent)), 7.0) + 0.45 * pow(1.0 - abs(sin(q.y * 3.7 - q.x + 5.0 * bent)), 9.0);
        // White and green, then red and blue
        vec3 stone = whose(side, vec3(0.86, 0.85, 0.82), vec3(0.010, 0.075, 0.048), vec3(0.34, 0.040, 0.030), vec3(0.025, 0.085, 0.30));
        vec3 veins = whose(side, vec3(0.24, 0.25, 0.28), vec3(0.55, 0.66, 0.56), vec3(0.80, 0.66, 0.60), vec3(0.62, 0.70, 0.80));
        return Stuff(mix(stone, veins, min(vein, 1.0) * (side == 0.0 ? 0.8 : 0.75)), 0.07, 300.0, 0.0);
    }
    if (look == NEON) return Stuff(whose(side, vec3(1.0, 0.035, 0.36), vec3(0.10, 1.0, 0.09), vec3(0.03, 0.50, 1.0), vec3(1.0, 0.42, 0.01)), 0.04, 200.0, 0.55);
    if (look == GOLD) {
        vec3 finish = whose(side, vec3(1.0, 0.66, 0.22), vec3(0.012, 0.012, 0.014), vec3(0.86, 0.88, 0.92), vec3(0.42, 0.010, 0.014));
        // Gold and silver are metal, black and red lacquer
        if (side == 0.0 || side == 2.0) return Stuff(finish, 0.72, 120.0, 0.02);
        return Stuff(finish, 0.06, 260.0, 0.0);
    }
    return Stuff(dye, 0.05, 220.0, 0.0);
}
