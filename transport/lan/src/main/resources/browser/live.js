import { pictureFrom } from './arriving.js';

// How long what is in a pile that is live takes to get to where it is now, and how long a move let go is shown made until its host shows it,
// as in the app's Whole.kt
export const [GLIDE, AHEAD] = [66, 1000];

// How often others are told how something is held that moves all the while, in milliseconds
export const REPORTS = 2 * GLIDE;

export const clamp = (value, least, most) => Math.min(Math.max(value, least), most);

/** How far `value` is around a ring so long, from its start. */
export const mod = (value, long) => ((value % long) + long) % long;

/** As an `angle` in radians, but at most half a turn either way. */
export const nearest = (angle) => mod(angle + Math.PI, 2 * Math.PI) - Math.PI;

export const spaced = (number) => number.toLocaleString('en-US');

export const mix = (a, b, by) => a.map((each, at) => each + (b[at] - each) * by);

export const lerp = (a, b, by) => a + (b - a) * by;

/** Eased in and out, from 0 to 1 as `done` goes from 0 to 1, as the app's `eased`. */
export const eased = (done) => clamp(done, 0, 1) ** 2 * (3 - 2 * clamp(done, 0, 1));

/** As good as random from 0 to 1, but always the same for one `seed`, as the app's `uneven`. */
export const uneven = (seed) => Math.abs(Math.sin(seed) * 43758.5453) % 1;

// What shows less than this is left out, since Safari paints a shade white that is all but clear
export const FAINT = .002;

/** The picture of a sheet of so many `columns` and `rows` that comes so far along those, over and over, as `put` is told of it. */
export const nth = (columns, rows, picture) => [columns, rows, picture % columns, Math.floor(picture / columns) % rows];

/** The shape with these corners, in order, as the app's `outline`. */
export const outline = (points) => {
    const path = new Path2D();
    for (const point of points) path.lineTo(...point);
    path.closePath();
    return path;
};
export const plus = (a, b) => a.map((each, at) => each + b[at]);
export const minus = (a, b) => a.map((each, at) => each - b[at]);
export const times = (a, by) => a.map((each) => each * by);
export const dot = (a, b) => a.reduce((sum, each, at) => sum + each * b[at], 0);
export const cross = ([ax, ay, az], [bx, by, bz]) => [ay * bz - az * by, az * bx - ax * bz, ax * by - ay * bx];
export const length = (a) => Math.sqrt(dot(a, a));
export const unit = (a) => times(a, 1 / length(a));

/** Has a `canvas` as many pixels as it takes to be sharp on this screen, at `most` so many to one of the page's. Says how many that is. */
export function sharpen(canvas, most) {
    const dense = Math.min(devicePixelRatio, most);
    const large = [canvas.clientWidth, canvas.clientHeight].map((each) => Math.round(each * dense));
    if (canvas.width !== large[0] || canvas.height !== large[1]) [canvas.width, canvas.height] = large;

    return large;
}

/** A board seen from so many `degrees` down from level: where a point of it is seen, how near it is, the nearest the most, how a way on it shows to the right, up and toward the eye, and where a point seen lies on its level, as the app's `Tilt`. */
export function tilt(degrees) {
    const [sin, cos] = [Math.sin(degrees * Math.PI / 180), Math.cos(degrees * Math.PI / 180)];

    return {
        cos,
        seen: ([x, y, z]) => [x, -z * cos - y * sin],
        nearness: ([, y, z]) => z * sin - y * cos,
        straightOn: ([x, y, z]) => [x, z * cos + y * sin, z * sin - y * cos],
        onFloor: ([x, y]) => [x, -y / sin],
    };
}

