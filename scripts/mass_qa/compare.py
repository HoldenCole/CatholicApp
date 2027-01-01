#!/usr/bin/env python3
"""Compare the app's Mass (MassAuditDump output) with Divinum Officium's
(do_missa.py output), day by day: which sections appear, which variant
(Glória, Credo, preface, Communicántes, dismissal, Last Gospel ...), and
how close each proper text is.

Usage: compare.py --do DO_DIR --app APP_DIR/1962 [--summary]
Prints one block per mismatch category; --summary prints the counts only.
"""
import argparse, json, glob, re, unicodedata, sys, difflib, collections, os
def norm(s):
    s = s.lower().replace('æ','ae').replace('ǽ','ae').replace('œ','oe').replace('j','i')
    s = unicodedata.normalize('NFD', s); s = ''.join(c for c in s if not unicodedata.combining(c))
    s = re.sub(r'[^a-z ]+', ' ', s); return re.sub(r'\s+', ' ', s).strip()
def sim(a, b):
    a, b = norm(a).split(), norm(b).split()
    if not a and not b: return 1.0
    return difflib.SequenceMatcher(None, a, b, autojunk=False).ratio()

CONCL = re.compile(r'^(Per D[oó]minum|Per e[uú]ndem|Qui vivis|Qui tecum|Qui cum Patre|Qui vivit)')
def do_feat(d):
    cells = [c for c in d['cells'] if c]
    heads = [c[0] for c in cells]
    alltext = [x for c in cells for x in c]
    f = {}
    if 'Introitus' not in heads: f['special'] = True
    pre = []
    for c in cells:
        if c[0] == 'Introitus': break
        pre += c
    f['psalm42'] = any(re.search('[IJ]úd[ií]ca me, Deus', x) for x in pre)
    f['versiculi'] = any('Deus, tu convérsus' in x for x in pre)
    f['aufer'] = any(x.startswith('Aufer a nobis') for x in pre)
    def cell(h, n=0):
        m = [c for c in cells if c[0] == h]
        return m[n] if len(m) > n else None
    intr = cell('Introitus')
    f['introit_gp'] = bool(intr) and any('Glória Patri' in x for x in intr)
    g = cell('Gloria'); f['gloria'] = bool(g) and g[1] != 'omit.'
    cr = cell('Credo'); f['credo'] = bool(cr) and len(cr) > 1 and cr[1] != 'omit.'
    # orations
    def orations(c):
        if not c: return []
        # split on 'Orémus.' / 'Commemoratio' headers; return list of (header, text)
        out = []; hdr = 'main'; buf = []
        for x in c[1:]:
            if x.startswith('Commemoratio') or x.startswith('Pro '): 
                if buf: out.append((hdr, ' '.join(buf)))
                hdr = x; buf = []; continue
            if x in ('Orémus.', '℣. Dóminus vobíscum.', '℟. Et cum spíritu tuo.', 'S. Dóminus vobíscum.', '℟. Amen.', '℣. Flectámus génua.', '℟. Leváte.') or x.startswith('S. Dóminus') or x == 'Secreta':
                continue
            if x in ('Lectio', 'Graduale', 'Oratio') or x.lower().startswith('oratio super populum'):
                break
            buf.append(x)
        if buf: out.append((hdr, ' '.join(buf)))
        return out
    # Collect = the Oratio cell (last Oratio heading inside it for Ember days)
    oc = cell('Oratio')
    f['ember_lessons'] = 0
    if oc and 'Lectio' in oc:
        f['ember_lessons'] = oc.count('Lectio')
        idx = len(oc) - 1 - oc[::-1].index('Oratio')
        oc = ['Oratio'] + oc[idx+1:]
    f['collects'] = orations(oc)
    sec = None
    for c in cells:
        if 'Secreta' in c: sec = c[c.index('Secreta'):]
    f['secrets'] = orations(sec)
    f['postcomms'] = orations(cell('Postcommunio'))
    pc = cell('Postcommunio') or []
    sp = [k for k, x in enumerate(pc) if x.lower().startswith('oratio super populum')]
    f['super_populum'] = ' '.join(x for x in pc[sp[0] + 1:] if x not in ('Orémus.', '℟. Amen.')) if sp else ''
    f['n_lectio_cells'] = heads.count('Lectio')
    # chants between last Lectio cell and Evangelium
    try:
        li = max(i for i, h in enumerate(heads) if h == 'Lectio'); ei = heads.index('Evangelium')
        chant = [x for c in cells[li+1:ei] for x in c]
    except ValueError:
        chant = []
    f['chant'] = chant
    f['tract'] = 'Tractus' in chant
    f['sequence'] = 'Sequentia' in chant
    f['alleluia'] = any(re.search(r'Allelú[ij]a', x) for x in chant)
    pf = cell('Præfatio'); f['preface'] = None
    if pf:
        for i, x in enumerate(pf):
            if x.startswith('Vere'): f['preface'] = pf[i-1]; break
    f['communicantes_hdr'] = next((x for x in alltext if x.endswith('dicitur:')), None)
    comm = next((x for x in alltext if re.match(r'^Communicántes,? et', x)), '')
    f['communicantes'] = comm
    hanc = [' '.join(c) for c in cells if any(x.startswith('Hanc ígitur') for x in c)]
    f['hanc'] = hanc[0] if hanc else ''
    lav = next((c for c in cells if any(x.startswith('Lavábo') for x in c)), None)
    f['lavabo_gp'] = bool(lav) and any('Glória Patri' in x for x in lav)
    f['agnus_req'] = any('dona eis réquiem' in x for x in alltext)
    f['qui_dixisti'] = any('qui dixísti Apóstolis' in x for x in alltext)
    dis = 'none'
    for x in alltext:
        if x.startswith('℣. Ite, Missa est'): dis = 'ite-alleluia' if re.search('allelú[ij]a', x) else 'ite'
        elif x.startswith('℣. Benedicámus Dómino'): dis = 'benedicamus'
        elif x.startswith('℣. Requiéscant'): dis = 'requiescant'
    f['dismissal'] = dis
    f['blessing'] = any(x.startswith('Benedícat vos') for x in alltext)
    lg = None
    for c in cells:
        if any(re.search('sancti Evangélii sec[uú]ndum|Inítium', x) for x in c) and c[0] != 'Evangelium':
            lg = next((x for x in c if re.search('sec[uú]ndum', x)), None)
            lg_text = next((x for x in c if len(x) > 100 or 'In princípio erat Verbum' in x), '')
    f['last_gospel'], f['last_gospel_text'] = lg, lg_text if lg else ''
    f['leonine'] = 'Orationes Leonis XIII' in heads
    # proper texts
    f['introit_text'] = ' '.join(x for x in (intr or [])[1:] if not re.match(r'^(Ps|[0-9A-Z][a-z]* ?\d)', x))
    ev = cell('Evangelium')
    f['gospel_text'] = ''
    if ev:
        for i, x in enumerate(ev):
            if x == '℟. Glória tibi, Dómine.':
                f['gospel_text'] = ' '.join(ev[i+2:-2]); break
    lc = cells[li] if f['n_lectio_cells'] else None
    f['epistle_text'] = ' '.join(lc[3:-1]) if lc else ''
    def body(lines):
        return ' '.join(x for x in lines if not re.match(r'^(℣|℟|S|M)\. ', x) and x not in ('Orémus.',)
                        and not re.match(r'^(\d\s?)?[A-Z][A-Za-zǽæ]*\.?\s+\d+[:,]?[\d\s,;:\-–.]*$', x))
    off = cell('Offertorium'); f['offertory_text'] = body(off[1:]) if off else ''
    cm = [c for c in cells if c[0] == 'Communio' and len(c) > 1]
    f['communion_text'] = body(cm[-1][1:]) if cm else ''
    return f

