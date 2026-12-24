"""Build the temporary Qur'an-only content. The ayat are copied by code from quran-json and must match a second
copy of the KFGQPC Hafs text (fawazahmed0/quran-api) or the build stops. No religious text is typed here.
usage: make_sample.py quran-json/quran.json ara-quranuthmanihaf.json out.json"""
import json, re, sys, unicodedata
MAP = {0x065E: 0x08F1, 0x0657: 0x08F0, 0x0656: 0x08F2}  # font-specific code points -> Unicode open tanween
norm = lambda t: re.sub('[\\s\u0640\u200f\ufeff]', '', unicodedata.normalize('NFC', t.translate(MAP)))
suras = json.load(open(sys.argv[1], encoding='utf-8'))
A = {(s['id'], v['id']): v['text'].translate(MAP).strip() for s in suras for v in s['verses']}
B = {(v['chapter'], v['verse']): v['text'] for v in json.load(open(sys.argv[2], encoding='utf-8'))['quran']}
assert len(A) == 6236 and all(norm(A[k]) == norm(B[k]) for k in A), 'sources differ'
NAME = {s['id']: s['name'] for s in suras}
D = lambda n: str(n).translate(str.maketrans('0123456789', '٠١٢٣٤٥٦٧٨٩'))
def ref(s, a, b): return f'[{NAME[s]}: {D(a)}]' if a == b else f'[{NAME[s]}: {D(a)}-{D(b)}]'
def ayat(s, a, b): return ' '.join(f'{A[s, i]} \u06dd{D(i)}' for i in range(a, b + 1))
def verse(s, a, b=None): b = b or a; return {'no': '', 'body': f'\ufd3f{ayat(s, a, b)}\ufd3e', 'notes': ref(s, a, b)}
def sura(s, step=10):
    n = max(i for c, i in A if c == s); pages = []
    for a in range(1, n + 1, step):
        b = min(n, a + step - 1); head = A[1, 1] + '\n' if a == 1 else ''
        pages.append({'no': '', 'body': head + ayat(s, a, b), 'notes': ref(s, a, b)})
    return pages
books = [
 ('سور وآيات', [('آية الكرسي', [verse(2, 255)]), ('خواتيم سورة البقرة', [verse(2, 285, 286)]), ('سورة الكافرون', sura(109)), ('سورة الإخلاص', sura(112)),
                ('سورة الفلق', sura(113)), ('سورة الناس', sura(114)), ('سورة الملك', sura(67))]),
 ('الذكر في القرآن', [('آيات في فضل الذكر', [verse(33, 35), verse(13, 28), verse(2, 152), verse(29, 45), verse(33, 41, 42), verse(3, 190, 191)])]),
 ('أدعية من القرآن', [('دعاء خير الدنيا والآخرة', [verse(2, 201)]), ('دعاء الثبات على الهدى', [verse(3, 8)]), ('دعاء إقامة الصلاة والمغفرة للوالدين', [verse(14, 40, 41)]),
                ('دعاء صلاح الأزواج والذرية', [verse(25, 74)]), ('دعاء زيادة العلم', [verse(20, 114)]), ('دعاء شكر النعمة', [verse(46, 15)]), ('دعاء يونس عليه السلام', [verse(21, 87)])]),
]
out = {'sample': True, 'source': 'القرآن الكريم، رواية حفص، الرسم العثماني', 'books': []}
ids = {}
for i, (bt, chs) in enumerate(books, 1):
    out['books'].append({'id': f'q{i}', 'title': bt, 'chapters': [{'id': f'q{i}c{j}', 'title': t, 'pages': p} for j, (t, p) in enumerate(chs, 1)]})
    ids.update({t: f'q{i}c{j}' for j, (t, _) in enumerate(chs, 1)})
out['shortcuts'] = [{'target': ids[t], 'title': t, 'icon': ic} for t, ic in [('آية الكرسي', 'shield'), ('سورة الملك', 'moon'), ('آيات في فضل الذكر', 'sun'), ('دعاء خير الدنيا والآخرة', 'dua')]]
json.dump(out, open(sys.argv[3], 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
print(sum(len(c['pages']) for b in out['books'] for c in b['chapters']), 'pages')
