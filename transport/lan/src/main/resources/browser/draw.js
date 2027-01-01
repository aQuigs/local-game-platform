import { arrivals, chatButton, chatPanel } from './chat.js';
import { h, logButton, overAll, overlay, row, style, update } from './dom.js';
import { watch } from './replay.js';
import { fitTable } from './fit.js';
import { flying } from './fly.js';
import { handling } from './handling.js';
import { toApp } from './launch.js';
import { lesson, longestWord } from './lessons.js';
import { goalText, nightScores } from './night.js';
import { invite, player } from './opened.js';
import { drawPiece } from './pieces.js';
import { rising } from './rise.js';
import { followSeats } from './seatrow.js';
import { laySets } from './sets.js';
import { layShelves, openShelf } from './shelves.js';
import { settingsButton, settingsSheet } from './settings.js';
import { followStrips } from './strips.js';
import { sitsOut, table } from './table.js';
import { zooming } from './zoom.js';

// The longest name a table shows
const LONGEST_NAME = 24;

// The tab of a vote that has every game voted for, whatever it is played with
const VOTED = 'VOTED';

// So many players or more are one choice, as in the app's `FilterSheet`
const MANY = 6;

/** Shows `state` on the page: how this browser stands with the table, with what it is offered there. */
export function draw(page, state, offer, { chatting, browsing, ...mine }, act) {
    const drawn = () => h('main', { id: page.id }, screen(state, offer, mine, browsing, act), state.place && !state.parted && [arrivals(state.chat, act), chatting && chatPanel(state, chatting, act)], mine.reading === 'guide' && state.place && overAll(state.place.game, [guide(state), houseRules(state.place)], act.read), mine.reading === 'settings' && state.place && settingsSheet(act), state.place && mine.isLeaving && leaveSheet(state, act));
    const fresh = drawn();

    const [rise, zoom, handle] = [rising, zooming, handling].map((motion) => motion(page, fresh));

    flying(page, () => {
        update(page, fresh);
        showExamples(page, state);
        // Words to say newly found to need pages are drawn in them before anything else is fitted, or anyone sees them otherwise
        if (fitTable()) {
            update(page, drawn());
            fitTable();
        }
        laySets();
        followSeats();
        followStrips();
        layShelves();
    }, mine);
    rise();
    zoom();
    handle();
}

function screen(state, offer, mine, browsing, act) {
    if (state.parted) return parted(state, act);
    if (state.showing) return table(state, offer, mine, act);
    if (state.place?.ballot) return vote(state, browsing, act);
    if (state.place) return lobby(state, act);
    if (state.joining) return h('section', { class: 'sheet' }, h('h1', {}, 'Joining…'), h('button', { onclick: act.leave }, 'Cancel'), logButton());
    return welcome(act);
}

function welcome(act) {
    const join = (event) => {
        const name = event.target.elements.name.value.trim();

        event.preventDefault();
        if (name) act.join(name);
    };

    return h('form', { class: 'sheet', onsubmit: join },
        h('h1', {}, 'Game Night'),
        toApp && h('a', { href: toApp }, 'Open in the Game Night app'),
        h('label', { for: 'name' }, 'What should friends call you?'),
        h('input', { id: 'name', name: 'name', maxlength: LONGEST_NAME, value: player ?? localStorage.getItem('name') ?? '', required: '', autofocus: '', autocomplete: 'off' }),
        h('button', { class: 'main' }, 'Join the table'),
    );
}

/** The picture of `game`, as the app's `GamePicture`. */
const pictureOf = (game) => h('svg', {}, h('use', { href: `#${game.replace(/[^a-z\d]/gi, '')}` }));

