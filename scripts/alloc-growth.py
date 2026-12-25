#!/usr/bin/env python3
"""What an attached Allocations recording added and kept (10.2a).

Record (Allocations can attach to a running Limusic; Game Memory can't, see metal-by-source.py):
  xcrun xctrace record --template 'Allocations' --device $IOS_DEVICE_UDID --attach <pid> --time-limit 20m --output a.trace
  xcrun xctrace export --input a.trace --xpath '/trace-toc/run[@number="1"]/tracks/track[@name="Allocations"]/details/detail[@name="Allocations List"]' > a.xml
Then:
  scripts/alloc-growth.py a.xml

Counts allocations made during the recording and still live at its end (those alive at attach have timestamp
00:00.000.000 and are left out): MB per minute, then by category, responsible caller and the first five
non-allocator frames. "VM: JS VM Reservations" and "VM: Stack" are mostly virtual (not footprint); compare
with scripts/vm-by-type.py before and after. Instruments' own overhead shows as "Performance Tool Data" there.
"""
import sys, re, xml.etree.ElementTree as ET
from collections import defaultdict
frames = {}
by_cat = defaultdict(lambda: [0, 0]); by_caller = defaultdict(lambda: [0, 0]); by_stack = defaultdict(lambda: [0, 0]); by_min = defaultdict(int)
total = 0
def ts(s):
    m, rest = s.split(':'); sec = rest.split('.')
    return int(m) * 60 + int(sec[0]) + int(sec[1]) / 1000
skip = re.compile(r'^(malloc|calloc|realloc|_malloc|operator new|sk_malloc|mi_|_mzone|szone|nanov2|_realloc|malloc_zone|_os_|default_zone|_xzm|xzm_|<Call)')
for ev, el in ET.iterparse(sys.argv[1], events=('end',)):
    if el.tag == 'frame' and el.get('id') and el.get('name'):
        frames[el.get('id')] = el.get('name')
    if el.tag != 'row':
        continue
    if el.get('live') == 'true' and el.get('timestamp') != '00:00.000.000':
        size = int(el.get('size')); t = ts(el.get('timestamp'))
        total += size; by_min[int(t // 60)] += size
        for d, k in ((by_cat, el.get('category')), (by_caller, el.get('responsible-library', '') + ' ' + el.get('responsible-caller', ''))):
            d[k][0] += size; d[k][1] += 1
        names = []
        for f in el.iter('frame'):
            n = f.get('name') or frames.get(f.get('ref'), '?')
            if not skip.match(n): names.append(n[:70])
            if len(names) >= 5: break
        k = ' < '.join(names); by_stack[k][0] += size; by_stack[k][1] += 1
    el.clear()
mb = 2 ** 20
print(f'live, made during the recording: {total / mb:.1f} MB')
print('per minute:', ' '.join(f'{m}:{by_min[m] / mb:.1f}' for m in sorted(by_min)))
for title, d, n in (('category', by_cat, 12), ('responsible caller', by_caller, 15), ('stack', by_stack, 15)):
    print(f'--- by {title}')
    for k, (s, c) in sorted(d.items(), key=lambda kv: -kv[1][0])[:n]:
        print(f'{s / mb:8.2f} MB {c:>7}  {k[:300]}')
