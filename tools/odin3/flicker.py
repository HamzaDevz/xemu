#!/usr/bin/env python3
# flicker.py <video.mp4>: flicker rate of the 3D view. A spike is a frame-to-frame change above 1.8x the
# local median (+-15 frames) and above 15 (grey levels, mean over the frame); a glitch frame makes two
# (in and out). Prints spikes per second over the recording.
import subprocess, sys, numpy as np
W, H = 160, 90
v = sys.argv[1]
raw = subprocess.run(["ffmpeg", "-v", "error", "-i", v, "-fps_mode", "passthrough", "-vf",
                      f"scale={W}:{H},format=gray", "-f", "rawvideo", "-"], capture_output=True).stdout
f = np.frombuffer(raw, np.uint8).reshape(-1, H, W).astype(np.float32)[:, 14:72, :]
pts = [float(x) for x in subprocess.run(["ffprobe", "-v", "error", "-select_streams", "v", "-show_entries",
       "frame=pts_time", "-of", "csv=p=0", v], capture_output=True, text=True).stdout.split()]
dd = np.array([np.abs(f[i] - f[i - 1]).mean() for i in range(1, len(f))])
spikes = []
for i in range(len(dd)):
    med = np.median(dd[max(0, i - 15):i + 16])
    if dd[i] > 15 and dd[i] > 1.8 * med:
        spikes.append(i + 1)
secs = pts[-1] - pts[0]
print(f"{v.split('/')[-1]}: {len(f)} frames over {secs:.1f} s, median change {np.median(dd):.1f}, "
      f"{len(spikes)} spikes = {len(spikes)/secs:.2f}/s; at", " ".join("%.2f" % pts[i] for i in spikes))
