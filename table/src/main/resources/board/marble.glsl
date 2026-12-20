// A glass marble as it is seen however it is turned, lit from the upper left. The app and the page both draw it with this, each with a main of its own around
// marble(), in what GLSL and Android's AGSL have in common, as icetray.glsl does. All is measured in its radii from its middle: to the right, up, and toward the eye.

// Where its axes point, as it is seen
uniform vec3 axes[3];
// How it turns while a frame is seen, by so many radians about the way this points, which blurs it as the eye sees it
uniform vec3 blur;
// Its glass and the colors in it, and whether light passes through it: then they are the vanes of a cat's eye, and otherwise swirls
uniform vec3 glass;
uniform vec3 inks[3];
uniform float isClear;

const vec3 LIGHT = vec3(-0.4953, 0.6142, 0.6142);
const float INTO = 0.063;
const int MOST = 8;
// How much of the light a vane stops, for each radius of the way through it
const float DENSE = 4.5;

// A point of the marble as it was made, from where it is seen so much of the way through a frame
vec3 made(vec3 p, float through) {
    float angle = length(blur) * through;
    if (angle > 0.001) {
        vec3 about = normalize(blur);
        p = p * cos(angle) - cross(about, p) * sin(angle) + about * dot(about, p) * (1.0 - cos(angle));
    }
    return vec3(dot(p, axes[0]), dot(p, axes[1]), dot(p, axes[2]));
}

// Whether a ribbon that winds around it so many times, so high and so wide, passes there, with an edge so soft
float ribbon(vec3 p, float winds, float from, float high, float wide, float soft) {
    float around = winds * atan(p.y, p.x) + from;
    float slope = high * winds * cos(around) / max(sqrt(1.0 - p.z * p.z), 0.2);
    float off = abs(asin(clamp(p.z, -1.0, 1.0)) - high * sin(around)) / sqrt(1.0 + slope * slope);
    return 1.0 - smoothstep(wide * 0.9 - soft, wide * 0.9 + soft, off);
}

vec3 swirled(vec3 p, float soft) {
    vec3 ink = mix(glass, inks[0], ribbon(p, 1.0, 0.6, 0.65, 0.21, soft));
    ink = mix(ink, inks[1], ribbon(p, 2.0, 2.2, 0.8, 0.13, soft));
    return mix(ink, inks[2], ribbon(p, 1.0, 3.9, 0.95, 0.11, soft));
}

// The color of a cat's eye there, and how much of it: three vanes that twist about its axis
vec4 vane(vec3 p) {
    float around = atan(p.y, p.x) + p.z * 1.5;
    float far = length(p.xy);
    float wide = 0.62 * (1.0 - p.z * p.z * 1.15);
    float thick = (1.0 - smoothstep(0.04, 0.13, abs(sin(around * 1.5)) * far)) * (1.0 - smoothstep(wide - 0.07, wide, far));
    return vec4(mix(inks[0], inks[1], smoothstep(0.2, 1.0, sin(around * 3.0 + 1.6))), thick);
}

// What is seen of it there, on a picture of so many pixels to its radius, and how much that hides of what is behind it
vec4 marble(vec2 at, float pixels) {
    float shown = min((1.0 - length(at)) * pixels + 0.5, 1.0);
    if (shown <= 0.0) return vec4(0.0);

    float far = min(length(at), 1.0);
    vec3 n = vec3(at / max(length(at), 1.0), sqrt(1.0 - far * far));
    float lit = dot(n, LIGHT);
    vec3 sum = vec3(0.0);
    float through = 0.0;
    // As many moments of the frame as its spin takes to look smeared, and one if it lies still
    float moments = clamp(ceil(length(blur) * 3.0), 1.0, float(MOST));

    if (isClear > 0.5) {
        vec3 ray = refract(vec3(0.0, 0.0, -1.0), n, 0.714);
        // Twice as far from step to step if it spins, since each moment looks between the steps of the others, or many that spin would be slow to draw
        float steps = min(moments, 2.0);
        for (int seen = 0; seen < MOST; seen++) {
            if (float(seen) >= moments) break;
            vec3 from = made(n, float(seen) / moments);
            vec3 along = made(ray, float(seen) / moments) * INTO * steps;
            vec3 part = vec3(0.0);
            float left = 1.0;
            for (int i = 0; i < 32; i++) {
                vec3 p = from + along * (float(i) + (float(seen) + 0.5) / moments);
                if (dot(p, p) > 1.0 || left < 0.004) break;
                vec4 ink = vane(p);
                float hides = 1.0 - exp(-DENSE * ink.a * INTO * steps);
                part += left * hides * ink.rgb * (0.8 + 0.55 * lit);
                left *= 1.0 - hides;
            }
            sum += part / moments;
            through += left / moments;
        }
        // Light gathers at the side away from the lamp
        float gathered = pow(max(dot(normalize(vec3(at, 0.3)), vec3(0.61, -0.79, 0.0)), 0.0), 3.0) * smoothstep(0.2, 0.95, far);
        float body = 0.24 + 0.5 * pow(far, 4.0);
        sum += through * body * glass * (0.62 + 0.7 * gathered);
        through *= 1.0 - body;
    } else {
        for (int seen = 0; seen < MOST; seen++) {
            if (float(seen) >= moments) break;
            sum += swirled(made(n, float(seen) / moments), max(0.015, 0.9 / pixels)) / moments;
        }
        sum *= 0.65 + 0.74 * max(lit, 0.0) + 0.14 * n.z;
    }

    // What it mirrors: the sky at its edge, and the lamp
    float edge = 0.09 + 0.5 * pow(1.0 - n.z, 4.0);
    float lamp = smoothstep(0.93, 0.985, dot(reflect(vec3(0.0, 0.0, -1.0), n), LIGHT));
    sum = min(sum + edge * vec3(0.38, 0.42, 0.44) + lamp * 0.95, 1.0);
    return vec4(sum, max(min(1.0 - through + lamp, 1.0), max(sum.r, max(sum.g, sum.b)))) * shown;
}
