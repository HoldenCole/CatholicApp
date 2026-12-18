#!/usr/bin/env python3
"""Render Divinum Officium's 1963 Monastic Office for a span of dates.

  do_monastic_extract.py --do DO_ROOT --out DIR --start 2024-01-01 --end 2030-12-31 [--jobs 8]

The monastic Office is not re-derived by rule in the apps: like the Matins
lessons of the Roman books (build_office_lessons.py), the apps show what
Divinum Officium itself prints for the day. Every hour of every date is
rendered three times (Latin beside English, Spanish and French) and kept,
section by section, as the lines a reader sees:

  DIR/<yyyy-mm-dd>.json.gz  {"date", "hours": {hour: [{"name", "rubric",
                             "lat": [...], "en": [...], "es": [...], "fr": [...]}]}}

A line is the visible text of one DO line, its markup reduced to plain text
("Ant. …", "Psalmus 18 [2]", "18:2 …", "℣. …", "℟. …"); a line DO prints
wholly as a red rubric starts with "§ ", and an empty line marks a break
(between a hymn's stanzas). DO prints the 1963 book's Latin
with i for j; like do_lessons_extract.py (which patches the checkout's
spell_var once) every render sets DO_KEEP_J, so the apps spell this book
with the j of DO's own files, as every other. build_office_monastic.py
turns the dump into the apps' asset.
"""
import argparse, datetime, gzip, html, json, os, re, subprocess, sys
from concurrent.futures import ThreadPoolExecutor

VERSION = "Monastic - 1963"
HOURS = ["matutinum", "laudes", "prima", "tertia", "sexta", "nona", "vesperae", "completorium"]
DO_HOUR = {"matutinum": "Matutinum", "laudes": "Laudes", "prima": "Prima", "tertia": "Tertia",
           "sexta": "Sexta", "nona": "Nona", "vesperae": "Vesperae", "completorium": "Completorium"}
LANGS = {"en": "English", "es": "Espanol", "fr": "Francais"}
SECTION_RE = re.compile(r"<FONT SIZE='\+1' COLOR=\"red\"><B><I>([^<]*)</I></B></FONT>\s*(?:<FONT SIZE='-1' >\{([^}]*)\}</FONT>)?")
# a line printed wholly as a red rubric, perhaps with a word in black inside
# ("secunda <span class='nigra'>Domine, exaudi</span> omittitur")
RUBRIC_LINE = re.compile(r"^\s*<FONT SIZE='1' COLOR=\"red\">((?:(?!</?FONT).)*)</FONT>\s*$")


def run_do(do_root, date, hour, lang2):
    q = ("date=%d-%d-%d&command=pray%s&version=%s&lang2=%s&expand=all&votive=Hodie"
         % (date.month, date.day, date.year, DO_HOUR[hour], VERSION.replace(" ", "%20"), lang2))
    env = dict(os.environ, QUERY_STRING=q, REQUEST_METHOD="GET", DO_KEEP_J="1")
    p = subprocess.run(["perl", "officium.pl"], cwd=os.path.join(do_root, "web/cgi-bin/horas"),
                       env=env, capture_output=True, text=True, errors="replace", timeout=300)
    return p.stdout


def clean_line(s):
    m = RUBRIC_LINE.match(s)
    if m:
        t = html.unescape(re.sub(r"<[^>]+>", "", m.group(1))).strip()
        return "§ " + re.sub(r"\s+", " ", t) if t else ""
    s = re.sub(r"<span[^>]*>✠</span>", "✠", s)
    s = re.sub(r"<FONT SIZE='\+[12]' COLOR=\"red\"><B><I>(\w)</I></B></FONT>", r"\1", s)  # drop cap
    s = re.sub(r"<FONT COLOR=\"red\"><I>([^<]*)</I></FONT>", r"\1", s)                     # Ant. / ℣. / Psalmus N
    s = re.sub(r"<FONT SIZE='1' COLOR=\"red\">([^<]*)</FONT>", r"\1", s)                    # verse numbers
    s = re.sub(r"<FONT SIZE='-1' >([^<]*)</FONT>", r"\1", s)                                 # {rubric} / [1]
    s = re.sub(r"<[^>]+>", "", s)
    s = html.unescape(s)
    return re.sub(r"\s+", " ", s).strip()


