"""What a part is played through. Each of these makes an `effect` for a track."""
import numpy as np
from scipy import signal

from engine import SR


def band(audio, edges, kind="bandpass", order=2):
    return signal.sosfilt(signal.butter(order, edges, kind, fs=SR, output="sos"), audio, axis=0)


def amp(drive, treble=4800, tight=100):
    """A guitar amplifier and its speaker. `drive` is how hard the strings hit it, `tight` how much of the bass is kept out."""
    def played(audio):
        strings = band(audio.mean(axis=1), tight, "highpass")
        strings = signal.resample_poly(strings + 0.7 * band(strings, (600, 1800)), 4, 1)  # finer steps, so what clips does not alias
        hot = np.tanh(drive * strings + 0.2) - np.tanh(0.2)
        hot = signal.resample_poly(np.tanh(1.8 * hot), 1, 4)[:len(audio)]
        speaker = band(band(hot, 80, "highpass"), treble, "lowpass", 4)
        speaker = speaker + 0.6 * band(speaker, (1900, 3400)) - 0.35 * band(speaker, (300, 550))
        return np.stack([speaker, speaker], axis=1)
    return played


def scoop(edges, amount=0.6):
    """Takes out most of what is between two pitches, as the boom of a big drum, so its stroke is heard."""
    return lambda audio: audio - amount * band(audio, edges)


def echo(seconds, again=0.35, level=0.35):
    """Repeats that go from side to side, each as loud as `again` of the one before."""
    def played(audio):
        out, step, gain, repeat = audio.copy(), int(seconds * SR), level, audio.mean(axis=1)
        for i in range(1, 8):
            side = np.array([1.3, 0.5]) if i % 2 else np.array([0.5, 1.3])
            out[i * step:] += gain * repeat[:len(audio) - i * step, None] * side
            gain *= again
        return out
    return played


def pump(times, depth=0.7, seconds=0.22):
    """Ducks under each of the `times` and swells back, as a compressor that listens to the kick does."""
    def played(audio):
        gain = np.ones(len(audio))
        dip = 1 - depth * np.linspace(1, 0, int(seconds * SR)) ** 1.5
        for time in times:
            at = int(time * SR)
            gain[at:at + len(dip)] = np.minimum(gain[at:at + len(dip)], dip[:max(0, len(audio) - at)])
        return audio * gain[:, None]
    return played


def chain(*effects):
    def played(audio):
        for effect in effects:
            audio = effect(audio)
        return audio
    return played