HEADING = re.compile(r'^(!|Pro Octava|Commemoratio\b|Deinde Sacerdos|.*[^.:,;!?\s]\s*$)')  # a prayer ends in a stop, a heading does not
def said(lines):
    """The prayers of one part in order: [text, its ending or '']."""
    out = []
    for x in lines:
        x = x.strip().replace('quæ; sumus', 'quǽsumus').replace('fámulum tuum Leónem', 'fámulum tuum N.')  # the Pope
        if not x or x in ('Orémus.', 'Secreta', 'S. Amen.') or re.match(r'^(℣|℟|S|M)\. ', x) or HEADING.match(x): continue
        n = norm(x)
        if re.match(r'^(per (eundem )?dominum|per eundem|qui (tecum )?viv|qui cum|qui te ?cum)', n) and out:
            out[-1][1] = re.match(r'^(per eundem|per dominum|qui tecum|qui cum|qui vivis|qui vivit)?', n).group(0) + (' ejusdem' if 'eiusdem spir' in n else '')
        else: out.append([x, ''])
    return out

def do_said(d):
    cells = [c for c in d['cells'] if c]
    oc = next((c for c in cells if c[0] == 'Oratio'), ['Oratio'])
    if 'Lectio' in oc: oc = oc[len(oc) - 1 - oc[::-1].index('Oratio'):]
    sec = next((c[c.index('Secreta'):] for c in cells if 'Secreta' in c), [])
    pc = next((c for c in cells if c[0] == 'Postcommunio'), ['Postcommunio'])
    pc = pc[:next((k for k, x in enumerate(pc) if x.lower().startswith('oratio super populum')), len(pc))]
    return [said(oc[1:]), said(sec), said(pc[1:])]

