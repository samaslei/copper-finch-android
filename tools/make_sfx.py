"""Writes the app's short sounds to app/src/main/res/raw as 16-bit mono WAV.

Run from the repo root: python tools/make_sfx.py
Each sound is a few tones: (frequency Hz, start s, length s, wave, level, glide-to Hz or None).
They match the approved motion and sound demo.
"""
import math
import struct
import wave
from pathlib import Path

RATE = 22050
OUT = Path(__file__).resolve().parent.parent / "app/src/main/res/raw"

SOUNDS = {
    "sfx_tick": [(1320, 0, 0.06, "sine", 0.9, None), (1760, 0.05, 0.07, "sine", 0.75, None)],
    "sfx_save": [(660, 0, 0.12, "triangle", 0.9, None), (880, 0.09, 0.16, "triangle", 0.8, None)],
    "sfx_start": [(392, 0, 0.32, "sine", 0.9, 587)],
    "sfx_chime": [(f, i * 0.16, 0.7, "sine", 0.7, None) for i, f in enumerate([784, 988, 1175])],
    "sfx_finish": [(f, i * 0.09, 0.35, "triangle", 0.75, None) for i, f in enumerate([523, 659, 784, 1047])],
    "sfx_error": [(196, 0, 0.09, "square", 0.35, None), (185, 0.12, 0.1, "square", 0.35, None)],
    "sfx_blip": [(880, 0, 0.08, "sine", 0.8, None)],
}


def wave_at(kind, phase):
    s = math.sin(phase)
    if kind == "sine":
        return s
    if kind == "square":
        return 1.0 if s >= 0 else -1.0
    return 2 / math.pi * math.asin(s)  # triangle


def render(tones):
    length = max(start + dur for _, start, dur, *_ in tones) + 0.03
    buf = [0.0] * int(length * RATE)
    for freq, start, dur, kind, level, glide in tones:
        phase = 0.0
        first = int(start * RATE)
        for n in range(int(dur * RATE)):
            t = n / RATE
            f = freq * (glide / freq) ** (t / dur) if glide else freq
            phase += 2 * math.pi * f / RATE
            # 8 ms rise, then an exponential fall to silence, like the demo's gain ramps.
            env = min(1.0, t / 0.008) * math.exp(-6.9 * t / dur)
            buf[first + n] += level * env * wave_at(kind, phase)
    peak = max(1e-9, max(abs(v) for v in buf))
    scale = 0.5 / peak
    return b"".join(struct.pack("<h", int(v * scale * 32767)) for v in buf)


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    for name, tones in SOUNDS.items():
        with wave.open(str(OUT / f"{name}.wav"), "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(RATE)
            w.writeframes(render(tones))
        print(name, (OUT / f"{name}.wav").stat().st_size, "bytes")
