#!/usr/bin/env python3
"""The Mass calendars of the two older books, ordo_1955.json and
ordo_pre1955.json, from Divinum Officium's own choice of Mass, and a few slips
of the 1962 calendar, ordo.json.

Our older tables came from a script of our own, which let simple feasts win
over the weekday in 1955 (Cum nostra hac aetate, 1955, nn. 20-21, makes them
commemorations), kept abolished vigils and octaves there, forgot the octaves of
the saints before 1955, put saints on some Sundays of November and was a week
ahead from 13 January to 16 February 2030. The Office already takes its days
from Divinum Officium; this does the same for the Mass.

  DO_ROOT=... perl scripts/office_qa/dodump.pl "Reduced - 1955" mass 2024-01-01 2030-12-31 > DIR/mass_1955.json
  DO_ROOT=... perl scripts/office_qa/dodump.pl "Divino Afflatu - 1954" mass 2024-01-01 2030-12-31 > DIR/mass_pre1955.json
  python3 scripts/build_ordo_older.py DIR            # dry run: list the changes
  python3 scripts/build_ordo_older.py DIR --write    # write both asset folders

Divinum Officium's 1955 book reads the 1960 table of transfers, so it also
drops the Seven Sorrows from the Friday of Passion week, which the 1960 code
was the first to do. For the 1955 dump take "1960" off the line
"Tempora/Quad5-5=Tempora/Quad5-5Feria" in web/www/Tabulae/Tempora/Generale.txt.

A day whose Mass was already right keeps its entry, but for the week of the
season (`temporal`), the rank and the slips in names.
"""
import collections
import datetime
import json
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from ordo_colours import FOLDERS, ROOT, colour_for  # noqa: E402

FILES = {"1955": "ordo_1955.json", "pre1955": "ordo_pre1955.json"}
# The same Mass under two names: Divinum Officium's file, the app's key.
SANCTI = {"10-DU": "10-du", "10-DUr": "10-du", "12-25m1": "12-25", "11-02m1": "11-02",
          "11-03secm1": "11-02", "12-09-da": "12-09bmv"}
# The Sunday within the octave of the Epiphany, said on the Monday when the
# Holy Family takes the Sunday.
TEMPORA_IN_SANCTI = {"01-08g": "epi1-0a"}
# Days where Divinum Officium's Missal parts from its own Breviary, settled by
# the rubrics in favour of the Breviary.
ROGATIONS = {"winner": "temporal", "winnerKey": "pasc5-1", "name": "Feria Tertia in Rogationibus"}
# The Mass of the Sunday within the octave of the Epiphany gives way to the Holy
# Family and is said "in proximiorem sequentem Feriam, in qua Officium agatur de
# Octava" (the Missal, that Sunday): the Monday, whatever its date.
EPIPHANY_SUNDAY = {"winner": "temporal", "winnerKey": "epi1-0a", "rank": 5.61,
                   "name": "Dominica infra Octavam Epiphaniæ", "commemoration": None}