def app_said(d):
    parts = {'Orátio': [], 'Secréta': [], 'Postcommúnio': []}; cur = None
    for it in d['full']:
        lab = it.get('label', '').split(' · ')[0]
        if it['kind'] == 'proper' and lab in parts: cur = lab; parts[cur] = [it['lat']]
        elif it['kind'] == 'proper' and '  ·  ' in it['label'] and cur: parts[cur].append(it['lat'])
        else: cur = None
    return [said([y for x in v for y in x.split('\n')]) for v in parts.values()]

def app_feat(d):
    full = d['full']; f = {}
    def find(title_pred):
        return [it for it in full if title_pred(it)]
    ords = {it['title']: it for it in full if it['kind'] == 'ordinary'}
    props = {it['label'].split(' · ')[0]: it for it in full if it['kind'] == 'proper'}
    f['lessons'] = sum(1 for it in full if it['kind'] == 'proper' and it['label'].startswith('Léctio') and it['label'] != (props.get('Léctio') or {}).get('label', '-') or False)
    f['lessons'] = max(0, sum(1 for it in full if it['kind'] == 'proper' and it['label'].split(' · ')[0] == 'Léctio') - 1)
    f['super_populum'] = (props.get('Orátio super pópulum') or {}).get('lat', '')
    preces = ords.get('Preces ad Imum Altaris', {'lat': []})
    f['psalm42'] = any('Júdica me' in x for x in preces['lat'])
    f['versiculi'] = 'Versículi' in ords; f['aufer'] = 'Aufer a Nobis · Orámus Te' in ords
    intr = props.get('Introitus', {'lat': ''})
    f['introit_gp'] = 'Glória Patri' in intr['lat']
    f['gloria'] = 'Glória in Excélsis Deo' in ords
    f['credo'] = 'Credo' in ords
    col = props.get('Orátio', {'lat': ''})['lat']
    f['collect_text'] = col
    f['secret_text'] = props.get('Secréta', {'lat': ''})['lat']
    f['postcomm_text'] = props.get('Postcommúnio', {'lat': ''})['lat']
    chant = ' '.join(props[k]['lat'] for k in ('Graduále', 'Allelúja', 'Tractus', 'Sequéntia') if k in props)
    f['chant'] = chant
    f['chant_labels'] = [k for k in ('Graduále', 'Allelúja', 'Tractus', 'Sequéntia') if k in props]
    pf = [t for t in ords if t.startswith('Præfátio')]
    f['preface'] = pf[0] if pf else None
    canon = ords.get('Canon Missæ', {'lat': []})['lat']
    f['communicantes'] = next((x for x in canon if x.startswith('Commúnicántes') or x.startswith('Communicántes')), '')
    f['hanc'] = next((x for x in canon if x.startswith('Hanc ígitur')), '')
    lav = next((x for x in ords.get('Preces Offertórii', {'lat': []})['lat'] if x.startswith('Lavábo')), '')
    f['lavabo_gp'] = 'Glória Patri' in lav
    f['agnus_req'] = any('dona eis réquiem' in x for x in ords.get('Agnus Dei', {'lat': []})['lat'])
    f['qui_dixisti'] = any('qui dixísti Apóstolis' in x for x in ords.get('Oratiónes ante Commúnionem', {'lat': []})['lat'])
    dis = 'none'
    for t, k in (('Ite, Missa Est', 'ite'), ('Ite, Missa Est, Allelúja, Allelúja', 'ite-alleluia'),
                 ('Benedicámus Dómino', 'benedicamus'), ('Requiéscant in Pace', 'requiescant')):
        if t in ords: dis = k
    f['dismissal'] = dis
    f['blessing'] = 'Benedíctio' in ords
    lg = [t for t in ords if t.startswith('Últimum')]
    f['last_gospel'] = ords[lg[0]]['lat'][0] if lg else None
    f['last_gospel_text'] = ords[lg[0]]['lat'][1] if lg else ''
    f['last_gospel_of'] = lg[0] if lg else None
    f['leonine'] = 'Preces Leonínæ' in ords
    f['introit_text'] = intr['lat']
    f['epistle_text'] = props.get('Léctio', {'lat': ''})['lat']
    f['gospel_text'] = props.get('Evangélium', {'lat': ''})['lat']
    f['offertory_text'] = props.get('Offertórium', {'lat': ''})['lat']
    f['communion_text'] = props.get('Commúnio', {'lat': ''})['lat']
    return f

