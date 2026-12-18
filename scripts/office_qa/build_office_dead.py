#!/usr/bin/env python3
"""Build the apps' Office of the Dead from a Divinum Officium dump.

  build_office_dead.py --src DIR [--out DIR ...] [--report FILE] [--todo DIR]

DIR is the output of do_dead_extract.py: DO's votive Office of the Dead
(Commune C9) in each book, Vespers, Matins and Lauds, Latin beside English,
Spanish and French. As for the Monastic Breviary (build_office_monastic.py,
whose cutting and translation layers this reuses), the apps show DO's own
text: each hour is cut into the parts the Office views draw and stored
de-duplicated, byte-identically in both apps' asset folders:

  office_dead.json     {"texts": [[lat, en], ...], "parts": [...], "hours": [[part, ...], ...],
                        "books": {"1962"|"1955"|"pre1955"|"monastic": [vesperae, matutinum, laudes]},
                        "nocturns": {book: [Matins with the 1st, 2nd, 3rd nocturn]}}

"nocturns" is given for a book whose Matins has a single nocturn that
changes with the weekday (1955): the 1st on Sunday, Monday and Thursday,
the 2nd on Tuesday and Friday, the 3rd on Wednesday and Saturday; its
"books" Matins is the 1st.
  office_dead_es.json  [Spanish or null, aligned with "texts"]
  office_dead_fr.json  [French or null, likewise]

The vernacular of a text is, in order: a hand fix
(<language>-translation/office_dead_fixes_<code>.json, English in
scripts/office_dead_fixes_en.json, Latin -> text); DO's own column, never
DO's fallbacks (a line left in Latin, or English in the Spanish or French
column); then the translation the apps already give the same Latin (the
psalter, the Office's texts, the lesson tables). Each
hour opens with a heading of its own (Ad Vésperas, Ad Matutínum, Ad Laudes),
the three being shown on one page; DO's "Incipit {omittitur}" and
"Hymnus {omittitur}" markers (what the book leaves out) are not drawn.
"""
import argparse, gzip, json, os, re, sys
from collections import Counter

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import build_office_monastic as M  # noqa: E402

ROOT = M.ROOT
DEFAULT_OUT = M.DEFAULT_OUT
BOOKS = ["1962", "1955", "pre1955", "monastic"]
HOURS = ["vesperae", "matutinum", "laudes"]
HOUR_HEADING = {"vesperae": "Ad Vésperas", "matutinum": "Ad Matutínum", "laudes": "Ad Laudes"}
FIX_NAME = {k: "office_dead_fixes_%s.json" % k for k in M.VERN}
OMITTED = re.compile(r"\{omittitur\}\s*$")


def load_fixes():
    fixes = {}
    for k in M.VERN:
        p = os.path.join(M.FIX_DIR[k], FIX_NAME[k])
        fixes[k] = json.load(open(p, encoding="utf-8")) if os.path.exists(p) else {}
    return fixes


def keep(sec):
    """The section without DO's "X {omittitur}" markers (what the book omits)."""
    out = dict(sec)
    drop = [i for i, l in enumerate(sec["lat"]) if OMITTED.search(l)]
    if not drop:
        return out
    for k in ["lat"] + list(M.VERN):
        v = sec.get(k)
        if isinstance(v, list):
            # the vernacular column carries the same marker on the same row ("Start{omit}")
            out[k] = [l for i, l in enumerate(v) if not (i in drop or re.search(r"\{omit\w*\}\s*$", l or ""))] if k != "lat" else \
                [l for i, l in enumerate(v) if i not in drop]
    return out


def split_preces(parts):
    """The versicles DO prints straight after a psalm (the older books say
    Psalm 129 or 145 among the preces, then ℣. A porta ínferi …) as the
    versicle parts they are in the 1955 and 1960 books, not psalm verses."""
    out = []
    for kind, f in parts:
        v = f.get("v") or []
        end = next((i for i, l in enumerate(v) if l.lat.startswith("℟. Et lux perpétua")), None)
        if kind == "psalm" and end is not None and end + 1 < len(v) and v[end + 1].lat.startswith("℣."):
            out.append((kind, dict(f, v=v[:end + 1])))
            out.extend(M.cut({"name": ""}, v[end + 1:]))
        else:
            out.append((kind, f))
    return out


