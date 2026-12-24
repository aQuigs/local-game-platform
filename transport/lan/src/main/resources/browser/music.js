import { settings } from './settings.js';
import { audio, playsTune, recordings } from './sound.js';

// As the app's `DeviceMusic` has them
const pieces = ['bossa', 'lofi', 'piano'].sort(() => Math.random() - .5);

// How long until one that could not be had is asked for again, as after the line was lost
const TRY_AGAIN = 30_000;

// A game's own music may only pause, as between two spins, and a click that brings the page back may take it away again
const COMES_BACK = 1_000;

const volume = audio && new GainNode(audio, { gain: 0 });
volume?.connect(audio.destination);

let isWanted = false;
// Where it goes on from, after it has given way, and what it plays, which is one at a time, since each takes 60 MB once decoded
let at = 0;
let piece;
let playing;
let coming;

// Each as it came, for the host's line to bring it once a night
const files = {};

async function load(name) {
    // After all that is heard of the game, which a slow line has for itself until then
    await recordings;
    if (!files[name]) {
        const answer = await fetch(`music_${name}.ogg`);
        if (!answer.ok) throw Error(`${answer.status}`);
        files[name] = await answer.arrayBuffer();
    }

    // Of a copy, since decoding takes its bytes away
    return audio.decodeAudioData(files[name].slice());
}

async function start() {
    const buffer = await (piece ??= load(pieces[0])).catch(() => (piece = undefined));
    if (playing || !isToPlay()) return;
    if (!buffer) {
        clearTimeout(coming);
        coming = setTimeout(start, TRY_AGAIN);
        return;
    }

    const source = new AudioBufferSourceNode(audio, { buffer });
    const since = audio.currentTime - at;
    source.connect(volume);
    source.onended = () => {
        pieces.push(pieces.shift());
        [at, piece, playing] = [0];
        start();
    };
    source.start(0, at);
    playing = () => {
        source.onended = null;
        source.stop();
        at = audio.currentTime - since;
        playing = undefined;
    };
}

// Out of sight it stops, as the app's does
const isToPlay = () => isWanted && settings.music && audio?.state === 'running' && !document.hidden && !playsTune();

function tend() {
    volume?.gain.setTargetAtTime(settings.musicVolume, audio.currentTime, .01);
    clearTimeout(coming);
    if (!isWanted || !settings.music) piece = undefined;
    if (!isToPlay()) playing?.();
    else if (!playing) coming = setTimeout(start, COMES_BACK);
}

for (const change of ['set', 'tune']) addEventListener(change, tend);
document.addEventListener('visibilitychange', tend);
audio?.addEventListener('statechange', tend);

/** Has quiet music to play games to, or not, one piece after another. It gives way to a game's own, but cannot tell what else the device plays, as the app does. */
export function wantMusic(isAtTable) {
    if (isWanted === isAtTable) return;
    isWanted = isAtTable;
    tend();
}
