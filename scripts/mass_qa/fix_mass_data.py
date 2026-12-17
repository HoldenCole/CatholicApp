#!/usr/bin/env python3
"""Repairs to the Mass data found by the day-by-day comparison with Divinum
Officium (scripts/mass_qa/compare.py). Idempotent; writes both asset copies
(android/app/src/main/assets and Introibo/Resources) identically.

Texts imported from DO come from its rendered Mass (do_missa.py output) in
four columns: Latin (from the 1955 render, which keeps the j spelling of the
app's Missal, when that day has the same formulary; else the 1960 render),
English, Spanish and French.

Usage: fix_mass_data.py MQ_DIR [APP_DIR]
       MQ_DIR holds the do_1962_English, do_1962_Espanol, do_1962_Francais and
       do_1955_English renders; APP_DIR a MassAuditDump of the same year
       (<out>/1962), for the oration conclusions (#12).
"""
import json, os, re, sys
from collections import OrderedDict

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
sys.path.insert(0, HERE)
from do_formulary import formulary, ember_lessons  # noqa: E402
from compare import sim  # noqa: E402

A = os.path.join(ROOT, "android/app/src/main/assets")
I = os.path.join(ROOT, "Introibo/Resources")
MQ = sys.argv[1] if len(sys.argv) > 1 else os.environ.get("MQ", "/tmp/mq")

FILES = ["missal_tempora.json", "missal_sanctoral.json", "missal_propers_es.json", "missal_propers_fr.json",
         "missal_readings_es.json", "missal_readings_fr.json", "canon_variants.json", "canon_variants_es.json",
         "canon_variants_fr.json", "missal.json", "missal_es.json", "missal_fr.json"]


STYLE = {}


def load(name):
    a = open(os.path.join(A, name), encoding="utf-8").read()
    i = open(os.path.join(I, name), encoding="utf-8").read()
    assert a == i, f"{name} differs between the two asset copies"
    second = a.split("\n", 2)[1]
    STYLE[name] = (len(second) - len(second.lstrip(" ")), a.endswith("\n"))
    return json.loads(a, object_pairs_hook=OrderedDict)


def save(name, data):
    indent, newline = STYLE[name]
    text = json.dumps(data, ensure_ascii=False, indent=indent) + ("\n" if newline else "")
    dirs = [A, I]
    # The vernacular overlays are staged byte-identically in
    # spanish-translation/ and french-translation/ (scripts/sync_*_assets.py).
    for lang, staging in (("_es.json", "spanish-translation"), ("_fr.json", "french-translation")):
        if name.endswith(lang) and os.path.exists(os.path.join(ROOT, staging, name)):
            dirs.append(os.path.join(ROOT, staging))
    for d in dirs:
        open(os.path.join(d, name), "w", encoding="utf-8").write(text)


D = {n: load(n) for n in FILES}
T, S = D["missal_tempora.json"], D["missal_sanctoral.json"]
ES, FR = D["missal_propers_es.json"], D["missal_propers_fr.json"]
RES, RFR = D["missal_readings_es.json"], D["missal_readings_fr.json"]
log = []


def entry(key):
    return T.get(key) if key in T else S.get(key)


def do_day(date, lang="English", version="1962"):
    p = os.path.join(MQ, f"do_{version}_{lang}", date + ".json")
    return json.load(open(p, encoding="utf-8"))


def do_formulary(date):
    """{field: {"lat", "eng", "es", "fr", "ref"?}} for a day's Mass."""
    en = formulary(do_day(date))
    es = formulary(do_day(date, "Espanol"))
    fr = formulary(do_day(date, "Francais"))
    try:
        j = formulary(do_day(date, "English", "1955"))
        same = sim(j.get("introitus", {}).get("lat", ""), en.get("introitus", {}).get("lat", "")) > 0.9 and \
            sim(j.get("oratio", {}).get("lat", ""), en.get("oratio", {}).get("lat", "")) > 0.9
    except FileNotFoundError:
        j, same = {}, False
    out = {}
    for k, v in en.items():
        if k == "lessons_raw":
            continue
        lat = (j.get(k) or {}).get("lat") if same and (j.get(k) or {}).get("lat") else j_spelling(v["lat"])
        out[k] = {"lat": lat, "eng": v["eng"],
                  "es": vernacular_amen((es.get(k) or {}).get("eng", ""), "es"),
                  "fr": vernacular_amen((fr.get(k) or {}).get("eng", ""), "fr")}
        if v.get("ref"):
            out[k]["ref"] = v["ref"]
    return out


