"""The Phantom's Hand: baroque fury. A harpsichord that never stops running, a pipe organ over and under it, a chase
between them in turn, and strings and drums at the end. G minor, 126 bpm."""
from engine import Piece, midi
from instruments import percussion, pitched

# chord: (pedal, the notes the harpsichord runs over, low to high, the organ's left hand)
CHORDS = {
    "Gm": ("G1", "G3 Bb3 D4 G4 Bb4 D5", "G3 Bb3 D4"), "Cm": ("C2", "G3 C4 Eb4 G4 C5 Eb5", "G3 C4 Eb4"),
    "F": ("F1", "A3 C4 F4 A4 C5 F5", "A3 C4 F4"), "Bb": ("Bb1", "F3 Bb3 D4 F4 Bb4 D5", "F3 Bb3 D4"),
    "Eb": ("Eb2", "G3 Bb3 Eb4 G4 Bb4 Eb5", "G3 Bb3 Eb4"), "Adim": ("A1", "A3 C4 Eb4 A4 C5 Eb5", "A3 C4 Eb4"),
    "D": ("D2", "F#3 A3 D4 F#4 A4 D5", "F#3 A3 D4"), "D7": ("D2", "F#3 A3 C4 F#4 A4 C5", "F#3 A3 C4"),
    "Dm": ("D2", "F3 A3 D4 F4 A4 D5", "F3 A3 D4"), "A7": ("A1", "G3 C#4 E4 G4 C#5 E5", "G3 C#4 E4"),
}
STORM = ("Gm Cm F Bb Eb Adim D D7 Gm Cm F Bb Eb D7 Gm Gm",
         """D5:1.5 C5:.5 Bb4:1 D5:1 | Eb5:2 C5:1 G4:1 | C5:1.5 Bb4:.5 A4:1 C5:1 | D5:2 Bb4:1 F4:1
        | Bb4:1.5 A4:.5 G4:1 Bb4:1 | C5:2 A4:1 Eb5:1 | D5:1 F#5:1 A5:1 F#5:1 | D5:3 r:1
        | G5:1.5 F5:.5 Eb5:1 D5:1 | Eb5:1.5 D5:.5 C5:2 | F5:1.5 Eb5:.5 D5:1 C5:1 | D5:1.5 C5:.5 Bb4:2
        | G5:1 Eb5:1 Bb4:1 G4:1 | A4:1 D5:1 F#5:1 A5:1 | G5:4 | r:4""")
# The chase: a tune of two bars, and the voice that runs against it when another takes the tune up.
SUBJECT = "G4:.5 D5:.25 C5:.25 Bb4:.5 A4:.5 G4:.25 A4:.25 Bb4:.25 C5:.25 D5:.5 G4:.5 | F#4:.5 G4:.25 A4:.25 D4:.5 C5:.5 Bb4:.25 A4:.25 Bb4:.25 G4:.25 A4:1"
AGAINST = "Bb4:1 D5:1 G5:1 Bb5:.5 G5:.5 | A5:1 F#5:1 G5:.5 D5:.5 F#5:1"
OPENING = """G5:.25 F5:.25 Eb5:.25 D5:.25 C5:.25 Bb4:.25 A4:.25 G4:.25 F#4:1 r:1 | A5:.25 G5:.25 F#5:.25 Eb5:.25 D5:.25 C5:.25 Bb4:.25 A4:.25 G4:1 r:1
        | D4:.25 Eb4:.25 F#4:.25 G4:.25 A4:.25 Bb4:.25 C5:.25 D5:.25 Eb5:.25 D5:.25 C5:.25 Bb4:.25 A4:.25 G4:.25 F#4:.25 Eb4:.25 | D4:4"""


