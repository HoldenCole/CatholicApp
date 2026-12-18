#!/usr/bin/env python3
"""Build the apps' All Souls hours from a Divinum Officium dump.

  build_office_allsouls.py --src DIR [--out DIR ...] [--report FILE]

DIR is the output of do_allsouls_extract.py: every hour of 1, 2 and 3
November of each year in each book, Latin beside English, Spanish and French.
The Commemoration of All the Faithful Departed is the Office of the Dead with
its own lessons, little hours and Compline, and DO's rules for its days (moved
to the 3rd when the 2nd is a Sunday; in the older books its Vespers are those
of the following day; in Divino Afflatu the Compline of the Dead is said on
the evening before). As for the Monastic Breviary and the votive Office of
the Dead, the apps show DO's own text for those hours rather than assembling
them:

  - every hour of All Souls, the day whose Matins is of the Dead (DO's
    choice between the 2nd and the 3rd);
  - every hour of the day before that DO prints as of the Dead (its
    "Conclusio specialis": the Divino Afflatu Compline).

  office_allsouls.json     {"texts": [[lat, en], ...], "parts": [...], "hours": [[part, ...], ...],
                            "days": {"1962"|"1955"|"pre1955"|"monastic": {"yyyy-mm-dd": {hour: index}}}}
  office_allsouls_es.json  [Spanish or null, aligned with "texts"]
  office_allsouls_fr.json  [French or null, likewise]

The hours are cut with the Monastic builder. The vernacular is DO's column
as DO prints it, its own fallbacks included (a line it leaves in Latin, or in
English in the Spanish or French column), so the page is DO's page; only a
line DO's column lacks altogether falls back as for the Office of the Dead
(build_office_dead.vernacular_columns: a hand fix in
office_allsouls_fixes_<code>.json, else the apps' translation of the same
Latin). Written byte-identically to both apps.
"""
import argparse, datetime, glob, gzip, json, os, re, sys
from collections import Counter

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import build_office_monastic as M  # noqa: E402
import build_office_dead as D  # noqa: E402

BOOKS = ["1962", "1955", "pre1955", "monastic"]
HOURS = ["matutinum", "laudes", "prima", "tertia", "sexta", "nona", "vesperae", "completorium"]
FIX_NAME = {k: "office_allsouls_fixes_%s.json" % k for k in M.VERN}


def load_fixes():
    fixes = {}
    for k in M.VERN:
        p = os.path.join(M.FIX_DIR[k], FIX_NAME[k])
        fixes[k] = json.load(open(p, encoding="utf-8")) if os.path.exists(p) else {}
    return fixes


def lat_lines(secs):
    return [l for s in secs for l in s["lat"]]


def of_the_dead(secs):
    """DO prints the Office of the Dead's own conclusion in this hour."""
    return any(l in ("Conclusio specialis", "§ Conclusio specialis") for l in lat_lines(secs))


def all_souls(days):
    """Of {date: hours}, the date whose Matins is of the Dead (the Fidelium collect)."""
    hits = [d for d, h in days.items() if any(l.startswith("Fidélium, Deus") for l in lat_lines(h["matutinum"]))]
    if len(hits) != 1:
        sys.exit("All Souls not found once among %s: %s" % (sorted(days), hits))
    return hits[0]


def selected(book, src):
    """{date: {hour: secs}} of the hours the apps take from DO, for every year of the dump."""
    by_year = {}
    for p in sorted(glob.glob(os.path.join(src, book, "*.json.gz"))):
        doc = json.load(gzip.open(p, "rt", encoding="utf-8"))
        d = datetime.date.fromisoformat(doc["date"])
        by_year.setdefault(d.year, {})[d] = doc["hours"]
    out = {}
    for year, days in sorted(by_year.items()):
        if sorted(x.day for x in days) != [1, 2, 3]:
            sys.exit("%s %d: the dump needs 1, 2 and 3 November" % (book, year))
        day = all_souls(days)
        out[day] = dict(days[day])
        eve = day - datetime.timedelta(days=1)
        for h in HOURS:
            if of_the_dead(days[eve][h]):
                out.setdefault(eve, {})[h] = days[eve][h]
    return out