PREF = {'Communis': 'Præfátio', 'Paschalis': 'Præfátio Paschális', 'de Quadragesima': 'Præfátio de Quadragésima',
        'de sanctissima Trinitate': 'Præfátio de Sanctíssima Trinitáte', 'de Beata Maria Virgine': 'Præfátio de Beáta María Vírgine',
        'de Adventu': 'Præfátio de Advéntu', 'de Apostolis': 'Præfátio de Apóstolis', 'de Nativitate Domini': 'Præfátio de Nativitáte',
        'de Sancta Cruce': 'Præfátio de Sancta Cruce', 'de Ascensione Domini': 'Præfátio de Ascensióne', 'de Spiritu Sancto': 'Præfátio de Spíritu Sancto',
        'de Epiphania Domini': 'Præfátio de Epiphanía', 'Defunctorum': 'Præfátio de Defúnctis', 'de S. Ioseph': 'Præfátio de Sancto Joseph',
        'de sacratissimo Cordis Iesu': 'Præfátio de Sacratíssimo Corde Jesu', 'de D.N. Iesu Christi Rege': 'Præfátio de D.N. Jesu Christi Rege',
        'Præfatio paschalis': 'Præfátio Paschális'}
COMM_KEYS = [('pro nobis est traditus', 'holy-thursday'), ('diem sacratissimum celebrantes quo beatae', 'christmas'), ('noctem sacratissimam celebrantes quo beatae', 'christmas-night'),
             ('unigenitus tuus in tua tecum gloria', 'epiphany'), ('resurrectionis domini', 'easter'),
             ('unitam sibi fragilitatis', 'ascension'), ('pentecostes', 'pentecost'), ('memoriam venerantes in primis', 'common')]
def comm_kind(t):
    n = norm(t)
    for k, v in COMM_KEYS:
        if k in n: return v
    return 'none' if not n else 'other'
def hanc_kind(t):
    n = norm(t)
    if not n: return 'none'
    return 'baptism' if 'regenerare dignatus' in n else 'common'

def do_tag(date, a):
    # The app shows the third Christmas Mass and the evening Mass of Holy Thursday.
    if date[5:] == '12-25':
        return date + '@3'
    if ((a.get('proper') or {}).get('slug') or '').startswith('quad6-4'):
        return date + '@2'
    return date