function lobby(state, act) {
    const { place, returning, chat } = state;
    const { game, host, players, seat, watchers = [], watching, free = 0, teams, picks = [] } = place;
    const roster = (names, own, looks = '') => h('ol', { class: `players ${looks}` }, names.map((name, at) => h('li', {}, h('span', {}, name), at === own && h('small', {}, 'You'), !looks && teams && h('em', {}, teams.names[picks[at]] ?? 'Random'))));
    const seats = players.length + free;
    const canPlay = watching == null || free > 0;
    const watches = game && (sitsOut(place) ? `You're sitting out ${game}, so you will watch.` : `${game} takes ${seats} player${seats === 1 ? '' : 's'}, so you will watch.`);

    return h('section', { class: 'sheet' },
        // Friends may sit down before the host has picked a game
        h('h1', {}, game ? [pictureOf(game), game] : `${host}'s table`),
        h('h2', {}, game ? `${host}'s table` : 'Players'),
        roster(players, seat),
        crowded(place),
        watchers.length > 0 && [h('h3', {}, 'Sitting out'), roster(watchers, watching, 'watchers')],
        canPlay && (teams ? teamPicker(place, act) : sitsOut(place) && h('button', { onclick: () => act.pick(game, {}) }, 'Play')),
        h('p', { class: 'status' }, watching != null && [watches, h('br')], returning ? 'Reconnecting…' : `Waiting for ${host} to ${game ? 'start' : 'pick a game'}`),
        h('div', { class: 'doors' }, chatButton(chat, act), settingsButton(act)),
        h('button', { onclick: act.leave }, 'Leave'),
        standings(place),
        houseRules(place),
        guide(state),
    );
}

/** What too many are on one team for, or on all of them, as the app's `Teams.overfull` and `leftOver` have it. */
function crowded({ teams, players, picks = [] }) {
    const team = teams?.names.find((_, at) => picks.filter((pick) => pick === at).length > teams.most);
    const left = teams ? players.length - teams.names.length * teams.most : 0;

    return [
        team && `${team} can have only ${teams.most} players.`,
        left > 0 && `The teams come out even once ${left} player${left === 1 ? ' sits' : 's sit'} out.`,
    ].filter(Boolean).map((why) => h('p', { class: 'wrong' }, why));
}

/** A line of buttons after what they are for, each with its words, whether it is the one chosen, and what a touch does. */
const choices = (label, buttons) => h('div', { class: 'filter', role: 'group', 'aria-label': label }, h('span', {}, label), buttons.map(([words, isChosen, onclick]) => h('button', { 'aria-pressed': `${isChosen}`, onclick }, words)));

/** The team this browser's player is to be on, each touched to pick it, and sitting out as one more. */
function teamPicker({ game, teams, picks = [], seat, watching }, act) {
    const isOut = watching != null;
    const choice = (words, team = null) => [words, !isOut && (picks[seat] ?? null) === team, () => act.pick(game, { team })];

    return choices('Your team', [choice('Random'), ...teams.names.map((name, team) => choice(name, team)), ['Sit out', isOut, () => act.pick(game, { sitsOut: true })]]);
}

// What each category of games is called, by the medium it goes by, as the app's `GameCategory` has them
const CATEGORIES = { CARD: 'Cards', DIE: 'Dice', DOMINO: 'Tiles', CHECKER: 'Board', MARBLE: 'Marbles', BLOCK: 'Coordination', PAPER: 'Words', PHRASE: 'Social', PANEL: 'Shows', COIN: 'Gambling' };

// What each trait of a game can be, as the app's `Traits` have them
const TRAITS = { difficulty: { EASY: 'Easy', MODERATE: 'Moderate', HARD: 'Hard' }, length: { SHORT: 'Short', MEDIUM: 'Medium', LONG: 'Long' } };

/** What a game on the ballot is like, as the app says it under its overview. */
export const traitsOf = ({ length, difficulty }) => `Length: ${TRAITS.length[length]} · Difficulty: ${TRAITS.difficulty[difficulty]}`;

/** Asks before its player leaves the table, as the app's `LeaveDialog`. */
function leaveSheet({ place, showing }, act) {
    const title = `Leave ${place.host}'s table?`;
    const isPlaying = showing && !showing.places;

    return overlay(h('section', { class: 'sheet', role: 'alertdialog', 'aria-label': title },
        h('h1', {}, title),
        isPlaying && place.seat !== undefined && h('p', {}, 'Your seat is kept until this game ends. To come back, join again.'),
        h('button', { class: 'main', onclick: act.stay }, isPlaying ? 'Keep playing' : 'Stay'),
        h('button', { class: 'out', onclick: act.leaveNow }, 'Leave'),
    ), act.stay, 'asking');
}

