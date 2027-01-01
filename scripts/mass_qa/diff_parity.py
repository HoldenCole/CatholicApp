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
        # A second prayer carries its name in the heading or in the line under it.
        return ("P", it["lat"], it["eng"])
    def names(A, I):
        for x, y in zip(a["full"], i.get("steps", [])):
            if y["kind"] == "added":
                t = (x.get("label") or "") + "\n" + (x.get("ref") or "")
                if y["name"] not in t or y["nameEng"] not in t:
                    return y["name"], t
    def norm_ios(it):
        if it["kind"] == "ordinary":
            return ("O", it["title"], tuple(it["lat"]), tuple(it["eng"]))
        return ("P", it["lat"], it["eng"])
    A = [norm_and(x) for x in a["full"]]
    I = [norm_ios(x) for x in i.get("steps", [])]
    if A == I and names(A, I):
        bad += 1
        print(a["date"], "name of a second prayer:", names(A, I))
    if A != I:
        bad += 1
        for k, (x, y) in enumerate(zip(A, I)):
            if x != y:
                print(a["date"], "step", k, "android:", str(x)[:160], "| ios:", str(y)[:160]); break
        else:
            print(a["date"], "length", len(A), "vs", len(I))
print("days differing:", bad)
