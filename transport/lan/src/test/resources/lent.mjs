// Fails where old.js would have a browser of before import maps read something that it cannot, given all that the page is made of

import assert from 'node:assert/strict';
import fs from 'node:fs';
import vm from 'node:vm';
import zlib from 'node:zlib';
import { SHADER } from './contraptionplan.js';

const read = (name) => String(fs.readFileSync(name));

// A page with nothing on it
const measures = (...names) => Object.defineProperties(class {}.prototype, Object.fromEntries(names.map((name) => [name, { value() {}, configurable: true }]))).constructor;
const Observer = class { observe() {} takeRecords() { return []; } };
const files = { 'still.html': read('still.html'), 'old.js': read('old.js') };
const page = {
    files, AbortSignal: class {}, AbortController, TransformStream, CanvasRenderingContext2D: class {}, HTMLCanvasElement: class {}, MutationObserver: Observer, ResizeObserver: Observer,
    Element: measures('getBoundingClientRect', 'clientWidth', 'clientHeight', 'setAttribute'), HTMLElement: measures('offsetWidth', 'offsetHeight', 'offsetLeft', 'offsetTop'),
    document: {}, addEventListener() {}, getComputedStyle() {},
};
page.window = page.parent = vm.createContext(page);
vm.runInContext("for (const name of ['toSorted', 'toReversed', 'toSpliced', 'with']) delete Array.prototype[name]", page);
vm.runInContext(files['old.js'], page);

assert.doesNotMatch(read('style.css'), /@container \(/, 'a query that does not name its container, which old.js goes by');
const styled = page.older.style(read('style.css'));

const sources = { ...JSON.parse(read('scripts')), 'app.js': read('app.js') };
const lent = vm.runInContext('[Array.prototype, AbortSignal, CanvasRenderingContext2D.prototype, window].flatMap(Object.getOwnPropertyNames)', page);
// What Safari 16.5 has, as others are not lent anything, and what not even that has
const newer = /\.(toSorted|toReversed|toSpliced|with|roundRect|requestSubmit)\(|AbortSignal\.(timeout)|new (DecompressionStream|CompressionStream|OffscreenCanvas|CSSStyleSheet)|(\(\?<[=!])/g;
const newest = /\.(union|intersection|difference|isSubsetOf|isSupersetOf|isDisjointFrom|groupBy|withResolvers|fromAsync|checkVisibility|showPopover|startViewTransition)\(|AbortSignal\.any|\.(values|keys|entries)\(\)\.(map|filter|some|every|find|reduce|forEach|toArray)\(|Promise\.try/;
for (const [name, source] of Object.entries(sources)) {
    assert.deepEqual([...source.matchAll(newer)].map((found) => found.slice(1).find(Boolean)).filter((each) => !lent.includes(each)), [], `${name} has what Safari 15 lacks, and old.js does not lend it`);
    assert.doesNotMatch(source, newest, `${name} has what came after Safari 16.5, where old.js is not asked for`);
    if (name !== 'contraption.js') assert.doesNotMatch(source, /'webgl2'/, `${name} draws with WebGL 2, of which old.js lends only what solid.js uses`);
}

for (const half of ['#define CORNERS\n', '']) {
    const shader = page.older.shader(`#version 300 es\n${half}${SHADER}`).replace(/\/\/.*/g, '');
    assert.doesNotMatch(shader, /#version|\blayout\b|\bflat\b|^(in|out) |sampler2DShadow| % |\bmat3\(\w+\)|\bu?int\[|\buvec|texelFetch|gl_VertexID|\bswitch\b/m, 'a shader that needs WebGL 2');
}

// Each module finds all it imports, though a browser knows an address only once what is there is written
const modules = new Map();
const addressOf = (name, source) => {
    const address = `blob:${modules.size}`;
    modules.set(address, name === 'old.js' ? source : new vm.SourceTextModule(source, { identifier: name }));
    return address;
};
const starts = [page.older.start(sources, addressOf), /import '(blob:\d+)'/.exec(files['still.html'])[1]];
for (const address of starts) await modules.get(address).link((from) => modules.get(from));
assert.match(modules.get(/src="(blob:\d+)"/.exec(files['still.html'])[1]), /window\.older/, 'a frame is lent the same');
assert.doesNotMatch(files['still.html'], /importmap/);

for (const css of [styled, /<style>([^]*)<\/style>/.exec(files['still.html'])[1]]) {
    const plain = css.replaceAll('@supports not selector(&)', '@supports').replace(/"[^"]*"|'[^']*'/g, '');
    assert.doesNotMatch(plain, /(?:^|[{};])\s*[^@\s{};][^{};]*\{[^{}]*\{/, 'a rule in another');
    assert.equal(plain.split('{').length, plain.split('}').length);
    assert.doesNotMatch(plain, /[\d.]cq|&|@container|container-type|color-mix|undefined|NaN|overflow(?:-[xy])?: clip|\dr?lh\b|light-dark|oklch|(?:rgb|hsl)a?\(from|\blinear\(|offset-path|:user-valid|::[\w-]+:where|@(?:layer|property|scope|starting-style)|subgrid|@media[^{]*[<>]/, 'a style newer than Safari 15');
}

for (const [text, how] of [['', {}], [read('style.css'), {}], ['aab'.repeat(9), { strategy: zlib.constants.Z_FIXED }]]) {
    const packed = new Blob([zlib.deflateSync(text, how)]).stream().pipeThrough(new page.DecompressionStream('deflate'));
    assert.equal(await new Response(packed).text(), text);
}
