import { settings } from './settings.js';
import { audio, playsTune, recordings } from './sound.js';

// Pieces to play in turn, and how far into the first of them it goes on from, after it has given way
const inTurn = (...pieces) => ({ pieces: pieces.sort(() => Math.random() - .5), at: 0 });

// By mood, as the app's `DeviceMusic` has them
const playlists = {
    calm: inTurn('bossa', 'lofi', 'piano'),
    intense: inTurn('rock', 'chase', 'wardrums', 'phantom', 'overtime'),
};

// How long until one that could not be had is asked for again, as after the line was lost
const TRY_AGAIN = 30_000;

// A game's own music may only pause, as between two spins, and a click that brings the page back may take it away again
const COMES_BACK = 1_000;

const volume = audio && new GainNode(audio, { gain: 0 });
volume?.connect(audio.destination);

let isWanted = false;
let playlist;
// What it plays, which is one at a time, since each takes 60 MB once decoded
let piece;
let playing;
let coming;

// Each as it came, for the host's line to bring it once a night
const files = {};

async function download(name) {
    const answer = await fetch(`music_${name}.ogg`);
    if (!answer.ok) throw Error(`${answer.status}`);
    return answer.arrayBuffer();
}

async function load(name) {
    // After all that is heard of the game, which a slow line has for itself until then
    await recordings;
    const file = await (files[name] ??= download(name)).catch((lost) => {
        delete files[name];
        throw lost;
    });

    // Of a copy, since decoding takes its bytes away
    return audio.decodeAudioData(file.slice());
}

async function start() {
    const list = playlist;
    const loading = piece ??= load(list.pieces[0]);
    const buffer = await loading.catch(() => {
        if (piece === loading) piece = undefined;
    });
    if (playing || playlist !== list || !isToPlay()) return;
    if (!buffer) {
        clearTimeout(coming);
        coming = setTimeout(start, TRY_AGAIN);
        return;
    }

    const source = new AudioBufferSourceNode(audio, { buffer });
    const since = audio.currentTime - list.at;
    source.connect(volume);
    source.onended = () => {
        list.pieces.push(list.pieces.shift());
        list.at = 0;
        piece = playing = undefined;
        start();
    };
    source.start(0, list.at);
    playing = () => {
        source.onended = null;
        source.stop();
        list.at = audio.currentTime - since;
        playing = undefined;
    };
}

// Out of sight it stops, as the app's does
const isToPlay = () => playlist && audio?.state === 'running' && !document.hidden && !playsTune();

function tend() {
    volume?.gain.setTargetAtTime(settings.musicVolume, audio.currentTime, .01);
    clearTimeout(coming);

    const chosen = isWanted ? playlists[settings.music] : undefined;
    if (chosen !== playlist) {
        playing?.();
        piece = undefined;
        playlist = chosen;
    }

    if (!isToPlay()) playing?.();
    else if (!playing) coming = setTimeout(start, COMES_BACK);
}

for (const change of ['set', 'tune']) addEventListener(change, tend);
document.addEventListener('visibilitychange', tend);
audio?.addEventListener('statechange', tend);

/** Has music to play games to, or not, one piece after another. It gives way to a game's own, but cannot tell what else the device plays, as the app does. */
export function wantMusic(isAtTable) {
    if (isWanted === isAtTable) return;
    isWanted = isAtTable;
    tend();
}
