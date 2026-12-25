"""Full Tilt: hard rock. Two amped guitars on a blues riff, bass and a loud kit, a chorus of twin leads, a half-time
breakdown and a solo. E minor, 140 bpm."""
from effects import amp, chain, echo
from engine import Piece, midi
from instruments import percussion, pitched

POWER = {"E": "E2 B2 E3", "F": "F2 C3 F3", "G": "G2 D3 G3", "A": "A2 E3 A3", "Bb": "Bb2 F3 Bb3", "B": "B2 F#3 B3",
         "C": "C3 G3 C4", "D": "D3 A3 D4"}
# Rhythm guitar: a chord let ring, or one choked by the palm where a dot is before it (a dot alone is E). Beats follow.
RIFF = """E:.5 .:.25 .:.25 G:.5 .:.5 A:.75 Bb:.25 A:.5 G:.5 | E:.5 .:.25 .:.25 G:.5 .:.5 D:.5 .:.25 .:.25 D:.5 E:.5
        | E:.5 .:.25 .:.25 G:.5 .:.5 A:.75 Bb:.25 A:.5 G:.5 | E:.5 .:.25 .:.25 G:.5 A:.5 Bb:.5 A:.5 G:.5 E:.5"""
VERSE = """.:.5 .:.25 .:.25 .:.5 .:.5 G:.5 .:.5 .:.25 .:.25 .:.5 | .:.5 .:.25 .:.25 .:.5 .:.5 A:.5 G:.5 .:.5 .:.5
        | .:.5 .:.25 .:.25 .:.5 .:.5 G:.5 .:.5 .:.25 .:.25 .:.5 | .:.5 .:.25 .:.25 .:.5 .:.5 Bb:.5 A:.5 G:.5 .:.5
        | .A:.5 .A:.25 .A:.25 .A:.5 .A:.5 C:.5 .A:.5 .A:.25 .A:.25 .A:.5 | .A:.5 .A:.25 .A:.25 .A:.5 .A:.5 D:.5 C:.5 .A:.5 .A:.5
        | .:.5 .:.25 .:.25 .:.5 .:.5 G:.5 .:.5 .:.25 .:.25 .:.5 | D:1 D:.5 D:.5 B:1 B:.5 B:.5"""
CHORUS = """C:1.5 C:1.5 C:1 | G:1.5 G:1.5 G:1 | D:1.5 D:1.5 D:1 | E:1.5 E:.5 G:1 A:1
        | C:1.5 C:1.5 C:1 | G:1.5 G:1.5 G:1 | A:1.5 A:1.5 A:1 | B:1.5 B:1.5 B:1"""
BREAKDOWN = """E:1 .:.25 .:.25 .:.5 F:1 .:.5 .:.5 | E:1 .:.25 .:.25 .:.5 Bb:1 A:1
        | E:1 .:.25 .:.25 .:.5 F:1 .:.5 .:.5 | E:1 .:.25 .:.25 .:.5 G:.5 F:.5 E:1"""
DRIVE = " | ".join(" ".join([f"{c}:.5"] + [f".{c}:.5"] * 2 + [f"{c}:.5"] + [f".{c}:.5"] * 2 + [f"{c}:.5", f".{c}:.5"])
                   for c in "E E C D E E C B E E C D E E C B".split())
# Lead guitars
LICKS = """r:4 | r:2.5 B4:.25 D5:.25 E5:.5 D5:.5 | r:4 | r:2 E5:.5 D5:.5 B4:.5 A4:.5
        | r:4 | r:2.5 E5:.25 G5:.25 A5:.5 G5:.5 | r:4 | r:4"""
TUNE = """G4:1.5 A4:1.5 B4:1 | D5:3 B4:1 | A4:1.5 B4:1.5 A4:1 | G4:1.5 F#4:.5 E4:2
        | G4:1.5 A4:1.5 B4:1 | D5:2 E5:1 D5:1 | E5:1.5 D5:1.5 C5:1 | B4:1.5 D#5:1.5 F#5:1"""
