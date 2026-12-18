#!/usr/bin/env python3
"""The built Office of the Dead against DO's renders, line by line, in every
book and language (the 1955 nocturn of each weekday included).

  compare_dead.py --src DIR [--assets DIR]

DIR is do_dead_extract.py's output; --assets defaults to the Android asset
folder. Exits 1 if any hour differs. DO's own fallback in the Spanish column
(the English heading "At the Nocturn", which the app draws in Latin as all
headings) is not a difference.
"""
import argparse, gzip, json, os, re, sys, difflib
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import build_office_dead as D  # noqa: E402
ap = argparse.ArgumentParser()
ap.add_argument("--src", required=True)
ap.add_argument("--assets", default=D.DEFAULT_OUT[0])
args = ap.parse_args()
SRC, ASSETS = args.src, args.assets
b = json.load(open(os.path.join(ASSETS, 'office_dead.json'), encoding='utf-8'))
cols = {'lat': [t[0] for t in b['texts']], 'en': [t[1] for t in b['texts']]}
for k in ('es', 'fr'):
    cols[k] = json.load(open(os.path.join(ASSETS, 'office_dead_%s.json' % k), encoding='utf-8'))
def T(i, lang):
    v = cols[lang][i]
    return v if v is not None else cols['lat'][i]
def lines(t): return [x for x in (t or '').split('\n') if x.strip()]
def expand(hour_ids, lang):
    out = []
    for pid in hour_ids[1:]:          # the hour's own heading is the app's
        p = b['parts'][pid]; t = p['t']
        if t == 'heading':
            lab = cols['lat'][p['l']]
            if re.match(r'^(Nocturnus [IV]+|Ad Nocturnum)$', lab): out.append(lab if lang == 'lat' else T(p['l'], lang))
            continue
        if t == 'antiphon': out.append('Ant. ' + T(p['x'], lang)); continue
        if t == 'rubric': out.append('§ ' + T(p['x'], lang)); continue
        if t in ('psalm', 'canticle'):
            out.append(T(p['l'], lang)); out += [x for v in p.get('v', []) for x in lines(T(v, lang))]; continue
        if t == 'hymn': out.append(T(p['l'], lang))
        if t == 'reading' and 'f' in p: out.append(T(p['f'], lang))
        for key in ('x', 'r'):
            if key in p: out += lines(T(p[key], lang))
    return out
def do_lines(sec, lang):
    sec = D.keep(sec)
    src = sec['lat'] if lang == 'lat' else (sec.get(lang) or [])
    return [re.sub(r'\s*\[\d+\]$', '', l) for l in src if l.strip()]
bad = 0
checked = 0
def check(label, hi, secs):
    global bad, checked
    for lang in ('lat', 'en', 'es', 'fr'):
        checked += 1
        a = expand(b['hours'][hi], lang)
        d = [l for sec in secs for l in do_lines(sec, lang)]
        if lang in ('es', 'fr'):
            # DO's own fallback (its English line in the Spanish/French column) is no
            # translation: the app shows the Latin there (a heading), as the Monastic table does
            en = [l for sec in secs for l in do_lines(sec, 'en')]
            la = [l for sec in secs for l in do_lines(sec, 'lat')]
            if len(en) == len(d) == len(la):
                d = [la[i] if d[i] == en[i] == 'At the Nocturn' else d[i] for i in range(len(d))]
        if a != d:
            diff = [x for x in difflib.unified_diff(d, a, lineterm='', n=0) if not x.startswith(('---', '+++', '@@'))]
            bad += 1
            print('%s %s: %d DO lines, %d app lines; %d differ' % (label, lang, len(d), len(a), len(diff)))
            for x in diff[:8]: print('     ', x[:150])
for book in D.BOOKS:
    doc = json.load(gzip.open(os.path.join(SRC, book + '.json.gz'), 'rt', encoding='utf-8'))
    for hi, h in zip(b['books'][book], D.HOURS):
        check('%s %s' % (book, h), hi, doc['hours'][h])
    for n, (hi, secs) in enumerate(zip(b.get('nocturns', {}).get(book, []), doc.get('nocturns', []))):
        check('%s matutinum nocturn %d' % (book, n + 1), hi, secs)
    if book not in b.get('nocturns', {}):
        # one Matins for every day: DO's three weekday renders must all be it
        for n, secs in enumerate(doc.get('nocturns', [])):
            if secs != doc['hours']['matutinum']:
                bad += 1; print(book, 'matutinum differs on weekday', n)
print('hour-languages checked:', checked, 'differing:', bad)
sys.exit(1 if bad else 0)
