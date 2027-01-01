#!/usr/bin/env python3
"""The second prayers of the Mass (commemorations): Collect, Secret and
Postcommunion, in the three calendars. Writes mass_commemorations.json (Latin
and English, and which prayers each day has) and mass_commemorations_{es,fr}.json
in both asset folders and the staging folders. Idempotent.

Usage: build_commemorations.py RENDERS [--missing]
       RENDERS holds do_missa.py renders (English) in RENDERS/{1962,1955,pre1955},
       every day of each calendar, and in RENDERS/{es,fr}/<rite> the days that
       --missing lists (texts the app has in no other Mass).

The day's list comes from Divinum Officium, corrected where it departs from the
books (see correct()). Sources: Rubricae generales 1960 nn. 80, 106-114
and Rubricae Missalis nn. 433-453; the decree Cum nostra hac aetate (1955);
Additiones et Variationes V-VII and J. O'Connell, The Celebration of Mass
(1940), pp. 172-183, for the books before 1955.

Format of a day: the ids in order, separated by blanks. Signs before an id:
  &  joined to the prayer before it under one conclusion (1960: St Peter and
     St Paul, n. 110; the Propagation of the Faith, n. 453)
  |  an alternative to the prayer before it ("vel")
  ?  the prayer is at the priest's choice ("ad libitum"); this one is an example

"last_gospels" (before 1955): the days whose last Gospel is not St John's, with
the id of the commemoration it belongs to and the Mass it stands in (see
last_gospels.py).
"""
import datetime, functools, json, os, re, sys, unicodedata
from collections import Counter, OrderedDict, defaultdict

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
sys.path.insert(0, HERE)
from commemoration_names import NAMES  # noqa: E402
from commemoration_texts import FILL, LATIN_LEFT, LATIN_SLIPS, MARTHA, OF_ONE, SLIPS, TEXTS  # noqa: E402
from last_gospels import last_gospels  # noqa: E402

A, I = os.path.join(ROOT, "android/app/src/main/assets"), os.path.join(ROOT, "Introibo/Resources")
RITES = ("1962", "1955", "pre1955")
PARTS = ("oratio", "secreta", "postcommunio")
LANGS = ("eng", "es", "fr")


def read(name):
    return json.load(open(os.path.join(A, name), encoding="utf-8"))


def repaired(text, lang):
    """The text without the misprints listed in commemoration_texts.py."""
    for a, b in LATIN_SLIPS if lang == "lat" else ():
        text = re.sub(a, b, text)
    for a, b in SLIPS.get(lang, ()):
        text = text.replace(a, b)
    return text.strip()


@functools.lru_cache(maxsize=None)
def norm(lat):
    t = unicodedata.normalize("NFD", repaired(lat, "lat")).lower().replace("genetric", "genitric").replace("j", "i").replace("æ", "ae").replace("œ", "oe").replace("ǽ", "ae")
    return re.sub(r"[^a-z0-9]+", " ", "".join(c for c in t if not unicodedata.combining(c))).strip()


V = "aeiouáéíóúǽæœAEIOUÁÉÍÓÚǼÆŒ"
J_RE = re.compile(r"(?<![A-Za-zÀ-ÿǽǼæÆœŒ])I(?=[" + V + r"])|(?<![A-Za-zÀ-ÿǽǼæÆœŒ])i(?=[" + V + r"])|(?<=[" + V + r"])i(?=[" + V + r"])")


def spell_j(text):
    return re.sub(r"([Qq]u)j", r"\1i", J_RE.sub(lambda m: "J" if m.group(0) == "I" else "j", text))


# ------------------------------------------------------------- conclusions

CONCLUSIONS = OrderedDict([
    ("per", {"lat": "Per Dóminum nostrum Jesum Christum, Fílium tuum: qui tecum vivit et regnat in unitáte Spíritus Sancti, Deus, per ómnia sǽcula sæculórum. Amen.",
             "eng": "Through our Lord Jesus Christ, Thy Son, Who liveth and reigneth with Thee in the unity of the Holy Ghost, God, world without end. Amen."}),
    ("eundem", {"lat": "Per eúndem Dóminum nostrum Jesum Christum Fílium tuum, qui tecum vivit et regnat in unitáte Spíritus Sancti, Deus, per ómnia sǽcula sæculórum. Amen.",
                "eng": "Through the same our Lord Jesus Christ, Thy Son, Who liveth and reigneth with Thee in the unity of the Holy Ghost, God, world without end. Amen."}),
    ("ejusdem", {"lat": "Per Dóminum nostrum Jesum Christum, Fílium tuum: qui tecum vivit et regnat in unitáte ejúsdem Spíritus Sancti, Deus, per ómnia sǽcula sæculórum. Amen.",
                 "eng": "Through our Lord Jesus Christ, Thy Son, Who liveth and reigneth with Thee in the unity of the same Holy Ghost, God, world without end. Amen."}),
    ("vivis", {"lat": "Qui vivis et regnas cum Deo Patre, in unitáte Spíritus Sancti, Deus, per ómnia sǽcula sæculórum. Amen.",
               "eng": "Who livest and reignest with God the Father, in the unity of the Holy Ghost, God, world without end. Amen."}),
    ("vivit", {"lat": "Qui tecum vivit et regnat in unitáte Spíritus Sancti, Deus, per ómnia sǽcula sæculórum. Amen.",
               "eng": "Who liveth and reigneth with Thee in the unity of the Holy Ghost, God, world without end. Amen."}),
    ("eodem", {"lat": "Qui cum eódem Deo Patre et Spíritu Sancto vivis et regnas, Deus, per ómnia sǽcula sæculórum. Amen.",
               "eng": "Who with the same God the Father and the Holy Ghost livest and reignest, God, world without end. Amen."}),
])
CONCLUSION_TEXTS = {
    "es": {"per": "Por nuestro Señor Jesucristo, tu Hijo, que vive y reina contigo en la unidad del Espíritu Santo, Dios, por todos los siglos de los siglos. Amén.",
           "eundem": "Por el mismo Jesucristo nuestro Señor, tu Hijo, que vive y reina contigo en la unidad del Espíritu Santo, Dios, por todos los siglos de los siglos. Amén.",
           "ejusdem": "Por nuestro Señor Jesucristo, tu Hijo, que vive y reina contigo en la unidad del mismo Espíritu Santo, Dios, por todos los siglos de los siglos. Amén.",
           "vivis": "Tú que vives y reinas con Dios Padre en la unidad del Espíritu Santo, y eres Dios por todos los siglos de los siglos. Amén.",
           "vivit": "Que contigo vive y reina en la unidad del Espíritu Santo, Dios, por todos los siglos de los siglos. Amén.",
           "eodem": "Tú que con el mismo Dios Padre y el Espíritu Santo vives y reinas, Dios, por todos los siglos de los siglos. Amén."},
    "fr": {"per": "Par notre Seigneur Jésus-Christ, votre Fils, qui, étant Dieu, vit et règne avec vous, en l’unité du Saint-Esprit, dans tous les siècles des siècles. Ainsi soit-il.",
           "eundem": "Par le même Jésus-Christ notre Seigneur, votre Fils, qui, étant Dieu, vit et règne avec vous, en l’unité du Saint-Esprit, dans tous les siècles des siècles. Ainsi soit-il.",
           "ejusdem": "Par notre Seigneur Jésus-Christ, votre Fils, qui, étant Dieu, vit et règne avec vous, en l’unité du même Saint-Esprit, dans tous les siècles des siècles. Ainsi soit-il.",
           "vivis": "Vous qui, étant Dieu, vivez et régnez avec Dieu le Père, dans l’unité du Saint-Esprit, dans tous les siècles des siècles. Ainsi soit-il.",
           "vivit": "Qui, étant Dieu, vit et règne avec vous dans l’unité du Saint-Esprit, dans tous les siècles des siècles. Ainsi soit-il.",
           "eodem": "Vous qui, étant Dieu, vivez et régnez avec le même Dieu le Père et le Saint-Esprit, dans tous les siècles des siècles. Ainsi soit-il."},
}
BY_LATIN = {norm(c["lat"]).replace(" amen", ""): k for k, c in CONCLUSIONS.items()}
# A conclusion line, in any of the languages.
CONCLUSION = {
    "lat": re.compile(r"^(Per (e[uú]ndem )?D[oó]minum nostrum|Qui vivis et regnas|Qui tecum vivit|Qui cum e[oó]dem)"),
    "eng": re.compile(r"^(Through (the same )?(our Lord )?(Jesus|our)|Who livest and reignest|Who liveth and reigneth|Who with the same)"),
    "es": re.compile(r"^(Por (el mismo )?(Jesucristo )?[Nn]uestro Señor|Por el mismo (Señor|Jesucristo)|Tú,? que (vives|con el)|(El )?[Qq]ue (contigo )?vive y reina)"),
    "fr": re.compile(r"^(Par (le même )?(Jésus-Christ|notre Seigneur|Seigneur|N)|Vous,? qui,? étant Dieu|Qui,? étant Dieu|Qui vit et règne|Vous,? qui vivez)"),
}


