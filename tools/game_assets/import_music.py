"""Import licensed music for Journey to Fitness.

Usage:
    python3 tools/game_assets/import_music.py <folder-with-downloaded-mp3s>

Matches each file to an entry in app/src/main/assets/game/music/tracks.json by the Pixabay track
number in its file name (e.g. "...-158301.mp3") or by a fuzzy title match, then:
  * decodes it and trims leading/trailing silence (MP3 encoder padding is what causes loop gaps),
  * normalises loudness to about -16 LUFS so tracks and sound effects sit at the same level,
  * applies a 15 ms fade at both ends so the loop point never clicks,
  * encodes OGG Vorbis 44.1 kHz stereo (gapless looping on Android, unlike MP3).
Only tracks listed in tracks.json (licence verified) are imported; anything else is skipped.
"""
import json
import os
import re
import subprocess
import sys

ROOT = os.path.join(os.path.dirname(__file__), "..", "..")
ASSETS = os.path.join(ROOT, "app", "src", "main", "assets", "game")


def norm(s):
    return re.sub(r"[^a-z0-9]", "", s.lower())


def match(fname, tracks):
    m = re.search(r"(\d{5,7})", fname)
    for t in tracks:
        tid = re.search(r"-(\d+)/?$", t["source"]).group(1)
        if m and m.group(1) == tid:
            return t
    n = norm(fname)
    for t in tracks:
        if norm(t["title"])[:18] in n or norm(t["id"]) in n:
            return t
    return None


def duration(path):
    return float(subprocess.check_output(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", path]).decode().strip())


def convert(src, dst):
    tmp = dst + ".tmp.wav"
    trim = ("silenceremove=start_periods=1:start_threshold=-55dB:start_silence=0.02,"
            "areverse,silenceremove=start_periods=1:start_threshold=-55dB:start_silence=0.02,areverse,"
            "loudnorm=I=-16:TP=-1.5:LRA=11")
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", src, "-vn", "-af", trim, "-ar", "44100", "-ac", "2", tmp], check=True)
    d = duration(tmp)
    fades = f"afade=t=in:d=0.015,afade=t=out:st={d - 0.015:.4f}:d=0.015"
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", tmp, "-af", fades, "-c:a", "libvorbis", "-q:a", "4", dst], check=True)
    os.remove(tmp)


def main():
    if len(sys.argv) < 2:
        print(__doc__); sys.exit(1)
    tracks = json.load(open(os.path.join(ASSETS, "music", "tracks.json")))
    done = set()
    for f in sorted(os.listdir(sys.argv[1])):
        if not f.lower().endswith((".mp3", ".wav", ".ogg", ".m4a")):
            continue
        t = match(f, tracks)
        if t is None:
            print(f"SKIP (not a licence-verified track): {f}"); continue
        dst = os.path.join(ASSETS, t["file"])
        convert(os.path.join(sys.argv[1], f), dst)
        done.add(t["id"])
        print(f"OK  {t['title']} -> {t['file']} ({os.path.getsize(dst) // 1024} KB)")
    missing = [t["title"] for t in tracks if t["id"] not in done and not os.path.exists(os.path.join(ASSETS, t["file"]))]
    if missing:
        print("Not imported yet (the game falls back to its built-in loops):", ", ".join(missing))


if __name__ == "__main__":
    main()
