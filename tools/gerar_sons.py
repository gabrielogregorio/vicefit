#!/usr/bin/env python3
"""Gera os efeitos sonoros do vicefit (synthwave anos 80 / Vice City).

Tudo sintetizado aqui, sem amostra de terceiros. Saida: app/src/main/res/raw/*.wav
Uso: python3 tools/gerar_sons.py
"""
import wave
from pathlib import Path

import numpy as np

SR = 44100
OUT = Path(__file__).resolve().parent.parent / "app/src/main/res/raw"


def t(dur):
    return np.arange(int(SR * dur)) / SR


def nota(n):
    """Numero MIDI -> Hz."""
    return 440.0 * 2 ** ((n - 69) / 12)


def saw(f, dur, detune=0.0):
    x = t(dur)
    a = 2 * ((x * f) % 1) - 1
    if detune:
        b = 2 * ((x * f * (1 + detune)) % 1) - 1
        c = 2 * ((x * f * (1 - detune)) % 1) - 1
        a = (a + b + c) / 3

    return a


def square(f, dur, duty=0.5):
    x = t(dur)

    return np.where((x * f) % 1 < duty, 1.0, -1.0)


def sine(f, dur):
    return np.sin(2 * np.pi * f * t(dur))


def env(n, a=0.005, d=0.1, s=0.7, r=0.2):
    total = n / SR
    x = np.arange(n) / SR
    e = np.ones(n) * s
    e[x < a] = x[x < a] / a
    dm = (x >= a) & (x < a + d)
    e[dm] = 1 - (1 - s) * (x[dm] - a) / d
    rs = total - r
    rm = x >= rs
    e[rm] = s * np.clip(1 - (x[rm] - rs) / r, 0, 1)

    return e


def lowpass(sig, cutoff):
    """Passa-baixa de um polo (simples, suficiente pra amaciar serra)."""
    if np.isscalar(cutoff):
        cutoff = np.full(len(sig), cutoff)
    out = np.zeros_like(sig)
    y = 0.0
    for i, v in enumerate(sig):
        alpha = 1 - np.exp(-2 * np.pi * cutoff[i] / SR)
        y += alpha * (v - y)
        out[i] = y

    return out


def mix_at(buf, sig, start):
    i = int(start * SR)
    end = min(len(buf), i + len(sig))
    buf[i:end] += sig[: end - i]


def reverb(sig, mix=0.25):
    out = sig.copy()
    for dly, g in [(0.031, 0.5), (0.047, 0.4), (0.071, 0.33), (0.113, 0.25), (0.167, 0.18)]:
        k = int(dly * SR)
        out[k:] += sig[:-k] * g * mix * 2

    return out


def kick(dur=0.35):
    x = t(dur)
    f = 120 * np.exp(-x * 25) + 45
    ph = 2 * np.pi * np.cumsum(f) / SR

    return np.sin(ph) * np.exp(-x * 9)


def snare(dur=0.25):
    x = t(dur)
    noise = np.random.default_rng(7).uniform(-1, 1, len(x))
    body = np.sin(2 * np.pi * 190 * x) * np.exp(-x * 30)

    return (noise * np.exp(-x * 14) * 0.7 + body * 0.5)


