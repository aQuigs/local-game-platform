import { h, listed, overlay, style } from './dom.js';
import { SLOP, follow, swallowClick } from './drag.js';
import { WEB_ADDRESS } from './links.js';

// The longest remark a table shows
const LONGEST = 200;

// As the app's `ECHO_MILLIS`
const ECHO = 500;

// How far what pops up is swiped to be put away, in pixels, as Material has it in the app, and how long it then takes to go, or to go back, in milliseconds
const AWAY = 56;
const GOING = 150;

/** What was said, with its web addresses as links that open beside the game. Splitting by a group leaves them at the odd places. */
const linked = (text) => text.split(WEB_ADDRESS).map((part, index) => index % 2
    ? h('a', { href: /^www/i.test(part) ? `https://${part}` : part, target: '_blank', rel: 'noreferrer' }, part)
    : part);

/** The name this browser is at the table by, as the app's `Place.me`. */
export const me = ({ players, seat, watchers, watching }) => (seat === undefined ? watchers[watching] : players[seat]);

const door = (words, unread, onclick, more) => h('button', { class: 'door', onclick, 'data-unread': unread || undefined, 'aria-label': unread ? `${words}, ${unread} unread` : words, ...more }, words);

/** Into the chat, which names those who watch the game. How many do is on its corner, as what is unread is, where it takes no room from a header that has none to spare. */
export function chatButton({ unread, watchers }, act) {
    const watched = watchers.length && `${watchers.length} watching`;

    return door('Chat', unread, act.chat, watched && { 'data-watchers': watchers.length, 'aria-label': ['Chat', unread && `${unread} unread`, watched].filter(Boolean).join(', ') });
}

/** Into a `talk` with those this seat confides in. What pops up may be missed, as while a newcomer is told of the game. */
export const talkButton = (talk, act) => door(`Talk to ${listed(talk.only)}`, talk.unread, () => act.talk(talk));

/** What someone else has just said, who has come to watch, or anything else that pops up while the chat is closed, which a click opens the chat at unless it `open`s something else, and its close button puts away. Always on the page, for what comes into it to be read out. */
export function arrivals({ arrival }, act) {
    return h('div', { class: 'arrivals', role: 'status' }, arrival && h('div', {},
        h('button', { onclick: arrival.open ?? act.chat, style: arrival.lines && style({ lines: arrival.lines }) },
            arrival.by && h('small', {}, arrival.by), h('span', {}, arrival.text), arrival.action && h('b', {}, arrival.action)),
        h('button', { class: 'close', 'aria-label': 'Dismiss', onclick: act.putAway })));
}

const ASIDE = { far: (from, to) => to.clientX - from.clientX, at: (by) => `${by}px` };
const DOWNWARD = { far: (from, to) => Math.max(to.clientY - from.clientY, 0), at: (by) => `0px ${by}px` };

/** Has `node` follow the pointer that went `down` on it one `way`, and `letsGo` be told how far that was as it is let go of, and whether that is far enough to go. */
function swiping(node, down, way, letsGo) {
    let by = 0;
    let isSwiped = false;
    const lay = () => (node.style.translate = isSwiped ? way.at(by) : '');

    const signal = follow(down, (move) => {
        by = way.far(down, move);
        isSwiped ||= Math.abs(by) > SLOP;
        lay();
    }, ({ type }) => {
        if (!isSwiped) return;

        swallowClick();
        node.style.translate = '';
        letsGo(by, type === 'pointerup' && Math.abs(by) > AWAY);
    });
    // The page may have been drawn anew
    addEventListener('drawn', lay, { signal });
}

/** Has `node`, let go of `by` so far one `way`, go on `to` where its close button is clicked, or back. */
const goOn = (node, way, by, to) => (node.animate({ translate: [way.at(by), way.at(to)] }, GOING).onfinish = () => to && node.querySelector('.close').click());

/** Lets what pops up be swiped away, the chat down by its top, and from one tab to the next, as in the app. A mouse selects what is said there instead. */
addEventListener('pointerdown', (down) => {
    const popUp = down.target.closest?.('.arrivals > div');
    if (popUp && !down.button) swiping(popUp, down, ASIDE, (by, isAway) => goOn(popUp, ASIDE, by, isAway ? Math.sign(by) * innerWidth : 0));

    const chat = down.target.closest?.('.chat header')?.parentElement;
    if (chat && down.pointerType !== 'mouse') swiping(chat, down, DOWNWARD, (by, isAway) => goOn(chat, DOWNWARD, by, isAway ? innerHeight : 0));

    const said = down.target.closest?.('.chat:has(.tabs) section > div')?.firstElementChild;
    if (said && down.pointerType !== 'mouse') {
        swiping(said, down, ASIDE, (by, isAway) => {
            const tabs = [...document.querySelectorAll('.chat [role=tab]')];
            const next = isAway && tabs[tabs.findIndex((tab) => tab.matches('[aria-selected=true]')) - Math.sign(by)];

            if (next) next.click();
            else goOn(said, ASIDE, by, 0);
        });
    }
});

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

/** What everyone says to each other, and those this seat confides in among themselves, over whatever else is on the page, with the talk that is `open` in view. */
export function chatPanel({ place, chat: { everyone, confiding, watchers }, returning }, open, act) {
    const mine = me(place);

    const tab = (talk) => door(talk.only.length ? `${listed(talk.only)} only` : 'Everyone', talk.unread, () => act.talk(talk), { role: 'tab', 'aria-selected': `${talk === open}` });

    function talking(talk) {
        const { only, remarks = [], say } = talk;
        const hint = only.length ? `Message ${listed(only)} only` : 'Message everyone';

        const send = (event) => {
            const { remark } = event.target.elements;

            event.preventDefault();
            if (returning || !remark.value.trim()) return;

            say(remark.value);
            clear(remark);
        };

        return h('section', { hidden: talk !== open && '' },
            // Turned upside down by style.css, which keeps it scrolled to what was said last
            h('div', {}, h('ol', { 'aria-live': 'polite' }, remarks.map(({ by, text }) => h('li', { class: by === mine ? 'mine' : '' }, h('small', {}, by === mine ? 'You' : by), h('span', {}, linked(text)))))),
            h('form', { onsubmit: send },
                h('input', { name: 'remark', maxlength: LONGEST, placeholder: returning ? 'Reconnecting…' : hint, 'aria-label': hint, autocomplete: 'off', enterkeyhint: 'send' }),
                h('button', { class: 'main' }, 'Send'),
            ),
        );
    }

    return overlay(h('aside', { class: 'chat' },
        h('header', {}, h('strong', {}, 'Chat'), h('button', { class: 'close', 'aria-label': 'Close', onclick: act.chat }), confiding && h('div', { class: 'tabs', role: 'tablist' }, tab(confiding), tab(everyone))),
        watchers.length > 0 && h('small', {}, `Watching: ${listed(watchers)}`),
        // Each keeps its place and so its field, or what is typed for a few would be left in the one for everyone as `update` makes that of it
        talking(everyone),
        confiding && talking(confiding),
    ), act.chat, 'chatting');
}
