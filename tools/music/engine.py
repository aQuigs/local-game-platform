"""Sampler, score helpers, mix, reverb and master. Knows nothing about any one piece."""
import json
import re
from fractions import Fraction
from functools import lru_cache
from pathlib import Path

import numpy as np
import soundfile as sf
from scipy import signal

SR = 48000
TAIL = 24 * SR  # room after the last bar line for the final notes and the reverb to die away
LEAD_IN = 0.1  # seconds of silence before bar 1, so a note played ahead of the beat is not cut
BAR = 4  # beats
LOUDNESS = -23.0  # LUFS of the master: quiet enough to sit under talk
SEMITONE = {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "A": 9, "B": 11}


def midi(name):
    """'F#3' or 'Bb2' in scientific pitch (C4 = 60)."""
    letter, accidental, octave = re.fullmatch(r"([A-G])([#b]?)(-?\d)", name).groups()
    return SEMITONE[letter] + {"#": 1, "b": -1, "": 0}[accidental] + 12 * (int(octave) + 1)


def recordings(folder):
    return sorted(path for path in folder.iterdir() if path.suffix in (".wav", ".flac"))


@lru_cache(maxsize=None)
def load(path):
    """A recording as stereo, cut to its onset and leveled by its loudest 0.3 s, so every one is as loud."""
    audio, sr = sf.read(path, dtype="float32", always_2d=True)
    if audio.shape[1] == 1:
        audio = np.repeat(audio, 2, axis=1)
    loud = np.abs(audio).max(axis=1)
    audio = audio[max(0, int(np.argmax(loud > loud.max() * 0.01)) - sr // 500):]
    power, window = np.cumsum((audio ** 2).mean(axis=1)), min(len(audio) - 1, int(0.3 * sr))
    return audio / np.sqrt((power[window:] - power[:-window]).max() / window), sr


def fade(audio, attack, release):
    audio = audio.copy()
    a, r = min(int(attack * SR), len(audio)), min(int(release * SR), len(audio))
    audio[:a] *= (0.5 - 0.5 * np.cos(np.linspace(0, np.pi, a)))[:, None]
    audio[len(audio) - r:] *= (0.5 + 0.5 * np.cos(np.linspace(0, np.pi, r)))[:, None]
    return audio


def speaks(audio):
    """How many seconds a note takes to reach half its level, a fifth at most."""
    level = np.abs(audio[:SR // 2]).max(axis=1)
    return min(int(np.argmax(level > level.max() / 2)) / SR, 0.2)


class Sampler:
    """An instrument. A pitched one plays any note from its nearest recording, retuned by measured pitch;
    percussion is a set of named sounds. The takes of a note or sound are played in turn."""

    def __init__(self, build, folder=None, sounds=None, layer=None, attack=0.003, release=0.3, ring=8.0,
                 tone=None, as_recorded=False, slow=False):
        samples = Path(build) / "samples"
        self.attack, self.release, self.ring, self.tone = attack, release, ring, tone
        self.slow = slow  # to speak, as what is bowed or blown, so it starts ahead of the beat
        self.turn = 0
        self.zones = {name: {0: [(str(p), None) for p in sorted(samples.glob(pattern))]}
                      for name, pattern in (sounds or {}).items()}
        if folder:
            pitches = json.loads((Path(build) / "pitch.json").read_text())
            measured = {p: pitches[str(p.relative_to(samples))] for p in recordings(samples / folder)}
            # A piano is stretch-tuned on purpose: keep each note as recorded, and correct only how far the
            # whole instrument sits from concert pitch.
            offset = float(np.median([m - round(m) for m in measured.values()]))
            for path, pitch in measured.items():
                pitch = round(pitch) + offset if as_recorded else pitch
                level = int(re.search(layer, path.name)[1]) if layer else 0
                self.zones.setdefault(round(pitch), {}).setdefault(level, []).append((str(path), pitch))

    @lru_cache(maxsize=None)
    def shifted(self, path, semitones):
        audio, sr = load(path)
        speed = sr / SR * 2 ** (semitones / 12)
        ratio = Fraction(1 / speed).limit_denominator(1000)
        source = audio[:int(self.ring * SR * speed) + 1]
        return signal.resample_poly(source, ratio.numerator, ratio.denominator, axis=0)

    def play(self, sound, velocity, seconds):
        """The audio, and how many seconds into it the note is heard. `sound` is a MIDI pitch, or the name of a percussion sound."""
        zone = self.zones.get(sound) or self.zones[min(self.zones, key=lambda recorded: abs(recorded - sound))]
        levels = sorted(zone)
        takes = zone[levels[min(int(velocity * len(levels)), len(levels) - 1)]]
        self.turn += 1
        path, recorded = takes[self.turn % len(takes)]
        audio = self.shifted(path, 0 if recorded is None else sound - recorded)
        ahead = speaks(audio) if self.slow else 0
        audio = fade(audio[:int((ahead + seconds + self.release) * SR)], self.attack, self.release)
        if self.tone:  # a softer touch is also a darker one
            audio = signal.sosfilt(signal.butter(1, self.tone * (0.5 + velocity), fs=SR, output="sos"), audio, axis=0)
        return audio * velocity ** 1.5, ahead


class Track:
    """One player's part. Times are bars and beats counted from 1; velocity is 0 to 1."""

    def __init__(self, piece, name, voice, gain=0.0, pan=0.0, reverb=0.2, lowpass=None, highpass=None,
                 late=0.0, loose=0.008, vary=0.07, effect=None):
        self.piece, self.voice, self.effect = piece, voice, effect
        self.gain, self.pan, self.reverb, self.lowpass, self.highpass = gain, pan, reverb, lowpass, highpass
        self.late, self.loose, self.vary = late, loose, vary
        self.rng = np.random.default_rng(sum(map(ord, name)))  # each part is loose in its own repeatable way
        self.events = []  # (start seconds, sound, velocity, seconds held)

    def note(self, bar, beat, sound, beats, velocity, delay=0.0):
        """`sound` is a note name or MIDI number, or the name of a percussion sound."""
        start = self.piece.seconds(bar, beat)
        held = self.piece.seconds(bar, beat + beats) - start
        start += delay + self.late + self.rng.normal(0, self.loose)
        velocity = float(np.clip(velocity * (1 + self.rng.normal(0, self.vary)), 0.05, 1))
        if isinstance(sound, str) and sound not in self.voice.zones:
            sound = midi(sound)
        self.events.append((start, sound, velocity, held))

    def chord(self, bar, beat, notes, beats, velocity, strum=0.012):
        """Notes low to high, rolled upward by `strum` seconds each (negative rolls downward)."""
        names = notes.split()
        for i, name in enumerate(names if strum >= 0 else names[::-1]):
            self.note(bar, beat, name, beats, velocity * (1 - 0.04 * i), delay=abs(strum) * i)

    def line(self, bar, phrase, velocity, legato=1.0, up=0, lean=0.1):
        """A bar of melody as 'E5:1.5 D5:.5 r:2': pitch and beats, r for a rest, played `up` semitones higher.
        Legato above 1 overlaps notes. Long notes are leaned on, and passing ones are lighter, by `lean`."""
        beat = 1.0
        for token in phrase.split():
            name, beats = token.split(":")
            beats = float(beats)
            if name != "r":
                self.note(bar, beat, midi(name) + up, beats * legato, velocity * (1 - lean + lean * min(beats, 2)))
            beat += beats

    def beat(self, bar, sound, steps, velocity, ring=4):
        """A bar of drumming as 'X..x o...', in even steps: X an accent, x a hit, o a light one, . a rest. Each hit rings
        on for `ring` beats, whatever comes after it."""
        steps = steps.replace(" ", "")
        length = BAR / len(steps)
        for i, step in enumerate(steps):
            if step != ".":
                self.note(bar, 1 + i * length, sound, ring, velocity * {"X": 1, "x": 0.8, "o": 0.5}[step])

    def swell(self, bar, velocity):
        """A cymbal that grows until it breaks on the first beat of `bar`."""
        self.note(bar, 1, "cymbal_swell", 8, velocity, delay=-1.65)


class Piece:
    """A score in 4/4. Its beats lengthen evenly over the two bars before the last, to 1 + `ritard` of a beat."""

    def __init__(self, bpm, bars, ritard=0.0, swing=0.5, swing_unit=0.5, rubato=(), reverb_time=1.8,
                 master_lowpass=None, drive=None, wow=None):
        self.bpm, self.bars, self.ritard = bpm, bars, ritard
        self.swing, self.swing_unit, self.rubato = swing, swing_unit, rubato
        self.reverb_time, self.master_lowpass, self.drive, self.wow = reverb_time, master_lowpass, drive, wow
        self.tracks = []

    def seconds(self, bar, beat):
        beats = (bar - 1) * BAR + (beat - 1)
        # Swing: the second half of every pair of units starts late (0.5 is straight, 0.67 a triplet).
        pair, place = divmod(beats / self.swing_unit, 2)
        place = place * 2 * self.swing if place < 1 else 2 * self.swing + (place - 1) * 2 * (1 - self.swing)
        swung = (pair * 2 + place) * self.swing_unit
        # Rubato: slow sines, each (depth in seconds, period in beats, phase).
        drift = sum(depth * np.sin(2 * np.pi * swung / period + phase) for depth, period, phase in self.rubato)
        into = max(swung - (self.bars - 3) * BAR, 0)  # beats since the ritard began
        slowed = self.ritard * (min(into, 2 * BAR) ** 2 / (4 * BAR) + max(into - 2 * BAR, 0))
        return (swung + slowed) * 60 / self.bpm + drift

    def track(self, name, voice, **mix):
        self.tracks.append(Track(self, name, voice, **mix))
        return self.tracks[-1]


def reverb_impulse(seconds):
    """A smooth hall: decaying noise in three bands, the highs dying first, different in each ear."""
    n = int(seconds * 1.6 * SR)
    t = np.arange(n) / SR
    rng = np.random.default_rng(7)
    bands = [("lowpass", 400, 1.15), ("bandpass", (400, 2500), 1.0), ("bandpass", (2500, 9000), 0.5)]
    impulse = np.zeros((n, 2))
    for kind, edges, scale in bands:
        noise = signal.sosfilt(signal.butter(2, edges, kind, fs=SR, output="sos"), rng.standard_normal((n, 2)), axis=0)
        impulse += noise * (10 ** (-3 * t / (seconds * scale)))[:, None]
    impulse[:int(0.006 * SR)] *= np.linspace(0, 1, int(0.006 * SR))[:, None]
    impulse = np.concatenate([np.zeros((int(0.018 * SR), 2)), impulse])  # pre-delay keeps the dry attack clear
    return impulse / np.sqrt((impulse ** 2).sum(axis=0))


def loudness(audio):
    """Integrated loudness in LUFS (ITU-R BS.1770: K-weighting, then gated 0.4 s blocks)."""
    def lufs(power):
        return -0.691 + 10 * np.log10(power)

    shelf = [1.53512485958697, -2.69169618940638, 1.19839281085285], [1, -1.69065929318241, 0.73248077421585]
    highpass = [1, -2, 1], [1, -1.99004745483398, 0.99007225036621]
    for b, a in (shelf, highpass):  # the standard's K-weighting filters for 48 kHz
        audio = signal.lfilter(b, a, audio, axis=0)
    block, hop = int(0.4 * SR), int(0.1 * SR)
    power = np.array([(audio[i:i + block] ** 2).mean(axis=0).sum() for i in range(0, len(audio) - block, hop)])
    power = power[lufs(power + 1e-12) > -70]
    return lufs(power[lufs(power) > lufs(power.mean()) - 10].mean())


def filtered(audio, lowpass, highpass):
    for edge, kind in ((lowpass, "lowpass"), (highpass, "highpass")):
        if edge:
            audio = signal.sosfilt(signal.butter(2, edge, kind, fs=SR, output="sos"), audio, axis=0)
    return audio


def render(piece):
    """The master: from a short lead-in until the last note has died away."""
    length = round(piece.bars * BAR * 60 / piece.bpm * SR) + TAIL
    dry, send = np.zeros((length, 2)), np.zeros((length, 2))
    for track in piece.tracks:
        buffer = np.zeros((length, 2))
        for start, sound, velocity, held in track.events:
            audio, ahead = track.voice.play(sound, velocity, held)
            at = int(round(max(start + LEAD_IN - ahead, 0) * SR))
            buffer[at:at + len(audio)] += audio[:len(buffer) - at]
        if track.effect:
            buffer = track.effect(buffer)
        left, right = np.cos((track.pan + 1) * np.pi / 4), np.sin((track.pan + 1) * np.pi / 4)
        buffer = filtered(buffer, track.lowpass, track.highpass) * 10 ** (track.gain / 20) * np.sqrt(2) * [left, right]
        dry += buffer
        send += buffer * track.reverb

    impulse = reverb_impulse(piece.reverb_time)
    mix = dry + np.stack([signal.fftconvolve(send[:, c], impulse[:, c])[:length] for c in (0, 1)], axis=1)
    if piece.wow:  # tape wobble: a slowly swaying delay
        depth, rate = piece.wow
        n = np.arange(length)
        sway = depth * SR * (1 + np.sin(2 * np.pi * rate * (n / SR - LEAD_IN))) / 2
        mix = np.stack([np.interp(n - sway, n, mix[:, c]) for c in (0, 1)], axis=1)
    mix = filtered(mix, piece.master_lowpass, 30)  # nothing below 30 Hz but rumble

    heard = np.flatnonzero(np.abs(mix).max(axis=1) > np.abs(mix).max() * 10 ** (-55 / 20))[-1] + 1
    mix = mix[:heard]  # stop once the last note has died away
    mix[-SR // 2:] *= np.linspace(1, 0, SR // 2)[:, None]
    if piece.drive:  # gentle tape saturation
        scale = piece.drive / np.abs(mix).max()
        mix = np.tanh(mix * scale) / scale
    return mix * 10 ** ((LOUDNESS - loudness(mix)) / 20)
