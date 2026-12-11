"""Corner Table: a slow bossa. Marimba sings over harp chords, double bass, shaker and a quiet rim click.
D major, 104 bpm. A (16 bars) A' B A'' and an 8-bar vamp that rests the tune, slows and settles on a last D chord."""
from engine import Piece, midi
from instruments import percussion, pitched

# chord: (bass root, harp voicing without the root)
CHORDS = {
    "Dmaj9": ("D2", "F#3 A3 C#4 E4"), "D6": ("D2", "F#3 A3 B3 E4"), "D7": ("D2", "F#3 A3 C4 E4"),
    "Bm7": ("B1", "F#3 A3 B3 D4"), "Em9": ("E2", "G3 B3 D4 E4"), "Em7": ("E2", "G3 B3 D4"),
    "A13": ("A1", "G3 B3 C#4 F#4"), "A7sus": ("A1", "G3 B3 D4 E4"), "A7": ("A1", "G3 C#4 E4"),
    "F#m7": ("F#2", "E3 A3 C#4"), "B7b9": ("B1", "F#3 A3 C4 D#4"),
    "Gmaj7": ("G2", "F#3 B3 D4"), "Gm6": ("G2", "G3 Bb3 D4 E4"),
}
A = "Dmaj9 Bm7 Em9 A13 F#m7 B7b9 Em9 A7sus Dmaj9 Bm7 Gmaj7 Gm6 F#m7 Bm7 Em7/A7 D6"
SECTIONS = [  # (chords, melody bar by bar, rim click?, bongos?)
    (A, """r:.5 F#5:1 A5:.5 E5:2 | r:2 D5:.5 E5:.5 F#5:1 | G5:1.5 F#5:.5 D5:2 | r:1 B4:.5 C#5:.5 E5:1 F#5:1
        | E5:1.5 C#5:.5 A4:2 | r:.5 D#5:1 F#5:.5 A5:1 C6:1 | B5:2 G5:1 F#5:1 | E5:3 r:1
        | r:.5 F#5:1 A5:.5 E5:1.5 F#5:.5 | D5:2 r:1 B4:.5 D5:.5 | F#5:1.5 E5:.5 D5:1 B4:1 | Bb4:1.5 D5:.5 E5:2
        | r:.5 C#5:1 E5:.5 A5:2 | F#5:1.5 E5:.5 D5:2 | r:.5 E5:.5 G5:.5 B5:.5 A5:1 C#5:1 | D5:3 r:1""", False, False),
    (A.replace("Em7/A7 D6", "Em7/A7 D6/D7"),
     """r:.5 F#5:1 A5:.5 E5:2 | r:1.5 F#5:.5 E5:.5 D5:.5 B4:1 | D5:1.5 E5:.5 G5:2 | r:1 F#5:.5 E5:.5 C#5:1 B4:1
        | A4:1.5 C#5:.5 E5:2 | r:.5 F#5:1 D#5:.5 C5:1 A4:1 | G4:1.5 B4:.5 D5:1 F#5:1 | E5:2.5 r:1.5
        | r:.5 A5:1 C#6:.5 B5:1.5 A5:.5 | F#5:2 r:1 D5:.5 F#5:.5 | B5:1.5 A5:.5 F#5:1 D5:1 | E5:1.5 D5:.5 Bb4:2
        | r:.5 A4:1 C#5:.5 E5:2 | D5:1.5 C#5:.5 B4:2 | r:.5 G4:.5 B4:.5 D5:.5 C#5:1 E5:1 | D5:2 r:2""", True, False),
    ("Gmaj7 Gmaj7 F#m7 B7b9 Em9 Em9 A13 A13 Gmaj7 Gm6 F#m7 B7b9 Em9 A13 D6 A7sus",
     """B5:3 A5:1 | F#5:2 r:1 D5:.5 E5:.5 | A5:2.5 F#5:.5 E5:1 | D#5:2 r:1 F#5:1
        | G5:3 F#5:1 | E5:2 r:1 B4:.5 D5:.5 | F#5:2.5 E5:.5 C#5:1 | B4:2 r:2
        | r:.5 B4:.5 D5:.5 F#5:.5 A5:2 | G5:1.5 E5:.5 D5:1 Bb4:1 | A4:1 C#5:1 E5:2 | r:.5 D#5:1 C5:.5 B4:2
        | r:.5 E5:.5 G5:.5 B5:.5 D6:2 | C#6:1.5 B5:.5 F#5:1 E5:1 | F#5:2 E5:1 D5:1 | E5:2 r:2""", True, True),
    (A, """r:.5 F#5:1 A5:.5 E5:2 | r:2 D5:.5 E5:.5 F#5:1 | G5:1.5 F#5:.5 D5:2 | r:1.5 C#5:.5 E5:1 F#5:1
        | E5:1.5 C#5:.5 A4:2 | r:.5 D#5:1 F#5:.5 A5:1 C6:1 | B5:2 G5:1 F#5:1 | E5:3 r:1
        | r:.5 F#5:1 A5:.5 E5:1.5 F#5:.5 | D5:2 r:2 | r:.5 B4:.5 D5:.5 F#5:.5 E5:1 D5:1 | Bb4:1.5 D5:.5 E5:2
        | r:.5 C#5:1 E5:.5 A5:2 | F#5:1.5 E5:.5 D5:2 | r:.5 E5:.5 G5:.5 B5:.5 A5:1 C#5:1 | D5:3 r:1""", True, False),
    ("Dmaj9 Bm7 Em9 A13 Dmaj9 Bm7 Em9 A7sus",
     "r:4 | r:2 A5:.5 F#5:.5 E5:1 | r:4 | r:4 | r:4 | r:2.5 B4:.5 D5:1 | r:4 | r:2 F#5:1 E5:1", False, False),
]
# Harp comping over two bars, as (beat, beats held): the bossa clave, and a calmer answer to it.
CLAVE = [[(1, 1.3), (2.5, 1.0), (4, 0.9)], [(2, 1.2), (3.5, 1.3)]]
CALM = [[(1, 2.2), (3.5, 1.2)], [(1, 1.3), (2.5, 2.0)]]


