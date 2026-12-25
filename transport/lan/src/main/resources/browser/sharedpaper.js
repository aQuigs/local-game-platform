// Cards that are printed on the same paper as others, put together as the app's Scans does it
import { EDITION, INK, PAPERS, SQUARE } from './papers.js';

async function read(path) {
    const picture = Object.assign(new Image(), { src: `${path}?${EDITION}` });
    await picture.decode();

    return picture;
}

const sheets = {};

/** Read once, unless that failed, as over a line that was down. */
const paper = (path) => sheets[path] ??= read(path).catch((failure) => {
    delete sheets[path];
    throw failure;
});

async function together(path) {
    const { papers, patches } = PAPERS[path];
    const [own, ...shared] = await Promise.all([read(path), ...papers.map(paper)]);
    const [width, height] = [own.naturalWidth, own.naturalHeight];
    const canvas = Object.assign(document.createElement('canvas'), { width, height });
    const pen = canvas.getContext('2d');

    pen.drawImage(own, 0, 0);
    pen.globalCompositeOperation = 'source-atop';
    shared.forEach((each) => pen.drawImage(each, 0, 0));

    pen.globalCompositeOperation = 'source-over';
    patches.forEach(([left, top, right, bottom]) => {
        const at = [left, top, right - left, bottom - top].map((squares) => squares * SQUARE);
        pen.drawImage(own, ...at, ...at);
    });

    pen.globalCompositeOperation = 'destination-over';
    pen.fillStyle = INK;
    pen.fillRect(0, 0, width, height);

    const file = await new Promise((done) => canvas.toBlob(done, 'image/jpeg', .95));
    // Safari allows only so much of these at once, and is slow to let go
    canvas.width = 0;

    return URL.createObjectURL(file);
}

const looks = document.head.appendChild(document.createElement('style')).sheet;
const shown = new Set();

/** What an element has to have to show the card with its picture at that path. By a rule of the page's own once it is put together, so that it stays whatever is drawn anew meanwhile. */
export function scan(path) {
    if (!PAPERS[path]) return { style: `background-image: url("${path}")` };

    if (!shown.has(path)) {
        shown.add(path);
        together(path).then((address) => looks.insertRule(`.scanned [data-scan="${path}"] { background-image: url("${address}"); }`), () => shown.delete(path));
    }

    return { 'data-scan': path };
}
