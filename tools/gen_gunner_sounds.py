#!/usr/bin/env python3
"""Synthesize Gunner's sounds (stdlib only) and write sounds.json. Nothing is recorded or downloaded: a shot is filtered noise over a falling thump.

    python3 tools/gen_gunner_sounds.py

Encoding needs GStreamer's gst-launch-1.0 or oggenc on this machine (a mono Ogg Vorbis file is what the game can place in the world; ffmpeg's own Vorbis
encoder only does stereo). The .ogg files are committed, so nobody needs this to build.
"""
import array, json, math, random, shutil, subprocess, sys, tempfile, wave
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "mods/gunner/src/main/resources/assets/gunner"
RATE = 44100
GST = shutil.which("gst-launch-1.0") or "/Library/Frameworks/GStreamer.framework/Versions/1.0/bin/gst-launch-1.0"


def n(seconds): return int(seconds * RATE)
def noise(rng, seconds): return [rng.uniform(-1, 1) for _ in range(n(seconds))]


def low(x, hz):
    """Two gentle low-pass filters in a row."""
    k, a, b, out = 1 - math.exp(-2 * math.pi * hz / RATE), 0.0, 0.0, []
    for v in x:
        a += k * (v - a); b += k * (a - b)
        out.append(b)
    return out


def high(x, hz): return [v - w for v, w in zip(x, low(x, hz))]


def decay(x, seconds, attack=0.0005): return [v * min(1, i / RATE / attack) * math.exp(-i / RATE / seconds) for i, v in enumerate(x)]


def sweep(f0, f1, fall, seconds):
    """A sine falling from one pitch to another."""
    phase, out = 0.0, []
    for i in range(n(seconds)):
        phase += 2 * math.pi * (f1 + (f0 - f1) * math.exp(-i / RATE / fall)) / RATE
        out.append(math.sin(phase))
    return out


def ring(partials, seconds, fall):
    return [sum(a * math.sin(2 * math.pi * f * i / RATE) * math.exp(-i / RATE / (fall / (1 + j * 0.5))) for j, (f, a) in enumerate(partials)) for i in range(n(seconds))]


def mix(*layers):
    """(samples, loudness, delay) each."""
    out = [0.0] * max(len(x) + n(d) for x, _, d in layers)
    for x, k, d in layers:
        o = n(d)
        for i, v in enumerate(x): out[o + i] += v * k
    return out


def finish(x, peak=0.9, drive=1.0):
    top = max(map(abs, x)) or 1
    x = [math.tanh(v / top * drive) for v in x]
    top, fade = max(map(abs, x)), min(len(x), n(0.02))
    return [v / top * peak * min(1, (len(x) - i) / fade) for i, v in enumerate(x)]


def shot(seed, crack, body, thump, tail, drive=3.0, heavy=1.0, clack=0.0):
    """crack: how bright the front is (Hz). body: how long the blast is (s). thump: where the low note ends (Hz). tail: the echo (s)."""
    rng = random.Random(seed)
    long = body * 6 + tail * 3
    layers = [(decay(high(low(noise(rng, 0.05), crack), 900), 0.006), 1.6, 0),
              (decay(low(noise(rng, body * 6), crack * 0.45), body), 2.4, 0),
              (decay(sweep(thump * 4, thump, 0.02, body * 7), body * 1.5), 0.9 * heavy, 0),
              (decay(low(noise(rng, long), 900), tail, 0.03), 0.8, 0.012)]
    for d in (0.061, 0.103, 0.167): layers.append((decay(low(noise(rng, tail * 2), 1400), tail * 0.5, 0.004), 0.22, d))
    if clack: layers.append((click(seed + 1, 2400, 0.012), clack, 0.05))
    return finish(mix(*layers), 0.92, drive)


def click(seed, hz, fall, seconds=0.09):
    """Metal on metal."""
    rng = random.Random(seed)
    partials = [(hz * k * rng.uniform(0.97, 1.03), 1 / (j + 1)) for j, k in enumerate((1, 1.47, 2.09, 2.83))]
    return mix((decay(high(noise(rng, seconds), 1500), fall * 0.6), 0.8, 0), (ring(partials, seconds, fall), 0.5, 0))


def silenced():
    rng = random.Random(40)
    return finish(mix((decay(high(low(noise(rng, 0.25), 3200), 250), 0.022, 0.001), 1.5, 0), (decay(sweep(300, 90, 0.02, 0.15), 0.025), 0.4, 0), (click(41, 2100, 0.014), 0.25, 0.03), (click(42, 1700, 0.016), 0.16, 0.065)), 0.7, 1.5)


def distant(seed, thump, tail):
    rng = random.Random(seed)
    return finish(mix((decay(low(noise(rng, tail * 5), 420), tail, 0.006), 3, 0), (decay(sweep(thump * 2.5, thump, 0.04, tail * 3), tail * 0.5, 0.004), 0.8, 0), (decay(low(noise(rng, tail * 5), 300), tail * 1.3, 0.08), 1.8, 0.16)), 0.9, 1.6)


