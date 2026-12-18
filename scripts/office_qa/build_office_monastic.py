#!/usr/bin/env python3
"""Build the apps' 1963 Monastic Office from a Divinum Officium dump.

  build_office_monastic.py --src DIR [--out DIR ...] [--report FILE]

DIR is the output of do_monastic_extract.py: every hour of every date as
DO prints it, Latin beside English, Spanish and French. The monastic Office
is not re-derived by rule in the apps; they show DO's own text, as they do
for the Matins lessons of the Roman books. Each hour is cut into the parts
the Office views already draw (heading, antiphon, psalm, canticle, hymn,
versicle, reading, responsory, short responsory, collect, Pater noster,
plus "text" and "rubric"), with Latin labels, and stored de-duplicated:

  office_monastic.json     {"texts": [[lat, en], ...], "parts": [...], "hours": [[part, ...], ...],
                            "days": {"yyyy-mm-dd": [hour index per HOURS]}}
  office_monastic_es.json  [Spanish or null, aligned with "texts"]
  office_monastic_fr.json  [French or null, likewise]

A part is {"t": type, "l": label text, "x": main text, "r": response text,
"v": [verse texts], "ti": title text, "f": reference text}, each a text index.
A vernacular line DO's column leaves in Latin or (for Spanish and French)
in English is stored as null: the translation layer
(<language>-translation/office_monastic_fixes_<code>.json, Latin -> text)
fills it, and the apps fall back to English, then Latin, for any still empty.
Written byte-identically to both apps' asset folders.
"""
import argparse, difflib, glob, gzip, json, os, re, sys
from collections import Counter

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
DEFAULT_OUT = [os.path.join(ROOT, "android/app/src/main/assets"), os.path.join(ROOT, "Introibo/Resources")]
HOURS = ["matutinum", "laudes", "prima", "tertia", "sexta", "nona", "vesperae", "completorium"]
VERN = ("en", "es", "fr")
FIX_DIR = {"en": os.path.join(ROOT, "scripts"), "es": os.path.join(ROOT, "spanish-translation"),
           "fr": os.path.join(ROOT, "french-translation")}
FIX_NAME = {"en": "office_monastic_fixes_en.json", "es": "office_monastic_fixes_es.json",
            "fr": "office_monastic_fixes_fr.json"}


# ---------- aligning a vernacular column with the Latin ----------


def clean_marks(t):
    """DO's "_" line (a hymn's stanza break) as a blank line, as
    build_office_spanish.clean_marks: the "_" is never text."""
    if not isinstance(t, str) or "_" not in t:
        return t
    return "\n".join("" if l.strip() == "_" else l for l in t.split("\n"))

def shape(line):
    if line == "": return "BL"
    if line.startswith("§"): return "RU"
    if line.startswith("Ant."): return "AN"
    if line.startswith("℟.br."): return "RB"
    if line.startswith("℣."): return "V"
    if line.startswith("℟."): return "R"
    if line.startswith("* "): return "ST"
    m = re.match(r"^(\d+):(\d+)", line)
    if m: return "CV" + m.group(1) + ":" + m.group(2)
    m = re.match(r"^\S+ (\d+) \[\d+\]$", line)
    if m: return "PH" + m.group(1)
    m = re.match(r"^(\d+) ", line)
    if m: return "LV" + m.group(1)
    return "T"