/** `picked` with `each` in it, or without it if it was. */
const toggled = (picked, each) => (picked.includes(each) ? picked.filter((other) => other !== each) : [...picked, each]);

/** A field to search so `many` games by name in, with a button at its end that opens what a vote can be narrowed by, and under it while closed, what `browsing` narrows it by, each to be taken off by a click, as the app's `GameSearch` and `FiltersOn`. */
function filters(many, playing, browsing, act) {
    const { isFiltering } = browsing;
    const traits = Object.entries(TRAITS).map(([trait, words]) => ({ trait, words, picked: Object.keys(words).filter((each) => browsing[trait].includes(each)) }));
    const on = [
        playing !== null && [playing === 1 ? '1 player' : `${playing}${playing === MANY ? '+' : ''} players`, { playing: null }],
        ...traits.map(({ trait, words, picked }) => picked.length > 0 && [picked.map((each) => words[each]).join(', '), { [trait]: [] }]),
    ].filter(Boolean);
    const hint = `Search ${many} game${many === 1 ? '' : 's'}`;
    const bar = h('div', { class: 'search' },
        h('input', { type: 'search', placeholder: hint, 'aria-label': hint, autocomplete: 'off', enterkeyhint: 'search', oninput: ({ target }) => act.list({ words: target.value }), onkeydown: ({ key, target }) => { if (key === 'Enter') target.blur(); } }),
        h('button', { 'aria-label': 'Filters', 'aria-expanded': `${isFiltering}`, 'aria-pressed': `${on.length > 0}`, onclick: () => act.list({ isFiltering: !isFiltering }) }),
    );

    if (!isFiltering) return [bar, on.length > 0 && h('div', { class: 'filter' }, on.map(([words, off]) => h('button', { 'aria-label': `Take off ${words}`, 'aria-pressed': 'true', onclick: () => act.list(off) }, `${words} ✕`)))];

    return [
        bar,
        choices('Players', [1, 2, 3, 4, 5, MANY].map((many) => {
            const isChosen = playing !== null && many === Math.min(playing, MANY);

            return [many === MANY ? `${many}+` : many, isChosen, () => act.list({ playing: isChosen ? null : many })];
        })),
        ...traits.map(({ trait, words, picked }) => choices(`${trait[0].toUpperCase()}${trait.slice(1)}`, Object.entries(words).map(([each, word]) => [word, picked.includes(each), () => act.list({ [trait]: toggled(picked, each) })]))),
    ];
}

