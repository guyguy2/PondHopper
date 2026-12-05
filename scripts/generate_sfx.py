#!/usr/bin/env python3
"""
Deterministic 22050 Hz chiptune & arcade DSP generator for Pond Hopper.
Produces:
  - 20 peak-normalized (-0.7 dB) 16-bit mono PCM WAV SFX in app/src/main/assets/sfx/
  - 3 peak-normalized (-6.0 dB) original chiptune music loops in app/src/main/assets/music/
"""

from __future__ import annotations

import os
import wave
import numpy as np
from scipy import signal

SR = 22050
TARGET_SFX_PEAK = 10.0 ** (-0.7 / 20.0)     # ~0.92257 (-0.7 dB)
TARGET_MUSIC_PEAK = 10.0 ** (-6.0 / 20.0)   # ~0.50119 (-6.0 dB)

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SFX_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "sfx")
MUSIC_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "music")


def n_samples(dur_sec: float) -> int:
    return max(1, int(round(dur_sec * SR)))


def t_axis(dur_sec: float) -> np.ndarray:
    return np.arange(n_samples(dur_sec), dtype=np.float64) / SR


def pulse_wave(phase: np.ndarray, duty: float = 0.5) -> np.ndarray:
    frac = (phase / (2.0 * np.pi)) % 1.0
    return np.where(frac < duty, 1.0, -1.0)


def triangle_wave(phase: np.ndarray) -> np.ndarray:
    frac = (phase / (2.0 * np.pi)) % 1.0
    return 4.0 * np.abs(frac - 0.5) - 1.0


def saw_wave(phase: np.ndarray) -> np.ndarray:
    frac = (phase / (2.0 * np.pi)) % 1.0
    return 2.0 * frac - 1.0


def sweep_phase(f0: float, f1: float, dur_sec: float, exp: bool = True) -> np.ndarray:
    t = t_axis(dur_sec)
    u = t / max(dur_sec, 1e-6)
    freq = f0 * ((f1 / max(f0, 1e-3)) ** u) if exp else f0 + (f1 - f0) * u
    return 2.0 * np.pi * np.cumsum(freq) / SR


def lowpass(x: np.ndarray, cutoff_hz: float, order: int = 3) -> np.ndarray:
    nyq = 0.5 * SR
    c = max(30.0, min(cutoff_hz, nyq - 80.0)) / nyq
    sos = signal.butter(order, c, btype="lowpass", output="sos")
    return signal.sosfilt(sos, x)


def bandpass(x: np.ndarray, lo_hz: float, hi_hz: float, order: int = 3) -> np.ndarray:
    nyq = 0.5 * SR
    lo = max(30.0, min(lo_hz, nyq - 200.0)) / nyq
    hi = max(lo + 0.01, min(hi_hz, nyq - 80.0) / nyq)
    sos = signal.butter(order, [lo, hi], btype="bandpass", output="sos")
    return signal.sosfilt(sos, x)


def env_ad(n: int, attack_sec: float = 0.004, decay_curve: float = 2.0) -> np.ndarray:
    a_n = max(1, min(n, int(round(attack_sec * SR))))
    env = np.ones(n, dtype=np.float64)
    env[:a_n] = np.linspace(0.0, 1.0, a_n)
    rem = n - a_n
    if rem > 0:
        u = np.linspace(0.0, 1.0, rem)
        env[a_n:] = (1.0 - u) ** decay_curve
    return env


def place(buf: np.ndarray, src: np.ndarray, start_sec: float, gain: float = 1.0) -> None:
    idx = int(round(start_sec * SR))
    if idx >= len(buf) or idx + len(src) <= 0:
        return
    src_start = max(0, -idx)
    dst_start = max(0, idx)
    count = min(len(src) - src_start, len(buf) - dst_start)
    if count > 0:
        buf[dst_start : dst_start + count] += gain * src[src_start : src_start + count]


