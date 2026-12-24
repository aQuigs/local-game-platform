"""Overtime: a synthwave drive through the last minutes of a game. An analog bass that pumps with the kick, a big
snare, glittering arpeggios and a synth lead. F minor, 120 bpm."""
from effects import echo, pump
from engine import LEAD_IN, Piece, midi
from instruments import percussion, pitched

CHORDS = {"Fm": ("F1", "F3 Ab3 C4"), "Db": ("Db2", "F3 Ab3 Db4"), "Ab": ("Ab1", "Eb3 Ab3 C4"), "Eb": ("Eb2", "Eb3 G3 Bb3"),
          "Bbm": ("Bb1", "F3 Bb3 Db4"), "C": ("C2", "E3 G3 C4")}
LOOP = "Fm Db Ab Eb Fm Db Ab Eb"
TUNE = (LOOP, """C5:1.5 Ab4:.5 F4:1 Ab4:1 | Db5:1.5 C5:.5 Ab4:2 | C5:1.5 Eb5:.5 C5:1 Ab4:1 | Bb4:3 G4:.5 Bb4:.5
        | C5:1.5 F5:.5 Eb5:1 C5:1 | Db5:1 F5:1 Ab5:2 | G5:1.5 Eb5:.5 C5:1 Eb5:1 | Bb4:2 Eb5:1 G5:1""")
LIFT = ("Bbm Fm Db C Bbm Fm Db C", """F5:2 Db5:1 Bb4:1 | C5:2 F5:1 Ab5:1 | Ab5:1.5 F5:.5 Db5:2 | E5:1 G5:1 C6:2
        | Bb5:1.5 Ab5:.5 F5:1 Db5:1 | Ab5:1.5 F5:.5 C5:2 | F5:1 Ab5:1 Db6:2 | C6:1 Bb5:.5 G5:.5 E5:2""")
START = ("Fm Db Ab Eb", "r:4 | r:4 | r:4 | r:4")
EMPTY = (LOOP, "r:4 | " * 7 + "r:4")
SECTIONS = [  # (chords and tune, who is in)
    (START, {"arpeggio", "bass", "kick"}), (START, {"arpeggio", "bass", "kick", "snare", "brass"}), (TUNE, {"arpeggio", "bass", "kick", "snare", "lead"}),
    (TUNE, {"arpeggio", "bass", "kick", "snare", "lead", "pads", "brass"}),
    (LIFT, {"arpeggio", "bass", "kick", "snare", "lead", "pads"}), (EMPTY, {"pads", "arpeggio", "build"}),
    (TUNE, {"arpeggio", "bass", "kick", "snare", "lead", "pads", "brass", "octave"}),
    (LIFT, {"arpeggio", "bass", "kick", "snare", "lead", "pads", "brass", "octave"}),
]


