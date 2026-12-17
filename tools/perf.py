#!/usr/bin/env python3
"""Frame times of FastTV on a TV, per operation: presses remote keys over ADB, then reads
`dumpsys gfxinfo app.fasttv.launcher framestats`.

  python3 tools/perf.py <adb serial> [scenario ...]        e.g. 192.168.1.73:5555 row cc

Scenarios: row, row_hold, grid, grid_hold, cc, wallpaper, menu, idle, saver, cold.
Use 'compare' on the desktop for a JSONL version record (three cold launches and three rows).
Use 'studio' from a focused suite or outline card for repeated horizontal preview sweeps.
Use 'gallery' only after checking the navigation and starting state described in docs/PERFORMANCE.md.
Per scenario it prints the system's own summary (frames, janky, p50/p90/p99, in whole ms, all
frames since the reset) and, from the last 120 frames' timestamps: med / q90 / max (vsync to frame
done), ui (vsync to the main thread handing over), rt (render thread) and gpu (GPU after swap;
Android 9+). A frame budget at 60 Hz is 16.7 ms; on a weak TV GPU the gpu column decides.

Before measuring, install the standard release with its matching DM, check speed-profile
and bring Home to the front. The wallpaper scenario assumes the Xiaomi MiTV-MFTR0 Control
Center layout (four rows down from Inputs: brightness, app icon size,
dock size, Personalize); check with a screenshot when the dock is hidden or on other TVs. It only moves focus over the wallpaper cards,
never presses OK on them. Each `input keyevent` starts a Java process on the TV, which a 2-core
box feels; compare runs on the same TV only.
"""
import argparse
import json
import re
import statistics
import subprocess
import time

PKG = "app.fasttv.launcher"
ACTIVITY = f"{PKG}/app.orchard.tv.MainActivity"
S = None


def sh(cmd, timeout=300):
    return subprocess.run(["adb", "-s", S, "shell", cmd], capture_output=True, check=True,
                          encoding="utf-8", errors="replace", timeout=timeout).stdout


def keys(seq, gap=0.25):
    """Keycodes, 'burst:<code>x<n>' (one `input` call, as fast as it goes) or ('sleep', s), run in
    one shell on the TV so the pace does not depend on the computer's link."""
    parts = []
    for k in seq:
        if isinstance(k, tuple):
            parts.append(f"sleep {k[1]}")
            continue
        if str(k).startswith("burst:"):
            code, n = k[6:].split("x")
            parts.append("input keyevent " + " ".join([code] * int(n)))
        else:
            parts.append(f"input keyevent {k}")
        parts.append(f"sleep {gap}")
    sh("; ".join(parts))


def pct(xs, p):
    xs = sorted(xs)
    return xs[min(len(xs) - 1, int(round(p / 100 * (len(xs) - 1))))]


def collect():
    out = sh(f"dumpsys gfxinfo {PKG} framestats")
    r = {}
    for key, rx in [("frames", r"Total frames rendered: (\d+)"), ("janky", r"Janky frames: (\d+)"),
                    ("p50", r"50th percentile: (\d+)ms"), ("p90", r"90th percentile: (\d+)ms"),
                    ("p99", r"99th percentile: (\d+)ms")]:
        found = re.findall(rx, out)
        if found:
            r[key] = int(found[0])  # the first block is the whole app's
    start = re.search(r"Stats since: (\d+)ns", out)
    end = re.search(r"Uptime: (\d+)", out)
    if start and end and "frames" in r:
        seconds = int(end[1]) / 1000 - int(start[1]) / 1e9
        if seconds > 0:
            r["render_fps"] = round(r["frames"] / seconds, 2)
    total, ui, rt, gpu = [], [], [], []
    for block in re.findall(r"---PROFILEDATA---\n(.*?)---PROFILEDATA---", out, re.S):
        lines = [l for l in block.strip().splitlines() if l.strip()]
        if not lines:
            continue
        ix = {h: i for i, h in enumerate(lines[0].rstrip(",").split(","))}
        for line in lines[1:]:
            try:
                v = [int(x) for x in line.rstrip(",").split(",")]
            except ValueError:
                continue
            if v[ix["Flags"]] & 9:  # window changed, or a skipped frame
                continue
            ms = lambda a, b: (v[ix[b]] - v[ix[a]]) / 1e6
            total.append(ms("IntendedVsync", "FrameCompleted"))
            ui.append(ms("IntendedVsync", "SyncQueued"))
            rt.append(ms("SyncStart", "SwapBuffers"))
            if "GpuCompleted" in ix and v[ix["GpuCompleted"]] > 0:
                gpu.append(ms("SwapBuffers", "GpuCompleted"))
    if total:
        r.update(med=round(statistics.median(total), 1), q90=round(pct(total, 90), 1), max=round(max(total), 1),
                 ui=round(statistics.median(ui), 1), rt=round(statistics.median(rt), 1))
    if gpu:
        r.update(gpu=round(statistics.median(gpu), 1), gpu90=round(pct(gpu, 90), 1))
    return r