def kind(line):
    t = re.sub(r" amen$", "", norm(line))
    if t.startswith("qui"):
        t = t.replace("in unitate eiusdem", "in unitate")  # Wednesday of Pentecost
    k = BY_LATIN.get(t)
    assert k, f"unknown conclusion: {line}"
    return k


# ------------------------------------------- the texts the app already has

STYLE = {}


def load_asset(name):
    a = open(os.path.join(A, name), encoding="utf-8").read()
    assert a == open(os.path.join(I, name), encoding="utf-8").read(), f"{name} differs between the two asset copies"
    second = a.split("\n", 2)[1]
    STYLE[name] = (len(second) - len(second.lstrip(" ")), a.endswith("\n"), a)
    return json.loads(a, object_pairs_hook=OrderedDict)


def save_asset(name, text):
    dirs = [A, I]
    for end, staging in (("_es.json", "spanish-translation"), ("_fr.json", "french-translation")):
        if name.endswith(end):
            dirs.append(os.path.join(ROOT, staging))
    for d in dirs:
        open(os.path.join(d, name), "w", encoding="utf-8").write(text)


def agree(text, lang, name):
    """"Ejus … cujus" stands for a man or a woman; the translations have to choose."""
    if text and re.match(r"S\. ", name):
        woman = bool(re.search(r"Virginis|Viduæ|Felicitatis|Sabinæ|Matris|Reginæ", name))
        for man, lady in OF_ONE[lang]:
            text = text.replace(man, lady) if woman else text.replace(lady, man)
    return text


MAIN = {n: load_asset(n) for n in ("missal_tempora.json", "missal_sanctoral.json", "missal_propers_es.json", "missal_propers_fr.json",
                                   "missal_readings_es.json", "missal_readings_fr.json")}
T, S, ES, FR, READ_ES, READ_FR = MAIN.values()


def first_prayer(text, lang):
    """A prayer and its conclusion, without the second prayer printed after it."""
    lines = text.split("\n")
    for i, x in enumerate(lines):
        if CONCLUSION[lang].match(x):
            return "\n".join(lines[:i + 1]).strip()
    return text


