import { h } from './dom.js';

// In letters, the most that one line of a phone has room for
const LINE = 40;

/** Strips of paper with words on them, one under another, as the app's PaperStrips. `touch` says how the one at a position looks and what clicking it does. */
export const strips = ({ pieces }, touch) => h('div', { class: 'strips' }, pieces.map(({ words, lead, paper, isCrossed }, position) => {
    const [looks = '', onclick] = touch(position);

    return h(onclick ? 'button' : 'div', { class: `strip ${paper} ${words.length > LINE ? 'long' : ''} ${isCrossed ? 'crossed' : ''} ${looks}`, onclick }, h('b', { style: `--letters: ${words.length}` }, words), lead && h('small', { style: `--letters: ${lead.length}` }, lead));
}));
