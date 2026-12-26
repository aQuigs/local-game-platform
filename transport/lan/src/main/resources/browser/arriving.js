// From index.html, or for a frame from that of the page it is in. Without a page there is none, as in tests of what imports this
export const { arriving } = globalThis.parent ?? {};

const brought = {};

/**
 * An address in this browser for a file, once it has come: for one that it asked for by itself and did not get, since Safari goes on by what it was first sent from the file's own, or
 * one that is more than text. A frame has it from the page it is in.
 */
export const bring = globalThis.bring = globalThis.parent?.bring ?? ((file, options) => (brought[file] ??= arriving(file, options).then(URL.createObjectURL)));

// How long a browser may take to get a picture by itself before it is brought too
const LATE = 120_000;
const asking = new Set();

// Pictures yet to come: the page shows a bar while there are any, but a frame in it has no bar
const coming = new Set();
function wait(image, isOver) {
    coming[isOver ? 'delete' : 'add'](image);
    document.getElementById?.('coming')?.toggleAttribute('hidden', !coming.size);
}

globalThis.addEventListener?.('returned', () => {
    // It would go on waiting for what was lost with the line, on every connection that it opens to a host
    stop();
    asking.forEach((give) => give());
    for (const { contentWindow } of document.querySelectorAll('iframe')) contentWindow.dispatchEvent(new Event('returned'));
});

/** A picture to draw with, asked for until it comes, when `onload` is told: from its own address, or from one in this browser if it had to be brought. */
export function pictureFrom(src, onload, looks) {
    const image = Object.assign(new Image(), looks);
    async function give() {
        if (!asking.delete(give)) return;

        const at = await bring(src, { cache: 'reload' });
        if (!image.naturalWidth) image.src = at;
    }
    asking.add(give);
    const due = setTimeout(give, LATE);
    function came(event) {
        clearTimeout(due);
        asking.delete(give);
        wait(image, true);
        onload?.(event);
    }
    // One that is here and yet fails is none that this browser can show
    const failed = () => (image.src.startsWith('blob:') ? wait(image, true) : give());
    wait(image);

    return Object.assign(image, { onload: came, onerror: failed, src });
}

const FILE = /url\((["']?)(?!["']|data:|blob:|#)([^"')]+)\1\)/g;
// Safari writes the dot in a rule of its own as `\.`
export const filesIn = (text) => [...text.matchAll(FILE)].map(([, , file]) => file.replaceAll('\\', ''));

/** Those of a style that came late, each with where it is now. */
export const late = new Map();
export const withLate = (text) => (late.size ? text.replaceAll(FILE, (whole, _, file) => (late.has(file) ? `url(${late.get(file)})` : whole)) : text);
