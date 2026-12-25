import json,re
Q='/home/claude/src/q2/api/editions/'; docs=[]
sec={}
for b in ['bukhari','muslim','abudawud','tirmidhi','nasai','ibnmajah','malik','nawawi','qudsi']:
    a=json.load(open(f'hadith/editions/ara-{b}.json')); e=json.load(open(f'hadith/editions/eng-{b}.json'))
    en={h['hadithnumber']:h['text'] for h in e['hadiths']}; ms=a['metadata'].get('sections') or a['metadata'].get('section') or {}; me=e['metadata'].get('sections') or e['metadata'].get('section') or {}
    for h in a['hadiths']:
        s=me.get(str(h['reference']['book']),'')
        docs.append((h['text'],en.get(h['hadithnumber'],''),s))
q={(v['chapter'],v['verse']):v['text'] for v in json.load(open(Q+'ara-quransimple.json'))['quran']}
o=[{(v['chapter'],v['verse']):v['text'] for v in json.load(open(Q+n+'.json'))['quran']} for n in ('ara-kingfahadquranc','ara-jalaladdinalmah','eng-mohammedmarmadu','eng-yusufaliorig')]
for k,t in q.items(): docs.append((t+' . '+o[0].get(k,'')+' . '+o[1].get(k,''),o[2].get(k,'')+' '+o[3].get(k,''),''))
c=re.compile(r'\s+')
with open('ar.txt','w') as A, open('en.txt','w') as E:
    for a,e,s in docs: A.write(c.sub(' ',a)+'\n'); E.write(c.sub(' ',e)+'\t'+s+'\n')
print(len(docs)); import collections; print(collections.Counter(d[2] for d in docs).most_common(25))