def repair_main():
    """The texts of the Masses themselves: the second Apostle's prayer, which
    stood inside the first one's text, becomes a commemoration; conclusions
    with a stray "eiusdem" (Divinum Officium's shorthand for "in unitáte
    ejúsdem"); 18 January had St Paul's Collect in English for St Peter's."""
    for data in (T, S):
        for key, e in data.items():
            for part in PARTS:
                v = e.get(part)
                if not isinstance(v, dict):
                    continue
                if "Amen. eiusdem" in v["lat"]:
                    v["lat"] = re.sub(r"in unitáte (Spíritus Sancti[^\n]*Amen\.) eiusdem\.?", r"in unitáte ejúsdem \1", v["lat"])
                    v["eng"] = re.sub(r"in the unity of (?:the )?(?:same )?(Holy Ghost[^\n]*Amen\.)(?: eiusdem\.?)?", r"in the unity of the same \1", v["eng"])
                if norm(v["lat"]).count("per eundem dominum") and "eiusdem spiritus" not in norm(v["lat"]) and FR.get(key, {}).get(part):
                    FR[key][part] = re.sub(r"(Par le même Seigneur Jésus-Christ[^\n]*) du même Saint-Esprit", r"\1 du Saint-Esprit", FR[key][part])
                for lang, box, field in (("lat", v, "lat"), ("eng", v, "eng"), ("es", ES.get(key, {}), part), ("fr", FR.get(key, {}), part)):
                    if box.get(field):
                        box[field] = repaired(box[field], lang)
                # "Per eúndem" where the English has "Through our Lord".
                if "Per eúndem" in v["lat"].split("\n")[-1]:
                    v["eng"] = re.sub(r"Through (?=our Lord Jesus Christ, [Tt]hy Son[^\n]*$)", "Through the same ", v["eng"])
    # Latin that stood in the translations.
    for data, lang in ((ES, "es"), (FR, "fr")):
        for e in data.values():
            for part, t in e.items():
                for a, b in LATIN_LEFT[lang]:
                    if a in t:
                        e[part] = t = "\n".join(b if x.startswith(a) else x for x in t.split("\n"))
    # St John before the Latin Gate has the Secret "Munéribus nostris" (Divinum Officium takes another Common's).
    for data, source, field in ((S, "04-24", None), (ES, "04-24", "secreta"), (FR, "04-24", "secreta")):
        if field:
            data["05-06"]["secreta"] = data[source]["secreta"]
        else:
            data["05-06"]["secreta"]["lat"], data["05-06"]["secreta"]["eng"] = data[source]["secreta"]["lat"], data[source]["secreta"]["eng"]
    # Within the octave of the Assumption the Mass is the feast's, whose prayers Pius XII
    # replaced in 1950; Divinum Officium's Office follows, its Mass keeps the old ones.
    for key in [k for k in S if re.fullmatch(r"08-(1[6-9]|2[01])bmv", k)]:
        for part in PARTS:
            S[key][part]["lat"], S[key][part]["eng"] = S["08-15"][part]["lat"], S["08-15"][part]["eng"]
            ES.setdefault(key, OrderedDict())[part] = ES["08-15"][part]
            FR.setdefault(key, OrderedDict())[part] = FR["08-15"][part]
    # St Margaret of Scotland and St Elizabeth: the English was another Common's, with "N." for the name.
    for key in ("06-10", "11-19"):
        for part in ("secreta", "postcommunio"):
            assert S[key][part]["lat"].split("\n")[0] == S["10-08"][part]["lat"].split("\n")[0]
            S[key][part]["eng"] = S["10-08"][part]["eng"]
    # "Ejus … cujus": the word for a man or a woman, by the saint of the Mass.
    for rite in ("", "_1955", "_pre1955"):
        for e in read(f"ordo{rite}.json").values():
            key = e.get("winnerKey")
            if key in S and key not in AGREED:
                AGREED.add(key)
                for part in PARTS:
                    for box, field, lang in ((S[key].get(part), "eng", "eng"), (ES.get(key), part, "es"), (FR.get(key), part, "fr")):
                        if box and box.get(field):
                            box[field] = agree(box[field], lang, e["name"])
    chair = first_prayer(S["02-22"]["oratio"]["eng"], "eng")
    assert "Peter" in chair and chair.split("\n")[1].startswith("Who livest")
    S["01-18"]["oratio"]["eng"] = chair
    for key in ("01-25", "02-22", "06-30", "08-01"):
        for part in PARTS:
            v = S[key][part]
            for lang, box, field in (("lat", v, "lat"), ("eng", v, "eng"), ("es", ES.get(key, {}), part), ("fr", FR.get(key, {}), part)):
                if box.get(field):
                    lines = [x for x in box[field].split("\n") if x.strip()]
                    cut = first_prayer(box[field], lang)
                    rest = [x for x in lines[len(cut.split("\n")):] if not re.match(r"^(Or[eé]mus|Let us pray|Oremos|Prions)", x)]
                    SECOND[key, part, lang] = rest
                    box[field] = cut


EVANGELISTS = {"Matth": ("Matthǽum", "Matthew", "San Mateo", "saint Matthieu"), "Marc": ("Marcum", "Mark", "San Marcos", "saint Marc"),
               "Luc": ("Lucam", "Luke", "San Lucas", "saint Luc"), "Jo": ("Joánnem", "John", "San Juan", "saint Jean")}
OPENINGS = {False: ("Sequéntia + sancti Evangélii secúndum ", "Continuation + of the Holy Gospel according to ", "Continuación + del santo Evangelio según ", "Suite + du saint Évangile selon "),
            True: ("Inítium + sancti Evangélii secúndum ", "Beginning + of the Holy Gospel according to ", "Comienzo + del santo Evangelio según ", "Commencement + du saint Évangile selon ")}


def repair_gospels():
    """The Gospels' headings, which had misprints, missing accents and English
    ones without the Evangelist's name; their references; St Martha's Gospel,
    whose Latin had no accents."""
    for data in (T, S):
        for key, e in data.items():
            g = e.get("evangelium")
            if not isinstance(g, dict):
                continue
            for a, b in BOOKS:
                g["ref"] = re.sub(a, b, g["ref"])
            g["lat"] = g["lat"].replace("In illo tempore:", "In illo témpore:")
            m = re.match(r"^(Sequ[eé]ntia|In[ií]tium|Lectio)\b.*sec[uú]ndum (Matth|Marc|Luc|Jo)", g["lat"])
            if not m:
                continue  # the Passions
            lines = [a + b for a, b in zip(OPENINGS[m.group(1).startswith("In")], EVANGELISTS[m.group(2)])]
            for box, field, line in ((g, "lat", lines[0]), (g, "eng", lines[1]), (READ_ES.get(key, {}), "evangelium", lines[2]), (READ_FR.get(key, {}), "evangelium", lines[3])):
                if box.get(field):
                    first, _, rest = box[field].partition("\n")
                    box[field] = line + "\n" + (rest if re.search(GOSPEL_HEADING, first) else box[field])
    for key in ("07-29", "08-15t"):
        g = S[key]["evangelium"]
        assert norm(g["lat"].split("\n", 1)[1]) == norm(MARTHA), key
        g["lat"] = g["lat"].split("\n")[0] + "\n" + MARTHA
        g["eng"] = g["eng"].replace("named Martha welcome Him", "named Martha welcomed Him")


# Misprints in the Latin of the Masses, and the words that were still spelled
# with "i" where all the rest has "j". Whole words only, each one listed.
MISPRINTS = {"quóies": "quóties", "dispósuii": "dispósuit", "Alleiúja": "Allelúja", "tu iet Episcopi": "tui et Episcopi"}
WITH_J = """eiúsdem cuius huius iam iuxta maius maióres proiécit iudícia iudícii iúgiter iuménta iuméntum iustus iustítia iustificáre
iustificatárum Iusti Iustínus Iesus Iesum Iesu Ierúsalem Iericho Ioseph Iacob Iósue eius allelúia Allelúia""".split()


def repair_spelling():
    words = dict(MISPRINTS, **{w: spell_j(w) for w in WITH_J if spell_j(w) != w})
    pattern = re.compile(r"(?<!\w)(" + "|".join(map(re.escape, words)) + r")(?!\w)")

    def walk(x):
        if isinstance(x, dict):
            for k, v in x.items():
                if k == "lat" and isinstance(v, str):
                    x[k] = pattern.sub(lambda m: words[m.group(1)], v)
                else:
                    walk(v)
        elif isinstance(x, list):
            for v in x:
                walk(v)
    for data in (T, S):
        walk(data)
        for e in data.values():
            if isinstance(e.get("officium"), str):
                e["officium"] = e["officium"].replace("Quadrageismæ", "Quadragesimæ")


