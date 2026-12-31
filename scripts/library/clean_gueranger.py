#!/usr/bin/env python3
"""Clean the scanned English text of Dom Guéranger's The Liturgical Year.

Input: Glossa's data/gueranger/*.json (one file a chapter, from the archive.org
scans of the Shepherd / Stanbrook translation, public domain).

The scans mix three things: Guéranger's own prose, the texts of the Mass and
Office set in two columns (which the scan runs together), and footnotes. The
app already carries the Mass and Office, so only the prose is kept:

  * footnotes, running heads and page numbers go; paragraphs cut by a page
    break are joined again;
  * the quotation marks old printers repeated at every line are taken out;
  * a word the lexicon does not know is corrected when exactly one common
    word is one known scanning slip away ("thonght" -> "thought");
  * a paragraph that is Scripture (found in the Douay-Rheims), Latin, or
    still holds a word nobody knows is dropped, and the reading goes on with
    the next whole paragraph.

A chapter that keeps too little to be worth reading is left out of the app.
"""
import json, re, sys, collections
from pathlib import Path

WORD = re.compile(r"[A-Za-zÀ-ÿœŒ]+(?:['’][A-Za-z]+)?")
# the slips these scans make: (seen, meant)
SLIPS = [("n","u"),("u","n"),("h","b"),("b","h"),("c","e"),("e","c"),("m","rn"),("rn","m"),("li","h"),("h","li"),("tb","th"),("in","m"),("m","in"),
         ("f","s"),("s","f"),("l","t"),("t","l"),("i","l"),("l","i"),("1","l"),("o","c"),("c","o"),("a","o"),("o","a"),("e","o"),("o","e"),("a","s"),("s","a"),
         ("v","r"),("r","v"),("ii","n"),("n","ii"),("y","v"),("v","y"),("cl","d"),("d","cl"),("ri","n"),("n","ri"),("vv","w"),("w","vv"),("g","q"),("q","g"),
         ("r","t"),("t","r"),("i","t"),("t","i"),("f","t"),("t","f"),("j","i"),("ce","æ"),("oe","œ"),("ni","m"),("m","ni"),("ui","m"),("nu","mi"),("lie","he"),("tlie","the"),("e","a"),("a","e"),("k","h"),("x","r")]


ALLOW = set("intrusted intrusting intrust behoves behoved wrapt befal befel befell shew shewn shews shewed oftentimes liturgists missioners apostacy evangelised solemnised votaries nigher responsory responsories".split())


