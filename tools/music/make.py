"""Render the app's background music from the scores in pieces/.

    python3 tools/music/make.py <out folder> <build folder> [piece ...]

Writes music_<piece>.ogg (Opus, 64 kbps) into the out folder. Everything else it makes goes in the build
folder: a venv with numpy, scipy and soundfile, and about 400 MB of instrument recordings, fetched on the
first run from VCSL (github.com/sgossner/VCSL) and VSCO 2 Community Edition (github.com/sgossner/VSCO-2-CE),
both by Versilian Studios and both CC0. Needs python3 and ffmpeg.

To change the music, edit a score in pieces/ and run this again.
"""
import importlib
import json
import os
import re
import subprocess
import sys
import urllib.parse
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from fnmatch import fnmatch
from pathlib import Path

HERE = Path(__file__).resolve().parent
RAW = "https://raw.githubusercontent.com/sgossner/{}/master/{}"
TREE = "https://api.github.com/repos/sgossner/{}/git/trees/master?recursive=1"


def get(url):
    return urllib.request.urlopen(url, timeout=120).read()


def fetch(samples, pitched, percussion):
    """Download the recordings the instruments name, skipping any already here."""
    def wanted(path):
        folder, _, name = path.rpartition("/")
        return (any(folder == f and re.fullmatch(files, name) for f, files, _ in pitched.values())
                or any(fnmatch(path, pattern) for pattern in percussion.values()))

    def download(job):
        repo, path, size = job
        target = samples / repo / path
        if not (target.exists() and target.stat().st_size == size):
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(get(RAW.format(repo, urllib.parse.quote(path))))

    for repo in ("VCSL", "VSCO-2-CE"):
        tree = json.loads(get(TREE.format(repo)))["tree"]
        jobs = [(repo, entry["path"], entry["size"]) for entry in tree if wanted(f"{repo}/{entry['path']}")]
        with ThreadPoolExecutor(12) as pool:
            list(pool.map(download, jobs))


def main(out, build, *pieces):
    out, build = Path(out).resolve(), Path(build).resolve()
    if Path(sys.prefix).resolve() != build / "venv":  # run again inside the build folder's own environment
        python = build / "venv/bin/python"
        if not python.exists():
            subprocess.run([sys.executable, "-m", "venv", build / "venv"], check=True)
            subprocess.run([python, "-m", "pip", "install", "--quiet", "numpy", "scipy", "soundfile"], check=True)
        # -I: the fetched files are data, and nothing beside them may be run as code. -B: no bytecode beside the source.
        os.execv(python, [*map(str, (python, "-I", "-B", __file__, out, build)), *pieces])

    sys.path.insert(0, str(HERE))  # -I leaves this folder off the path
    import soundfile as sf
    from engine import SR, render
    from instruments import PERCUSSION, PITCHED
    from tune import pitch_table

    pitches = build / "pitch.json"
    # instruments.py names the recordings, so a change to it may call for others to be fetched and measured
    if not pitches.exists() or pitches.stat().st_mtime < (HERE / "instruments.py").stat().st_mtime:
        fetch(build / "samples", PITCHED, PERCUSSION)
        table = pitch_table(build / "samples", [folder for folder, _, _ in PITCHED.values()])
        pitches.write_text(json.dumps(table, indent=1))
    out.mkdir(parents=True, exist_ok=True)
    for name in pieces or sorted(path.stem for path in (HERE / "pieces").glob("*.py")):
        wav = build / f"{name}.wav"
        sf.write(wav, render(importlib.import_module(f"pieces.{name}").score(build)), SR, subtype="PCM_24")
        # -bitexact: the same master always gives the same file, so an unchanged piece shows no diff
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", wav, "-c:a", "libopus", "-b:a", "64k", "-bitexact",
                        out / f"music_{name}.ogg"], check=True)
        print(f"music_{name}.ogg")


if __name__ == "__main__":
    main(*sys.argv[1:])
