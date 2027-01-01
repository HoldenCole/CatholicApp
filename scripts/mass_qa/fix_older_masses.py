#!/usr/bin/env python3
"""Mass texts and rules the 1955 and pre-1955 calendars were missing, found by
comparing every Mass of 2024-2030 in the three rites with Divinum Officium
(compare.py). Idempotent; writes both asset copies and the es/fr staging
copies identically.

Usage: fix_older_masses.py EV_DIR
       EV_DIR holds do_missa.py renders of the days named below:
       pre1955_English, pre1955_Espanol, pre1955_Francais, and the same three
       for 1962 and 1955.

Where a Latin text already stands elsewhere in the app, its Spanish and
French are taken from there; else from DO.

Sources for the rules: the decree Cum nostra hac aetate (1955), the 1960
Rubricae generales nn. 475-476 and 482-498, and J. O'Connell, The Celebration
of Mass (1940), pp. 199-204, for the Creed and the preface before 1955.
"""
import json, os, re, sys, unicodedata
from collections import Counter, OrderedDict

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
sys.path.insert(0, HERE)
from do_formulary import formulary  # noqa: E402

A, I = os.path.join(ROOT, "android/app/src/main/assets"), os.path.join(ROOT, "Introibo/Resources")
EV = sys.argv[1]
READINGS = ("lectio", "evangelium")
FULL = ["introitus", "oratio", "lectio", "graduale", "evangelium", "offertorium", "secreta", "communio", "postcommunio"]
STYLE = {}


def load(name):
    a = open(os.path.join(A, name), encoding="utf-8").read()
    assert a == open(os.path.join(I, name), encoding="utf-8").read(), f"{name} differs between the two asset copies"
    second = a.split("\n", 2)[1]
    STYLE[name] = (len(second) - len(second.lstrip(" ")), a.endswith("\n"))
    return json.loads(a, object_pairs_hook=OrderedDict)


def save(name, data):
    indent, newline = STYLE[name]
    text = json.dumps(data, ensure_ascii=False, indent=indent) + ("\n" if newline else "")
    dirs = [A, I]
    for end, staging in (("_es.json", "spanish-translation"), ("_fr.json", "french-translation")):
        if name.endswith(end) and os.path.exists(os.path.join(ROOT, staging, name)):
            dirs.append(os.path.join(ROOT, staging))
    for d in dirs:
        open(os.path.join(d, name), "w", encoding="utf-8").write(text)


FILES = ["missal_tempora.json", "missal_sanctoral.json", "missal_propers_es.json", "missal_propers_fr.json",
         "missal_readings_es.json", "missal_readings_fr.json"]
D = {n: load(n) for n in FILES}
T, S = D[FILES[0]], D[FILES[1]]
PROPERS = {"es": D[FILES[2]], "fr": D[FILES[3]]}
LESSONS = {"es": D[FILES[4]], "fr": D[FILES[5]]}


def book(lang, field):
    return (LESSONS if field in READINGS else PROPERS)[lang]


def entry(key):
    return T[key] if key in T else S[key]


def norm(lat):
    """The Latin without accents, punctuation, j/i or the cross of the Gospel."""
    t = unicodedata.normalize("NFD", lat).lower().replace("j", "i").replace("æ", "ae").replace("œ", "oe").replace("ǽ", "ae")
    return re.sub(r"[^a-z]+", " ", "".join(c for c in t if not unicodedata.combining(c))).strip()


# Latin text -> its Spanish and French already in the app, the commonest first.
KNOWN = {}
for data in (T, S):
    for key, e in data.items():
        for field, v in e.items():
            if isinstance(v, dict) and v.get("lat"):
                for lang in ("es", "fr"):
                    t = book(lang, field).get(key, {}).get(field)
                    if t:
                        KNOWN.setdefault((lang, field in READINGS, norm(v["lat"])), Counter())[t] += 1


V = "aeiouáéíóúǽæœAEIOUÁÉÍÓÚǼÆŒ"
J_RE = re.compile(r"(?<![A-Za-zÀ-ÿǽǼæÆœŒ])I(?=[" + V + r"])|(?<![A-Za-zÀ-ÿǽǼæÆœŒ])i(?=[" + V + r"])|(?<=[" + V + r"])i(?=[" + V + r"])")


