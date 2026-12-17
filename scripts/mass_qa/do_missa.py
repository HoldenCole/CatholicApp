#!/usr/bin/env python3
"""Render Divinum Officium's Mass (missa.pl) from the command line and reduce
each day to its cells (Latin column + vernacular column), for comparison with
the app's Mass builders.

Usage:
  do_missa.py --do DO_CHECKOUT --out DIR --start 2026-11-29 --end 2027-11-27 \
      [--version 1962|1955|pre1955] [--lang English|Espanol|Francais] [TAG ...]

TAG is an extra date with an option: 2026-12-25@3 (third Mass),
2027-01-11@votive=C9 (daily Requiem).
Output: DIR/<tag>.json {"tag", "cells": [[latin lines]], "vern": [[vernacular lines]]}
"""
import argparse, datetime, html, json, os, re, subprocess
from concurrent.futures import ThreadPoolExecutor

VERSIONS = {"1962": "Rubrics 1960 - 1960", "1955": "Reduced - 1955", "pre1955": "Divino Afflatu - 1954"}


def run(do, date, version, lang, missa=1, votive="Hodie"):
    q = ("date=%d-%d-%d&command=praySanctaMissa&version=%s&lang2=%s&expand=all&votive=%s&missanumber=%d"
         % (date.month, date.day, date.year, version.replace(" ", "%20"), lang, votive, missa))
    env = dict(os.environ, QUERY_STRING=q, REQUEST_METHOD="GET")
    p = subprocess.run(["perl", "missa.pl"], cwd=os.path.join(do, "web/cgi-bin/missa"), env=env,
                       capture_output=True, text=True, timeout=180)
    return p.stdout


def clean(s):
    s = re.sub(r"<[^>]+>", "", s)
    return re.sub(r"\s+", " ", html.unescape(s)).strip()


def lines(cell):
    parts = [clean(x) for x in re.split(r"<br\s*/?>", cell)]
    parts = [re.sub(r"^Top Next\s*", "", p) for p in parts]
    return [p for p in parts if p]


def parse(t):
    cells, vern = [], []
    # Latin cells carry an ID; the vernacular cell follows without one.
    for m in re.finditer(r"<TD VALIGN='TOP' WIDTH='50%'( ID='\d+')?>(.*?)</TD>", t, re.S):
        if m.group(1):
            cells.append(lines(m.group(2))); vern.append([])
        elif cells:
            vern[-1] = lines(m.group(2))
    return cells, vern


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--do", required=True)
    ap.add_argument("--out", required=True)
    ap.add_argument("--start", required=True)
    ap.add_argument("--end", required=True)
    ap.add_argument("--version", default="1962")
    ap.add_argument("--lang", default="English")
    ap.add_argument("--jobs", type=int, default=8)
    ap.add_argument("tags", nargs="*")
    a = ap.parse_args()
    os.makedirs(a.out, exist_ok=True)
    tags = []
    d = datetime.date.fromisoformat(a.start)
    while d <= datetime.date.fromisoformat(a.end):
        tags.append(d.isoformat()); d += datetime.timedelta(days=1)
    tags += a.tags

    def one(tag):
        out = os.path.join(a.out, tag + ".json")
        if os.path.exists(out):
            return
        ds, _, rest = tag.partition("@")
        missa, votive = 1, "Hodie"
        if rest.isdigit():
            missa = int(rest)
        elif rest.startswith("votive="):
            votive = rest[7:]
        cells, vern = parse(run(a.do, datetime.date.fromisoformat(ds), VERSIONS[a.version], a.lang, missa, votive))
        json.dump({"tag": tag, "cells": cells, "vern": vern}, open(out, "w"), ensure_ascii=False, indent=0)

    with ThreadPoolExecutor(a.jobs) as ex:
        list(ex.map(one, tags))
    print("done", len(tags))


if __name__ == "__main__":
    main()