class Lexicon:
    def __init__(self, bible: Path, imitation: Path, chapters):
        import wordfreq
        self.z = lambda w: wordfreq.zipf_frequency(w, "en")
        self.known = collections.Counter()
        for f in bible.glob("*.json"):
            if f.stem == "index": continue
            for ch in json.load(open(f))["chapters"].values():
                for v in ch.values(): self.known.update(w.lower() for w in WORD.findall(v))
        for b in json.load(open(imitation))["books"]:
            for ch in b["chapters"]:
                for p in ch["paras"]: self.known.update(w.lower() for w in WORD.findall(p))
        self.own, self.spread = collections.Counter(), collections.defaultdict(set)
        for i, paras in chapters:
            for p in paras:
                for w in WORD.findall(p):
                    self.own[w] += 1; self.spread[w.lower()].add(i)
        # Latin phrases inside his prose ("called Ad te levavi Sunday"): a Vulgate word beside another
        self.latin = set()
        for f in (bible.parent / "vul").glob("*.json"):
            if f.stem != "index":
                for ch in json.load(open(f))["chapters"].values():
                    for v in ch.values(): self.latin.update(w.lower() for w in WORD.findall(v))
        self.latin |= {w.replace("æ", "ae").replace("œ", "oe") for w in self.latin}
        from english_words import get_english_words_set
        self.web = {w.lower() for w in get_english_words_set(["web2", "gcide"], lower=True)}
        self.memo = {}

    def ok(self, w):
        l = w.lower().replace("’", "'")
        l = re.sub(r"'s$|'$", "", l)
        if l in self.known or l in ALLOW: return True
        if len(l) <= 4: return l in self.web and self.z(l) >= (3.3 if len(l) == 4 else 4.2) or w[:1].isupper() and len(l) == 4 and self.z(l) >= 2.8
        if self.z(l) >= 2.6 and (w[:1].isupper() or l in self.web or self.z(l) >= 3.3 or len(self.spread[l]) >= 3): return True
        if self.z(l) >= 1.6 and (l in self.web or self.z(l) >= 2.0 and len(self.spread[l]) >= 2): return True
        if l in self.web and len(l) >= 6 and (self.z(l) > 0 or len(self.spread[l]) >= 2): return True
        if len(l) > 6 and ("is" in l and self.z(l.replace("is", "iz")) >= 2 or l.replace("is", "iz") in self.web): return True
        for suf, rep in (("ies","y"),("ied","y"),("iest","y"),("iness","y"),("eth",""),("eth","e"),("est",""),("est","e"),("edst","ed"),("dst","d"),("st",""),("ness",""),("ly",""),("s",""),("es",""),("ed",""),("ed","e"),("ing",""),("ing","e")):
            if l.endswith(suf) and len(l) > len(suf) + 2 and (l[:-len(suf)] + rep in self.known or l[:-len(suf)] + rep in self.web and self.z(l[:-len(suf)] + rep) >= 2.4 or len(l) > 6 and l[:-len(suf)] + rep in self.web): return True
        for pre in ("un", "re", "over", "fore", "mis", "out", "super", "co", "sub"):
            if l.startswith(pre) and len(l) > len(pre) + 3 and self.z(l[len(pre):]) >= 3: return True
        if "our" in l and self.z(l.replace("our", "or")) >= 2: return True
        # a name, or a word of his own: the same spelling in several chapters
        return w[:1].isupper() and (len(self.spread[l]) >= 3 or len(self.spread[l]) >= 2 and self.z(l) >= 1.0)

    def fix(self, w):
        if w in self.memo: return self.memo[w]
        l, best = w.lower(), []
        # whole pages read every c as o ("saorifioe") or every h as n ("tnou")
        for a, b in (("o", "c"), ("n", "h"), ("i", "l"), ("j", "")):
            n = l.count(a)
            if 1 <= n <= 6 and len(l) >= 3:
                pos = [i for i, ch in enumerate(l) if ch == a]
                for mask in range(1, 1 << n):
                    c = "".join(b if i in pos and mask >> pos.index(i) & 1 else ch for i, ch in enumerate(l))
                    if self.z(c) >= 3.2: best.append(c)
        if len(l) >= 4:
            cands = set(best)
            for a, b in SLIPS:
                k = l.find(a)
                while k >= 0:
                    cands.add(l[:k] + b + l[k + len(a):]); k = l.find(a, k + 1)
            best = sorted({c for c in cands if self.z(c) >= 3.3 and c.isalpha()}, key=self.z, reverse=True)
        out = None
        if best and (len(best) == 1 or self.z(best[0]) - self.z(best[1]) >= 1.0):
            out = best[0].capitalize() if w[:1].isupper() else best[0]
        self.memo[w] = out
        return out


NOTE = re.compile(r"^\s*(?:[\d*†‡§•(]+\s*[.)]?\s*)?(?:Ps\.|S\.|St\.|Cf\.|Ibid|Id\.|Matt?\.|Luke|John|Apoc|Rom\.|1 Cor|Heb\.|Gen\.|Exod|Is\.|Isa|Cant\.|Eccl)?[^a-z]{0,40}\s*(?:[ivxlc]+\.?\s*[\d, .\-—]+\.?)?\s*$")
STOPS = re.compile(r"\b(the|of|and|to|in|that|is|his|which|with|this|by|her|our|we|they|it|be|he|who|for|as|was|not|thy|thou|us)\b", re.I)
END = re.compile(r"[.!?:;][\"”’')\]]*\s*\d?$")