def clean(text, lang, field):
    """DO's column in the app's house style."""
    # DO adds the prayer for the Pope on the anniversary of his coronation.
    text = re.sub(r"\n(Pro Papa|For the Pope|Por el Papa|Pour le pape)\n[^\n]*", "", text)
    if field == "evangelium":
        text = re.sub(r"^(Sequéntia|Inítium|Initium) [✠+]+ ", r"\1 + ", text)
        text = re.sub(r"^(Continuation|Beginning) ✠ of the Holy Gospel", r"\1 + of the Holy Gospel", text)
        text = re.sub(r"^Continuación ✠ del [Ss]anto Evangelio", "Continuación + del santo Evangelio", text)
        text = re.sub(r"^Suite ✠ du", "Suite + du", text)
        text = text.replace("\n℟. Gloria a Ti, Señor.", "")
    if field in ("graduale", "gradualeP"):
        text = re.sub(r"^(Allelúja|Alleluia|Aleluya|Alléluia)\.\n(?=\1, )", "", text)
    if lang == "lat":
        text = text.replace("elóqui tua", "elóquia tua")  # a misprint in DO
        # Not in "quia", where the u belongs to the q.
        return re.sub(r"([Qq]u)j", r"\1i", J_RE.sub(lambda m: "J" if m.group(0) == "I" else "j", text))
    if lang == "eng":
        return text.replace("Allelúja", "Alleluia").replace("allelúja", "alleluia")
    # A first line DO leaves in Latin.
    text = text.replace("Allelúja, allelúja.", {"es": "Aleluya, aleluya.", "fr": "Alléluia, alléluia."}[lang])
    if lang == "es":
        text = re.sub(r"^Sedulio\n", "", text)
        text = re.sub(r"(?m)^\w+ \d+:\d+(-\d+)? (?=\S)", "", text)
        return re.sub(r"(?m) Amen\.$", " Amén.", text)
    text = re.sub(r"^(Prions|Sedulius\.?)\n", "", text)
    return re.sub(r"(?m) Amen\.$", " Ainsi soit-il.", text)


def render(date, version="pre1955"):
    """{field: {"lat", "eng", "es", "fr", "ref"}} of a day's Mass."""
    day = {l: formulary(json.load(open(os.path.join(EV, f"{version}_{l}", date + ".json"), encoding="utf-8")))
           for l in ("English", "Espanol", "Francais")}
    out = {}
    for field, v in day["English"].items():
        if not isinstance(v, dict):
            continue
        f = {"lat": clean(v["lat"], "lat", field), "eng": clean(v["eng"], "eng", field)}
        if v.get("ref"):
            f["ref"] = v["ref"]
        for lang, column in (("es", "Espanol"), ("fr", "Francais")):
            known = KNOWN.get((lang, field in READINGS, norm(f["lat"])))
            own = (day[column].get(field) or {}).get("eng", "")
            # DO leaves the English where a language has no text.
            own = "" if own == v["eng"] else clean(own, lang, field)
            f[lang] = known.most_common(1)[0][0] if known else own
            assert f[lang], f"{date} {field}: no {lang} text"
        out[field] = f
    return out


def put(key, field, f):
    val = OrderedDict([("lat", f["lat"]), ("eng", f["eng"])])
    if f.get("ref"):
        val["ref"] = f["ref"]
    entry(key)[field] = val
    for lang in ("es", "fr"):
        text = f[lang]
        if field == "evangelium":
            text = clean(text, lang, field)
        book(lang, field).setdefault(key, OrderedDict())[field] = text


def whole(key, date, version="pre1955", **rule):
    f = render(date, version)
    for field in FULL:
        put(key, field, f[field])
    (entry(key).get("rule") or {}).pop("commune", None)
    if rule:
        set_rule(key, **rule)


def one(key, field, date, version="pre1955", source=None):
    put(key, field, render(date, version)[source or field])


def set_rule(key, **kw):
    entry(key).setdefault("rule", OrderedDict()).update(kw)


def by_rite(key, rites, **kw):
    br = entry(key).setdefault("rule", OrderedDict()).setdefault("byRite", OrderedDict())
    for rite in rites:
        br.setdefault(rite, OrderedDict()).update(kw)


# ---- Masses that were only pointers, or mixed with another Mass -------------