def align(lat, ver):
    """The vernacular of each Latin line (str, or None), by line shapes."""
    out = [None] * len(lat)
    if not ver:
        return out
    a, b = [shape(x) for x in lat], [shape(x) for x in ver]
    sm = difflib.SequenceMatcher(None, a, b, autojunk=False)
    lead = {}   # lines the translation adds, kept with the Latin line after them
    for op, i1, i2, j1, j2 in sm.get_opcodes():
        if op == "equal" or (op == "replace" and i2 - i1 == j2 - j1):
            for k in range(i2 - i1):
                out[i1 + k] = ver[j1 + k]
        elif op == "replace":
            # unequal runs of text lines: in order, the vernacular's surplus joined to the last
            n = min(i2 - i1, j2 - j1)
            for k in range(n):
                out[i1 + k] = ver[j1 + k]
            if j2 - j1 > n:
                out[i1 + n - 1] = " ".join([out[i1 + n - 1]] + ver[j1 + n:j2])
        elif op == "insert" and i1 > 0 and a[i1 - 1] != "RU" and out[i1 - 1] is not None and all(x != "" for x in ver[j1:j2]):
            # lines the translation adds (a verse it divides in two, the Credo
            # in more lines): kept, with the Latin line before them
            out[i1 - 1] = "\n".join([out[i1 - 1]] + ver[j1:j2])
        elif op == "insert" and i1 < len(lat) and all(x != "" for x in ver[j1:j2]):
            # before the first line, or after a rubric (whose vernacular they are
            # not: the Credo after "Credo dicitur secreto…")
            lead[i1] = ver[j1:j2]
    for i, extra in lead.items():
        if out[i] is not None:
            out[i] = "\n".join(extra + [out[i]])
    return out


# ---------- cutting a section into parts ----------

PSALM_HEAD = re.compile(r"^(Psalmus \d+|Canticum .+|Psalmus .+)$")
REF = re.compile(r"^(?:[1-4] )?[A-Z][a-zæœ]{1,8}\.? ?\d+[:,]\d+")
NO_HEADING = re.compile(r"^(Lectio \d+|.*Capitulum.*|.*Hymnus.*|Hymnus|Lectio brevis)$")


class Line:
    __slots__ = ("lat", "v")

    def __init__(self, lat, v):
        self.lat, self.v = lat, v


def strip_mark(s, mark):
    return s[len(mark):].strip() if s is not None and s.startswith(mark) else s


def join(lines, attr="lat", sep="\n"):
    if attr == "lat":
        return sep.join(l.lat for l in lines)
    vals = [l.v[attr] for l in lines]
    if any(v is None for v in vals):
        return None
    return sep.join(vals)


def cut(section, lines):
    """[(type, fields)] of one section; fields hold Line runs or label strings."""
    parts = []
    name = section["name"]
    if name and not NO_HEADING.match(name):
        parts.append(("heading", {"l": [Line(name, {k: section.get(k + "_name") for k in VERN})]}))
    i, n = 0, len(lines)
    while i < n:
        l = lines[i]
        s = l.lat
        if s == "":
            i += 1
            continue
        if s.startswith("§"):
            parts.append(("rubric", {"x": [Line(s[1:].strip(), {k: strip_mark(l.v[k], "§") for k in VERN})]}))
            i += 1
        elif re.match(r"^(Nocturnus [IV]+|Ad Nocturnum)$", s):
            parts.append(("heading", {"l": [l]}))
            i += 1
        elif s.startswith("Ant."):
            parts.append(("antiphon", {"lab": "Ant.", "x": [Line(strip_mark(s, "Ant."), {k: strip_mark(l.v[k], "Ant.") for k in VERN})]}))
            i += 1
        elif PSALM_HEAD.match(s):
            head = Line(re.sub(r"\s*\[\d+\]$", "", s), {k: (re.sub(r"\s*\[\d+\]$", "", l.v[k]) if l.v[k] else None) for k in VERN})
            j = i + 1
            while j < n and lines[j].lat != "" and not lines[j].lat.startswith(("Ant.", "§")) and not PSALM_HEAD.match(lines[j].lat):
                j += 1
            kind = "canticle" if s.startswith("Canticum") else "psalm"
            parts.append((kind, {"l": [head], "v": lines[i + 1:j]}))
            i = j
        elif s in ("Hymnus", "Te Deum"):
            j = i + 1
            while j < n and not lines[j].lat.startswith(("℣.", "℟.", "Ant.", "§")):
                j += 1
            body = lines[i + 1:j]
            while body and body[-1].lat == "":
                body = body[:-1]
            parts.append(("hymn", {"l": [l], "x": body, "ti": body[:1]}))
            i = j
        elif s.startswith("℟.br."):
            j = i + 1
            while j < n and lines[j].lat.startswith(("℟.", "℣.")) and not lines[j].lat.startswith("℟.br."):
                j += 1
            parts.append(("responsory_breve", {"lab": "Responsorium breve", "x": lines[i:j]}))
            i = j
        elif s.startswith("℣."):
            # a versicle and its one response
            j = i + 1
            if j < n and lines[j].lat.startswith("℟.") and not lines[j].lat.startswith("℟.br."):
                j += 1
            parts.append(("vr", {"lab": "Versus", "x": [l], "r": lines[i + 1:j]}))
            i = j
        elif s.startswith("℟."):
            # a Matins responsory (℟. … * … ℣. … ℟. …), or a lone response
            j = i + 1
            while j < n and lines[j].lat.startswith(("* ", "℣.", "℟.")) and not lines[j].lat.startswith("℟.br."):
                j += 1
            if j == i + 1:
                parts.append(("vr", {"lab": "Versus", "x": [l]}))
            else:
                parts.append(("responsory", {"lab": "Responsorium", "x": lines[i:j]}))
            i = j
        else:
            # running text: a lesson, a chapter, a collect, a rubric-less paragraph
            j = i
            plain = lambda x: x != "" and not x.startswith(("Ant.", "℣.", "℟.", "§")) and not PSALM_HEAD.match(x) and x not in ("Hymnus", "Te Deum")
            reading = name.startswith(("Lectio", "Regula", "Martyrologium", "Evangelium"))
            while j < n and (plain(lines[j].lat) or
                             # a reading's title, its paragraphs: one reading
                             (reading and lines[j].lat == "" and j + 1 < n and plain(lines[j + 1].lat))):
                j += 1
            run = lines[i:j]
            if len(run) > 1 and run[0].lat.startswith("Pater noster"):
                # the Pater, then what follows it in the same run (Compline's Confíteor): two parts
                parts.append(text_part(name, run[:1]))
                run = run[1:]
            parts.append(text_part(name, run))
            i = j
    return parts


