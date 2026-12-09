"""Platzhalter-Geraeusche (synthetisch) - spaeter einfach durch eigene .ogg-Dateien mit gleichem Namen ersetzen."""
import sys, numpy as np, soundfile as sf
from scipy.signal import butter, lfilter

SR = 44100
rng = np.random.default_rng(3)
out = sys.argv[1]

def lp(x, f, order=2): b, a = butter(order, f / (SR / 2), "low"); return lfilter(b, a, x)
def bp(x, lo, hi): b, a = butter(2, [lo / (SR / 2), hi / (SR / 2)], "band"); return lfilter(b, a, x)
def env(n, att=0.05, rel=0.3):
    t = np.linspace(0, 1, n); e = np.minimum(1, t / max(att, 1e-3)) * np.minimum(1, (1 - t) / max(rel, 1e-3)); return np.clip(e, 0, 1)
def norm(x, peak=0.8): return x / (np.abs(x).max() + 1e-9) * peak
def save(name, x): sf.write(f"{out}/{name}.ogg", norm(x).astype(np.float32), SR, format="OGG", subtype="VORBIS")
def secs(s): return int(SR * s)

def grind(d, seed):
    r = np.random.default_rng(seed); n = secs(d)
    noise = r.normal(0, 1, n)
    rough = bp(noise, 90, 900) * (0.6 + 0.4 * np.abs(lp(r.normal(0, 1, n), 18)) * 6)
    scrape = bp(noise, 1500, 4000) * 0.15 * (r.random(n) < 0.02).astype(float).cumsum() % 2
    return (rough + scrape * 0.3) * env(n, 0.15, 0.35)

def whisper(d, seed):
    r = np.random.default_rng(seed); n = secs(d); t = np.arange(n) / SR
    noise = r.normal(0, 1, n)
    syll = (np.sin(2 * np.pi * (3.2 + r.random()) * t) > 0.1).astype(float)
    syll = lp(syll, 12)
    f1 = bp(noise, 700, 1300) * (0.5 + 0.5 * np.sin(2 * np.pi * 2.1 * t))
    f2 = bp(noise, 2200, 3600) * (0.5 + 0.5 * np.cos(2 * np.pi * 1.3 * t))
    s = (f1 + 0.6 * f2) * syll * env(n, 0.2, 0.4)
    return s + 0.25 * np.roll(s, secs(0.09))  # leichtes Echo

def rumble(d, seed, f=40):
    r = np.random.default_rng(seed); n = secs(d); t = np.arange(n) / SR
    x = lp(r.normal(0, 1, n), 120, 4) * 3 + 0.4 * np.sin(2 * np.pi * f * t) * (0.5 + 0.5 * np.sin(2 * np.pi * 0.7 * t))
    return x * env(n, 0.3, 0.4)

def thud(d, seed):
    r = np.random.default_rng(seed); n = secs(d); t = np.arange(n) / SR
    return (np.sin(2 * np.pi * 55 * t) * np.exp(-t * 7) + lp(r.normal(0, 1, n), 400) * np.exp(-t * 12) * 2)

def crack(d, seed):
    r = np.random.default_rng(seed); n = secs(d); t = np.arange(n) / SR
    cr = bp(r.normal(0, 1, n), 800, 5000) * np.exp(-t * 18)
    return cr * 1.5 + thud(d, seed) * 0.8 + rumble(d, seed, 32) * 0.5

def crumble(d, seed):
    r = np.random.default_rng(seed); n = secs(d)
    clicks = (r.random(n) < 0.004).astype(float) * r.normal(0, 1, n)
    return bp(lp(clicks, 3000) * 8 + r.normal(0, 0.05, n), 150, 5000) * env(n, 0.02, 0.6) + 0.3 * whisper(d, seed + 5)

def clink(d, seed):
    n = secs(d); t = np.arange(n) / SR
    return sum(np.sin(2 * np.pi * f * t) * np.exp(-t * k) for f, k in ((1830, 22), (2710, 30), (4120, 40))) + thud(d, seed) * 0.3

for i in range(1, 4): save(f"move{i}", grind(1.1 + 0.2 * i, i))
for i in range(1, 4): save(f"whisper{i}", whisper(1.8 + 0.3 * i, 10 + i))
save("teleport1", thud(0.9, 20) + 0.4 * whisper(0.9, 21))
save("kill1", crack(1.6, 30))
save("vanish1", crumble(1.6, 40))
save("awaken1", rumble(3.0, 50, 36) + 0.5 * grind(3.0, 51))
save("immune1", clink(0.45, 60))
save("stir1", rumble(4.0, 70, 30) + 0.3 * whisper(4.0, 71))
print("ok")
