#!/usr/bin/env python3
"""The colour of each day in ordo.json, ordo_1955.json and ordo_pre1955.json.

The rules, one place for all three calendars:

* 1962: Rubricæ generales (1960), nn. 117-132, "De colore paramentorum".
* 1955 and before: Rubricæ generales Missalis, tit. XVIII, "De coloribus
  paramentorum" (checked against the Missal of 1939).

The colour is that of the Mass the calendar names for the day. It used to be
guessed from any keyword in the day's title, so "post Pentecosten" came out red
and "post Epiphaniam" white.

  python3 scripts/ordo_colours.py           # dry run: list what would change
  python3 scripts/ordo_colours.py --write   # correct both asset folders
  python3 scripts/ordo_colours.py --check   # exit 1 if a colour is wrong
"""
import datetime
import json
import os
import re
import sys
from collections import Counter, defaultdict

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FOLDERS = ("android/app/src/main/assets", "Introibo/Resources")
FILES = {"ordo.json": "1962", "ordo_1955.json": "1955", "ordo_pre1955.json": "pre1955"}

# White although the title names an Apostle (1960 n. 120 f; XVIII 2): the
# Conversion of St Paul, the Chairs and the Chains of St Peter, St John in
# Christmastide and its octave day, the Dedication of the Apostles' basilicas.
WHITE_APOSTLES = {"01-25", "01-18", "02-22", "08-01", "12-27", "01-03", "11-18"}
# Red although the title does not say "Martyr".
RED_UNNAMED = {
    "01-02",  # octave day of St Stephen
    "01-04",  # octave day of the Holy Innocents ("semper utitur rubeo")
    "02-15",  # Ss. Faustinus and Jovita
    "08-29",  # the Beheading of St John the Baptist
}
# The mysteries and instruments of the Passion (1960 n. 124 a; XVIII 3).
PASSION = re.compile(r"\bCrucis\b|Pretiosissimi Sanguinis", re.I)
# Case apart: "Protomartyris".
MARTYR_OR_APOSTLE = re.compile(r"martyr|apostol|evangelist", re.I)


def sanctoral_colour(rite, date, key, name):
    if name.startswith("In Vigilia"):
        # Vigils are violet; the Epiphany's falls in Christmastide.
        return "white" if "Epiphani" in name else "violet"
    if key == "11-02":
        return "black"
    if key == "12-28":
        # 1960: martyrs like any other. Before: violet, but red on a Sunday.
        return "red" if rite == "1962" or date.weekday() == 6 else "violet"
    if key in WHITE_APOSTLES:
        return "white"
    if key in RED_UNNAMED or PASSION.search(name) or MARTYR_OR_APOSTLE.search(name):
        return "red"
    return "white"


def sunday_octave_colour(date):
    """Before 1955 a Sunday within an octave keeps the octave's colour (XVIII
    2-4), unless it is a violet one (so not the Immaculate Conception's)."""
    md = (date.month, date.day)
    if (6, 29) <= md <= (7, 6):
        return "red"  # Ss. Peter and Paul
    if (6, 24) <= md < (6, 29) or (8, 15) <= md <= (8, 22) or (11, 1) <= md <= (11, 8):
        return "white"  # St John the Baptist, the Assumption, All Saints
    return None


def temporal_colour(rite, date, key, name):
    if key.startswith("adv"):
        return "rose" if key == "adv3-0" else "violet"
    if key == "quad5-5" and name.startswith("Septem Dolorum"):
        return "white"  # a feast of Our Lady (XVIII, 2), on the Friday of Passion week
    if key.startswith("quad"):  # Septuagesima (quadp) to Holy Saturday
        return {"quad4-0": "rose", "quad6-4": "white", "quad6-5": "black"}.get(key, "violet")
    if key.startswith("093-"):
        return "violet"  # the Ember days of September
    if key.startswith("nat"):
        return "white"
    if key.startswith("epi"):
        # White to the 13th of January; green after it, and for the Sundays
        # taken up again in November.
        return "white" if key == "epi1-0" or (date.month == 1 and date.day <= 13) else "green"
    if key.startswith("pasc"):
        if key == "pasc6-6" or key.startswith("pasc7-"):
            return "red"  # from the Mass of the Vigil of Pentecost
        if key == "pasc5-1":
            return "violet"  # the Mass of the Rogations (Exaudívit)
        return "white"  # the Vigil of the Ascension too
    if key.startswith("pent"):
        if key in ("pent01-0", "pent01-4", "pent02-5"):
            return "white"  # the Trinity, Corpus Christi, the Sacred Heart
        if rite == "pre1955":
            if re.search(r"(infra|In|Die) Octav\w* (Sanctissimi |SSmi )?(Corporis|Cordis)", name, re.I):
                return "white"
            if key == "pent02-0":
                return "white"  # always within the octave of Corpus Christi
            if date.weekday() == 6:
                return sunday_octave_colour(date) or "green"
        return "green"
    raise ValueError(f"no colour rule for {key} ({name})")


def colour_for(rite, date, entry):
    """`date` an ISO string; `entry` a day of the calendar."""
    d = datetime.date.fromisoformat(date)
    rule = sanctoral_colour if entry["winner"] == "sanctoral" else temporal_colour
    return rule(rite, d, entry["winnerKey"], entry["name"])


def main():
    write, check = "--write" in sys.argv, "--check" in sys.argv
    wrong = 0
    for file, rite in FILES.items():
        for folder in FOLDERS:
            path = os.path.join(ROOT, folder, file)
            text = open(path, encoding="utf-8").read()
            days = json.loads(text)
            changes = defaultdict(list)
            for date, e in days.items():
                c = colour_for(rite, date, e)
                if c != e["color"]:
                    changes[(e["color"], c)].append((date, e["winnerKey"], e["name"]))
                    e["color"] = c
            n = sum(map(len, changes.values()))
            wrong += n
            print(f"{folder}/{file}: {n} of {len(days)} days")
            if folder == FOLDERS[0] and not check:
                for (a, b), xs in sorted(changes.items()):
                    print(f"  {a} -> {b}: {len(xs)}")
                    for k, m in sorted(Counter(x[1] for x in xs).items()):
                        if "--list" in sys.argv:
                            print("     ", k, m, next(x[2] for x in xs if x[1] == k)[:60])
            if write and n:
                end = "\n" if text.endswith("\n") else ""
                for style in ({"separators": (",", ":")}, {}, {"indent": 1}, {"indent": 2}):
                    if json.dumps(json.loads(text), ensure_ascii=False, **style) + end == text:
                        with open(path, "w", encoding="utf-8") as f:
                            f.write(json.dumps(days, ensure_ascii=False, **style) + end)
                        break
                else:
                    sys.exit(f"{path}: unknown layout, nothing written")
    if check and wrong:
        sys.exit(1)


if __name__ == "__main__":
    main()