RUBRICS = {
    "1955": {
        # A double of the 2nd class takes an ordinary Sunday, as on every other
        # such Sunday of this table (Additiones et Variationes, tit. IV, n. 2).
        "2025-05-11": {"winner": "sanctoral", "winnerKey": "05-11", "rank": 5.0, "commemoration": "pasc3-0"},
        # A dedication is a feast of Our Lord (tit. IX, n. 1), and those take an
        # ordinary Sunday (tit. IV, n. 2).
        "2029-11-18": {"winner": "sanctoral", "winnerKey": "11-18", "rank": 4.0, "commemoration": "epi6-0"},
        # The semidoubles became simples (Cum nostra, tit. I, n. 2): the vigil of
        # the Ascension comes before one.
        "2030-05-29": {"winner": "temporal", "winnerKey": "pasc5-3", "rank": 1.0, "commemoration": "05-29"},
        # On the Tuesday of the Rogations, when no feast falls on it, the Mass is
        # that of the Rogations (the Missal, after the fifth Sunday after Easter;
        # O'Connell, The Celebration of Mass, 1940, p. 179).
        "2028-05-23": ROGATIONS,
    },
    "pre1955": {
        "2026-01-12": EPIPHANY_SUNDAY, "2027-01-11": EPIPHANY_SUNDAY, "2028-01-10": EPIPHANY_SUNDAY,
        "2028-05-23": ROGATIONS,
        "2029-11-18": {"winner": "sanctoral", "winnerKey": "11-18", "rank": 4.0, "commemoration": "epi6-0"},
    },
}
# Slips of the 1962 table (ordo.json) in the years after 2030.
NAT30 = {"temporal": "nat30", "winnerKey": "nat30", "name": "Diei VI infra Octavam Nativitatis"}
SLIPS_1962 = {
    # St Joseph the Worker, moved from Easter Saturday, keeps his own Mass; the
    # key sent the day to the Finding of the Cross.
    "2038-05-03": {"winnerKey": "05-01"},
    # The feast of St John gives way to Corpus Christi and is moved, so its vigil
    # is left out (Rubricae generales 1960, n. 33).
    "2038-06-23": {"winner": "temporal", "winnerKey": "pent01-3", "rank": 1.0,
                   "name": "Feria Quarta infra Hebdomadam I post Octavam Pentecostes"},
    # Christmas on a Sunday: no Sunday falls between 26 and 31 December (n. 69).
    "2033-12-30": NAT30, "2039-12-30": NAT30, "2044-12-30": NAT30, "2050-12-30": NAT30,
}
# Names for the days our tables never had, in the form they already use for the
# octave of the Epiphany ("Quarta die infra Octavam Epiphaniæ").
NAMES = {
    "12-09bmv": "Secunda die infra Octavam Conceptionis Immaculatæ Beatæ Mariæ Virginis",
    "12-10bmv": "Tertia die infra Octavam Conceptionis Immaculatæ Beatæ Mariæ Virginis",
    "12-12bmv": "Quinta die infra Octavam Conceptionis Immaculatæ Beatæ Mariæ Virginis",
    "12-14bmv": "Septima die infra Octavam Conceptionis Immaculatæ Beatæ Mariæ Virginis",
    "08-18bmv": "Quarta die infra Octavam Assumptionis Beatæ Mariæ Virginis",
    "06-27oct": "Quarta die infra Octavam Nativitatis S. Joannis Baptistæ",
    "07-04oct": "Sexta die infra Octavam Ss. Apostolorum Petri et Pauli",
    "11-03oct": "Tertia die infra Octavam Omnium Sanctorum",
    "11-05oct": "Quinta die infra Octavam Omnium Sanctorum",
    "11-06oct": "Sexta die infra Octavam Omnium Sanctorum",
    "11-07oct": "Septima die infra Octavam Omnium Sanctorum",
    "10-27": "In Vigilia Ss. Simonis et Judæ Apostolorum",
    "02-23o": "In Vigilia S. Matthiæ Apostoli",
    "12-20o": "In Vigilia S. Thomæ Apostoli",
}
# Slips in the Latin names of the old tables.
SLIPS = {
    "In Annuntiatione Beate Mariæ Virgine": "In Annuntiatione Beatæ Mariæ Virginis",
    "Septem Dolorum Beatæ Mariæ Virgine": "Septem Dolorum Beatæ Mariæ Virginis",
    "Sabbato Quattuor Temporum Quadrageismæ": "Sabbato Quattuor Temporum Quadragesimæ",
    "Inventione Sanctæ Crucis": "In Inventione Sanctæ Crucis",
    "Inventione Sanctæ crucis": "In Inventione Sanctæ Crucis",
    "In Vigilia Ss. Simonis et Judæ Ap.": "In Vigilia Ss. Simonis et Judæ Apostolorum",
    # 12 January: the Holy Family had left its Sunday's name on the day.
    "De Dominica infra Octavam Epiphaniæ": "Septima die infra Octavam Epiphaniæ",
}
# Doctors of the Church that the old tables did not call so.
DOCTORS = {
    "S. Thomæ de Aquino Confessoris", "S. Leonis I Papæ Confessoris", "S. Antonii de Padua Confessoris",
    "S. Bernardi Abbatis", "S. Gregorii Nazianzeni Episcopi Confessoris", "S. Bonaventuræ Episcopi Confessoris",
    "S. Joannis a Cruce Confessoris", "S. Hilarii Episcopi Confessoris",
}
SLIPS.update({x: x + (" et" if "Hilarii" not in x else "") + " Ecclesiæ Doctoris" for x in DOCTORS})


