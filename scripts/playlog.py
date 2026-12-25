#!/usr/bin/env python3
"""Reads the play log of the app (setting "Play log").

  scripts/playlog.py pull              copy new sessions from the Thor to playlog/ (not in git)
  scripts/playlog.py show [session..]  summary, all sessions by default
  scripts/playlog.py open session n    load the savestate of mark n into the running game
"""
import csv
import json
import pathlib
import re
import statistics
import subprocess
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
SETTINGS = ROOT / "local.properties"
OWN_ID = re.search(r"^sorbetds\.applicationId=(\S+)", SETTINGS.read_text() if SETTINGS.exists() else "", re.M)
APP = (OWN_ID[1] if OWN_ID else "com.artemnovichkov.sorbetds") + ".dev"
REMOTE = f"/sdcard/Android/data/{APP}/files/playlog"
LOCAL = ROOT / "playlog"
BUDGET = 16.7
WINDOW = 10
FAST_FORWARD = 4


def adb(*args):
    return subprocess.run(["adb", *args], check=True, capture_output=True, text=True).stdout


def pull():
    LOCAL.mkdir(exist_ok=True)
    adb("pull", REMOTE + "/.", str(LOCAL))
    print(*sorted(p.name for p in LOCAL.iterdir() if p.is_dir()), sep="\n")


def read_csv(path):
    # The last line may be cut off if the app was killed.
    with open(path) as f:
        reader = csv.reader(f)
        names = next(reader)
        return [dict(zip(names, (float(v) if v else None for v in row))) for row in reader if len(row) == len(names)]


def percentile(values, p):
    values = sorted(values)
    return values[min(len(values) - 1, int(len(values) * p / 100))]


def clock(seconds):
    return f"{int(seconds) // 60}:{int(seconds) % 60:02d}"


def slope(points):
    """Per minute."""
    if len(points) < 3:
        return 0
    mx, my = statistics.mean(p[0] for p in points), statistics.mean(p[1] for p in points)
    return 60 * sum((x - mx) * (y - my) for x, y in points) / (sum((x - mx) ** 2 for x, _ in points) or 1)


def show(folder):
    events = [json.loads(line) for line in open(folder / "events.jsonl") if line.endswith("\n")]
    frames = read_csv(folder / "frames.csv")
    stats = read_csv(folder / "stats.csv")
    start = events[0]
    print(f"\n=== {folder.name}: {start['rom']}, {start['version']}")
    if len(frames) < 60:
        print("  почти нет кадров")
        return

    zero = frames[0]["t_ns"]
    played = 0
    for before, frame in zip([None] + frames, frames):
        frame["t"] = (frame["t_ns"] - zero) / 1e9
        frame["ms"] = frame["work_us"] / 1000
        frame["gap"] = (frame["t_ns"] - before["t_ns"]) / 1e6 if before else 0
        # A long gap with little work is a pause.
        frame["paused"] = frame["gap"] > 250 and before["work_us"] / 1000 < frame["gap"] / 2
        if not frame["paused"]:
            played += frame["gap"] / 1000
    normal = [f for f in frames if not int(f["flags"]) & FAST_FORWARD]
    print(f"  сыграно {clock(played)}, кадров {len(frames)}, из них перемотка {len(frames) - len(normal)}")
    if not normal:
        return

    work = [f["ms"] for f in normal]
    slow = [f for f in normal if f["ms"] > BUDGET]
    speed = [f["gap"] for f in normal if not f["paused"] and f["gap"]]
    print(f"  кадр p50/p95/p99/макс: {' / '.join(f'{percentile(work, p):.1f}' for p in (50, 95, 99))} / {max(work):.1f} мс, "
          f"{1000 / statistics.mean(speed):.1f} fps")
    print(f"  дольше {BUDGET} мс: {len(slow)} ({100 * len(slow) / len(normal):.2f}%)")

    if slow:
        cpu = sum(f["cpu_us"] > 700 * BUDGET for f in slow)
        print(f"    с новыми текстурами: {sum(f['textures'] > 0 for f in slow)}, упор в CPU: {cpu}, "
              f"полигонов в среднем {statistics.mean(f['polygons'] for f in slow):.0f} (везде {statistics.mean(f['polygons'] for f in normal):.0f})")
        windows = {}
        for frame in slow:
            windows.setdefault(int(frame["t"] // WINDOW), []).append(frame)
        print("    худшие места:")
        for window, found in sorted(windows.items(), key=lambda w: -sum(f["ms"] - BUDGET for f in w[1]))[:5]:
            print(f"      {clock(window * WINDOW)}  {len(found)} кадров, макс {max(f['ms'] for f in found):.1f} мс, "
                  f"текстур {sum(f['textures'] for f in found):.0f}")

    scenes = sum(f["scenes"] for f in normal)
    pairs, cuts = sum(f["interpolated"] for f in normal), sum(f["cuts"] for f in normal)
    if scenes:
        print(f"  3D-сцен {scenes:.0f}, с промежуточным кадром {100 * pairs / scenes:.0f}%, не сошлось {cuts:.0f}")

    def span(name):
        values = [s[name] for s in stats if s.get(name) is not None]
        return f"{min(values):.0f}–{max(values):.0f}" if values else "нет"

    print(f"  GPU {span('gpu_busy')}% на {span('gpu_mhz')} МГц, {span('gpu_c')} °C; батарея {span('battery_c')} °C, "
          f"заряд {span('battery_pct')}%; троттлинг {span('thermal')}")
    memory = [((s["t_ns"] - zero) / 1e9, s["pss_mb"]) for s in stats if s.get("pss_mb") is not None]
    if memory:
        print(f"  память {memory[0][1]:.0f} → {memory[-1][1]:.0f} МБ, после 2-й минуты {slope([m for m in memory if m[0] > 120]):+.1f} МБ/мин")

    settings = {}
    for event in events:
        at = clock(max(0, (event["t_ns"] - zero) / 1e9))
        if event["type"] == "settings":
            changed = {k: v for k, v in event["values"].items() if settings.get(k) != v}
            if settings:
                print(f"  {at}  настройки: {changed}")
            else:
                shown = {k: v for k, v in changed.items() if v not in (False, "", None)}
                print(f"  настройки: {shown}")
            settings = event["values"]
        elif event["type"] == "mark":
            t = (event["t_ns"] - zero) / 1e9
            near = [f["ms"] for f in normal if t - 10 <= f["t"] <= t]
            timing = f", 10 с до неё p95 {percentile(near, 95):.1f}, макс {max(near):.1f} мс" if near else ""
            print(f"  {at}  ОТМЕТКА {event['number']}{timing}: {folder / ('mark-%d' % event['number'])}")
    if events[-1]["type"] != "stop":
        print("  конца нет: приложение закрыто или упало")


def open_mark(name, number):
    path = f"/storage/emulated/0/Android/data/{APP}/files/playlog/{name}/mark-{number}/state.mln"
    print(adb("shell", "am", "broadcast", "-n", f"{APP}/me.magnum.melonds.debug.DebugCommandReceiver",
              "-a", f"{APP}.LOAD_STATE", "--es", "path", path).strip())


def main():
    command, *args = sys.argv[1:] or ["show"]
    if command == "pull":
        pull()
    elif command == "show":
        for folder in [LOCAL / a for a in args] or sorted(p for p in LOCAL.iterdir() if p.is_dir()):
            show(folder)
    elif command == "open" and len(args) == 2:
        open_mark(*args)
    else:
        sys.exit(__doc__)


main()