V = "aeiouáéíóúǽæœAEIOUÁÉÍÓÚǼÆŒ"
J_RE = re.compile(r"(?<![A-Za-zÀ-ÿǽǼæÆœŒ])I(?=[" + V + r"])|(?<![A-Za-zÀ-ÿǽǼæÆœŒ])i(?=[" + V + r"])|(?<=[" + V + r"])i(?=[" + V + r"])")


def j_spelling(lat):
    """The 1960 render spells the consonantal i as i (Iesum, eius); the
    app's Missal keeps j (Jesum, ejus): an i that begins a word before a
    vowel, or stands between two vowels, is a j."""
    return J_RE.sub(lambda m: "J" if m.group(0) == "I" else "j", lat)


def vernacular_amen(text, lang):
    if lang not in ("es", "fr"):
        return text
    return re.sub(r"(?m) Amen\.$", " Amén." if lang == "es" else " Ainsi soit-il.", text)


READINGS = ("lectio", "evangelium")


FR_EVANGELIST = {"Matthǽum": "Matthieu", "Marcum": "Marc", "Lucam": "Luc", "Joánnem": "Jean", "Ioánnem": "Jean"}


def fr_gospel_title(text):
    """DO's French column keeps the Latin title of the Gospel; the app's French
    Missal says "Suite + du saint Évangile selon saint …"."""
    first, _, rest = text.partition("\n")
    m = re.match(r"^Sequéntia [✠+] sancti Evangélii secúndum (\w+)", first)
    if m and m.group(1) in FR_EVANGELIST:
        first = "Suite + du saint Évangile selon saint " + FR_EVANGELIST[m.group(1)]
    return first + ("\n" + rest if rest else "")


def put(key, field, f, target=None):
    """Write one DO field into an entry (Latin/English) and the es/fr overlays."""
    target = target if target is not None else entry(key)
    val = OrderedDict([("lat", f["lat"]), ("eng", f["eng"])])
    if f.get("ref"):
        val["ref"] = f["ref"]
    target[field] = val
    for lang, ov, rov in (("es", ES, RES), ("fr", FR, RFR)):
        if not f.get(lang):
            continue
        book = rov if field in READINGS else ov
        text = fr_gospel_title(f[lang]) if lang == "fr" and field == "evangelium" else f[lang]
        book.setdefault(key, OrderedDict())[field] = text


def set_rule(key, **kw):
    e = entry(key)
    rule = e.get("rule") or OrderedDict()
    for k, v in kw.items():
        rule[k] = v
    e["rule"] = rule


def by_rite(key, rite, **kw):
    e = entry(key)
    rule = e.get("rule") or OrderedDict()
    br = rule.get("byRite") or OrderedDict()
    r = br.get(rite) or OrderedDict()
    r.update(kw)
    br[rite] = r
    rule["byRite"] = br
    e["rule"] = rule


# ---- #5/#6 Rules that differ by rite (DO evidence, all three rites) ---------
# 12-28 Holy Innocents: 1960 Glória (red); before, none (violet).
by_rite("12-28", "1962", gloria=True)
# 01-25 Conversion of St Paul: no Credo in 1960 (not a natalitium).
by_rite("01-25", "1962", credo=False)
by_rite("01-25r", "1962", credo=False)
# 06-24 Nativity of St John Baptist: DO "no Credo (sed tempore Octava aut
# rubrica 196) Credo" — the 1960 Credo was dropped at import.
by_rite("06-24", "1962", credo=True)
# 08-21 St Jane Frances: "(rubrica tridentina aut rubrica divino) Credo".
by_rite("08-21", "1962", credo=False)
by_rite("08-21", "1955", credo=False)
# Sunday III after Pentecost: the Sacred Heart preface belonged to its
# octave (abolished 1955); 1955 and 1960 say the Trinity preface.
for k in ("pent03-0", "pent03-0r"):
    if k in T:
        by_rite(k, "1962", preface="Trinitate")
        by_rite(k, "1955", preface="Trinitate")