def section_lines(sec):
    """The section's lines with DO's columns as DO prints them, its own
    fallbacks included (a line left in Latin, or in English in the Spanish or
    French column): on these days the apps show exactly DO's page."""
    cols = {k: M.align(sec["lat"], sec.get(k)) for k in M.VERN}
    # where DO prints the section but nothing beside a Latin line (its
    # translation runs two Latin lines into one, or leaves a rubric out), the
    # apps show nothing there either: "" (None is a column DO did not print)
    return [M.Line(lat, {k: cols[k][i] if cols[k][i] is not None else ("" if sec.get(k) else None) for k in M.VERN})
            for i, lat in enumerate(sec["lat"])]


_text_part = M.text_part


def text_part(name, run):
    """As the Monastic builder's, but a lesson that opens with its title before
    the reference ("De Epístola prima beáti Pauli …", "1 Cor 15:12-22", …)
    keeps DO's order as one text (the views draw a reading's reference first)."""
    kind, f = _text_part(name, run)
    if kind == "reading" and f.get("f") and len(run) > 1 and f["f"][0] is run[1]:
        return kind, {"lab": f["lab"], "x": run}
    return kind, f


M.text_part = text_part   # cut() calls it by name


class Bundle(M.Bundle):
    def run(self, lines, sep="\n"):
        """As the Monastic bundle's, but a text DO prints nothing beside stays "" (not None)."""
        lat = sep.join(l.lat for l in lines)
        vern = {}
        for k in M.VERN:
            vals = [l.v.get(k) for l in lines]
            out = []
            for v, l in zip(vals, lines):
                if v:
                    out.append(v)
                elif l.lat == "" and out and out[-1] != "":
                    out.append("")
            joined = sep.join(out).strip("\n")
            vern[k] = joined if joined else ("" if "" in vals else None)
        return self.text(lat, vern)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--src", required=True)
    ap.add_argument("--out", action="append")
    ap.add_argument("--report")
    ap.add_argument("--assets", default=M.DEFAULT_OUT[0])
    args = ap.parse_args()
    outs = args.out or M.DEFAULT_OUT
    b = Bundle()
    days = {}
    for book in BOOKS:
        days[book] = {}
        for date, hours in sorted(selected(book, args.src).items()):
            row = {}
            for h in HOURS:
                if h not in hours:
                    continue
                ids = []
                for sec in hours[h]:
                    sec = D.keep(sec)
                    if not sec["lat"] and not sec["name"]:
                        continue
                    for kind, f in D.split_preces(M.cut(sec, section_lines(sec))):
                        ids.append(b.part(kind, f))
                row[h] = b.hour(ids)
            days[book][date.isoformat()] = row
    cols, source = D.vernacular_columns(b, load_fixes(), M.AppIndex(args.assets))
    texts = [[lat, en] for lat, en in zip((t[0] for t in b.texts), cols["en"])]
    doc = json.dumps({"texts": texts, "parts": b.parts, "hours": b.hours, "days": days},
                     ensure_ascii=False, separators=(",", ":"))
    for o in outs:
        open(os.path.join(o, "office_allsouls.json"), "w", encoding="utf-8").write(doc + "\n")
        for k in ("es", "fr"):
            open(os.path.join(o, "office_allsouls_%s.json" % k), "w", encoding="utf-8").write(
                json.dumps([M.clean_marks(v) for v in cols[k]], ensure_ascii=False, separators=(",", ":")) + "\n")
    print("days", {k: len(v) for k, v in days.items()}, "hours", len(b.hours), "parts", len(b.parts),
          "texts", len(b.texts), "bytes", len(doc.encode()))
    print("sources:", dict(sorted(source.items())))
    missing = [(k, lat) for k in M.VERN for ti, ((lat, *_), v) in enumerate(zip(b.texts, cols[k]))
               if v is None and ti in b.content and re.search(r"[a-zæœ]{3}", lat) and not M.REF_ONLY.match(lat)]
    print("missing", Counter(k for k, _ in missing))
    if args.report:
        with open(args.report, "w", encoding="utf-8") as f:
            for k, lat in missing:
                f.write("%s\t%s\n" % (k, lat.replace("\n", " / ")))


if __name__ == "__main__":
    main()
