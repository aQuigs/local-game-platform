// How wide a piece of a set may be, and how tall, how much of it shows at least, and how far it is from set to set and from line to line, as in the app's Sets
const WIDTHS = [44, 38, 33, 29, 25, 22, 19, 16];
const ASPECT = 1.36;
const SHOWS = .8;
const APART = .4;
const GAP = 6;

// How the sets last lay: how wide their table was and a piece was, and which were in each line
let last = {};

/** How long a set of so many is, in pieces. In one too long for its line, each lies on the last. */
const lengthOf = (count, across) => Math.max(1 + SHOWS * (count - 1), Math.min(across, count), 1);

/** The sets in lines, each in the one it was in before, if it can be, and then the longest first. */
function inLines(sets, across, before) {
    const length = (line) => line.reduce((sum, set) => sum + lengthOf(sets.get(set), across) + APART, -APART);
    const takes = (line, set) => length([...line, set]) <= across;
    const lines = before.map((line) => line.filter((set) => sets.has(set)).reduce((stay, set) => (takes(stay, set) ? [...stay, set] : stay), []));

    const placed = lines.flat();
    for (const set of [...sets.keys()].filter((each) => !placed.includes(each)).sort((a, b) => sets.get(b) - sets.get(a))) {
        const line = lines.find((each) => takes(each, set));
        if (line) line.push(set);
        else lines.push([set]);
    }

    return { lines: lines.slice(0, lines.findLastIndex((line) => line.length) + 1), isWide: lines.some((line) => length(line) > across) };
}

/** Lays the sets on the table, with pieces as wide as leave them room. They change as little as can be: anew only for want of room, and with wider pieces only for much wider ones. */
export function laySets() {
    const table = document.querySelector('.sets');
    if (!table) return;

    const nodes = new Map([...table.children].map((node) => [node.dataset.set, node]));
    // The place for the next is a slot too
    const sets = new Map([...nodes].map(([set, node]) => [set, node.querySelectorAll('.card:not(.empty)').length]));
    const across = table.clientWidth;
    const isSame = last.across === across && table.querySelector('.card:not(.empty)');

    const was = isSame ? WIDTHS.indexOf(last.width) : -1;
    const tries = WIDTHS.flatMap((width, at) => (at === was - 1 ? [] : at === was ? [[width, last.lines], [width, []]] : [[width, []]]));

    for (const [width, before] of tries) {
        const { lines, isWide } = inLines(sets, across / width, before);
        last = { across, width, lines };
        if (!isWide && lines.length * (width * ASPECT + GAP) - GAP <= table.clientHeight) break;
    }

    table.style.setProperty('--card', `${last.width}px`);
    last.lines.forEach((line, at) => line.reduce((left, set) => {
        const { style } = nodes.get(set);
        const count = sets.get(set);
        const length = lengthOf(count, across / last.width);

        Object.assign(style, { left: `${left * last.width}px`, top: `${at * (last.width * ASPECT + GAP)}px` });
        style.setProperty('--step', `${count > 1 ? (length - 1) / (count - 1) * last.width : last.width}px`);

        return left + length + APART;
    }, 0));
}

addEventListener('resize', laySets);
