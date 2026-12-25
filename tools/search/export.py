import struct,numpy as np
m={}; roots=[]
for l in open('model.txt',encoding='utf-8'):
    t=l.split()
    if t[0]=='R': roots.append((t[1],float(t[2])))
    else: m[t[0]]=[float(x) for x in t[1:]]
z=np.load('vec.npz'); X=z['X']; R=list(z['rows']); f=z['f']; ix={r:i for i,r in enumerate(R)}
keep=[i for i,r in enumerate(R) if ('|' not in r and f[i]>=8) or ('|' in r and f[i]>=15 and r.split('|')[0] in ix and X[i]@X[ix[r.split('|')[0]]]<.75)]
fold=lambda s:s.translate(str.maketrans('أإآٱىؤئة','اااايويه'))
def utf(s): b=s.encode('utf-8'); return struct.pack('>H',len(b))+b
o=struct.pack('>If',0x41444B31,m['U'][0])
for k in 'CPSTIEF': o+=struct.pack(f'>{len(m[k])}f',*m[k])
o+=struct.pack('>i',len(roots))+b''.join(utf(r)+struct.pack('>f',p) for r,p in roots)
D=X.shape[1]; o+=struct.pack('>ii',D,len(keep))
for i in keep:
    v=X[i]; q=np.clip(np.round(v/np.abs(v).max()*127),-127,127).astype('i1'); o+=utf(fold(R[i]) if 0 else R[i])+q.tobytes()
open('/home/claude/-/app/src/main/assets/search.bin','wb').write(o); print(len(roots),'roots',len(keep),'vectors',len(o)//1024,'KB')