ABOVE = """E5:1.5 F#5:1.5 G5:1 | B5:3 G5:1 | F#5:1.5 G5:1.5 F#5:1 | E5:1.5 D5:.5 B4:2
        | E5:1.5 F#5:1.5 G5:1 | B5:2 C6:1 B5:1 | C6:1.5 B5:1.5 A5:1 | F#5:1.5 B5:1.5 D#6:1"""
SOLO = """B4:.5 D5:.5 E5:1.5 D5:.5 B4:.5 A4:.5 | G4:.5 A4:.5 B4:2 r:.5 D5:.5 | E5:.5 G5:.5 E5:.5 D5:.5 E5:1 C5:.5 D5:.5
        | F#5:1.5 E5:.5 D5:1 A4:.5 B4:.5
        | E5:.25 D5:.25 B4:.25 D5:.25 E5:.25 D5:.25 B4:.25 D5:.25 G5:.25 E5:.25 D5:.25 E5:.25 G5:.25 E5:.25 D5:.25 E5:.25
        | A5:.25 G5:.25 E5:.25 G5:.25 A5:.25 G5:.25 E5:.25 G5:.25 B5:1.5 A5:.5
        | G5:.25 F#5:.25 E5:.25 D5:.25 F#5:.25 E5:.25 D5:.25 C5:.25 E5:.25 D5:.25 C5:.25 B4:.25 D5:.25 C5:.25 B4:.25 A4:.25
        | B4:.5 D#5:.5 F#5:.5 A5:.5 B5:2
        | E5:.5 E5:.25 G5:.25 A5:.5 Bb5:.5 B5:1 G5:.5 E5:.5 | D5:.25 E5:.25 G5:.5 E5:.5 D5:.5 B4:1 r:1
        | C5:.5 E5:.5 G5:.5 E5:.5 C6:1 B5:1 | A5:.5 F#5:.5 D5:.5 F#5:.5 A5:1 B5:1
        | B5:.25 A5:.25 G5:.25 E5:.25 A5:.25 G5:.25 E5:.25 D5:.25 G5:.25 E5:.25 D5:.25 B4:.25 E5:.25 D5:.25 B4:.25 A4:.25
        | G4:.25 A4:.25 B4:.25 D5:.25 E5:.25 D5:.25 E5:.25 G5:.25 A5:.5 G5:.5 A5:.5 B5:.5
        | C6:1.5 B5:.5 A5:.5 G5:.5 E5:1 | F#5:1 D#5:.5 F#5:.5 B5:2"""
# Drums, in sixteenths: kick, snare, the cymbal that keeps time and its steps
GROOVES = {
    "riff": ("X..x..x.X.x.....", "....X.......X...", "rock_hat_half", "X.x.X.x.X.x.X.x."),
    "verse": ("X..x....X.x...x.", "....X.......X...", "rock_hat", "X.x.X.x.X.x.X.x."),
    "chorus": ("X.....X.x...X.x.", "....X.......X...", "rock_crash", "X.......x......."),
    "breakdown": ("X...x.x.X.......", "........X.......", "rock_china", "X.......X......."),
    "solo": ("X.x...x.X.x...x.", "....X.......X...", "ride_bell", "X.x.X.x.X.x.X.x."),
}
SECTIONS = [  # (rhythm guitars, one lead guitar, the other, groove, how many times over)
    (RIFF, None, None, None, 1), (RIFF, None, None, "riff", 2), (VERSE, None, None, "verse", 1),
    (CHORUS, TUNE, None, "chorus", 1), (RIFF, None, None, "riff", 1), (VERSE, LICKS, None, "verse", 1),
    (CHORUS, TUNE, ABOVE, "chorus", 1), (BREAKDOWN, None, None, "breakdown", 2), (DRIVE, SOLO, None, "solo", 1),
    (CHORUS, TUNE, ABOVE, "chorus", 1), (RIFF, None, None, "riff", 2),
]


