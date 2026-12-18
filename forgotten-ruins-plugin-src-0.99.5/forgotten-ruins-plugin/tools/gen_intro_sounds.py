"""G7: Intro-Klaenge beim Betreten von Himmel und Hoelle (synthetisch, Platzhalter).

Aufruf:  python tools/gen_intro_sounds.py
Schreibt tools/static/assets/forgotten_ruins/sounds/dimension/heaven_intro.ogg und hell_intro.ogg (Quelle fuer
gen_pack.py) und dieselben Dateien ins fertige resourcepack/.
Eigene Aufnahmen einfach unter demselben Namen ablegen (Ogg Vorbis, mono, 44,1 kHz).

  Himmel: Chor-Akkord in D-Dur, der langsam anschwillt, darueber Glockenobertoene und ein heller Schimmer, viel Hall.
  Hoelle: tiefer Grollen-Teppich mit Tritonus, verzerrtes Brummen, ein dunkler Chor in Moll, Feuerknistern,
          ein fernes Heulen, das abstuerzt.
"""
import os
import numpy as np
import soundfile as sf
from scipy.signal import butter, lfilter

SR = 44100
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "tools", "static", "assets", "forgotten_ruins", "sounds", "dimension")
PACK_OUT = os.path.join(ROOT, "resourcepack", "assets", "forgotten_ruins", "sounds", "dimension")


def secs(s):
    return int(SR * s)


def lp(x, f, order=2):
    b, a = butter(order, f / (SR / 2), "low")
    return lfilter(b, a, x)


def hp(x, f, order=2):
    b, a = butter(order, f / (SR / 2), "high")
    return lfilter(b, a, x)


def bp(x, lo, hi, order=2):
    b, a = butter(order, [lo / (SR / 2), hi / (SR / 2)], "band")
    return lfilter(b, a, x)


def norm(x, peak=0.85):
    return x / (np.abs(x).max() + 1e-9) * peak


def reverb(x, wet=0.45, length=2.5, seed=1):
    """Einfacher Hall: Faltung mit exponentiell abklingendem, gefiltertem Rauschen."""
    r = np.random.default_rng(seed)
    n = secs(length)
    ir = r.normal(0, 1, n) * np.exp(-np.arange(n) / SR * (6.0 / length))
    ir = lp(ir, 6000)
    ir /= np.sqrt((ir ** 2).sum())
    from scipy.signal import fftconvolve
    y = fftconvolve(x, ir)[: len(x) + n]
    dry = np.concatenate([x, np.zeros(n)])
    y = np.concatenate([y, np.zeros(len(dry) - len(y))])
    return dry * (1 - wet) + y * wet * 3


def voice(f, t, vib=5.2, depth=0.006, formants=((800, 1150), (2400, 2900)), seed=0):
    """Gesungenes "Ah": Saegezahn mit Vibrato durch zwei Formantfilter."""
    r = np.random.default_rng(seed)
    phase_vib = r.random() * 6.28
    inst = f * (1 + depth * np.sin(2 * np.pi * vib * t + phase_vib) + 0.002 * lp(r.normal(0, 1, len(t)), 3) * 30)
    ph = 2 * np.pi * np.cumsum(inst) / SR
    saw = sum(np.sin(k * ph) / k for k in range(1, 18))
    out = sum(bp(saw, lo, hi) for lo, hi in formants) + 0.3 * lp(saw, 600)
    return out


