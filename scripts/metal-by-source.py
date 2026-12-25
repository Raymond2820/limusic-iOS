#!/usr/bin/env python3
"""Metal (GPU) memory of the app from an Instruments Game Memory trace (10.2a).

Record with --launch only: attaching Game Memory to a running Limusic froze the app (10.2a), and with
--attach its Metal tables stay empty anyway.
  xcrun xctrace record --template 'Game Memory' --device $IOS_DEVICE_UDID --time-limit 180s --output gm.trace --launch -- com.raymond.limusic
Then:
  scripts/metal-by-source.py gm.trace

Prints MTLDevice.currentAllocatedSize (max per 10 s), and the Metal resources still alive at the end, by
the first Skia/Compose frame that made them (GrMtlAttachment = Skia textures and render targets,
CMPMetalLayer = Compose's drawables, GrMtlBuffer = Skia buffers).
"""
import subprocess
import sys
import xml.etree.ElementTree as ET
from collections import defaultdict

Q = '/trace-toc/run[@number="1"]/data/table[@schema="{}"]'
MB = 1 << 20


def table(trace, schema):
    xml = subprocess.run(["xcrun", "xctrace", "export", "--input", trace, "--xpath", Q.format(schema)],
                         check=True, capture_output=True).stdout
    root = ET.fromstring(xml)
    ids = {e.get("id"): e for e in root.iter() if e.get("id") is not None}
    cols = [c.find("mnemonic").text for c in root.iter("col")]
    for row in root.iter("row"):
        yield dict(zip(cols, (ids[k.get("ref")] if k.get("ref") else k for k in row))), ids


def main():
    trace = sys.argv[1]
    per = defaultdict(int)
    for d, _ in table(trace, "metal-current-allocated-size"):
        t = int(d["end"].text) / 1e9
        per[int(t // 10) * 10] = max(per[int(t // 10) * 10], int(d["current-allocated-size"].text))
    print("MTLDevice.currentAllocatedSize, max per 10 s (MB):")
    print(" ".join(f"{k}s:{v / MB:.0f}" for k, v in sorted(per.items())))

    alive, freed = defaultdict(lambda: [0, 0]), [0, 0]
    keys = ("skgpu", "Gr", "Sk", "skia", "CMP", "kfun", "CA", "AV")
    for d, ids in table(trace, "metal-resource-allocations"):
        size = int(d["resource-size"].text) if d["resource-size"].tag != "sentinel" else 0
        if d["duration"].tag != "sentinel":  # has a lifetime: freed before the end
            freed[0] += size
            freed[1] += 1
            continue
        names = []
        if d["backtrace"].tag != "sentinel":
            names = [(ids[f.get("ref")] if f.get("ref") else f).get("name", "") for f in d["backtrace"].iter("frame")]
        src = next((n for n in names if any(x in n for x in keys)), names[2] if len(names) > 2 else "?")
        alive[src[:110]][0] += size
        alive[src[:110]][1] += 1
    print(f"alive at the end: {sum(s for s, _ in alive.values()) / MB:.1f} MB; freed during the trace: {freed[0] / MB:.1f} MB ({freed[1]})")
    for k, (s, n) in sorted(alive.items(), key=lambda kv: -kv[1][0])[:12]:
        print(f"{s / MB:8.1f} MB {n:>5}  {k}")


if __name__ == "__main__":
    main()
