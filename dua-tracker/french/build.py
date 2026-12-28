"""Makes data/FrenchData.kt. Published French is checked, letter by letter, against the downloaded source.
Needs the sources in SRC: hits.json (HadeethEnc, from search.py), book.txt, jardins1.txt, citadelle.txt, quran_fr.json."""
import json, re, sys
import duas as T
SRC = sys.argv[1]; DATA = '../app/src/main/java/com/dailydua/tracker/data/'
letters = lambda s: re.sub(r'[^a-zà-ÿœḥṭẓḍ]', '', s.lower())
hits = json.load(open(SRC+'/hits.json'))
corpus = {'H': letters(' '.join(x['fr'] for c in hits.values() for x in c if x['fr'])), 'I': letters(open(SRC+'/book.txt').read()),
          'J': letters(open(SRC+'/jardins1.txt').read()), 'C': letters(open(SRC+'/citadelle.txt').read()),
          'A': letters(open(SRC+'/atfal.txt').read()), 'S': letters(open(SRC+'/sunan.txt').read()), 'W': letters(open(SRC+'/islamweb.txt').read()), 'D': letters(open(SRC+'/albani.txt').read())}
NAME = {'H': 'HadeethEnc.com', 'I': 'Les Invocations quotidiennes, IslamHouse', 'J': 'Les jardins des vertueux, Rachid Maach', 'C': 'La citadelle du musulman, IslamHouse', 'Q': 'Muhammad Hamidullah',
        'A': 'Ce que les enfants musulmans ne doivent pas ignorer, IslamHouse', 'S': '1000 sunnas dans la journée et la nuit, IslamHouse', 'W': 'IslamWeb.net', 'D': 'Sahîh al-Adhkâr d’Al-Albani, Dar Al Athar'}
quran = {c['id']: {v['id']: v['translation'].strip() for v in c['verses']} for c in json.load(open(SRC+'/quran_fr.json'))}
def verses(ref):
    out = []
    for r in ref.split():
        s, a = r.split(':'); a, _, b = a.partition('-')
        out.append(' '.join(quran[int(s)][i] for i in range(int(a), int(b or a)+1)))
    return '\n\n'.join(out)
bad = []
def check(k, t, who):
    if letters(t) not in corpus[k]: bad.append((who, k, t[:90]))
q = lambda s: '"' + s.replace('\\', '\\\\').replace('"', '\\"').replace('$', '\\$').replace('\n', '\\n') + '"'
src = ''.join(open(DATA+f).read() for f in ('Dua.kt', 'MoreDuas.kt', 'LifeDuas.kt', 'Adhkar.kt'))
ids = re.findall(r'\bid = "([^"]+)"', src); en = {m[1]: m[0] for m in re.finditer(r'\bDua\(\s*id = "([^"]+)".*?(?=\bDua\(\s*id|\Z)', src, re.S)}
want = set(en) | {'tasbih'}
for i in want ^ (set(T.D) | set(T.L)): bad.append((i, 'missing or extra', ''))
o = ['package com.dailydua.tracker.data\n', '/** French texts. Made by french/build.py from the published translations named in each note. Change the script, not this file. */',
     'internal class FrDua(val title: String, val tag: String?, val translation: String, val source: String)\n', 'internal object FrenchData {', '    val duas: Map<String, FrDua> = mapOf(']
for i, (title, tag, k, text, note) in T.D.items():
    if k == 'Q':
        ref = text
        if not ref:
            r = re.search(r'source = "Quran (\d+:[\d-]+)', en[i])[1]; ref = r; note = f'Coran {r}.'
        fr = verses(ref)
    elif k is None:
        fr = ''; note += ' Nous n’avons pas encore trouvé de traduction française publiée pour cette invocation.'
    else:
        parts = [text] if isinstance(text, str) else text
        for p in parts:
            if letters(p) and not re.fullmatch(r'\s*(Matin|Soir) : ', p): check(k, p, i)
        fr = ''.join(parts)
        if fr[-1].isalpha(): fr += '.'
    if k: note += f' Traduction : {NAME[k]}.'
    o.append(f'        {q(i)} to FrDua({q(title)}, {q(tag) if tag else "null"}, {q(fr)}, {q(note.strip())}),')
