#!/usr/bin/env python3
"""Generate TraceSpace's original short UI commit cue (CC0 / public domain).

The cue is a ~0.14 s two-tone soft blip (E6 -> A6) synthesized with the Python
standard library only (``wave`` + ``math`` + ``struct``). It is deliberately
short and quiet so it pairs with the <= 20 ms pinch-commit haptic and never
plays on hover or slider drag.

Usage:
    python3 -I tools/gen_commit_cue.py [output.wav]

The default output is ``app/src/main/assets/audio/spatial_commit_cue.wav``
relative to the repository root (this script lives in ``tools/``).

The generated sound is an original work of the TraceSpace project and is
dedicated to the public domain under CC0 1.0 Universal
(https://creativecommons.org/publicdomain/zero/1.0/). No third-party audio is
embedded.
"""

from __future__ import annotations

import math
import os
import struct
import sys
import wave

SAMPLE_RATE = 48_000
# Two ascending soft tones: (frequency Hz, start seconds, duration seconds, gain)
TONES = (
    (1318.51, 0.000, 0.060, 0.32),  # E6
    (1760.00, 0.052, 0.095, 0.30),  # A6
)
FADE_IN_SECONDS = 0.004


def render_samples() -> list[int]:
    total_duration = max(start + duration for _, start, duration, _ in TONES)
    total_samples = int(round(total_duration * SAMPLE_RATE))
    samples = [0.0] * total_samples

    for freq, start, duration, gain in TONES:
        start_index = int(round(start * SAMPLE_RATE))
        count = int(round(duration * SAMPLE_RATE))
        for i in range(count):
            t = i / SAMPLE_RATE
            # Exponential decay with a short attack avoids clicks.
            attack = min(1.0, (i / SAMPLE_RATE) / FADE_IN_SECONDS)
            decay = math.exp(-3.2 * (t / duration))
            envelope = attack * decay
            # A touch of the second harmonic makes the blip audible on small
            # headset speakers without adding harshness.
            wave_value = (
                math.sin(2.0 * math.pi * freq * t)
                + 0.18 * math.sin(2.0 * math.pi * 2.0 * freq * t)
            ) / 1.18
            index = start_index + i
            if index < total_samples:
                samples[index] += gain * envelope * wave_value

    # Soft clip and convert to 16-bit PCM.
    pcm: list[int] = []
    for sample in samples:
        clamped = max(-1.0, min(1.0, sample))
        pcm.append(int(round(clamped * 32_767)))
    return pcm


def write_wav(path: str) -> None:
    pcm = render_samples()
    os.makedirs(os.path.dirname(os.path.abspath(path)), exist_ok=True)
    with wave.open(path, "wb") as wav_file:
        wav_file.setnchannels(1)
        wav_file.setsampwidth(2)
        wav_file.setframerate(SAMPLE_RATE)
        wav_file.writeframes(b"".join(struct.pack("<h", sample) for sample in pcm))


def default_output() -> str:
    script_dir = os.path.dirname(os.path.abspath(__file__))
    repo_root = os.path.dirname(script_dir)
    return os.path.join(
        repo_root, "app", "src", "main", "assets", "audio", "spatial_commit_cue.wav"
    )


def main(argv: list[str]) -> int:
    output = argv[1] if len(argv) > 1 else default_output()
    write_wav(output)
    print(f"wrote {output} ({SAMPLE_RATE} Hz mono 16-bit, "
          f"{len(render_samples()) / SAMPLE_RATE:.3f}s)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))
