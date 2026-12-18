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

async function recording(file) {
    return audio.decodeAudioData((await recordings)[file]);
}

/** Lets a sound be heard each time it is called, once it has come. Of one with so many `takes`, since no two are quite alike, it is any of them. */
export function sound(name, takes) {
    const files = takes ? Array.from({ length: takes }, (_, take) => `${name}_${take + 1}.ogg`) : [`${name}.ogg`];
    const buffers = [];
    files.forEach((file, at) => recording(file).then((buffer) => (buffers[at] = buffer), () => {}));

    // One that has not come yet is not heard late, after what it is the sound of
    return () => {
        const buffer = buffers[Math.floor(Math.random() * files.length)];
        if (!buffer || audio.state !== 'running' || document.hidden) return;

        const source = new AudioBufferSourceNode(audio, { buffer });
        source.connect(audio.destination);
        source.start();
    };
}
