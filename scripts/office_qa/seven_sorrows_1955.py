#!/usr/bin/env python3
"""The Friday of Passion week in the 1955 Office.

Divinum Officium's 1955 book reads the 1960 table of transfers, so its Office
drops the Seven Sorrows of Our Lady from that Friday; its own file still ranks
the feast "Duplex majus" in 1955, and only the 1960 code made it a
commemoration. This puts the feast back into office_ordo_1955.json, as the Mass
has it (build_ordo_older.py), and gives the day the nine lessons of the feast in
office_lessons.json, which the older book already holds: the ninth is the
homily of the weekday.

Dump the days from a copy of Divinum Officium with "1960" taken off the line
"Tempora/Quad5-5=Tempora/Quad5-5Feria" in web/www/Tabulae/Tempora/Generale.txt:

  DO_ROOT=COPY perl scripts/office_qa/dodump.pl "Reduced - 1955" ordo 2024-03-21 2024-03-23 > DIR/2024.json
  python3 scripts/office_qa/seven_sorrows_1955.py DIR/*.json
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
sys.path.insert(0, HERE)
from build_office_psalterium import build_ordo  # noqa: E402

FILES = [os.path.join(ROOT, d, "office_ordo_1955.json") for d in ("android/app/src/main/assets", "Introibo/Resources")]

table = json.load(open(FILES[0], encoding="utf-8"))
for path in sys.argv[1:]:
    for day, entry in build_ordo(json.load(open(path, encoding="utf-8"))).items():
        for hour in entry.values():
            hour["n"] = " ".join(hour["n"].split())
        if day in table and entry != table[day]:
            print(day, table[day]["l"]["n"][:50], "=>", entry["l"]["n"][:50])
            table[day] = entry
for path in FILES:
    with open(path, "w", encoding="utf-8") as f:
        f.write(json.dumps(table, ensure_ascii=False, separators=(",", ":")) + "\n")

# The lessons of Matins are kept by date too. 2024-03-22 has no saint in the
# older book, so its ninth lesson is the weekday's, as 1955 reads it every year.
LESSONS = [os.path.join(os.path.dirname(f), "office_lessons.json") for f in FILES]
text = open(LESSONS[0], encoding="utf-8").read()
lessons = json.loads(text)
row = lessons["days"]["pre1955"]["2024-03-22"]
for day, entry in table.items():
    if entry["l"]["n"].startswith("Septem Dolorum") and day[5:7] in ("03", "04"):
        lessons["days"]["1955"][day] = row
end = "\n" if text.endswith("\n") else ""
for path in LESSONS:
    with open(path, "w", encoding="utf-8") as f:
        f.write(json.dumps(lessons, ensure_ascii=False) + end)