def text_part(name, run):
    first = run[0].lat
    if first.startswith(("Benedictio.", "Absolutio.")):
        return ("text", {"x": run})
    if first.startswith("Pater noster"):
        return ("pater", {"lab": "Pater noster", "x": run})
    if first.startswith(("Kýrie", "Kyrie")):
        return ("text", {"x": run})
    if name.startswith(("Lectio", "Martyrologium", "Regula", "Evangelium")) or name == "Lectio brevis":
        ref = run[1:2] if len(run) > 1 and REF.match(run[1].lat) else (run[:1] if REF.match(first) else [])
        body = [x for x in run if not ref or x is not ref[0]]
        return ("reading", {"lab": name, "x": body, "f": ref})
    if REF.match(first) and len(run) > 1:
        return ("reading", {"lab": "Capitulum", "x": run[1:], "f": run[:1]})
    if name == "Oratio" or first.startswith(("Orémus", "Oremus")) and len(run) > 1:
        return ("collect", {"lab": "Oratio", "x": run})
    return ("text", {"x": run})


# ---------- the apps' own translations of the same Latin ----------

def fold(t):
    import unicodedata
    t = unicodedata.normalize("NFD", t or "")
    t = "".join(c for c in t if unicodedata.category(c) != "Mn").lower()
    t = t.replace("æ", "ae").replace("œ", "oe").replace("j", "i")
    return re.sub(r"[^a-z]", "", t)


MARK = re.compile(r"^(℣\.|℟\.br\.|℟\.|\* |Ant\.)\s*")
VNUM = re.compile(r"^(\d+:\d+[a-z]?|\d+)\s+")


def split_mark(line):
    m = MARK.match(line)
    mark = m.group(1) if m else ""
    rest = line[m.end():] if m else line
    n = VNUM.match(rest)
    num = n.group(1) if n else ""
    return mark, num, rest[n.end():] if n else rest


