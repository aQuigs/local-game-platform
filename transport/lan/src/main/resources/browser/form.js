import { h, style } from './dom.js';
import { textOn } from './draft.js';
import { typesOnDevice, typing } from './keyboard.js';
import { timed } from './tray.js';

// As in the app's FormSheet.kt, which says why. What it looks like is all in style.css, under .form

// What goes on to another line
const MOVES = ['Enter', 'ArrowUp', 'ArrowDown'];

/** A form under a heading, whose lines are written on where there is an `act` to do it by: each is a field that the device's own keyboard types in, or where that has no room, a button to go on to it. */
export function formSheet({ pieces: [form] }, draft = { at: 0, written: {} }, timer, act) {
    const active = act && form.lines[draft.at];
    const isTyped = act && typesOnDevice();

    const field = (line, text, isAt) => h('input', {
        ...typing(text, 'next'),
        onfocus: () => isAt || act.line(line),
        oninput: ({ target }) => act.retype(target.value, line),
        onkeydown: (event) => {
            if (!MOVES.includes(event.key) || event.isComposing) return;
            event.preventDefault();
            act.key(event.key);
            document.querySelector('.form .line.at input').focus();
        },
    });

    return h('div', { class: `form live ${act ? 'written' : ''}`, style: style({ lines: form.lines.length, half: Math.ceil(form.lines.length / 2) }) }, h('div', { class: 'leaf' },
        h('div', { class: 'heading' },
            form.start && h('b', {}, form.start),
            h('strong', {}, active?.asks ?? form.title ?? ''),
            timer && h('span', { class: 'timer', role: 'img', 'aria-label': 'Time left', ...timed(timer) }),
        ),
        h('div', { class: 'lines' }, form.lines.map(({ asks, mark, isCrossed }, line) => {
            const isAt = line === draft.at && active;
            const text = textOn(form, draft, line);

            return h(isTyped ? 'label' : act ? 'button' : 'div', { class: `line ${isAt ? 'at' : ''} ${isCrossed ? 'crossed' : ''}`, 'aria-current': isAt && 'true', onclick: act && !isTyped && (() => act.line(line)) },
                h('small', { style: style({ letters: asks.length + 4 }) }, `${line + 1}. ${asks}`),
                isTyped ? field(line, text, isAt) : h('b', { style: style({ letters: text.length + 1 }) }, isAt ? `${text}_` : text),
                mark && h('i', {}, mark),
            );
        })),
    ));
}