# The octave days of St Stephen, St John and the Holy Innocents pointed at the
# Circumcision. They are of simple rite: no Creed.
whole("01-02", "2025-01-02", credo=False)
whole("01-03", "2024-01-03", credo=False, preface="Apostolis")
whole("01-04", "2024-01-04", credo=False)
# Our Lady's Saturday within the octave of her Nativity had only a Gradual.
whole("09-sab-oct", "2025-09-13", credo=False)
# Ss Tiburtius and Susanna, Ss Hippolytus and Cassian: another Common.
whole("08-11", "2025-08-11")
whole("08-13", "2024-08-13")

# The days within the octaves kept before 1955 repeat the feast. (The rites
# without the octave give these days a feria's name, and the app then leaves
# the pointer for the Sunday.)
for keys, feast in ((("pasc2-4", "pasc2-5", "pasc2-6", "pasc3-1", "pasc3-2", "pasc3-3"), "Tempora/pasc2-3"),
                    (("pent01-5", "pent01-6", "pent02-1", "pent02-2", "pent02-3", "pent02-4"), "Tempora/pent01-4"),
                    (("pent02-6", "pent03-1", "pent03-2", "pent03-3", "pent03-4", "pent03-5"), "Tempora/pent02-5")):
    for k in keys:
        set_rule(k, commune=feast)
# The 16th week after Pentecost is not always that of the Ember days, which
# have their own keys (093-3, -5, -6).
for k in ("pent16-3", "pent16-5", "pent16-6"):
    rule = T[k].get("rule") or {}
    rule.pop("commune", None)
    if not rule:
        T[k].pop("rule", None)
# Tuesday and Wednesday after Trinity Sunday: the Mass of the 1st Sunday after
# Pentecost, as on the Monday; the import had put Trinity Sunday's into them.
for k in ("pent01-2", "pent01-3"):
    for field in FULL:
        T[k][field] = OrderedDict(T["pent01-1"][field])
        for lang in ("es", "fr"):
            book(lang, field).setdefault(k, OrderedDict())[field] = book(lang, field)["pent01-1"][field]

# ---- Martyrs in Paschaltide: the Paschal Common, beside the entry as "<key>p"
for k, date in (("04-23", "2024-04-23"), ("05-18", "2026-05-18")):
    S[k + "p"] = OrderedDict((f, S[k][f]) for f in ("officium", "rank", "rule") if f in S[k])
    whole(k + "p", date)

# ---- Ss Perpetua and Felicity before 1960: its own chant and Communion ------
S["03-06old"] = OrderedDict((f, v) for f, v in S["03-06"].items())
for lang in ("es", "fr"):
    for bk in (PROPERS[lang], LESSONS[lang]):
        bk["03-06old"] = OrderedDict(bk["03-06"])
one("03-06old", "tractus", "2024-03-06", source="graduale")
one("03-06old", "communio", "2024-03-06")

# ---- Single chants and prayers ----------------------------------------------
one("05-05", "gradualeP", "2025-05-05", source="graduale")
one("05-17", "gradualeP", "2024-05-17", source="graduale")
# St Joseph, moved past Easter (1962: 2035 and 2046).
one("03-19", "gradualeP", "2035-04-03", "1962", source="graduale")
one("03-10", "tractus", "2025-03-10", source="graduale")
one("07-24", "graduale", "2024-07-24")
one("12-20o", "graduale", "2027-12-20")
one("08-18bmv", "graduale", "2025-08-18")
one("11-29", "offertorium", "2024-11-29")
# Our Lady's Saturday in January after Septuagesima: the Tract.
one("C10b", "tractus", "2027-01-30", "1955", source="graduale")
# The prayer over the people of three ferias of Lent, and of the Wednesday of
# Holy Week in its pre-1955 form.
one("quad2-1", "superpopulum", "2024-02-26", "1962")
one("quad2-3", "superpopulum", "2024-02-28", "1962")
one("quad5-5feria", "superpopulum", "2024-03-22", "1962")
T["quad6-3r"]["superpopulum"] = OrderedDict(T["quad6-3"]["superpopulum"])
for lang in ("es", "fr"):
    PROPERS[lang].setdefault("quad6-3r", OrderedDict())["superpopulum"] = PROPERS[lang]["quad6-3"]["superpopulum"]