/** A vote on the next game, with a tab for what has votes and one for each category of the games that what `browsing` says narrows it to, which says the medium of the open one too, or those that are searched for alone. */
function vote({ place, returning, chat }, browsing, act) {
    const { ballot, host, players, seat } = place;
    const playing = browsing.playing === undefined ? players.length : browsing.playing;
    const isLike = (game) => Object.keys(TRAITS).every((trait) => browsing[trait].length === 0 || browsing[trait].includes(game[trait]));
    const shown = ballot.filter((game) => (playing === null || ((game.fewest ?? 1) <= playing && playing <= (game.most ?? Infinity))) && isLike(game));
    const voted = new Set(ballot.flatMap(({ votes = [] }) => votes)).size;
    const gamesOf = (kind) => (kind === VOTED ? ballot.filter(({ votes = [] }) => votes.length > 0) : shown.filter(({ medium = 'CARD' }) => medium === kind));
    const categories = Object.keys(CATEGORIES).filter((kind) => gamesOf(kind).length > 0);
    const open = [VOTED, ...categories].includes(browsing.medium) ? browsing.medium : categories[0];
    const words = browsing.words.trim().toLowerCase();
    const found = shown.filter(({ game }) => game.toLowerCase().includes(words));
    const tiles = (games, looks = '') => games.length > 0 && h('div', { class: `ballot ${looks}` }, games.map(({ game, votes = [] }) => {
        const isFor = votes.includes(seat);

        return h('button', { role: 'checkbox', 'aria-checked': isFor ? 'true' : 'false', 'data-game': game, onclick: () => act.vote(game, !isFor) },
            pictureOf(game),
            h('span', {}, game),
            h('small', {}, votes.map((voter) => players[voter]).join(', ')),
            h('strong', {}, votes.length > 0 && `${votes.length}`),
        );
    }));
    const shelf = (kind) => {
        const niche = kind === VOTED ? [] : gamesOf(kind).filter(({ isNiche }) => isNiche);

        return h('div', { class: 'shelf', inert: kind !== open && '' },
            kind === VOTED && voted === 0 && h('p', {}, 'No votes yet.'),
            tiles(gamesOf(kind).filter((game) => !niche.includes(game)), kind === VOTED ? 'voted' : ''),
            niche.length > 0 && [h('h3', {}, 'Extra games for nerds'), tiles(niche)],
        );
    };
    const tabbed = () => [
        h('div', { class: 'tabs', role: 'tablist' }, [VOTED, ...categories].map((kind) => h('button', { role: 'tab', 'aria-selected': `${kind === open}`, onclick: () => openShelf(() => act.list({ medium: kind })) }, CATEGORIES[kind] ?? 'Voted'))),
        h('div', { class: 'gameshelves' }, [VOTED, ...categories].map(shelf)),
    ];

    return h('section', { class: 'sheet' },
        h('h1', {}, 'Vote on next game'),
        h('p', { class: 'status' }, "Check every game you'd play."),
        filters(shown.length, playing, browsing, act),
        found.length === 0 ? h('p', {}, 'No games match.') : words ? tiles(found) : tabbed(),
        h('footer', {},
            h('p', { class: 'status' }, returning ? 'Reconnecting…' : `${voted} of ${players.length} have voted. Waiting for ${host} to end the vote`),
            h('div', { class: 'doors' }, chatButton(chat, act), settingsButton(act), h('button', { onclick: act.leave }, 'Leave')),
        ),
    );
}

function standings({ goal, standings: tonight = [] }) {
    if (goal) return [h('h3', {}, 'Tonight'), goalText(goal), nightScores({ goal, standings: tonight })];

    return tonight.length > 0 && h('table', { class: 'standings' },
        row('th', 'Tonight', 'Played', 'Won', 'Lost'),
        tonight.map(({ player, tally: { played, won = 0, lost = 0 } }) => row('td', player, played, won, lost)),
    );
}

/** What a game is all for, which the first paragraph of its `guide` says, as the app's `Guide.goal`. */
export const goalIn = ({ howToPlay = [] } = {}) => howToPlay[0];

/** How to play the game at the table, which opens with the host's `example` of it, if it has one, as soon as it comes, and a way to watch it played where it has steps. */
function guide({ place: { guide: { howToPlay = [], rules = [], worths = [] } = {}, look }, example }) {
    // In words alone until the pictures come
    const lessons = example()?.lessons ?? howToPlay.map((says) => ({ says }));
    const told = (each) => lesson(each, example()?.players);
    const drawn = ({ kind, pieces }) => h('span', { class: 'pieces' }, pieces.map((_, position) => drawPiece({ id: { name: 'worth' }, kind, pieces }, position)));

    return h('div', { class: 'guide' },
        howToPlay.length > 0 && [h('h3', {}, 'How to play'), example() && stillTable(), example()?.steps?.length > 0 && h('button', { class: 'watch', onclick: (event) => {
            // Not to close the guide it is in, which is still there once the replay closes
            event.stopPropagation();
            watch(example(), look, rules);
        } }, 'Watch an example')],
        lessons.slice(0, 1).flatMap(told),
        worths.length > 0 && h('div', { class: 'worths', style: style({ most: Math.max(...worths.map(({ pieces }) => pieces.length)), letters: longestWord(worths.map(({ name }) => name)) + longestWord(worths.map(({ worth }) => worth)) }) }, worths.flatMap((worth) => [drawn(worth), h('span', {}, worth.name), h('span', {}, worth.worth)])),
        lessons.slice(1).flatMap(told),
    );
}

/** The house rules the game at the table is played by, where it has any. */
function houseRules({ guide: { rules = [] } = {} }) {
    const choice = (rule) => rule.choice ?? (rule.on ? 'On' : 'Off');

    return rules.length > 0 && h('div', { class: 'guide' },
        h('h3', {}, 'House rules at this table'),
        rules.map((rule) => h('p', { class: 'rule' }, h('span', {}, rule.label), h('span', {}, choice(rule)))),
    );
}

