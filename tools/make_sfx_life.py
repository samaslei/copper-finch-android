"""Writes the sounds added in the sound and motion pass to app/src/main/res/raw.

Run from the repo root: python tools/make_sfx_life.py
These are the exact sounds from the approved life demo: soft bells, a wooden tap,
sweeps for sheets and a noise swish for deleting.
"""
import math
import random
import struct
import wave
from pathlib import Path

RATE = 44100
OUT = Path(__file__).resolve().parent.parent / "app/src/main/res/raw"
random.seed(4)


def write(name, samples, vol=0.5):
    peak = max(1e-9, max(abs(s) for s in samples))
    with wave.open(str(OUT / f"{name}.wav"), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes(b"".join(struct.pack("<h", int(max(-1, min(1, s / peak * vol)) * 32767)) for s in samples))


def env(t, a, d):
    return min(1, t / a) * math.exp(-t / d) if a > 0 else math.exp(-t / d)


def bell(f, t, d=0.25):
    return sum(math.sin(2 * math.pi * f * k * t) / k ** 1.6 for k in (1, 2, 3.01)) * env(t, 0.004, d)


def n(s):
    return int(RATE * s)


def sweep(f0, f1, dur):
    out, ph = [], 0.0
    for i in range(n(dur)):
        t = i / RATE
        ph += 2 * math.pi * (f0 + (f1 - f0) * t / dur) / RATE
        out.append(math.sin(ph) * env(t, 0.006, dur / 3))
    return out


if __name__ == "__main__":
    write("sfx_tap", [(math.sin(2 * math.pi * 1600 * i / RATE) * 0.6 + random.uniform(-1, 1) * 0.4) * env(i / RATE, 0.0008, 0.012) for i in range(n(0.05))], 0.35)
    write("sfx_open", sweep(420, 880, 0.14), 0.4)
    write("sfx_close", sweep(760, 380, 0.12), 0.32)
    write("sfx_undo", [bell(659, i / RATE, 0.08) for i in range(n(0.09))] + [bell(494, i / RATE, 0.12) for i in range(n(0.16))], 0.4)
    write("sfx_synced", [bell(784, i / RATE, 0.1) * 0.8 for i in range(n(0.1))] + [bell(1175, i / RATE, 0.3) for i in range(n(0.45))], 0.38)
    write("sfx_delete", [random.uniform(-1, 1) * env(i / RATE, 0.01, 0.06) * (0.5 + 0.5 * math.sin(2 * math.pi * (900 - 3000 * i / RATE) * i / RATE)) for i in range(n(0.2))], 0.35)
    write("sfx_intro", [bell(523, i / RATE, 0.5) + 0.5 * bell(784, max(0, i / RATE - 0.07), 0.45) * (i / RATE > 0.07) for i in range(n(0.9))], 0.3)
