import json,re,glob,collections,unicodedata
A=re.compile('[\u0621-\u065F\u0670\u0671\u06D6-\u06ED\u08D3-\u08FF]+'); M0=re.compile('[\u0610-\u061A\u0653-\u065F\u0670\u0640\u06D6-\u06ED\u08D3-\u08FF]'); M=re.compile('[\u0610-\u061A\u064B-\u065F\u0670\u0640\u06D6-\u06ED\u08D3-\u08FF]')
def canon(w):  # letters with one mark per letter kept: shadda, or a dummy fatha so the word counts as vowelled
    o=''
    w=M0.sub('',w)
    for m in re.finditer('([\u0621-\u064A\u0671])([\u064B-\u0652]*)',w): o+=m.group(1)+('\u0651' if '\u0651' in m.group(2) else '\u064E' if m.group(2) else '')
    # the shadda of a sun letter after the article says nothing about the root
    return re.sub('^((?:[وف]\u064E?)?(?:[بك]\u064E?)?ال)([\u0621-\u064A])\u0651',lambda m:m.group(1)+m.group(2)+'\u064E',o)
c=collections.Counter()
for f in sorted(glob.glob('hadith/editions/ara-*.json')):
    for h in json.load(open(f))['hadiths']:
        for w in A.findall(h['text']): c[canon(w).replace('\u0671','ا')]+=1
q=json.load(open('q.json')) if 0 else None
for v in json.load(open('../src/q2/api/editions/ara-quransimple.json'))['quran']:
    for w in A.findall(v['text']): c[canon(w).replace('\u0671','ا')]+=1
with open('words.tsv','w') as o:
    for w,n in c.most_common():
        if n>=2 and len(w)>1: o.write(f'{w}\t{n}\n')
print(len(c),sum(c.values()),sum(n>=2 for n in c.values()))
# gold roots from the Quranic morphology, for measuring only
gv=collections.Counter(); g=collections.Counter(); cur=None; seg=[]; root=None
def flush():
    if seg and root:
        w=M.sub('',re.sub('و\u0670','ا',''.join(seg)).replace('ى\u0670','ى').replace('\u0670','ا')).replace('\u0671','ا'); v=canon(re.sub('و\u0670','ا',''.join(seg)).replace('ى\u0670','ى').replace('\u0670','ا')).replace('\u0671','ا'); gv[(v,re.sub('[أإآؤئ]','ء',root).replace('ا','ء'))]+=1; g[(w,re.sub('[أإآؤئ]','ء',root).replace('ا','ء'))]+=1
for l in open('quran-morphology/quran-morphology.txt',encoding='utf-8'):
    p=l.rstrip('\n').split('\t')
    if len(p)<4: continue
    k=p[0].rsplit(':',1)[0]
    if k!=cur: flush(); cur=k; seg=[]; root=None
    seg.append(p[1]); m=re.search('ROOT:([^|]+)',p[3]); root=m.group(1) if m else root
flush()
with open('gold.tsv','w') as o:
    for (w,r),n in g.most_common(): o.write(f'{w}\t{r}\t{n}\n')
print(len(g),'gold')

with open('goldv.tsv','w') as o:
    for (w,r),n in gv.most_common(): o.write(f'{w}\t{r}\t{n}\n')
