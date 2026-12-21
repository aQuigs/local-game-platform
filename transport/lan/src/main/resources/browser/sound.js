// A browser that cannot play a recording is only silent
const audio = window.AudioContext && new AudioContext();

// Nor is any page heard before its first click
for (const touch of ['click', 'keydown']) addEventListener(touch, () => audio?.resume());

// All of them, by name, in one answer that comes once the page is first drawn, so that over a slow line the page does not wait behind them
const recordings = new Promise((resolve) => addEventListener('drawn', resolve, { once: true })).then(async () => {
    const all = await (await fetch('recordings')).arrayBuffer();
    // A line of how long each is, as Page.kt has it, then each in turn
    const line = new Uint8Array(all).indexOf(10);
    let at = line + 1;

    return Object.fromEntries(Object.entries(JSON.parse(new TextDecoder().decode(all.slice(0, line)))).map(([file, length]) => [file, all.slice(at, (at += length))]));
});

const isSilent = () => audio.state !== 'running' || document.hidden;

// Each decoded once, however many play it, since that takes its bytes away
const decoded = {};
const recording = (file) => (decoded[file] ??= recordings.then((all) => audio.decodeAudioData(all[file])));

// How long a sound that is kept going takes to come most of the way to how loud and how quick it is kept, in seconds, so that it changes without a click
const EASED = .01;

/**
 * Lets a sound be kept going round and round, as loud as `volume` and `pace` times as quick as it was recorded, until it is kept at a volume of 0,
 * as the app's `keep`, from its start or from `anywhere` in it, which the app cannot.
 */
export function kept(name, anywhere = false) {
    let buffer;
    recording(`${name}_1.ogg`).then((it) => (buffer = it), () => {});
    let playing;

    return (volume, pace) => {
        if (!volume || !buffer || isSilent()) {
            playing?.gain.gain.setTargetAtTime(0, audio.currentTime, EASED);
            playing?.source.stop(audio.currentTime + 5 * EASED);
            playing = undefined;
            return;
        }
        if (!playing) {
            // From the middle of its recording it would click, so it comes in softly
            const gain = new GainNode(audio, { gain: anywhere ? 0 : volume });
            const source = new AudioBufferSourceNode(audio, { buffer, loop: true, playbackRate: pace });
            source.connect(gain).connect(audio.destination);
            source.start(0, anywhere ? Math.random() * buffer.duration : 0);
            playing = { source, gain };
        }
        playing.gain.gain.setTargetAtTime(volume, audio.currentTime, EASED);
        playing.source.playbackRate.setTargetAtTime(pace, audio.currentTime, EASED);
    };
}

// How long a sound that is kept going goes on for want of more, as when the line to the host is lost, as in the app's TableCues
const STILL = 200;
/** Lets a sound be `kept` as loud as `volume` and `pace` times as quick, until that is silent, or for want of more, as the app's TableCues has it. */
export function keptGoing(name, anywhere = true) {
    const going = kept(name, anywhere);
    let stilled;

    return function keep(volume, pace) {
        if (!volume && !stilled) return;

        clearTimeout(stilled);
        going(volume, pace);
        stilled = volume ? setTimeout(() => keep(0, pace), STILL) : undefined;
    };
}

/**
 * Lets a sound be heard each time it is called, once it has come, so many `percent` as loud as it always is: as loud as `volume`, of which 1 is as
 * recorded. Of one with so many `takes`, since no two are quite alike, it is any of them, and one that `varies` is up to so much quicker or slower.
 */
export function sound(name, takes, { volume = 1, varies = 0 } = {}) {
    const files = takes ? Array.from({ length: takes }, (_, take) => `${name}_${take + 1}.ogg`) : [`${name}.ogg`];
    const buffers = [];
    files.forEach((file, at) => recording(file).then((buffer) => (buffers[at] = buffer), () => {}));

    // One that has not come yet is not heard late, after what it is the sound of
    return (percent = 100) => {
        const buffer = buffers[Math.floor(Math.random() * files.length)];
        if (!buffer || isSilent()) return;

        const source = new AudioBufferSourceNode(audio, { buffer, playbackRate: 1 + varies * (2 * Math.random() - 1) });
        source.connect(new GainNode(audio, { gain: volume * percent / 100 })).connect(audio.destination);
        source.start();
    };
}
