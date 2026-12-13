#!/usr/bin/env python3
# summarize.py <segment dir> [target fps]: frame pacing from the SurfaceFlinger samples, the guest frame rate
# the core logs (xemu-fps), power, clocks, temperatures and the busiest threads of one segment written by run.sh.
import csv
import os
import statistics
import sys

d = sys.argv[1]
target = float(sys.argv[2]) if len(sys.argv) > 2 else 30.0


def presents():
    seen = set()
    try:
        rows = open(os.path.join(d, "sf_latency.txt")).read().splitlines()
    except FileNotFoundError:
        return []
    for r in rows:
        f = r.split()
        if len(f) != 3:
            continue
        actual = int(f[1])
        if 0 < actual < 2**62:
            seen.add(actual)
    return sorted(seen)


def frame_stats(ts):
    if len(ts) < 3:
        return "fps n/a (no SurfaceFlinger samples: wrong layer or nothing presented)"
    gaps = [(b - a) / 1e6 for a, b in zip(ts, ts[1:])]
    # A 1 s sampling hole longer than SurfaceFlinger's 128-frame window would read as one long frame
    gaps = [g for g in gaps if g < 1000]
    span = sum(gaps) / 1000
    fps = len(gaps) / span if span else 0
    budget = 1000 / target
    slow = sum(1 for g in gaps if g > budget * 1.5)
    worst = sorted(gaps)[-max(1, len(gaps) // 100):]
    return (f"fps {fps:.1f} (target {target:.0f}), slow frames {100 * slow / len(gaps):.1f}% "
            f"(>{budget * 1.5:.0f} ms), 1% worst {statistics.mean(worst):.0f} ms, "
            f"median {statistics.median(gaps):.1f} ms over {span:.0f} s")


def power():
    try:
        rows = list(csv.DictReader(open(os.path.join(d, "poll.csv"))))
    except FileNotFoundError:
        return "no poll.csv"
    rows = [r for r in rows if r.get("usb_mv") not in (None, "")]
    if not rows:
        return "no poll rows"

    def mean(k):
        return statistics.mean(float(r[k]) for r in rows)

    batt_w = statistics.mean(-float(r["batt_ma"]) * float(r["batt_mv"]) / 1e6 for r in rows)
    usb_w = statistics.mean(float(r["usb_ma"]) * float(r["usb_mv"]) / 1e6 for r in rows)
    on_usb = usb_w > 0.5
    # On the charger the battery receives what the device leaves: device draw = USB in - battery charge
    w = usb_w + batt_w if on_usb else batt_w
    src = "usb-batt" if on_usb else "battery"
    return (f"power {abs(w):.2f} W ({src}), gpu {mean('gpu_busy'):.0f}% @ {mean('gpu_mhz'):.0f} MHz, "
            f"cpu0 {mean('c0_mhz'):.0f} MHz, prime {mean('c6_mhz'):.0f} MHz, "
            f"cpu max {max(float(r['cpu_tmax']) for r in rows) / 1000:.0f} C, "
            f"gpu max {max(float(r['gpu_tmax']) for r in rows) / 1000:.0f} C, "
            f"board max {max(float(r['sys_tmax']) for r in rows) / 1000:.1f} C, "
            f"battery {float(rows[0]['batt_t']) / 10:.1f}->{float(rows[-1]['batt_t']) / 10:.1f} C")


def threads():
    def load(name):
        out = {}
        try:
            for line in open(os.path.join(d, name)):
                head, _, rest = line.partition(") ")
                if not rest:
                    continue
                tid, _, comm = head.partition(" (")
                f = rest.split()
                out[tid] = (comm, int(f[11]) + int(f[12]))
        except FileNotFoundError:
            pass
        return out

    a, b = load("threads_start.txt"), load("threads_end.txt")
    try:
        secs = float(open(os.path.join(d, "duration")).read())
    except (FileNotFoundError, ValueError):
        return ""
    busy = sorted(((b[t][1] - a[t][1], b[t][0]) for t in b if t in a), reverse=True)[:6]
    return "threads " + ", ".join(f"{c} {100 * j / 100 / secs:.0f}%" for j, c in busy if j > 0)


def guest_fps():
    # The core logs "<flips/s> fps (<n> flips in <ms> ms)" every 5 s (tag xemu-fps, hakuX-hle-fps for hakuX)
    vals = []
    try:
        for line in open(os.path.join(d, "fps.log"), errors="replace"):
            f = line.split("fps:", 1)[-1].split()
            if len(f) >= 2 and f[1] == "fps":
                vals.append(float(f[0]))
    except FileNotFoundError:
        pass
    return f", guest {statistics.mean(vals):.1f} fps (min {min(vals):.0f})" if vals else ""


def nv2a():
    # Per-flip ms of the FIFO thread's phases (hakuX-phase) and finishes per flip by reason (xemu-work Fin:)
    import re
    phase, fin = {}, {}
    try:
        for line in open(os.path.join(d, "nv2a.log"), errors="replace"):
            if "hakuX-phase:" in line:
                for k, v in re.findall(r"(\w+):([\d.]+)", line.split("hakuX-phase:")[1]):
                    phase.setdefault(k, []).append(float(v))
            elif "xemu-work:" in line and " Fin:" in line:
                for k, v in re.findall(r"([A-Za-z]+)(\d+)", line.split(" Fin:")[1]):
                    fin.setdefault(k, []).append(float(v))
    except FileNotFoundError:
        return ""
    if not phase:
        return ""
    m = {k: statistics.mean(v) for k, v in phase.items()}
    keys = ["Surf", "Tex", "Shd", "Draw", "Syn", "Fin", "Fen", "Idle", "Tot"]
    f = {k: statistics.mean(v) for k, v in fin.items()}
    fins = " ".join(f"{k}{v:.1f}" for k, v in f.items() if v >= 0.05)
    return "nv2a ms/flip " + " ".join(f"{k} {m[k]:.1f}" for k in keys if k in m) + (f", finishes/flip {fins}" if fins else "")


print(f"[{os.path.basename(os.path.normpath(d))}] {frame_stats(presents())}{guest_fps()}")
print(f"  {power()}")
t = threads()
if t:
    print(f"  {t}")
n = nv2a()
try:
    # Last display mode the game set (run.sh keeps the xemu-mode lines in mode.log)
    modes = [l.split("xemu-mode:")[1].strip() for l in open(os.path.join(d, "mode.log")) if "xemu-mode:" in l]
    if modes:
        n = (n + ", " if n else "") + modes[-1]
except FileNotFoundError:
    pass
if n:
    print(f"  {n}")