for i, (title, tag, note) in T.L.items(): o.append(f'        {q(i)} to FrDua({q(title)}, {q(tag)}, "", {q(note)}),')
o += ['    )\n', '    val categories: Map<String, String> = mapOf('] + [f'        {q(a)} to {q(b)},' for a, b in T.CAT.items()] + ['    )\n']
SUR = {'waqiah': ('WaqiahData', 56), 'mulk': ('MulkData', 67), 'kahf': ('KahfData', 18), 'yasin': ('YasinData', 36), 'rahman': ('RahmanData', 55), 'dhuha': ('DhuhaData', 93), 'ikhlas': ('IkhlasData', 112), 'nas': ('NasData', 114), 'fatihah': ('FatihahData', 1), 'baqarah-end': ('BaqarahEndData', 2), 'kafirun': ('KafirunData', 109), 'falaq': ('FalaqData', 113)}
lines = {}
eng = lambda f: [m.replace('\\"', '"') for m in re.findall(r'DuaLine\(\d+L, "(?:[^"\\]|\\.)*", "((?:[^"\\]|\\.)*)"', open(DATA+f+'.kt').read())]
for i, (f, s) in SUR.items():
    out = []; seen = set()
    for e in eng(f):
        m = re.match(r'(\d+)\. ', e)
        if m: n = int(m[1]); seen.add(n); out.append(f'{n}. {quran[s][n]}')
        elif e.startswith('In the name'): out.append(quran[1][1])
        elif e.startswith('I seek'): out.append('Je cherche refuge auprès d’Allah contre Satan le banni.')
        elif e.startswith('Allah, the Almighty, has'): out.append('Allah le Très Grand a dit la vérité.')
        elif e.startswith('Ameen'): out.append('Âmîn.')
        else: bad.append((i, 'line', e))
    if s != 2 and seen != set(quran[s]): bad.append((i, 'verses', sorted(set(quran[s])-seen)))
    lines[i] = out
for i, f in (('khatm', 'KhatmData'), ('qunoot', 'QunootData')):
    t = [l if l != '-' else '' for l in open(i+'.txt').read().split('\n')[:-1]]
    if len(t) != len(eng(f)): bad.append((i, 'length', ''))
    lines[i] = t
nm = eng('NamesData'); fr = ['Ô Toi qui es Allah, en dehors de qui il n’y a pas de divinité.']
for e, f in zip(nm[1:], T.NAMES): fr.append(e.split(' — ')[0] + ' — ' + f)
if len(nm) != len(fr): bad.append(('names', len(nm), len(fr)))
lines['names99'] = fr
jz = []
for h, parts in T.JANAZAH:
    s = ''
    for k, t in parts:
        if k == 'Q': t = verses(t)
        elif k: check(k, t, h)
        s += t
    jz.append(s if s[-1] in '.!)' else s + '.')
lines['janazah'] = jz
o.append('    val lines: Map<String, List<String>> by lazy {\n        mapOf(' + ', '.join(f'{q(i)} to {re.sub("[^a-z0-9]", "", i)}()' for i in lines) + ')\n    }\n')
o.append('    val janazahHeadings = listOf(' + ', '.join(q(h) for h, _ in T.JANAZAH) + ')\n')
o.append('    val mushaf: Map<String, FrSurah> = mapOf(')
for i, (n, m, w, b, note) in T.MUSHAF.items(): o.append(f'        {q(i)} to FrSurah({q(n)}, {q(m)}, {q(w)}, listOf({", ".join(q(x) for x in b)}), {q(note)}),')
o += ['    )\n']
for i, l in lines.items(): o.append(f'    private fun {re.sub("[^a-z0-9]", "", i)}() = listOf(\n' + ''.join(f'        {q(x)},\n' for x in l) + '    )\n')
o += ['}\n', 'internal class FrSurah(val name: String, val meaning: String, val whenToRead: String, val benefits: List<String>, val note: String)']
open(DATA+'FrenchData.kt', 'w').write('\n'.join(o) + '\n')
none = [i for i, v in T.D.items() if v[2] is None]
print('problems:', len(bad)); [print('  ', b) for b in bad]; print('no French yet:', len(none), none); print({k: sum(v[2] == k for v in T.D.values()) for k in 'HIJCASWDQ'})
