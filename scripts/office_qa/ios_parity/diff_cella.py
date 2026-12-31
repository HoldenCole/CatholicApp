#!/usr/bin/env python3
"""The Cella tab on both platforms, day by day: diff_cella.py ANDROID_DIR IOS_DIR.

Both directories hold <language>.jsonl (CELLA_JSON_DIR of the Android
CellaJsonDump test and of the iOS harness). Exit status 1 on any difference.
"""
import collections
import json
import pathlib
import sys

android, ios = map(pathlib.Path, sys.argv[1:3])
bad = 0
for f in sorted(android.glob("*.jsonl")):
    a, i = ({r["day"][0]: r for r in map(json.loads, open(p))} for p in (f, ios / f.name))
    same = collections.Counter()
    if a.keys() != i.keys():
        bad += 1
        print(f.stem, "days differ:", len(a), len(i))
    for d in sorted(a.keys() & i.keys()):
        for k in ("items", "pages", "quotes"):
            x, y = a[d][k], i[d][k]
            if x == y:
                same[k] += len(x)
                continue
            bad += 1
            if bad > 20:
                continue
            print(f.stem, d, k, len(x), len(y))
            for p, q in zip(x, y):
                if p != q:
                    n = next((n for n, (u, v) in enumerate(zip(p, q)) if u != v), min(len(p), len(q)))
                    print("  android", repr(p[max(0, n - 60):n + 60]))
                    print("  ios    ", repr(q[max(0, n - 60):n + 60]))
                    break
    print(f.stem, len(a), "days and rites; the same:", dict(same))
print("differences:", bad)
sys.exit(1 if bad else 0)