R, L, U, D, C, B, M = 22, 21, 19, 20, 23, 4, 82

SCENARIOS = {
    # Focus along the top row and back, at a remote's pace.
    "row": lambda: keys([R] * 6 + [L] * 6, gap=0.3),
    # A held key.
    "row_hold": lambda: keys(["burst:22x6", "burst:21x6"], gap=0.5),
    # Into the grid and back up (the page scrolls; a film stops and starts).
    "grid": lambda: keys([D, D, D, U, U, U], gap=0.6),
    # Fast repeated Down to the bottom, then Up to the top, including animation retargeting.
    "grid_hold": lambda: keys(["burst:20x6", "burst:19x6"], gap=0.5),
    # Control Center from the status pill: along its top buttons and down; never left or right on
    # the sliders, which would change their settings.
    "cc": lambda: keys([U, C, ("sleep", 1.5), R, R, L, L, D, D, D, U, U, U, B, ("sleep", 1)], gap=0.4),
    # Personalize, opened from Control Center: along the wallpaper cards, down and back, closed.
    "wallpaper": lambda: keys([U, C, ("sleep", 1.5), D, D, D, D, C, ("sleep", 2), R, R, R, L, L, L, D, D, U, U,
                               B, ("sleep", 1), B, ("sleep", 1)], gap=0.4),
    # The focused app's menu (Menu key), down and back, closed.
    "menu": lambda: keys([M, ("sleep", 1.2), D, D, U, U, B, ("sleep", 1)], gap=0.4),
    # Home left alone for 8 s: nothing should draw once a film has faded in.
    "idle": lambda: keys([("sleep", 8)]),
    # With a film wallpaper: the film fades in after 10 s on the top row and plays on, glass
    # samples swapping under the plate (needs Home in front and the film chosen; `film_*` reset
    # the counters only once the film has had time to start).
    "film_idle": lambda: keys([("sleep", 20)]),
    # The first keys on a playing film: it stops, its frame is fetched, focus moves.
    "film_row": lambda: keys([R] * 6 + [L] * 6, gap=0.3),
    # The screensaver coming in, 8 s of it, and a key back.
    "saver": lambda: (sh(f"am start -a {PKG}.PREVIEW_SCREENSAVER -n {ACTIVITY}"), keys([("sleep", 8), D, ("sleep", 2)])),
}


def cold():
    sh(f"am force-stop {PKG}")
    time.sleep(1)
    m = re.search(r"TotalTime: (\d+)", sh(f"am start -W -n {ACTIVITY}"))
    time.sleep(4)
    return int(m.group(1)) if m else None


def memory():
    """PSS in MiB by process ID (some vendor builds ignore a package-name filter)."""
    pid = sh(f"pidof {PKG}").strip()
    if not pid.isdecimal():
        raise RuntimeError("Missing FastTV process")
    dump = sh(f"dumpsys meminfo {pid}")
    if f"[{PKG}]" not in dump:
        raise RuntimeError("FastTV process changed")
    def mib(pattern):
        match = re.search(pattern, dump)
        if not match:
            raise RuntimeError("No matching memory counter")
        return round(int(match[1]) / 1024, 2)
    return dict(pid=int(pid), pss=mib(r"(?m)^ +TOTAL +([0-9]+)"),
                native=mib(r"(?m)^ +Native Heap +([0-9]+)"))


