"""Do-day sound profile: synthesises the proposal's sounds as 48 kHz mono WAV.

One timbre for everything: a soft "glass kalimba" — a sine fundamental with two inharmonic
partials that die fast, a 4 ms attack and an exponential tail, plus a short airy room. One key:
A major pentatonic (E, F#, A, B, C#). The signature is a rising fourth, E5 -> A5, "do-day".
"""
import sys
import numpy as np
from scipy.io import wavfile
from scipy.signal import butter, sosfilt

SR = 48_000
rng = np.random.default_rng(7)

E5, Fs5, A5, B5, Cs6, E6, A6 = 659.26, 739.99, 880.0, 987.77, 1108.73, 1318.51, 1760.0


def env(n, attack=0.004, decay=0.35):
    t = np.arange(n) / SR
    a = np.clip(t / attack, 0, 1)
    return a * np.exp(-t / decay)


def tone(freq, dur, decay=0.35, bright=1.0, attack=0.004, glide_from=None):
    n = int(dur * SR)
    t = np.arange(n) / SR
    if glide_from:
        f = freq + (glide_from - freq) * np.exp(-t / 0.03)
        phase = 2 * np.pi * np.cumsum(f) / SR
    else:
        phase = 2 * np.pi * freq * t
    sig = np.sin(phase) * env(n, attack, decay)
    sig += 0.28 * bright * np.sin(2.76 * phase) * env(n, attack, decay * 0.22)
    sig += 0.10 * bright * np.sin(5.40 * phase) * env(n, attack, decay * 0.09)
    return sig


def place(track, sig, at, gain=1.0):
    i = int(at * SR)
    track[i:i + len(sig)] += gain * sig[: max(0, len(track) - i)]


def room(sig, mix=0.18, length=0.6):
    n = int(length * SR)
    ir = rng.standard_normal(n) * np.exp(-np.arange(n) / SR / (length / 5))
    ir = sosfilt(butter(2, 5000, "low", fs=SR, output="sos"), ir)
    wet = np.convolve(sig, ir)[: len(sig)]
    wet /= np.max(np.abs(wet)) + 1e-9
    return sig + mix * wet * np.max(np.abs(sig))


def lowpass(sig, hz):
    return sosfilt(butter(2, hz, "low", fs=SR, output="sos"), sig)


def finish(sig, peak_db):
    sig = sig - np.mean(sig)
    fade = int(0.02 * SR)
    sig[-fade:] *= np.linspace(1, 0, fade)
    rise = int(0.002 * SR)
    sig[:rise] *= np.linspace(0, 1, rise)
    return sig / np.max(np.abs(sig)) * 10 ** (peak_db / 20)


def track(dur):
    return np.zeros(int(dur * SR))


def reminder():
    t = track(1.6)
    place(t, tone(E5, 1.4, decay=0.45), 0.00, 0.9)
    place(t, tone(A5, 1.4, decay=0.55), 0.16, 1.0)
    place(t, tone(Cs6, 1.2, decay=0.50, bright=0.6), 0.34, 0.45)
    return finish(room(t, 0.22), -3)


def starting_now():
    t = track(1.4)
    for k, at in enumerate((0.0, 0.12)):
        place(t, tone(A5, 1.0, decay=0.35), at, 0.85)
        place(t, tone(E6, 1.0, decay=0.30, bright=0.7), at + 0.05, 0.55)
    return finish(room(t, 0.2), -3)


def planned():
    t = track(0.5)
    place(t, tone(E6, 0.45, decay=0.10), 0.00, 0.7)
    place(t, tone(A6, 0.45, decay=0.14, bright=0.6), 0.06, 0.8)
    return finish(room(t, 0.12, 0.3), -14)


def saved():
    t = track(0.35)
    body = tone(A5, 0.3, decay=0.07, bright=0.4)
    thump = np.sin(2 * np.pi * 220 * np.arange(len(body)) / SR) * env(len(body), 0.002, 0.03)
    place(t, body + 0.5 * thump, 0.0)
    return finish(room(t, 0.1, 0.25), -15)


def deleted():
    t = track(0.5)
    place(t, tone(A5, 0.45, decay=0.09, bright=0.3), 0.00, 0.8)
    place(t, tone(E5, 0.45, decay=0.12, bright=0.3), 0.08, 0.9)
    return finish(lowpass(room(t, 0.1, 0.3), 2600), -16)


def undo():
    t = track(0.4)
    place(t, tone(A5, 0.38, decay=0.11, glide_from=E5), 0.0)
    return finish(room(t, 0.1, 0.25), -15)


def tick():
    n = int(0.03 * SR)
    burst = rng.standard_normal(n) * env(n, 0.0005, 0.003)
    click = sosfilt(butter(2, [2500, 4500], "band", fs=SR, output="sos"), burst)
    return finish(np.concatenate([click, np.zeros(int(0.02 * SR))]), -24)


SOUNDS = {
    "pripominka": reminder,
    "zacina_ted": starting_now,
    "naplanovano": planned,
    "ulozeno": saved,
    "smazano": deleted,
    "zpet": undo,
    "tik": tick,
}

if __name__ == "__main__":
    out = sys.argv[1]
    for name, make in SOUNDS.items():
        wavfile.write(f"{out}/{name}.wav", SR, (make() * 32767).astype(np.int16))
        print(name)
