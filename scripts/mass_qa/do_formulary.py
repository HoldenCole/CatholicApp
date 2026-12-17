#!/usr/bin/env python3
"""Read a Mass formulary out of a rendered Divinum Officium day (do_missa.py
output) in the app's missal_tempora/missal_sanctoral format.

    formulary(day_json) -> {"introitus": {"lat", "eng", "ref"?}, "oratio": ...,
                            "lectio", "graduale", "sequentia", "evangelium",
                            "offertorium", "secreta", "communio", "postcommunio",
                            "superpopulum", "lessons": [...]}

Each text is taken from both columns of the render: "lat" from the Latin
column and "eng" from the vernacular one (English, Spanish or French,
whichever language the day was rendered in).
"""
import re

REF = re.compile(r"^(\d\s?)?[A-Z][A-Za-zæ]*\.?\s*\d+[:,.]?\s*\d*.*$|^Sedulius$|^Ps\.? ")
VERS = ("℣. ", "℟. ", "V. ", "R. ", "S. ", "M. ", "P. ")


def _is_ref(line):
    if len(line) > 60:
        return False
    return bool(re.match(r"^(\d\s?)?[A-Z][A-Za-zǽæ]*\.?\s+\d+[:,]?[\d\s,;:\-–.]*$", line)) or line in ("Sedulius",) \
        or bool(re.match(r"^(Ps|Psalm|Sal|Is|Isa|Sap|Eccli|Matt?|Luc|Joann?|Ioann?|Marc|Apoc|Gal|Rom|Hebr|Eph|Phil|Col|Jac|1|2|3)\b.*\d", line)) and len(line) < 40


def _strip_v(line):
    for v in VERS:
        if line.startswith(v):
            return line[len(v):]
    return line


def _cells(day):
    """[(latin lines, vernacular lines)] with the vernacular heading number dropped."""
    out = []
    for lat, ver in zip(day["cells"], day.get("vern") or [[]] * len(day["cells"])):
        ver = list(ver)
        if ver:
            ver[0] = re.sub(r"^\d+\s+", "", ver[0])
        out.append((lat, ver))
    return out


def _find(cells, heading, nth=0):
    hits = [c for c in cells if c[0] and c[0][0] == heading]
    return hits[nth] if len(hits) > nth else None


def _chant(lines, gloria_merge=True):
    """Antiphon-style text: refs dropped, ℣/℟ marks normalised to the app's 'V.'."""
    out = []
    for x in lines:
        if _is_ref(x):
            continue
        if gloria_merge and out and (x.startswith("℟. Sicut erat") or x.startswith("℟. Como era") or x.startswith("℟. Comme il était")
                                     or x.startswith("℟. As it was")):
            out[-1] = out[-1] + " " + _strip_v(x)
            continue
        if x.startswith("℣. Glória Patri") or x.startswith("℣. Glory be") or x.startswith("℣. Gloria al Padre") or x.startswith("℣. Gloire au Père"):
            out.append(_strip_v(x))
            continue
        out.append(("V. " + x[3:]) if x.startswith("℣. ") else x)
    return out


def _first_ref(lines):
    for x in lines:
        if _is_ref(x):
            return x.rstrip(".")
    return None


def _oration(lines):
    """Main oration with its conclusion (the app's form: text\\nconclusion Amen.)."""
    body = []
    for x in lines:
        if x in ("Orémus.", "Oremus.", "Oremos.", "Prions.", "Let us pray.") or x.startswith(("℣. Dóminus", "℟. Et cum", "S. Dóminus", "M. Et cum")) \
                or re.match(r"^(S|M|P|℣|℟)\.\s", x) and len(x) < 45:
            if body and x.startswith("℟."):
                break
            continue
        if x.startswith("℟. Amen") or x.startswith("Commemoratio") or x.startswith("Conmemoración") or x.startswith("Commémoraison"):
            break
        body.append(x)
    if body and not body[-1].endswith(("Amen.", "Amén.", "Ainsi soit-il.")):
        last = body[-1]
        amen = {"Per": "Amen.", "Qui": "Amen."}
        body[-1] = last + (" Amen." if re.match(r"^(Per |Qui |Through |Who |Por |Que |Tú que |Par |Qui )", last) else "")
    return body


def _pair(cell, fn):
    lat, ver = cell
    return fn(lat[1:]), fn(ver[1:])