def unquote(p):
    """Old quotations open every line with a quotation mark: keep the first and the last."""
    p = re.sub(r"[“”„]", '"', p); p = re.sub(r"''|``", '"', p)
    n = p.count('"')
    loose = len(re.findall(r'(?:^|\s)"\s|(?<=\s)"(?=\w)', p))
    if n >= 3 and loose >= 2:
        first = p.find('"'); last = p.rfind('"')
        closes = last > len(p) * 0.4 and re.search(r'[.,!?;:\w]"', p[last - 1:last + 1] or "")
        body = p[:first] + "“" + p[first + 1:last].replace('"', "") + ("”" if closes else "") + p[last + 1:]
        p = body
    else:
        out, op = [], False
        for i, ch in enumerate(p):
            if ch == '"':
                before = p[i - 1] if i else " "
                op_now = before in " (—-[" or i == 0
                out.append("“" if op_now else "”")
            else: out.append(ch)
        p = "".join(out)
    p = re.sub(r"“\s+", "“", p); p = re.sub(r"\s+”", "”", p)
    return p


def tidy(p):
    p = p.replace("­", "").replace("' ", "' ")
    p = re.sub(r"\s+", " ", p)
    p = unquote(p)
    p = re.sub(r"(?<=[a-z,;.])\s*[\^*•■|_~]+\s*", " ", p)
    p = re.sub(r"(?<=[a-z.,;:!?”’])\s?[1-9*†](?=\s|$)", "", p)          # note marks
    p = re.sub(r"\s+([,.;:!?])", r"\1", p)
    p = re.sub(r",\s*—\s*|\s*—\s*", lambda m: (",—" if m.group(0).lstrip().startswith(",") else "—"), p)
    p = re.sub(r"\bJ (?=[a-z]{3})", "J", p)
    p = re.sub(r"\s*\bdby\s?Goog\w*\b|\bDigitized by\b.{0,12}", " ", p)
    p = re.sub(r"(?<![\w.])0(?= [A-Za-z])|(?<=“)0 ", "O", p); p = re.sub(r"“O(?=[a-z])", "“O ", p)
    p = re.sub(r"\b44\s+(?=[a-z])", "", p); p = re.sub(r",,+", ",", p); p = re.sub(r"\s/\s", " ", p)
    p = re.sub(r"\buh\b", "us", p)
    p = re.sub(r"(?<![\w.])([368])(?=[a-z]{2,}\b)(?!th\b|rd\b|nd\b)", "s", p)                # "3he", "6ent"
    p = re.sub(r"(?:(?<=[.!?] )|^)s(?=he\b)", "S", p)
    p = re.sub(r"(?<=[a-z]) I (?=(?:By|What|Thou|How|And|But|Let|Who|Happy|Thy|Our|We|For|Yet|Oh|Give|The|They|He|She|It|Come|May|Pray|To|In|See|Behold)\b)", "! ", p)
    p = re.sub(r"\s(?:[1-3] )?(?:Apoc|Ps|Matth?|Luke|Mark|John|Rom|Cor|Gal|Eph|Phil|Col|Thess|Tim|Tit|Heb|Pet|Gen|Exod|Levit|Num|Deut|Kings|Isa|Is|Jerem|Ezech|Dan|Osee|Cant|Eccles|Eccli|Prov|Wisd|Job|Acts)\. [ivxlc]+\. \d+(?:[-,] ?\d+)*\.?(?= [a-z])", "", p)
    p = re.sub(r"\s(?:St\. |SS\. )?(?:Luke|Matt?h?e?w?|Mark|John|Paul)\.? [ivxlc]+\. \d+(?:[-,] ?\d+)*\.?(?= [a-z])", "", p)
    p = re.sub(r"\b(and|the|of|to|in|that|is|his|with|a|by|for|our|we|which|on|her|their|this)\. (?=[a-z])", r"\1 ", p)
    if p.count("“") == 1 and "”" not in p and not p.startswith("“"): p = p.replace("“", "")
    p = re.sub(r"\bSt\. (Paul|Peter|John|Luke|Mark)s\b", r"St. \1's", p)
    p = re.sub(r"\btby\b", "thy", p)
    p = re.sub(r"\bl(?= (?:have|am|will|shall|say)\b)", "I", p)
    return re.sub(r"\s{2,}", " ", p).strip()


