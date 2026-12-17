#!/usr/bin/env python3
"""Compare the Mass the iOS data layer assembles (MassPlan.steps, dumped by
scripts/office_qa/ios_parity with MASS_JSON_DIR) with the Android one
(MassAuditDump "full" items): same sections, same order, same Latin and
vernacular text.

Usage: diff_parity.py IOS_DIR/<rite> ANDROID_DIR/<rite>
"""
import glob, json, os, sys

ios_dir, and_dir = sys.argv[1], sys.argv[2]
bad = 0
for f in sorted(glob.glob(os.path.join(and_dir, "*.json"))):
    a = json.load(open(f))
    p = os.path.join(ios_dir, os.path.basename(f))
    if not os.path.exists(p):
        print("missing on iOS:", a["date"]); bad += 1; continue
    i = json.load(open(p))
    if (a.get("proper") or {}).get("slug") != i.get("proper"):
        print(a["date"], "proper", (a.get("proper") or {}).get("slug"), "vs", i.get("proper")); bad += 1; continue
    def norm_and(it):
        if it["kind"] == "ordinary":
            return ("O", it["title"], tuple(it["lat"]), tuple(it["eng"]))
        return ("P", it["lat"], it["eng"])
    def norm_ios(it):
        if it["kind"] == "ordinary":
            return ("O", it["title"], tuple(it["lat"]), tuple(it["eng"]))
        return ("P", it["lat"], it["eng"])
    A = [norm_and(x) for x in a["full"]]
    I = [norm_ios(x) for x in i.get("steps", [])]
    if A != I:
        bad += 1
        for k, (x, y) in enumerate(zip(A, I)):
            if x != y:
                print(a["date"], "step", k, "android:", str(x)[:160], "| ios:", str(y)[:160]); break
        else:
            print(a["date"], "length", len(A), "vs", len(I))
print("days differing:", bad)