def score(build):
    piece = Piece(bpm=140, bars=89, reverb_time=1.1, drive=2.8)
    kit = percussion(build)
    strings = [pitched(build, "electric guitar") for _ in range(2)]
    strings[1].turn = 1  # each guitarist plays another take
    rhythm = [piece.track(f"rhythm {side}", strings[i], gain=-7, pan=pan, reverb=0.06, loose=0.006, effect=amp(5))
              for i, (side, pan) in enumerate((("left", -0.85), ("right", 0.85)))]
    choked = [piece.track(f"choked {side}", strings[i], gain=-6, pan=pan, reverb=0.03, loose=0.004,
                          effect=amp(6, treble=3200, tight=90))
              for i, (side, pan) in enumerate((("left", -0.85), ("right", 0.85)))]
    ring = chain(amp(7, treble=5200, tight=200), echo(60 / 140 * 0.75, level=0.25))
    leads = [piece.track(name, pitched(build, "electric guitar"), gain=gain, pan=pan, reverb=0.25, loose=0.006, effect=ring)
             for name, pan, gain in (("lead", 0.1, -4), ("second lead", -0.3, -7.5))]
    bass = piece.track("bass", pitched(build, "electric bass"), gain=-5, reverb=0.02, lowpass=2600, loose=0.005,
                       effect=amp(1.1, treble=2800, tight=35))
    kick = piece.track("kick", kit, gain=-3.5, reverb=0.03, loose=0.003)
    snare = piece.track("snare", kit, gain=-5, reverb=0.12, loose=0.004)
    room = piece.track("snare room", kit, gain=-8, reverb=0.3, loose=0.004)
    metal = piece.track("cymbals", kit, gain=-8.5, pan=-0.2, reverb=0.1, highpass=300, loose=0.005)
    toms = piece.track("toms", kit, gain=-7, reverb=0.15, loose=0.004)

    def riff(bar, phrase, with_bass):
        beat = 1.0
        for token in phrase.split():
            name, beats = token.split(":")
            beats = float(beats)
            muted, chord = name[0] == ".", POWER[name.lstrip(".") or "E"].split()
            for player in (0, 1):
                if muted:
                    choked[player].chord(bar, beat, " ".join(chord[:2]), 0.16, 0.85, strum=0.002)
                else:
                    rhythm[player].chord(bar, beat, " ".join(chord), beats * 0.94, 0.9, strum=0.004)
            if with_bass:
                bass.note(bar, beat, midi(chord[0]) - 12, beats * (0.6 if muted else 0.95), 0.75 if muted else 0.9)
            beat += beats

    def fill(bar):
        snare.beat(bar, "rock_snare", "........XxX.....", 0.85)
        for sound, steps in (("tom_high", "...........xX..."), ("tom_mid", ".............xX."), ("tom_low", "...............X")):
            toms.beat(bar, sound, steps, 0.9)

    bar = 1
    for guitars, lead, second, groove, times in SECTIONS:
        phrases = guitars.split("|") * times
        for i, phrase in enumerate(phrases):
            riff(bar, phrase, groove is not None)
            for player, tune in zip(leads, (lead, second)):
                if tune:
                    player.line(bar, tune.split("|")[i], 0.85, legato=1.04)
            last = i == len(phrases) - 1
            if groove:
                low, back, cymbal, steps = GROOVES[groove]
                kick.beat(bar, "rock_kick", low[:8] + "X......." if last else low, 0.95)
                if last:
                    fill(bar)
                    back = back[:8] + "........"
                snare.beat(bar, "rock_snare", back, 0.95)
                room.beat(bar, "rock_snare_room", back, 0.95)
                metal.beat(bar, cymbal, steps[:8] + "........" if last else steps, 0.72, ring=0.5 if "hat" in cymbal else 4)
                if i % 4 == 0:
                    metal.note(bar, 1, "rock_crash", 12, 0.95)
            else:
                metal.beat(bar, "rock_hat", "X...X...X...X...", 0.6)
                if last:
                    fill(bar)
            bar += 1

    riff(bar, "E:12", True)
    leads[0].note(bar, 1, "E5", 12, 0.8)
    kick.note(bar, 1, "rock_kick", 1, 1)
    snare.note(bar, 1, "rock_snare", 1, 1)
    metal.note(bar, 1, "rock_crash", 12, 1)
    return piece
