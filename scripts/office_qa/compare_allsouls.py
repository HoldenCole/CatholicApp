#!/usr/bin/env python3
"""The apps' All Souls hours against DO's renders, line by line, in every
book, year and language.

  compare_allsouls.py --src DIR [--assets DIR] [--show N]

DIR is do_allsouls_extract.py's output; --assets defaults to the Android
asset folder. For every hour build_office_allsouls.py takes from DO (All
Souls, and the evening before where DO prints it as of the Dead) the
bundle's parts are expanded into the lines a reader sees, each text in the
reader's language or, where none, the English and then the Latin (as
MonasticOffice.render shows it), and compared with DO's column. The
bundle must also hold exactly those hours. Exits 1 on any difference.

DO's own fallbacks are what DO shows, so they are compared as such: where
DO's column repeats the Latin or the English, the app shows the same.
"""
import argparse, json, os, re, sys, difflib
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import build_office_allsouls as A  # noqa: E402
import build_office_dead as D  # noqa: E402

ap = argparse.ArgumentParser()
ap.add_argument("--src", required=True)
ap.add_argument("--assets", default=A.M.DEFAULT_OUT[0])
ap.add_argument("--show", type=int, default=6)
args = ap.parse_args()

b = json.load(open(os.path.join(args.assets, "office_allsouls.json"), encoding="utf-8"))
cols = {"lat": [t[0] for t in b["texts"]], "en": [t[1] for t in b["texts"]]}
for k in ("es", "fr"):
    cols[k] = json.load(open(os.path.join(args.assets, "office_allsouls_%s.json" % k), encoding="utf-8"))


def T(i, lang):
    for k in (lang, "en", "lat"):
        if cols[k][i] is not None:
            return cols[k][i]
    return ""


def lines(t):
    return [x for x in (t or "").split("\n") if x.strip()]


def expand(hour_ids, lang):
    out = []
    for pid in hour_ids:
        p = b["parts"][pid]
        t = p["t"]
        if t == "heading":
            lab = cols["lat"][p["l"]]
            if re.match(r"^(Nocturnus [IV]+|Ad Nocturnum)$", lab):
                out.append(lab if lang == "lat" else T(p["l"], lang))
            continue
        if t == "antiphon":
            out.append("Ant. " + T(p["x"], lang))
            continue
        if t == "rubric":
            out += ["§ " + x if i == 0 else x for i, x in enumerate(lines(T(p["x"], lang)))]
            continue
        if t in ("psalm", "canticle"):
            out.append(T(p["l"], lang))
            out += [x for v in p.get("v", []) for x in lines(T(v, lang))]
            continue
        if t == "hymn":
            out.append(T(p["l"], lang))
        if t == "reading" and "f" in p:
            out.append(T(p["f"], lang))
        for key in ("x", "r"):
            if key in p:
                out += lines(T(p[key], lang))
    return out


def do_lines(sec, lang):
    sec = D.keep(sec)
    src = sec["lat"] if lang == "lat" else (sec.get(lang) or [])
    return [re.sub(r"\s*\[\d+\]$", "", l) for l in src if l.strip()]


bad = checked = 0
for book in A.BOOKS:
    want = A.selected(book, args.src)
    have = b["days"].get(book, {})
    if sorted(have) != sorted(d.isoformat() for d in want):
        bad += 1
        print("%s: the bundle's days %s are not DO's %s" % (book, sorted(have), sorted(d.isoformat() for d in want)))
    for date, hours in sorted(want.items()):
        row = have.get(date.isoformat(), {})
        if sorted(row) != sorted(hours):
            bad += 1
            print("%s %s: hours %s, DO's %s" % (book, date, sorted(row), sorted(hours)))
        for h, secs in hours.items():
            if h not in row:
                continue
            for lang in ("lat", "en", "es", "fr"):
                checked += 1
                a = expand(b["hours"][row[h]], lang)
                d = [l for sec in secs for l in do_lines(sec, lang)]
                if a != d:
                    diff = [x for x in difflib.unified_diff(d, a, lineterm="", n=0) if not x.startswith(("---", "+++", "@@"))]
                    bad += 1
                    print("%s %s %s %s: %d DO lines, %d app lines; %d differ" % (book, date, h, lang, len(d), len(a), len(diff)))
                    for x in diff[:args.show]:
                        print("     ", x[:150])
print("hour-languages checked:", checked, "differing:", bad)
sys.exit(1 if bad else 0)
