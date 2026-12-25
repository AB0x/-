import re,collections,numpy as np,scipy.sparse as sp,sys
from scipy.sparse.linalg import svds
D=int(sys.argv[1]) if len(sys.argv)>1 else 64
ar=[l.split() for l in open('ar.tok',encoding='utf-8')]; en=open('en.txt',encoding='utf-8').read().split('\n')
SW=set('the a an of and to in that he was i it is on for his with him said as be had they not who you have by from this then me my at when we her were them one are or their she but us if what narrated allah messenger peace upon prophet pbuh which there your would will so did should out up do our no been has any may about s abu ibn bin all after other into some came apostle hadith same through chain reported authority saying say says transmitted another version o ye thou thy unto shall lord'.split())
def st(w):
    for s in ('ings','ing','edly','ed','es','s','ly'):
        if w.endswith(s) and len(w)-len(s)>=3: w=w[:-len(s)]; break
    return w
def ew(t): return [st(w) for w in re.findall('[a-z]+',t.lower()) if w not in SW and len(w)>2]
rf=collections.Counter(); sf=collections.Counter()
for d in ar:
    for t in d: r,s=t.split('|'); rf[r]+=1; sf[t]+=1
rows=[r for r,c in rf.items() if c>=6]+[t for t,c in sf.items() if c>=8]; ri={r:i for i,r in enumerate(rows)}
cr=[r for r,c in rf.items() if c>=12]; ci={r:i for i,r in enumerate(cr)}
ef=collections.Counter(w for l in en for w in set(ew(l.replace('\t',' ')))); ecol=[w for w,c in ef.items() if 10<=c<=7000]; ei={w:i for i,w in enumerate(ecol)}
from array import array
I=array('i');J=array('i');V=array('f');I2=array('i');J2=array('i');V2=array('f')
N=len(rows); M1=sp.csr_matrix((N,len(cr)),dtype='f4'); M2=sp.csr_matrix((N,len(ecol)),dtype='f4')
def flush():
    global I,J,V,I2,J2,V2,M1,M2
    M1=M1+sp.csr_matrix((np.frombuffer(V,'f4'),(np.frombuffer(I,'i4'),np.frombuffer(J,'i4'))),shape=M1.shape); M2=M2+sp.csr_matrix((np.frombuffer(V2,'f4'),(np.frombuffer(I2,'i4'),np.frombuffer(J2,'i4'))),shape=M2.shape)
    I=array('i');J=array('i');V=array('f');I2=array('i');J2=array('i');V2=array('f')
for num,(d,e) in enumerate(zip(ar,en)):
    if num%2000==1999: flush()
    toks=[t.split('|') for t in d]; keys=[(ri.get(r),ri.get(r+'|'+s),ci.get(r)) for r,s in toks]; n=len(keys)
    for i,(a,b,_) in enumerate(keys):
        for j in range(max(0,i-6),min(n,i+7)):
            c=keys[j][2]
            if j==i or c is None or c==keys[i][2]: continue
            w=1/abs(i-j)**.5
            if a is not None: I.append(a);J.append(c);V.append(w)
            if b is not None: I.append(b);J.append(c);V.append(w)
    body,_,sec=e.partition('\t'); E=collections.Counter(ew(body)); 
    for w in ew(sec): E[w]+=2
    if not E: continue
    u=[(ei[w],min(c,3)) for w,c in E.items() if w in ei]; z=1/(len(u)+5)**.5/(n+5)**.5*10
    for a in {x for k in keys for x in k[:2] if x is not None}:
        for c,f in u: I2.append(a);J2.append(c);V2.append(f*z)
flush()
print(N,'rows',M1.nnz,M2.nnz)
def ppmi(M,shift=0.0,a=.75):
    M=M.tocoo(); r=np.asarray(M.sum(1)).ravel(); c=np.asarray(M.sum(0)).ravel(); cs=c**a; cs=cs/cs.sum(); v=np.log(M.data/(r[M.row]*cs[M.col]+1e-12))-shift
    # discount thin evidence
    v=v*(M.data/(M.data+0.6)); k=v>0; return sp.csr_matrix((v[k],(M.row[k],M.col[k])),shape=M.shape)
def rn(M): n=np.sqrt(np.asarray(M.multiply(M).sum(1)).ravel())+1e-9; return sp.diags(1/n)@M
P=sp.hstack([rn(ppmi(M1))*.7,rn(ppmi(M2))]).tocsr()
w=np.sqrt(np.log(1+np.array([rf.get(r,0) or sf.get(r,0) for r in rows]))); U,S,_=svds((sp.diags(w.astype('f4'))@P).astype('f4'),k=D,random_state=1); o=np.argsort(-S); U=U[:,o];S=S[o]
X=U*S**.5/w[:,None]; X=X-0*X.mean(0); X/=np.linalg.norm(X,axis=1,keepdims=True)+1e-9
np.savez('vec.npz',X=X.astype('f4'),rows=np.array(rows),f=np.array([rf.get(r,0) or sf.get(r,0) for r in rows]))
