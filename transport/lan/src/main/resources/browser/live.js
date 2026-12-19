// How long what is in a pile that is live takes to get to where it is now, as in the app's Whole.kt
const GLIDE = 66;

export const mix = (a, b, by) => a.map((each, at) => each + (b[at] - each) * by);

/** The shape with these corners, in order, as the app's `outline`. */
export const outline = (points) => {
    const path = new Path2D();
    for (const point of points) path.lineTo(...point);
    path.closePath();
    return path;
};

export const clamp = (value, least, most) => Math.min(Math.max(value, least), most);

/** A board seen from so many `degrees` down from level: where a point of it is seen, how near it is, the nearest the most, and where a point seen lies on its level, as the app's `Tilt`. */
export function tilt(degrees) {
    const [sin, cos] = [Math.sin(degrees * Math.PI / 180), Math.cos(degrees * Math.PI / 180)];

    return { cos, seen: ([x, y, z]) => [x, -z * cos - y * sin], nearness: ([, y, z]) => z * sin - y * cos, onFloor: ([x, y]) => [x, -y / sin] };
}

// As in the app's Whole.kt: what a player goes on doing is sent at most once in so many milliseconds, and while it stays the same so many times more,
// so long apart, for one lost on the way
const EVERY = 50;
const AGAIN = 2;
const RESEND = 1000;

/**
 * What a player goes on doing, sent as the app's `sendOngoing` does: what is wanted as a way to send it is first offered, and then each time
 * that `isNew` against what was last sent.
 */
export function ongoing(isNew = (want, sent) => JSON.stringify(want) !== JSON.stringify(sent)) {
    let send;
    let sent;
    let wanted;
    let waiting;
    let healing;
    let sentAt = -Infinity;
    let again = 0;

    function go(isAgain = false) {
        clearTimeout(waiting);
        clearTimeout(healing);
        if (!send) return;

        sent = wanted;
        sentAt = performance.now();
        send(sent);
        again = isAgain ? again - 1 : AGAIN;
        if (again > 0) healing = setTimeout(() => go(true), RESEND);
    }

    return {
        /** What is wanted, while it is offered. */
        get wanted() {
            return send ? wanted : undefined;
        },

        /** `via` sends from now on, and what is wanted is `first` until something else is, or nothing does. */
        offer(via, first) {
            if (via && !send) {
                wanted = first;
                waiting = setTimeout(go);
            }
            if (!via) {
                clearTimeout(waiting);
                clearTimeout(healing);
                sent = undefined;
            }
            send = via;
        },

        want(value) {
            wanted = value;
            clearTimeout(waiting);
            if (!send || !isNew(value, sent)) return;

            const wait = sentAt + EVERY - performance.now();
            if (wait > 0) waiting = setTimeout(go, wait);
            else go();
        },
    };
}

/** What `paint` draws by itself on the canvas at `selector`, and if `between` is given, on its way to where it is now from wherever it was, as that has it. */
export function live(selector, paint, between) {
    const pictures = {};
    const ways = [];
    let isDue = false;

    function draw() {
        isDue = false;
        const pen = document.querySelector(selector)?.getContext('2d');
        if (!pen) return;

        paint(pen, way?.now());
        if (ways.some((each) => each.isMoving())) redraw();
    }

    function redraw() {
        if (!isDue) requestAnimationFrame(draw);
        isDue = true;
    }

    /** A picture once it has been read, when all is drawn again. */
    function picture(name) {
        pictures[name] ??= Object.assign(new Image(), { src: `${name}.webp`, onload: redraw });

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
        const now = () => mixed(from, to, passed());
        const one = {
            now,
            isMoving: () => passed() < 1,

            glide(value, taking = millis) {
                if (JSON.stringify(value) !== JSON.stringify(to)) [from, to, since, lasts] = [to ? now() : value, value, performance.now(), taking];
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

        /** Draws with `pen` at `[x, y, wide, high]` the picture of the sheet `name` in its `column` and `row`, of so many. */
        put(pen, name, [x, y, wide, high], columns = 1, rows = 1, column = 0, row = 0) {
            const image = picture(name);
            if (image) pen.drawImage(image, column * image.width / columns, row * image.height / rows, image.width / columns, image.height / rows, x, y, wide, high);
        },

        glide(now) {
            way.glide(now);
            redraw();
        },
    };
}
