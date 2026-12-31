#!/usr/bin/env python3
"""
Gives a chapter and verse to every Epistle and Gospel of the Missal files that
Divinum Officium leaves without one, by finding its Latin in the Vulgate the
app ships (bible_*.json). Existing references are not touched; they are used to
measure the method (--check).

    python3 scripts/library/fill_missal_refs.py [--check]
"""
import json, re, sys, unicodedata
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT = [ROOT / "Introibo/Resources", ROOT / "android/app/src/main/assets"]
FILES = ["missal_tempora.json", "missal_sanctoral.json"]
# The abbreviation Divinum Officium uses most for each book.
ABBR = dict(x.split("=") for x in """GEN=Gen EXO=Exod LEV=Lev NUM=Num DEU=Deut JOS=Jos JDG=Judic RUT=Ruth 1SA=1 Reg 2SA=2 Reg
1KI=3 Reg 2KI=4 Reg 1CH=1 Par 2CH=2 Par EZR=1 Esdr NEH=2 Esdr TOB=Tob JDT=Judith EST=Esth JOB=Job PSA=Ps PRO=Prov ECC=Eccle SNG=Cant
WIS=Sap SIR=Eccli ISA=Isa JER=Jer LAM=Thren BAR=Bar EZK=Ezech DAN=Dan HOS=Osee JOL=Joel AMO=Amos OBA=Abd JON=Jon MIC=Mich
NAM=Nah HAB=Hab ZEP=Soph HAG=Agg ZEC=Zach MAL=Malach 1MA=1 Mach 2MA=2 Mach MAT=Matt MRK=Marc LUK=Luc JHN=Joann ACT=Act ROM=Rom
1CO=1 Cor 2CO=2 Cor GAL=Gal EPH=Eph PHP=Phil COL=Col 1TH=1 Thess 2TH=2 Thess 1TI=1 Tim 2TI=2 Tim TIT=Tit PHM=Philem HEB=Hebr
JAS=Jac 1PE=1 Pet 2PE=2 Pet 1JN=1 Joann 2JN=2 Joann 3JN=3 Joann JUD=Jud REV=Apoc""".replace("\n", " ").replace(" Reg", "_Reg").replace(" Par", "_Par")
    .replace(" Esdr", "_Esdr").replace(" Mach", "_Mach").replace(" Cor", "_Cor").replace(" Thess", "_Thess").replace(" Tim", "_Tim")
    .replace(" Pet", "_Pet").replace(" Joann", "_Joann").split())
ABBR = {k: v.replace("_", " ") for k, v in ABBR.items()}
N = 4


def words(t):
    t = t.lower().replace("æ", "e").replace("œ", "e").replace("j", "i").replace("ae", "e").replace("oe", "e")
    t = "".join(c for c in unicodedata.normalize("NFD", t) if not unicodedata.combining(c))
    return re.findall(r"[a-z]+", t)


def index():
    grams, size = defaultdict(set), {}
    for b in json.load(open(OUT[0] / "bible_index.json")):
        for c, ch in enumerate(json.load(open(OUT[0] / f"bible_{b['id'].lower()}.json"))["lat"], 1):
            run = [(w, v) for v, t in enumerate(ch, 1) for w in words(t)]
            for v, t in enumerate(ch, 1): size[b["id"], c, v] = max(1, len(words(t)))
            for i in range(len(run) - N + 1):
                g = run[i:i + N]
                grams[tuple(w for w, _ in g)].add((b["id"], c, g[0][1], g[-1][1]))
    return grams, size


