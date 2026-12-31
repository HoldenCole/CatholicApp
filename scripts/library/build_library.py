#!/usr/bin/env python3
"""Build the reading library of the Cella tab from the Glossa site's data
(github.com/HoldenCole/CatholicCommentarySite, public domain texts):

  bible_<id>.json     one book: {"lat": [[verse…]…], "eng": [[verse…]…]}, the
                      Clementine Vulgate beside the Douay-Rheims (Challoner),
                      the same chapters and verses in both
  bible_index.json    the 73 books: id, testament, chapters, name in each language
  imitation.json      The Imitation of Christ, Latin and English, by book and
                      chapter
  gueranger_index.json / gueranger_<volume>.json
                      Dom Guéranger's own prose from The Liturgical Year,
                      cleaned by clean_gueranger.py

Run: python3 scripts/library/build_library.py <glossa checkout> <glossa gueranger dir>
     (the second holds data/gueranger as the site serves it)
"""
import json, re, sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import clean_gueranger as cg

ROOT = Path(__file__).resolve().parents[2]
OUT = [ROOT / "Introibo/Resources", ROOT / "android/app/src/main/assets"]

# id | testament | Latin | English (Douay) | Spanish | French
BOOKS = """
GEN|OT|Génesis|Genesis|Génesis|Genèse
EXO|OT|Éxodus|Exodus|Éxodo|Exode
LEV|OT|Levíticus|Leviticus|Levítico|Lévitique
NUM|OT|Númeri|Numbers|Números|Nombres
DEU|OT|Deuteronómium|Deuteronomy|Deuteronomio|Deutéronome
JOS|OT|Jósue|Josue|Josué|Josué
JDG|OT|Júdicum|Judges|Jueces|Juges
RUT|OT|Ruth|Ruth|Rut|Ruth
1SA|OT|I Regum|1 Kings|1 Reyes|1 Rois
2SA|OT|II Regum|2 Kings|2 Reyes|2 Rois
1KI|OT|III Regum|3 Kings|3 Reyes|3 Rois
2KI|OT|IV Regum|4 Kings|4 Reyes|4 Rois
1CH|OT|I Paralipómenon|1 Paralipomenon|1 Paralipómenos|1 Paralipomènes
2CH|OT|II Paralipómenon|2 Paralipomenon|2 Paralipómenos|2 Paralipomènes
EZR|OT|I Esdræ|1 Esdras|1 Esdras|1 Esdras
NEH|OT|II Esdræ|2 Esdras|2 Esdras|2 Esdras
TOB|OT|Tobías|Tobias|Tobías|Tobie
JDT|OT|Judith|Judith|Judit|Judith
EST|OT|Esther|Esther|Ester|Esther
JOB|OT|Job|Job|Job|Job
PSA|OT|Psalmi|Psalms|Salmos|Psaumes
PRO|OT|Provérbia|Proverbs|Proverbios|Proverbes
ECC|OT|Ecclesiástes|Ecclesiastes|Eclesiastés|Ecclésiaste
SNG|OT|Cánticum Canticórum|Canticle of Canticles|Cantar de los Cantares|Cantique des Cantiques
WIS|OT|Sapiéntia|Wisdom|Sabiduría|Sagesse
SIR|OT|Ecclesiásticus|Ecclesiasticus|Eclesiástico|Ecclésiastique
ISA|OT|Isaías|Isaias|Isaías|Isaïe
JER|OT|Jeremías|Jeremias|Jeremías|Jérémie
LAM|OT|Thréni|Lamentations|Lamentaciones|Lamentations
BAR|OT|Baruch|Baruch|Baruc|Baruch
EZK|OT|Ezéchiel|Ezechiel|Ezequiel|Ézéchiel
DAN|OT|Dániel|Daniel|Daniel|Daniel
HOS|OT|Osée|Osee|Oseas|Osée
JOL|OT|Joël|Joel|Joel|Joël
AMO|OT|Amos|Amos|Amós|Amos
OBA|OT|Abdías|Abdias|Abdías|Abdias
JON|OT|Jonas|Jonas|Jonás|Jonas
MIC|OT|Michǽas|Micheas|Miqueas|Michée
NAM|OT|Nahum|Nahum|Nahúm|Nahum
HAB|OT|Hábacuc|Habacuc|Habacuc|Habacuc
ZEP|OT|Sophonías|Sophonias|Sofonías|Sophonie
HAG|OT|Aggǽus|Aggeus|Ageo|Aggée
ZEC|OT|Zacharías|Zacharias|Zacarías|Zacharie
MAL|OT|Malachías|Malachias|Malaquías|Malachie
1MA|OT|I Machabæórum|1 Machabees|1 Macabeos|1 Machabées
2MA|OT|II Machabæórum|2 Machabees|2 Macabeos|2 Machabées
MAT|NT|Matthǽus|St. Matthew|San Mateo|Saint Matthieu
MRK|NT|Marcus|St. Mark|San Marcos|Saint Marc
LUK|NT|Lucas|St. Luke|San Lucas|Saint Luc
JHN|NT|Joánnes|St. John|San Juan|Saint Jean
ACT|NT|Actus Apostolórum|Acts of the Apostles|Hechos de los Apóstoles|Actes des Apôtres
ROM|NT|Ad Romános|Romans|Romanos|Romains
1CO|NT|I ad Corínthios|1 Corinthians|1 Corintios|1 Corinthiens
2CO|NT|II ad Corínthios|2 Corinthians|2 Corintios|2 Corinthiens
GAL|NT|Ad Gálatas|Galatians|Gálatas|Galates
EPH|NT|Ad Ephésios|Ephesians|Efesios|Éphésiens
PHP|NT|Ad Philippénses|Philippians|Filipenses|Philippiens
COL|NT|Ad Colossénses|Colossians|Colosenses|Colossiens
1TH|NT|I ad Thessalonicénses|1 Thessalonians|1 Tesalonicenses|1 Thessaloniciens
2TH|NT|II ad Thessalonicénses|2 Thessalonians|2 Tesalonicenses|2 Thessaloniciens
1TI|NT|I ad Timótheum|1 Timothy|1 Timoteo|1 Timothée
2TI|NT|II ad Timótheum|2 Timothy|2 Timoteo|2 Timothée
TIT|NT|Ad Titum|Titus|Tito|Tite
PHM|NT|Ad Philémonem|Philemon|Filemón|Philémon
HEB|NT|Ad Hebrǽos|Hebrews|Hebreos|Hébreux
JAS|NT|Jacóbi|St. James|Santiago|Saint Jacques
1PE|NT|I Petri|1 St. Peter|1 San Pedro|1 Saint Pierre
2PE|NT|II Petri|2 St. Peter|2 San Pedro|2 Saint Pierre
1JN|NT|I Joánnis|1 St. John|1 San Juan|1 Saint Jean
2JN|NT|II Joánnis|2 St. John|2 San Juan|2 Saint Jean
3JN|NT|III Joánnis|3 St. John|3 San Juan|3 Saint Jean
JUD|NT|Judæ|St. Jude|San Judas|Saint Jude
REV|NT|Apocalýpsis|Apocalypse|Apocalipsis|Apocalypse
"""