def stem(path):
    return re.sub(r"\.txt$", "", path.split("/", 1)[1])


def bare_tempora(k):
    """"Pent03-1Feria", "PentEpi4-0", "Quad6-4rm1" -> the app's key."""
    k = k.lower().replace("pentepi", "epi")
    k = re.sub(r"^([a-z]+\d*-\d)(?:r|a|g|feria|o|m1)+$", r"\1", k)
    return k


def bare_sancti(k):
    k = SANCTI.get(k, k)
    return re.sub(r"^(\d\d-\d\d)(?:r|s|m1|o|cc|t|g)+$", r"\1", k)


def season_week(date, do, entry):
    """The day of the season: "pent03-5", "epi2-1"."""
    md = (date.month, date.day)
    if date.month == 1 and 7 <= date.day <= 12:
        # Christmastide is counted by the day until the first Sunday after the
        # Epiphany; when the 6th is itself a Sunday, that is the 13th.
        return "nat%02d" % (date.day + 6) if datetime.date(date.year, 1, 6).weekday() == 6 else entry["temporal"]
    if md >= (12, 25) or md < (1, 14):
        return entry["temporal"]
    # The Ember days of September: after the 14th, before the 1960 code
    # moved them to the week of the third Sunday.
    ember = datetime.date(date.year, 9, 15)
    ember += datetime.timedelta((2 - ember.weekday()) % 7)
    day = (date - ember).days
    if day in (0, 2, 3):
        return "093-%d" % (day + 3)
    return f"{do['week'].lower().replace('pentepi', 'epi')}-{(date.weekday() + 1) % 7}"

def target(date, do, entry, masses):
    """(winner, key) in the app's terms."""
    folder = do["winner"].split("/")[0]
    k = stem(do["winner"])
    if folder == "Commune":
        season = {"christmas": "bvm-sabN", "easter": "bvm-sabP"}
        return "sanctoral", season.get(entry["season"], "bvm-sab")
    if folder == "Tempora":
        k = bare_tempora(k)
        nat = re.match(r"nat0([2-5])$", k)
        if nat:  # 2-5 January: the app counts the days from Christmas
            return "temporal", "nat%02d" % (int(nat[1]) + 6)
        if re.match(r"pent\d\d-[356]$", k) and "Quattuor Temporum Sept" in do["line"]:
            return "temporal", "093-" + k[-1]
        return "temporal", k
    if k in TEMPORA_IN_SANCTI:
        return "temporal", TEMPORA_IN_SANCTI[k]
    k = SANCTI.get(k, k)
    return "sanctoral", k if k in masses else bare_sancti(k)


def agrees(entry, winner, key):
    if entry["winner"] != winner:
        return False
    bare = bare_sancti if winner == "sanctoral" else bare_tempora
    old = re.sub(r"^(\d\d-\d\d)-pj$", r"\1", entry["winnerKey"])
    if old.startswith("bvm-sab") and key.startswith("bvm-sab"):
        return True
    octave = re.compile(r"\d(oct|bmv)$")
    return bare(old) == bare(key) and bool(octave.search(old)) == bool(octave.search(key))


def rank_of(rite, do):
    line = float((do["line"].split(";;") + ["", ""])[2] or 0)
    # 1955 lowers the semidoubles to simples (the line still has the old rank).
    rank = do["rank"] if rite == "1955" and "Semiduplex" in do["line"] and "Dominica" not in do["line"] else line
    return round(rank, 2)