def grams(words, n=4): return [" ".join(words[i:i + n]) for i in range(len(words) - n + 1)]


def scripture_index(bible: Path):
    s = set()
    for f in bible.glob("*.json"):
        if f.stem == "index": continue
        for ch in json.load(open(f))["chapters"].values():
            ws = [w.lower() for k in sorted(ch, key=int) for w in WORD.findall(ch[k])]
            s.update(grams(ws))
    return s


BREAK_HEADS = re.compile(r"\b(MASS|VESPERS|INTROIT|COLLECT|EPISTLE|GRADUAL|GOSPEL|OFFERTORY|SECRET|COMMUNION|POSTCOMMUNION|HYMN|ANTIPHON|MAGNIFICAT|PRAYER|SEQUENCE|PROSE|RESPONSOR|LESSON|TIERCE|SEXT|NONE|LAUDS|MATINS|PRIME|COMPLINE|PSALM|CAPITULUM|PREFACE|TRACT|ALLELUIA|LITANY|CANTICLE|BLESSING|STATION)", re.I)


def strange(p, lex):
    """The words of a paragraph that are neither English nor part of a Latin phrase."""
    ws = WORD.findall(p); bad = []
    for i, w in enumerate(ws):
        if lex.ok(w): continue
        near = ws[max(0, i - 1):i] + ws[i + 1:i + 2]
        if len(w) > 3 and w.lower() in lex.latin and any(n.lower() in lex.latin for n in near): continue
        bad.append(w)
    return bad