def score(build):
    piece = Piece(bpm=126, bars=69, ritard=0.35, reverb_time=2.6, drive=1.2)
    kit = percussion(build)

    def part(name, voice, **mix):
        return piece.track(name, pitched(build, voice), **mix)

    keys = part("harpsichord", "harpsichord", gain=-3.5, pan=-0.3, reverb=0.2, loose=0.004)
    right = part("organ right", "organ", gain=0, pan=0.2, reverb=0.35, loose=0.003, vary=0)
    left = part("organ left", "organ", gain=-8, pan=0.25, reverb=0.35, loose=0.003, vary=0)
    pedals = part("pedals", "organ pedals", gain=0, reverb=0.25, loose=0.003, vary=0)
    bows = part("violins short", "violins short", gain=-5, pan=-0.45, reverb=0.3, loose=0.006)
    cellos = part("cellos short", "cellos short", gain=-3, pan=0.45, reverb=0.25, loose=0.006)
    drums = part("timpani", "timpani", gain=-2, reverb=0.4)
    metal = piece.track("cymbals", kit, gain=-9, reverb=0.35)

    def shifted(track, bar, phrase, up, velocity):
        track.line(bar, phrase, velocity, 0.95, up, lean=0)

    def run(bar, symbol, shape, velocity):
        """Sixteenths up and down the chord. The top of each beat is leaned on, so a tune comes out of the run."""
        notes = CHORDS[symbol][1].split()
        for step in range(16):
            keys.note(bar, 1 + step / 4, notes[shape[step % 8]], 0.3, velocity if step % 4 == 0 else velocity * 0.8)

    def storm(first, full):
        chords, tune = STORM
        for i, (symbol, phrase) in enumerate(zip(chords.split(), tune.split("|"))):
            bar, (pedal, _, hand) = first + i, CHORDS[symbol]
            run(bar, symbol, (5, 3, 4, 2, 3, 1, 2, 0) if i % 2 == 0 else (0, 2, 1, 3, 2, 4, 3, 5), 0.7)
            right.line(bar, phrase, 0.8, legato=0.98)
            if full:
                shifted(right, bar, phrase, -12, 0.6)
            for beat in (1, 2, 3, 4) if full else (1, 3):
                left.chord(bar, beat, hand, 0.8 if full else 1.8, 0.7, strum=0)
            for beat, up in ((1, 0), (2, 12), (3, 0), (4, 12)):
                pedals.note(bar, beat, midi(pedal) + up, 0.85, 0.8)
            if full:
                root = midi(pedal) + 12
                fifth = midi(hand.split()[1])
                for step in range(8):
                    cellos.note(bar, 1 + step / 2, root + (0, 0, 12, 0)[step % 4], 0.4, 0.95 if step % 4 == 0 else 0.75)
                for step in range(16):
                    bows.note(bar, 1 + step / 4, (midi(CHORDS[symbol][1].split()[5]), fifth + 12)[step % 2], 0.2, 0.9 if step % 4 == 0 else 0.65)
                drums.beat(bar, midi(pedal) + 12, "X..xx.X." if i % 4 < 3 else "X.xxXxXx xxxxxxxx", 0.85)
                if i % 8 == 0:
                    metal.note(bar, 1, "cymbals", 12, 0.85)

    # Everyone falls down the scale together, twice, then runs up into the storm.
    for i, phrase in enumerate(OPENING.split("|")):
        for track, up, velocity in ((keys, 0, 0.9), (keys, -12, 0.8), (right, 0, 0.75), (right, -12, 0.7)):
            shifted(track, 1 + i, phrase, up, velocity)
    for bar, pedal, chord in ((1, "D2", "F#3 A3 C4 Eb4"), (2, "G1", "G3 Bb3 D4 G4")):
        pedals.note(bar, 3, pedal, 1.4, 0.85)
        left.chord(bar, 3, chord, 1.3, 0.85, strum=0)
        drums.note(bar, 3, "D2" if bar == 1 else "G2", 1, 0.85)
    pedals.note(4, 1, "D2", 3.8, 0.85)
    left.chord(4, 1, "F#3 A3 C4 Eb4", 3.8, 0.85, strum=0)
    drums.beat(4, "D2", "xxxxxxxxxxxxxxxx", 0.7)

    storm(5, full=False)

    # The chase: harpsichord, then the organ a fifth higher, then the pedals, each driven on by what went before.
    first = 21
    entries = [(keys, 0, None, 0), (right, 7, keys, 7), (pedals, -24, right, 0), (keys, 0, right, 0), (right, 7, keys, 7), (pedals, -24, keys, 0)]
    for turn, (tune, up, other, other_up) in enumerate(entries):
        for i, phrase in enumerate(SUBJECT.split("|")):
            bar = first + turn * 2 + i
            shifted(tune, bar, phrase, up, 0.88)
            if tune is pedals:
                shifted(left, bar, phrase, -12, 1)
            if tune is keys:
                shifted(keys, bar, phrase, up - 12, 0.75)
            if other:
                shifted(other, bar, AGAINST.split("|")[i], other_up - (12 if other_up else 0), 0.75)
            if tune is not pedals and turn > 0:
                home, away = ("D2", "A1") if up == 7 else ("G1", "D2")
                pedals.note(bar, 1, home if i == 0 else away, 3.7, 0.7)
            if turn > 2:
                run_on = ("Gm", "D7") if up != 7 else ("Dm", "A7")
                for beat in (1, 2, 3, 4):
                    left.chord(bar, beat, CHORDS[run_on[i]][2], 0.5, 0.75, strum=0)
                drums.beat(bar, {"Gm": "G2", "Dm": "D2", "D7": "D2", "A7": "A2"}[run_on[i]], "X...x...", 0.7)
    for i, symbol in enumerate("Eb Cm Adim D7".split()):  # and a climb back
        bar = first + 12 + i
        run(bar, symbol, (0, 1, 2, 3, 4, 5, 4, 3), 0.8 + 0.04 * i)
        left.chord(bar, 1, CHORDS[symbol][2], 3.8, 0.7 + 0.05 * i, strum=0)
        right.note(bar, 1, ("G4", "C5", "Eb5", "F#5")[i], 3.8, 0.8)
        pedals.note(bar, 1, CHORDS[symbol][0], 3.8, 0.85)
        drums.beat(bar, "D2" if i == 3 else "G2", "x...x...x...x..." if i < 3 else "xxxxxxxxxxxxxxxX", 0.6 + 0.08 * i)
    metal.swell(first + 15 + 1, 0.8)

    storm(37, full=True)
    storm(53, full=True)

    # The last chord turns major, as they did.
    bar = 69
    right.chord(bar, 1, "G4 B4 D5 G5", 7, 0.85, strum=0)
    left.chord(bar, 1, "G3 B3 D4", 7, 0.9, strum=0)
    keys.chord(bar, 1, "G2 D3 G3 B3 D4 G4 B4", 6, 0.9, strum=0.05)
    pedals.note(bar, 1, "G1", 7, 0.9)
    drums.beat(bar, "G2", "Xxxxxxxxxxxxxxxx", 0.8)
    metal.note(bar, 1, "cymbals", 12, 0.9)
    return piece