def lines_of(html_part):
    out = []
    for l in (clean_line(l) for l in re.split(r"<br\s*/?>", html_part)):
        if l or (out and out[-1]):   # a blank line (a hymn's stanza break) kept once
            out.append(l)
    while out and not out[-1]:
        out.pop()
    return out


def cell_sections(cell):
    """The cell's sections: DO prints some lines before a section's title in
    the same cell (the "Jube, domne" and blessing before each Matins
    lesson), which make a section of their own, without a name."""
    cell = re.sub(r"<DIV ALIGN='right'>.*?</DIV>", "", cell, flags=re.S)
    m = SECTION_RE.search(cell)
    if not m:
        return [("", "", lines_of(cell))]
    out = []
    pre = lines_of(cell[:m.start()])
    if pre:
        out.append(("", "", pre))
    out.append((m.group(1).strip(), (m.group(2) or "").strip(), lines_of(cell[m.end():])))
    return out


def parse(html_text):
    """[(lat section, vernacular section)] of the hour's two-column table."""
    rows = []
    for row in re.findall(r"<TR>(.*?)</TR>", html_text, re.S):
        tds = re.findall(r"<TD VALIGN='TOP'[^>]*>(.*?)</TD>", row, re.S)
        if len(tds) == 2:
            a, b = cell_sections(tds[0]), cell_sections(tds[1])
            if len(a) == len(b):
                rows.extend(zip(a, b))
            else:   # one column has a pre-title part the other lacks: pair it with nothing
                empty = ("", "", [])
                rows.append((a[0], empty) if len(a) > len(b) else (empty, b[0]))
                rows.append((a[-1], b[-1]))
    return rows


def one(args, date):
    out = os.path.join(args.out, date.isoformat() + ".json.gz")
    if os.path.exists(out) and not args.force:
        return 0
    hours = {}
    for hour in HOURS:
        cols = {k: parse(run_do(args.do, date, hour, v)) for k, v in LANGS.items()}
        n = len(cols["en"])
        if any(len(c) != n for c in cols.values()):
            sys.stderr.write("row count differs: %s %s %s\n" % (date, hour, {k: len(c) for k, c in cols.items()}))
        secs = []
        for i, ((name, rubric, lat), (en_name, en_rubric, en)) in enumerate(cols["en"]):
            sec = {"name": name, "rubric": rubric, "lat": lat, "en": en, "en_name": en_name, "en_rubric": en_rubric}
            for k in ("es", "fr"):
                if i < len(cols[k]):
                    (_, _, lk), (vn, vr, v) = cols[k][i]
                    sec[k] = v if lk == lat else None   # the Latin must match row for row
                    sec[k + "_name"], sec[k + "_rubric"] = vn, vr
            secs.append(sec)
        hours[hour] = secs
    with gzip.open(out, "wt", encoding="utf-8") as f:
        json.dump({"date": date.isoformat(), "hours": hours}, f, ensure_ascii=False)
    return 1


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--do", required=True)
    ap.add_argument("--out", required=True)
    ap.add_argument("--start", required=True)
    ap.add_argument("--end", required=True)
    ap.add_argument("--jobs", type=int, default=8)
    ap.add_argument("--force", action="store_true")
    args = ap.parse_args()
    os.makedirs(args.out, exist_ok=True)
    d, end = datetime.date.fromisoformat(args.start), datetime.date.fromisoformat(args.end)
    dates = []
    while d <= end:
        dates.append(d)
        d += datetime.timedelta(days=1)
    with ThreadPoolExecutor(max_workers=args.jobs) as ex:
        n = sum(ex.map(lambda x: one(args, x), dates))
    print("rendered", n, "of", len(dates), "dates")


if __name__ == "__main__":
    main()
