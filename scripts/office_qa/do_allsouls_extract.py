#!/usr/bin/env python3
"""Render Divinum Officium's All Souls days in each book the apps carry.

  do_allsouls_extract.py --do DO_ROOT --out DIR [--years 2025-2035] [--jobs 4]

For each year, every hour of 1, 2 and 3 November in the Rubrics of 1960
(the apps' "1962"), the Reduced rubrics of 1955, Divino Afflatu (the apps'
"pre-1955") and the Monastic Breviary of 1963, each rendered Latin beside
English, Spanish and French exactly as do_monastic_extract.py renders the
monastic hours (DO_KEEP_J set), every line a reader sees kept, rubrics
included:

  DIR/<book>/<yyyy-mm-dd>.json.gz  {"book", "version", "date",
                                    "hours": {hour: [{"name", "rubric", "lat": [...],
                                                      "en": [...], "es": [...], "fr": [...]}]}}

build_office_allsouls.py picks out of these the hours that belong to the
Office of the Dead (All Souls itself, which DO moves to the 3rd when the 2nd
is a Sunday, and the Vespers of the Dead on the evening before) and turns
them into the apps' asset.
"""
import argparse, datetime, gzip, json, os, re, subprocess, sys
from concurrent.futures import ThreadPoolExecutor

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from do_monastic_extract import parse, DO_HOUR, LANGS  # noqa: E402

BOOKS = {
    "1962": "Rubrics 1960 - 1960",
    "1955": "Reduced - 1955",
    "pre1955": "Divino Afflatu - 1954",
    "monastic": "Monastic - 1963",
}
HOURS = ["matutinum", "laudes", "prima", "tertia", "sexta", "nona", "vesperae", "completorium"]
# a line that is wholly a red italic title ("Conclusio specialis" before the
# Office of the Dead's conclusion) is a rubric, as do_monastic_extract reads
# DO's small red lines
RED_TITLE = re.compile(r"(^|<br\s*/?>)(\s*)<FONT COLOR=\"red\"><I>(Conclusio specialis|Conclusion spéciale)</I></FONT>(\s*)(?=<br)", re.M)


def run_do(do_root, date, hour, version, lang2):
    q = ("date=%d-%d-%d&command=pray%s&version=%s&lang2=%s&expand=all&votive=Hodie"
         % (date.month, date.day, date.year, DO_HOUR[hour], version.replace(" ", "%20"), lang2))
    env = dict(os.environ, QUERY_STRING=q, REQUEST_METHOD="GET", DO_KEEP_J="1")
    p = subprocess.run(["perl", "officium.pl"], cwd=os.path.join(do_root, "web/cgi-bin/horas"),
                       env=env, capture_output=True, text=True, errors="replace", timeout=300)
    return RED_TITLE.sub(lambda m: "%s%s<FONT SIZE='1' COLOR=\"red\">%s</FONT>%s" % m.groups(), p.stdout)


def render_hour(do_root, date, book, hour):
    cols = {k: parse(run_do(do_root, date, hour, BOOKS[book], v)) for k, v in LANGS.items()}
    n = len(cols["en"])
    if any(len(c) != n for c in cols.values()):
        sys.stderr.write("row count differs: %s %s %s %s\n" % (book, date, hour, {k: len(c) for k, c in cols.items()}))
    secs = []
    for i, ((name, rubric, lat), (en_name, en_rubric, en)) in enumerate(cols["en"]):
        sec = {"name": name, "rubric": rubric, "lat": lat, "en": en, "en_name": en_name, "en_rubric": en_rubric}
        for k in ("es", "fr"):
            if i < len(cols[k]):
                (_, _, lk), (vn, vr, v) = cols[k][i]
                sec[k] = v if lk == lat else None   # the Latin must match row for row
                sec[k + "_name"], sec[k + "_rubric"] = vn, vr
        secs.append(sec)
    return secs


def one(args, book, date):
    out = os.path.join(args.out, book, date.isoformat() + ".json.gz")
    if os.path.exists(out) and not args.force:
        return 0
    hours = {h: render_hour(args.do, date, book, h) for h in HOURS}
    os.makedirs(os.path.dirname(out), exist_ok=True)
    with gzip.open(out, "wt", encoding="utf-8") as f:
        json.dump({"book": book, "version": BOOKS[book], "date": date.isoformat(), "hours": hours}, f, ensure_ascii=False)
    return 1


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--do", required=True)
    ap.add_argument("--out", required=True)
    ap.add_argument("--years", default="2025-2035")
    ap.add_argument("--books", default=",".join(BOOKS))
    ap.add_argument("--jobs", type=int, default=4)
    ap.add_argument("--force", action="store_true")
    args = ap.parse_args()
    y0, y1 = (int(x) for x in args.years.split("-"))
    jobs = [(b, datetime.date(y, 11, d)) for b in args.books.split(",") for y in range(y0, y1 + 1) for d in (1, 2, 3)]
    with ThreadPoolExecutor(max_workers=args.jobs) as ex:
        n = sum(ex.map(lambda j: one(args, *j), jobs))
    print("rendered", n, "of", len(jobs), "book-days")


if __name__ == "__main__":
    main()