def formulary(day):
    cells = _cells(day)
    f = {}

    c = _find(cells, "Introitus")
    if c:
        l, v = _pair(c, _chant)
        f["introitus"] = {"lat": "\n".join(l), "eng": "\n".join(v)}
        r = _first_ref(c[0][1:])
        if r:
            f["introitus"]["ref"] = r

    heads = [c[0][0] if c[0] else "" for c in cells]
    oc = _find(cells, "Oratio")
    if oc:
        lat, ver = oc
        # Ember days: the lessons before the Epistle sit inside the Oratio cell.
        if "Lectio" in lat[1:]:
            f["lessons_raw"] = (lat, ver)
            i = len(lat) - 1 - lat[::-1].index("Oratio")
            j = len(ver) - 1 - [re.sub(r"^\d+\s+", "", x) for x in ver][::-1].index(ver[0]) if False else None
            lat = ["Oratio"] + lat[i + 1:]
            # the vernacular: the last heading line that is not a ℣/℟/prayer text
            vi = max(k for k, x in enumerate(ver) if k > 0 and len(x) < 25 and not x.startswith(("℣", "℟", "S.", "M.")) and x.endswith(tuple("aoen")))
            ver = ver[:1] + ver[vi + 1:]
        f["oratio"] = {"lat": "\n".join(_oration(lat[1:])), "eng": "\n".join(_oration(ver[1:]))}

    li = [k for k, h in enumerate(heads) if h == "Lectio"]
    if li:
        lat, ver = cells[li[-1]]
        def lesson(lines):
            body = [x for x in lines[1:] if not x.startswith("℟.") and not x.startswith("R. ")]
            title = body[0] if body else ""
            rest = [x for x in body[1:] if not _is_ref(x)]
            return [title] + rest
        l, v = lesson(lat), lesson(ver)
        f["lectio"] = {"lat": "\n".join(l), "eng": "\n".join(v), "ref": (_first_ref(lat[1:]) or "")}

    try:
        ei = heads.index("Evangelium")
        lo = li[-1] + 1 if li else 0
        chant = cells[lo:ei]
    except ValueError:
        chant = []
    if chant:
        def split(lines_list):
            grad, seq, insec = [], [], False
            for k, lines in enumerate(lines_list):
                for n, x in enumerate(lines):
                    if n == 0 and x in ("Graduale", "Gradual", "Gradual.", "Graduel", "Allelúia.", "Alleluia.", "Aleluya.", "Alléluia.", "Tractus", "Tracto", "Trait", "Tract"):
                        continue
                    if x in ("Sequentia", "Sequence", "Secuencia", "Séquence", "Prosa"):
                        insec = True
                        continue
                    if x in ("Tractus", "Tracto", "Trait", "Tract"):
                        continue
                    if re.match(r"^(Sequentia dicitur|Se dice la Secuencia|La Séquence se dit|The Sequence is said)", x):
                        continue
                    (seq if insec else grad).append(x)
            return grad, seq
        lg, ls = split([c[0] for c in chant])
        vg, vs = split([c[1] for c in chant])
        f["graduale"] = {"lat": "\n".join(_chant(lg, False)), "eng": "\n".join(_chant(vg, False))}
        r = _first_ref(lg)
        if r:
            f["graduale"]["ref"] = r
        if ls:
            f["sequentia"] = {"lat": "\n".join(ls), "eng": "\n".join(vs)}

    c = _find(cells, "Evangelium")
    if c:
        def gospel(lines):
            out, on = [], False
            for k, x in enumerate(lines):
                if (re.search(r"(Evangélii|Gospel|Evangelio|Évangile).*secúndum|secundum|according|según|selon", x)
                        or re.match(r"^(Pássio|Passio|Passion|Pasión|La Passion)\b", x)) and not on:
                    title = x.replace(" + ", " ✠ ").replace("+ ", "✠ ")
                    out.append(title)
                    on = True
                    continue
                if not on:
                    continue
                if x.startswith(("℟. Glória tibi", "℟. Glory", "℟. Gloria a ti", "℟. Gloire", "M. Gloria", "M. Glory")):
                    continue
                if x.startswith(("℟. Laus tibi", "℟. Praise", "℟. Alabanza", "℟. Louange", "M. Alabanza", "M. Praise", "S. Per Evang", "S. Por las palabras", "S. By the words", "S. Que par")):
                    break
                if _is_ref(x):
                    continue
                out.append(x)
            return out
        l, v = gospel(c[0]), gospel(c[1])
        f["evangelium"] = {"lat": "\n".join(l), "eng": "\n".join(v), "ref": _first_ref(c[0]) or ""}

    c = _find(cells, "Offertorium")
    if c:
        def off(lines):
            out = []
            for x in lines[1:]:
                if re.match(r"^(℣|℟|S|M|P|V|R)\.\s", x) and len(x) < 45 or x in ("Orémus.", "Oremos.", "Prions.", "Let us pray."):
                    continue
                if _is_ref(x):
                    continue
                out.append(x)
            return out
        f["offertorium"] = {"lat": "\n".join(off(c[0])), "eng": "\n".join(off(c[1]))}
        r = _first_ref(c[0][1:])
        if r:
            f["offertorium"]["ref"] = r

    for lat, ver in cells:
        if "Secreta" in lat:
            i = lat.index("Secreta")
            vi = next((k for k, x in enumerate(ver) if x in ("Secret", "Secreta", "Secrète")), None)
            f["secreta"] = {"lat": "\n".join(_oration(lat[i + 1:])),
                            "eng": "\n".join(_oration(ver[vi + 1:] if vi is not None else []))}

    cm = [c for c in cells if c[0] and c[0][0] == "Communio" and len(c[0]) > 1]
    if cm:
        lat, ver = cm[-1]
        f["communio"] = {"lat": "\n".join(_chant(lat[1:], False)), "eng": "\n".join(_chant(ver[1:], False))}
        r = _first_ref(lat[1:])
        if r:
            f["communio"]["ref"] = r

    c = _find(cells, "Postcommunio")
    if c:
        f["postcommunio"] = {"lat": "\n".join(_oration(c[0][1:])), "eng": "\n".join(_oration(c[1][1:]))}
        lat, ver = c
        if any(x.lower().startswith("oratio super populum") for x in lat):
            i = next(k for k, x in enumerate(lat) if x.lower().startswith("oratio super populum"))
            def sp(lines):
                out = []
                for x in lines:
                    if x.startswith(("℟. Amen", "℟. Amén", "℟. Ainsi")):
                        break
                    if x in ("Orémus.", "Oremos.", "Prions.", "Let us pray.") or re.match(r"^(℣|℟|S|M|P)\.\s", x) and len(x) < 60:
                        continue
                    out.append(re.sub(r"^(Orémus|Oremos|Prions|Let us pray)\.\s+", "", x))
                if out and not out[-1].endswith(("Amen.", "Amén.", "Ainsi soit-il.")):
                    out[-1] += " Amen."
                return out
            vi = next((k for k, x in enumerate(ver) if re.search(r"(super|sobre el|over the|sur le) [Pp]", x, re.I)), None)
            f["superpopulum"] = {"lat": "\n".join(sp(lat[i + 1:])),
                                 "eng": "\n".join(sp(ver[vi + 1:] if vi is not None else []))}
    return f


