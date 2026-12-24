import { h, overAll } from './dom.js';

const KEY = 'settings';

/** What this browser's player wants to hear, as the app's `CueSettings` has it, and starts with. One kept waiting on is reminded each time another `reminder` seconds go by, unless that is 0. */
export const settings = { sound: true, soundVolume: 1, turnSound: true, reminder: 45, music: true, musicVolume: .5, ...JSON.parse(localStorage.getItem(KEY)) };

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
    const volume = (words, name, isGrayed) => h('input', { type: 'range', min: 10, max: 100, step: 10, value: settings[name] * 100, 'aria-label': words, disabled: isGrayed && '', onchange: ({ target }) => act.set({ [name]: target.value / 100 }) });

    return overAll('Settings', [
        toggle('Sound effects', 'sound'),
        volume('Effects volume', 'soundVolume', !settings.sound),
        toggle('My turn sound', 'turnSound', !settings.sound),
        h('label', {}, h('span', {}, 'Remind me it’s my turn after'), h('select', { disabled: !(settings.sound && settings.turnSound) && '', onchange: ({ target }) => act.set({ reminder: Number(target.value) }) },
            [0, 20, 45].map((seconds) => h('option', { value: seconds, selected: seconds === settings.reminder && '' }, seconds ? `${seconds} sec` : 'Off')))),
        toggle('Music', 'music'),
        volume('Music volume', 'musicVolume', !settings.music),
    ], ({ target }) => {
        // Not an expression, whose false would undo a switch's own click
        if (target.matches('.over, .main')) act.read();
    }, 'settings');
}