# Popes: the Common of Supreme Pontiffs (Si díligis) has the preface of the
# Apostles in 1955 and 1960 (DO: 05-25, 09-03, 09-23, 10-14, 11-12, 11-23).
for k, e in S.items():
    intro = (e.get("introitus") or {}).get("lat", "")
    if (k in ("09-03", "11-23") or intro.startswith("Si díligis me, Simon Petre")) and not (e.get("rule") or {}).get("preface") \
            and re.match(r"^\d\d-\d\d", k):
        by_rite(k, "1962", preface="Apostolis")
        by_rite(k, "1955", preface="Apostolis")
        log.append(f"pope preface: {k} {e.get('officium')}")

# ---- #7 Formularies repaired from DO (date of the evidence) -----------------
FULL = ["introitus", "oratio", "lectio", "graduale", "evangelium", "offertorium", "secreta", "communio", "postcommunio"]


def import_full(key, date, fields=FULL, new=None, as_field=None):
    f = do_formulary(date)
    target = entry(key) if new is None else new
    for fld in fields:
        if fld in f:
            put(key, as_field or fld, f[fld], target)
    log.append(f"{key}: {', '.join(fields)} from DO {date}")
    return f


# Ss Cyril and Methodius, St Hyacinth, St John Eudes: the import mixed in
# another Common and lost the Gradual.
import_full("07-07", "2027-07-07")
import_full("08-17", "2027-08-17")
import_full("08-19", "2027-08-19")
# Monday after Trinity (pent01-1): Sunday I after Pentecost, whole.
import_full("pent01-1", "2027-05-24")
# St Hilary: the Common of Doctors, not of a Confessor Bishop.
S["01-14"] = S.get("01-14") or OrderedDict([("officium", "S. Hilarii Episcopi Confessoris Ecclesiæ Doctoris"), ("rank", 3)])
import_full("01-14", "2027-01-14")
if (S["01-14"].get("rule") or {}).get("commune"):
    del S["01-14"]["rule"]["commune"]
# Paschaltide Graduals of St Justin, St Paul of the Cross, St Monica.
for k, d in (("04-14", "2027-04-14"), ("04-28", "2027-04-28"), ("05-04", "2027-05-04")):
    f = do_formulary(d)
    put(k, "gradualeP", f["graduale"])
    log.append(f"{k}: gradualeP from DO {d}")
# Martyrs in Paschaltide: the Paschal Common (Protexísti). Kept as "<key>p"
# beside the entry, which keeps its form for a year the day falls in Lent.
for k, d in (("04-13", "2027-04-13"), ("04-24", "2027-04-24"), ("05-07", "2027-05-07"), ("04-29", "2027-04-29")):
    base = S[k]
    newe = OrderedDict([("officium", base["officium"]), ("rank", base.get("rank"))])
    if base.get("rule"):
        newe["rule"] = base["rule"]
    S[k + "p"] = newe
    import_full(k + "p", d)
    log.append(f"{k}p: Paschaltide form from DO {d}")

# Our Lady's Saturday in the season's form (DO's C10b, C10c, C10Pasc).
for k, d, name in (("C10b", "2027-01-02", "Beatæ Mariæ Virginis in Sabbato: Vultum tuum"),
                   ("C10Pasc", "2027-04-10", "Beatæ Mariæ Virginis in Sabbato: Salve Sancta Parens (Tempore Paschali)"),
                   ("C10c", "2028-02-19", "Beatæ Mariæ Virginis in Sabbato: Salve Sancta Parens (post Purificationem)")):
    S[k] = OrderedDict([("officium", name), ("rank", 0)])
    f = do_formulary(d)
    for fld in FULL:
        if fld in f:
            put(k, fld, f[fld], S[k])
    if k == "C10c" and "graduale" in f:
        # Septuagesima: Gradual and Tract; after Epiphany the Alleluia instead.
        put(k, "tractus", f["graduale"], S[k])
        f2 = do_formulary("2025-02-15")
        if "graduale" in f2:
            put(k, "graduale", f2["graduale"], S[k])
    log.append(f"{k}: from DO {d}")

# Days within the octave of Christmas (1960: Die V-VII infra Octavam):
# Puer natus with the readings of the Mass at dawn (DO Tempora/Nat30).
for k in ("nat29", "nat30", "nat31"):
    if k in T:
        e = T[k]
        if (e.get("rule") or {}).get("commune"):
            del e["rule"]["commune"]
            if not e["rule"]:
                del e["rule"]
        import_full(k, "2026-12-29")

