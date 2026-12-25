"""Last Card: an orchestral chase. Racing strings under a horn tune, then the brass, a hush, and the tune again a step
higher with everyone. D minor to E minor, 152 bpm."""
from engine import Piece, midi
from instruments import percussion, pitched

# chord: (its root for the basses, its triad for the cellos from the root up, for the violins two octaves above)
CHORDS = {
    "Dm": ("D2", "D3 F3 A3"), "Bb": ("Bb1", "Bb2 D3 F3"), "Gm": ("G1", "G2 Bb2 D3"), "A": ("A1", "A2 C#3 E3"),
    "C": ("C2", "C3 E3 G3"), "F": ("F1", "F2 A2 C3"), "Eb": ("Eb2", "Eb3 G3 Bb3"),
}
TUNE = ("Dm Dm Bb Bb Gm Gm A A Dm Dm Bb C Gm A Dm Dm",
        """D4:1.5 E4:.5 F4:2 | A4:3 G4:.5 F4:.5 | F4:1.5 G4:.5 D4:2 | r:1 D4:1 F4:1 Bb4:1
        | A4:1.5 G4:.5 Bb4:2 | D5:2 C5:1 Bb4:1 | A4:3 E4:1 | C#4:2 E4:1 G4:1
        | F4:1.5 G4:.5 A4:2 | D5:3 C5:.5 Bb4:.5 | Bb4:1.5 A4:.5 F4:2 | G4:1.5 A4:.5 C5:2
        | Bb4:1 A4:1 G4:1 D5:1 | C#5:2 E5:2 | D5:4 | r:4""")
BRASS = ("Dm F Gm A Dm F Bb A Gm Gm Eb Eb A A Dm Dm",
         """A4:.5 A4:.5 D5:1 E5:.5 F5:1.5 | C5:.5 C5:.5 F5:1 G5:.5 A5:1.5 | G5:1 F5:.5 D5:.5 Bb4:2 | C#5:1.5 D5:.5 E5:2
         | A4:.5 A4:.5 D5:1 E5:.5 F5:1.5 | A5:1.5 G5:.5 F5:1 C5:1 | D5:1.5 F5:.5 Bb5:2 | A5:3 r:1
         | G5:1.5 F5:.5 D5:2 | Bb4:1 D5:1 G5:2 | G5:1.5 F5:.5 Eb5:2 | Bb4:1 Eb5:1 G5:2
         | E5:1.5 F5:.5 E5:1 C#5:1 | A4:1 C#5:1 E5:1 G5:1 | F5:3 E5:.5 D5:.5 | D5:3 r:1""")
HUSH = ("Dm Eb C Bb Gm Gm A A", "r:4 | " * 7 + "r:4")
SECTIONS = [  # (chords and tune, who plays it, semitones up, how hard: 0 the strings alone to 3 everyone)
    ((" ".join(["Dm"] * 4), "r:4 | r:4 | r:4 | r:4"), (), 0, 0), (TUNE, ("horn",), 0, 1), (BRASS, ("trumpet",), 0, 2),
    (HUSH, (), 0, -1), (TUNE, ("horn", "trumpet", "violins"), 2, 3), (BRASS, ("trumpet", "violins"), 2, 3),
]


