// A browser that cannot play a recording is only silent
const audio = window.AudioContext && new AudioContext();

// Nor is any page heard before its first click
for (const touch of ['click', 'keydown']) addEventListener(touch, () => audio?.resume());

async function recording(file) {
    return audio.decodeAudioData(await (await fetch(file)).arrayBuffer());
}

/** Lets a sound be heard each time it is called. Of one with so many `takes`, since no two are quite alike, it is any of them. */
export function sound(name, takes) {
    const files = takes ? Array.from({ length: takes }, (_, take) => `${name}_${take + 1}.ogg`) : [`${name}.ogg`];
    const recordings = files.map((file) => recording(file).catch(() => null));

    return async () => {
        const buffer = await recordings[Math.floor(Math.random() * files.length)];
        if (!buffer || audio.state !== 'running' || document.hidden) return;

        const source = new AudioBufferSourceNode(audio, { buffer });
        source.connect(audio.destination);
        source.start();
    };
}
