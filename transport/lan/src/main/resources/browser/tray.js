import { h } from './dom.js';

const TICK = 250;

// One with no end stands still with what it has left
const leftOf = ({ lasts, end, left }) => Math.min(Math.max((end === undefined ? left : end - performance.now()) / lasts, 0), 1);

/** So many seconds as a clock says them. */
export const clock = (seconds) => `${Math.floor(seconds / 60)}:${`${seconds % 60}`.padStart(2, '0')}`;

/** What has an element told how much time is left, from 1 to 0, in seconds and as a clock says it, all of which has run out of no timer. */
export function timed({ lasts = 1, end, left = 0 } = {}) {
    const share = leftOf({ lasts, end, left });
    const seconds = Math.ceil(share * lasts / 1000);

    return { 'data-lasts': lasts, 'data-end': end, 'data-clock': clock(seconds), style: `--left: ${share}; --seconds: ${seconds}` };
}

/** All of it has run through one that has not been turned over. */
export function sandTimer({ lasts = 1, end, left = 0 } = {}) {
    const share = leftOf({ lasts, end, left });

    return h('svg', { class: 'sand', viewBox: '0 0 14 61', role: 'img', 'aria-label': `${Math.ceil(share * lasts / 1000)} seconds left`, ...timed({ lasts, end, left }) },
        h('path', { class: 'glass', d: 'M3 5H11C11 22 10 26 7.4 30.5C10 35 11 39 11 56H3C3 39 4 35 6.6 30.5C4 26 3 22 3 5Z' }),
        h('path', { class: 'above', d: 'M3.4 12H10.6C10.3 23 9.6 26.6 7 30.5C4.4 26.6 3.7 23 3.4 12Z' }),
        h('path', { class: 'below', d: 'M3 56C3 46 3.2 40 3.6 37Q7 33 10.4 37C10.8 40 11 46 11 56Z' }),
        share > 0 && h('path', { class: 'thread', d: 'M7 30V56' }),
        h('path', { class: 'caps', d: 'M0 0H14V4H0ZM0 57H14V61H0Z' }),
    );
}

setInterval(() => {
    for (const each of document.querySelectorAll('[data-end]')) {
        const left = leftOf(each.dataset);

        const seconds = Math.ceil(left * each.dataset.lasts / 1000);

        each.style.setProperty('--left', left);
        each.style.setProperty('--seconds', seconds);
        each.dataset.clock = clock(seconds);
    }
}, TICK);
