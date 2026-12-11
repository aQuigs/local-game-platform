"""Lamplight: sparse solo piano. A slow tune over a left hand that opens each chord one note at a time,
pedal down, with a little give in the tempo. G major, 66 bpm. A A' B A'' and a coda that thins, slows and rests on G."""
from engine import Piece
from instruments import pitched

# chord: left hand, low to high, one note per beat
CHORDS = {
    "G": "G2 D3 B3", "Em7": "E2 B2 G3 D4", "Cmaj7": "C3 G3 E4 D4", "D": "D3 A3 F#4", "Bm7": "B2 F#3 D4 A3",
    "Am9": "A2 E3 C4 G3", "D7": "D3 A3 C4 F#4", "G/B": "B2 G3 D4", "Am7": "A2 E3 C4", "Em": "E2 B2 G3",
    "F": "F2 C3 A3", "C/E": "E2 C3 G3", "D9sus": "D3 A3 C4 E4",
}
A = "G Em7 Cmaj7 D Bm7 Em7 Am9 D7"
REST = "r:4 | " * 7 + "r:4"
SECTIONS = [  # (chords, right hand bar by bar, a quieter voice under it, right-hand velocity, left-hand notes per bar)
    (A, """D5:1.5 G5:.5 F#5:2 | E5:1.5 G5:.5 D5:2 | C5:1.5 E5:.5 B4:2 | A4:3 r:1
        | D5:1.5 F#5:.5 A5:2 | G5:1.5 F#5:.5 E5:1 D5:1 | C5:1.5 B4:.5 E5:2 | F#4:1 A4:2 r:1""", REST, 0.5, 3),
    (A, """D5:1 G5:.5 A5:.5 B5:2 | G5:1.5 B5:.5 A5:1 G5:1 | E5:1.5 G5:.5 E5:1 C5:1 | D5:2 A4:1 r:1
        | F#5:1.5 A5:.5 D6:2 | B5:1.5 A5:.5 G5:1 E5:1 | C5:1 E5:1 G5:1.5 E5:.5 | D5:2 F#5:1 r:1""",
     "r:2 D5:2 | r:4 | r:4 | F#4:2 r:2 | r:2 F#5:2 | r:4 | r:2 C5:1.5 r:.5 | F#4:2 r:2", 0.56, 4),
    ("Cmaj7 G/B Am7 Em F C/E D9sus D",
     """E5:2 G5:1 E5:1 | D5:3 B4:1 | C5:2 E5:1 C5:1 | B4:3 r:1
        | A4:1 C5:1 F5:2 | E5:2 G5:1 C6:1 | A5:2 G5:1 E5:1 | F#5:3 r:1""",
     "C5:2 r:2 | B4:3 r:1 | A4:2 r:2 | r:4 | r:2 C5:2 | C5:2 r:2 | E5:2 r:2 | D5:3 r:1", 0.52, 3),
    (A, """D5:1.5 G5:.5 F#5:2 | E5:1.5 G5:.5 D5:2 | C5:1.5 E5:.5 B4:2 | A4:3 r:1
        | D5:1.5 F#5:.5 A5:2 | G5:1.5 F#5:.5 E5:1 D5:1 | C5:1.5 E5:.5 B4:1 A4:1 | A4:3 r:1""", REST, 0.46, 2),
    ("G Cmaj7 G Cmaj7 Em7 Cmaj7 Am9 D",
     """B4:2 D5:2 | E5:3 r:1 | r:2 B4:1 D5:1 | G5:3 r:1
        | r:1 E5:1 G5:1 B5:1 | r:2 E5:2 | r:1 C5:1 E5:2 | D5:2 A4:1 r:1""", REST, 0.42, 2),
]


def score(build):
    # Two slow sines, four and eight bars long, lean the tempo into and out of each phrase.
    piece = Piece(bpm=66, bars=41, ritard=0.4, reverb_time=2.2, rubato=((0.07, 16, 2.6), (0.09, 32, 1.1)))
    piano = pitched(build, "grand piano")
    right = piece.track("right hand", piano, gain=0, pan=0.12, reverb=0.3, loose=0.014, vary=0.09)
    left = piece.track("left hand", piano, gain=-1.5, pan=-0.12, reverb=0.3, loose=0.016, vary=0.09)

    bar = 1
    for chords, melody, under, velocity, left_notes in SECTIONS:
        for symbol, phrase, inner in zip(chords.split(), melody.split("|"), under.split("|")):
            right.line(bar, phrase, velocity, legato=1.1)
            right.line(bar, inner, velocity * 0.6, legato=1.1)
            for beat, name in enumerate(CHORDS[symbol].split()[:left_notes], start=1):
                # The pedal holds every left-hand note until the bar ends.
                left.note(bar, beat, name, 5.1 - beat, 0.4 if beat == 1 else 0.3)
            bar += 1

    # The ending: the last two bars slow, the tune steps down to G over the opening left-hand figure,
    # and the pedal stays down until the chord has nearly gone.
    for beat, name in enumerate(CHORDS["G"].split(), start=1):
        left.note(bar, beat, name, 9 - beat, 0.4 if beat == 1 else 0.3)
    right.note(bar, 1, "G4", 8, 0.4)
    right.note(bar, 4, "G5", 5, 0.28)
    return piece