# ---- The Creed --------------------------------------------------------------
# Feasts of Our Lady: before 1960.
for k in ("07-16", "08-05", "09-24", "11-21"):
    by_rite(k, ("pre1955", "1955"), credo=True)
# The angels, St Mary Magdalene and every feast of an Apostle, and the eve of
# the Epiphany: until the decree of 1955.
for k in ("03-24", "05-08", "10-02", "10-24", "07-22", "08-01", "01-05"):
    by_rite(k, ("pre1955",), credo=True)
# St Anthony of Padua, Doctor of the Church since 1946.
by_rite("06-13", ("1955",), credo=True)

# ---- The preface ------------------------------------------------------------
set_rule("05-01", preface="Apostolis")
set_rule("01-18", preface="Apostolis")
# The Nativity's belongs, in 1960, to Christmas, its octave and Candlemas only
# (n. 484); before, also to Corpus Christi and the Transfiguration.
by_rite("pent01-4", ("1962",), preface="Communis")
set_rule("08-06", preface="Nat")
by_rite("08-06", ("1962",), preface="Communis")
by_rite("pent02-0", ("pre1955",), preface="Nat")

# ---- The collect of St Stephen's octave day -----------------------------------
# DO's Missal leaves it in Latin; the English is that of its Office (2 January).
S["01-02"]["oratio"]["eng"] = (
    "O Almighty and everlasting God, Who hast dedicated the first-fruits of Thy Martyrs with the blood of the Blessed "
    "Stephen; grant, we beseech Thee, that the same may pray for us also, who prayed even for his murderers to our Lord "
    "Jesus Christ Thy Son:\nWho liveth and reigneth with thee, in the unity of the Holy Ghost, God, world without end. Amen.")

# ---- Misprints, wherever they stand -------------------------------------------
def texts(x):
    """Every {"lat", "eng"} of an entry, those of its extra lessons included."""
    if isinstance(x, dict):
        if isinstance(x.get("lat"), str):
            yield x
        x = list(x.values())
    for y in x if isinstance(x, list) else ():
        yield from texts(y)


for v in texts([T, S]):
    v["lat"] = re.sub(r"([Qq]u)j", r"\1i", v["lat"]).replace("elóqui tua", "elóquia tua")
    # DO's mark for the crosses at the Gospel's title; the app shows one.
    for column in ("lat", "eng"):
        if v.get(column):
            v[column] = re.sub(r" \++(?: \++)* ", " + ", v[column])
MISPRINTS = {
    "es": (("Recibe. Señor. los dones", "Recibe, Señor, los dones"), ("reparados y amante", "reparador y amante"),
           ("Libano", "Líbano")),
    "fr": (("ﬄ", "ffl"), ("Nous avons reçus, Seigneur, ", "Nous avons reçu, Seigneur, "),
           ("Martyres perpétue", "Martyres Perpétue"), ("le Seigneur et en elle", "le Seigneur est en elle"),
           ("tissus d’or\n", "tissus d’or.\n"), ("bâtirai mon Église. (Alléluia.)", "bâtirai mon Église. Alléluia."),
           ("Léctio Epístolæ beáti Joánni Apóstoli.\n", "Lecture de l’Épître du bienheureux Apôtre Jean\n"),
           ("Léctio Epístolæ beáti Pauli Apóstoli ad Titum.\n", "Lecture de l’Épître du bienheureux Apôtre Paul à Tite\n"),
           ("Lectio prima Sancti Pauli apóstoli ad Thessalonicénses\n", "Lecture de la première Épître du bienheureux Apôtre Paul aux Thessaloniciens\n")),
}
for lang, pairs in MISPRINTS.items():
    for bk in (PROPERS[lang], LESSONS[lang]):
        for e in bk.values():
            for field, text in e.items():
                for wrong, right in pairs:
                    text = text.replace(wrong, right)
                e[field] = text

# ---- The people's answer to the Gospel's title stands in the Ordinary -------
for e in LESSONS["es"].values():
    if "evangelium" in e:
        e["evangelium"] = e["evangelium"].replace("\n℟. Gloria a Ti, Señor.", "")

for n in FILES:
    save(n, D[n])
print("written:", ", ".join(FILES))
