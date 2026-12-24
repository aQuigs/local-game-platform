// Solid parts on a table under one sun in a room, for WebGL 2 and OpenGL ES 3 alike: first where their corners are seen, and then what is seen between those.
// Whoever draws them says which half it wants by defining CORNERS or not. A place is to the right, up and near, as parts are told theirs, and what light
// falls on goes by to the right, away and up, as the camera has it.

precision highp float;
precision highp sampler2DShadow;

const vec3 SUN = vec3(-0.2948, -0.3931, 0.8705);

// As the sun sees a place, from 0 to 1 each way: 36 cm to every side of the middle of the table, and 125 deep
vec3 shone(vec3 at) {
    vec3 from = at - vec3(25.0, -24.0, 0.0);

    return vec3(dot(from, vec3(0.8, -0.6, 0.0)) / 72.0 + 0.5, dot(from, vec3(0.5223, 0.6964, 0.4914)) / 72.0 + 0.5, (66.2 - dot(from, SUN)) / 125.0);
}

#ifdef CORNERS

layout(location = 0) in vec4 corner;
layout(location = 1) in vec3 way;

// So many numbers of a corner to a centimeter, each color with the kind it is of, where the part is, and how the eye sees it, or whether the sun does
uniform float fine;
uniform vec4 dyes[16];
uniform mat4 place;
uniform mat4 seen;
uniform bool isShadow;

out vec3 at;
out vec3 facing;
out vec3 lying;
out vec3 shade;
flat out vec4 dye;

vec3 aloft(vec3 by) { return vec3(by.x, -by.z, by.y); }

void main() {
    mat3 turned = mat3(place);

    lying = corner.xyz / fine;
    at = aloft((place * vec4(lying, 1.0)).xyz);
    // One that is stretched faces less the way it is stretched
    facing = normalize(aloft(turned * (way / vec3(dot(turned[0], turned[0]), dot(turned[1], turned[1]), dot(turned[2], turned[2])))));
    dye = dyes[int(corner.w)];
    // A little off what it is on, or it would shade itself
    shade = shone(at + facing * 0.06);
    gl_Position = isShadow ? vec4(shone(at) * 2.0 - 1.0, 1.0) : seen * vec4(at, 1.0);
}

#else

in vec3 at;
in vec3 facing;
in vec3 lying;
in vec3 shade;
flat in vec4 dye;

uniform vec3 eye;
uniform vec3 tint;
// What it is all drawn in, with nothing of its own seen of it, where that is not clear
uniform vec4 over;
// How much of the sun it can be kept from: nothing, in the hand
uniform float shaded;
uniform sampler2D print;
uniform sampler2DShadow shadows;

out vec4 color;

const float PLASTIC = 0.0, STEEL = 1.0, WOOD = 2.0, PRINT = 3.0, TINTED = 4.0, FELT = 5.0;
const vec3 SUNLIGHT = vec3(2.0, 1.84, 1.62);
const float PI = 3.14159;

float sunlit() {
    float lit = 0.0;
    float step = 0.9 / float(textureSize(shadows, 0).x);

    for (int i = 0; i < 9; i++) lit += texture(shadows, vec3(shade.xy + step * vec2(i % 3 - 1, i / 3 - 1), shade.z - 0.0012));
    return mix(1.0, lit / 9.0, shaded);
}

// The lamps of the room, seen the wider the rougher what mirrors them is
float lamp(vec3 way, vec3 to, float wide) { return exp((dot(way, normalize(to)) - 1.0) / wide); }

float mirrored(vec3 way, float rough) {
    float wide = 0.004 + rough * rough * 0.35;
    float lamps = lamp(way, vec3(-0.8, -0.35, 0.75), wide) + lamp(way, vec3(-0.8, 0.4, 0.9), wide) + lamp(way, vec3(0.85, 0.1, 0.65), wide) +
        lamp(way, vec3(0.0, -0.85, 0.55), wide) + lamp(way, vec3(0.1, 0.0, 1.0), wide * 2.0);

    return mix(0.22, 0.75, smoothstep(-0.5, 0.8, way.z)) + lamps * mix(5.0, 1.1, rough);
}

vec3 linear(vec3 seen) { return pow(seen, vec3(2.2)); }

void main() {
    if (over.a > 0.0) {
        color = vec4(over.rgb * over.a, over.a);
        return;
    }

    float sun = sunlit();
    if (dye.a == FELT) {
        color = vec4(0.0, 0.0, 0.0, 0.35 * (1.0 - sun));
        return;
    }

    vec3 out_ = normalize(gl_FrontFacing ? facing : -facing);
    vec3 own = dye.a == TINTED ? tint : dye.rgb;
    float rough = 0.32;

    if (dye.a == PRINT) {
        own *= linear(texture(print, vec2(lying.x / 50.0, lying.z / 50.0 * 1320.0 / 1632.0)).rgb);
        rough = 0.8;
    }
    if (dye.a == WOOD) {
        // Its grain runs across the stairs
        float grain = (lying.z + lying.y) * 21.0 + 0.8 * sin(lying.x * 1.1 + lying.z * 2.0) + 0.4 * sin(lying.x * 3.7);

        own *= 0.86 + 0.14 * smoothstep(-0.7, 0.6, sin(grain) + 0.6 * sin(grain * 0.37));
        out_ = normalize(out_ + vec3(0.0, 0.14 * cos(grain), 0.0));
    }

    vec3 back = normalize(eye - at);
    vec3 half_ = normalize(back + SUN);
    float shines = max(dot(out_, SUN), 0.0);
    float faces = max(dot(out_, back), 0.001);
    float room = mix(0.16, 0.8, smoothstep(-0.9, 1.0, out_.z));
    float mirrors = 0.04 + 0.5 * pow(1.0 - faces, 5.0) * (1.0 - rough);

    if (dye.a == STEEL) {
        color = vec4(pow(own * (mirrored(reflect(-back, out_), 0.05) * mix(0.75, 1.0, sun) + SUNLIGHT * sun * 1.5 * lamp(reflect(-back, out_), SUN, 0.004)), vec3(1.0 / 2.2)), 1.0);
        return;
    }

    float narrow = rough * rough * rough * rough;
    float close = max(dot(out_, half_), 0.0);
    float spread = close * close * (narrow - 1.0) + 1.0;
    float glint = 0.04 * narrow / (PI * spread * spread) / (4.0 * max(faces * 0.7 + 0.3, 0.1));

    vec3 lit = own * (SUNLIGHT * shines * sun / PI + room) + SUNLIGHT * shines * sun * glint + mirrors * mirrored(reflect(-back, out_), rough) * (dye.a == PRINT ? 0.3 : 1.0);
    color = vec4(pow(lit, vec3(1.0 / 2.2)), 1.0);
}

#endif