HEADS = {
    "lectio": ("Lectio", "Lesson", "Lectura"),
    "graduale": ("Graduale", "Gradual"),
    "hymnus": ("Hymnus", "Himno", "Hymn"),
    "oratio": ("Oratio", "Collect", "Colecta", "Collecte"),
}


def _segments(lines):
    """Split an Ember-day Oratio cell into [(kind, lines)] at its headings."""
    segs, kind, buf = [], "oratio", []
    for k, x in enumerate(lines):
        if k == 0:
            continue
        hit = next((h for h, names in HEADS.items() if x in names), None)
        if hit:
            segs.append((kind, buf))
            kind, buf = hit, []
        else:
            buf.append(x)
    segs.append((kind, buf))
    return segs


def ember_lessons(day):
    """The lessons said before the Epistle on Ember days (and the Wednesdays
    of Lent IV and of Holy Week): [{"lectio", "graduale"?, "hymn"?, "oratio"}],
    each lesson with the chant after it and the collect that follows; the
    last collect is the day's own (before the Epistle)."""
    cells = _cells(day)
    oc = next((c for c in cells if c[0] and c[0][0] == "Oratio" and "Lectio" in c[0]), None)
    if not oc:
        return []
    out = []
    for col, lines in (("lat", oc[0]), ("eng", oc[1])):
        segs = _segments(lines)
        lessons, cur = [], None
        for kind, buf in segs[1:]:
            if kind == "lectio":
                body = [x for x in buf if not x.startswith(("℟.", "R. "))]
                ref = next((x for x in body if _is_ref(x)), "")
                text = [x for x in body if not _is_ref(x)]
                cur = {"lectio": {"lines": text, "ref": ref.rstrip(".")}}
                lessons.append(cur)
            elif kind in ("graduale", "hymnus") and cur is not None:
                cur["graduale"] = {"lines": _chant(buf, False), "ref": (_first_ref(buf) or "")}
                if kind == "hymnus":
                    cur["hymn"] = True
            elif kind == "oratio" and cur is not None:
                cur["oratio"] = {"lines": _oration(buf)}
        out.append(lessons)
    lat, ver = out
    res = []
    for i, l in enumerate(lat):
        v = ver[i] if i < len(ver) else {}
        e = {"lectio": {"lat": "\n".join(l["lectio"]["lines"]), "eng": "\n".join(v.get("lectio", {}).get("lines", [])),
                        "ref": l["lectio"]["ref"]}}
        if "graduale" in l:
            e["graduale"] = {"lat": "\n".join(l["graduale"]["lines"]), "eng": "\n".join(v.get("graduale", {}).get("lines", []))}
            if l["graduale"]["ref"]:
                e["graduale"]["ref"] = l["graduale"]["ref"]
        if l.get("hymn"):
            e["hymn"] = True
        if "oratio" in l:
            e["oratio"] = {"lat": "\n".join(l["oratio"]["lines"]), "eng": "\n".join(v.get("oratio", {}).get("lines", []))}
        res.append(e)
    return res