def save(name, sig, gain=0.9):
    sig = sig / (np.max(np.abs(sig)) + 1e-9) * gain
    data = (sig * 32767).astype(np.int16)
    OUT.mkdir(parents=True, exist_ok=True)
    with wave.open(str(OUT / f"{name}.wav"), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(data.tobytes())
    print(f"{name}.wav {len(sig) / SR:.2f}s")


def ui_tick():
    s = square(nota(96), 0.045, 0.25) * env(int(0.045 * SR), 0.001, 0.02, 0.3, 0.02)
    save("tick", lowpass(s, 6000), 0.55)


def ui_select():
    buf = np.zeros(int(0.22 * SR))
    for i, n in enumerate([84, 91]):
        s = square(nota(n), 0.1, 0.5) * env(int(0.1 * SR), 0.002, 0.04, 0.5, 0.05)
        mix_at(buf, lowpass(s, 5000), i * 0.07)
    save("select", reverb(buf, 0.3), 0.6)


def whoosh():
    dur = 0.6
    n = int(dur * SR)
    noise = np.random.default_rng(3).uniform(-1, 1, n)
    cut = 300 + 5000 * np.sin(np.linspace(0, np.pi, n)) ** 2
    s = lowpass(noise, cut) * np.sin(np.linspace(0, np.pi, n)) ** 1.5
    save("whoosh", s, 0.5)


def countdown():
    s = sine(nota(81), 0.12) * env(int(0.12 * SR), 0.002, 0.05, 0.5, 0.05)
    save("beep", s, 0.6)
    s = (sine(nota(93), 0.35) + 0.3 * square(nota(93), 0.35)) * env(int(0.35 * SR), 0.002, 0.1, 0.6, 0.2)
    save("go", lowpass(s, 7000), 0.7)


def mission_passed():
    """Jingle de vitoria: kick + snare gated, pad de serra, arpejo e lead."""
    bpm = 112
    beat = 60 / bpm
    dur = beat * 8 + 1.6
    buf = np.zeros(int(dur * SR))

    # acordes: Fm - Db - Eb - C (bem anos 80)
    acordes = [[53, 56, 60, 65], [49, 53, 56, 61], [51, 55, 58, 63], [48, 52, 55, 60]]
    for i, ac in enumerate(acordes):
        d = beat * 2 if i < 3 else beat * 2 + 1.6
        pad = sum(saw(nota(n), d, 0.006) for n in ac) / len(ac)
        n = len(pad)
        cut = np.linspace(900, 3200, n)
        pad = lowpass(pad, cut) * env(n, 0.02, 0.3, 0.7, 0.5 if i < 3 else 1.4)
        mix_at(buf, pad * 0.55, i * beat * 2)
        baixo = square(nota(ac[0] - 12), d, 0.5)
        baixo = lowpass(baixo, 600) * env(len(baixo), 0.005, 0.2, 0.6, 0.3)
        mix_at(buf, baixo * 0.45, i * beat * 2)

    # arpejo em colcheias
    arp = [77, 80, 84, 80, 73, 77, 80, 77, 75, 79, 82, 79, 72, 76, 79, 84]
    for k, n in enumerate(arp):
        s = square(nota(n), beat / 2, 0.3) * env(int(beat / 2 * SR), 0.002, 0.08, 0.3, 0.08)
        mix_at(buf, lowpass(s, 4500) * 0.22, k * beat / 2)

    # lead final segurado
    lead = saw(nota(84), 1.9, 0.004) + 0.5 * saw(nota(91), 1.9, 0.004)
    lead = lowpass(lead, 3500) * env(len(lead), 0.01, 0.3, 0.75, 1.2)
    mix_at(buf, lead * 0.35, beat * 6)

    # bateria
    for b in range(8):
        mix_at(buf, kick() * 0.9, b * beat)
        if b % 2 == 1:
            mix_at(buf, snare() * 0.5, b * beat)
    mix_at(buf, kick() * 1.0, beat * 8)
    mix_at(buf, snare() * 0.7, beat * 8)

    save("mission_passed", reverb(buf, 0.35), 0.92)


def level_up():
    buf = np.zeros(int(1.3 * SR))
    for k, n in enumerate([72, 76, 79, 84, 88, 91, 96]):
        s = square(nota(n), 0.16, 0.25) * env(int(0.16 * SR), 0.002, 0.06, 0.5, 0.08)
        mix_at(buf, lowpass(s, 6000) * 0.5, k * 0.06)
    chord = sum(saw(nota(n), 0.9, 0.007) for n in [72, 79, 84, 88]) / 4
    chord = lowpass(chord, 4000) * env(len(chord), 0.01, 0.2, 0.6, 0.6)
    mix_at(buf, chord * 0.6, 0.42)
    save("level_up", reverb(buf, 0.4), 0.85)


def wasted():
    """Impacto grave + queda tonal (sequencia perdida)."""
    dur = 2.2
    buf = np.zeros(int(dur * SR))
    x = t(dur)
    boom = np.sin(2 * np.pi * np.cumsum(60 * np.exp(-x * 1.2) + 25) / SR) * np.exp(-x * 2.2)
    mix_at(buf, boom, 0)
    drop = saw(nota(60), 1.8, 0.01)
    f = np.linspace(1, 0.5, len(drop))
    drop = sum(np.sin(2 * np.pi * np.cumsum(nota(n) * f) / SR) for n in [48, 51, 55]) / 3
    drop = drop * env(len(drop), 0.05, 0.4, 0.6, 1.0)
    mix_at(buf, drop * 0.5, 0.05)
    save("wasted", reverb(buf, 0.45), 0.85)


def rest_end():
    buf = np.zeros(int(0.5 * SR))
    for k, n in enumerate([79, 84]):
        s = sine(nota(n), 0.2) * env(int(0.2 * SR), 0.002, 0.05, 0.6, 0.1)
        mix_at(buf, s, k * 0.12)
    save("rest_end", reverb(buf, 0.3), 0.7)


if __name__ == "__main__":
    ui_tick()
    ui_select()
    whoosh()
    countdown()
    mission_passed()
    level_up()
    wasted()
    rest_end()
