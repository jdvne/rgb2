#!/usr/bin/env python3
"""The headless test runs behind `./dev smoke` and `./dev worldgen` (docs/testing.md). Stdlib only.

  smoke.py smoke [seed]      every enabled mod's self-test, in a flat world: the gate for every change
  smoke.py worldgen [seed]   what only real terrain can show: for changes to world generation

Starts a server with a new world, a fixed seed, the same dice (mods/playtest, Steady) and a free port, sends each suite's command, and
waits for its "<MARKER> PASS" or "<MARKER> FAIL". Fails on a failed check, an exception, an entity the world refused, or a timeout.
"""
import json, os, queue, re, shutil, signal, subprocess, sys, threading, time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PACK = os.environ.get("PACK", "default")

# mod, marker, command, seconds it may take. A mod that gets a self-test goes in here; Try It Out last, since it builds every mod's scenes.
SUITES = {
    "smoke": [
        ("cheloniculture", "CHELO_SELFTEST", "cheloniculture selftest", 120),
        ("rubies", "RUBIES_SELFTEST", "rubies selftest", 120),
        ("eateverything", "EAT_SELFTEST", "eateverything selftest", 120),
        ("briars", "BRIARS_SELFTEST", "briars selftest", 120),
        ("paratech", "PARATECH_SELFTEST", "paratech selftest", 120),
        ("gunner", "GUNNER_SELFTEST", "gunner selftest", 120),
        ("cmd_and_ctrl", "CMDCTRL_SELFTEST", "cmd_and_ctrl selftest", 120),
        ("tryitout", "TRYITOUT_SELFTEST", "tryitout selftest", 120),
    ],
    "worldgen": [
        ("cheloniculture", "CHELO_WORLDGEN", "cheloniculture worldgen", 120),
        ("rubies", "RUBIES_WORLDGEN", "rubies worldgen", 120),
        ("paratech", "PARATECH_WORLDGEN", "paratech worldgen", 300),
        ("gunner", "GUNNER_WORLDGEN", "gunner worldgen", 120),
    ],
}
BUILD_SECONDS, START_SECONDS, STOP_SECONDS = 900, 180, 60

# Plenty of rock, and bedrock below: what the self-tests need of the ground. The rigs float high above it.
FLAT = {"layers": [{"block": f"minecraft:{b}", "height": h} for b, h in (("bedrock", 1), ("stone", 120), ("dirt", 3), ("grass_block", 1))],
        "biome": "minecraft:plains", "structure_overrides": []}

BAD = re.compile(r"Exception|Crash report|FATAL|/ERROR\]|UUID of added entity already exists|FAILED TO BIND|BUILD FAILED|error:")
DEAD = re.compile(r"Crash report|FATAL|BUILD FAILED|FAILED TO BIND")
SECTION = re.compile(r"SECTION (.+): (\d+) ms")


def enabled(mod, mods):
    """On in the pack, with every mod of ours that it needs (as the root build.gradle works it out)."""
    if not mods.get(mod): return False
    needs = json.loads((ROOT / "mods" / mod / "src/main/resources/fabric.mod.json").read_text())["depends"]
    return all(enabled(d, mods) for d in needs if d != "packcore" and (ROOT / "mods" / d / "build.gradle").exists())


def properties(kind, seed):
    want = {"level-seed": seed, "server-ip": "127.0.0.1", "server-port": 0,  # 0: any free port, so worktrees can run at once
            "online-mode": "false", "enforce-secure-profile": "false", "motd": "Self-tests",
            "max-tick-time": 300_000}  # a suite is one long tick, which the watchdog would stop
    if kind == "smoke":
        want |= {"level-type": "minecraft:flat", "generator-settings": json.dumps(FLAT, separators=(",", ":"))}
    return "".join(f"{k}={str(v).replace(':', chr(92) + ':')}\n" for k, v in want.items())


