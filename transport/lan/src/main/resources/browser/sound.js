// A browser that cannot play a recording is only silent
const audio = window.AudioContext && new AudioContext();

// Nor is any page heard before its first click
for (const touch of ['click', 'keydown']) addEventListener(touch, () => audio?.resume());

async function recording(file) {
    return audio.decodeAudioData(await (await fetch(file)).arrayBuffer());
}

/** Lets one of so many `takes` of a sound be heard each time it is called, since no two are quite alike. */
export function sound(name, takes) {
    const recordings = Array.from({ length: takes }, (_, take) => recording(`${name}_${take + 1}.ogg`).catch(() => null));

    return async () => {
        const buffer = await recordings[Math.floor(Math.random() * takes)];
        if (!buffer || audio.state !== 'running' || document.hidden) return;

        const source = new AudioBufferSourceNode(audio, { buffer });
        source.connect(audio.destination);
        source.start();
    };
}
