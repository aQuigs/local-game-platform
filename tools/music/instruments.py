"""The recorded instruments the pieces play, and which recordings of each to fetch, by the library in make.py."""
from engine import Sampler

ZITHERS = "VCSL/Chordophones/Zithers/"
STRUCK = "VCSL/Idiophones/Struck Idiophones/"
DRUMS = "VCSL/Membranophones/Struck Membranophones/"
STRINGS = "VSCO-2-CE/Strings/"
BRASS = "VSCO-2-CE/Brass/"
KIT = "drums/Samples/"
GIANT = "VSCO-2-CE/VSCO 1 Percussion/drums/other/ethnic/giant/"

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
    "violins short": (STRINGS + "Violin Section/Spic", r".*\.wav", dict(slow=True, layer=r"_v(\d)", release=0.15, ring=2)),
    "violas short": (STRINGS + "Viola Section/spic", r".*\.wav", dict(slow=True, layer=r"_v(\d)", release=0.15, ring=2)),
    "cellos short": (STRINGS + "Cello Section/spic", r".*\.wav", dict(slow=True, layer=r"_v(\d)", release=0.15, ring=2)),
    "basses short": (STRINGS + "Solo Contrabass/Spic", r".*_v[13]_.*\.wav", dict(slow=True, layer=r"_v(\d)", release=0.2, ring=2)),
    "violins": (STRINGS + "Violin Section/susVib", r".*_v2\.wav", dict(slow=True, attack=0.03, release=0.25, ring=7)),
    "violins trembling": (STRINGS + "Violin Section/Trem", r".*_v2\.wav", dict(slow=True, attack=0.03, release=0.3, ring=7)),
    "cellos trembling": (STRINGS + "Cello Section/trem", r".*_v2_.*\.wav", dict(slow=True, attack=0.03, release=0.3, ring=7)),
    "horn": (BRASS + "F Horn/sus", r".*_v[123]_.*\.wav", dict(slow=True, layer=r"_v(\d)", attack=0.01, release=0.2, ring=6)),
    "trombone short": (BRASS + "Tenor Trombone/stac", r".*_v[34]_.*\.wav", dict(slow=True, layer=r"_v(\d)", release=0.12, ring=2)),
    "trumpet": (BRASS + "Trumpet/sus", r".*_v3_.*\.wav", dict(slow=True, attack=0.01, release=0.15, ring=6)),
    "organ": ("VCSL/Aerophones/Edge-blown Aerophones/Pipe Organ/Loud", r".*\.wav", dict(slow=True, attack=0.012, release=0.14, ring=9)),
    "organ pedals": ("VCSL/Aerophones/Edge-blown Aerophones/Pipe Organ/Loud Pedal", r".*\.wav",
                     dict(slow=True, attack=0.012, release=0.18, ring=9)),
    "harpsichord": ("VCSL/Chordophones/Zithers/Harpsichord, Italian/Sustains/stop1", r".*\.wav", dict(release=0.12, ring=5)),
    "timpani": ("timpani/samples", r".*\.flac", dict(release=0.8, ring=4)),
    "electric guitar": ("guitar/samples/bridge", r"[A-G]#?[2-5]_s\d_0[1-4]\.wav", dict(release=0.06, ring=8)),
    "electric bass": ("bass/sustain", r".*_ff_rr[12]\.wav", dict(release=0.06, ring=6)),
    "synth bass": ("synthbass/samples", r".*\.flac", dict(attack=0.001, release=0.03, ring=2)),
    "synth brass": ("synthbrass/samples", r".*\.flac", dict(attack=0.004, release=0.25, ring=5)),
    "synth strings": ("synthstrings/samples", r".*\.flac", dict(attack=0.05, release=0.6, ring=8)),
    "synth lead": ("synthlead/samples", r".*\.flac", dict(attack=0.002, release=0.12, ring=4)),
}
PERCUSSION = {  # sound: its takes, as a glob
    "shaker_down": STRUCK + "Shaker, Small/Mid_ShakerLowFaster_Down_rr*.wav",
    "shaker_up": STRUCK + "Shaker, Small/Mid_ShakerLowFaster_Up_rr*.wav",
    "hat": STRUCK + "Hi-Hat Cymbal/HiHat_HitC_v1_rr*.wav",
    "rim": DRUMS + "Snare Drum, Modern 1/Snare2_stick_v1_rr*.wav",
    "snare": DRUMS + "Snare Drum, Modern 1/Snare2_HitSN_v3_rr*.wav",
    "kick": DRUMS + "Bass Drum 1/BDrumNew_hit_v2_rr*.wav",
    "rock_kick": KIT + "kick_24/kick/kick/k_vl1[23]_rr*.flac",
    "rock_snare": KIT + "snare_14/rimshot/top/sn_rims_vl6_rr*.flac",
    "rock_snare_room": KIT + "snare_14/rimshot/oh/sn_rims_vl6_rr*.flac",
    "rock_hat": KIT + "hihat_14/cl/oh/ht_cl_vl6_rr*.flac",
    "rock_hat_half": KIT + "hihat_14/ho/oh/ht_ho_vl4_rr*.flac",
    "rock_crash": KIT + "crash_17/cr/oh/cr_vl5_rr*.flac",
    "rock_china": KIT + "china_18/cn/oh/cn_vl4_rr*.flac",
    "ride_bell": KIT + "ride_22/bl/oh/rd_bl_vl3_rr*.flac",
    "tom_high": KIT + "tom_14/center/oh/t14_vl6_rr*.flac",
    "tom_mid": KIT + "tom_18/center/oh/t18_vl8_rr*.flac",
    "tom_low": KIT + "tom_22/center/oh/t22_vl7_rr*.flac",
    "giant_stick": GIANT + "sticks/EthnicLargeSticks_hit_f_*.wav",
    "giant_mallet": GIANT + "mallet/EthnicLargeMallet_hit_ff_*.wav",
    "giant_hand": GIANT + "hand/EthnicLargeHand_hit_f_*.wav",
    "great_drum": DRUMS + "Bass Drum 2/bassdrum_hit_f*.wav",
    "march_snare": DRUMS + "Snare Drum, Rope Tension/Low/RopeSnare_low_sn_Main_vl3_rr*.wav",
    "anvil": STRUCK + "Anvil/Anvil_Hit1_v3_rr*.wav",
    "slit_low": "VSCO-2-CE/Percussion/LogDrumLo_MedM_v3_rr*.wav",
    "slit_high": "VSCO-2-CE/Percussion/LogDrumHi_MedM_v3_rr*.wav",
    "clap": STRUCK + "Claps/Clap_rr*.wav",
    "woodblock": STRUCK + "Woodblock/wood_click_f_rr*.wav",
    "cymbals": STRUCK + "Clash Cymbals 1/cymbal_crash1_ff*.wav",
    "cymbal_swell": STRUCK + "Suspended Cymbal 1/susCymb1_cresc_2s.wav",
    "gong": STRUCK + "Gong 1/gong_f.wav",
    "synth_kick": "synthdrums/samples/Kick06.flac",
    "synth_snare": "synthdrums/samples/Snare14.flac",
    "synth_clap": "synthdrums/samples/Clap01.flac",
    "synth_hat": "synthdrums/samples/ClosedHiHat01-01.flac",
    "synth_hat_open": "synthdrums/samples/OpenHiHat02-01.flac",
    "synth_cymbal": "synthdrums/samples/Cymbal01-01.flac",
    "synth_tom_high": "synthdrums/samples/HighTom02-*.flac",
    "synth_tom_mid": "synthdrums/samples/MidTom02-*.flac",
    "synth_tom_low": "synthdrums/samples/LowTom02-*.flac",
    "bongo_low": DRUMS + "Bongos/BongoL_HitMuted2_v1_rr*.wav",
    "bongo_high": DRUMS + "Bongos/BongoH_HitMuted1_v1_rr*.wav",
}


def pitched(build, name):
    folder, _, playing = PITCHED[name]
    return Sampler(build, folder, **playing)


def percussion(build):
    return Sampler(build, sounds=PERCUSSION, attack=0.001, release=0.05)
