package com.ab0x.adhkar;
import java.io.*; import java.nio.charset.StandardCharsets; import java.nio.file.*; import java.util.*;
/** Learns the likelihoods in Roots from a word list (word TAB count), by expectation-maximisation. */
class Learn {
    static double lse(double[] a){double m=-1e9;for(double x:a)m=Math.max(m,x);double s=0;for(double x:a)s+=Math.exp(x-m);return m+Math.log(s);}
    static void norm(double[] c,double[] into,double a){double s=0;for(double x:c)s+=x+a;for(int i=0;i<c.length;i++)into[i]=Math.log((c[i]+a)/s);}
    public static void main(String[] v) throws Exception {
        Roots m=new Roots(); List<String> ws=new ArrayList<>(); List<Double> n=new ArrayList<>();
        for(String l:Files.readAllLines(Paths.get(v[0]),StandardCharsets.UTF_8)){String[] t=l.split("\t"); if(Roots.stop(ArabicText.fold(t[0],false).text))continue; ws.add(t[0]); n.add(Math.log(1+Double.parseDouble(t[1])));}
        List<List<Roots.Reading>> R=new ArrayList<>(); long k=0; for(String w:ws){List<Roots.Reading> r=m.readings(w);R.add(r);k+=r.size();}
        System.err.println(ws.size()+" words, "+k+" readings");
        // start: plain pieces likelier than added ones
        Set<String> seed=new HashSet<>(Arrays.asList(new String(Files.readAllBytes(Paths.get("seed.txt")),StandardCharsets.UTF_8).trim().split("\\s+"))); double boost=Double.parseDouble(System.getProperty("b","6")),mul=Double.parseDouble(System.getProperty("m","3")); System.err.println("seed "+seed.size());
        double[][] P={m.conj,m.prep,m.person,m.pattern,m.infl,m.encl,m.fix}; for(double[] p:P)Arrays.fill(p,-2.5); m.conj[0]=m.prep[0]=m.person[0]=m.infl[0]=m.encl[0]=-0.5; m.conj[3]=-6; m.prep[1]=-1;
        for(int i=0;i<Roots.PATTERNS.length;i++){String p=Roots.PATTERNS[i]; m.pattern[i]=p.contains("4")?-7:p.contains("3")&&p.contains("1")?-3:-5;} m.pattern[0]=-1.5; Arrays.fill(m.fix,-3.5); m.fix[0]=-0.2; m.fix[3]=-1.6; m.fix[13]=-6; m.fix[12]=-5; m.fix[11]=-6;
        m.unseen=0;
        double lam=Double.parseDouble(System.getProperty("l","0.7")); double cap=Double.parseDouble(System.getProperty("c","4")); double alpha=Double.parseDouble(System.getProperty("a","0.02")), disc=Double.parseDouble(System.getProperty("d","0.6"));
        for(int it=0;it<30;it++){
            final int np=Roots.PATTERNS.length; Map<String,double[]> rc=new HashMap<>(); double[][] C=new double[7][]; for(int i=0;i<7;i++)C[i]=new double[P[i].length]; double ll=0,tot=0;
            for(int i=0;i<ws.size();i++){List<Roots.Reading> r=R.get(i); if(r.isEmpty())continue; double[] s=new double[r.size()]; for(int j=0;j<s.length;j++)s[j]=m.score(r.get(j)); double z=lse(s); double w=n.get(i); ll+=w*z; tot+=w;
                for(int j=0;j<s.length;j++){double p=w*Math.exp(s[j]-z); if(p<1e-6)continue; Roots.Reading q=r.get(j); rc.computeIfAbsent(q.root,x->new double[np*2])[q.pattern+(q.person>0?np:0)]+=p; C[0][q.conj]+=p;C[1][q.prep]+=p;C[2][q.person]+=p;C[3][q.pattern]+=p;C[4][q.infl]+=p;C[5][q.encl]+=p;C[6][q.fix]+=p;}}
            for(int i=0;i<7;i++)norm(C[i],P[i],1);
            m.root.clear(); double sum=0; for(String z:seed)rc.computeIfAbsent(z,x->new double[np*2]); for(double[] x:rc.values()){double t=0,mx=0;for(double y:x){double f=cap*Math.log1p(y/cap);t+=f;mx=Math.max(mx,f);}t-=lam*mx;x[0]=t;} for(Map.Entry<String,double[]> z:rc.entrySet()){double[] x=z.getValue(); if(seed.contains(z.getKey()))x[0]=x[0]*mul+boost+disc; sum+=x[0];} double S=sum+alpha*1e4; for(Map.Entry<String,double[]> e:rc.entrySet()){double c=e.getValue()[0]-disc; if(c>0.05)m.root.put(e.getKey(),Math.log((c+alpha)/S));} m.unseen=Math.log(alpha/S);
            if(it%5==4)System.err.println("it "+it+" ll "+ll/tot+" roots "+m.root.size());
        }
        try(PrintWriter o=new PrintWriter(new OutputStreamWriter(new FileOutputStream(v[1]),StandardCharsets.UTF_8))){
            o.println("U "+m.unseen); String[] nm={"C","P","S","T","I","E","F"}; for(int i=0;i<7;i++){StringBuilder b=new StringBuilder(nm[i]); for(double x:P[i])b.append(' ').append(String.format(Locale.US,"%.3f",x)); o.println(b);}
            List<Map.Entry<String,Double>> es=new ArrayList<>(m.root.entrySet()); es.sort((a,b)->Double.compare(b.getValue(),a.getValue())); for(Map.Entry<String,Double> e:es)o.println("R "+e.getKey()+" "+String.format(Locale.US,"%.3f",e.getValue()));
        }
    }
    static Roots load(String f) throws Exception { Roots m=new Roots(); for(String l:Files.readAllLines(Paths.get(f),StandardCharsets.UTF_8)){String[] t=l.split(" "); double[] d=null; switch(t[0]){case"U":m.unseen=Double.parseDouble(t[1]);break;case"C":d=m.conj;break;case"P":d=m.prep;break;case"S":d=m.person;break;case"T":d=m.pattern;break;case"I":d=m.infl;break;case"E":d=m.encl;break;case"F":d=m.fix;break;case"R":m.root.put(t[1],Double.parseDouble(t[2]));} if(d!=null)for(int i=0;i<d.length;i++)d[i]=Double.parseDouble(t[i+1]);} return m; }
}
class Eval { public static void main(String[] v) throws Exception { Roots m=Learn.load(v[0]); PrintStream o=new PrintStream(System.out,true,"UTF-8"); int n=0,a=0,b=0,c=0; double wn=0,wa=0; int shown=0;
    for(String l:Files.readAllLines(Paths.get(v[1]),StandardCharsets.UTF_8)){String[] t=l.split("\t"); double w=Double.parseDouble(t[2]); List<Roots.Reading> r=m.read(t[0],3); String g=t[1]; n++; wn+=w; boolean k1=r.size()>0&&same(r.get(0).root,g),k2=k1||r.size()>1&&same(r.get(1).root,g),k3=k2||r.size()>2&&same(r.get(2).root,g); if(k1){a++;wa+=w;} if(k2)b++; if(k3)c++; if(!k1&&w>=Double.parseDouble(v[2])&&shown++<Integer.parseInt(v[3]))o.print(t[0]+":"+g+">"+(r.isEmpty()?"-":r.get(0).root)+(r.size()>1?","+r.get(1).root:"")+"  ");}
    o.printf("%n%d words: top1 %.1f%%  top2 %.1f%%  top3 %.1f%%  weighted top1 %.1f%%%n",n,100.*a/n,100.*b/n,100.*c/n,100*wa/wn); }
    static boolean same(String a,String b){return a.replace('ي','و').equals(b.replace('ي','و'));} }
class Show { public static void main(String[] v) throws Exception { Roots m=Learn.load(v[0]); v=("x "+new String(Files.readAllBytes(Paths.get(v[1])),StandardCharsets.UTF_8).trim()).split("\\s+"); PrintStream o=new PrintStream(System.out,true,"UTF-8"); for(int i=1;i<v.length;i++){StringBuilder b=new StringBuilder(v[i]+": "); for(Roots.Reading r:m.read(v[i],3))b.append(r.root+"("+r.stem+" "+String.format(Locale.US,"%.1f",r.score)+") "); o.println(b);} } }
