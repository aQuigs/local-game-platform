"""The recorded instruments the pieces play, and which recordings of each to fetch."""
from engine import Sampler

ZITHERS = "VCSL/Chordophones/Zithers/"
STRUCK = "VCSL/Idiophones/Struck Idiophones/"
DRUMS = "VCSL/Membranophones/Struck Membranophones/"

PITCHED = {  # name: (folder, the files in it to fetch, how it is played)
    "grand piano": (ZITHERS + "Grand Piano, Steinway B/Sus",
                    r"JHPiano_Sus_Close_(E1|F#1|G#1|A#1|[A-G]#?[2-6]|C7)_vl2_rr1\.wav",
                    dict(release=0.45, ring=12, tone=3200, as_recorded=True)),
    "upright piano": (ZITHERS + "Upright Piano, Knight/Sustains", r"Player_vl1_rr1_[A-G]#?[1-4]\.wav",
                      dict(release=0.35, ring=6, tone=3000, as_recorded=True)),
    "electric piano": ("VCSL/Electrophones/TX81Z/FM Piano", r"FMPiano_(C|E|G#)[1-5]_vl[12]\.wav",
                       dict(layer=r"_vl(\d)", attack=0.006, release=0.35, ring=6)),
    "harp": ("VCSL/Chordophones/Composite Chordophones/Folk Harp", r".*_v2_RR1\.wav",
             dict(release=0.3, ring=5, tone=6000)),
    "marimba": (STRUCK + "Marimba", r".*_soft_01\.wav", dict(release=0.25, ring=4)),
    "double bass": ("VSCO-2-CE/Strings/Solo Contrabass/Pizz", r".*_v1_.*\.wav",
                    dict(attack=0.004, release=0.18, ring=3)),
}
PERCUSSION = {  # sound: its takes, as a glob
    "shaker_down": STRUCK + "Shaker, Small/Mid_ShakerLowFaster_Down_rr*.wav",
    "shaker_up": STRUCK + "Shaker, Small/Mid_ShakerLowFaster_Up_rr*.wav",
    "hat": STRUCK + "Hi-Hat Cymbal/HiHat_HitC_v1_rr*.wav",
    "rim": DRUMS + "Snare Drum, Modern 1/Snare2_stick_v1_rr*.wav",
    "snare": DRUMS + "Snare Drum, Modern 1/Snare2_HitSN_v3_rr*.wav",
    "kick": DRUMS + "Bass Drum 1/BDrumNew_hit_v2_rr*.wav",
    "bongo_low": DRUMS + "Bongos/BongoL_HitMuted2_v1_rr*.wav",
    "bongo_high": DRUMS + "Bongos/BongoH_HitMuted1_v1_rr*.wav",
}


def pitched(build, name):
    folder, _, playing = PITCHED[name]
    return Sampler(build, folder, **playing)


def percussion(build):
    return Sampler(build, sounds=PERCUSSION, attack=0.001, release=0.05)