/** Looks from `eye` at `target` onto a picture `wide` and `high`, which sees `fov` degrees from top to bottom, with its sides upright, and what it looks at in its `middle`, as the app's `CourtCamera`. Straight down, its top is `up` that way. */
export function camera(eye, target, fov, [wide, high], middle = [wide / 2, high / 2], up = [0, 0, 1]) {
    const forward = unit(minus(target, eye));
    const right = unit(cross(forward, up));
    const upward = cross(right, forward);
    const focal = high / 2 / Math.tan(fov / 2 * Math.PI / 180);
    const depth = (point) => dot(minus(point, eye), forward);
    const see = (point) => {
        const from = minus(point, eye);
        return [middle[0] + focal * dot(from, right) / depth(point), middle[1] - focal * dot(from, upward) / depth(point)];
    };

    return {
        eye,
        forward,
        right,
        upward,
        focal,
        middle,
        depth,
        /** Where a point is in a WebGL picture, as a row for each of how far right, up, ahead and how near it is there. */
        get matrix() {
            const [near, end] = times([.2, 6], length(minus(target, eye)));
            const row = (way, size, more = 0) => [...times(way, size), more - dot(way, eye) * size];
            // What it looks at is wherever its middle is
            const [across, up] = [plus(times(right, 2 * focal / wide), times(forward, 2 * middle[0] / wide - 1)), plus(times(upward, 2 * focal / high), times(forward, 1 - 2 * middle[1] / high))];
            const rows = [row(across, 1), row(up, 1), row(forward, (end + near) / (end - near), -2 * end * near / (end - near)), row(forward, 1)];

            return [0, 1, 2, 3].flatMap((column) => rows.map((each) => each[column]));
        },
        /** The way it looks at a point of the picture. */
        toward: ([x, y]) => unit(plus(times(forward, focal), plus(times(right, x - middle[0]), times(upward, middle[1] - y)))),
        across: 2 * Math.atan(wide / 2 / focal),
        scale: (point) => focal / depth(point),
        see,
        /** Which way over the floor a pointer goes that is seen to go `[x, y]` from `at`, in radians clockwise from away, as the app's `along`. */
        along([x, y], at) {
            const from = see(at);
            const [[eastX, eastY], [northX, northY]] = [[.001, 0, 0], [0, .001, 0]].map((way) => minus(see(plus(at, way)), from));
            const over = eastX * northY - eastY * northX;
            return Math.atan2((x * northY - y * northX) / over, (eastX * y - eastY * x) / over);
        },
        /** Where on the floor a point of the picture is seen, as the app's `onFloor`. */
        onFloor(point) {
            const ray = this.toward(point);
            const far = ray[2] < -.001 ? -eye[2] / ray[2] : 100;
            return [eye[0] + ray[0] * far, eye[1] + ray[1] * far];
        },
        faces: (point, out) => dot(minus(eye, point), out) > 0,
        straightOn: (point) => {
            const toward = unit(minus(eye, point));
            const across = unit(cross([0, 0, 1], toward));
            const up = cross(toward, across);
            return (way) => [dot(way, across), dot(way, up), dot(way, toward)];
        },
        flatness: (point) => clamp(eye[2] / length(minus(point, eye)), .1, 1),
    };
}

/** That `gradient`, from its start to its end in these `colors`, evenly spread. */
export function colored(gradient, ...colors) {
    colors.forEach((color, at) => gradient.addColorStop(at / (colors.length - 1), color));
    return gradient;
}

/** A soft round shadow `wide` across, drawn with `pen` at its middle `[x, y]` on a floor seen as `flat` as that, in `ink`, as the app's `shadow`. */
export function shadow(pen, [x, y], wide, flat, ink) {
    const shade = pen.createRadialGradient(0, 0, 0, 0, 0, wide / 2);
    shade.addColorStop(0, ink);
    shade.addColorStop(1, 'transparent');

    pen.save();
    pen.translate(x, y);
    pen.scale(1, flat);
    pen.fillStyle = shade;
    pen.beginPath();
    pen.arc(0, 0, wide / 2, 0, 2 * Math.PI);
    pen.fill();
    pen.restore();
}