def locate(lat, grams, size, books=None):
    """[(book, chapter, first, last)…] for a reading, in order; [] when unsure."""
    w = words(lat.split("\n", 1)[-1])
    hit = defaultdict(set)
    for i in range(len(w) - N + 1):
        for b, c, v1, v2 in grams.get(tuple(w[i:i + N]), ()):
            if books and b not in books: continue
            for v in {v1, v2}: hit[b, c, v].add(i)
    # one book: the one with most of the text
    per = defaultdict(set)
    for (b, c, v), s in hit.items(): per[b, c] |= s
    if not per: return []
    best = max(per, key=lambda k: len(per[k]))
    book = best[0]
    keep = sorted(k for k, s in hit.items() if k[0] == book and len(per[k[0], k[1]]) >= max(3, 0.12 * len(per[best]))
                  and len(s) >= min(3, max(1, size[k] - N)) and len(s) / size[k] >= 0.3)
    out = []
    for _, c, v in keep:
        if out and out[-1][0] == c and v - out[-1][2] <= 1: out[-1][2] = v
        else: out.append([c, v, v])
    # A phrase repeated elsewhere in the book is dropped: each run must bring words of its own.
    spots, seen, good = {tuple(r): set().union(*[hit[book, r[0], v] for v in range(r[1], r[2] + 1)]) for r in out}, set(), []
    for r in sorted(spots, key=lambda r: -len(spots[r])):
        if len(spots[r] - seen) >= 0.5 * len(spots[r]): good.append(r); seen |= spots[r]
    out = sorted(good, key=lambda r: min(spots[r]))
    covered = len(set().union(*[hit[k] for k in keep])) if keep else 0
    return [(book, *r) for r in out] if covered >= 0.45 * max(1, len(w)) else []


def fmt(runs):
    s, chap = "", None
    for b, c, v1, v2 in runs:
        vs = f"{v1}-{v2}" if v2 > v1 else f"{v1}"
        s += f"{ABBR[b]} {c}:{vs}" if chap is None else (f", {vs}" if c == chap else f"; {c}:{vs}")
        chap = c
    return s


def parse(ref):
    m = re.match(r"^(?:\d\.? )?\w+\.? (\d+)[:,. ]+(\d+)(?:-(\d+))?$", ref)
    return m and (int(m[1]), int(m[2]), int(m[3] or m[2]))


GOSPELS = {"MAT", "MRK", "LUK", "JHN"}


def main():
    grams, size = index()
    # The same reading printed with its reference on another day.
    known = {}
    for f in FILES:
        for e in json.load(open(OUT[0] / f, encoding="utf8")).values():
            for r in (e.get("lectio"), e.get("evangelium")):
                if r and r.get("ref") and r.get("lat"): known.setdefault(tuple(words(r["lat"].split("\n", 1)[-1])), r["ref"])
    # "Behold a great priest", made of verses gathered from two chapters.
    ECCE = "Eccli 44:16-27; 45:3-20"
    check = "--check" in sys.argv
    same = near = other = 0
    unsure, added = [], {}
    for f in FILES:
        text = open(OUT[0] / f, encoding="utf8").read()
        d = json.loads(text)
        n = 0
        for key, entry in d.items():
            spots = [(s, entry.get(s)) for s in ("lectio", "evangelium")] + [("lesson", l.get("lectio")) for l in entry.get("lessons") or []]
            for s, r in spots:
                if not r or not r.get("lat"): continue
                runs = locate(r["lat"], grams, size, GOSPELS if s == "evangelium" else None)
                if r.get("ref"):
                    want = parse(r["ref"])
                    if not check or not want: continue
                    got = runs and (runs[0][1], runs[0][2], runs[-1][3])
                    if got == want: same += 1
                    elif got and got[0] == want[0] and abs(got[1] - want[1]) <= 1 and abs(got[2] - want[2]) <= 1: near += 1; print("  ~", key, s, r["ref"], "->", fmt(runs))
                    else: other += 1; print("  ", key, s, r["ref"], "->", fmt(runs))
                else:
                    w = tuple(words(r["lat"].split("\n", 1)[-1]))
                    ref = known.get(w) or (ECCE if w[:4] == ("ecce", "sacerdos", "magnus", "qui") else fmt(runs) if runs else None)
                    if ref: r["ref"] = ref; n += 1; added[ref] = added.get(ref, 0) + 1
                    else: unsure.append((key, s, r["lat"][:90]))
        if not check:
            for style in (dict(indent=2), dict(indent=1), dict(separators=(",", ":")), {}):
                if json.dumps(json.loads(text), ensure_ascii=False, **style) == text.rstrip("\n"): break
            else: raise SystemExit(f"{f}: unknown layout")
            new = json.dumps(d, ensure_ascii=False, **style) + ("\n" if text.endswith("\n") else "")
            for o in OUT: (o / f).write_text(new, encoding="utf8")
        print(f, n, "references", "would be" if check else "", "added")
    if check: print(f"measured on the known ones: {same} the same, {near} within a verse, {other} otherwise")
    print(added)
    print("not found:", unsure)


main()
