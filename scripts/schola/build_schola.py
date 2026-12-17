#!/usr/bin/env python3
"""Validate the Schola lesson files and copy them into both asset folders.

  build_schola.py            validate, then copy schola/*.json to the assets
  build_schola.py --check    validate only

Format: docs/schola-format.md. schola/schola.json is the English source;
schola/schola_es.json and schola/schola_fr.json, where present, must have
the same structure, ids, Latin and answers, with the vernacular translated.
"""
import json, os, re, shutil, sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
SRC = os.path.join(ROOT, "schola")
ASSETS = [os.path.join(ROOT, "android/app/src/main/assets"), os.path.join(ROOT, "Introibo/Resources")]
PAGE_TYPES = {"teach", "reading", "exercise"}
KINDS = {"choose", "match", "build", "fill"}
MD_BAD = re.compile(r"(^|\n)\s*(#|[-*] |\d+\. )|\[[^\]]+\]\(|<[a-z/]")


class Problems(list):
    def add(self, where, msg):
        self.append(f"{where}: {msg}")


def md_ok(p, where, text):
    if not isinstance(text, str) or not text.strip():
        p.add(where, "empty text")
    elif MD_BAD.search(text):
        p.add(where, "markdown beyond **bold**, *italic* and paragraphs")
    elif text.count("**") % 2:
        p.add(where, "unbalanced **")


def check_exercise(p, where, e):
    k = e.get("kind")
    if k not in KINDS:
        p.add(where, f"unknown kind {k!r}"); return
    if k != "fill" or "prompt" in e:
        md_ok(p, where + ".prompt", e.get("prompt"))
    if "explain" in e:
        md_ok(p, where + ".explain", e["explain"])
    if k == "choose":
        opts = e.get("options") or []
        if not 3 <= len(opts) <= 4: p.add(where, "choose needs 3-4 options")
        if len(set(opts)) != len(opts): p.add(where, "duplicate options")
        if not isinstance(e.get("answer"), int) or not 0 <= e["answer"] < len(opts): p.add(where, "bad answer index")
    elif k == "match":
        pairs = e.get("pairs") or []
        if not 3 <= len(pairs) <= 5: p.add(where, "match needs 3-5 pairs")
        if any(len(x) != 2 or not all(isinstance(y, str) and y for y in x) for x in pairs): p.add(where, "bad pair")
        if len({x[1] for x in pairs}) != len(pairs) or len({x[0] for x in pairs}) != len(pairs): p.add(where, "duplicate in pairs")
    elif k == "build":
        ans = e.get("tiles") or []
        if not 2 <= len(ans) <= 9: p.add(where, "build needs 2-9 tiles")
        extra = e.get("extra") or []
        if not 1 <= len(extra) <= 3: p.add(where, "build needs 1-3 decoys")
        if set(extra) & set(ans): p.add(where, "a decoy equals an answer tile")
    elif k == "fill":
        opts = e.get("options") or []
        if not 3 <= len(opts) <= 4: p.add(where, "fill needs 3-4 options")
        if len(set(opts)) != len(opts): p.add(where, "duplicate options")
        if not isinstance(e.get("answer"), int) or not 0 <= e["answer"] < len(opts): p.add(where, "bad answer index")
        if not isinstance(e.get("before"), str) or not isinstance(e.get("after"), str): p.add(where, "fill needs before and after")
        if not e.get("eng"): p.add(where, "fill needs eng")
    if e.get("side") not in (None, "lat", "eng"): p.add(where, "side must be lat or eng")