def score(build):
    piece = Piece(bpm=152, bars=78, reverb_time=2.0, drive=1.4)
    kit = percussion(build)

    def part(name, voice, **mix):
        return piece.track(name, pitched(build, voice), **mix)

    high = part("violins short", "violins short", gain=-2, pan=-0.4, reverb=0.3, loose=0.006)
    middle = part("violas short", "violas short", gain=-2.5, pan=0.15, reverb=0.25, loose=0.006)
    low = part("cellos short", "cellos short", gain=-4, pan=0.4, reverb=0.2, loose=0.006)
    bottom = part("basses short", "basses short", gain=0, pan=0.5, reverb=0.15)
    tunes = {
        "horn": part("horn", "horn", gain=-2.5, pan=-0.2, reverb=0.45),
        "trumpet": part("trumpet", "trumpet", gain=-1, pan=0.2, reverb=0.35),
        "violins": part("violins", "violins", gain=-3, pan=-0.35, reverb=0.4),
    }
    stabs = part("trombone short", "trombone short", gain=-8, pan=0.3, reverb=0.35)
    still = part("violins trembling", "violins trembling", gain=0, pan=-0.3, reverb=0.5)
    creep = part("cellos trembling", "cellos trembling", gain=2, pan=0.3, reverb=0.4)
    drums = part("timpani", "timpani", gain=2, reverb=0.35)
    great = piece.track("great drum", kit, gain=2, reverb=0.35)
    snare = piece.track("snare", kit, gain=-4, pan=-0.1, reverb=0.3, loose=0.004)
    metal = piece.track("cymbals", kit, gain=-6, reverb=0.3)
    tick = piece.track("woodblock", kit, gain=-10, pan=0.3, reverb=0.4)

    bar = 1
    for (chords, tune), players, up, force in SECTIONS:
        symbols = chords.split()
        if force == 3:
            metal.note(bar, 1, "cymbals", 12, 0.9)
        for i, (symbol, phrase) in enumerate(zip(symbols, tune.split("|"))):
            root, triad = midi(CHORDS[symbol][0]) + up, [midi(note) + up for note in CHORDS[symbol][1].split()]
            one, three, five = triad
            last = i == len(symbols) - 1
            loud = 0.62 + 0.09 * max(force, 0)

            if force < 0:  # the hush: a clock, shivering strings and a line that climbs by semitones
                tick.beat(bar, "woodblock", "x.x.x.x." if i < 6 else "xxxxxxxx", 0.45 + 0.05 * i)
                still.chord(bar, 1, " ".join(CHORDS[symbol][1].replace("3", "5").replace("2", "4").split()), 4, 0.4 + 0.06 * i, strum=0)
                creep.note(bar, 1, midi("D3") + i, 4, 0.45 + 0.06 * i)
                drums.beat(bar, midi("D2") if i < 6 else midi("A1"), "X......." if i < 4 else "x.x.x.x." if i < 6 else "xxxxxxxx xxxxxxxX", 0.4 + 0.07 * i)
                if i == 7:
                    metal.swell(bar + 1, 0.8)
                bar += 1
                continue

            for step, pitch in enumerate((one, one, five, one, one, one + 12, five, one)):  # leans 3 + 3 + 2
                low.note(bar, 1 + step / 2, pitch, 0.4, loud + (0.2 if step in (0, 3, 6) else 0))
            for beat in (1, 2.5, 4):
                bottom.note(bar, beat, root, 0.6, loud + 0.15)
            if force > 0:
                for step in range(16):
                    pitch = (one + 12, one + 12, five, one + 12, three + 12, one + 12, five, one + 12)[step % 8]
                    middle.note(bar, 1 + step / 4, pitch, 0.2, loud - (0 if step % 4 == 0 else 0.18))
            if force > 1 or (force == 1 and i >= 8):
                for step in range(8):
                    pitch = (three + 24, one + 24, five + 12, one + 24)[step % 4]
                    high.note(bar, 1 + step / 2, pitch, 0.35, loud - (0 if step in (0, 3, 6) else 0.15))
            for name in players:
                shift = up + (12 if name == "violins" and players[0] == "horn" else 0)  # over the horn, but with the trumpet
                tunes[name].line(bar, phrase, 0.82 + 0.04 * force, 0.97, shift, lean=0)
            if force > 1:
                for beat in (1, 2.5, 4):
                    for pitch in triad:
                        stabs.note(bar, beat, pitch if pitch >= midi("A2") else pitch + 12, 0.4, 0.8 if beat == 1 else 0.7)

            drums.beat(bar, root + 12 if root < midi("C2") else root, "X..x..x." if force > 0 else "X.......", 0.7 + 0.08 * force)
            if force > 0:
                great.beat(bar, "great_drum", "X......." if force == 1 else "X..x..x.", 0.6 + 0.1 * force)
            if force > 1:
                snare.beat(bar, "march_snare", "xxxxXxxxXXXXXXXX" if last else "o.ooX.ooo.ooX.oo", 0.75)
            if force > 0 and i % 8 == 0:
                metal.note(bar, 1, "cymbals", 12, 0.6 + 0.1 * force)
            if last:
                metal.swell(bar + 1, 0.75)
            bar += 1

    for beat, chord in ((1, "E4 G4 B4"), (2.5, "E4 G4 B4"), (4, "B3 D#4 F#4"), (5, "E4 G4 B4")):  # E minor, slammed shut
        held = 3 if beat == 5 else 0.5
        for name in chord.split():
            stabs.note(bar, beat, midi(name) - 12, held, 0.95)
            tunes["trumpet"].note(bar, beat, midi(name) + 12, held, 0.9)
            tunes["horn"].note(bar, beat, midi(name), held, 0.95)
            high.note(bar, beat, midi(name) + 24, 0.4, 0.95)
            low.note(bar, beat, midi(name) - 12, 0.4, 0.95)
        bottom.note(bar, beat, "B1" if beat == 4 else "E1", 0.8, 0.95)
        drums.note(bar, beat, "B2" if beat == 4 else "E2", 1, 0.95)
        great.note(bar, beat, "great_drum", 1, 0.95)
    metal.note(bar, 5, "cymbals", 12, 0.95)
    return piece