class AppIndex:
    """fold(Latin) -> the apps' vernacular, from the texts both apps already carry."""

    def __init__(self, assets):
        self.ix = {k: {} for k in VERN}
        A = lambda n: os.path.join(assets, n)

        def add(lang, lat, ver):
            if not lat or not ver or not isinstance(lat, str) or not isinstance(ver, str):
                return
            for la, ve in ([(lat, ver)] + (list(zip(lat.split("\n"), ver.split("\n"))) if lat.count("\n") == ver.count("\n") else [])):
                _, _, lb = split_mark(la)
                _, _, vb = split_mark(ve)
                k = fold(lb)
                if len(k) >= 4 and vb.strip():
                    self.ix[lang].setdefault(k, vb.strip())

        # the psalter, verse by verse (numbers and marks folded away)
        ps = json.load(open(A("psalter.json"), encoding="utf-8"))
        for lang, name in (("es", "psalter_es.json"), ("fr", "psalter_fr.json")):
            vv = json.load(open(A(name), encoding="utf-8"))
            for key, e in ps.items():
                for la, ve in zip(e.get("lat") or [], (vv.get(key) or {}).get("lines") or []):
                    add(lang, la, ve)
        for key, e in ps.items():
            for la, ve in zip(e.get("lat") or [], e.get("eng") or []):
                add("en", la, ve)
        # the Office's texts (office_texts_<lang>.json: Latin -> vernacular)
        for lang in VERN:
            p = A("office_texts_%s.json" % lang)
            if os.path.exists(p):
                for la, ve in json.load(open(p, encoding="utf-8")).items():
                    add(lang, la, ve)
        # the Matins lessons
        ol = json.load(open(A("office_lessons.json"), encoding="utf-8"))["texts"]
        cols = {"es": json.load(open(A("office_lessons_es.json"), encoding="utf-8")),
                "fr": json.load(open(A("office_lessons_fr.json"), encoding="utf-8"))}
        for i, t in enumerate(ol):
            add("en", t.get("lat"), t.get("eng"))
            for lang in ("es", "fr"):
                add(lang, t.get("lat"), cols[lang][i])

    def line(self, lang, lat):
        """The vernacular of one Latin line, its mark and verse number kept, or None."""
        if lat == "":
            return ""
        mark, num, body = split_mark(lat)
        v = self.ix[lang].get(fold(body))
        if v is None:
            return None
        return " ".join(x for x in (mark, num, v) if x)

    def unit(self, lang, lat):
        """The vernacular of a text, whole or line by line, or None."""
        mark, num, body = split_mark(lat)
        if "\n" not in lat:
            return self.line(lang, lat)
        whole = self.ix[lang].get(fold(lat))
        if whole is not None:
            return whole
        out = [self.line(lang, l) for l in lat.split("\n")]
        return None if any(o is None for o in out) else "\n".join(out)


SAME_WORD = {"amen": "Amén.", "alleluia": "Aleluya."}
REF_ONLY = re.compile(r"^(?:[1-4] )?[A-Z][A-Za-zæœ]{1,9}\.? ?\d+[:,]\d+[-0-9,;: ]*$")


# ---------- interning ----------

class Bundle:
    def __init__(self):
        self.texts, self.tix = [], {}
        self.parts, self.pix = [], {}
        self.hours, self.hix = [], {}
        self.days = {}
        self.missing = Counter()
        self.content = set()   # texts read as text (not a label, title or reference, shown in Latin)
        self.role = {}         # text -> (part type, label) where it is first read

    def text(self, lat, vern):
        key = (lat,) + tuple(vern.get(k) for k in VERN)
        i = self.tix.get(key)
        if i is None:
            i = self.tix[key] = len(self.texts)
            self.texts.append(key)
        return i

    def run(self, lines, sep="\n"):
        lat = sep.join(l.lat for l in lines)
        vern = {}
        for k in VERN:
            vals = [l.v.get(k) for l in lines]
            if all(v is None for v in vals):
                vern[k] = None
                continue
            # every vernacular line the alignment attached (a verse translation
            # may run to fewer lines than the Latin); a hymn's stanza breaks kept
            out = []
            for v, l in zip(vals, lines):
                if v is not None:
                    out.append(v)
                elif l.lat == "" and out and out[-1] != "":
                    out.append("")
            vern[k] = sep.join(out).strip("\n") or None
        return self.text(lat, vern)

    def part(self, kind, f):
        p = {"t": kind}
        if "lab" in f:
            p["l"] = self.text(f["lab"], {k: None for k in VERN})
        for key in ("l", "x", "r", "ti", "f"):
            if f.get(key):
                p[key] = self.run(f[key])
                if key in ("x", "r"):
                    self.content.add(p[key])
                    self.role.setdefault(p[key], (kind, f.get("lab") or (f["l"][0].lat if f.get("l") else "")))
        if f.get("v"):
            p["v"] = [self.run([x]) for x in f["v"]]
            self.content.update(p["v"])
            for t in p["v"]:
                self.role.setdefault(t, (kind, f["l"][0].lat if f.get("l") else ""))
        k = json.dumps(p, sort_keys=True)
        i = self.pix.get(k)
        if i is None:
            i = self.pix[k] = len(self.parts)
            self.parts.append(p)
        return i

    def hour(self, ids):
        k = tuple(ids)
        i = self.hix.get(k)
        if i is None:
            i = self.hix[k] = len(self.hours)
            self.hours.append(list(ids))
        return i


