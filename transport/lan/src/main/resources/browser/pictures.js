import { bring, filesIn, late, pictureFrom, withLate } from './arriving.js';

// A browser gives up at once what it did not get of a page's pictures and fonts. Here each of them is brought until it comes

addEventListener('error', async ({ target }) => {
    const name = { IMG: 'src', image: 'href' }[target.nodeName];
    const file = name && target.getAttribute(name);

    if (file && !file.startsWith('blob:')) target.setAttribute(name, await bring(file, { cache: 'reload' }));
}, true);

// Without the fonts, which a browser would ask for anew whenever a rule changes, and Safari does not say which it has given up. They are few and small
const FONT = /@font-face \{.*?\}/g;
const written = parent.files['style.css'];
const styles = written.replaceAll(FONT, '');
const [sheet, fonts] = [document.querySelector('style'), document.head.appendChild(document.createElement('style'))];
sheet.textContent = styles;
for (const font of written.match(FONT)) {
    const [file] = filesIn(font);
    bring(file, { priority: 'low' }).then((at) => {
        fonts.append(font.replace(file, at));
        // Nothing asks for one that a canvas has drawn without
        document.fonts.forEach((face) => face.load());
    });
}

const rulesIn = ({ cssRules }) => [...cssRules].flatMap((rule) => (rule.selectorText ? [rule] : rule.cssRules ? rulesIn(rule) : []));
// What has each picture of the style sheet, whatever it is before or after, and how a browser asks for it, which for a mask is in a way of its own
const pictured = rulesIn(sheet.sheet).map(({ selectorText, cssText }) => ({ on: selectorText.replaceAll(/::[\w-]+/g, ''), files: filesIn(cssText), looks: { crossOrigin: cssText.includes('mask') ? 'anonymous' : null } })).filter(({ files }) => files.length);

// All but the drawings that others are made of, thousands of elements that would be looked through at every view
const drawn = () => [...document.body.children].filter(({ nodeName }) => nodeName !== 'svg');
const styled = () => drawn().flatMap((each) => [...each.querySelectorAll('[style*="url("]')]);

function setLate(file, at) {
    late.set(file, at);
    if (styles.includes(file)) sheet.textContent = withLate(styles);
    // What is drawn from now on has it from the start
    for (const each of styled()) each.setAttribute('style', withLate(each.getAttribute('style')));
}

// Kept, since a page that shows none of a picture may let go of it
const asked = {};
const ask = (file, looks) => (asked[`${file} ${looks?.crossOrigin ?? ''}`] ??= pictureFrom(file, ({ target }) => target.src.startsWith('blob:') && setLate(file, target.src), looks));

/**
 * Has every picture of a style on the page come, and those `ahead` of being there. A browser does not tell which did not, so each is asked for here too, before it has styled what is
 * new there, for them to be sent only once.
 */
export function bringPictures(ahead = []) {
    const parts = drawn();

    for (const { on, files, looks } of pictured) {
        if (parts.some((each) => each.querySelector(on))) files.forEach((file) => ask(file, looks));
    }
    for (const file of [...ahead, ...styled().flatMap((each) => filesIn(each.getAttribute('style')))]) ask(file);
}