IMITATION_BOOKS = [
    ("Admonitiónes ad spirituálem vitam útiles", "Thoughts Helpful in the Life of the Soul"),
    ("Admonitiónes ad intérna trahéntes", "The Interior Life"),
    ("De intérna consolatióne", "Internal Consolation"),
    ("De Sacraménto Altáris", "An Invitation to Holy Communion"),
]


def write(name, obj):
    s = json.dumps(obj, ensure_ascii=False, separators=(",", ":"))
    for d in OUT: (d / name).write_text(s, encoding="utf-8")
    return len(s.encode())


def bible(src):
    rows = [l.split("|") for l in BOOKS.strip().splitlines()]
    assert len(rows) == 73
    index, size = [], 0
    for id_, t, la, en, es, fr in rows:
        E, L = (json.load(open(src / v / f"{id_}.json"))["chapters"] for v in ("dra", "vul"))
        eng, lat = [], []
        for c in range(1, len(E) + 1):
            e, l = E[str(c)], L[str(c)]
            assert list(map(int, e)) == list(range(1, len(e) + 1)) and list(e) == list(l), (id_, c)
            eng.append([re.sub(r"\s+", " ", e[k]).strip() for k in e]); lat.append([re.sub(r"\s+", " ", l[k]).strip() for k in l])
        size += write(f"bible_{id_.lower()}.json", {"lat": lat, "eng": eng})
        index.append({"id": id_, "nt": t == "NT", "chapters": len(eng), "lat": la, "eng": en, "es": es, "fr": fr})
    write("bible_index.json", index)
    print("bible", len(index), "books", size // 1000, "kB")


def opening(p):
    """The printed initial left the first words in capitals ("SEEK a suitable time",
    "My CHILD, hear", "He WHO follows") and swallowed an opening quotation mark."""
    keep = {"I": "I", "O": "O", "LORD": "Lord"}
    w = p.split(" ")
    for i, x in enumerate(w[:3]):
        core = re.sub(r"[^A-Z]", "", x)
        if x.rstrip(",.:;") == core and core and (len(core) > 1 or i):
            low = keep.get(core, core.lower())
            w[i] = x.replace(core, low[0].upper() + low[1:] if i == 0 else low)
    p = " ".join(w)
    a, b = p.find("“"), p.find("”")
    return "“" + p if b >= 0 and (a < 0 or a > b) else p


def imitation(src):
    d, out = json.load(open(src)), []
    for b, (la, en) in zip(d["books"], IMITATION_BOOKS):
        chs = []
        for i, c in enumerate(b["chapters"], 1):
            assert c["n"] == i and c["latin"] and c["paras"]
            first = opening(c["paras"][0])
            chs.append({"eng": c["title"], "lat": c["latinTitle"].rstrip("."), "e": [first] + c["paras"][1:],
                        "l": [re.sub(r"^\d+\.\s*", "", p) for p in c["latin"]]})
        out.append({"lat": la, "eng": en, "chapters": chs})
    print("imitation", write("imitation.json", {"books": out}) // 1000, "kB")


# What the cleaning cannot see: chapters that open on a broken line, and words cut
# in two. Every repair is read off the scan itself (a stray word of the Latin
# column, a line printed out of its place); where the opening is lost, "[…]" says so.
# They are made after the general slips below.
REPAIRS = {
    11: [("Send forth to us, O i Lamb, says Peter of Come,", "Come,")],
    23: [("(Composed by St. Ambrose. It is in the Ambrosian Breviary, for the Sixth Sunday of It is", "It is"), ("the Word Quern of", "the Word of")],
    26: [("; member thy Saints", "; remember thy Saints"), ("; member thy Spouse", "; remember thy Spouse")],
    34: [("(Composed by St. Ambrose. It is in the Ambrosian Breviary, for the Sixth Sunday of It is", "It is"), ("the Word Quern of", "the Word of")],
    47: [("of us whom lie redeemed", "of us whom he redeemed"), ("(Taken from the ancient Roman-French Missals,) ", "")],
    50: [("proceedest O from", "proceedest from"), ("from end to a fine end", "from end to end"), ("strength and sweetness come", "strength and sweetness! come")],
    8: [("con fact with", "contact with")],
    28: [("con isolation", "consolation")],
    40: [("lie must have", "he must have")],
    42: [("tho praise", "the praise")],
    58: [("them; lite their", "them; like their")],
    62: [("that Mary save our", "that Mary gave our"), ("had as er Child", "had as her Child"), ("a more creature", "a mere creature"), ("her oves first", "her eyes first"), ("Emmanuel She", "Emmanuel. She")],
    73: [("lie deemer", "Redeemer")],
    76: [("prays theo her", "prays that her")],
    82: [("again: 2 have", "again: I have")],
    130: [("God Sa- our Saviour", "God our Saviour")],
    166: [("in the dry. Help", "in the dry? Help")],
    171: [("lie tells us", "He tells us")],
    240: [("which sire the prayers", "which are the prayers")],
    241: [("our layer to cleanse", "our laver to cleanse")],
    272: [("He haying land", "He having land")],
    289: [("Paul watt one", "Paul waft one")],
    327: [("heat bat dew", "heat but dew")],
    61: [("swathing-hands", "swathing-bands"), ("Church; a Pontiff", "[…] a Pontiff"), ("martyrdom, Under", "martyrdom, under")],
    67: [("O ur rival", "Our rival")],
    77: [("Spirit, to instruct us in the Mystery of the Baptism in the Jordan; but", "[…] but")],
    99: [("Then axe added", "Then are added")],
    103: [("That, guided", "[…] that, guided")],
    122: [("St. Mathias is kept on February 25 An", "St. Mathias is kept on February 25. An")],
    133: [("F. We sue", "We sue")],
    69: [("Lastly, this Feast", "[…] lastly, this Feast"), ("than en the other", "than on the other")],
    72: [("which we con memorate", "which we commemorate")],
    157: [("hope in fuse thee", "hope in thee")],
    163: [("candle stick", "candlestick")],
    186: [("let us be The Hebrew", "let us be glad and rejoice therein. The Hebrew")],
    214: [("Shep herd", "Shepherd")],
    217: [("To-DAY", "To-day")],
    239: [("Comb, O holy", "Come, O holy")],
    274: [("treasure I”", "treasure!”")],
    290: [("de bates", "debates")],
    291: [("24 th", "24th")],
    321: [("Patriarch: the first", "[…] the first")],
    323: [("the in comparable", "the incomparable")],
    342: [("Church during the reign", "Zephyrinus, a Roman by birth, was chosen to govern the Church during the reign")],
    343: [("over run", "overrun")],
    377: [("affected her to ’October and 8, 139 , such a degree", "affected her to such a degree")],
    407: [("bid! a loving fare well", "bid a loving farewell")],
    416: [("quali lies", "qualities")],
}


# Slips with only one possible reading, wherever they occur. Each was looked at in
# its sentence before it was put here.
JOINED = """back ward,be cause,be coming,before hand,de served,foot steps,for give us,Fore seeing,God head,Head long,here after,
Husband man,in credible,joy fully,joy fulness,Law giver,life time,over come,over flowing,power fully,sur passing,there fore,under standing,
under taken,what ever,where of,Where upon,Who ever,wonder fully,con gratulates,employ ments,allot ting,at tire,at tempts,where soever""".replace("\n", "")
SLIPS = [(rf"\b{w}\b", w.replace(" ", "", 1)) for w in JOINED.split(",")] + [
    (r"\bBorne\b", "Rome"), (r"\bKoman\b", "Roman"), (r"(?<!day )\b([Tt])o day\b", r"\1o-day"), (r" 01 ", " of "), (r"\bo[£?] ", "of "),
    (r"\bSt (?=[A-Z])", "St. "), (r"\b(?:inost)\b", "most"), (r"\bthai\b", "that"), (r"\boar\b", "our"), (r"\bHi§", "His"), (r"\bU8\b", "us"), (r"\bR7\.", "R."),
    # "!" read as I
    (r"(?<=[a-z]) I (?=(?:we|thou|how|who|what)\b)", "! "),
    # a note's number run into the stop before it
    (r"(?<=[a-z]) I1 (?=[A-Z])", "! "), (r"(?<=[a-z]) [VP]\d (?=[A-Z])", ". "),
    # a full stop lost at the end of a sentence
    (r"\b(?!(?:of|and|the|in|to|by|with|for|that|on|from|as|or|is|may|which|when|unto|soever|has)\b)([a-z]{3,}) (?=(?:The|They|There|This|If|We|How|Thus|Let|It (?:is|was|makes)|She (?:was|consecrates)) [a-z])", r"\1. "),
    (r"(?<=[a-z]),(?=[a-z])", ", "), (r";\.", ";"), (r" ?\*(?: \*)* ?", " "),
]


def repaired(i, paras):
    for rx, to in SLIPS:
        paras = [re.sub(rx, to, p) for p in paras]
    for seen, meant in REPAIRS.get(i, []):
        assert any(seen in p for p in paras), (i, seen)
        paras = [p.replace(seen, meant, 1) for p in paras]
    return paras


def gueranger(g, bible_dir, imit):
    ix = json.load(open(g / "index.json"))["chapters"]
    raw = [(c[0], json.load(open(g / f"{c[0]}.json"))["paras"]) for c in ix]
    lex, bib = cg.Lexicon(bible_dir, imit, raw), cg.scripture_index(bible_dir)
    vols, index, dropped = {}, [], []
    for (i, paras), (_, key, title, vol, vtitle) in zip(raw, ix):
        rows, _ = cg.clean(paras, lex, bib)
        out, gap = [], False
        for k, t in rows:
            if k != "p": gap = gap or bool(out) or (k == "x" and len(t) > 200); continue
            if gap: out.append(""); gap = False                          # something is left out here
            out.append(t.replace("'", "’"))
        out = repaired(i, out)
        if out[:1] == [""] and out[1].startswith("[…]"): out = out[1:]
        n = sum(map(len, out))
        title = re.sub(r"^[A-Z][a-z]+ \d{1,2}\s*[—–-]+\s*", "", title)
        title = re.sub(r"\s+", " ", title).replace(" Op ", " of ").replace("B. Virgin", "Blessed Virgin").replace("'", "’").strip()
        if n < 700: dropped.append((key, title, n)); continue
        vols.setdefault(vol, {})[str(i)] = out
        index.append({"id": i, "key": key, "title": title, "vol": vol, "volTitle": vtitle})
    size = sum(write(f"gueranger_{v:02d}.json", c) for v, c in vols.items())
    write("gueranger_index.json", index)
    print("gueranger", len(index), "chapters", size // 1000, "kB; left out", len(dropped), dropped)


if __name__ == "__main__":
    site, g = Path(sys.argv[1]), Path(sys.argv[2])
    what = sys.argv[3:] or ["bible", "imitation", "gueranger"]
    if "bible" in what: bible(site / "data/bibles")
    if "imitation" in what: imitation(site / "data/imitation/imitation.json")
    if "gueranger" in what: gueranger(g, site / "data/bibles/dra", site / "data/imitation/imitation.json")