def section_lines(sec):
    cols = {k: align(sec["lat"], sec.get(k)) for k in VERN}
    lines = []
    for idx, lat in enumerate(sec["lat"]):
        v = {}
        for k in VERN:
            t = cols[k][idx]
            # DO's own fallbacks are no translation: Latin left in place,
            # or (Spanish, French) the English column's line
            if t is not None and (t == lat and lat != "" and shape(lat) not in ("BL",) and len(lat) > 3):
                t = None
            if t is not None and k != "en" and cols["en"][idx] is not None and t == cols["en"][idx] and len(t) > 12:
                t = None
            v[k] = t
        lines.append(Line(lat, v))
    return lines


RULE_TITLE = re.compile(r"^(Incipit|Ex) (Prólogus|Prólogo|Régula|Cápite|Cápiti)")


def load_rule_fr():
    """fold(first words of a day's Rule reading) -> its French (french-translation/regula_fixes_fr.json)."""
    p = os.path.join(FIX_DIR["fr"], "regula_fixes_fr.json")
    if not os.path.exists(p):
        return {}
    out = {}
    for v in json.load(open(p, encoding="utf-8"))["portions"].values():
        out[fold(v["lat_start"])[:60]] = v["title"] + "\n\n" + v["text"]
    return out


def rule_fr(table, lat):
    lines = lat.split("\n")
    if not RULE_TITLE.match(lines[0]):
        return None
    body = next((l for l in lines[1:] if l.strip()), "")
    return table.get(fold(body)[:60])