def guard():
    if ACTIVITY not in sh("dumpsys window | grep mCurrentFocus"):
        raise RuntimeError("Stopped because FastTV is not in front")


def record(version, scenario, **fields):
    print(json.dumps(dict(version=version, scenario=scenario, **fields)), flush=True)


def compare(version):
    for run in range(3):
        guard()
        elapsed = cold()
        if elapsed is None:
            raise RuntimeError("No cold launch time")
        record(version, "cold", run=run + 1, launch_ms=elapsed, **memory())
    time.sleep(6)
    for run in range(3):
        guard()
        sh(f"dumpsys gfxinfo {PKG} reset")
        SCENARIOS["row"]()
        time.sleep(.6)
        record(version, "row", run=run + 1, **collect(), **memory())


def studio(version, rounds):
    """Start on a focused grid item. Move only, leaving the saved look untouched."""
    guard()
    pid = memory()["pid"]
    began = time.monotonic()

    def check():
        guard()
        if sh(f"pidof {PKG}").strip() != str(pid):
            raise RuntimeError("FastTV restarted")

    def sample(stage, frames=False):
        check()
        metrics = collect() if frames else {}
        counters = memory()
        if counters["pid"] != pid:
            raise RuntimeError("FastTV restarted")
        record(version, "studio", stage=stage, seconds=round(time.monotonic() - began, 1),
               **counters, **metrics)

    sample("start")
    for run in range(rounds):
        check()
        sh(f"dumpsys gfxinfo {PKG} reset")
        keys(["burst:22x5", "burst:22x4", "burst:21x4", "burst:21x5"], gap=.58)
        sample(run + 1, frames=True)
    time.sleep(7)
    sample("settled")


def gallery(version, rounds):
    """Horizontal tabs, video wallpaper, clock saver. D-pad and Back only, never apply."""
    pid = memory()["pid"]
    began = time.monotonic()

    def sample(stage):
        guard()
        counters = memory()
        if counters["pid"] != pid:
            raise RuntimeError("FastTV restarted")
        record(version, stage, seconds=round(time.monotonic() - began, 1), **counters)

    def browse(sequence):
        guard()
        keys(sequence, gap=.17)

    photos = [R, R, "burst:21x2", "burst:22x2", L, L]
    sample("start")
    for run in range(rounds):
        if run:
            browse([B, B, L, D, B, L, D])
        browse(photos)
        sample("wallpaper")
        browse([B, B, R, D, L, L, D])
        browse(photos)
        sample("screensaver")
    browse([B] * 4)
    time.sleep(8)
    sample("exit8")
    time.sleep(27)
    sample("exit35")


def main():
    global S
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("serial")
    parser.add_argument("scenarios", nargs="*", help="compare, gallery, studio, cold or a scenario name")
    parser.add_argument("--rounds", type=int, default=4)
    args = parser.parse_args()
    S = args.serial
    names = args.scenarios or list(SCENARIOS) + ["cold"]
    if args.rounds < 1 or set(names) - set(SCENARIOS) - {"cold", "compare", "gallery", "studio"}:
        parser.error("Check the scenario names and positive round count")
    if {"compare", "gallery", "studio"}.intersection(names) and len(names) != 1:
        parser.error("Run compare, gallery and studio separately, from their required starting screens")
    version = re.search(r"versionName=(\S+)", sh(f"dumpsys package {PKG}"))[1]
    if names == ["compare"]:
        return compare(version)
    if names == ["studio"]:
        return studio(version, args.rounds)
    if names == ["gallery"]:
        return gallery(version, args.rounds)
    for name in names:
        guard()
        if name == "cold":
            print("cold", "start ms:", [cold() for _ in range(3)], flush=True)
            continue
        sh(f"am start -W -n {ACTIVITY}")
        time.sleep(14 if name.startswith("film_") else 2.5)
        guard()
        sh(f"dumpsys gfxinfo {PKG} reset")
        SCENARIOS[name]()
        time.sleep(1)
        print(name, collect(), flush=True)
        guard()
        sh(f"am start -W -n {ACTIVITY}")


if __name__ == "__main__":
    main()