GOSPEL_HEADING = r"(?i)evang|gospel|évangile"
# References in one form; the vigil of SS. Peter and Paul had "21:15-10".
BOOKS = ((r"^(Joh|Joannes|Ioannes)\b", "Joann"), (r"^Luc\.", "Luc"), (r"^Joann 21:15-10$", "Joann 21:15-19"))


PER = {"lat": "Per Dóminum nostrum Jesum Christum, Fílium tuum: qui tecum vivit et regnat in unitáte Spíritus Sancti, Deus, per ómnia sǽcula sæculórum. Amen.",
       "eng": "Through our Lord Jesus Christ, Thy Son, Who liveth and reigneth with Thee in the unity of the Holy Ghost, God, world without end. Amen.",
       "es": "Por nuestro Señor Jesucristo, tu Hijo, que vive y reina contigo en la unidad del Espíritu Santo, Dios, por todos los siglos de los siglos. Amén.",
       "fr": "Par notre Seigneur Jésus-Christ, votre Fils, qui, étant Dieu, vit et règne avec vous, en l’unité du Saint-Esprit, dans tous les siècles des siècles. Ainsi soit-il."}


def fill():
    """The few texts of the Masses that had no translation."""
    def box(lang, key, part):
        if lang != "eng":
            return (ES if lang == "es" else FR).setdefault(key, OrderedDict()), part
        m = re.fullmatch(r"lesson(\d)_(\w+)", part)
        return (T[key]["lessons"][int(m[1]) - 1][m[2]] if m else T[key][part]), "eng"
    for lang, texts in FILL.items():
        for (key, part), t in texts.items():
            b, f = box(lang, key, part)
            if (b.get(f) or "").strip():
                continue
            if t.startswith("="):
                source, *names = t[1:].split("|")
                c, g = box(lang, source, part)
                t = c[g].replace("God of our father,", "God of our fathers,")
                if names:
                    assert names[0] in t
                    t = t.replace(*names)
            elif not part.endswith("graduale"):
                t += "\n" + PER[lang]
            b[f] = t


def add_endings():
    """About ninety prayers of the Saints stood without their conclusion; all of
    them end "Per Dóminum nostrum". Good Friday has notes there, not prayers."""
    for data in (T, S):
        for key, e in data.items():
            for part in PARTS:
                v = e.get(part)
                if not isinstance(v, dict) or not v.get("lat") or key.startswith("quad6-5"):
                    continue
                for lang, box, field in (("lat", v, "lat"), ("eng", v, "eng"), ("es", ES.get(key, {}), part), ("fr", FR.get(key, {}), part)):
                    t = (box.get(field) or "").rstrip()
                    if t and "\n" not in t:
                        last = v["lat"].split("\n")[-1]
                        assert lang == "lat" or norm(last) == norm(PER["lat"]), (key, part, last)
                        box[field] = t + "\n" + PER[lang]
                        ENDED.append((key, part, lang))


SECOND = {}
AGREED = set()
ENDED = []
repair_main()
repair_gospels()
repair_spelling()
add_endings()
fill()
KNOWN = defaultdict(lambda: defaultdict(Counter))  # norm(Latin body) -> {lat, eng, es, fr} -> texts
ENTRY = {}                                         # (key, part) -> (Latin body, conclusion)


def body(text, lang):
    lines = [x.strip() for x in text.split("\n") if x.strip()]
    end = None
    if len(lines) > 1 and CONCLUSION[lang].match(lines[-1]):
        end = lines.pop()
    if lang != "lat":  # some translations are broken into lines
        lines = [" ".join(lines)]
    return (lines[0], end) if len(lines) == 1 else (None, None)


for data in (T, S):
    for key, e in data.items():
        for part in PARTS:
            if not isinstance(e.get(part), dict):
                continue
            lat, end = body(e[part]["lat"], "lat")
            if not lat:
                continue
            ENTRY[key, part] = (lat, kind(end) if end else "per")
            slot = KNOWN[norm(lat)]
            slot["lat"][lat] += 1
            for lang, text in (("eng", e[part]["eng"]), ("es", ES.get(key, {}).get(part)), ("fr", FR.get(key, {}).get(part))):
                t = body(text, lang)[0] if text else None
                if t:
                    slot[lang][t] += 1
# The second Apostle's prayer, as it stood in the Masses it has now left.
for (key, part, lang), rest in SECOND.items():
    lat = SECOND[key, part, "lat"]
    if lat and rest and lang != "lat":
        KNOWN[norm(lat[0])][lang][rest[0]] += 1
    elif lat and lang == "lat":
        KNOWN[norm(lat[0])]["lat"][lat[0].strip()] += 1

# -------------------------------------------------- Divinum Officium's Mass

HEADS = {h for hs, *_ in NAMES for h in hs}
OTHER = ("Pro ", "Ad poscenda", "Ad Spiritum", "Contra persecutores", "vel ", "de S. Maria")
DROP = re.compile(r"^!?(In Anniversario Dedicationis Ecclesiæ|Extra Ecclesiam dedicatam)")


def heading(line):
    """A commemoration's heading without "Commemoratio" and without the month's week of a Sunday."""
    if line.startswith("Commemoratio "):
        line = line[len("Commemoratio "):]
    elif not (line.startswith(OTHER) and len(line) < 60):
        return None
    line = line.strip(" .").replace("vel Pro papa", "|Pro papa").replace("vel Contra", "|Contra")
    return re.sub(r" (I|II|III|IV|V)\. (Augusti|Septembris|Octobris|Novembris)$", "", line)


def prayers(cell, date):
    """[[heading, [Latin], conclusion]] of a cell; the first is the main prayer."""
    out, cur = [], [None, [], None]
    for x in cell:
        if re.match(r"^(Or[eé]mus|℟\. |S\. |℣\. |M\. )", x) or DROP.match(x):
            continue
        h = heading(x)
        if not h and date[5:] == "08-01" and cur[1] and not CONCLUSION["lat"].match(x):
            h = "S. Pauli"  # St Peter's Chains: St Paul's prayer follows without a heading
            out.append(cur); cur = [h, [x], None]; continue
        if h:
            out.append(cur); cur = [h, [], None]; continue
        if CONCLUSION["lat"].match(x):
            cur[2] = x; continue
        cur[1].append(x)
    return out + [cur]