def load_fixes():
    fixes = {}
    for k in VERN:
        p = os.path.join(FIX_DIR[k], FIX_NAME[k])
        fixes[k] = json.load(open(p, encoding="utf-8")) if os.path.exists(p) else {}
    return fixes


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--src", required=True)
    ap.add_argument("--out", action="append")
    ap.add_argument("--report")
    ap.add_argument("--assets", default=DEFAULT_OUT[0], help="where the apps' existing translations are read")
    ap.add_argument("--from", dest="first", help="the first date to include (yyyy-mm-dd)")
    ap.add_argument("--todo", help="write <dir>/todo_<lang>.json: every text still without a translation, with its context")
    args = ap.parse_args()
    outs = args.out or DEFAULT_OUT
    b = Bundle()
    files = sorted(glob.glob(os.path.join(args.src, "*.json.gz")))
    if args.first:
        files = [f for f in files if os.path.basename(f)[:10] >= args.first]
    # the table runs day by day: stop at the first date missing from the dump
    import datetime
    run = []
    for f in files:
        d = datetime.date.fromisoformat(os.path.basename(f)[:10])
        if run and d != run[-1][0] + datetime.timedelta(days=1):
            print("dump stops being continuous after", run[-1][0])
            break
        run.append((d, f))
    files = [f for _, f in run]
    for path in files:
        if args.first and os.path.basename(path)[:10] < args.first:
            continue
        day = json.load(gzip.open(path, "rt", encoding="utf-8"))
        row = []
        for h in HOURS:
            ids = []
            for sec in day["hours"].get(h, []):
                for kind, f in cut(sec, section_lines(sec)):
                    ids.append(b.part(kind, f))
            row.append(b.hour(ids))
        b.days[day["date"]] = row
    fixes = load_fixes()
    app = AppIndex(args.assets)
    rule = load_rule_fr()
    cols = {k: [] for k in VERN}
    source = Counter()
    for ti, (lat, en, es, fr) in enumerate(b.texts):
        for k, do in (("en", en), ("es", es), ("fr", fr)):
            # a hand fix; else (Spanish, French) the apps' own translation of
            # the same Latin, so the two Offices word it alike (the psalter of
            # Torres Amat, of Fillion); else DO's column; English keeps DO's
            # column first, as the Roman Office does, and the apps' English
            # only where DO's is missing
            if lat in fixes[k]:
                v, src = fixes[k][lat], "fix"
            elif k == "fr" and rule_fr(rule, lat) is not None:
                v, src = rule_fr(rule, lat), "rule"   # the Rule, Cluny's translation of 1689
            elif k != "en" and app.unit(k, lat) is not None:
                v, src = app.unit(k, lat), "app"
            elif do is not None:
                v, src = do, "do"
            else:
                v = app.unit(k, lat) if k == "en" else None
                src = "app" if v is not None else "none"
            if src == "none" and k != "es" and fold(split_mark(lat)[2]) in SAME_WORD:
                v, src = lat, "same"       # "℟. Amen." is English and French too
            if src == "none" and k == "es" and fold(split_mark(lat)[2]) in SAME_WORD:
                v, src = split_mark(lat)[0] + " " + SAME_WORD[fold(split_mark(lat)[2])], "same"
            if src == "none" and REF_ONLY.match(lat):
                src = "label"              # a Scripture reference, shown as printed
            if src == "none" and (ti not in b.content or not re.search(r"[a-zæœ]{3}", lat)):
                src = "label"
            source[(k, src)] += 1
            cols[k].append(v)
            if src == "none":
                b.missing[k] += 1
    texts = [[lat, en] for lat, en in zip((t[0] for t in b.texts), cols["en"])]
    doc = json.dumps({"texts": texts, "parts": b.parts, "hours": b.hours, "days": b.days},
                     ensure_ascii=False, separators=(",", ":"))
    for o in outs:
        open(os.path.join(o, "office_monastic.json"), "w", encoding="utf-8").write(doc + "\n")
        for k in ("es", "fr"):
            open(os.path.join(o, "office_monastic_%s.json" % k), "w", encoding="utf-8").write(
                json.dumps([clean_marks(v) for v in cols[k]], ensure_ascii=False, separators=(",", ":")) + "\n")
    print("dates", len(b.days), "hours", len(b.hours), "parts", len(b.parts), "texts", len(b.texts),
          "bytes", len(doc.encode()))
    print("texts without a translation:", dict(b.missing))
    print("sources:", dict(sorted(source.items())))
    if args.todo:
        os.makedirs(args.todo, exist_ok=True)
        for k in VERN:
            todo = []
            for ti, ((lat, en, es, fr), v) in enumerate(zip(b.texts, cols[k])):
                if v is None and ti in b.content and re.search(r"[a-zæœ]{3}", lat) and not REF_ONLY.match(lat):
                    kind, label = b.role.get(ti, ("", ""))
                    todo.append({"lat": lat, "kind": kind, "label": label, "en": cols["en"][ti]})
            json.dump(todo, open(os.path.join(args.todo, "todo_%s.json" % k), "w", encoding="utf-8"), ensure_ascii=False, indent=1)
            print("todo", k, len(todo), "texts,", sum(len(t["lat"].split()) for t in todo), "Latin words")
    if args.report:
        with open(args.report, "w", encoding="utf-8") as f:
            for k in VERN:
                for ti, ((lat, *_), v) in enumerate(zip(b.texts, cols[k])):
                    if v is None and ti in b.content and re.search(r"[a-zæœ]{3}", lat):
                        f.write("%s\t%s\n" % (k, lat.replace("\n", " / ")))


if __name__ == "__main__":
    main()