def heaven():
    d = 6.5
    n = secs(d)
    t = np.arange(n) / SR
    swell = np.clip(t / 2.2, 0, 1) ** 1.5 * np.clip((d - t) / 2.0, 0, 1)
    choir = np.zeros(n)
    notes = [146.83, 185.00, 220.00, 293.66, 369.99, 440.00]          # D3 F#3 A3 D4 F#4 A4
    for i, f in enumerate(notes):
        for k, det in enumerate((-0.004, 0.0, 0.005)):                  # drei Stimmen je Ton (Chor)
            choir += voice(f * (1 + det), t, seed=i * 7 + k) * (0.9 if f < 300 else 0.7)
    choir = lp(choir, 5000) * swell
    # Glocken: helle, langsam abklingende Teiltöne, nacheinander
    bells = np.zeros(n)
    for j, (f, start) in enumerate(((1174.66, 0.6), (1479.98, 1.3), (1760.0, 2.0), (2349.32, 2.7))):
        s0 = secs(start)
        tt = t[: n - s0]
        b = sum(np.sin(2 * np.pi * f * m * tt) * np.exp(-tt * (1.6 + m)) / m for m in (1, 2.76, 5.4))
        bells[s0:] += b * 0.35
    # Schimmer: gefiltertes Rauschen, leise funkelnd
    r = np.random.default_rng(5)
    shimmer = bp(r.normal(0, 1, n), 5000, 11000) * 0.06 * swell * (0.6 + 0.4 * np.sin(2 * np.pi * 7 * t))
    x = norm(choir) + bells + shimmer
    return reverb(hp(x, 60), wet=0.55, length=3.0, seed=11)


def hell():
    d = 6.5
    n = secs(d)
    t = np.arange(n) / SR
    r = np.random.default_rng(13)
    fade = np.clip(t / 1.2, 0, 1) * np.clip((d - t) / 1.8, 0, 1)
    # Grollen: tiefes Rauschen und zwei Toene im Tritonus (D1, As1)
    rumble = lp(r.normal(0, 1, n), 90, 4) * 4
    drone = np.sin(2 * np.pi * 36.7 * t) + 0.7 * np.sin(2 * np.pi * 51.9 * t) + 0.4 * np.sin(2 * np.pi * 73.4 * t)
    drone *= 0.6 + 0.4 * np.sin(2 * np.pi * 0.35 * t)
    # verzerrtes Brummen
    growl = np.tanh(3 * (np.sin(2 * np.pi * 55 * t + 2 * np.sin(2 * np.pi * 27.5 * t)) + 0.5 * lp(r.normal(0, 1, n), 200) * 3))
    growl = lp(growl, 900) * 0.35
    # dunkler Chor in Moll, tief gesungen ("Oh")
    choir = np.zeros(n)
    for i, f in enumerate((73.42, 87.31, 103.83, 146.83)):              # D2 F2 As2 D3
        for k, det in enumerate((-0.006, 0.0, 0.007)):
            choir += voice(f * (1 + det), t, vib=4.0, depth=0.01, formants=((350, 650), (900, 1200)), seed=40 + i * 5 + k)
    choir = lp(choir, 2500) * np.clip((t - 1.0) / 2.0, 0, 1)
    # Feuerknistern
    clicks = (r.random(n) < 0.0016).astype(float) * r.normal(0, 1, n)
    crackle = bp(lp(clicks, 4000) * 10, 400, 6000) * 0.5
    # fernes Heulen, das abstuerzt
    s0 = secs(2.6)
    tt = t[: n - s0]
    f_howl = 620 * np.exp(-tt * 0.55) + 90
    howl = np.sin(2 * np.pi * np.cumsum(f_howl) / SR) * np.exp(-((tt - 1.0) ** 2) / 0.6)
    howl = bp(howl + 0.3 * r.normal(0, 1, len(tt)) * np.exp(-((tt - 1.0) ** 2) / 0.6), 150, 2500)
    howl_full = np.zeros(n)
    howl_full[s0:] = howl * 0.35
    x = norm(rumble + drone) * 0.9 + growl + norm(choir) * 0.55 + crackle + howl_full
    return reverb(x * fade, wet=0.4, length=2.5, seed=17)


def main():
    for out in (OUT, PACK_OUT):
        os.makedirs(out, exist_ok=True)
    for name, fn in (("heaven_intro", heaven), ("hell_intro", hell)):
        x = norm(fn())
        for out in (OUT, PACK_OUT):
            sf.write(os.path.join(out, name + ".ogg"), x.astype(np.float32), SR, format="OGG", subtype="VORBIS")
    print("Intro-Klänge geschrieben:", OUT)


if __name__ == "__main__":
    main()