/** What is at `[x, y, width, height]` of an image with its colors by the matrix `by`, worked out here since Safari's canvas has no filters. */
function recolored(image, [x, y, width, height], by) {
    const canvas = Object.assign(document.createElement('canvas'), { width, height });
    const pen = canvas.getContext('2d');
    pen.drawImage(image, -x, -y);
    const pixels = pen.getImageData(0, 0, width, height);
    const { data } = pixels;

    for (let at = 0; at < data.length; at += 4) {
        const red = data[at];
        const green = data[at + 1];
        const blue = data[at + 2];
        const opacity = data[at + 3];
        if (!opacity) continue;

        for (let way = 0; way < 4; way++) data[at + way] = by[way * 5] * red + by[way * 5 + 1] * green + by[way * 5 + 2] * blue + by[way * 5 + 3] * opacity + by[way * 5 + 4];
    }

    pen.putImageData(pixels, 0, 0);
    return canvas;
}

/** What `paint` draws by itself on the canvas at `selector`, with a pen that `penOf` has of it, and if `between` is given, on its way to where it is now from wherever it was, as that has it. */
export function live(selector, paint, between, penOf = (canvas) => canvas.getContext('2d')) {
    const pictures = {};
    const ways = [];
    let isDue = false;
    const isMoving = () => ways.some((each) => each.isMoving());

    function draw() {
        isDue = false;
        const canvas = document.querySelector(selector);
        const pen = canvas && penOf(canvas);
        if (!pen) return;

        // Asked before it is drawn too, since a slow frame may outlast the glide, whose end is then yet to be drawn
        const wasMoving = isMoving();
        paint(pen, way?.now());
        if (wasMoving || isMoving()) redraw();
    }

    function redraw() {
        if (!isDue) requestAnimationFrame(draw);
        isDue = true;
    }

    // A canvas draws with another font until its own has come
    document.fonts?.addEventListener('loading', () => document.fonts.ready.then(redraw));

    /** A picture once it has been read, when all is drawn again. */
    function picture(name) {
        pictures[name] ??= pictureFrom(`${name}.webp`, redraw);

        return pictures[name].complete && pictures[name].naturalWidth ? pictures[name] : undefined;
    }

    /**
     * What is on its way to where it is now from wherever it was, as `mixed` has it, in so many `millis`, or as many as the glide there says, as
     * the app's `gliding`, drawn again until it is there.
     */
    function gliding(mixed, millis = GLIDE) {
        let from;
        let to;
        let since = 0;
        let lasts = millis;
        const passed = () => Math.min((performance.now() - since) / Math.max(lasts, 1), 1);
        const now = () => mixed(from, to, passed(), lasts);
        const one = {
            now,
            isMoving: () => passed() < 1,

            glide(value, taking = millis) {
                if (JSON.stringify(value) !== JSON.stringify(to)) [from, to, since, lasts] = [to === undefined ? value : now(), value, performance.now(), taking];
            },
        };

        ways.push(one);
        return one;
    }

    const way = between && gliding(between);

    return {
        redraw,
        picture,
        gliding,

        /** Draws with `pen` at `[x, y, wide, high]` the picture of the sheet `name` in its `column` and `row`, of so many, with its colors `by` a matrix if one is given, and says whether that has been read. */
        put(pen, name, [x, y, wide, high], columns = 1, rows = 1, column = 0, row = 0, by = undefined) {
            const image = picture(name);
            if (!image) return false;

            const [width, height] = [image.width / columns, image.height / rows];
            const from = [column * width, row * height, width, height];
            if (by) pen.drawImage(pictures[`${name} ${from} ${by}`] ??= recolored(image, from, by), x, y, wide, high);
            else pen.drawImage(image, ...from, x, y, wide, high);

            return true;
        },

        /** `now`, on its way there in so many milliseconds, or as many as a glide takes. */
        glide(now, taking) {
            way.glide(now, taking);
            redraw();
        },

        /** Does `forget`, which forgets what a pointer let go, once that has been shown for `AHEAD`, and draws again, as the app's `rememberHeld`. */
        forgetLater(forget) {
            setTimeout(() => {
                forget();
                redraw();
            }, AHEAD);
        },
    };
}