def fifth(root):
    """The fifth above a bass root, or below it when that would climb out of the bass's warm range."""
    return root + 7 if root + 7 <= midi("B2") else root - 5


def score(build):
    piece = Piece(bpm=104, bars=73, ritard=0.35, reverb_time=1.5)
    kit = percussion(build)
    lead = piece.track("marimba", pitched(build, "marimba"), gain=0, pan=0.12, reverb=0.3, loose=0.012)
    comp = piece.track("harp", pitched(build, "harp"), gain=-4, pan=-0.3, reverb=0.22, loose=0.01)
    bass = piece.track("bass", pitched(build, "double bass"), gain=-4.5, reverb=0.08, lowpass=1800, late=-0.03,
                       loose=0.007)
    shaker = piece.track("shaker", kit, gain=-11, pan=0.4, reverb=0.15, lowpass=8000, highpass=1200, late=-0.04)
    rim = piece.track("rim", kit, gain=-15, pan=-0.2, reverb=0.3, lowpass=5000, highpass=300)
    bongos = piece.track("bongos", kit, gain=-15, pan=0.3, reverb=0.3, highpass=120)

    bar = 1
    for chords, melody, with_rim, with_bongos in SECTIONS:
        for i, (symbol, phrase) in enumerate(zip(chords.split(), melody.split("|"))):
            halves = (symbol.split("/") * 2)[:2]  # the chord on beats 1-2 and on 3-4
            lead.line(bar, phrase, 0.62)

            pattern = (CLAVE if (i // 4) % 2 == 0 else CALM)[i % 2]
            for beat, held in pattern:
                comp.chord(bar, beat, CHORDS[halves[beat >= 3]][1], held, 0.5 if beat == 1 else 0.42, strum=0.02)

            low, high = (midi(CHORDS[half][0]) for half in halves)
            third_beat = high if "/" in symbol else fifth(low)
            for beat, pitch, held, velocity in ((1, low, 1.4, 0.7), (2.5, low, 0.45, 0.42),
                                                (3, third_beat, 1.4, 0.64), (4.5, fifth(high), 0.45, 0.42)):
                bass.note(bar, beat, pitch, held, velocity)

            for eighth in range(8):
                on_beat = eighth % 2 == 0
                shaker.note(bar, 1 + eighth / 2, "shaker_down" if on_beat else "shaker_up", 0.5,
                            (0.5 if on_beat else 0.36) * (1.15 if eighth in (2, 6) else 1))
            if with_rim:
                for beat, _ in CLAVE[i % 2]:
                    rim.note(bar, beat, "rim", 0.5, 0.5)
            if with_bongos and i % 2 == 1:
                bongos.note(bar, 3, "bongo_low", 0.5, 0.45)
                bongos.note(bar, 4, "bongo_high", 0.5, 0.5)
                bongos.note(bar, 4.5, "bongo_high", 0.5, 0.38)
            bar += 1

    # The ending: the last two bars slow, the tune steps down to D, and everyone lets a D 6/9 chord ring.
    lead.note(bar, 1, "D5", 4, 0.55)
    comp.chord(bar, 1, CHORDS["D6"][1], 8, 0.5, strum=0.06)
    bass.note(bar, 1, "D2", 6, 0.7)
    return piece
