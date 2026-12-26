// A cue, for the file after this one of what it is used on, which says how it is made. It comes after traced.glsl, and after CUE, how long it is. All is in meters.

// Where its tip is, with a w below 0 for no cue, and which way its butt is from there, one long
uniform vec4 tip;
uniform vec3 butt;
// From where to where what it strikes would go
uniform vec4 aim;

// How far around its middle it reaches so far from its tip
float wide(float s);

// How it looks there, so far around it, at a point whose way out of it is [n]
vec3 stained(float s, float around, vec3 p, vec3 ray, vec3 n);

// The cue, if a ray meets it: how it looks, and how far off it is
vec4 cue(vec3 from, vec3 ray) {
    vec3 to = from - tip.xyz;
    float b = dot(ray, butt);
    float e = dot(butt, to);
    float s = clamp((e - b * dot(ray, to)) / max(1.0 - b * b, 0.0001), 0.0, CUE);
    vec3 way = ray - butt * b;
    vec3 off = to - butt * e;
    float a = dot(way, way);
    float c = dot(off, way);
    float h = c * c - a * (dot(off, off) - wide(s) * wide(s));
    if (tip.w < 0.0 || h <= 0.0) return vec4(0.0, 0.0, 0.0, FAR);
    float t = (-c - sqrt(h)) / a;
    s = e + b * t;
    if (t < 0.02 || s < 0.0 || s > CUE) return vec4(0.0, 0.0, 0.0, FAR);

    vec3 n = normalize(off + way * t);
    return vec4(stained(s, atan(n.z, dot(n, vec3(-butt.y, butt.x, 0.0))), from + ray * t, ray, n), t);
}