if __name__ == '__main__':
    ap = argparse.ArgumentParser()
    ap.add_argument('--do', required=True)
    ap.add_argument('--app', required=True)
    ap.add_argument('--summary', action='store_true')
    args = ap.parse_args()
    out = collections.defaultdict(list)
    for f in sorted(glob.glob(f'{args.app}/*.json')):
        a = json.load(open(f)); date = a['date']
        dofile = os.path.join(args.do, do_tag(date, a) + '.json')
        if not os.path.exists(dofile): continue
        dd = json.load(open(dofile)); D = do_feat(dd); A = app_feat(a)
        name = (a['ordo'] or {}).get('name')
        tag = f"{date} {['Sun','Mon','Tue','Wed','Thu','Fri','Sat'][__import__('datetime').date.fromisoformat(date).isoweekday()%7]} {name} [{(a['proper'] or {}).get('slug')}]"
        if D.get('special'):
            out['special'].append(tag); continue
        for k in ('psalm42', 'versiculi', 'aufer', 'introit_gp', 'gloria', 'credo', 'lavabo_gp', 'agnus_req', 'qui_dixisti', 'dismissal', 'blessing', 'leonine'):
            if D[k] != A[k]: out[k].append(f"{tag}: DO={D[k]} app={A[k]}")
        dp = PREF.get((D['preface'] or '').replace('J', 'I').replace('j', 'i')) or PREF.get(D['preface'], D['preface'])
        if dp != A['preface']: out['preface'].append(f"{tag}: DO={D['preface']} app={A['preface']}")
        if comm_kind(D['communicantes']) != comm_kind(A['communicantes']):
            out['communicantes'].append(f"{tag}: DO={comm_kind(D['communicantes'])} app={comm_kind(A['communicantes'])}")
        if hanc_kind(D['hanc']) != hanc_kind(A['hanc']):
            out['hanc'].append(f"{tag}: DO={hanc_kind(D['hanc'])} app={hanc_kind(A['hanc'])}")
        for part, x, y in zip(('collect', 'secret', 'postcommunion'), do_said(dd), app_said(a)):
            if len(x) != len(y):
                out['second_prayers_number'].append(f"{tag} {part}: DO={[t[:45] for t, _ in x]} app={[t[:45] for t, _ in y]}"); continue
            for (t, e), (u, f) in zip(x[1:], y[1:]):
                if sim(t, u) < 0.97: out['second_prayers_text'].append(f"{tag} {part}:\n      DO : {t[:170]}\n      app: {u[:170]}")
            # "vel": the prayer and the one that may take its place both get the ending in the app.
            if len(y) > 2 and any('  ·  ' in it.get('label', '') and it['label'].startswith('vel ') for it in a['full']): y[-2][1] = x[-2][1]
            if [e for _, e in x] != [f for _, f in y]:
                out['second_prayers_endings'].append(f"{tag} {part}: DO={[e for _, e in x]} app={[f for _, f in y]}")
        if D['ember_lessons'] != A['lessons']:
            out['ember'].append(f"{tag}: DO has {D['ember_lessons']} lesson(s) before the Epistle; app {A['lessons']}")
        if bool(D['super_populum']) != bool(A['super_populum']) or (D['super_populum'] and sim(D['super_populum'], A['super_populum']) < 0.8):
            out['super_populum'].append(f"{tag}: DO={D['super_populum'][:60]!r} app={A['super_populum'][:60]!r}")
        dlg = D['last_gospel'] or ''; alg = A['last_gospel'] or ''
        if bool(dlg) != bool(alg) or sim(D['last_gospel_text'][:80], A['last_gospel_text'][:80]) < 0.9:
            out['last_gospel'].append(f"{tag}: DO={D['last_gospel_text'][:60]!r} app={A['last_gospel_of']}: {A['last_gospel_text'][:60]!r}")
        # chant shape
        dshape = ('T' if D['tract'] else '') + ('S' if D['sequence'] else '') + ('A' if D['alleluia'] else '')
        ashape = ('T' if 'Tractus' in A['chant_labels'] else '') + ('S' if 'Sequéntia' in A['chant_labels'] else '') + ('A' if re.search(r'Allelú[ij]a', A['chant']) else '')
        if dshape.replace('T','') != ashape.replace('T',''):
            out['chant_shape'].append(f"{tag}: DO={dshape} app={ashape} labels={A['chant_labels']}")
        # text similarity
        dchant = ' '.join(x for x in D['chant'] if x not in ('Tractus', 'Sequentia') and not re.match(r'^(Ps\.? |[0-9]? ?[A-Z][a-z]+\.? \d)', x))
        for k, dv, av in (('introit', D['introit_text'], A['introit_text']), ('epistle', D['epistle_text'], A['epistle_text']),
                          ('gospel', D['gospel_text'], A['gospel_text']), ('offertory', D['offertory_text'], A['offertory_text']),
                          ('communion', D['communion_text'], A['communion_text']), ('chant', dchant, A['chant']),
                          *((k, x[0][0] if x else '', y[0][0] if y else '') for k, x, y in zip(('collect', 'secret', 'postcomm'), do_said(dd), app_said(a)))):
            s = sim(dv, av)
            if s < 0.80: out['text_' + k].append(f"{tag}: sim={s:.2f}\n      DO : {dv[:150]}\n      app: {av[:150]}")
    for k, v in out.items():
        print(f"===== {k} ({len(v)})")
        if not args.summary:
            for x in v: print('  ', x)
            print()