def cells_of(day):
    """{part: Latin lines} of a rendered Mass."""
    out = {}
    for c in day["cells"]:
        if not c:
            continue
        if c[0] == "Oratio" and "oratio" not in out:
            s = len(c) - c[::-1].index("Oratio") if "Lectio" in c else 1
            out["oratio"] = c[s:]
        elif "Secreta" in c:
            out["secreta"] = c[c.index("Secreta") + 1:]
        elif c[0] == "Postcommunio":
            e = next((i for i, x in enumerate(c) if x.lower().startswith(("oratio super populum", "deinde sacerdos"))), len(c))
            out["postcommunio"] = c[1:e]
    return out


# A vernacular line for a Latin one: where the two columns have the same number
# of lines they stand side by side; collected over every render, the commonest wins.
SIDE = {lang: defaultdict(Counter) for lang in LANGS}


def side_by_side(day, lang):
    for c, v in zip(day["cells"], day["vern"]):
        if lang == "fr":  # "Commémoraison" stands on a line of its own; notes begin with "!"
            v = [x for x in v if x != "Commémoraison" and not x.startswith("!")]
        if c and len(c) == len(v):
            for x, y in zip(c, v):
                if len(x) > 40 and x != y:
                    SIDE[lang][norm(x)][y] += 1


def load(rite, base):
    folder = os.path.join(base, rite)
    for name in sorted(os.listdir(folder)) if os.path.isdir(folder) else []:
        if re.fullmatch(r"\d{4}-\d\d-\d\d\.json", name):
            yield name[:10], json.load(open(os.path.join(folder, name), encoding="utf-8"))


# -------------------------------------------------------------- the prayers

LATIN = {}    # norm -> Latin, in the app's spelling
SETS = OrderedDict()  # id -> {"name": (lat, eng, es, fr), part: (norm, conclusion)}
BY_TEXT = {}  # (name, texts) -> id
LAST = {}     # (rite, name) -> id: the latest set of that name
APP_NAMES = {l: read(f"ordo_names_{l}.json") for l in ("en", "es", "fr")}
NAME = {}
for k in APP_NAMES["en"]:
    NAME.setdefault(norm(k), (k.replace("Quadrageismæ", "Quadragesimæ").replace("D.N.J.C", "D.N.J.C."), APP_NAMES["en"][k], APP_NAMES["es"].get(k), APP_NAMES["fr"].get(k)))
for hs, *four in NAMES:
    own = NAME.get(norm(four[0]), tuple(four))
    for h in hs + [four[0]]:
        NAME[norm(h)] = (four[0],) + tuple(own[1:])


def name_of(h):
    n = NAME.get(norm(h))
    assert n and all(n), f"no name for {h!r}: {n}"
    return n


def latin(text):
    k = norm(text)
    if k not in LATIN:
        LATIN[k] = spell_j(repaired(KNOWN[k]["lat"].most_common(1)[0][0] if k in KNOWN else text, "lat"))
    return k


def slug(name):
    t = norm(name)
    for a, b in (("infra hebdomadam", "hebd"), ("post pentecosten", "pent"), ("post epiphaniam", "epi"), ("in quadragesima", "quad"),
                 ("papae et martyris", "pm"), ("episcopi et martyris", "em"), ("episcopi et confessoris", "ec"), ("virginis et martyris", "vm"),
                 ("confessoris", "c"), ("martyrum", "mm"), ("martyris", "m"), ("virginis", "v"), ("beatae mariae v", "bmv"), ("infra octavam", "oct")):
        t = t.replace(a, b)
    return "-".join(t.split())[:44].rstrip("-")


def proper(rite, name, texts):
    """The prayers of the books where Divinum Officium prints others (checked
    against the Mass sheets of extraordinaryform.org, 1962)."""
    if rite == "1962" and name == "S. Marci Papæ Confessoris":  # the Common of Popes
        gregem = ENTRY["12-31", "oratio"][0].replace("Silvéstrum", "Marcum")
        return {"oratio": (gregem, "per"), "secreta": ENTRY["C4b", "secreta"], "postcommunio": ENTRY["C4b", "postcommunio"]}
    if name == "S. Agapiti Martyris":
        return dict(texts, secreta=ENTRY["01-03", "secreta"])
    if name.startswith("S. Joannis Apostoli ante Portam"):
        return dict(texts, secreta=ENTRY["05-06", "secreta"])
    if name == "In Vigilia S. Matthiæ Apostoli":
        return dict(texts, oratio=ENTRY["02-23o", "oratio"])
    if "infra Octavam Assumptionis" in name:
        return {p: ENTRY["08-15", p] for p in PARTS}
    return texts


def add(rite, h, texts):
    """The id of a prayer set; texts = {part: (Latin, conclusion)}."""
    name = name_of(h)
    texts = proper(rite, name[0], texts)
    key = (name[0],) + tuple((latin(texts[p][0]), texts[p][1]) for p in PARTS)
    if key not in BY_TEXT:
        i, n = slug(name[0]), 1
        while (i if n == 1 else f"{i}-{n}") in SETS:
            n += 1
        i = i if n == 1 else f"{i}-{n}"
        BY_TEXT[key] = i
        SETS[i] = dict(name=name, **{p: key[1 + j] for j, p in enumerate(PARTS)})
    LAST[rite, name[0]] = BY_TEXT[key]
    return BY_TEXT[key]


def from_entry(rite, key, h):
    """The prayers of one of the app's own Masses, as a commemoration."""
    return add(rite, h, {p: ENTRY[key, p] for p in PARTS})


def by_name(rite, h):
    """The prayers of that name in this calendar, else in the nearest one."""
    n = name_of(h)[0]
    return next(LAST[r, n] for r in (rite, "pre1955", "1955", "1962") if (r, n) in LAST)


# ---------------------------------------------------------------- the days

DAYS = {r: OrderedDict() for r in RITES}
LOOSE = []  # (rite, date, position, heading): a commemoration with its Collect only


# Before 1955: a Sunday on which a greater feast is kept has its Mass "resumed"
# on the first day of the week that leaves room for it (Additiones I, 6). On a
# weekday without a feast the app gives the Sunday's own Mass; on these days, of a
# simple feast or within a common octave, the Mass of the day commemorates it
# (O'Connell, The Celebration of Mass, 1940, n. 11, note 15: "But not the last
# Gospel of the Sunday").
RESUMED = {
    "2024-10-01": "pent19-0", "2025-02-03": "epi4-0", "2025-08-11": "pent09-0", "2025-08-26": "pent11-0",
    "2026-07-27": "pent09-0", "2026-08-18": "pent12-0", "2026-11-03": "pent23-0", "2027-07-27": "pent10-0",
    "2027-08-18": "pent13-0", "2027-08-26": "pent14-0", "2027-11-03": "epi4-0", "2028-07-04": "pent04-0",
    "2028-08-11": "pent09-0", "2029-05-30": "pent01-0a", "2029-06-27": "pent05-0", "2029-07-04": "pent06-0",
    "2030-01-19": "epi1-0a", "2030-10-01": "pent16-0",
}
SUNDAY_NAMES = {"pent01-0a": "Pro Dominicam I post Pentecosten", "epi1-0a": "Dominica infra Octavam Epiphaniæ"}


