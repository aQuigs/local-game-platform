"""Measure the real pitch of every recording: file names follow different octave conventions, and players drift."""
import re

import numpy as np
import soundfile as sf

from engine import midi, recordings

NOTE = re.compile(r"(?<![A-Za-z])[A-Ga-g][#b]?-?\d(?![0-9A-Za-z])")


def named(path):
    """The MIDI note the file name claims, read as scientific pitch, or None."""
    note = NOTE.search(path.stem)
    return note and midi(note[0][0].upper() + note[0][1:])


def pitch_of(hz):
    """A frequency as a fractional MIDI note."""
    return 69 + 12 * np.log2(hz / 440)


def spectrum(x, sr):
    """Magnitudes and their frequencies, on a grid at least eight times finer than the segment's own."""
    size = 1 << int(np.ceil(np.log2(len(x) * 8)))
    return np.abs(np.fft.rfft(x * np.hanning(len(x)), size)), np.fft.rfftfreq(size, 1 / sr)


def yin(x, sr, fmin=25.0, fmax=4500.0, threshold=0.12):
    """Fundamental by the YIN difference function: the shortest period that repeats well."""
    n = len(x) // 2
    size = 2 * len(x)
    correlation = np.fft.irfft(np.conj(np.fft.rfft(x[:n], size)) * np.fft.rfft(x, size))[:n]
    energy = np.concatenate(([0], np.cumsum(x ** 2)))
    taus = np.arange(n)
    diff = energy[n] + (energy[taus + n] - energy[taus]) - 2 * correlation
    diff[0] = 0
    cmnd = diff * taus / np.maximum(np.cumsum(diff), 1e-12)
    cmnd[0] = 1
    lo, hi = int(sr / fmax), min(int(sr / fmin), n - 2)
    below = np.where(cmnd[lo:hi] < threshold)[0]
    tau = lo + below[0] if len(below) else lo + int(np.argmin(cmnd[lo:hi]))
    while tau + 1 < hi and cmnd[tau + 1] < cmnd[tau]:
        tau += 1
    return sr / tau


def refine(x, sr, f0):
    """Sharpen a coarse estimate to the fundamental's spectral peak, when the fundamental is strong."""
    mag, freqs = spectrum(x, sr)
    band = (freqs > f0 * 0.96) & (freqs < f0 * 1.04)
    if not band.any() or mag[band].max() < mag.max() * 10 ** (-40 / 20):
        return f0
    k = int(np.flatnonzero(band)[np.argmax(mag[band])])
    a, b, c = np.log(mag[k - 1:k + 2] + 1e-12)
    return (k + 0.5 * (a - c) / (a - 2 * b + c)) * freqs[1]


def ringing(path):
    """The part of a recording to measure: from just after the attack until it has faded 35 dB."""
    audio, sr = sf.read(path, always_2d=True)
    mono = audio.mean(axis=1)
    start = int(np.argmax(np.abs(mono) > np.abs(mono).max() * 10 ** (-30 / 20))) + int(0.04 * sr)
    hop = int(0.01 * sr)
    level = np.array([np.abs(mono[i:i + hop]).max() for i in range(start, len(mono) - hop, hop)])
    quiet = np.flatnonzero(level < level.max() * 10 ** (-35 / 20))
    length = max(int(0.12 * sr), min(int(0.8 * sr), (quiet[0] if len(quiet) else len(level)) * hop))
    return mono[start:start + length], sr


def peak_near(x, sr, pitch):
    """The strongest partial within 70 cents of a pitch, taken from its first three harmonics."""
    mag, freqs = spectrum(x, sr)
    best = (0, None)
    for harmonic in (1, 2, 3):
        f = 440 * 2 ** ((pitch - 69) / 12) * harmonic
        band = np.flatnonzero((freqs > f * 2 ** (-70 / 1200)) & (freqs < f * 2 ** (70 / 1200)))
        k = int(band[np.argmax(mag[band])])
        if harmonic == 1 and mag[k] > mag.max() * 10 ** (-30 / 20):
            return pitch_of(freqs[k])
        best = max(best, (mag[k], pitch_of(freqs[k] / harmonic)))
    return best[1]


def drum_pitch(x, sr):
    """The note a kettledrum is tuned to. Its loudest partial is that, or the one nearly a fifth above."""
    mag, freqs = spectrum(x, sr)
    loudest = pitch_of(freqs[int(np.argmax(mag))])
    below = (freqs > 440 * 2 ** ((loudest - 7.7 - 69) / 12)) & (freqs < 440 * 2 ** ((loudest - 6 - 69) / 12))
    return loudest - 6.9 if mag[below].max() > mag.max() * 10 ** (-20 / 20) else loudest


def pitch_table(samples, folders):
    """{path under samples: measured pitch as a fractional MIDI note} for every recording in the folders."""
    table = {}
    for folder in folders:
        files = recordings(samples / folder)
        if not all(map(named, files)):  # the kettledrums, whose files name no notes
            table.update({str(path.relative_to(samples)): round(float(drum_pitch(*ringing(path))), 3) for path in files})
            continue
        first = {}
        for path in files:
            x, sr = ringing(path)
            first[path] = pitch_of(refine(x, sr, yin(x, sr)))
        # One instrument follows one octave convention, so the majority settles each file's octave.
        octaves = [round((first[path] - named(path)) / 12) for path in files]
        octave = max(set(octaves), key=octaves.count)
        for path in files:
            expected, pitch = named(path) + 12 * octave, first[path]
            if abs(pitch - expected) > 0.7:  # the estimator locked onto an overtone: search near the name instead
                pitch = peak_near(*ringing(path), expected)
            table[str(path.relative_to(samples))] = round(float(pitch), 3)
    return table
