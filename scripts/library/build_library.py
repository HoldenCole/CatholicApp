#!/usr/bin/env python3
"""Build the Latin and English Bible of the Cella tab's library from the data of
the Glossa site (github.com/HoldenCole/CatholicCommentarySite, public domain):

  bible_<id>.json     one book: {"lat": [[verse…]…], "eng": [[verse…]…]}, the
                      Clementine Vulgate beside the Douay-Rheims (Challoner),
                      the same chapters and verses in both
  bible_index.json    the 73 books: id, testament, chapters, name in each language

Run: python3 scripts/library/build_library.py <glossa checkout>/data/bibles
then python3 scripts/library/check_library.py

Everything else in the library was corrected by hand against its sources, so the
JSON files themselves are the master copies: edit them (check_library.py keeps
both apps and all languages in step). Where each text comes from, all public domain:

  bible_<id>_fr.json   Louis-Claude Fillion, La Sainte Bible commentée (Paris,
                       1888-1904), after Glaire: from the vulgateglaire module
                       of davidhaslam; later variants in brackets left out
  bible_<id>_es.json   Félix Torres Amat (Barcelona, 1883-1884), in today's
                       spelling. The prologues of Ecclesiasticus and Lamentations
                       are not in that edition: translated for the app
  Both are divided into verses as the Vulgate is.
  imitation.json       Latin; English of Croft and Bolton (Milwaukee, 1940), CCEL
  imitation_fr.json    Lamennais (Paris, 1890)
  imitation_es.json    Juan Eusebio Nieremberg, in today's spelling
                       In all four a paragraph that opens with "_" names who speaks.
  gueranger_index.json, gueranger_<volume>.json
                       Dom Guéranger's own prose from The Liturgical Year (the
                       Shepherd / Stanbrook translation); an empty paragraph marks
                       a passage left out (the texts of the Mass and Office,
                       notes, and what the scan left unreadable; never for
                       what it says)
  gueranger_<volume>_fr.json
                       the French original, passage for passage; where it could not
                       be had, translated from the English for the app
  gueranger_<volume>_es.json
                       translated for the app from the French, or from the English
                       where the French could not be had
"""
import json, re, sys
from pathlib import Path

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

def write(name, obj):
    s = json.dumps(obj, ensure_ascii=False, separators=(",", ":"))
    for d in OUT: (d / name).write_text(s, encoding="utf-8")
    return len(s.encode())


# The Vulgate opens these books with a prologue, inside the first verse; the
# Douay-Rheims data had left it out.
PROLOGUES = {"SIR", "LAM"}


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
        if id_ in PROLOGUES:
            old = json.load(open(OUT[0] / f"bible_{id_.lower()}.json"))["eng"][0][0]
            assert old.startswith("Prologue. ") and old.endswith(eng[0][0]), id_
            eng[0][0] = old
        size += write(f"bible_{id_.lower()}.json", {"lat": lat, "eng": eng})
        index.append({"id": id_, "nt": t == "NT", "chapters": len(eng), "lat": la, "eng": en, "es": es, "fr": fr})
    write("bible_index.json", index)
    print("bible", len(index), "books", size // 1000, "kB")


if __name__ == "__main__":
    bible(Path(sys.argv[1]))
