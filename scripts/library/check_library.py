#!/usr/bin/env python3
"""Check the library's texts: both apps hold the same files, and every book, chapter,
verse and paragraph is there in every language. Exit status 1 on any fault.

Run: python3 scripts/library/check_library.py
"""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
IOS, ANDROID = ROOT / "Introibo/Resources", ROOT / "android/app/src/main/assets"
faults = []


def load(name):
    raw = [(d / name).read_bytes() if (d / name).exists() else None for d in (IOS, ANDROID)]
    if raw[0] is None or raw[0] != raw[1]:
        faults.append(f"{name}: missing, or not the same in both apps")
    return json.loads(raw[0] or raw[1] or b"null")


def same(what, a, b):
    if a != b:
        faults.append(what)


verses = 0
for book in load("bible_index.json"):
    name = f"bible_{book['id'].lower()}"
    text = load(name + ".json")
    text |= {l: load(f"{name}_{l}.json") for l in ("es", "fr")}
    for l, t in text.items():
        same(f"{name} {l}: chapters or verses missing", [len(c) for c in t], [len(c) for c in text["lat"]])
        same(f"{name} {l}: empty verses", [v for c in t for v in c if not v.strip()], [])
    same(f"{name}: number of chapters", len(text["lat"]), book["chapters"])
    verses += sum(map(len, text["lat"]))

books = [[(c["lat"], c["l"], c["eng"], c["e"]) for c in b["chapters"]] for b in load("imitation.json")["books"]]
same("imitation: chapters", [len(b) for b in books], [25, 12, 59, 18])
same("imitation: empty", [c for b in books for c in b if not all(c)], [])
for l in ("es", "fr"):
    t = load(f"imitation_{l}.json")
    same(f"imitation {l}: chapters", [len(b["chapters"]) for b in t], [len(b) for b in books])
    same(f"imitation {l}: empty", [c for b in t for c in b["chapters"] if not (c["title"] and c["text"] and all(c["text"]))], [])

index = load("gueranger_index.json")
same("gueranger: a title is missing", [c for c in index if not all(c[k] for k in ("title", "es", "fr", "volTitle", "volEs", "volFr"))], [])
paragraphs = 0
for vol in sorted({c["vol"] for c in index}):
    name = f"gueranger_{vol:02d}"
    en = load(name + ".json")
    same(f"{name}: chapters", sorted(en), sorted(str(c["id"]) for c in index if c["vol"] == vol))
    for l in ("es", "fr"):
        t = load(f"{name}_{l}.json")
        # an empty paragraph marks a passage left out: the same ones in every language
        for k in sorted(en):
            same(f"{name} {l}: chapter {k} has other paragraphs", [not p for p in t.get(k, [])], [not p for p in en[k]])
    paragraphs += sum(map(len, en.values()))

print(f"Bible {verses} verses, Imitation {sum(map(len, books))} chapters, Liturgical Year {len(index)} chapters, {paragraphs} paragraphs, each in every language")
print("\n".join(faults) if faults else "no faults")
sys.exit(1 if faults else 0)