def sunday(rite, key):
    """The prayers of a Sunday of the year, as a commemoration."""
    name = SUNDAY_NAMES.get(key)
    if not name:
        n = ("", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII", "XIII", "XIV", "XV", "XVI",
             "XVII", "XVIII", "XIX", "XX", "XXI", "XXII", "XXIII")[int(re.search(r"\d+", key)[0])]
        name = f"Dominica {n} Post " + ("Pentecosten" if key.startswith("pent") else "Epiphaniam")
    return from_entry(rite, key, name)


# Headings of days that correct() sets by hand.
IGNORE = {("1955", "2030-01-13", "Die Octava Epiphaniæ")}


def same(a, b):
    """Two headings of the same prayer (the three prayers of a set do not always have the same one)."""
    a = a.lstrip("|")
    if a == "Pro rogationibus":
        return b in ("@litanies", "@rogations")
    if a == "Pro Dominica":  # the first Sunday after Pentecost, under Trinity Sunday
        return b == "Pro Dominicam I post Pentecosten"
    return name_or_none(a) == name_or_none(b)


def read_days(base):
    for rite in RITES:
        pending = []
        for date, day in load(rite, base):
            side_by_side(day, "eng")
            parts = {p: prayers(c, date)[1:] for p, c in cells_of(day).items()}
            out = []
            for i, (h, lines, _) in enumerate(parts.get("oratio", [])):
                if name_or_none(h) == "Pro Papa" and not h.startswith("|") and date[5:] == "05-18":
                    continue  # the anniversary of the living Pope's coronation
                sign = "|" if h.startswith("|") else "?" if "ad libitum" in h else ""
                h = h.lstrip("|")
                if h == "Pro rogationibus":
                    when = datetime.date.fromisoformat(date)
                    h = "@litanies" if "04-25" <= date[5:] <= "04-27" else "@rogations"
                    if h == "@rogations" and (when - easter(when.year)).days not in (36, 37, 38):
                        continue  # St Mark transferred: the Litanies are not transferred with him
                if (rite, date, h) in IGNORE:
                    continue
                texts = {}
                for p in PARTS:
                    hit = [x for x in parts[p] if same(x[0], h)]
                    if len(hit) == 1 and len(hit[0][1]) == 1:
                        texts[p] = [hit[0][1][0], hit[0][2]]
                if len(texts) < 3:
                    pending.append((date, len(out), h)); out.append("?" + h); continue
                out.append((sign, h, texts))
            DAYS[rite][date] = out
        # Divinum Officium prints a conclusion only after the last commemoration:
        # each prayer's own one is found on a day where it is the last.
        ends = defaultdict(Counter)
        for out in DAYS[rite].values():
            for x in out:
                if isinstance(x, tuple):
                    for p, (t, c) in x[2].items():
                        if c:
                            ends[norm(t)][kind(c)] += 1
        ENDS[rite] = ends
        for date, out in DAYS[rite].items():
            for i, x in enumerate(out):
                if isinstance(x, tuple):
                    out[i] = x[0] + add(rite, x[1], {p: (t, conclusion(rite, t, c)) for p, (t, c) in x[2].items()})
        for date, i, h in pending:
            LOOSE.append((rite, date, i, h))


ENDS = {}
NO_END = set()


def conclusion(rite, text, c):
    if c:
        return kind(c)
    k = norm(text)
    for r in (rite,) + RITES:
        if ENDS.get(r, {}).get(k):
            return ENDS[r][k].most_common(1)[0][0]
    own = {e for (key, p), (lat, e) in ENTRY.items() if norm(lat) == k}
    if len(own) == 1:
        return own.pop()
    NO_END.add((text, tuple(sorted(own))))
    return "per"


def name_or_none(h):
    n = NAME.get(norm(h.lstrip("|")))
    return n[0] if n else h


