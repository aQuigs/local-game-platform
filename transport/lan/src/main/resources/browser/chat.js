import { h } from './dom.js';
import { WEB_ADDRESS } from './links.js';

// The longest remark a table shows
const LONGEST = 200;

/** What was said, with its web addresses as links that open beside the game. Splitting by a group leaves them at the odd places. */
const linked = (text) => text.split(WEB_ADDRESS).map((part, index) => index % 2
    ? h('a', { href: /^www/i.test(part) ? `https://${part}` : part, target: '_blank', rel: 'noreferrer' }, part)
    : part);

export function chatButton({ unread }, act) {
    return h('button', { class: 'door', onclick: act.chat, 'data-unread': unread || undefined, 'aria-label': unread ? `Chat, ${unread} unread` : 'Chat' }, 'Chat');
}

/** What someone else has just said, popping up while the chat is closed. Always on the page, for what comes into it to be read out. */
export function arrivals({ arrival }, act) {
    return h('div', { class: 'arrivals', role: 'status' }, arrival && h('button', { onclick: act.chat }, h('small', {}, arrival.by), h('span', {}, arrival.text)));
}

/** What everyone says to each other, beside whatever else is on the page. */
export function chatPanel({ place, chat: { remarks }, returning }, act) {
    const me = place.players[place.seat];

    const send = (event) => {
        const { remark } = event.target.elements;

        event.preventDefault();
        if (returning || !remark.value.trim()) return;

        act.say(remark.value);
        remark.value = '';
    };

    return h('aside', { class: 'chat' },
        h('header', {}, h('strong', {}, 'Chat'), h('button', { onclick: act.chat }, 'Close')),
        // Turned upside down by style.css, which keeps it scrolled to what was said last
        h('div', {}, h('ol', { 'aria-live': 'polite' }, remarks.map(({ by, text }) => h('li', { class: by === me ? 'mine' : '' }, h('small', {}, by === me ? 'You' : by), h('span', {}, linked(text)))))),
        h('form', { onsubmit: send },
            h('input', { name: 'remark', maxlength: LONGEST, placeholder: returning ? 'Reconnecting…' : 'Message everyone', 'aria-label': 'Message everyone', autocomplete: 'off', enterkeyhint: 'send' }),
            h('button', { class: 'main' }, 'Send'),
        ),
    );
}