/** A phone's window held upright, which still.html draws a table in where nothing answers a click. */
const stillFrame = (attributes = {}) => h('iframe', { srcdoc: files['still.html'], sandbox: 'allow-scripts allow-same-origin', tabindex: '-1', 'aria-hidden': 'true', ...attributes });

/** Has `frame` show that, at once or, if it is not there yet, as soon as it is. */
function showIn(frame, shown) {
    frame.shown = shown;
    frame.contentWindow.show?.();
}

/** An example of a table, described as `label`. */
export const stillTable = (label = 'The table in the middle of a game') => h('div', { class: 'example', role: 'img', 'aria-label': label }, stillFrame());

/** Only the toy of the table `dealt`. */
export const stillToy = (dealt) => h('div', { class: 'toy' }, stillFrame({ loading: 'lazy', 'data-toy': JSON.stringify(dealt) }));

/** Scales the window of a still table to fit what it is in, and tells it the table `dealt` to show with the host's `look`, unless it shows that already, and whether that is of a game being played there. */
export function showExample(frame, dealt, look, isPlayed = false) {
    frame.parentElement.style.setProperty('--scale', frame.parentElement.clientWidth / frame.offsetWidth);
    if (frame.shown?.dealt === dealt) return;
    showIn(frame, { dealt, look, isPlayed });
}

/** Has the window of a still toy show it, and once that has said where in it that is, only that, as wide as what it is in. */
function showToy(frame, look) {
    const holder = frame.parentElement;
    const set = (values) => Object.entries(values).forEach(([name, value]) => holder.style.setProperty(`--${name}`, value));

    frame.onseen = ({ left, top, width, height }) => {
        frame.seen = { left, top, width, height };
        // As wide as its shape allows, which its scale is worked out from
        set({ left: `${-left}px`, top: `${-top}px`, shape: width / height });
        set({ scale: holder.clientWidth / width });
    };
    if (frame.seen) frame.onseen(frame.seen);
    if (frame.shown?.toy === frame.dataset.toy) return;
    showIn(frame, { dealt: JSON.parse(frame.dataset.toy), look, toy: frame.dataset.toy });
}

/** Shows the host's `example` as How to play opens with it, with its `look`, in each still table on the page, and each toy among its lessons. */
function showExamples(page, { place, example }) {
    for (const frame of page.querySelectorAll('.example iframe')) showExample(frame, example().tables[example().still ?? 0], place.look);
    for (const frame of page.querySelectorAll('.toy iframe')) showToy(frame, place.look);
}

function parted({ place, parted: why }, act) {
    const host = place?.host ?? 'The host';
    const network = invite ? 'Check that you are online. If the table has closed, ask for a new invite.' : "Check that this computer is still on the same Wi-Fi as the host's phone, or on its hotspot.";
    const [said, advice, again] = {
        FULL: ['The table is full.', '', 'Try again'],
        UNDER_WAY: ['A game is under way.', 'You can join once the host is back in the lobby. If you were in this game, ask the host for your own link back to it.', 'Try again'],
        OTHER_VERSION: ["The host's phone has another version of Game Night.", 'Load this page again to get it.', 'Load again'],
        ENDED: [`${host} closed the table.`, '', 'Try again'],
        LOST: ['Lost the connection to the table.', network, 'Rejoin'],
        UNREACHABLE: ['Could not reach the table.', network, 'Try again'],
        OLD_INVITE: ['This invite is an old one.', 'It was to a table that has closed. Ask the host for a new invite.', 'Try again'],
        ELSEWHERE: ['You are at this table in another window.', '', 'Play here'],
    }[why];

    return h('section', { class: 'sheet' },
        h('h1', {}, said),
        advice && h('p', {}, advice),
        h('button', { class: 'main', onclick: why === 'OTHER_VERSION' ? () => location.reload() : act.rejoin }, again),
        h('button', { onclick: act.leave }, 'Leave'),
        logButton(),
    );
}