def easter(y):
    a, b, c = y % 19, y // 100, y % 100
    d, e, f = b // 4, b % 4, (b + 8) // 25
    g = (b - f + 1) // 3
    h = (19 * a + b - d - g + 15) % 30
    k = (32 + 2 * e + 2 * (c // 4) - h - c % 4) % 7
    m = (a + 11 * h + 22 * k) // 451
    return datetime.date(y, (h + k - 7 * m + 114) // 31, (h + k - 7 * m + 114) % 31 + 1)


def correct():
    """CORRECTIONS: where Divinum Officium's list departs from the books."""
    ordo = {"1962": read("ordo.json"), "1955": read("ordo_1955.json"), "pre1955": read("ordo_pre1955.json")}
    day = datetime.timedelta(days=1)
    lit, mission = {}, {}
    for rite in RITES:
        lit[rite] = by_name(rite, "@litanies")
        mission[rite] = by_name(rite, "Pro Propagatione Fidei")
    saint = lambda rite, key, h: from_entry(rite, key, h)

    for rite in RITES:
        D = DAYS[rite]
        years = range(int(min(D)[:4]), int(max(D)[:4]) + 1)
        for y in years:
            E = easter(y)
            # The Greater Litanies: 25 April, or the Tuesday after when Easter
            # Sunday or Monday falls on it. Commemorated at every Mass, and on
            # a Sunday of 1960 in place of St Mark (n. 109-111).
            d = datetime.date(y, 4, 25)
            if d in (E, E + day):
                d = E + 2 * day
            d = str(d)
            now = [x for x in D[d] if x != lit[rite]]
            if rite == "1962":
                D[d] = [lit[rite]]
            else:
                special = [x for x in now if kind_of(x) == "c"]
                common = [x for x in now if kind_of(x) != "c"]
                D[d] = special + [lit[rite]] + common
            # The Propagation of the Faith, on the Sunday before the last of
            # October: in 1960 under one conclusion with the prayer of the day
            # (n. 453), before it as the last of the prayers.
            d = next(datetime.date(y, 10, k) for k in range(18, 25) if datetime.date(y, 10, k).weekday() == 6)
            rest = [x for x in D[str(d)] if x != mission[rite]]
            if d == datetime.date(y, 10, 18) and rite == "1962":
                assert [SETS[x]["name"][0] for x in rest] == ["S. Lucæ Evangelistæ"], (d, rest)
            D[str(d)] = ["&" + mission[rite]] + rest if rite == "1962" else rest + [mission[rite]]
        for d, now in D.items():
            name = ordo[rite][d]["name"]
            # The other of the two Apostles, under one conclusion since 1960 (n. 110).
            if rite == "1962" and d[5:] in ("01-25", "02-22", "06-30") and now and SETS[now[0]]["name"][0] in ("S. Petri Apostoli", "S. Pauli Apostoli"):
                now[0] = "&" + now[0]
            if rite == "1955":
                # Sundays and the ferias of Lent and Advent come first (III, 2), after
                # the other of the two Apostles, who belongs to the Mass of the feast.
                first = ("S. Petri Apostoli", "S. Pauli Apostoli") if d[5:] in ("01-25", "02-22", "06-30") else ()
                D[d] = now = sorted(now, key=lambda x: -1 if SETS[x]["name"][0] in first and ordo[rite][d]["winnerKey"].startswith(d[5:])
                                    else 0 if re.match(r"^(Dominica|Feria|Sabbato)", SETS[x]["name"][0]) else 1 if x != mission[rite] else 2)
            if rite == "pre1955":
                # The Holy Family: the Sunday before the day within the octave (Additiones VII, 5).
                D[d] = now = sorted(now, key=lambda x: 0 if x.startswith("dominica-oct-epiphaniae") else 1)
                if name.startswith("Dominica in Palmis") or "Omnium Fidelium Defunctorum" in name:
                    D[d] = now = []
                # The octave of Pentecost: one prayer, for the Church or for the Pope.
                church, pope = by_name(rite, "Contra persecutores Ecclesiæ"), by_name(rite, "Pro papa")
                if now and now[-1] == church:
                    now.append("|" + pope)
                elif now[-2:] == [church, pope]:
                    now[-1] = "|" + pope
        if rite != "1962":
            # The vigil of the Ascension, on a feast kept on that Wednesday; and
            # before 1955 the Rogations at every Mass of the three days that is
            # not their own (O'Connell, p. 179).
            for y in years:
                wed = easter(y) + 38 * day
                for n in range(3):
                    d = str(wed - (2 - n) * day)
                    e, now = ordo[rite][d], D[d]
                    extra = []
                    if n == 2 and e["winnerKey"] != "pasc5-3":
                        extra.append(saint(rite, "pasc5-3", "@vigil-ascension"))
                    if rite == "pre1955" and not (n < 2 and e["winnerKey"] in ("pasc5-1", "pasc5-2")):
                        now = [x for x in now if "Rogationibus" not in SETS[x.lstrip("|?")]["name"][0]]
                        extra.append(saint(rite, "pasc5-1", "@rogations"))
                    if not extra:
                        continue
                    special = [x for x in now if kind_of(x) == "c"]
                    common = [x for x in now if kind_of(x) != "c"][:1 if len(special + extra) == 1 else 0]
                    if not common and len(special + extra) == 1 and e["winnerKey"] == "pasc5-3":
                        common = [by_name(rite, "de S. Maria")]
                    D[d] = extra + special + common

    # 1960: one day where the app's calendar keeps the feria (n. 33) and Divinum Officium the feast.
    DAYS["1962"]["2049-03-09"] = [by_name("1962", "S. Franciscæ Romanæ Viduæ")]
    # 1955: the Baptism of the Lord on a Sunday yields to the Holy Family, "without
    # any commemoration" (II, 16); Mission Sundays that had lost the saint of the
    # day; feasts on a Sunday, which commemorate the Sunday.
    DAYS["1955"]["2030-01-13"] = []
    for d in ("2024-10-20", "2030-10-20"):
        DAYS["1955"][d] = [by_name("1955", "S. Joannis Cantii Confessoris"), mission["1955"]]
    DAYS["1955"]["2025-05-11"] = [saint("1955", "pasc3-0", "Dominica III Post Pascha")]
    DAYS["1955"]["2027-04-25"] = [saint("1955", "pasc4-0", "Dominica IV Post Pascha"), lit["1955"]]
    for r in ("1955", "pre1955"):
        DAYS[r]["2029-11-18"] = [saint(r, "epi6-0", "Dominica VI Post Epiphaniam")]
        # The Assumption on a Sunday: a feast of Our Lady does not take the Sunday's place.
        DAYS[r]["2027-08-15"] = [sunday(r, "pent13-0")]
    # Before 1955: Trinity Sunday commemorates the Sunday alone, as a primary
    # feast of the Lord (Additiones VII, 1); Low Sunday the saint of the day; the
    # Saturday within the octave of Our Lady's Nativity its simple feast.
    P = DAYS["pre1955"]
    for y in range(2024, 2031):
        P[str(easter(y) + 56 * day)] = [by_name("pre1955", "Pro Dominicam I post Pentecosten")]
    P["2025-04-27"] = [saint("pre1955", "04-27", "S. Petri Canisii Confessoris et Ecclesiæ Doctoris")]
    P["2027-04-04"] = [saint("pre1955", "04-04", "S. Isidori Episcopi Confessoris et Ecclesiæ Doctoris")]
    P["2028-04-23"] = [saint("pre1955", "04-23", "S. Georgii Martyris")]
    P["2030-04-28"] = [saint("pre1955", "04-28", "S. Pauli a Cruce Confessoris"), by_name("pre1955", "S. Vitalis Martyris")]
    spirit = by_name("pre1955", "Ad Spiritum Sanctum")
    P["2027-09-11"] = [by_name("pre1955", "Ss. Proti et Hyacinthi Martyrum"), spirit]
    P["2028-09-09"] = [by_name("pre1955", "S. Gorgonii Martyris"), spirit]
    # The vigil of the Immaculate Conception is anticipated when 7 December is a Sunday.
    vigil = by_name("pre1955", "In Vigilia Conceptionis Immaculatæ")
    P["2025-12-07"].remove(vigil)
    P["2025-12-06"].append(vigil)
    # The Mass of the Sunday within the octave of the Epiphany, on the Monday.
    for d in ("2024-01-08", "2026-01-12", "2027-01-11", "2028-01-10", "2029-01-08"):
        P[d] = [by_name("pre1955", "Infra Octavam Epiphaniæ")] + [x for x in P[d] if SETS[x]["name"][0].startswith("S. ")]
    # The Sundays resumed: one prayer more, so one fewer of the common ones.
    for d, key in RESUMED.items():
        special = [x for x in P[d] if kind_of(x) == "c"]
        common = [x for x in P[d] if kind_of(x) != "c"]
        P[d] = [sunday("pre1955", key)] + special + (common[:1] if not special else [])
    # The vigil of All Saints, anticipated on Saturday, has the prayers of its own day.
    P["2027-10-30"] = [spirit, by_name("pre1955", "Contra persecutores Ecclesiæ"), "|" + by_name("pre1955", "Pro papa")]


COMMON = {"Ad poscenda suffragia Sanctorum", "Pro vivis et mortuis", "De Spiritu Sancto", "De S. Maria", "De S. Maria, tempore Adventus",
          "De S. Maria, tempore Nativitatis", "Contra persecutores Ecclesiæ", "Pro Papa", "Pro Fidei Propagatione"}


def kind_of(x):
    """"c" for a commemoration, "o" for one of the other prayers."""
    return "o" if SETS[x.lstrip("&|?")]["name"][0] in COMMON else "c"


def fill_loose():
    """Commemorations of which Divinum Officium prints the Collect alone (the
    others being of the Common): the same saint's on another day, else those of
    the saint's own Mass."""
    for rite, date, i, h in LOOSE:
        n = name_of(h)[0]
        x = next((LAST[r, n] for r in (rite,) + RITES if (r, n) in LAST), None) or from_entry(rite, date[5:], h)
        now = DAYS[rite][date]
        assert now[i].startswith("?"), (rite, date, now)
        now[i] = x


def vernacular(k, lang, i=None):
    """The text in a language: the app's own where the Latin stands in a Mass, else Divinum Officium's."""
    return agree(wording(k, lang), lang, SETS[i]["name"][0]) if i else wording(k, lang)


def wording(k, lang):
    english = SIDE["eng"].get(k, {}) if lang != "eng" else {}
    dos = Counter({t: n for t, n in SIDE[lang].get(k, {}).items() if t not in english})  # Divinum Officium leaves the English where it has no text
    own = next((t[lang] for lat, t in TEXTS if lang in t and k.startswith(norm(lat))), None)
    for source in (own, KNOWN[k][lang] if k in KNOWN else None, OLD[lang].get(k), dos):
        if isinstance(source, str):
            return source
        if source:
            text = repaired(source.most_common(1)[0][0], lang)
            if lang == "fr" and source is dos:  # its capitals of reverence; the app's other Masses have none
                text = re.sub(r"(?<=[^.!?:] )(Vous|Votre|Vos)\b", lambda m: m.group(0).lower(), re.sub(r"^O Dieu", "Ô Dieu", text))
            # a conclusion begun inside the text, and a missing full stop
            text = re.sub(r",? (notre Seigneur Jésus-Christ votre Fils, )?qui,? (étant Dieu, vit et règne|avec vous…)\.?$", lambda m: m.group(1) and ", " + m.group(1)[:-2] or "", text)
            text = re.sub(r"auprès de celui$", "auprès de lui", text)
            return text if re.search(r"[.:,;!]$", text) else text + "."


OLD = {lang: {} for lang in LANGS}


def old_output():
    """The texts of the last build, so that a text no longer printed elsewhere is not lost."""
    path = os.path.join(A, "mass_commemorations.json")
    if not os.path.exists(path):
        return
    en = json.load(open(path, encoding="utf-8"))["prayers"]
    other = {l: json.load(open(os.path.join(A, f"mass_commemorations_{l}.json"), encoding="utf-8"))["prayers"] for l in ("es", "fr")}
    for i, e in en.items():
        for p in PARTS:
            k = norm(e[p]["lat"])
            OLD["eng"].setdefault(k, e[p]["eng"])
            for l in ("es", "fr"):
                OLD[l].setdefault(k, other[l][i][p])


def dump(obj):
    return json.dumps(obj, ensure_ascii=False, indent=1) + "\n"


if __name__ == "__main__":
    base = sys.argv[1]
    old_output()
    read_days(base)
    fill_loose()
    correct()
    for lang in ("es", "fr"):
        for rite in RITES:
            for date, day in load(rite, os.path.join(base, lang)):
                side_by_side(day, lang)
    used = Counter(x.lstrip("&|?") for r in RITES for v in DAYS[r].values() for x in v)
    missing = defaultdict(set)
    for i in used:
        for p in PARTS:
            for lang in LANGS:
                if not vernacular(SETS[i][p][0], lang, i):
                    missing[i].add(lang)
    print(len(used), "prayer sets;", "without a text:", {l: sum(l in v for v in missing.values()) for l in LANGS}, "; conclusion not found:", len(NO_END))
    if "--missing" in sys.argv:
        for i, langs in missing.items():
            r, d = next((r, d) for r in ("pre1955", "1955", "1962") for d, v in DAYS[r].items() if i in [x.lstrip("&|?") for x in v])
            print(r, d, i, " ".join(sorted(langs)))
        sys.exit()
    order = [i for i in SETS if i in used]
    en = OrderedDict([("conclusions", CONCLUSIONS), ("prayers", OrderedDict()), ("days", OrderedDict())])
    for i in order:
        s = SETS[i]
        e = OrderedDict([("name", OrderedDict([("lat", s["name"][0]), ("eng", s["name"][1])]))])
        if kind_of(i) == "o":
            e["common"] = True
        for p in PARTS:
            k, c = s[p]
            e[p] = OrderedDict([("lat", LATIN[k]), ("eng", vernacular(k, "eng", i)), ("end", c)])
        en["prayers"][i] = e
    for r in RITES:
        en["days"][r] = OrderedDict((d, " ".join(v)) for d, v in DAYS[r].items() if v)
    gospels = last_gospels({d: v.split() for d, v in en["days"]["pre1955"].items()}, lambda i: SETS[i]["name"][0], read("ordo_pre1955.json"), {**T, **S}, RESUMED)
    en["last_gospels"] = OrderedDict((d, f"{i} {key}") for d, (i, key) in gospels.items())
    print(len(gospels), "days with another last Gospel than St John's before 1955")
    out = {"mass_commemorations.json": en}
    for n, l in ((2, "es"), (3, "fr")):
        out[f"mass_commemorations_{l}.json"] = OrderedDict([
            ("conclusions", CONCLUSION_TEXTS[l]),
            ("prayers", OrderedDict((i, OrderedDict([("name", SETS[i]["name"][n])] + [(p, vernacular(SETS[i][p][0], l, i)) for p in PARTS])) for i in order))])
    for name, obj in out.items():
        save_asset(name, dump(obj))
    for name, obj in MAIN.items():
        indent, newline, _ = STYLE[name]
        save_asset(name, json.dumps(obj, ensure_ascii=False, indent=indent) + ("\n" if newline else ""))
