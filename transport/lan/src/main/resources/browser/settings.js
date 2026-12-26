import { h, logButton, overAll } from './dom.js';

const KEY = 'settings';
const kept = JSON.parse(localStorage.getItem(KEY));
// As browsers kept it when music was only on or off
if (kept?.music === true) kept.music = 'calm';

/** What this browser's player wants to hear, and to see their turn by, as the app's `CueSettings` has it, and starts with. One kept waiting on is reminded each time another `reminder` seconds go by, unless that is 0. */
export const settings = { sound: true, soundVolume: 1, turnSound: true, reminder: 45, music: 'calm', musicVolume: .5, turnSign: 'BAR', ...kept };

/** Has them be that from now on, in this browser, and says so with an event. */
export function set(change) {
    localStorage.setItem(KEY, JSON.stringify(Object.assign(settings, change)));
    dispatchEvent(new Event('set'));
}

/** The way to the settings, small enough for a phone's width beside the others. */
export const settingsButton = (act) => h('button', { class: 'gear', 'aria-label': 'Settings', title: 'Settings', onclick: () => act.read('settings') });

/** All of them over the page, as the app's SoundScreen has them, each kept as it is changed. */
export function settingsSheet(act) {
    const toggle = (words, name, isGrayed) => h('label', {}, h('span', {}, words), h('input', { type: 'checkbox', role: 'switch', checked: settings[name] && '', disabled: isGrayed && '', onchange: ({ target }) => act.set({ [name]: target.checked }) }));
    // Of the `choices`, each with its words
    const choice = (words, name, choices, isGrayed) => h('label', {}, h('span', {}, words), h('select', { disabled: isGrayed && '', onchange: ({ target }) => act.set({ [name]: choices[target.selectedIndex][0] }) },
        choices.map(([value, title]) => h('option', { selected: value === settings[name] && '' }, title))));
    const volume = (words, name, isGrayed) => h('input', { type: 'range', min: 10, max: 100, step: 10, value: settings[name] * 100, 'aria-label': words, disabled: isGrayed && '', onchange: ({ target }) => act.set({ [name]: target.value / 100 }) });

    return overAll('Settings', [
        toggle('Sound effects', 'sound'),
        volume('Effects volume', 'soundVolume', !settings.sound),
        toggle('My turn sound', 'turnSound', !settings.sound),
        choice('Remind me it’s my turn after', 'reminder', [[0, 'Off'], [20, '20 sec'], [45, '45 sec']], !(settings.sound && settings.turnSound)),
        choice('Music', 'music', [['calm', 'Calm'], ['intense', 'Intense'], [false, 'Off']]),
        volume('Music volume', 'musicVolume', !settings.music),
        choice('Show it’s my turn with', 'turnSign', [['BAR', 'Gold bar'], ['RIM', 'Glowing rim'], ['TAG', 'Name tag']]),
        logButton(),
    ], ({ target }) => {
        // Not an expression, whose false would undo a switch's own click
        if (target.matches('.over, .main')) act.read();
    }, 'settings');
}
