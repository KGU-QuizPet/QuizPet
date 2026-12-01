#!/usr/bin/env python3
"""Generate QuizPet's original four-bar loops using only the Python standard library."""
import array
import math
from pathlib import Path
import sys
import wave

RATE = 22050
OUTPUT = Path(__file__).resolve().parents[1] / "src/main/resources/audio"
# name, tempo, chord roots, minor, original half-beat melody offsets
SCORES = [
    ("menu", 104, [60, 55, 57, 53], False,
     [12, 16, 19, 16, 14, 16, 19, 24, 19, 16, 14, 12, 16, 19, 16, 14]),
    ("study", 78, [60, 57, 53, 55], False,
     [19, -1, 16, -1, 14, -1, 12, -1, 16, -1, 19, -1, 21, 19, 16, -1]),
    ("quiz", 120, [62, 57, 59, 55], False,
     [12, 19, 16, 19, 14, 21, 17, 21, 16, 23, 19, 23, 14, 19, 17, 19]),
    ("result", 100, [65, 60, 62, 58], False,
     [12, 16, 19, -1, 24, -1, 19, 16, 14, 17, 21, -1, 19, 16, 12, -1]),
    ("boss_select", 92, [57, 53, 50, 52], True,
     [12, -1, 19, 15, 14, -1, 19, 14, 12, -1, 15, 19, 14, 12, 11, -1]),
    ("battle", 138, [57, 53, 50, 52], True,
     [12, 19, 12, 15, 14, 19, 14, 17, 15, 22, 19, 15, 14, 19, 11, 14]),
    ("victory", 116, [60, 65, 55, 60], False,
     [12, 16, 19, -1, 24, 24, 23, 19, 21, 17, 19, 16, 19, 16, 12, -1]),
    ("defeat", 72, [57, 53, 50, 52], True,
     [19, -1, 15, -1, 14, -1, 12, -1, 15, -1, 14, -1, 11, -1, 12, -1]),
]


def add_note(samples, midi, start, duration, gain, bell=False):
    frequency = 440 * 2 ** ((midi - 69) / 12)
    first = round(start * RATE)
    count = min(round(duration * RATE), len(samples) - first)
    for i in range(count):
        t = i / RATE
        envelope = min(1, t / .018, (count - 1 - i) / (RATE * .045))
        if bell:
            envelope *= math.exp(-3 * t / duration)
        phase = 2 * math.pi * frequency * t
        tone = math.sin(phase) + .18 * math.sin(2 * phase) + .06 * math.sin(3 * phase)
        samples[first + i] += gain * envelope * tone


def render(name, bpm, roots, minor, melody):
    beat = 60 / bpm
    samples = [0.0] * round(16 * beat * RATE)
    for bar, root in enumerate(roots):
        for interval in [0, 3 if minor else 4, 7]:
            add_note(samples, root + interval, bar * 4 * beat, 4 * beat, .038)
        for step in range(8):
            offset = melody[(bar * 8 + step) % len(melody)]
            if offset >= 0:
                add_note(samples, root + offset, (bar * 4 + step / 2) * beat,
                         beat * (.85 if name in ("study", "defeat") else .45), .10, True)
        for step in range(4):
            add_note(samples, root - 24 + (7 if step % 2 else 0),
                     (bar * 4 + step) * beat, beat * .75, .065)
        if name in ("quiz", "battle"):
            for step in range(8):
                add_note(samples, root + [0, 7, 12, 7][step % 4],
                         (bar * 4 + step / 2) * beat, beat * .22, .033, True)
    assert max(abs(x) for x in samples) < .5, name
    assert abs(samples[0]) < 1e-6 and abs(samples[-1]) < 1e-6, name
    pcm = array.array("h", (round(x * 32767) for x in samples))
    if sys.byteorder != "little":
        pcm.byteswap()
    with wave.open(str(OUTPUT / (name + ".wav")), "wb") as audio:
        audio.setparams((1, 2, RATE, 0, "NONE", "not compressed"))
        audio.writeframes(pcm.tobytes())
    print(f"{name}: {len(samples) / RATE:.2f}s")


if __name__ == "__main__":
    OUTPUT.mkdir(parents=True, exist_ok=True)
    for score in SCORES:
        render(*score)
