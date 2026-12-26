import { arriving } from './arriving.js';
import { settings } from './settings.js';

// A browser that cannot play a recording is only silent
export const audio = window.AudioContext && new AudioContext();

// All that is heard of a game goes through it, as loud as its player wants that
const effects = audio && new GainNode(audio);
effects?.connect(audio.destination);
const setVolume = () => effects?.gain.setValueAtTime(settings.sound ? settings.soundVolume : 0, audio.currentTime);
setVolume();
addEventListener('set', setVolume);

// Nor is any page heard before its first click
for (const touch of ['click', 'keydown']) addEventListener(touch, () => audio?.resume());

// Those yet to be asked for, in that order, each with what is told once it is here
let coming = new Map();
// How many at once, since a host far away takes a while to answer each, and the rest of the page is to come alongside
const AT_ONCE = 3;

/** What is recorded in that file, which comes after all that is seen. */
export const recorded = async (file) => (await arriving(file, { priority: 'low' })).arrayBuffer();

async function bringAll() {
    while (coming.size) {
        const [[file, come]] = coming;
        coming.delete(file);
        // One that this browser cannot play is not asked for again
        await recorded(file).then((bytes) => audio.decodeAudioData(bytes)).then(come, () => {});
    }
}

/** Once all are here, which is after the page is first drawn, so that over a slow line it does not wait behind them. */
export const recordings = new Promise((resolve) => addEventListener('drawn', resolve, { once: true })).then(() => Promise.all(Array.from({ length: AT_ONCE }, bringAll)));

/** Has the recordings of those `sounds` come before all others. */
export function hurry(sounds) {
    const files = sounds.flatMap((sound) => sound?.files ?? []).filter((file) => coming.has(file));

    // A key that comes twice keeps its first place
    if (files.length) coming = new Map([...files.map((file) => [file, coming.get(file)]), ...coming]);
}

const isSilent = (isCall) => audio.state !== 'running' || (document.hidden && !isCall);

// Each asked for once, however many play it
const decoded = {};
const recording = (file) => (decoded[file] ??= new Promise((come) => audio && coming.set(file, come)));

// How long a sound that is kept going takes to come most of the way to how loud and how quick it is kept, in seconds, so that it changes without a click
const EASED = .01;

// How many of a game's own music are kept going, which the page's gives way to, as an event tells it to
let tunes = 0;
export const playsTune = () => settings.sound && tunes > 0;

function count(more) {
    tunes += more;
    dispatchEvent(new Event('tune'));
}

/**
 * Lets a sound be kept going round and round, as loud as `volume` and `pace` times as quick as it was recorded, until it is kept at a volume of 0,
 * as the app's `keep`, from its start or from `anywhere` in it, which the app cannot. It says whether it `isTune`, as the app's `Heard.isMusic`.
 */
export function kept(name, { anywhere = false, isTune = false } = {}) {
    const files = [`${name}_1.ogg`];
    let buffer;
    recording(files[0]).then((it) => (buffer = it));
    let playing;

    function keep(volume, pace) {
        if (!volume || !buffer || isSilent()) {
            if (!playing) return;

            playing.gain.gain.setTargetAtTime(0, audio.currentTime, EASED);
            playing.source.stop(audio.currentTime + 5 * EASED);
            playing = undefined;
            if (isTune) count(-1);
            return;
        }
        if (!playing) {
            // From the middle of its recording it would click, so it comes in softly
            const gain = new GainNode(audio, { gain: anywhere ? 0 : volume });
            const source = new AudioBufferSourceNode(audio, { buffer, loop: true, playbackRate: pace });
            source.connect(gain).connect(effects);
            source.start(0, anywhere ? Math.random() * buffer.duration : 0);
            playing = { source, gain };
            if (isTune) count(1);
        }
        playing.gain.gain.setTargetAtTime(volume, audio.currentTime, EASED);
        playing.source.playbackRate.setTargetAtTime(pace, audio.currentTime, EASED);
    }

    return Object.assign(keep, { files });
}

// How long a sound that is kept going goes on for want of more, as when the line to the host is lost, as in the app's TableCues
const STILL = 200;
/** Lets a sound be `kept` as loud as `volume` and `pace` times as quick, until that is silent, or for want of more, as the app's TableCues has it. */
export function keptGoing(name, anywhere = true) {
    const going = kept(name, { anywhere });
    let stilled;

    function keep(volume, pace) {
        if (!volume && !stilled) return;

        clearTimeout(stilled);
        going(volume, pace);
        stilled = volume ? setTimeout(() => keep(0, pace), STILL) : undefined;
    }

    return Object.assign(keep, { files: going.files });
}

/**
 * Lets a sound be heard each time it is called, once it has come, so many `percent` as loud as it always is: as loud as `volume`, of which 1 is as
 * recorded. Of one with so many `takes`, since no two are quite alike, it is any of them, and one that `varies` is up to so much quicker or slower.
 * Out of sight only one that `isCall` is heard, for what its player may want to come back to.
 */
export function sound(name, takes, { volume = 1, varies = 0, isCall = false } = {}) {
    const files = takes ? Array.from({ length: takes }, (_, take) => `${name}_${take + 1}.ogg`) : [`${name}.ogg`];
    const buffers = [];
    files.forEach((file) => recording(file).then((buffer) => buffers.push(buffer)));

    // One that has not come yet is not heard late, after what it is the sound of
    function play(percent = 100) {
        const buffer = buffers[Math.floor(Math.random() * buffers.length)];
        if (!buffer || isSilent(isCall)) return;

        const source = new AudioBufferSourceNode(audio, { buffer, playbackRate: 1 + varies * (2 * Math.random() - 1) });
        source.connect(new GainNode(audio, { gain: volume * percent / 100 })).connect(effects);
        source.start();
    }

    return Object.assign(play, { files });
}
