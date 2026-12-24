"""War Table: drums alone, and no tune at all. Giant drums, toms, log drums, claps and an anvil that answer each other,
fall silent and come back in more numbers. 118 bpm."""
from effects import scoop
from engine import Piece
from instruments import percussion

# Patterns of a bar in sixteenths, for each player.
GIANT = ["X.....x.X..x....", "X.....x.X..x..x."]
DEEP = ["X.........X.....", "X.........X.X..."]
STICKS = ["x.oox.oox.oox.oo", "x.oox.ooX.X.xoxo"]
TOMS = ["....x.......x.x.", "..x...x...x.X.X."]
LOGS_LOW = ["x..x..x...x.x...", "x..x..x.x...x.x."]
LOGS_HIGH = [".xx.xx.xxx.x.xxx", ".xx.xx.x.xxx.x.x"]
CLAPS = ["....X.......X...", "....X.......X.X."]
MARCH = ["ooooXoooooooXooo", "ooXoooXoooXoXXXX"]
ANVIL = ["....x..x....x...", "..x..x..x..x..x."]
THREES = "X..x..X..x..X..x ..X..x..X..x..X.. x..X..x..X..x..X"  # three bars of threes across the beat
CALL = ["X.X.XX.X........", "X..X..X.X......."]
SECTIONS = [  # (bars, who plays, how hard)
    (4, {"giant", "logs"}, 0.75),
    (4, {"giant", "deep", "logs", "sticks"}, 0.75),
    (8, {"giant", "deep", "logs", "sticks", "claps"}, 0.75),
    (8, {"call"}, 0.85),
    (8, {"giant", "deep", "sticks", "toms", "march", "claps"}, 0.85),
    (6, {"threes", "logs", "claps"}, 0.75),
    (2, {"roll"}, 0.7),
    (8, {"giant", "deep", "sticks", "toms", "march", "anvil", "claps", "logs"}, 0.9),
    (4, {"logs", "claps", "deep"}, 0.75),
    (6, {"threes", "deep", "sticks", "anvil"}, 0.85),
    (2, {"roll"}, 0.8),
    (8, {"giant", "deep", "sticks", "toms", "march", "anvil", "claps", "logs", "double"}, 1.0),
]


def score(build):
    bars = sum(section[0] for section in SECTIONS) + 1
    piece = Piece(bpm=118, bars=bars, reverb_time=2.2, drive=3.5)
    kit = percussion(build)

    def player(name, gain, pan=0.0, reverb=0.25, **mix):
        return piece.track(name, kit, gain=gain, pan=pan, reverb=reverb, **{"loose": 0.007, **mix})

    giant, mallet = player("giant hand", -5, -0.25, effect=scoop((90, 380), 0.85)), player("giant mallet", -3, 0.25, effect=scoop((90, 380), 0.85))
    deep = player("great drum", -6, 0, 0.3)
    sticks = player("giant sticks", 4, 0.5, 0.2, effect=scoop((100, 350), 0.7))
    high, mid, low = player("tom high", -3, -0.6), player("tom mid", -5, 0.1, effect=scoop((100, 320), 0.8)), player("tom low", -5, 0.6, effect=scoop((90, 280), 0.8))
    logs = player("log drums", 2, -0.45, 0.25, highpass=350)
    claps = player("claps", -8, 0.2, 0.35, loose=0.012)
    march = player("march snare", 1, -0.15, 0.3)
    anvil = player("anvil", -6, 0.55, 0.4)
    metal = player("cymbals", -8, 0, 0.35)
    gong = player("gong", -9, 0, 0.3)

    gong.note(1, 1, "gong", 16, 0.8)
    bar = 1
    for count, players, force in SECTIONS:
        for i in range(count):
            turn, last = i % 2, i == count - 1
            if "giant" in players:
                giant.beat(bar, "giant_hand", GIANT[turn], force)
                mallet.beat(bar, "giant_mallet", GIANT[turn], force)
            if "deep" in players:
                deep.beat(bar, "great_drum", DEEP[turn], force)
            if "sticks" in players:
                sticks.beat(bar, "giant_stick", STICKS[turn], force * 0.9)
            if "toms" in players:
                mid.beat(bar, "tom_mid", TOMS[turn], force)
                low.beat(bar, "tom_low", TOMS[turn][::-1] if last else "X.......x.......", force)
                if last:
                    high.beat(bar, "tom_high", "........xXxXxXxX", force)
            if "logs" in players:
                logs.beat(bar, "slit_low", LOGS_LOW[turn], force)
                logs.beat(bar, "slit_high", LOGS_HIGH[turn], force * 0.75)
            if "claps" in players:
                claps.beat(bar, "clap", CLAPS[turn], force)
            if "march" in players:
                march.beat(bar, "march_snare", MARCH[last], force * 0.85)
            if "anvil" in players:
                anvil.beat(bar, "anvil", ANVIL[turn], force * 0.8)
            if "double" in players:
                high.beat(bar, "tom_high", "xoxoxoxoxoxoxoxo", force * 0.7)
            if "threes" in players:  # threes over the four that the others keep
                third = THREES.replace(" ", "")[(i % 3) * 16:][:16]
                giant.beat(bar, "giant_hand", third, force)
                mallet.beat(bar, "giant_mallet", third, force)
                low.beat(bar, "tom_low", "X...X...X...X...", force * 0.8)
            if "call" in players:  # one drum calls, and in the next half bar all of them answer
                call = CALL[turn]
                giant.beat(bar, "giant_hand", call, force)
                mallet.beat(bar, "giant_mallet", call, force)
                answer = call[8:] + call[:8]
                for drum, sound in ((high, "tom_high"), (mid, "tom_mid"), (low, "tom_low")):
                    drum.beat(bar, sound, answer, force)
                claps.beat(bar, "clap", answer, force * 0.8)
                if i >= 4:
                    march.beat(bar, "march_snare", "oooooooooooooooo", 0.4 + 0.1 * i)
            if "roll" in players:  # everyone starts from nothing and swells into the next part
                for step in range(16):
                    swell = (0.3 + 0.7 * (i * 16 + step) / 32) * force
                    for drum, sound in ((giant, "giant_hand"), (mid, "tom_mid"), (low, "tom_low")):
                        drum.note(bar, 1 + step / 4, sound, 0.25, swell)
                    march.note(bar, 1 + step / 4, "march_snare", 0.25, swell)
                if last:
                    metal.swell(bar + 1, 0.8)
            if i == 0 and force > 0.8 and "call" not in players:
                metal.note(bar, 1, "cymbals", 12, force * 0.8)
            bar += 1

    for drum, sound in ((giant, "giant_hand"), (mallet, "giant_mallet"), (deep, "great_drum"), (low, "tom_low")):
        for beat in (1, 1.75, 2.5):
            drum.note(bar, beat, sound, 1, 1)
    gong.note(bar, 2.5, "gong", 10, 0.9)
    return piece
