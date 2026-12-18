import { h, style } from './dom.js';
import { WEB_ADDRESS } from './links.js';

// The longest remark a table shows
const LONGEST = 200;

// As the app's `ECHO_MILLIS`
const ECHO = 500;

/** What was said, with its web addresses as links that open beside the game. Splitting by a group leaves them at the odd places. */
const linked = (text) => text.split(WEB_ADDRESS).map((part, index) => index % 2
    ? h('a', { href: /^www/i.test(part) ? `https://${part}` : part, target: '_blank', rel: 'noreferrer' }, part)
    : part);

/** The name this browser is at the table by, as the app's `Place.me`. */
export const me = ({ players, seat, watchers, watching }) => (seat === undefined ? watchers[watching] : players[seat]);

export function chatButton({ unread }, act) {
    return h('button', { class: 'door', onclick: act.chat, 'data-unread': unread || undefined, 'aria-label': unread ? `Chat, ${unread} unread` : 'Chat' }, 'Chat');
}

/** What someone else has just said, who has come to watch, or anything else that pops up while the chat is closed, which a click opens the chat at unless it `open`s something else, and its close button puts away. Always on the page, for what comes into it to be read out. */
export function arrivals({ arrival }, act) {
    return h('div', { class: 'arrivals', role: 'status' }, arrival && h('div', {},
        h('button', { onclick: arrival.open ?? act.chat, style: arrival.lines && style({ lines: arrival.lines }) },
            arrival.by && h('small', {}, arrival.by), h('span', {}, arrival.text), arrival.action && h('b', {}, arrival.action)),
        h('button', { class: 'close', 'aria-label': 'Dismiss', onclick: act.putAway })));
}

/** Empties a field that has been sent, and again if the keyboard puts back what it had of it, as the app's `isEchoOf`. */
function clear(field) {
    const sent = ` ${field.value.trim()}`;
    let before = '';
    const wipe = () => {
        if (!before && sent.endsWith(` ${field.value.trim()}`)) field.value = '';
        before = field.value;
    };

    field.value = '';
    field.addEventListener('input', wipe);
    setTimeout(() => field.removeEventListener('input', wipe), ECHO);
}

/** What everyone says to each other, beside whatever else is on the page. */
export function chatPanel({ place, chat: { remarks }, returning }, act) {
    const mine = me(place);

    const send = (event) => {
        const { remark } = event.target.elements;

        event.preventDefault();
        if (returning || !remark.value.trim()) return;

        act.say(remark.value);
        clear(remark);
    };

    return h('aside', { class: 'chat' },
        h('header', {}, h('strong', {}, 'Chat'), h('button', { onclick: act.chat }, 'Close')),
        // Turned upside down by style.css, which keeps it scrolled to what was said last
        h('div', {}, h('ol', { 'aria-live': 'polite' }, remarks.map(({ by, text }) => h('li', { class: by === mine ? 'mine' : '' }, h('small', {}, by === mine ? 'You' : by), h('span', {}, linked(text)))))),
        h('form', { onsubmit: send },
            h('input', { name: 'remark', maxlength: LONGEST, placeholder: returning ? 'Reconnecting…' : 'Message everyone', 'aria-label': 'Message everyone', autocomplete: 'off', enterkeyhint: 'send' }),
            h('button', { class: 'main' }, 'Send'),
        ),
    );
}
