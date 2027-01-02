#!/usr/bin/env python3
"""Synthesize the Iron Heart's voice (stdlib only) and put it in Paratech's sounds.json, next to the sounds written there by hand. Nothing is recorded or downloaded.

    python3 tools/gen_paratech_sounds.py

Needs GStreamer's gst-launch-1.0 or oggenc, as tools/gen_gunner_sounds.py, which has the filters used here. The .ogg files are committed, so nobody needs this to build.
"""
import json, math, random, tempfile
from pathlib import Path
import gen_gunner_sounds as synth

ROOT = Path(__file__).resolve().parent.parent
synth.ASSETS = ASSETS = ROOT / "mods/paratech/src/main/resources/assets/paratech"
RATE = synth.RATE
RANGE = 96      # blocks it is heard, as Tuning.HEART_RANGE
LOOP = 6        # seconds of droning


def groan(seed, seconds, high, low, shake):
    """A huge thing of iron that gives: a rough low note that rises a little, then sinks, through two throats (bands that let it through) and with its plates ringing along."""
    rng = random.Random(seed)
    total = synth.n(seconds)
    partials = [(k * rng.uniform(.996, 1.004), 1 / k ** .8, rng.uniform(0, 6.28)) for k in range(1, 19)]
    phase, out, drift = 0.0, [], 0.0
    for i in range(total):
        t = i / total
        if i % 64 == 0: drift += rng.uniform(-1, 1) * .012 - drift * .03
        hz = (low + (high - low) * math.sin(math.pi * min(1, t * 1.9 + .12)) ** 1.5 * (1 - .35 * t)) * (1 + drift + .012 * math.sin(2 * math.pi * shake * i / RATE))
        phase += 2 * math.pi * hz / RATE
        throat, throat2 = 260 + 420 * math.sin(math.pi * t) ** 2, 900 + 500 * math.sin(math.pi * t * .8)
        v = 0.0
        for k, a, p in partials:
            f = k * hz
            v += a * (.25 + math.exp(-((f - throat) / 130) ** 2) * 1.6 + math.exp(-((f - throat2) / 220) ** 2) * .9) * math.sin(k * phase + p)
        out.append(v * min(1, t / .09) ** 1.5 * min(1, (1 - t) / .45) ** 1.4 * (1 - .28 * (1 + math.sin(2 * math.pi * 23 * i / RATE + 3 * drift * 20)) / 2))
    grit = synth.low(synth.high(synth.noise(rng, seconds), 300), 1500)
    grit = [v * abs(o) * .5 for v, o in zip(grit, out)]
    plates = synth.ring([(low * k, a) for k, a in ((5.43, 1), (8.91, .7), (13.3, .5), (18.6, .3))], seconds, seconds * .5)
    plates = [v * min(1, i / total / .03) * (1 - i / total) for i, v in enumerate(plates)]
    echo = synth.low(out, 700)
    return synth.finish(synth.mix((out, 1, 0), (grit, 1, 0), (plates, .5, .02), (echo, .32, .19), (echo, .18, .41)), .92, 1.5)


def drone():
    """Every part of it goes round a whole number of times in the loop, so it has no beginning and no end."""
    rng, total = random.Random(7), synth.n(LOOP)
    parts = []
    for hz, a in ((41, 1), (41.5, .8), (61.5, .5), (82, .55), (82.67, .4), (123, .3), (164.17, .2), (205, .12), (246.5, .09), (329, .05)): parts.append((round(hz * LOOP), a, rng.uniform(0, 6.28)))
    for _ in range(26): parts.append((rng.randrange(70 * LOOP, 260 * LOOP), .035, rng.uniform(0, 6.28)))    # air in the pipes
    table = [math.sin(2 * math.pi * i / total) for i in range(total)]
    out = [0.0] * total
    for k, a, p in parts:
        at = int(p / 6.2832 * total)
        for i in range(total): out[i] += a * table[(k * i + at) % total]
    out = [v * (.82 + .18 * table[4 * i % total]) for i, v in enumerate(out)]                               # swells every beat and a half
    top = max(map(abs, out))
    return [math.tanh(v / top * 1.6) * .62 for v in out]


def main():
    made = {"heart/wail_1": groan(11, 3.4, 92, 47, 5), "heart/wail_2": groan(12, 3.9, 78, 41, 4.2), "heart/wail_3": groan(13, 3.1, 104, 52, 5.6), "heart/drone": drone()}
    with tempfile.TemporaryDirectory() as work:
        for name, samples in made.items(): synth.encode(name, samples, Path(work))
    file = ASSETS / "sounds.json"
    events = json.loads(file.read_text())
    for what in ("wail", "drone"):
        events[f"entity.the_heart.{what}"] = {"subtitle": f"subtitles.entity.the_heart.{what}", "sounds": [{"name": f"paratech:{n}", "attenuation_distance": RANGE} for n in made if what in n]}
    file.write_text(json.dumps(events, indent=2) + "\n")
    print("wrote", len(made), "sounds")


if __name__ == "__main__": main()
