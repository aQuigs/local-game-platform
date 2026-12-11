"""Rainy Window: warm lo-fi. Electric piano chords and an upright piano tune over double bass and a soft, lazy beat,
all rolled off and swaying like tape. F major, 72 bpm, swung sixteenths.
A A' B A'' then a breakdown without drums, and A once more, slowing onto a last F chord."""
from engine import Piece, midi
from instruments import percussion, pitched

# chord: (bass root, electric piano voicing)
CHORDS = {
    "Fmaj9": ("F2", "A3 C4 E4 G4"), "Dm9": ("D2", "A3 C4 D4 F4"), "Bbmaj9": ("Bb1", "A3 C4 D4 F4"),
    "C9sus": ("C2", "Bb3 D4 F4 G4"), "Am7": ("A1", "G3 A3 C4 E4"), "Bbm6": ("Bb1", "G3 Bb3 Db4 F4"),
    "Gm9": ("G1", "F3 Bb3 D4 G4"), "C13": ("C2", "Bb3 D4 E4 A4"), "Ebmaj7": ("Eb2", "G3 Bb3 D4 F4"),
    "C7": ("C2", "Bb3 C4 E4 G4"),
}
A = "Fmaj9 Dm9 Bbmaj9 C9sus Fmaj9 Am7 Bbmaj9 Bbm6"
B = "Gm9 C13 Am7 Dm9 Gm9 Ebmaj7 C9sus C7"
# The first seven bars of the tune, which opens and closes the piece.
TUNE = """r:1 A4:.5 C5:.5 E5:1.5 D5:.5 | C5:1 A4:1 r:2 | r:1 D5:.5 F5:.5 A5:1.5 G5:.5 | F5:1 D5:1 r:2
    | r:1 A4:.5 C5:.5 E5:1 G5:1 | E5:1.5 D5:.5 C5:1 A4:1 | r:.5 D5:.5 F5:1 D5:.5 C5:1.5 | """
SECTIONS = [  # (chords, melody bar by bar, drums?)
    (A, TUNE + "Db5:1.5 C5:.5 Bb4:1 G4:1", True),
    (A, """r:1 C5:.5 E5:.5 G5:1.5 E5:.5 | F5:1 E5:.5 D5:.5 A4:1 r:1 | r:1 D5:.5 F5:.5 A5:1 C6:1 | Bb5:1 G5:1 F5:1 r:1
        | r:1 A5:.5 G5:.5 E5:1.5 C5:.5 | D5:1 C5:1 A4:1 G4:1 | r:.5 F4:.5 A4:.5 C5:.5 D5:2 | Db5:2 Bb4:1 r:1""", True),
    (B, """Bb4:1.5 A4:.5 D5:2 | r:1 E5:.5 D5:.5 A4:2 | C5:1.5 E5:.5 G5:2 | F5:1 E5:1 C5:1 A4:1
        | Bb4:1.5 D5:.5 F5:1 A5:1 | G5:2 r:.5 F5:.5 D5:1 | r:1 D5:.5 F5:.5 G5:2 | E5:1.5 D5:.5 C5:1 r:1""", True),
    (A, """r:2 C5:1 A4:1 | F4:1.5 A4:.5 C5:2 | r:2 D5:1 C5:1 | Bb4:1 G4:1 F4:1 r:1
        | r:1 A4:.5 C5:.5 E5:1.5 D5:.5 | C5:1 E5:1 G5:1.5 E5:.5 | F5:1.5 D5:.5 C5:1 A4:1 | G4:2 Bb4:1 Db5:1""", True),
    (B, """D6:2 Bb5:1 A5:1 | G5:2 E5:1 r:1 | r:1 C5:1 E5:2 | A5:1.5 F5:.5 E5:2
        | D5:1 F5:1 A5:1 Bb5:1 | G5:2 D5:1 F5:1 | G5:2 F5:1 D5:1 | E5:2 r:2""", False),
    (A, TUNE + "Db5:1.5 Bb4:.5 G4:2", True),
]


def score(build):
    piece = Piece(bpm=72, bars=49, ritard=0.3, swing=0.57, swing_unit=0.25, reverb_time=1.4, master_lowpass=5000,
                  drive=0.9, wow=(0.0024, 0.45))
    kit = percussion(build)
    keys = piece.track("electric piano", pitched(build, "electric piano"), gain=-4, pan=-0.15, reverb=0.3,
                       lowpass=2400, late=0.012, loose=0.012)
    lead = piece.track("upright piano", pitched(build, "upright piano"), gain=-1, pan=0.15, reverb=0.3,
                       late=0.015, loose=0.014)
    bass = piece.track("bass", pitched(build, "double bass"), gain=-6, reverb=0.05, lowpass=1200, late=-0.02)
    kick = piece.track("kick", kit, gain=-10, reverb=0.05, lowpass=1500, highpass=35, late=-0.012)
    snare = piece.track("snare", kit, gain=-14, pan=0.05, reverb=0.25, lowpass=3500, highpass=150, late=0.016)
    hat = piece.track("hat", kit, gain=-19, pan=-0.25, reverb=0.1, lowpass=7000, highpass=2500, loose=0.01)

    bar = 1
    for chords, melody, with_drums in SECTIONS:
        for i, (symbol, phrase) in enumerate(zip(chords.split(), melody.split("|"))):
            root, voicing = midi(CHORDS[symbol][0]), CHORDS[symbol][1]
            lead.line(bar, phrase, 0.55)

            keys.chord(bar, 1, voicing, 3.4, 0.44, strum=0.03)
            if i % 2 == 1:  # every other bar the chord is touched again, top notes only
                keys.chord(bar, 3.5, " ".join(voicing.split()[2:]), 0.9, 0.36, strum=-0.025)

            if not with_drums:
                bass.note(bar, 1, root, 3.5, 0.6)
            else:
                octave = root + 12 if root + 12 <= midi("D3") else root
                steps = ([(1, root, 1.6, 0.7), (2.75, root, 0.25, 0.4), (3.5, root + 7, 0.6, 0.55)] if i % 2 == 0
                         else [(1, root, 2.2, 0.7), (3.5, octave, 0.5, 0.5)])
                for beat, pitch, held, velocity in steps:  # the kick lands with every bass note
                    bass.note(bar, beat, pitch, held, velocity)
                    kick.note(bar, beat, "kick", 0.5, 0.7 if beat == 1 else 0.55)
                for beat in (2, 4):
                    snare.note(bar, beat, "snare", 0.5, 0.5)
                for eighth in range(8):
                    hat.note(bar, 1 + eighth / 2, "hat", 0.25, 0.5 if eighth % 2 == 0 else 0.34)
                if i % 4 == 3:
                    hat.note(bar, 4.75, "hat", 0.25, 0.3)
            bar += 1

    # The ending: the beat slows through the last two bars and stops; the keys, bass and piano land on F and ring.
    keys.chord(bar, 1, CHORDS["Fmaj9"][1], 8, 0.44, strum=0.05)
    bass.note(bar, 1, "F2", 6, 0.6)
    lead.note(bar, 1, "A4", 6, 0.5)
    return piece