def build(rite, days, mass, masses, names62):
    good = collections.defaultdict(collections.Counter)
    plan = {}
    for iso, e in days.items():
        do = mass[iso]
        w, k = target(datetime.date.fromisoformat(iso), do, e, masses)
        if iso in RUBRICS[rite]:
            w, k = (RUBRICS[rite][iso][x] for x in ("winner", "winnerKey"))
        plan[iso] = (w, k)
        if agrees(e, w, k):
            good[(w, k)][e["name"]] += 1
    out, changed = {}, collections.defaultdict(list)
    for iso, e in days.items():
        do, (w, k) = mass[iso], plan[iso]
        new = dict(e)
        new["temporal"] = season_week(datetime.date.fromisoformat(iso), do, e)
        if not agrees(e, w, k):
            name = NAMES.get(k)
            if not name and good[(w, k)]:
                name = good[(w, k)].most_common(1)[0][0]
            if not name:
                name = names62.get((w, k)) or do["officium"] or do["line"].split(";;")[0]
            if w == "temporal" and not k.startswith("nat"):
                # "Dominica V quæ superfuit Post Epiphaniam III. Novembris"
                name = re.sub(r" [IV]+\. (Augusti|Septembris|Octobris|Novembris)$", "", name)
                name = name.replace(" quæ superfuit", "")
            com = do["commemoratio"]
            new.update(winner=w, winnerKey=k, rank=rank_of(rite, do), name=name, commemoration=(
                None if not com else bare_tempora(stem(com)) if com.startswith("Tempora") else bare_sancti(stem(com))))
            new.update(RUBRICS[rite].get(iso, {}))
            changed[(e["winner"][0], w[0])].append((iso, e["winnerKey"], e["name"], k, name, new["rank"]))
        elif e["winnerKey"].endswith("-pj"):
            new["winnerKey"] = k
            changed[("key", "key")].append((iso, e["winnerKey"], e["name"], k, e["name"], e["rank"]))
        if iso not in RUBRICS[rite]:
            new["rank"] = rank_of(rite, do)
        new["name"] = SLIPS.get(new["name"], new["name"])
        new["color"] = colour_for(rite, iso, new)
        out[iso] = new
    return out, changed


def main():
    dumps = next(a for a in sys.argv[1:] if not a.startswith("-"))
    assets = os.path.join(ROOT, FOLDERS[0])
    masses = json.load(open(os.path.join(assets, "missal_sanctoral.json"), encoding="utf-8"))
    names62 = {}
    for e in json.load(open(os.path.join(assets, "ordo.json"), encoding="utf-8")).values():
        names62.setdefault((e["winner"], e["winnerKey"]), e["name"])
    for rite, file in FILES.items():
        mass = json.load(open(os.path.join(dumps, f"mass_{rite}.json"), encoding="utf-8"))
        text = open(os.path.join(assets, file), encoding="utf-8").read()
        days = json.loads(text)
        out, changed = build(rite, days, mass, masses, names62)
        weeks = sum(out[i]["temporal"] != days[i]["temporal"] for i in days)
        print(f"{file}: {sum(map(len, changed.values()))} Masses of {len(days)} days; week of the season put right on {weeks}")
        for kind, xs in sorted(changed.items()):
            print("  ", kind, len(xs))
            if "--list" in sys.argv:
                for x in xs:
                    print("     ", *x[:2], "|", x[2][:40], "=>", x[3], x[5], "|", x[4][:70])
        if "--write" in sys.argv:
            save(file, text, days, out)
    file = "ordo.json"
    text = open(os.path.join(assets, file), encoding="utf-8").read()
    days = json.loads(text)
    out = {iso: dict(e, **SLIPS_1962.get(iso, {})) for iso, e in days.items()}
    for iso in SLIPS_1962:
        out[iso]["color"] = colour_for("1962", iso, out[iso])
    print(f"{file}: {sum(out[i] != days[i] for i in days)} days")
    if "--write" in sys.argv:
        save(file, text, days, out)


def save(file, text, days, out):
    """Write a table into both asset folders, in the layout it has."""
    end = "\n" if text.endswith("\n") else ""
    for style in ({"separators": (",", ":")}, {}, {"indent": 1}, {"indent": 2}):
        if json.dumps(days, ensure_ascii=False, **style) + end == text:
            break
    else:
        sys.exit(f"{file}: unknown layout, nothing written")
    for folder in FOLDERS:
        with open(os.path.join(ROOT, folder, file), "w", encoding="utf-8") as f:
            f.write(json.dumps(out, ensure_ascii=False, **style) + end)


if __name__ == "__main__":
    main()
