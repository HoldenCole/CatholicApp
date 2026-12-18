#!/usr/bin/env python3
"""Render Divinum Officium's Office of the Dead (votive C9, Officium
Defunctorum) in each book the apps carry.

  do_dead_extract.py --do DO_ROOT --out DIR [--date 2027-01-18] [--jobs 4]

Vespers, Matins (three nocturns, the nine lessons and responsories) and
Lauds, in the Rubrics of 1960 (the apps' "1962"), the Reduced rubrics of
1955, Divino Afflatu (the apps' "pre-1955") and the Monastic Breviary of
1963, each rendered Latin beside English, Spanish and French exactly as
do_monastic_extract.py renders the monastic hours (DO_KEEP_J set), every
line a reader sees kept, rubrics included:

  DIR/<book>.json.gz  {"book", "version", "date", "hours": {hour: [{"name",
                       "rubric", "lat": [...], "en": [...], "es": [...], "fr": [...]}]},
                       "nocturns": [Matins of the Monday, Tuesday, Wednesday]}

The votive office does not change with the day, save one thing: where
Matins has a single nocturn (the Reduced rubrics of 1955), DO says the
first on Sunday, Monday and Thursday, the second on Tuesday and Friday,
the third on Wednesday and Saturday, so Matins is rendered on the Monday,
Tuesday and Wednesday of --date's week as well. --date (a Monday) only
gives DO a day to render on: a weekday per annum, not All Souls, which DO
renders as the day's own office with its own rules, and not a Saturday,
when DO's Divino Afflatu Matins takes its third lesson from the day's
Scripture. build_office_dead.py turns the dump into the apps' asset.
"""
import argparse, datetime, gzip, json, os, subprocess, sys
from concurrent.futures import ThreadPoolExecutor

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from do_monastic_extract import parse, DO_HOUR, LANGS  # noqa: E402

BOOKS = {
    "1962": "Rubrics 1960 - 1960",
    "1955": "Reduced - 1955",
    "pre1955": "Divino Afflatu - 1954",
    "monastic": "Monastic - 1963",
}
HOURS = ["vesperae", "matutinum", "laudes"]


def run_do(do_root, date, hour, version, lang2):
    q = ("date=%d-%d-%d&command=pray%s&version=%s&lang2=%s&expand=all&votive=C9"
         % (date.month, date.day, date.year, DO_HOUR[hour], version.replace(" ", "%20"), lang2))
    env = dict(os.environ, QUERY_STRING=q, REQUEST_METHOD="GET", DO_KEEP_J="1")
    p = subprocess.run(["perl", "officium.pl"], cwd=os.path.join(do_root, "web/cgi-bin/horas"),
                       env=env, capture_output=True, text=True, errors="replace", timeout=300)
    return p.stdout


def render_hour(args, book, hour):
    cols = {k: parse(run_do(args.do, args.date, hour, BOOKS[book], v)) for k, v in LANGS.items()}
    n = len(cols["en"])
    if any(len(c) != n for c in cols.values()):
        sys.stderr.write("row count differs: %s %s %s\n" % (book, hour, {k: len(c) for k, c in cols.items()}))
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


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--do", required=True)
    ap.add_argument("--out", required=True)
    ap.add_argument("--date", default="2027-01-18")
    ap.add_argument("--books", default=",".join(BOOKS))
    ap.add_argument("--jobs", type=int, default=4)
    args = ap.parse_args()
    args.date = datetime.date.fromisoformat(args.date)
    os.makedirs(args.out, exist_ok=True)
    books = args.books.split(",")
    monday = args.date - datetime.timedelta(days=args.date.weekday())
    week = [monday + datetime.timedelta(days=i) for i in range(3)]
    jobs = [(b, h, args.date) for b in books for h in HOURS] + [(b, "matutinum", d) for b in books for d in week]
    with ThreadPoolExecutor(max_workers=args.jobs) as ex:
        res = list(ex.map(lambda j: render_hour(argparse.Namespace(do=args.do, date=j[2]), j[0], j[1]), jobs))
    for b in books:
        hours = {h: res[jobs.index((b, h, args.date))] for h in HOURS}
        nocturns = [res[jobs.index((b, "matutinum", d))] for d in week]
        with gzip.open(os.path.join(args.out, b + ".json.gz"), "wt", encoding="utf-8") as f:
            json.dump({"book": b, "version": BOOKS[b], "date": args.date.isoformat(), "hours": hours,
                       "nocturns": nocturns}, f, ensure_ascii=False)
        print(b, {h: sum(len(s["lat"]) for s in hours[h]) for h in HOURS}, "lines")


if __name__ == "__main__":
    main()