# Palm Sunday: the Passion of 1955/1960 (Matt 26:36-27:60) sat in quad6-0r,
# behind the Munda cor, and the pre-1955 one (Matt 26:1-27:66) in quad6-0,
# so each rite read the other's. Swap them, without the Munda cor.
def passion_only(text):
    lines = text.split("\n")
    i = next((n for n, x in enumerate(lines) if re.match(r"^(Pássio|Passio|The Passion|Pasión|La Pasión|Passion)", x)), 0)
    return "\n".join(lines[i:])


if T["quad6-0r"]["evangelium"]["lat"].startswith("Munda cor"):
    a, b = T["quad6-0"]["evangelium"], T["quad6-0r"]["evangelium"]
    b = OrderedDict((k, passion_only(v) if k in ("lat", "eng") else v) for k, v in b.items())
    b["ref"] = "Matt 26:36-75; 27:1-60"
    a = OrderedDict(a)
    a["ref"] = "Matt 26:1-75; 27:1-66"
    T["quad6-0"]["evangelium"], T["quad6-0r"]["evangelium"] = b, a
    for rov in (RES, RFR):
        x, y = rov.get("quad6-0", {}).get("evangelium"), rov.get("quad6-0r", {}).get("evangelium")
        if x and y:
            rov["quad6-0"]["evangelium"], rov["quad6-0r"]["evangelium"] = passion_only(y), x
    # The French texts: the long Passion carried a Latin copy of the short
    # one at its end, and the short one was Latin only. Rebuild both from
    # the French long Passion (Matt 26:1-27:60).
    fr_long = RFR["quad6-0r"]["evangelium"]
    cut = fr_long.find("\nTunc venit Jesus")
    if cut > 0:
        fr_long = fr_long[:cut]
    start = fr_long.index("Alors Jésus arriva avec eux dans une propriété appelée Gethsémani")
    title = "La Passion de notre Seigneur Jésus-Christ selon saint Matthieu."
    if fr_long.startswith("Pássio"):
        fr_long = title + "\n" + fr_long.split("\n", 1)[1]
    RFR["quad6-0r"]["evangelium"] = fr_long
    RFR["quad6-0"]["evangelium"] = title + "\n" + fr_long[start:]
    log.append("quad6-0 / quad6-0r: Passions swapped")

# The Easter Vigil: its Epistle (Col 3:1-4). The slot held only the Exsultet
# and the prophecies; the Epistle follows them, after a "¶" of its own.
COL3 = OrderedDict([
    ("lat", "Léctio Epístolæ beáti Pauli Apóstoli ad Colossénses\nFratres: Si consurrexístis cum Christo, quæ sursum sunt quǽrite, ubi Christus est in déxtera Dei sedens: quæ sursum sunt sápite, non quæ super terram. Mórtui enim estis, et vita vestra est abscóndita cum Christo in Deo. Cum Christus apparúerit, vita vestra: tunc et vos apparébitis cum ipso in glória."),
    ("eng", "Lesson from the Epistle of Blessed Paul the Apostle to the Colossians\nBrethren, if you be risen with Christ, seek the things that are above, where Christ is sitting at the right hand of God: mind the things that are above, not the things that are upon the earth. For you are dead, and your life is hid with Christ in God. When Christ shall appear, who is your life, then you also shall appear with Him in glory."),
    ("ref", "Col 3:1-4"),
])
COL3_ES = "Lección de la Epístola del Apóstol San Pablo a los Colosenses\nHermanos: Si habéis resucitado con Cristo, buscad las cosas de arriba, donde está Cristo sentado a la diestra de Dios; saboread las cosas de arriba, no las de la tierra. Porque muertos estáis, y vuestra vida está escondida con Cristo en Dios. Cuando aparezca Cristo, vuestra vida, entonces también vosotros apareceréis con él en la gloria."
COL3_FR = "Épître de saint Paul aux Colossiens.\nMes frères, si vous êtes ressuscités avec le Christ, recherchez les choses d’en haut, où le Christ est assis à la droite de Dieu ; ayez du goût pour les choses d’en haut, non pour celles de la terre. Car vous êtes morts, et votre vie est cachée avec le Christ en Dieu. Lorsque le Christ, votre vie, apparaîtra, alors vous aussi vous apparaîtrez avec lui dans la gloire."
SEP = "\n\n¶\n\n"
for k in ("quad6-6", "quad6-6r"):
    if k in T and "Col 3:1-4" not in T[k]["lectio"].get("ref", ""):
        le = T[k]["lectio"]
        le["lat"] += SEP + COL3["lat"]
        le["eng"] += SEP + COL3["eng"]
        le["ref"] = (le.get("ref", "") + "; " if le.get("ref") else "") + "Col 3:1-4"
        for rov, txt in ((RES, COL3_ES), (RFR, COL3_FR)):
            cur = rov.setdefault(k, OrderedDict()).get("lectio")
            rov[k]["lectio"] = (cur + SEP if cur else "") + txt
