// What a browser lacks that is from before import maps, nested styles and container queries, as Safari before 16.5, for the page to play there as it is. index.html has it nowhere else.
// In a function, as Safari 15 loses what a block has declared once a function in it is called later
(() => {
    const lend = (to, all) => {
        for (const [name, value] of Object.entries(all)) if (!(name in to)) Object.defineProperty(to, name, { value, writable: true, configurable: true });
    };

    lend(Array.prototype, {
        toSorted(order) {
            return [...this].sort(order);
        },
        with(at, value) {
            const all = [...this];
            all.splice(at, 1, value);
            return all;
        },
    });
    lend(AbortSignal, {
        timeout(wait) {
            const giving = new AbortController();
            setTimeout(() => giving.abort(), wait);
            return giving.signal;
        },
    });
    lend(CanvasRenderingContext2D.prototype, {
        roundRect(x, y, wide, high, round) {
            const [right, foot, most] = [x + wide, y + high, Math.min(round, wide / 2, high / 2)];
            this.moveTo(x + most, y);
            this.arcTo(right, y, right, foot, most);
            this.arcTo(right, foot, x, foot, most);
            this.arcTo(x, foot, x, y, most);
            this.arcTo(x, y, right, y, most);
            this.closePath();
        },
    });

    // How wide the shadows of solid.js and its pictures are, which shrink smoothly only in a power of two
    const WIDE = 2048;
    // What a shader of before WebGL 2 has under another name or not at all, as how deep a shadow is, which it keeps as a color
    const LENT = `
        uniform bool isShadow;
        varying float deep;
        const vec4 DEEP = vec4(1.0, 255.0, 65025.0, 16581375.0);
        vec4 texture(sampler2D from, vec2 at) { return texture2D(from, at); }
        float texture(sampler2D from, vec3 at) { return step(at.z, dot(texture2D(from, at.xy), 1.0 / DEEP)); }
        #define textureSize(from, level) ivec2(${WIDE})`.replace(/^ +/gm, '');
    const DEPTH = `void main() {
        if (isShadow) {
            vec4 parts = fract(deep * DEEP);
            gl_FragColor = parts - vec4(parts.yzw / 255.0, 0.0);
            return;
        }`;

    const CORNERS = (half) => half
        .replace(/\bflat out vec4 (\w+);/, 'varying float deep;\nvarying vec4 flat_$1;\n#define $1 flat_$1')
        .replace(/\blayout\(location = \d\) in\b/g, 'attribute')
        .replace(/^out\b/gm, 'varying')
        .replace(/gl_Position = [^;]*;/, '$&\n    deep = gl_Position.z / 2.0 + 0.5;');
    // What is the same all over a triangle is only nearly so
    const BETWEEN = (half) => half
        .replace(/\bflat in vec4 (\w+);/, 'varying vec4 flat_$1;\n#define $1 vec4(flat_$1.rgb, floor(flat_$1.a + 0.5))')
        .replace(/^in\b/gm, 'varying')
        .replace(/^out vec4 (\w+);/m, `#define $1 gl_FragColor${LENT}`)
        .replace('void main() {', DEPTH);

    /** The half that is asked for of a shader of WebGL 2, as solid.glsl, as one of before that. */
    function shader(text) {
        const [both, corners, between] = text.split(/^#(?:ifdef CORNERS|else|endif)$/m);

        return (both + (text.includes('#define CORNERS') ? CORNERS(corners) : BETWEEN(between)))
            .replace('#version 300 es\n', '')
            .replace('precision highp sampler2DShadow;', '')
            .replace('sampler2DShadow', 'sampler2D')
            .replace(/\bmat3\((\w+)\)/g, 'mat3($1[0].xyz, $1[1].xyz, $1[2].xyz)')
            .replace(/(\w+) % (\d+)/g, '($1 - $1 / $2 * $2)');
    }

    /** What solid.js draws with, made of WebGL 1. */
    function solidly(gl) {
        const { shaderSource, linkProgram, texImage2D, texParameteri, framebufferTexture2D, bindFramebuffer } = gl;
        let corners;

        return Object.assign(gl, {
            shaderSource(part, text) {
                corners ??= [...text.matchAll(/layout\(location = (\d)\) in \w+ (\w+)/g)];
                shaderSource.call(gl, part, shader(text));
            },
            linkProgram(program) {
                for (const [, at, name] of corners) gl.bindAttribLocation(program, at, name);
                linkProgram.call(gl, program);
            },
            texImage2D(...all) {
                const picture = all.pop();
                const square = Object.assign(document.createElement('canvas'), { width: WIDE, height: WIDE });
                square.getContext('2d').drawImage(picture, 0, 0, WIDE, WIDE);
                texImage2D.call(gl, ...all, square);
                // Or its memory is held until it is collected
                square.width = 0;
            },
            texStorage2D: (type, levels, format, wide, high) => texImage2D.call(gl, type, 0, gl.RGBA, wide, high, 0, gl.RGBA, gl.UNSIGNED_BYTE, null),
            // Shadows are compared by the shader itself, and between two depths there is none
            texParameteri: (type, name, value) => name && texParameteri.call(gl, type, name, value === gl.LINEAR ? gl.NEAREST : value),
            framebufferTexture2D(to, at, ...all) {
                const nearest = gl.createRenderbuffer();
                framebufferTexture2D.call(gl, to, gl.COLOR_ATTACHMENT0, ...all);
                gl.bindRenderbuffer(gl.RENDERBUFFER, nearest);
                gl.renderbufferStorage(gl.RENDERBUFFER, gl.DEPTH_COMPONENT16, WIDE, WIDE);
                gl.framebufferRenderbuffer(to, at, gl.RENDERBUFFER, nearest);
            },
            bindFramebuffer(type, to) {
                bindFramebuffer.call(gl, type, to);
                if (!to) return;

                gl.clearColor(1, 1, 1, 1);
                gl.clear(gl.COLOR_BUFFER_BIT);
            },
        });
    }

    // An iPad Air 2 has no WebGL 2, whatever its Safari
    const { getContext } = HTMLCanvasElement.prototype;
    HTMLCanvasElement.prototype.getContext = function (type, asked) {
        const pen = getContext.call(this, type, asked);
        if (pen || type !== 'webgl2') return pen;

        const gl = getContext.call(this, 'webgl', asked);
        return !gl || gl.texStorage2D ? gl : solidly(gl);
    };

    /** The symbols of a code of Huffman's, in which they have codes of these `lengths`, each by its code with a 1 before it. */
    function codeOf(lengths) {
        const symbols = new Map();
        for (let [length, code] = [1, 2]; length < 16; length++, code <<= 1) lengths.forEach((each, symbol) => each === length && symbols.set(code++, symbol));
        return symbols;
    }

    const FIXED = [codeOf([...Array(144).fill(8), ...Array(112).fill(9), ...Array(24).fill(7), ...Array(8).fill(8)]), codeOf(Array(30).fill(5))];
    const ORDER = [16, 17, 18, 0, 8, 7, 9, 6, 10, 5, 11, 4, 12, 3, 13, 2, 14, 1, 15];

    /** What zlib `packed`, by RFC 1951 but for what it could not make smaller, between the two bytes and the sum that RFC 1950 puts around it. */
    function unpacked(packed) {
        const out = [];
        let [at, held, holds] = [2, 0, 0];

        function bits(count) {
            for (; holds < count; holds += 8) held |= packed[at++] << holds;
            const value = held & ((1 << count) - 1);
            held >>>= count;
            holds -= count;
            return value;
        }

        function symbol(symbols) {
            for (let code = 2 | bits(1); code < 1 << 16; code = code << 1 | bits(1)) if (symbols.has(code)) return symbols.get(code);
            throw new Error('What is packed is broken');
        }

        /** The length or distance that is `at` such a place in the list of them, where each `step` takes one bit more to say which it is. */
        function grown(at, step) {
            const [size, extra] = [1 << step, Math.max(0, (at >> step) - 1)];
            return (at < size ? at : (size + at % size) << extra) + bits(extra);
        }

        function codes() {
            const [literals, distances, given] = [bits(5) + 257, bits(5) + 1, bits(4) + 4];
            const lengths = Array(19).fill(0);
            for (const symbol of ORDER.slice(0, given)) lengths[symbol] = bits(3);

            const code = codeOf(lengths);
            const all = [];
            while (all.length < literals + distances) {
                const next = symbol(code);
                if (next < 16) all.push(next);
                else if (next === 16) all.push(...Array(3 + bits(2)).fill(all[all.length - 1]));
                else all.push(...Array(next === 17 ? 3 + bits(3) : 11 + bits(7)).fill(0));
            }

            return [codeOf(all.slice(0, literals)), codeOf(all.slice(literals))];
        }

        for (let isLast = false; !isLast;) {
            isLast = bits(1);
            const [literal, distance] = bits(2) === 1 ? FIXED : codes();

            for (let next; (next = symbol(literal)) !== 256;) {
                if (next < 256) {
                    out.push(next);
                    continue;
                }

                const length = next === 285 ? 258 : grown(next - 257, 2) + 3;
                const from = out.length - 1 - grown(symbol(distance), 1);
                for (let copied = 0; copied < length; copied++) out.push(out[from + copied]);
            }
        }

        return Uint8Array.from(out);
    }

    lend(window, {
        // Only for what zlib packed, all that the page asks it for
        DecompressionStream: class {
            constructor() {
                const parts = [];
                const { readable, writable } = new TransformStream({
                    transform(part) {
                        for (const byte of part) parts.push(byte);
                    },
                    flush: (stream) => stream.enqueue(unpacked(Uint8Array.from(parts))),
                });
                Object.assign(this, { readable, writable });
            }
        },
    });

    // Which elements are containers, by their selector and with their name, and what is asked of them. A frame has them from the page it is in, which read the styles
    const { containers, queries } = parent.older ?? { containers: [], queries: [] };

    /** `value` without what this browser cannot read: a hundredth of a container is a variable here, black lies over the color it is mixed with, and of any other mix only the first color is left. WebKit of Safari 15's time that knows a clip of one side paints next to nothing in it. */
    const plain = (value) => value
        .replace(/^overflow: clip/, 'overflow: hidden')
        .replace(/^overflow-x: clip$/, '')
        .replace(/(-?[\d.]+)cq([wh])\b/g, 'calc($1 * var(--cq$2))')
        .replace(/^(background: )color-mix\(in srgb, (var\(--[\w-]+\)), #000 (\d+%)\)$/, '$1linear-gradient(rgb(0 0 0 / $3), rgb(0 0 0 / $3)), $2')
        .replace(/color-mix\(in srgb, (var\(--[\w-]+\))[^,]*, (?:var\([^)]*\)|[^()])*\)/g, '$1');

    /** The declarations and rules of a style sheet, each rule with what is `inside` it. */
    function parsed(text) {
        const open = [[]];
        let from = 0;

        for (const { 0: mark, index } of text.matchAll(/"[^"]*"|'[^']*'|[{};]/g)) {
            if (!'{};'.includes(mark)) continue;
            const head = text.slice(from, index).trim();
            from = index + 1;

            if (mark === '{') {
                const inside = [];
                open[0].push({ head, inside });
                open.unshift(inside);
            } else {
                if (head) open[0].push({ head });
                if (mark === '}') open.shift();
            }
        }

        return open[0];
    }

    /** Each of the selectors in a list of them, whose own lists stay whole. */
    function each(list) {
        const all = [''];
        let deep = 0;

        for (const mark of list) {
            deep += { '(': 1, ')': -1 }[mark] ?? 0;
            if (mark === ',' && !deep) all.push('');
            else all[all.length - 1] += mark;
        }

        return all.map((one) => one.trim());
    }

    const nested = (list, within) => each(list).map((one) => (one.includes('&') ? one : `& ${one}`).replaceAll('&', `:is(${within})`)).join();

    /** Has every container told whether it is as `asked`, and gives what then finds what is in one that is. */
    function query(asked) {
        const [, name, least, side, sign, bound] = /^@container (\w+) \((?:(min|max)-)?([\w-]+?)(:| <) ([\d.]+)(?:px)?\)$/.exec(asked);
        const holds = (size) => (sign === ' <' ? size < bound : least === 'min' ? size >= bound : size <= bound);

        return `:where([data-holds~="${queries.push({ name, side, holds }) - 1}"] *)`;
    }

    /** What makes its element a container, or any other declaration as this browser can read it. */
    function declared(line, on) {
        const [, name, type] = /^container(?:-type)?: (?:(\w+) \/ )?([\w-]+)$/.exec(line) ?? [];
        if (!type) return { line: `${plain(line)};` };

        const isTall = type === 'size';
        containers.push({ on, name });

        return {
            line: `contain: ${isTall ? 'size ' : ''}style;`,
            within: `${nested('> *, &::before, &::after', on)} { --cqw: var(--own-cqw); ${isTall ? '--cqh: var(--own-cqh);' : ''} }`,
        };
    }

    /** These rules with none inside another, in the order they are in, for what is `within` and, in a query, only `where` it holds. */
    function written(items, within, where = '') {
        let [all, own, after] = ['', '', ''];
        const close = () => {
            if (own) all += `${each(within).map((one) => one.replace(/(::[\w-]+)?$/, `${where}$1`))} { ${own} } ${after}`;
            [own, after] = ['', ''];
        };

        for (const { head, inside } of items) {
            if (!inside) {
                const { line, within: rule = '' } = declared(head, within);
                own += line;
                after += rule;
                continue;
            }

            close();
            if (head.startsWith('@container')) all += written(inside, within, query(head));
            else if (/^@(media|supports|keyframes)/.test(head)) all += `${head} { ${written(inside, within, where)} }`;
            else all += written(inside, within ? nested(head, within) : head, where);
        }
        close();

        return all;
    }

    // Where nothing is clipped at the sides, it is the page itself that must not scroll aside
    const style = (text) => `:root { --cqw: 1vw; --cqh: 1vh; overflow-x: hidden; } ${written(parsed(text.replace(/\/\*[^]*?\*\//g, '')))}`;

    // What of these an element with a style of its own is drawn with is written by the page's scripts
    const { setAttribute } = Element.prototype;
    Element.prototype.setAttribute = function (name, value) {
        setAttribute.call(this, name, name === 'style' ? plain(`${value}`) : value);
    };

    // Containers in containers are as large as those around them have them, so they are measured until none changes
    const DEEPEST = 5;
    const measured = getComputedStyle;

    /** How large an element is inside, in pixels, as far as it is a container of that as the page is now, and drawn. */
    function insideOf(node) {
        const looks = measured(node);
        if (!looks.contain.includes('style')) return {};

        const less = (...sides) => sides.reduce((sum, side) => sum + parseFloat(looks[`padding${side}`]) + parseFloat(looks[`border${side}Width`]), 0);
        const width = parseFloat(looks.width) - less('Left', 'Right');
        if (!looks.contain.includes('size')) return { width };

        const height = parseFloat(looks.height) - less('Top', 'Bottom');
        return { width, height, 'aspect-ratio': width / height };
    }

    const hundredth = (size) => (size >= 0 ? `${size / 100}px` : '');

    // What each container was last told, which the page takes off it whenever it draws that anew
    const told = new WeakMap();

    function write(node, all) {
        const news = Object.entries(all).filter(([name, value]) => (name === 'holds' ? node.dataset.holds ?? '' : node.style.getPropertyValue(name)) !== value);
        for (const [name, value] of news) name === 'holds' ? (node.dataset.holds = value) : node.style.setProperty(name, value);

        return news.length > 0;
    }

    /** Tells what is in a container how large it is inside, its `box`, and gives whether that is news. */
    function tell(node, box) {
        const names = containers.filter(({ on, name }) => name && node.matches(on)).map(({ name }) => name);
        // It is not in itself, so what it is in tells it apart from what is in it
        const around = node.parentElement.style;
        const all = {
            holds: queries.flatMap(({ name, side, holds }, at) => (names.includes(name) && holds(box[side]) ? [at] : [])).join(' '),
            '--own-cqw': hundredth(box.width),
            '--own-cqh': hundredth(box.height),
            '--cqw': around.getPropertyValue('--own-cqw'),
            '--cqh': around.getPropertyValue('--own-cqh'),
        };

        told.set(node, all);
        return write(node, all);
    }

    const changes = new MutationObserver(settle);
    // A frame later, as what it tells changes sizes again, which is an error at once
    const sizes = new ResizeObserver(() => requestAnimationFrame(settle));

    function settle() {
        if (!containers.length || !document.body) return;

        // Not in the drawings that others are made of, thousands of elements
        const all = [...document.body.children].filter(({ nodeName }) => nodeName !== 'svg').flatMap((part) => [...part.querySelectorAll(containers.map(({ on }) => on))]);
        for (const node of all) {
            if (told.has(node)) write(node, told.get(node));
            else sizes.observe(node);
        }

        for (let [turn, isNews] = [0, true]; isNews && turn < DEEPEST; turn++) {
            // All measured before any is told, or the page would be laid out anew for each
            const boxes = all.map(insideOf);
            isNews = all.filter((node, at) => tell(node, boxes[at])).length > 0;
        }
        changes.takeRecords();
    }

    changes.observe(document, { subtree: true, childList: true, attributes: true, characterData: true });
    addEventListener('resize', settle);

    // The page measures what it has just drawn, before any observer hears of that
    const MEASURES = [
        [Element.prototype, ['getBoundingClientRect', 'clientWidth', 'clientHeight']],
        [HTMLElement.prototype, ['offsetWidth', 'offsetHeight', 'offsetLeft', 'offsetTop']],
        [window, ['getComputedStyle']],
    ];
    for (const [type, names] of MEASURES) {
        for (const name of names) {
            const property = Object.getOwnPropertyDescriptor(type, name);
            const how = property.get ? 'get' : 'value';
            const measure = property[how];

            Object.defineProperty(type, name, {
                ...property,
                [how](...all) {
                    if (changes.takeRecords().length) settle();
                    return measure.apply(this, all);
                },
            });
        }
    }

    const IMPORT = /(import (?:\{[^}]*\} from )?)'([\w-]+\.js)'/g;

    /**
     * The address of the module `first` among these `sources`, each made a module of its own by `addressOf`, with the addresses of those it imports written into it. Of two that import
     * each other, neither can have the other's: the later one has that of a stand-in, which has nothing to give until the other has run.
     */
    function addressIn(sources, addressOf, first) {
        const standIns = {};
        const addresses = {};
        const exported = (name) => [...sources[name].matchAll(/^export (?:async )?(?:const|let|class|function) (\w+)/gm)].map(([, each]) => each);

        function standIn(name) {
            return addressOf(`stand-in-${name}`, `export let ${exported(name)};\n(window.standIns ??= {})['${name}'] = (all) => ({ ${exported(name)} } = all);`);
        }
        function address(name, above) {
            if (above.includes(name)) return (standIns[name] ??= standIn(name));
            if (addresses[name]) return addresses[name];

            const source = sources[name].replace(IMPORT, (whole, before, from) => `${before}'${address(from, [...above, name])}'`);
            return (addresses[name] = addressOf(name, standIns[name] ? `${source}\nwindow.standIns['${name}']({ ${exported(name)} });` : source));
        }

        return address(first, []);
    }

    /** Has the frames of the page start as it does, and gives where it starts itself. */
    function start(sources, addressOf) {
        files['still.html'] = files['still.html']
            .replace(/.*'importmap'.*\n/, '')
            .replace(/(<style>)([^]*?)(<\/style>)/, (all, open, text, close) => open + style(text) + close)
            .replace("'still.js'", `'${addressIn(sources, addressOf, 'still.js')}'`)
            .replace('<meta', `<script src="${addressOf('old.js', files['old.js'])}"></script>\n    <meta`);

        return addressIn(sources, addressOf, 'main.js');
    }

    window.older = { containers, queries, shader, style, start };
})();
