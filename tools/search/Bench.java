package com.ab0x.adhkar;
import java.io.*; import java.nio.charset.StandardCharsets; import java.nio.file.*; import java.util.*; import java.util.regex.*;
class Bench {
    /** All matches as [start, end) ranges in the original text. */
    static List<int[]> find(String original, ArabicText.Folded[] forms, String query) {
        List<int[]> r = new ArrayList<>();
        String q = ArabicText.fold(query, false).text.trim();
        if (q.isEmpty()) return r;
        for (ArabicText.Folded f : forms) {
            for (int i = f.text.indexOf(q); i >= 0; i = f.text.indexOf(q, i + q.length())) {
                int s = f.at[i], last = i + q.length() - 1, e = f.at[last] + 1;
                while (e < original.length() && ArabicText.isMark(original.charAt(e))) e++;
                r.add(new int[]{s, e});
            }
            if (!r.isEmpty()) break;
        }
        return r;
    }

    static ArabicText.Folded[] forms(String s) { return new ArabicText.Folded[]{ArabicText.fold(s, false), ArabicText.fold(s, true)}; }

  static String f(String s){return ArabicText.fold(java.text.Normalizer.normalize(s,java.text.Normalizer.Form.NFKC),false).text;}
  static boolean ok(String title,String[] good){String t=f(title); for(int i=1;i<good.length;i++) if(t.contains(f(good[i])))return true; return false;}
  static List<Finder.Doc> docs(String file) throws Exception { List<Finder.Doc> l=new ArrayList<>(); for(String s:Files.readAllLines(Paths.get(file),StandardCharsets.UTF_8)){String[] t=s.split("\t",-1); l.add(new Finder.Doc(java.text.Normalizer.normalize(t[0],java.text.Normalizer.Form.NFKC),t[1],t[2],t[3],t[4],t[5].equals("1"),null));} return l; }
  static Finder finder(String a) throws Exception { return new Finder(new FileInputStream(a+"/search.bin"),new FileInputStream(a+"/topics.txt")); }
  public static void main(String[] v) throws Exception { PrintStream o=new PrintStream(System.out,true,"UTF-8"); boolean show=v.length>1; List<Finder.Doc> D=docs("corpus.tsv"); Finder F=finder(v[0]); long t0=System.nanoTime(); for(Finder.Doc d:D)F.add(d); long t1=System.nanoTime();
    int n=0; double[] neu=new double[4], old=new double[4]; int none=0,onone=0; StringBuilder bad=new StringBuilder(); double qt=0;
    for(String s:Files.readAllLines(Paths.get(System.getProperty("q","queries.tsv")),StandardCharsets.UTF_8)){String[] g=s.split("\\|"); n++; long a=System.nanoTime(); List<Finder.Hit> h=F.find(g[0]); qt+=System.nanoTime()-a; int r=0; for(int i=0;i<h.size();i++)if(ok(h.get(i).doc.title,g)){r=i+1;break;} add(neu,r); if(h.isEmpty())none++;
      // the search being replaced: page order, plain substring in text, or in the chapter title for its first page
      String q=f(g[0]).trim(); int k=0,rr=0; for(Finder.Doc d:D){String b=d.body+"\n"+d.notes; if(find(b,forms(b),g[0]).isEmpty()&&!(f(d.title).contains(q)&&d.first))continue; k++; if(rr==0&&ok(d.title,g))rr=k;} add(old,rr); if(k==0)onone++;
      if(r!=1){bad.append(g[0]+" → "+(r==0?"✗":r)+"  ["); for(int i=0;i<Math.min(4,h.size());i++)bad.append((h.get(i).direct?"":"~")+h.get(i).doc.title+String.format(Locale.US," %.1f",h.get(i).score)+" / "); bad.append("]\n");}
    }
    if(show)o.print(bad); o.printf("index %d ms, %d words, query %.1f ms%n",(t1-t0)/1000000,F.size(),qt/n/1e6); p(o,"old",old,n,onone); p(o,"new",neu,n,none); }
  static void add(double[] a,int r){if(r==1)a[0]++; if(r>=1&&r<=3)a[1]++; if(r>=1&&r<=10)a[2]++; if(r>0)a[3]+=1./r;}
  static void p(PrintStream o,String s,double[] a,int n,int none){o.printf(Locale.US,"%s: first %.0f%%  top3 %.0f%%  top10 %.0f%%  MRR %.2f  empty %d/%d%n",s,100*a[0]/n,100*a[1]/n,100*a[2]/n,a[3]/n,none,n);}
}
