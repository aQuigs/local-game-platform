import { h, style } from './dom.js';
import { textOn } from './draft.js';
import { timed } from './tray.js';

// As in the app's FormSheet.kt, which says why. What it looks like is all in style.css, under .form

/** A form under a heading, whose lines are clicked `onLine` to write on them, where they may be. */
export function formSheet({ pieces: [form] }, draft = { at: 0, written: {} }, timer, onLine) {
    const active = onLine && form.lines[draft.at];

    return h('div', { class: `form live ${onLine ? 'written' : ''}`, style: style({ lines: form.lines.length, half: Math.ceil(form.lines.length / 2) }) }, h('div', { class: 'page' },
        h('div', { class: 'heading' },
            form.start && h('b', {}, form.start),
            h('strong', {}, active?.asks ?? form.title ?? ''),
            timer && h('span', { class: 'timer', role: 'img', 'aria-label': 'Time left', ...timed(timer) }),
        ),
        h('div', { class: 'lines' }, form.lines.map(({ asks, mark, isCrossed }, line) => {
            const isAt = line === draft.at && active;
            const text = textOn(form, draft, line);

            return h(onLine ? 'button' : 'div', { class: `line ${isAt ? 'at' : ''} ${isCrossed ? 'crossed' : ''}`, 'aria-current': isAt && 'true', onclick: onLine && (() => onLine(line)) },
                h('small', { style: style({ letters: asks.length + 4 }) }, `${line + 1}. ${asks}`),
                h('b', { style: style({ letters: text.length + 1 }) }, isAt ? `${text}_` : text),
                mark && h('i', {}, mark),
            );
        })),
    ));
}