def vernacular_columns(b, fixes, app):
    """The English, Spanish and French of every text of bundle [b]: a hand fix;
    else DO's own column (never its fallbacks); else the apps' translation of
    the same Latin. Returns ({lang: [text or None]}, Counter of sources)."""
    cols = {k: [] for k in M.VERN}
    source = Counter()
    for ti, (lat, en, es, fr) in enumerate(b.texts):
        for k, do in (("en", en), ("es", es), ("fr", fr)):
            # a hand fix; else DO's own column (never its fallbacks); else the
            # apps' translation of the same Latin (the psalter, the Office's texts)
            if lat in fixes[k]:
                v, src = fixes[k][lat], "fix"
            elif do is not None:
                v, src = do, "do"
            elif k == "fr" and M.fold(M.split_mark(lat)[2]) == "amen":
                v, src = lat, "same"      # DO's French says Amen too
            elif app.unit(k, lat) is not None:
                v, src = app.unit(k, lat), "app"
            else:
                v, src = None, "none"
            if src == "none" and k != "es" and M.fold(M.split_mark(lat)[2]) in M.SAME_WORD:
                v, src = lat, "same"
            if src == "none" and k == "es" and M.fold(M.split_mark(lat)[2]) in M.SAME_WORD:
                v, src = M.split_mark(lat)[0] + " " + M.SAME_WORD[M.fold(M.split_mark(lat)[2])], "same"
            if src == "none" and M.REF_ONLY.match(lat):
                src = "label"
            if src == "none" and (ti not in b.content or not re.search(r"[a-zæœ]{3}", lat)):
                src = "label"
            source[(k, src)] += 1
            cols[k].append(v)
            if src == "none":
                b.missing[k] += 1
    return cols, source


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--src", required=True)
    ap.add_argument("--out", action="append")
    ap.add_argument("--report")
    ap.add_argument("--assets", default=DEFAULT_OUT[0])
    ap.add_argument("--todo")
    args = ap.parse_args()
    outs = args.out or DEFAULT_OUT
    b = M.Bundle()
    books, nocturns = {}, {}
    for book in BOOKS:
        p = os.path.join(args.src, book + ".json.gz")
        if not os.path.exists(p):
            sys.exit("missing " + p)
        doc = json.load(gzip.open(p, "rt", encoding="utf-8"))
        def hour(h, secs):
            ids = [b.part("heading", {"l": [M.Line(HOUR_HEADING[h], {k: None for k in M.VERN})]})]
            for sec in secs:
                sec = keep(sec)
                if not sec["lat"] and not sec["name"]:
                    continue
                for kind, f in split_preces(M.cut(sec, M.section_lines(sec))):
                    ids.append(b.part(kind, f))
            return b.hour(ids)
        books[book] = [hour(h, doc["hours"][h]) for h in HOURS]
        week = [hour("matutinum", secs) for secs in doc.get("nocturns") or []]
        if len(set(week)) > 1:
            if week[0] != books[book][1]:
                sys.exit("%s: Matins of --date is not the first nocturn's (render on a Monday)" % book)
            nocturns[book] = week
    cols, source = vernacular_columns(b, load_fixes(), M.AppIndex(args.assets))
    texts = [[lat, en] for lat, en in zip((t[0] for t in b.texts), cols["en"])]
    doc = json.dumps({"texts": texts, "parts": b.parts, "hours": b.hours, "books": books, "nocturns": nocturns},
                     ensure_ascii=False, separators=(",", ":"))
    for o in outs:
        open(os.path.join(o, "office_dead.json"), "w", encoding="utf-8").write(doc + "\n")
        for k in ("es", "fr"):
            open(os.path.join(o, "office_dead_%s.json" % k), "w", encoding="utf-8").write(
                json.dumps([M.clean_marks(v) for v in cols[k]], ensure_ascii=False, separators=(",", ":")) + "\n")
    print("books", list(books), "nocturns", nocturns, "hours", len(b.hours), "parts", len(b.parts), "texts", len(b.texts), "bytes", len(doc.encode()))
    print("texts without a translation:", dict(b.missing))
    print("sources:", dict(sorted(source.items())))
    missing = []
    for k in M.VERN:
        for ti, ((lat, *_), v) in enumerate(zip(b.texts, cols[k])):
            if v is None and ti in b.content and re.search(r"[a-zæœ]{3}", lat) and not M.REF_ONLY.match(lat):
                kind, label = b.role.get(ti, ("", ""))
                missing.append({"lang": k, "lat": lat, "kind": kind, "label": label, "en": cols["en"][ti]})
    if args.todo:
        os.makedirs(args.todo, exist_ok=True)
        json.dump(missing, open(os.path.join(args.todo, "todo_dead.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    if args.report:
        with open(args.report, "w", encoding="utf-8") as f:
            for m in missing:
                f.write("%s\t%s\n" % (m["lang"], m["lat"].replace("\n", " / ")))
    print("missing", Counter(m["lang"] for m in missing))


if __name__ == "__main__":
    main()