log.append("quad6-6: the Vigil Epistle (Col 3:1-4)")

# ---- #1 Holy Thursday: Communicántes, Hanc ígitur, Qui prídie ------------
CV, CVES, CVFR = D["canon_variants.json"], D["canon_variants_es.json"], D["canon_variants_fr.json"]
M = {s_["slug"]: s_ for s_ in D["missal.json"]}
MES, MFR = D["missal_es.json"], D["missal_fr.json"]


def swap_prefix(text, anchor, new_head):
    i = text.index(anchor)
    return new_head + text[i:]


xmas = CV["communicantes"]["christmas"]
CV["communicantes"]["holy_thursday"] = OrderedDict([
    ("lat", swap_prefix(xmas["lat"], " sed et beatórum Apostolórum",
                        "Communicántes, et diem sacratíssimum celebrántes, quo Dóminus noster Jesus Christus pro nobis est tráditus: sed et memóriam venerántes, in primis gloriósæ semper Vírginis Maríæ, Genetrícis ejúsdem Dei et Dómini nostri Jesu Christi:")),
    ("eng", swap_prefix(xmas["eng"], ": and also of the blessed Apostles",
                        "Communicating, and celebrating the most sacred day on which our Lord Jesus Christ was betrayed for us: and also reverencing the memory, first of the glorious ever-Virgin Mary, Mother of the same God and our Lord Jesus Christ")),
])
CVES["communicantes"]["holy_thursday"] = OrderedDict([("eng_es", swap_prefix(
    CVES["communicantes"]["christmas"]["eng_es"], ": y también de tus bienaventurados Apóstoles",
    "Unidos en una misma comunión, y celebrando el día sacratísimo en que nuestro Señor Jesucristo fue entregado por nosotros: y venerando la memoria, en primer lugar, de la gloriosa siempre Virgen María, Madre del mismo Jesucristo, nuestro Dios y Señor"))])
CVFR["communicantes"]["holy_thursday"] = OrderedDict([("eng_fr", swap_prefix(
    CVFR["communicantes"]["christmas"]["eng_fr"], ", puis de vos bienheureux apôtres",
    "Unis dans une même communion et célébrant le jour très saint où notre Seigneur Jésus-Christ a été livré pour nous, nous vénérons d’abord la mémoire de la glorieuse Marie toujours vierge, mère de notre même Dieu et Seigneur Jésus-Christ"))])

canon = M["canon"]["body"]
hanc = next(l for l in canon if l["lat"].startswith("Hanc ígitur"))
qui = next(l for l in canon if l["lat"].startswith("Qui prídie"))
hi, qi = canon.index(hanc), canon.index(qui)
CV["hanc_igitur"]["holy_thursday"] = OrderedDict([
    ("lat", hanc["lat"].replace("cunctæ famíliæ tuæ, quǽsumus,",
                                "cunctæ famíliæ tuæ, quam tibi offérimus ob diem, in qua Dóminus noster Jesus Christus trádidit discípulis suis Córporis et Sánguinis sui mystéria celebránda: quǽsumus,")),
    ("eng", hanc["eng"].replace("as also of Thy whole family;",
                                "as also of Thy whole family, which we make unto Thee in memory of the day on which our Lord Jesus Christ gave to His disciples the mysteries of His Body and Blood to be celebrated;")),
])
CVES["hanc_igitur"]["holy_thursday"] = OrderedDict([("eng_es", MES["canon"]["body_es"][hi]["eng_es"].replace(
    "y de toda tu familia;",
    "y de toda tu familia, que te ofrecemos en memoria del día en que nuestro Señor Jesucristo confió a sus discípulos la celebración de los misterios de su Cuerpo y de su Sangre;"))])
