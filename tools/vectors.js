/* What tools/vectors.py puts in place of a canvas: it takes down what is drawn, with every point where it comes to lie, for that to write as SVG. */
{
    const original = HTMLCanvasElement.prototype.getContext;
    const pen = original.call(document.createElement('canvas'), '2d');

    class Gradient {
        constructor(kind, ...at) { this.kind = kind; this.at = at; this.stops = []; }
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
            Object.assign(this, { fillStyle: '#000', strokeStyle: '#000', lineWidth: 1, lineJoin: 'miter', globalAlpha: 1, shadowColor: 'transparent', shadowBlur: 0, shadowOffsetY: 0,
                font: '10px sans-serif', textAlign: 'start', textBaseline: 'alphabetic', letterSpacing: '0px', lies: [1, 0, 0, 1, 0, 0], dash: [], clipped: null });
        }

        save() { const { canvas, drawn, kept, path, ...state } = this; kept.push(state); }
        restore() { Object.assign(this, this.kept.pop()); }
        transform(a, b, c, d, e, f) { const [A, B, C, D, E, F] = this.lies; this.lies = [A * a + C * b, B * a + D * b, A * c + C * d, B * c + D * d, A * e + C * f + E, B * e + D * f + F]; }
        translate(x, y) { this.transform(1, 0, 0, 1, x, y); }
        scale(x, y) { this.transform(x, 0, 0, y, 0, 0); }
        rotate(turn) { this.transform(Math.cos(turn), Math.sin(turn), -Math.sin(turn), Math.cos(turn), 0, 0); }
        setLineDash(dash) { this.dash = dash; }

        point(x, y) { const [a, b, c, d, e, f] = this.lies; return [a * x + c * y + e, b * x + d * y + f]; }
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
            if (turn) throw new Error('No ellipse lies askew yet');
            const whole = Math.PI * 2;
            let sweep = isBack ? from - to : to - from;
            sweep = sweep >= whole ? whole : ((sweep % whole) + whole) % whole;
            const at = (angle) => [x + across * Math.cos(angle), y + down * Math.sin(angle)];
            const parts = Math.ceil(sweep / (whole * .49));
            this.lineTo(...at(from));
            for (let part = 1; part <= parts; part++) {
                const end = at(from + (isBack ? -1 : 1) * sweep * part / parts);
                this.path.push(['A', [this.point(...end)], [across * this.large, down * this.large], isBack === this.isMirrored ? 1 : 0]);
                this.last = end;
            }
        }

        arcTo(a, b, x, y, r) {
            const [px, py] = this.last, toward = (qx, qy) => { const long = Math.hypot(qx - a, qy - b); return [(qx - a) / long, (qy - b) / long]; };
            const [u, v] = [toward(px, py), toward(x, y)];
            const reach = r / Math.tan(Math.acos(u[0] * v[0] + u[1] * v[1]) / 2);
            this.lineTo(a + u[0] * reach, b + u[1] * reach);
            const end = [a + v[0] * reach, b + v[1] * reach], isRight = u[0] * v[1] - u[1] * v[0] < 0;
            this.path.push(['A', [this.point(...end)], [r * this.large, r * this.large], isRight === this.isMirrored ? 0 : 1]);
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
            const { kind, at, stops } = style;
            const faded = stops.map(([offset, [color, solid]]) => [offset, color, solid * this.globalAlpha]);
            if (kind === 'linear') return { kind, at: [this.point(at[0], at[1]), this.point(at[2], at[3])], stops: faded };

            const [, , inner, x, y, outer] = at;
            // From the middle on, as not all that reads this knows a gradient that starts further out or aside
            return { kind, at: [this.point(x, y)], reach: outer * this.large, stops: faded.map(([offset, ...ink]) => [(inner + offset * (outer - inner)) / outer, ...ink]) };
        }

        take(shape, { fill = null, stroke = null, rule = 'nonzero' }) {
            const [color, solid] = rgba(this.shadowColor);
            const shadow = solid * this.globalAlpha > 0 && (this.shadowBlur || this.shadowOffsetY) ? { color, solid: solid * this.globalAlpha, blur: this.shadowBlur, down: this.shadowOffsetY } : null;
            const line = stroke && { ...this.paint(stroke), wide: this.lineWidth * this.large, join: this.lineJoin, dash: this.dash.map((each) => each * this.large) };
            this.drawn.push(structuredClone({ ...shape, fill: fill && this.paint(fill), line, rule, shadow, clip: this.clipped }));
        }

        fill(rule = 'nonzero') { this.take({ path: this.path }, { fill: this.fillStyle, rule }); }
        stroke() { this.take({ path: this.path }, { stroke: this.strokeStyle }); }
        whole(x, y, w, h, how) { const kept = this.path; this.path = []; this.rect(x, y, w, h); this.take({ path: this.path }, how); this.path = kept; }
        fillRect(x, y, w, h) { this.whole(x, y, w, h, { fill: this.fillStyle }); }
        strokeRect(x, y, w, h) { this.whole(x, y, w, h, { stroke: this.strokeStyle }); }

        ready() { const { font, letterSpacing } = this; Object.assign(pen, { font, letterSpacing, textAlign: 'left', textBaseline: 'alphabetic' }); }
        measureText(text) { this.ready(); return pen.measureText(text); }

        /** Each letter by itself, where the browser would have put it. */
        letters(text, x, y) {
            this.ready();
            text = `${text}`;
            const width = (part) => pen.measureText(part).width;
            const left = x - ({ center: .5, right: 1, end: 1 }[this.textAlign] ?? 0) * width(text);
            const high = pen.measureText('H').actualBoundingBoxAscent;
            pen.textBaseline = this.textBaseline;
            const base = y + high - pen.measureText('H').actualBoundingBoxAscent;
            this.ready();
            const { fontFamily, fontWeight, fontStyle, fontSize } = Object.assign(document.createElement('i'), { style: `font: ${pen.font}` }).style;

            return [...text].map((letter, at, all) => ({ letter, x: left + width(all.slice(0, at + 1).join('')) - width(letter), y: base })).filter(({ letter }) => letter.trim())
                .map((each) => ({ ...each, font: { family: fontFamily.replaceAll('"', ''), weight: { normal: 400, bold: 700 }[fontWeight] ?? +fontWeight, isItalic: fontStyle === 'italic', size: parseFloat(fontSize) }, lies: this.lies }));
        }

        fillText(text, x, y) { this.take({ letters: this.letters(text, x, y) }, { fill: this.fillStyle }); }
        strokeText(text, x, y) { this.take({ letters: this.letters(text, x, y) }, { stroke: this.strokeStyle }); }
        createLinearGradient(...at) { return new Gradient('linear', ...at); }
        createRadialGradient(...at) { return new Gradient('radial', ...at); }
    }

    HTMLCanvasElement.prototype.getContext = function () { return this.recorder ??= new Recorder(this); };
    window.recorded = () => [...document.querySelectorAll('canvas')].map(({ title, width, height, recorder }) => ({ title, width, height, drawn: recorder.drawn }));
}
