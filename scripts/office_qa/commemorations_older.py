#!/usr/bin/env python3
"""The commemorations of the older Office, where Divinum Officium's list departs
from the Breviary.

Before 1955: "Additiones et Variationes in Rubricis Breviarii", title VII, n. 1
(Divinum Officium prints it: web/www/horas/Help/Rubrics/N7.txt). On a double of
the first class:

- at Lauds, "extra Festa primaria Domini I classis", every double and semidouble
  of the day is commemorated, but never a simple feast. So nothing at Lauds of the
  Sacred Heart, and no simple feast with the Solemnity of St Joseph or the Trinity;
- at II Vespers, "de sequenti Officio, etiam impedito, fit semper Commemoratio,
  praeterquam de die infra Octavam non privilegiatam, et de Officio simplici";
  the older rubrics (IX, 4-5) name Easter Tuesday, the Ascension, the Tuesday of
  Pentecost, Corpus Christi and the Assumption among these days. Divinum Officium
  never commemorates anything on them;
- the Sunday, whenever it is not itself a greater one: with the Assumption in 2027.
All Souls has no commemoration at all (n. 3).

1955: Cum nostra hac aetate, title III: the Sunday is never left out (n. 2), and
a double that falls on an ordinary Sunday is commemorated (n. 3). Divinum
Officium's list forgets St John Cantius on Mission Sunday.

  python3 scripts/office_qa/commemorations_older.py           # list what differs
  python3 scripts/office_qa/commemorations_older.py --write   # put it right

Run it after build_office_psalterium.py; a second run changes nothing.
"""
import datetime
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
FOLDERS = [os.path.join(ROOT, d) for d in ("android/app/src/main/assets", "Introibo/Resources")]
LISTS = ("cm", "cm1")


def grade(rules, key):
    """"Duplex", "Semiduplex", "Simplex" …: the rite of an office."""
    k = key.split(":")[-1]
    line = (rules.get(k) or rules.get(k[:5]) or {}).get("rankLine", "")
    return (line.split(";;") + ["", ""])[1]


def simple(rules, key):
    return key.startswith("sancti:") and not re.search("duplex", grade(rules, key), re.I)


def put(hour, field, keys):
    """Set a list, or take it away when empty; `co` is its first office."""
    if keys:
        hour[field] = keys
    else:
        hour.pop(field, None)


def first(hour):
    now = ([hour["cv"]] if hour.get("cv") else []) + hour.get("cm", [])
    if now:
        hour["co"] = now[0]
    else:
        hour.pop("co", None)


def older(days, rules):
    """Before 1955."""
    day = datetime.timedelta(days=1)
    for iso, entry in days.items():
        lauds, vespers = entry["l"], entry.get("v", {"n": "", "w": ""})
        date = datetime.date.fromisoformat(iso)
        after = days.get(str(date + day))
        w = lauds["w"]
        if w == "tempora:pent02-5" or w.startswith("sancti:11-0") and "Defunctorum" in lauds["n"]:
            put(lauds, "cm", [])
            first(lauds)
        if w in ("tempora:pasc2-3", "tempora:pent01-0"):
            put(lauds, "cm", [k for k in lauds.get("cm", []) if not simple(rules, k)])
            first(lauds)
        if re.search(r"Duplex (I|1) class", vespers["n"]):
            put(vespers, "cm1", [k for k in vespers.get("cm1", []) if not simple(rules, k)])
        # The office of the day after, at II Vespers of the days Divinum Officium passes over.
        if w in ("tempora:pasc5-4", "sancti:08-15") and vespers["w"] == w and after:
            nxt = after["l"]["w"]
            if nxt.startswith("sancti:") and not simple(rules, nxt):
                vespers["cv"] = vespers["co"] = nxt


def assumption(days, rite):
    """The Assumption on a Sunday, and on the Saturday before one."""
    for iso, entry in days.items():
        date = datetime.date.fromisoformat(iso)
        if entry["l"]["w"] != "sancti:08-15" or date.weekday() not in (5, 6):
            continue
        # "Pent13" is the week of the day itself.
        week = int(re.search(r"\d+", entry["l"]["d"])[0]) + (date.weekday() == 5)
        sunday = f"tempora:pent{week:02d}-0"
        if date.weekday() == 5:
            entry["v"]["cm1"] = [sunday]
        else:
            days[str(date - datetime.timedelta(days=1))]["v"]["cm1"] = [sunday]
            entry["l"]["cm"] = entry["v"]["cm"] = [sunday]
            entry["l"]["co"] = sunday
            entry["v"].setdefault("co", sunday)


def main():
    rules = json.load(open(os.path.join(FOLDERS[0], "office_rules.json"), encoding="utf-8"))
    for rite in ("pre1955", "1955"):
        name = f"office_ordo_{rite}.json"
        text = open(os.path.join(FOLDERS[0], name), encoding="utf-8").read()
        days, old = json.loads(text), json.loads(text)
        if rite == "pre1955":
            older(days, rules[rite])
        else:
            for iso, entry in days.items():
                if iso[5:] == "10-20" and datetime.date.fromisoformat(iso).weekday() == 6:
                    for hour in (entry["l"], entry["v"]):
                        hour["cm"] = ["sancti:10-20"]
                        hour["co"] = "sancti:10-20"
        assumption(days, rite)
        for iso in days:
            for h in "lv":
                a, b = ({k: e[iso].get(h, {}).get(k) for k in ("cv",) + LISTS if e[iso].get(h, {}).get(k)} for e in (old, days))
                if a != b:
                    print(rite, iso, {"l": "Lauds", "v": "Vespers"}[h], days[iso][h]["w"], a, "=>", b)
        if "--write" in sys.argv:
            out = json.dumps(days, ensure_ascii=False, separators=(",", ":")) + "\n"
            assert json.dumps(old, ensure_ascii=False, separators=(",", ":")) + "\n" == text, name
            for folder in FOLDERS:
                with open(os.path.join(folder, name), "w", encoding="utf-8") as f:
                    f.write(out)


if __name__ == "__main__":
    main()