CVFR["hanc_igitur"]["holy_thursday"] = OrderedDict([("eng_fr", MFR["canon"]["body_fr"][hi]["eng_fr"].replace(
    "mais aussi de votre famille entière,",
    "mais aussi de votre famille entière, que nous vous offrons en mémoire du jour où notre Seigneur Jésus-Christ a confié à ses disciples la célébration des mystères de son Corps et de son Sang,"))])
CV.setdefault("qui_pridie", OrderedDict())["holy_thursday"] = OrderedDict([
    ("lat", qui["lat"].replace("Qui prídie quam paterétur,", "Qui prídie, quam pro nostra omniúmque salúte paterétur, hoc est hódie,")),
    ("eng", qui["eng"].replace("Who the day before He suffered,", "Who the day before He suffered for our salvation and that of all men, that is, on this day,")),
])
CVES.setdefault("qui_pridie", OrderedDict())["holy_thursday"] = OrderedDict([("eng_es", MES["canon"]["body_es"][qi]["eng_es"].replace(
    "El cual, la víspera de su Pasión,", "El cual, la víspera de padecer por nuestra salvación y la de todos, es decir, hoy,"))])
CVFR.setdefault("qui_pridie", OrderedDict())["holy_thursday"] = OrderedDict([("eng_fr", MFR["canon"]["body_fr"][qi]["eng_fr"].replace(
    "La veille du jour où il a souffert,", "La veille du jour où il a souffert pour notre salut et celui de tous, c’est-à-dire aujourd’hui,"))])
for g in ("communicantes", "hanc_igitur", "qui_pridie"):
    v = CV[g]["holy_thursday"]
    assert v["lat"] != (hanc["lat"] if g == "hanc_igitur" else qui["lat"]), g
    for book, key in ((CVES, "eng_es"), (CVFR, "eng_fr")):
        assert book[g]["holy_thursday"][key], g
log.append("canon_variants: holy_thursday (Communicántes, Hanc ígitur, Qui prídie)")

# ---- #9 The Last Gospel of the third Mass of Christmas before 1960: the
# Gospel of the Epiphany (Matt 2:1-12); the Gospel of the Mass is the Prologue.
epi = S["01-06"]["evangelium"]
palm = M["ultimum-palm-sunday"]
if "ultimum-epiphany" not in M:
    body = [OrderedDict([("rubric", "In the third Mass of Christmas (before 1960), whose Gospel is the Prologue of St. John, the Last Gospel is that of the Epiphany (Matt 2:1-12)."),
                         ("lat", palm["body"][0]["lat"]), ("eng", palm["body"][0]["eng"])])]
    lat_lines, eng_lines = epi["lat"].split("\n")[1:], epi["eng"].split("\n")[1:]
    body.append(OrderedDict([("lat", "\n".join(lat_lines)), ("eng", "\n".join(eng_lines))]))
    body.append(OrderedDict([("lat", palm["body"][-1]["lat"]), ("eng", palm["body"][-1]["eng"])]))
    sec = OrderedDict([("slug", "ultimum-epiphany"), ("label", palm.get("label")), ("title", "Últimum Evangélium · In Nativitate Domini"),
                       ("english", "The Last Gospel · Christmas Day (before 1960)"), ("body", body)])
    lst = D["missal.json"]
    lst.insert(lst.index(palm) + 1, sec)
    for book, lang, title, rubric in (
            (MES, "es", "El Último Evangelio · Natividad del Señor (antes de 1960)",
             "En la tercera Misa de Navidad (antes de 1960), cuyo Evangelio es el Prólogo de San Juan, el Último Evangelio es el de la Epifanía (Mt 2, 1-12)."),
            (MFR, "fr", "Le dernier Évangile · Nativité du Seigneur (avant 1960)",
             "À la troisième messe de Noël (avant 1960), dont l’Évangile est le Prologue de saint Jean, le dernier Évangile est celui de l’Épiphanie (Mt 2, 1-12).")):
        pb = book["ultimum-palm-sunday"][f"body_{lang}"]
        ev = (RES if lang == "es" else RFR)["01-06"]["evangelium"].split("\n")[1:]
        book["ultimum-epiphany"] = OrderedDict([(f"english_{lang}", title), (f"body_{lang}", [
            OrderedDict([(f"rubric_{lang}", rubric), (f"eng_{lang}", pb[0][f"eng_{lang}"])]),
            OrderedDict([(f"eng_{lang}", "\n".join(ev))]),
            OrderedDict([(f"eng_{lang}", pb[-1][f"eng_{lang}"])]),
        ])])
    log.append("missal: ultimum-epiphany")