def validate(doc, name):
    p = Problems()
    if doc.get("version") != 1: p.add(name, "version must be 1")
    chapters = doc.get("chapters") or []
    cids = [c.get("id") for c in chapters]
    if len(set(cids)) != len(cids): p.add(name, "duplicate chapter ids")
    for c in chapters:
        for f in ("id", "latin", "title", "blurb"):
            if not c.get(f): p.add(f"chapter {c.get('id')}", f"missing {f}")
    words = doc.get("words") or []
    wids = [w.get("id") for w in words]
    if len(set(wids)) != len(wids):
        p.add(name, "duplicate word ids: " + ", ".join(sorted({w for w in wids if wids.count(w) > 1})))
    for w in words:
        if not re.fullmatch(r"[a-z0-9_]+", w.get("id") or ""): p.add(f"word {w.get('id')}", "id must be lower-case ascii")
        for f in ("lat", "eng", "phon"):
            if not w.get(f): p.add(f"word {w.get('id')}", f"missing {f}")
    lessons = doc.get("lessons") or []
    taught = {}
    for i, l in enumerate(lessons, 1):
        lw = f"lesson {l.get('id')}"
        if l.get("num") != i: p.add(lw, f"num {l.get('num')} but position {i}")
        if l.get("chapter") not in cids: p.add(lw, f"unknown chapter {l.get('chapter')}")
        for f in ("id", "title", "latin", "summary"):
            if not l.get(f): p.add(lw, f"missing {f}")
        for wid in l.get("words") or []:
            if wid not in wids: p.add(lw, f"unknown word {wid}")
            elif wid in taught: p.add(lw, f"word {wid} already taught in {taught[wid]}")
            else: taught[wid] = l.get("id")
        pages = l.get("pages") or []
        if not 4 <= len(pages) <= 14: p.add(lw, f"{len(pages)} pages (4-14 expected)")
        if not any(pg.get("type") == "exercise" for pg in pages): p.add(lw, "no exercise among the pages")
        for j, pg in enumerate(pages):
            pw = f"{lw} page {j + 1}"
            t = pg.get("type")
            if t not in PAGE_TYPES: p.add(pw, f"unknown type {t!r}"); continue
            if t == "teach":
                if not pg.get("title"): p.add(pw, "missing title")
                md_ok(p, pw + ".body", pg.get("body"))
                if "note" in pg: md_ok(p, pw + ".note", pg["note"])
                ex = pg.get("example")
                if ex is not None:
                    if not ex.get("lat") or not ex.get("eng"): p.add(pw, "example needs lat and eng")
                    for g in ex.get("gloss") or []:
                        if not g.get("lat") or not g.get("eng"): p.add(pw, "gloss item needs lat and eng")
                tb = pg.get("table")
                if tb is not None:
                    rows = tb.get("rows") or []
                    if not rows: p.add(pw, "table without rows")
                    widths = {len(r) for r in rows} | ({len(tb["head"])} if tb.get("head") else set())
                    if len(widths) != 1: p.add(pw, "table rows of different widths")
            elif t == "reading":
                if not pg.get("title"): p.add(pw, "missing title")
                lines = pg.get("lines") or []
                if not lines: p.add(pw, "reading without lines")
                for ln in lines:
                    if not ln.get("lat") or not ln.get("eng"): p.add(pw, "reading line needs lat and eng")
            else:
                check_exercise(p, pw, pg)
        check = l.get("check") or []
        if not 5 <= len(check) <= 8: p.add(lw, f"check has {len(check)} exercises (5-8)")
        for j, e in enumerate(check):
            check_exercise(p, f"{lw} check {j + 1}", e)
    unused = [w for w in wids if w not in taught]
    if unused: p.add(name, "words no lesson teaches: " + ", ".join(unused))
    return p


LATIN_KEYS = {"id", "chapter", "num", "latin", "lat", "answer", "tiles", "words", "kind", "type", "side", "version", "before", "after", "extra"}


def skeleton(o, key=None, latin=False):
    """The parts that must not change between languages: everything but vernacular text.
    Vernacular strings become "" so list lengths still have to match; Latin-side
    options (fill, build, `"side": "lat"`) and the Latin of match pairs are kept."""
    if isinstance(o, dict):
        lat_opts = o.get("side", "lat" if o.get("kind") in ("fill", "build") else "eng") == "lat"
        out = {}
        for k, v in o.items():
            if k == "options":
                out[k] = skeleton(v, k, lat_opts)
            elif k == "pairs":
                out[k] = [[x[0], ""] if isinstance(x, list) and x else x for x in v]
            else:
                out[k] = skeleton(v, k, latin)
        return out
    if isinstance(o, list):
        return [skeleton(v, key, latin) for v in o]
    if isinstance(o, str):
        return o if latin or key in LATIN_KEYS else ""
    return o


def compare(en, other, name):
    p = Problems()
    a, b = skeleton(en), skeleton(other)
    if a != b:
        p.add(name, "structure, ids, Latin or answers differ from schola.json")
    return p


def main():
    check_only = "--check" in sys.argv
    en_path = os.path.join(SRC, "schola.json")
    en = json.load(open(en_path, encoding="utf-8"))
    problems = validate(en, "schola.json")
    files = ["schola.json"]
    for lang in ("es", "fr"):
        path = os.path.join(SRC, f"schola_{lang}.json")
        if os.path.exists(path):
            doc = json.load(open(path, encoding="utf-8"))
            problems += validate(doc, f"schola_{lang}.json")
            problems += compare(en, doc, f"schola_{lang}.json")
            files.append(f"schola_{lang}.json")
    if problems:
        print("\n".join(problems))
        print(f"{len(problems)} problem(s)")
        sys.exit(1)
    n_l = len(en["lessons"]); n_w = len(en["words"])
    n_ex = sum(sum(1 for pg in l["pages"] if pg["type"] == "exercise") + len(l["check"]) for l in en["lessons"])
    print(f"schola: {n_l} lessons, {n_w} words, {n_ex} exercises; files: {', '.join(files)}")
    if not check_only:
        for d in ASSETS:
            for f in files:
                shutil.copyfile(os.path.join(SRC, f), os.path.join(d, f))
        print("copied to", ", ".join(os.path.relpath(d, ROOT) for d in ASSETS))


if __name__ == "__main__":
    main()