SHOTS = {
    "pistol": dict(crack=6500, body=0.028, thump=95, tail=0.10, heavy=0.8, clack=0.3),
    "submachine_gun": dict(crack=7500, body=0.020, thump=120, tail=0.07, heavy=0.6, clack=0.3),
    "assault_rifle": dict(crack=8500, body=0.030, thump=85, tail=0.13, clack=0.2),
    "sniper_rifle": dict(crack=9500, body=0.060, thump=48, tail=0.34, drive=4, heavy=1.5),
    "hunting_rifle": dict(crack=8000, body=0.050, thump=55, tail=0.28, drive=3.5, heavy=1.3),
    "shotgun": dict(crack=5000, body=0.060, thump=52, tail=0.20, drive=4, heavy=1.6),
    "ak_rifle": dict(crack=7000, body=0.036, thump=72, tail=0.14, drive=3.6, heavy=1.2, clack=0.4),
    "clip_shotgun": dict(crack=5200, body=0.046, thump=60, tail=0.14, drive=4, heavy=1.4, clack=0.4),
    "judge_shotgun": dict(crack=5600, body=0.050, thump=66, tail=0.14, drive=3.6, heavy=1.3),
    "light_machine_gun": dict(crack=7200, body=0.032, thump=70, tail=0.11, drive=3.8, heavy=1.2, clack=0.5),
    "revolver": dict(crack=7000, body=0.042, thump=68, tail=0.18, drive=3.4, heavy=1.2),
}


def sounds():
    out = {f"shot/{g}": shot(100 + i, **k) for i, (g, k) in enumerate(SHOTS.items())}
    out["shot/silenced"] = silenced()
    out["shot/distant"] = distant(50, 70, 0.16)
    out["shot/distant_heavy"] = distant(51, 45, 0.30)
    out["gun/empty"] = finish(click(60, 2600, 0.010), 0.5)
    out["gun/reload"] = finish(mix((click(61, 1500, 0.020), 1, 0), (decay(high(noise(random.Random(62), 0.12), 2500), 0.05, 0.02), 0.25, 0.04)), 0.6)
    out["gun/loaded"] = finish(mix((click(63, 1250, 0.022), 1, 0), (click(64, 1900, 0.018), 0.9, 0.11), (click(65, 1500, 0.024), 1, 0.19)), 0.7)
    out["gun/round_in"] = finish(mix((click(66, 1700, 0.016), 0.8, 0), (click(67, 1100, 0.018), 0.7, 0.045)), 0.55)
    out["gun/charged"] = finish(ring([(1318, 1), (2637, 0.4)], 0.35, 0.09), 0.5)
    # a dry knock with a clear note in it, so that its pitch can be told
    out["hit"] = finish(mix((decay(low(high(noise(random.Random(70), 0.06), 700), 5000), 0.007), 0.9, 0), (ring([(880, 1), (1760, 0.45), (2640, 0.2)], 0.22, 0.045), 0.9, 0)), 0.8, 1.3)
    # a crack, then a bell well above any hit
    out["headshot"] = finish(mix((decay(high(noise(random.Random(71), 0.1), 1800), 0.012), 1.2, 0), (decay(sweep(500, 110, 0.02, 0.15), 0.04), 0.8, 0), (ring([(2093, 1), (4186, 0.5), (5588, 0.3), (6271, 0.25)], 0.7, 0.16), 0.8, 0.012)), 0.85, 1.4)
    out["grenade/bounce"] = finish(mix((click(80, 900, 0.020), 1, 0), (decay(sweep(260, 140, 0.02, 0.08), 0.02), 0.6, 0)), 0.6)
    out["grenade/throw"] = finish(mix((click(81, 3200, 0.03, 0.12), 0.5, 0), (decay(low(high(noise(random.Random(82), 0.3), 500), 2200), 0.07, 0.06), 1.5, 0.05)), 0.5)
    return out


def encode(name, samples, work):
    wav, ogg = work / "in.wav", ASSETS / f"sounds/{name}.ogg"
    with wave.open(str(wav), "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(RATE)
        w.writeframes(array.array("h", (round(max(-1, min(1, s)) * 32767) for s in samples)).tobytes())
    ogg.parent.mkdir(parents=True, exist_ok=True)
    if shutil.which("oggenc"): cmd = ["oggenc", "-Q", "-q", "4", "-o", str(ogg), str(wav)]
    elif Path(GST).exists(): cmd = [GST, "-q", "filesrc", f"location={wav}", "!", "wavparse", "!", "audioconvert", "!", "vorbisenc", "quality=0.4", "!", "oggmux", "!", "filesink", f"location={ogg}"]
    else: sys.exit("needs gst-launch-1.0 or oggenc")
    subprocess.run(cmd, check=True)


# a Doglin is vanilla's wolf, deeper
DOGLIN = {"ambient": [("growl", .7, .6), ("pant", .75, .6)], "bark": [("ambient", .68, 1)], "howl": [("howl", .8, 1)], "hurt": [("hurt", .68, 1)], "death": [("death", .68, 1)]}


def main():
    with tempfile.TemporaryDirectory() as work:
        made = sounds()
        for name, samples in made.items(): encode(name, samples, Path(work))
    events = {}
    for name in made:
        event = name.replace("/", ".")
        subtitle = "shot" if name.startswith("shot/") else event
        events[event] = {**({} if name in ("hit", "headshot") else {"subtitle": f"subtitles.gunner.{subtitle}"}), "sounds": [f"gunner:{name}"]}
    for name, wolf in DOGLIN.items():
        events[f"entity.doglin.{name}"] = {"subtitle": f"subtitles.gunner.entity.doglin.{name}", "sounds": [{"name": f"minecraft:entity.wolf.{w}", "type": "event", "pitch": pitch, "volume": volume} for w, pitch, volume in wolf]}
    (ASSETS / "sounds.json").write_text(json.dumps(events, indent=2) + "\n")
    print("wrote", len(made), "sounds")


if __name__ == "__main__": main()