# Palm Sunday's Last Gospel is said in every rite when no blessing of palms
# precedes the Mass (1960 and 1955 as before) — no longer "pre-1955" only.
palm["english"] = "The Last Gospel · Palm Sunday"
palm["body"][0]["rubric"] = "On Palm Sunday, when the blessing of palms has not preceded the Mass, the Last Gospel is the Gospel of the blessing (Matt 21:1-9), in place of the Prologue of St. John."
MES["ultimum-palm-sunday"]["english_es"] = "El Último Evangelio · Domingo de Ramos"
MES["ultimum-palm-sunday"]["body_es"][0]["rubric_es"] = "El Domingo de Ramos, cuando la bendición de los ramos no ha precedido a la Misa, el Último Evangelio es el de la bendición (Mt 21, 1-9), en lugar del Prólogo de San Juan."
MFR["ultimum-palm-sunday"]["english_fr"] = "Le dernier Évangile · Dimanche des Rameaux"
MFR["ultimum-palm-sunday"]["body_fr"][0]["rubric_fr"] = "Le dimanche des Rameaux, quand la bénédiction des rameaux n’a pas précédé la messe, le dernier Évangile est celui de la bénédiction (Mt 21, 1-9), au lieu du Prologue de saint Jean."

# ---- #4 The sequence Veni, Sancte Spíritus through the octave of Pentecost --
for k, d in (("pasc7-1", "2027-05-17"), ("pasc7-2", "2027-05-18"), ("pasc7-3", "2027-05-19"),
             ("pasc7-4", "2027-05-20"), ("pasc7-5", "2027-05-21"), ("pasc7-6", "2027-05-22")):
    f = do_formulary(d)
    if "sequentia" in f and k in T:
        put(k, "sequentia", f["sequentia"])
        log.append(f"{k}: sequentia from DO {d}")

# ---- #12 The "_" stanza markers of the sequences --------------------------------
def unmark(t):
    return re.sub(r"(?m)^_$", "", t)


for book in (T, S):
    for k, e in book.items():
        for fld, v in e.items():
            if isinstance(v, dict):
                for side in ("lat", "eng"):
                    if isinstance(v.get(side), str) and re.search(r"(?m)^_$", v[side]):
                        v[side] = unmark(v[side])
for book in (ES, FR):
    for k, e in book.items():
        for fld, v in list(e.items()):
            if isinstance(v, str) and re.search(r"(?m)^_$", v):
                e[fld] = unmark(v)

# ---- #12 Orations without their conclusion: DO's, where a day of the
# rendered year shows that formulary (APP_DIR: a MassAuditDump of the year).
CONCL = re.compile(r"^(Per |Qui |Through |Who |Por |Que |Tú que |Par |Vous qui |El cual |Lui qui |Él, que )")
APP_DIR = sys.argv[2] if len(sys.argv) > 2 else None
FIELD_DO = {"oratio": "oratio", "secreta": "secreta", "postcommunio": "postcommunio"}
if APP_DIR and os.path.isdir(APP_DIR):
    import glob
    days = {}
    for fn in sorted(glob.glob(os.path.join(APP_DIR, "*.json"))):
        a = json.load(open(fn, encoding="utf-8"))
        slug = (a.get("proper") or {}).get("slug")
        if slug:
            days.setdefault(slug, []).append(a["date"])
    fixed = 0
    for book in (T, S):
        for k, e in book.items():
            for fld in FIELD_DO:
                v = e.get(fld)
                if not v or re.search(r"(?m)^(Per |Qui )", v["lat"]) or k not in days:
                    continue
                for d in days[k]:
                    try:
                        f = do_formulary(d)
                    except FileNotFoundError:
                        continue
                    dv = f.get(fld)
                    if not dv:
                        continue
                    lines = dv["lat"].split("\n")
                    if len(lines) < 2 or not CONCL.match(lines[-1]) or sim(" ".join(lines[:-1]), v["lat"]) < 0.85:
                        continue
                    def last(t):
                        ls = [x for x in t.split("\n") if x.strip()]
                        return ls[-1] if len(ls) >= 2 and CONCL.match(ls[-1]) else None
                    lat_c, eng_c = lines[-1], last(dv["eng"])
                    if not eng_c:
                        continue
                    v["lat"] = v["lat"].rstrip() + "\n" + lat_c
                    if not CONCL.match(v["eng"].split("\n")[-1]):
                        v["eng"] = v["eng"].rstrip() + "\n" + eng_c
                    for lang, ov in (("es", ES), ("fr", FR)):
                        cur = (ov.get(k) or {}).get(fld)
                        c = last(dv.get(lang) or "")
                        if cur and c and not CONCL.match(cur.split("\n")[-1]):
                            ov[k][fld] = cur.rstrip() + "\n" + c
                    fixed += 1
                    break
    log.append(f"conclusions added from DO: {fixed}")