def write_wav(path: str, samples: np.ndarray, target_peak: float) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    x = samples.astype(np.float64) - float(np.mean(samples))
    fade_n = min(int(0.003 * SR), len(x) // 4)
    if fade_n > 1:
        x[:fade_n] *= np.linspace(0.0, 1.0, fade_n)
        x[-fade_n:] *= np.linspace(1.0, 0.0, fade_n)
    peak = float(np.max(np.abs(x)))
    if peak > 1e-9:
        x = x * (target_peak / peak)
    pcm = np.clip(np.round(x * 32767.0), -32768, 32767).astype(np.int16)
    with wave.open(path, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SR)
        wf.writeframes(pcm.tobytes())


def note_freq(midi: float) -> float:
    return 440.0 * (2.0 ** ((midi - 69.0) / 12.0))


def synth_tone(freq: float, dur: float, wave_fn, attack: float = 0.005, decay: float = 1.8) -> np.ndarray:
    t = t_axis(dur)
    phase = 2.0 * np.pi * freq * t
    return wave_fn(phase) * env_ad(len(t), attack_sec=attack, decay_curve=decay)


def make_sfx(rng: np.random.Generator) -> dict[str, np.ndarray]:
    sfx: dict[str, np.ndarray] = {}

    # 1. hop: snappy spring ribbit chirp
    dur = 0.11
    ph = sweep_phase(220.0, 640.0, dur)
    sfx["hop"] = (0.65 * pulse_wave(ph, 0.35) + 0.35 * np.sin(ph)) * env_ad(len(ph), 0.003, 2.2)

    # 2. super_hop: bright upward arpeggiated power leap
    dur = 0.24
    buf = np.zeros(int(dur * SR))
    for i, f in enumerate([330.0, 495.0, 660.0, 990.0]):
        place(buf, synth_tone(f, 0.09, lambda p: pulse_wave(p, 0.25), 0.003, 1.8), i * 0.038, 0.7)
    sfx["super_hop"] = buf

    # 3. hop_wood: warm hollow log thock + short frog pip
    dur = 0.12
    t = t_axis(dur)
    wood = np.sin(sweep_phase(240.0, 110.0, dur)) * np.exp(-t / 0.025)
    pip = np.sin(sweep_phase(360.0, 520.0, 0.06)) * env_ad(n_samples(0.06), 0.002, 2.0)
    buf = np.zeros_like(t)
    place(buf, wood, 0.0, 0.9)
    place(buf, pip, 0.015, 0.55)
    sfx["hop_wood"] = buf

    # 4. combo_up: crisp ascending chime
    dur = 0.18
    buf = np.zeros(int(dur * SR))
    for i, f in enumerate([587.3, 880.0]):
        place(buf, synth_tone(f, 0.10, lambda p: pulse_wave(p, 0.5), 0.003, 2.0), i * 0.055, 0.8)
    sfx["combo_up"] = buf

    # 5. splash_drown: filtered water splash noise + descending bubble
    dur = 0.42
    t = t_axis(dur)
    noise = rng.normal(0.0, 1.0, len(t))
    splash = bandpass(noise, 450.0, 2600.0) * np.exp(-t / 0.14)
    plop = np.sin(sweep_phase(520.0, 130.0, 0.22)) * env_ad(n_samples(0.22), 0.004, 1.5)
    buf = splash.copy()
    place(buf, plop, 0.02, 0.7)
    sfx["splash_drown"] = buf

    # 6. road_bonk: cartoon horn + impact thud + comic descending slide
    dur = 0.36
    t = t_axis(dur)
    t_thud = t_axis(0.16)
    t_crunch = t_axis(0.10)
    thud = np.sin(sweep_phase(170.0, 52.0, 0.16)) * np.exp(-t_thud / 0.05)
    slide = pulse_wave(sweep_phase(540.0, 160.0, 0.28), 0.4) * env_ad(len(t_axis(0.28)), 0.005, 1.7)
    crunch = lowpass(rng.normal(0.0, 1.0, len(t_crunch)), 1200.0) * np.exp(-t_crunch / 0.03)
    buf = np.zeros_like(t)
    place(buf, thud, 0.0, 0.9)
    place(buf, crunch, 0.0, 0.6)
    place(buf, slide, 0.04, 0.55)
    sfx["road_bonk"] = buf

    # 7. croc_snap: sharp jaw clack + low bite thump
    dur = 0.22
    t = t_axis(dur)
    t_clack = t_axis(0.07)
    t_bite = t_axis(0.16)
    clack = bandpass(rng.normal(0.0, 1.0, len(t_clack)), 900.0, 4200.0) * np.exp(-t_clack / 0.015)
    bite = saw_wave(sweep_phase(210.0, 75.0, 0.16)) * np.exp(-t_bite / 0.04)
    buf = np.zeros_like(t)
    place(buf, clack, 0.0, 1.0)
    place(buf, bite, 0.01, 0.85)
    sfx["croc_snap"] = buf

    # 8. snake_hiss: crisp sibilant hiss
    dur = 0.32
    t = t_axis(dur)
    hiss = bandpass(rng.normal(0.0, 1.0, len(t)), 2800.0, 7500.0)
    sfx["snake_hiss"] = hiss * env_ad(len(t), 0.02, 1.4)

    # 9. otter_chirp: quick double squeak/chirp
    dur = 0.22
    buf = np.zeros(n_samples(dur))
    c1 = np.sin(sweep_phase(1100.0, 1750.0, 0.07)) * env_ad(n_samples(0.07), 0.004, 1.6)
    c2 = np.sin(sweep_phase(1250.0, 1950.0, 0.08)) * env_ad(n_samples(0.08), 0.004, 1.6)
    place(buf, c1, 0.0, 0.9)
    place(buf, c2, 0.095, 0.9)
    sfx["otter_chirp"] = buf

    # 10. shrub_bump: low woody/leafy bonk
    dur = 0.18
    t = t_axis(dur)
    bump = np.sin(sweep_phase(190.0, 80.0, dur)) * np.exp(-t / 0.05)
    rustle = bandpass(rng.normal(0.0, 1.0, len(t)), 600.0, 2200.0) * np.exp(-t / 0.06)
    sfx["shrub_bump"] = 0.75 * bump + 0.45 * rustle

    # 11. turtle_bubble: rising triple water bloop
    dur = 0.24
    buf = np.zeros(n_samples(dur))
    for i, (f0, f1) in enumerate([(320.0, 620.0), (420.0, 790.0), (520.0, 960.0)]):
        b = np.sin(sweep_phase(f0, f1, 0.055)) * env_ad(n_samples(0.055), 0.003, 1.8)
        place(buf, b, i * 0.062, 0.85)
    sfx["turtle_bubble"] = buf

    # 12. lady_pickup: sweet 3-note romantic chime
    dur = 0.28
    buf = np.zeros(n_samples(dur))
    for i, midi in enumerate([72, 76, 79]):
        place(buf, synth_tone(note_freq(midi), 0.12, lambda p: triangle_wave(p) * 0.6 + np.sin(p) * 0.4, 0.004, 1.8), i * 0.065, 0.8)
    sfx["lady_pickup"] = buf

    # 13. fly_eat: quick buzz + gulping pop
    dur = 0.22
    buf = np.zeros(n_samples(dur))
    buzz = saw_wave(2.0 * np.pi * 165.0 * t_axis(0.08)) * env_ad(n_samples(0.08), 0.005, 1.5)
    gulp = np.sin(sweep_phase(260.0, 740.0, 0.10)) * env_ad(n_samples(0.10), 0.003, 1.8)
    place(buf, buzz, 0.0, 0.45)
    place(buf, gulp, 0.065, 0.9)
    sfx["fly_eat"] = buf

    # 14. dragonfly_get: sparkling arpeggio
    dur = 0.34
    buf = np.zeros(int(dur * SR))
    for i, midi in enumerate([76, 79, 83, 88]):
        place(buf, synth_tone(note_freq(midi), 0.14, lambda p: pulse_wave(p, 0.25), 0.003, 1.9), i * 0.055, 0.75)
    sfx["dragonfly_get"] = buf

    # 15. clock_get: crisp double tick-ding chime
    dur = 0.28
    buf = np.zeros(int(dur * SR))
    place(buf, synth_tone(1046.5, 0.11, np.sin, 0.002, 2.2), 0.0, 0.85)
    place(buf, synth_tone(1318.5, 0.16, np.sin, 0.002, 2.0), 0.075, 0.9)
    sfx["clock_get"] = buf

    # 16. bay_safe: joyful 4-note home bay jingle
    dur = 0.40
    buf = np.zeros(int(dur * SR))
    for i, midi in enumerate([60, 64, 67, 72]):
        place(buf, synth_tone(note_freq(midi), 0.15, lambda p: pulse_wave(p, 0.5) * 0.65 + triangle_wave(p) * 0.35, 0.004, 1.8), i * 0.075, 0.8)
    sfx["bay_safe"] = buf

    # 17. stage_clear: triumphant 16-bit fanfare
    dur = 0.95
    buf = np.zeros(int(dur * SR))
    melody = [(60, 0.00, 0.12), (64, 0.10, 0.12), (67, 0.20, 0.12), (72, 0.30, 0.16), (76, 0.44, 0.14), (79, 0.56, 0.36)]
    for midi, st, d in melody:
        place(buf, synth_tone(note_freq(midi), d, lambda p: pulse_wave(p, 0.25), 0.005, 1.5), st, 0.75)
        place(buf, synth_tone(note_freq(midi - 12), d, triangle_wave, 0.005, 1.5), st, 0.55)
    sfx["stage_clear"] = buf

    # 18. extra_life: classic upbeat 1-UP cascade
    dur = 0.56
    buf = np.zeros(int(dur * SR))
    for i, midi in enumerate([64, 67, 76, 72, 74, 79]):
        place(buf, synth_tone(note_freq(midi), 0.11, lambda p: pulse_wave(p, 0.5), 0.003, 1.8), i * 0.078, 0.8)
    sfx["extra_life"] = buf

    # 19. timer_warn: urgent double beep
    dur = 0.22
    buf = np.zeros(int(dur * SR))
    place(buf, synth_tone(880.0, 0.065, lambda p: pulse_wave(p, 0.5), 0.002, 1.5), 0.0, 0.8)
    place(buf, synth_tone(987.8, 0.075, lambda p: pulse_wave(p, 0.5), 0.002, 1.5), 0.095, 0.85)
    sfx["timer_warn"] = buf

    # 20. ui_click: subtle crisp tactile tick
    dur = 0.055
    sfx["ui_click"] = synth_tone(920.0, dur, lambda p: pulse_wave(p, 0.3), 0.002, 2.8)

    return sfx


def render_chiptune_loop(
    bpm: float,
    steps_per_beat: int,
    lead_seq: list[int | None],
    bass_seq: list[int | None],
    arp_chords: list[tuple[int, int, int]],
    rng: np.random.Generator,
) -> np.ndarray:
    step_sec = 60.0 / bpm / steps_per_beat
    total_steps = len(lead_seq)
    total_sec = total_steps * step_sec
    buf = np.zeros(int(round(total_sec * SR)), dtype=np.float64)

    for i in range(total_steps):
        st = i * step_sec

        lead_midi = lead_seq[i]
        if lead_midi is not None:
            dur = step_sec * 0.92
            tone = synth_tone(note_freq(lead_midi), dur, lambda p: pulse_wave(p, 0.25), 0.005, 1.4)
            place(buf, tone, st, 0.42)

        bass_midi = bass_seq[i]
        if bass_midi is not None:
            dur = step_sec * 0.88
            btone = synth_tone(note_freq(bass_midi), dur, triangle_wave, 0.004, 1.3)
            place(buf, btone, st, 0.48)

        chord = arp_chords[(i // 4) % len(arp_chords)]
        arp_midi = chord[i % 3]
        if i % 2 == 0:
            atone = synth_tone(note_freq(arp_midi), step_sec * 0.75, lambda p: pulse_wave(p, 0.5), 0.004, 2.0)
            place(buf, atone, st, 0.16)

        # Light 16-bit percussion
        if i % 4 == 0:
            kick = np.sin(sweep_phase(135.0, 48.0, 0.07)) * env_ad(len(t_axis(0.07)), 0.002, 2.2)
            place(buf, kick, st, 0.34)
        elif i % 4 == 2:
            t_sn = t_axis(0.05)
            snare = bandpass(rng.normal(0.0, 1.0, len(t_sn)), 1200.0, 5200.0) * env_ad(len(t_sn), 0.002, 2.5)
            place(buf, snare, st, 0.22)
        else:
            t_hat = t_axis(0.025)
            hat = bandpass(rng.normal(0.0, 1.0, len(t_hat)), 4500.0, 8500.0) * env_ad(len(t_hat), 0.001, 2.8)
            place(buf, hat, st, 0.10)

    return lowpass(buf, 7800.0)


def make_music(rng: np.random.Generator) -> dict[str, np.ndarray]:
    # 100% original 16-bit compositions (C major / G major / A minor arcade themes)
    title_lead = [
        72, None, 76, None, 79, 76, 74, None,
        72, None, 74, 76, 79, None, 76, None,
        77, None, 76, 74, 72, None, 69, None,
        71, 74, 79, None, 76, None, 72, None,
    ]
    title_bass = [
        48, None, 48, None, 55, None, 55, None,
        48, None, 48, None, 52, None, 55, None,
        53, None, 53, None, 45, None, 45, None,
        43, None, 47, None, 48, None, 55, None,
    ]
    title_chords = [(60, 64, 67), (60, 64, 67), (53, 57, 60), (55, 59, 62)]

    crossing_lead = [
        64, 67, 72, None, 71, 69, 67, None,
        69, 72, 76, None, 74, 72, 71, None,
        65, 69, 72, None, 74, 72, 69, None,
        67, 71, 74, 76, 74, 71, 67, None,
        72, None, 76, 79, 76, 74, 72, None,
        74, 76, 79, None, 77, 76, 74, None,
        72, 71, 69, 67, 65, 67, 69, None,
        67, 74, 71, 67, 72, None, None, None,
    ]
    crossing_bass = [
        48, None, 55, None, 48, None, 55, None,
        45, None, 52, None, 45, None, 52, None,
        41, None, 48, None, 41, None, 48, None,
        43, None, 50, None, 43, None, 50, None,
        48, None, 55, None, 48, None, 55, None,
        43, None, 50, None, 43, None, 50, None,
        41, None, 45, None, 43, None, 47, None,
        48, None, 55, None, 48, None, 43, None,
    ]
    crossing_chords = [(60, 64, 67), (57, 60, 64), (53, 57, 60), (55, 59, 62)]

    hurry_lead = [
        76, 79, 84, 79, 77, 76, 74, 72,
        74, 77, 81, 77, 76, 74, 72, 71,
        72, 76, 79, 84, 83, 81, 79, 76,
        74, 79, 77, 74, 72, None, 79, None,
    ]
    hurry_bass = [
        48, 60, 48, 60, 48, 60, 48, 60,
        41, 53, 41, 53, 43, 55, 43, 55,
        48, 60, 48, 60, 45, 57, 45, 57,
        43, 55, 47, 59, 48, 60, 55, None,
    ]
    hurry_chords = [(60, 64, 67), (53, 57, 60), (60, 64, 67), (55, 59, 62)]

    return {
        "title_theme": render_chiptune_loop(124.0, 2, title_lead, title_bass, title_chords, rng),
        "crossing_theme": render_chiptune_loop(138.0, 2, crossing_lead, crossing_bass, crossing_chords, rng),
        "hurry_theme": render_chiptune_loop(164.0, 2, hurry_lead, hurry_bass, hurry_chords, rng),
    }


def main() -> None:
    rng = np.random.default_rng(2026069)
    sfx = make_sfx(rng)
    music = make_music(rng)

    for name, audio in sfx.items():
        path = os.path.join(SFX_DIR, f"{name}.wav")
        write_wav(path, audio, TARGET_SFX_PEAK)
        print(f"Wrote SFX: {path}")

    for name, audio in music.items():
        path = os.path.join(MUSIC_DIR, f"{name}.wav")
        write_wav(path, audio, TARGET_MUSIC_PEAK)
        print(f"Wrote Music: {path}")


if __name__ == "__main__":
    main()