class Server:
    def __init__(self, kind, log):
        self.lines, self.log, self.problems, self.sections = queue.Queue(), open(log, "w"), [], []
        self.token = f"rgb2.run={kind}-{os.getpid()}-{time.time_ns()}"  # on the server's command line, to know it by
        self.p = subprocess.Popen(["./gradlew", f"-Ppack={PACK}", "--console=plain", "-q", ":runner:runServer", f"-PtestKind={kind}", f"-PtestRun={self.token}"], cwd=ROOT,
                                  stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, errors="replace")
        threading.Thread(target=self.read, daemon=True).start()

    def read(self):
        for line in self.p.stdout:
            self.log.write(line)
            self.log.flush()
            self.lines.put(line.rstrip("\n"))
        self.lines.put(None)

    def wait(self, pattern, seconds, what):
        """The first line that matches; None, with a problem noted, if the server dies or it takes too long."""
        end = time.monotonic() + seconds
        while True:
            try:
                line = self.lines.get(timeout=max(0.01, end - time.monotonic()))
            except queue.Empty:
                self.problems.append(f"TIMEOUT: {what} took more than {seconds} s")
                return None
            if line is None:
                self.problems.append(f"the server stopped before {what} was done")
                return None
            if m := SECTION.search(line):
                self.sections.append((int(m[2]), m[1]))
            # every suite logs its result twice, the second time as chat; a failed one is reported by itself
            elif BAD.search(line) and "_SELFTEST" not in line and "_WORLDGEN" not in line:
                self.problems.append(line)
            if re.search(pattern, line):
                return line
            if DEAD.search(line):
                return None

    def send(self, command):
        try:
            self.p.stdin.write(command + "\n")
            self.p.stdin.flush()
        except OSError:
            pass  # it is gone: wait() says so

    def stop(self):
        self.send("stop")
        end = time.monotonic() + STOP_SECONDS
        while time.monotonic() < end:
            try:
                line = self.lines.get(timeout=max(0.01, end - time.monotonic()))
            except queue.Empty:
                break
            if line is None:
                break
            if BAD.search(line):
                self.problems.append(line)
        try:
            self.p.wait(timeout=10)
        except subprocess.TimeoutExpired:
            self.problems.append("the server didn't stop when asked")
            # Gradle's daemon started it, so ending Gradle here wouldn't: this ends both, and no other run's
            subprocess.run(["pkill", "-KILL", "-f", self.token])
            self.p.wait()
        self.log.close()


def main():
    signal.signal(signal.SIGTERM, lambda *_: sys.exit(143))  # so that the server is stopped too
    kind = sys.argv[1] if len(sys.argv) > 1 else ""
    seed = sys.argv[2] if len(sys.argv) > 2 else "1"
    if kind not in SUITES or not re.fullmatch(r"-?\d+", seed) or len(sys.argv) > 3:
        sys.exit("usage: ./dev smoke|worldgen [seed]   (a whole number, default 1)")
    mods = json.loads((ROOT / "packs" / f"{PACK}.json").read_text()).get("mods", {})
    suites = [s for s in SUITES[kind] if enabled(s[0], mods)]
    run = ROOT / "runner" / f"run-{kind}"
    run.mkdir(parents=True, exist_ok=True)
    shutil.rmtree(run / "world", ignore_errors=True)
    (run / "eula.txt").write_text("eula=true\n")
    (run / "server.properties").write_text(properties(kind, seed))
    log = run / f"{kind}.log"

    began = time.monotonic()
    server, results = Server(kind, log), []
    try:
        if server.wait("Loading Minecraft", BUILD_SECONDS, "building") and server.wait(r"Done \(", START_SECONDS, "starting the server"):
            started = time.monotonic()
            for mod, marker, command, seconds in suites:
                t = time.monotonic()
                server.send(f"steady {seed}")
                server.send(command)
                line = server.wait(rf"\({mod}\) {marker} (PASS|FAIL)", seconds, marker)
                results.append((marker, time.monotonic() - t, line))
                if line is None:
                    break
        else:
            started = time.monotonic()
    finally:
        server.stop()

    ok = len(results) == len(suites) and all(r and " PASS" in r for _, _, r in results) and not server.problems
    name = kind.upper()
    print(f"{name} OK" if ok else f"{name} FAILED (seed {seed}) -- see {log.relative_to(ROOT)}")
    print(f"  {started - began:5.1f} s  build and start")
    for marker, seconds, line in results:
        verdict = line[line.index(marker) + len(marker) + 1:] if line else "NO RESULT"
        print(f"  {seconds:5.1f} s  {marker} {verdict.replace('; ', chr(10) + ' ' * 11 + '- ')}")
    if slow := [s for s in sorted(server.sections, reverse=True)[:5] if s[0] >= 1000]:
        print("  slowest: " + ", ".join(f"{n} {ms / 1000:.1f} s" for ms, n in slow))
    if server.problems:
        shown = list(dict.fromkeys(server.problems))
        print("\n".join("  ! " + p[:400] for p in shown[:15]) + (f"\n  ! and {len(shown) - 15} more" if len(shown) > 15 else ""))
    print(f"  {time.monotonic() - began:5.1f} s  in all")
    sys.exit(0 if ok else 1)


if __name__ == "__main__":
    main()
