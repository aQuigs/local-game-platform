/* What tools/vectors.py puts in place of a canvas: it takes down what is drawn, with every point where it comes to lie, for that to write as SVG. It takes down what the SVGs of a page show too. */
{
    const original = HTMLCanvasElement.prototype.getContext;
    const pen = original.call(document.createElement('canvas'), '2d');

    const fontOf = ({ fontFamily, fontWeight, fontStyle, fontSize }) => ({ family: fontFamily.replaceAll('"', ''), weight: { normal: 400, bold: 700 }[fontWeight] ?? +fontWeight, isItalic: fontStyle === 'italic', size: parseFloat(fontSize) });

    const within = ([A, B, C, D, E, F], [a, b, c, d, e, f]) => [A * a + C * b, B * a + D * b, A * c + C * d, B * c + D * d, A * e + C * f + E, B * e + D * f + F];

    // One made of what an SVG says of it, which is taken down as it is
    window.Path2D = class extends Path2D { constructor(d) { super(d); this.d = d; } };

    class Gradient {
        /** It may lie in a `box` of its own, as a matrix. */
        constructor(kind, at, box = [1, 0, 0, 1, 0, 0]) { this.kind = kind; this.at = at; this.box = box; this.stops = []; }
        addColorStop(offset, color) { this.stops.push([offset, rgba(color)]); }
    }

    /** Red, green, blue and how solid. */
    function rgba(color) {
        pen.fillStyle = color;
        const said = pen.fillStyle;
        if (said[0] === '#') return [said, 1];
        const [r, g, b, a] = said.match(/[\d.]+/g).map(Number);

        return [`#${[r, g, b].map((each) => each.toString(16).padStart(2, '0')).join('')}`, a];
    }

    class Recorder {
        constructor(canvas) {
            this.canvas = canvas;
            this.drawn = [];
            this.kept = [];
            this.path = [];
            Object.assign(this, { fillStyle: '#000', strokeStyle: '#000', lineWidth: 1, lineJoin: 'miter', lineCap: 'butt', globalAlpha: 1, shadowColor: 'transparent', shadowBlur: 0, shadowOffsetY: 0,
                font: '10px sans-serif', textAlign: 'start', textBaseline: 'alphabetic', letterSpacing: '0px', heavier: 0, lies: [1, 0, 0, 1, 0, 0], dash: [], clipped: null });
        }

        save() { const { canvas, drawn, kept, path, ...state } = this; kept.push(state); }
        restore() { Object.assign(this, this.kept.pop()); }
        transform(...way) { this.lies = within(this.lies, way); }
        translate(x, y) { this.transform(1, 0, 0, 1, x, y); }
        scale(x, y) { this.transform(x, 0, 0, y, 0, 0); }
        rotate(turn) { this.transform(Math.cos(turn), Math.sin(turn), -Math.sin(turn), Math.cos(turn), 0, 0); }
        setLineDash(dash) { this.dash = dash; }

        point(x, y, [a, b, c, d, e, f] = this.lies) { return [a * x + c * y + e, b * x + d * y + f]; }
        get large() { const [a, b, c, d] = this.lies; return Math.sqrt(Math.abs(a * d - b * c)); }
        get isMirrored() { const [a, b, c, d] = this.lies; return a * d < b * c; }

        beginPath() { this.path = []; }
        go(command, ...points) { this.path.push([command, points.map(([x, y]) => this.point(x, y))]); this.last = points.at(-1) ?? this.last; }
        moveTo(x, y) { this.go('M', [x, y]); }
        lineTo(x, y) { this.go(this.path.length ? 'L' : 'M', [x, y]); }
        bezierCurveTo(a, b, c, d, x, y) { this.go('C', [a, b], [c, d], [x, y]); }
        quadraticCurveTo(a, b, x, y) { this.go('Q', [a, b], [x, y]); }
        closePath() { this.path.push(['Z', []]); }
        rect(x, y, w, h) { this.moveTo(x, y); this.lineTo(x + w, y); this.lineTo(x + w, y + h); this.lineTo(x, y + h); this.closePath(); }
        arc(x, y, r, from, to, isBack = false) { this.ellipse(x, y, r, r, 0, from, to, isBack); }

        ellipse(x, y, across, down, turn, from, to, isBack = false) {
            const whole = Math.PI * 2;
            const [a, b, c, d] = this.lies, [cos, sin] = [Math.cos(turn), Math.sin(turn)];
            const askew = across === down ? 0 : Math.atan2(b * cos + d * sin, a * cos + c * sin) * 180 / Math.PI;
            let sweep = isBack ? from - to : to - from;
            sweep = sweep >= whole ? whole : ((sweep % whole) + whole) % whole;
            const at = (angle) => { const [along, aside] = [across * Math.cos(angle), down * Math.sin(angle)]; return [x + along * cos - aside * sin, y + along * sin + aside * cos]; };
            // By quarters, since of an arc of nearly half a turn, rounding moves the middle by much
            const parts = Math.ceil(sweep / (whole * .251));
            this.lineTo(...at(from));
            for (let part = 1; part <= parts; part++) {
                const end = at(from + (isBack ? -1 : 1) * sweep * part / parts);
                this.path.push(['A', [this.point(...end)], [across * this.large, down * this.large, askew], isBack === this.isMirrored ? 1 : 0]);
                this.last = end;
            }
        }

        arcTo(a, b, x, y, r) {
            const [px, py] = this.last, toward = (qx, qy) => { const long = Math.hypot(qx - a, qy - b); return [(qx - a) / long, (qy - b) / long]; };
            const [u, v] = [toward(px, py), toward(x, y)];
            const reach = r / Math.tan(Math.acos(u[0] * v[0] + u[1] * v[1]) / 2);
            this.lineTo(a + u[0] * reach, b + u[1] * reach);
            const end = [a + v[0] * reach, b + v[1] * reach], isRight = u[0] * v[1] - u[1] * v[0] < 0;
            this.path.push(['A', [this.point(...end)], [r * this.large, r * this.large, 0], isRight === this.isMirrored ? 0 : 1]);
            this.last = end;
        }

        roundRect(x, y, w, h, r) {
            this.moveTo(x + r, y);
            for (const corner of [[x + w, y, x + w, y + h], [x + w, y + h, x, y + h], [x, y + h, x, y], [x, y, x + w, y]]) this.arcTo(...corner, r);
            this.closePath();
        }

        clip() {
            if (this.clipped) throw new Error('Nothing is cut out of what is cut out already');
            this.clipped = this.path;
        }

        /** A gradient lies where it does as something is painted, not as it is made. */
        paint(style) {
            if (!(style instanceof Gradient)) { const [color, solid] = rgba(style); return { color, solid: solid * this.globalAlpha }; }
            const { kind, at, box, stops } = style;
            const faded = stops.map(([offset, [color, solid]]) => [offset, color, solid * this.globalAlpha]);
            const lies = within(this.lies, box), [a, b, c, d] = lies;
            if (kind === 'linear') {
                // In a box that is not square, its bands lie aslant to the way it goes, so it goes square to them instead, as far as they do
                const [start, u, v] = [this.point(at[0], at[1], lies), at[2] - at[0], at[3] - at[1]];
                const [p, q] = [(d * u - b * v) / (a * d - b * c), (a * v - c * u) / (a * d - b * c)];
                const far = (u * u + v * v) / (p * p + q * q);

                return { kind, at: [start, [start[0] + p * far, start[1] + q * far]], stops: faded };
            }

            const [, , inner, x, y, outer] = at;
            // From the middle on, as not all that reads this knows a gradient that starts further out or aside
            return { kind, at: [this.point(x, y, lies)], reach: outer * Math.hypot(a, b), flat: Math.hypot(c, d) / Math.hypot(a, b), stops: faded.map(([offset, ...ink]) => [(inner + offset * (outer - inner)) / outer, ...ink]) };
        }

        take(shape, { fill = null, stroke = null, rule = 'nonzero' }) {
            const [color, solid] = rgba(this.shadowColor);
            const shadow = solid * this.globalAlpha > 0 && (this.shadowBlur || this.shadowOffsetY) ? { color, solid: solid * this.globalAlpha, blur: this.shadowBlur, down: this.shadowOffsetY } : null;
            const line = stroke && { ...this.paint(stroke), wide: this.lineWidth * this.large, join: this.lineJoin, cap: this.lineCap, dash: this.dash.map((each) => each * this.large) };
            this.drawn.push(structuredClone({ ...shape, fill: fill && this.paint(fill), line, rule, shadow, clip: this.clipped }));
        }

        shape(path) { return path instanceof Path2D ? { said: { d: path.d, lies: this.lies } } : { path: this.path }; }
        fill(path) { this.take(this.shape(path), { fill: this.fillStyle, rule: path === 'evenodd' ? path : 'nonzero' }); }
        stroke(path) { this.take(this.shape(path), { stroke: this.strokeStyle }); }
        whole(x, y, w, h, how) { const kept = this.path; this.path = []; this.rect(x, y, w, h); this.take({ path: this.path }, how); this.path = kept; }
        fillRect(x, y, w, h) { this.whole(x, y, w, h, { fill: this.fillStyle }); }
        strokeRect(x, y, w, h) { this.whole(x, y, w, h, { stroke: this.strokeStyle }); }

        ready() { const { font, letterSpacing } = this; Object.assign(pen, { font, letterSpacing, textAlign: 'left', textBaseline: 'alphabetic' }); }
        measureText(text) { this.ready(); return pen.measureText(text); }

        /**
         * Each letter by itself, where the browser would have put it. A Mac fills them bolder than their font, by the pixels in `heavier`, and a
         * quarter above a whole one, as measured off what it drew.
         */
        letters(text, x, y) {
            this.ready();
            text = `${text}`;
            const width = (part) => pen.measureText(part).width;
            const left = x - ({ center: .5, right: 1, end: 1 }[this.textAlign] ?? 0) * width(text);
            const high = pen.measureText('H').actualBoundingBoxAscent;
            pen.textBaseline = this.textBaseline;
            const set = y + high - pen.measureText('H').actualBoundingBoxAscent, [, , , d, , f] = this.lies;
            const base = this.heavier ? (Math.round(d * set + f) - .25 - f) / d : set;
            this.ready();
            const font = fontOf(Object.assign(document.createElement('i'), { style: `font: ${pen.font}` }).style);

            return [...text].map((letter, at, all) => ({ letter, x: left + width(all.slice(0, at + 1).join('')) - width(letter), y: base })).filter(({ letter }) => letter.trim())
                .map((each) => ({ ...each, font, lies: this.lies }));
        }

        fillText(text, x, y) {
            const letters = this.letters(text, x, y);
            this.take({ letters }, { fill: this.fillStyle });
            if (this.heavier) { this.save(); this.lineWidth = this.heavier / this.large; this.take({ letters }, { stroke: this.fillStyle }); this.restore(); }
        }
        /** An outline that can be seen through is darker where two letters meet, so there each is a path of its own. */
        strokeText(text, x, y) {
            const letters = this.letters(text, x, y), isWhole = this.paint(this.strokeStyle).solid === 1;
            for (const drawn of isWhole ? [letters] : letters.map((letter) => [letter])) this.take({ letters: drawn }, { stroke: this.strokeStyle });
        }
        drawImage(image, x, y, wide = image.width) {
            if (Math.abs(wide * this.large - image.width) > .01) throw new Error('No picture is laid larger or smaller yet');
            this.drawn.push({ picture: { src: image.src, wide: image.width, tall: image.height, at: this.point(x, y) } });
        }
        createLinearGradient(...at) { return new Gradient('linear', at); }
        createRadialGradient(...at) { return new Gradient('radial', at); }
    }

    HTMLCanvasElement.prototype.getContext = function (...way) { return this.className === 'picture' ? original.apply(this, way) : this.recorder ??= new Recorder(this); };

    /** What `each` shape of an SVG has as its `paint`. */
    function painted(paint, each) {
        const id = paint.match(/^url\("#(.+)"\)/)?.[1];
        if (!id) return paint;

        const gradient = document.getElementById(id), { x, y, width, height } = each.getBBox();
        const [isLinear, box] = [gradient.tagName === 'linearGradient', [width, 0, 0, height, x, y]];
        const at = (...names) => names.map((name) => { const { baseVal } = gradient[name]; return baseVal.valueInSpecifiedUnits / (baseVal.unitType === baseVal.SVG_LENGTHTYPE_PERCENTAGE ? 100 : 1); });
        const made = isLinear ? new Gradient('linear', at('x1', 'y1', 'x2', 'y2'), box) : new Gradient('radial', [...at('cx', 'cy'), 0, ...at('cx', 'cy', 'r')], box);
        for (const stop of gradient.children) made.stops.push([stop.offset.baseVal, [rgba(stop.getAttribute('stop-color'))[0], +(stop.getAttribute('stop-opacity') ?? 1)]]);

        return made;
    }

    /** The letters of a `text` of an SVG, each where the browser has put it. */
    function lettersOf(text, style, lies) {
        const font = fontOf(style);

        return [...text.textContent].map((letter, at) => ({ letter, x: text.getStartPositionOfChar(at).x, y: text.getStartPositionOfChar(at).y, font, lies })).filter(({ letter }) => letter.trim());
    }

    /** All that the SVGs of the page show, where they are there. */
    function shown() {
        const pen = new Recorder();

        for (const each of document.querySelectorAll('path, rect, circle, ellipse, text')) {
            if (each.closest('defs') || (each.tagName === 'text' && !each.textContent)) continue;
            const style = getComputedStyle(each), said = (...names) => names.map((name) => each[name].baseVal.value);
            const { a, b, c, d, e, f } = each.getScreenCTM();
            Object.assign(pen, { lies: [a, b, c, d, e, f], lineWidth: parseFloat(style.strokeWidth), lineJoin: style.strokeLinejoin, lineCap: style.strokeLinecap });

            pen.beginPath();
            const shapes = {
                path: () => pen.shape(new Path2D(each.getAttribute('d'))),
                text: () => ({ letters: lettersOf(each, style, pen.lies) }),
                rect: () => { const [x, y, width, height, round] = said('x', 'y', 'width', 'height', 'rx'); round ? pen.roundRect(x, y, width, height, round) : pen.rect(x, y, width, height); },
                circle: () => pen.arc(...said('cx', 'cy', 'r'), 0, 2 * Math.PI),
                ellipse: () => pen.ellipse(...said('cx', 'cy', 'rx', 'ry'), 0, 0, 2 * Math.PI),
            };
            const shape = shapes[each.tagName]() ?? pen.shape();

            for (const way of ['fill', 'stroke']) {
                if (style[way] === 'none') continue;
                pen.globalAlpha = style.opacity * style[`${way}Opacity`];
                pen.take(shape, { [way]: painted(style[way], each) });
            }
        }
        const { width, height } = document.body.getBoundingClientRect();

        return { title: document.title, width, height, drawn: pen.drawn };
    }

    window.recorded = () => {
        const canvases = [...document.querySelectorAll('canvas:not(.picture)')].map(({ title, width, height, recorder }) => ({ title, width, height, drawn: recorder.drawn }));

        return document.querySelector('svg') ? [...canvases, shown()] : canvases;
    };
}