# ---- #4 The lessons before the Epistle (Ember days, Wednesdays of Lent IV
# and Holy Week) and the Oratio super populum of the Lenten ferias -----------
EMBER = {"adv3-3": "2026-12-16", "adv3-6": "2026-12-19", "quad1-3": "2027-02-17", "quad1-6": "2027-02-20",
         "quad4-3": "2027-03-10", "quad6-3": "2027-03-24", "pasc7-3": "2027-05-19", "pasc7-6": "2027-05-22",
         "093-3": "2027-09-22", "093-6": "2027-09-25"}


def lessons_from_do(date):
    en = ember_lessons(do_day(date))
    es = ember_lessons(do_day(date, "Espanol"))
    fr = ember_lessons(do_day(date, "Francais"))
    try:
        j = ember_lessons(do_day(date, "English", "1955"))
    except FileNotFoundError:
        j = []
    if len(j) != len(en) or any(sim(a["lectio"]["lat"], b["lectio"]["lat"]) < 0.9 for a, b in zip(j, en)):
        j = []
    out = []
    for i, l in enumerate(en):
        e = OrderedDict()
        for fld in ("lectio", "graduale", "oratio"):
            if fld not in l:
                continue
            lat = j[i][fld]["lat"] if j and fld in j[i] else j_spelling(l[fld]["lat"])
            v = OrderedDict([("lat", lat), ("eng", l[fld]["eng"])])
            if l[fld].get("ref"):
                v["ref"] = l[fld]["ref"]
            e[fld] = v
        if l.get("hymn"):
            e["hymn"] = True
        vern = {}
        for lang, src in (("es", es), ("fr", fr)):
            if i >= len(src):
                continue
            later = [x.get("oratio", {}).get("eng") for k2, x in enumerate(src) if k2 > i]
            for fld in ("lectio", "graduale", "oratio"):
                t = src[i].get(fld, {}).get("eng", "")
                if not t:
                    continue
                # DO's Spanish repeats a later collect after the first lesson
                # of September's Ember Saturday: leave such a slip to English.
                if fld == "oratio" and t in later:
                    continue
                if lang == "fr" and fld == "lectio" and t.startswith("Léctio"):
                    t = t.split("\n", 1)[1] if "\n" in t else t
                vern.setdefault(lang, {})[fld] = vernacular_amen(t, lang) if fld == "oratio" else t
        out.append((e, vern))
    return out


for k, d in EMBER.items():
    if k not in T:
        continue
    got = lessons_from_do(d)
    if not got:
        continue
    for key in ([k, k + "r"] if (k + "r") in T else [k]):
        T[key]["lessons"] = [e for e, _ in got]
        for i, (_, vern) in enumerate(got, start=1):
            for lang, ov, rov in (("es", ES, RES), ("fr", FR, RFR)):
                for fld, t in vern.get(lang, {}).items():
                    book = rov if fld == "lectio" else ov
                    book.setdefault(key, OrderedDict())[f"lesson{i}_{fld}"] = t
    log.append(f"{k}: {len(got)} lesson(s) before the Epistle from DO {d}")

if APP_DIR and os.path.isdir(APP_DIR):
    sp = 0
    for k, dates in days.items():
        if k not in T or not re.match(r"^quad", k):
            continue
        for d in dates:
            f = do_formulary(d)
            if "superpopulum" in f and sim(f.get("postcommunio", {}).get("lat", ""), T[k]["postcommunio"]["lat"]) > 0.6:
                put(k, "superpopulum", f["superpopulum"])
                sp += 1
                break
    log.append(f"super populum from DO: {sp}")

for n, data in D.items():
    save(n, data)
print("\n".join(log))