def score(build):
    piece = Piece(bpm=120, bars=57, reverb_time=1.6, drive=1.8)
    kit = percussion(build)
    beaten = [players for (chords, _), players in SECTIONS for _ in chords.split()]  # who is in, bar by bar
    beats = [piece.seconds(bar, beat) + LEAD_IN for bar, players in enumerate(beaten, start=1) if "kick" in players for beat in (1, 2, 3, 4)]

    def part(name, voice, **mix):
        return piece.track(name, pitched(build, voice), **{"loose": 0, "vary": 0.03, **mix})

    bass = part("bass", "synth bass", gain=0, reverb=0.03, effect=pump(beats, 0.75, 0.2))
    arpeggio = part("arpeggio", "synth lead", gain=-7, pan=-0.35, reverb=0.25, lowpass=2500, highpass=250, effect=echo(60 / 120 * 0.75, level=0.3))
    lead = part("lead", "synth lead", gain=-4, pan=0.05, reverb=0.3, effect=echo(60 / 120 * 0.75, level=0.25))
    pads = part("pads", "synth strings", gain=-7, reverb=0.4, highpass=180, effect=pump(beats, 0.5, 0.35))
    brass = part("brass", "synth brass", gain=-6, pan=0.3, reverb=0.3)
    kick = piece.track("kick", kit, gain=-1, reverb=0.02, loose=0, vary=0.02)
    snare = piece.track("snare", kit, gain=-6, reverb=0.45, loose=0, vary=0.03)
    hat = piece.track("hat", kit, gain=-13, pan=0.25, reverb=0.08, loose=0.002, highpass=3000)
    toms = piece.track("toms", kit, gain=-3, reverb=0.35, loose=0)
    metal = piece.track("cymbals", kit, gain=-11, reverb=0.3, loose=0)

    bar = 1
    for (chords, tune), players in SECTIONS:
        symbols = chords.split()
        for i, (symbol, phrase) in enumerate(zip(symbols, tune.split("|"))):
            root, tones = midi(CHORDS[symbol][0]), [midi(note) for note in CHORDS[symbol][1].split()]
            last = i == len(symbols) - 1
            if "arpeggio" in players:
                ladder = tones + [tone + 12 for tone in tones]
                for step in range(16):
                    arpeggio.note(bar, 1 + step / 4, ladder[(0, 2, 4, 5, 3, 4, 2, 1)[step % 8]] + 12, 0.22,
                                  (0.75 if step % 4 == 0 else 0.6))
            if "bass" in players:
                for step in range(16):
                    bass.note(bar, 1 + step / 4, root + (12 if step % 8 in (3, 6) else 0), 0.21, 0.9 if step % 4 == 2 else 0.75)
            if "lead" in players:
                lead.line(bar, phrase, 0.85, legato=0.98)
                if "octave" in players:
                    lead.line(bar, phrase, 0.6, 0.95, up=-12, lean=0)
            if "pads" in players:
                pads.chord(bar, 1, CHORDS[symbol][1], 3.9, 0.7, strum=0)
                pads.note(bar, 1, tones[-1] + 12, 3.9, 0.55)
            if "brass" in players:
                for beat, held in ((1, 0.7), (2.5, 0.4), (4, 0.7)):
                    brass.chord(bar, beat, CHORDS[symbol][1], held, 0.75, strum=0)
            if "kick" in players:
                kick.beat(bar, "synth_kick", "X...X...X...X...", 0.95)
                hat.beat(bar, "synth_hat", "x.x.x.x.x.x.x.x." if bar <= 8 else "xoxoxoxoxoxoxoxo", 0.7)
                hat.beat(bar, "synth_hat_open", "..x...x...x...x.", 0.6)
            if "snare" in players:
                snare.beat(bar, "synth_snare", "....X.......X..." if not last else "....X...X.X.XXXX", 0.95)
                snare.beat(bar, "synth_clap", "....X.......X...", 0.7)
            if "build" in players and i >= 4:
                snare.beat(bar, "synth_snare", "x...x...x...x..." if i < 6 else "x.x.x.x.x.x.x.x." if i < 7 else "xxxxxxxxxxxxxxxx", 0.35 + 0.08 * i)
            if last or ("build" in players and i in (1, 3, 5)):
                for sound, steps in (("synth_tom_high", "........xx......"), ("synth_tom_mid", "..........xx...."), ("synth_tom_low", "............x.x.")):
                    toms.beat(bar, sound, steps, 0.9)
            if i == 0 and "kick" in players:
                metal.note(bar, 1, "synth_cymbal", 12, 0.8)
            bar += 1

    for track, notes, velocity in ((bass, "F1", 0.95), (pads, "F3 Ab3 C4 F4", 0.8), (brass, "F3 Ab3 C4", 0.85), (lead, "F4 F5", 0.85)):
        track.chord(bar, 1, notes, 3, velocity, strum=0)
    kick.note(bar, 1, "synth_kick", 1, 1)
    snare.note(bar, 1, "synth_snare", 1, 0.9)
    metal.note(bar, 1, "synth_cymbal", 12, 0.9)
    return piece
