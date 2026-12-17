#!/usr/bin/env python3
"""Print DO's and the app's text of some sections for one day.
Usage: show.py DO_DIR APP_DIR DATE introit,collect,chant,... [width]"""
import json, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from compare import do_feat, app_feat, do_tag

do_dir, app_dir, date, keys = sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4].split(',')
width = int(sys.argv[5]) if len(sys.argv) > 5 else 400
a = json.load(open(os.path.join(app_dir, date + '.json')))
D = do_feat(json.load(open(os.path.join(do_dir, do_tag(date, a) + '.json'))))
A = app_feat(a)
for k in keys:
    dk = {'collect': 'collects', 'secret': 'secrets', 'postcomm': 'postcomms'}.get(k)
    if dk:
        dv = ' || '.join(f'[{h}] {t}' for h, t in D[dk]); av = A[k + '_text']
    elif k == 'chant':
        dv = ' / '.join(D['chant']); av = A['chant']
    else:
        dv = D.get(k + '_text', D.get(k)); av = A.get(k + '_text', A.get(k))
    print(f'--- {k}\n DO : {str(dv)[:width]}\n app: {str(av)[:width]}')