def clean(paras, lex, bib):
    # 1. rejoin what page breaks cut, without the notes between
    kept, notes = [], 0
    for p in paras:
        if p.startswith("## "):
            kept.append(p); continue
        if len(p) < 90 and (NOTE.match(p) or re.match(r"^\s*[\d*†]+\s", p) and len(STOPS.findall(p)) < 5): continue
        if re.match(r"^\s*\d\s+[A-Z“\"]", p): continue                    # a footnote in words
        p = tidy(p)
        if not p: continue
        if kept and not kept[-1].startswith("## ") and not END.search(kept[-1]):
            last = kept[-1]
            if last.endswith("-"): kept[-1] = last[:-1] + p
            else: kept[-1] = last + " " + p
        elif kept and not kept[-1].startswith("## ") and re.match(r"^[a-z]", p): kept[-1] += " " + p
        else: kept.append(p)
    # 2. judge every paragraph
    out, dropped = [], collections.Counter()
    for p in kept:
        if p.startswith("## "): out.append(("h", p[3:])); continue
        ws = WORD.findall(p)
        if len(ws) < 12: out.append(("x", p)); dropped["short"] += 1; continue
        if len(STOPS.findall(p)) / len(ws) < 0.26: out.append(("x", p)); dropped["latin"] += 1; continue
        low = [w.lower() for w in ws]; g = grams(low)
        if g and sum(x in bib for x in g) / len(g) > 0.42: out.append(("s", p)); dropped["scripture"] += 1; continue
        bad = []
        def repl(m):
            w = m.group(0)
            if lex.ok(w) or len(w) > 3 and w.lower() in lex.latin: return w
            f = lex.fix(w)
            if f: return f
            bad.append(w); return w
        q = WORD.sub(repl, p)
        # words a line break split: "conform able"
        q = re.sub(r"\b([a-z]{2,}) ([a-z]{2,6})\b", lambda m: m.group(1) + m.group(2) if (not lex.ok(m.group(1)) or lex.z(m.group(1)) < 2.6 or lex.z(m.group(2)) < 2.6) and lex.z(m.group(1) + m.group(2)) >= 2.8 else m.group(0), q)
        q = re.sub(r"\b([A-Za-z]{3,}) (ness|ment|tion|sion|able|ible|ful|less|ship|ty|ity|ous|tian|dom|ing|ings|ed|ment|ments)\b", lambda m: m.group(1) + m.group(2) if lex.z(m.group(1) + m.group(2)) >= 2.4 else m.group(0), q)
        q = re.sub(r"\b(ad|re|con|dis|com|pro|ex|im|un|en|per|sub|ap|ac|af|al|ar|be) ([a-z]{4,})\b", lambda m: m.group(1) + m.group(2) if lex.z(m.group(1) + m.group(2)) >= 2.8 and (m.group(1) != "be" or not lex.ok(m.group(2))) else m.group(0), q)
        bad = strange(q, lex)
        odd = re.search(r"[<>{}\[\]\\|■•^~=+@#$%&/]|’ [A-Z]|\b[a-z]{2,}\. [a-z]|\d{3,}\s*[a-z]|[a-z]\d|(?<!['’])\b[B-HJ-NP-Zb-hj-np-z]\b(?![.'’])|,,|\.\.(?!\.)|[a-z][A-Z]|\b(?:f\.|y\.|R\.|V\.)\s", q)
        if bad or odd:
            out.append(("x", q)); dropped["bad"] += 1
            if odd and not bad: dropped["odd"] += 1
            continue
        if not re.match(r"^[“‘(]?[A-Z]", q) or re.match(r"^[“(]?(?:Glory, |Lesson of|Sequel|Beginning of|Continuation)", q) or not re.search(r"[.!?]”?’?\)?$|[:;]$", q): out.append(("x", q)); dropped["edge"] += 1; continue
        out.append(("p", q))
    return out, dropped


def main():
    g, bible, imitation = map(Path, sys.argv[1:4])
    ix = json.load(open(g / "index.json"))["chapters"]
    raw = [(c[0], json.load(open(g / f"{c[0]}.json"))["paras"]) for c in ix]
    lex, bib = Lexicon(bible, imitation, raw), scripture_index(bible)
    res, tot = {}, collections.Counter()
    for i, paras in raw:
        r, d = clean(paras, lex, bib); res[i] = r; tot += d; tot["kept"] += sum(k == "p" for k, _ in r)
    json.dump(res, open(sys.argv[4], "w"), ensure_ascii=False)
    if "-v" in sys.argv:
        unk = collections.Counter(w for r in res.values() for k, t in r if k == "x" and len(t) > 300 and len(STOPS.findall(t)) / max(1, len(WORD.findall(t))) > .3 for w in set(WORD.findall(t)) if not lex.ok(w))
        print(len(unk), unk.most_common(150))
        one = [(w, t) for r in res.values() for k, t in r if k == "x" and len(t) > 300 for b in [[w for w in WORD.findall(t) if not lex.ok(w)]] if len(b) == 1 for w in b]
        print("one bad word", len(one), [w for w, _ in one][:200])
        none = [t for r in res.values() for k, t in r if k == "x" and len(t) > 300 and len(STOPS.findall(t)) / max(1, len(WORD.findall(t))) > .3 and all(lex.ok(w) for w in WORD.findall(t))]
        print("no bad word", len(none)); [print("  *", t[:140], "…", t[-60:]) for t in none[:25]]
    print(tot)
    import statistics
    sizes = {i: sum(len(t) for k, t in r if k == "p") for i, r in res.items()}
    print("chars kept median", statistics.median(sizes.values()), "under 1500:", sum(v < 1500 for v in sizes.values()), "total", sum(sizes.values()))


if __name__ == "__main__": main()
