#!/usr/bin/env python3
"""Memory by VM region type from an Instruments VM Tracker trace (10.2a).

Record on the iPhone (the app must be running; pid from `devicectl device info processes`):
  xcrun xctrace record --instrument 'VM Tracker' --device $IOS_DEVICE_UDID --attach <pid> --time-limit 10s --output vm.trace
Then:
  scripts/vm-by-type.py vm.trace [top-n]

Prints, per region type, dirty + swapped (compressed) MB, which is what counts toward the phys footprint,
plus resident and virtual MB. Regions nested inside a larger region of the same range are skipped so they
aren't counted twice.
"""
import subprocess
import sys
import xml.etree.ElementTree as ET
from collections import defaultdict

XPATH = '/trace-toc/run[@number="1"]/tracks/track[@name="VM Tracker"]/details/detail[@name="Regions Map"]'


def main():
    trace = sys.argv[1]
    top = int(sys.argv[2]) if len(sys.argv) > 2 else 25
    xml = subprocess.run(["xcrun", "xctrace", "export", "--input", trace, "--xpath", XPATH],
                         check=True, capture_output=True).stdout
    rows = []
    for row in ET.fromstring(xml).iter("row"):
        lo, hi = (int(x, 16) for x in row.get("address-range").split(" - "))
        rows.append((lo, hi, row))
    rows.sort(key=lambda r: (r[0], -r[1]))
    sums = defaultdict(lambda: [0, 0, 0, 0, 0])  # dirty, swapped, resident, virtual, count
    end = 0
    for lo, hi, row in rows:
        if hi <= end:  # nested in the previous region
            continue
        end = max(end, hi)
        s = sums[row.get("type")]
        s[0] += int(row.get("dirty-size"))
        s[1] += int(row.get("swapped-size"))
        s[2] += int(row.get("resident-size"))
        s[3] += int(row.get("virtual-size"))
        s[4] += 1
    mb = 1 << 20
    total = [sum(s[i] for s in sums.values()) for i in range(4)]
    print(f"{'type':<34}{'dirty+swap':>11}{'dirty':>9}{'swapped':>9}{'resident':>10}{'virtual':>10}{'n':>6}")
    for t, s in sorted(sums.items(), key=lambda kv: -(kv[1][0] + kv[1][1]))[:top]:
        print(f"{t:<34}{(s[0] + s[1]) / mb:>11.1f}{s[0] / mb:>9.1f}{s[1] / mb:>9.1f}{s[2] / mb:>10.1f}{s[3] / mb:>10.1f}{s[4]:>6}")
    print(f"{'TOTAL':<34}{(total[0] + total[1]) / mb:>11.1f}{total[0] / mb:>9.1f}{total[1] / mb:>9.1f}{total[2] / mb:>10.1f}{total[3] / mb:>10.1f}")


if __name__ == "__main__":
    main()
