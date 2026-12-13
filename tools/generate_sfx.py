"""Generate 8-bit retro chiptune .wav SFX in app/src/main/res/raw/ using pure Python stdlib."""
import math
import os
import struct
import wave


def write_wav(path: str, samples: list[float], sample_rate: int = 22050):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with wave.open(path, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(sample_rate)
        frames = bytearray()
        for s in samples:
            clamped = max(-0.95, min(0.95, s))
            frames.extend(struct.pack("<h", int(clamped * 32767)))
        wf.writeframes(bytes(frames))


def square_tone(freq: float, duration: float, volume: float = 0.25, duty: float = 0.5, sr: int = 22050) -> list[float]:
    n = int(sr * duration)
    out = []
    for i in range(n):
        t = i / sr
        env = min(1.0, i / (sr * 0.005)) * max(0.0, 1.0 - (i / n) ** 1.4)
        phase = (t * freq) % 1.0
        val = 1.0 if phase < duty else -1.0
        out.append(val * volume * env)
    return out


def slide_tone(f_start: float, f_end: float, duration: float, volume: float = 0.28, sr: int = 22050) -> list[float]:
    n = int(sr * duration)
    out = []
    phase = 0.0
    for i in range(n):
        frac = i / max(1, n - 1)
        freq = f_start + (f_end - f_start) * frac
        phase = (phase + freq / sr) % 1.0
        env = min(1.0, i / (sr * 0.006)) * (1.0 - frac * 0.9)
        val = 1.0 if phase < 0.5 else -1.0
        out.append(val * volume * env)
    return out


def main():
    raw_dir = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "app", "src", "main", "res", "raw")
    write_wav(os.path.join(raw_dir, "sfx_keyclick.wav"), square_tone(920, 0.024, 0.12, 0.35))
    write_wav(os.path.join(raw_dir, "sfx_submit.wav"), square_tone(520, 0.05, 0.22) + square_tone(780, 0.07, 0.22))
    write_wav(os.path.join(raw_dir, "sfx_discover.wav"), square_tone(523.25, 0.06, 0.22) + square_tone(659.25, 0.06, 0.22) + square_tone(783.99, 0.11, 0.25))
    write_wav(os.path.join(raw_dir, "sfx_contradiction.wav"), slide_tone(640, 220, 0.16, 0.30) + square_tone(880, 0.08, 0.25) + slide_tone(580, 190, 0.18, 0.30))
    write_wav(os.path.join(raw_dir, "sfx_deflect_anger.wav"), slide_tone(280, 130, 0.22, 0.32))
    write_wav(os.path.join(raw_dir, "sfx_deflect_shy.wav"), slide_tone(480, 340, 0.14, 0.18))
    write_wav(os.path.join(raw_dir, "sfx_deflect_confuse.wav"), square_tone(392, 0.06, 0.20) + square_tone(415, 0.06, 0.20) + square_tone(370, 0.09, 0.20))
    write_wav(os.path.join(raw_dir, "sfx_deflect_shock.wav"), slide_tone(320, 980, 0.12, 0.28) + square_tone(980, 0.07, 0.22))
    write_wav(os.path.join(raw_dir, "sfx_quiz_pass.wav"), square_tone(523.25, 0.08, 0.24) + square_tone(659.25, 0.08, 0.24) + square_tone(783.99, 0.08, 0.24) + square_tone(1046.5, 0.22, 0.28))
    write_wav(os.path.join(raw_dir, "sfx_quiz_fail.wav"), slide_tone(440, 110, 0.45, 0.30))
    print("SFX_GENERATED_OK")


if __name__ == "__main__":
    main()
