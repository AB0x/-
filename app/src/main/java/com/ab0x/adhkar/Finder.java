package com.ab0x.adhkar;

import java.io.BufferedReader;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Search by wording, by root and by meaning, offline. A typed word reaches a word of the book when they are the same, share
 * a root (أذان، مؤذن), belong to one topic (سيارة، دابة; see topics.txt), or are used in similar contexts according to a small
 * table of word vectors. Results are ranked, chapter titles first. Plain Java so it can be measured off the phone.
 */
final class Finder {
    /** One page to search. */
    static final class Doc {
        final String title, heading, book, body, notes;
        final boolean first;
        final Object tag;
        private int[] titleLex, bookLex, bodyLex, notesLex;
        private String folded;

        Doc(String title, String heading, String book, String body, String notes, boolean first, Object tag) {
            this.title = title; this.heading = heading; this.book = book; this.body = body; this.notes = notes; this.first = first; this.tag = tag;
        }
    }

    static final class Hit {
        Doc doc;
        double score;
        /** Has the words themselves or their root, not only something close in meaning. */
        boolean direct;
        /** Has every word as typed: never left out, however common the word. */
        boolean exact;
    }

    /** A distinct written word. */
    private static final class Lex {
        int id;
        String fold, fold2, bare, root, root2;
        double second; // how likely the second root is, 0..1
        int vec = -1;
        boolean own; // the vector is for this very stem, not the whole root
    }

    private final Roots roots = new Roots();
    private final Map<String, Integer> vecAt = new HashMap<>();
    private byte[] vecs = new byte[0];
    private float[] norm = new float[0];
    private int dims;

    private static final class Entry { String fold, bare, own, root, phrase; }
    private static final class Topic { final List<Entry> from = new ArrayList<>(), to = new ArrayList<>(); }
    private final List<Topic> topics = new ArrayList<>();

    private final Map<String, Lex> seen = new HashMap<>();
    private final List<Lex> lexicon = new ArrayList<>();
    private final List<Doc> docs = new ArrayList<>();
    private double averageLength = 1;

    /** Words that say "a dhikr about": they weigh little next to a real topic word. */
    private static final Set<String> SOFT = new HashSet<>(Arrays.asList(("دعاء دعا الدعاء ادعيه الادعيه ذكر الذكر اذكار الاذكار حديث الحديث احاديث الاحاديث فضل باب كتاب سنه السنه يقول يقال اقول نقول قول "
            + "اريد ابحث ابغي عايز كيف ماذا متي وقت عندما حين الرسول النبي نبي رسول سيدنا كلام كلمات خاص الخاص الخاصه لل بعد قبل عند عن في من ما اذا لما").split(" ")));

    Finder(InputStream model, InputStream topicList) throws IOException {
        try (DataInputStream d = new DataInputStream(new java.io.BufferedInputStream(model, 1 << 16))) {
            if (d.readInt() != 0x41444B31) throw new IOException("search model");
            roots.unseen = d.readFloat();
            for (double[] a : new double[][]{roots.conj, roots.prep, roots.person, roots.pattern, roots.infl, roots.encl, roots.fix}) for (int i = 0; i < a.length; i++) a[i] = d.readFloat();
            for (int n = d.readInt(); n > 0; n--) roots.root.put(d.readUTF(), (double) d.readFloat());
            dims = d.readInt();
            int n = d.readInt();
            vecs = new byte[n * dims];
            norm = new float[n];
            for (int i = 0; i < n; i++) {
                vecAt.put(d.readUTF(), i);
                d.readFully(vecs, i * dims, dims);
                double s = 0;
                for (int k = 0; k < dims; k++) s += vecs[i * dims + k] * vecs[i * dims + k];
                norm[i] = (float) Math.sqrt(s) + 1e-6f;
            }
        }
        BufferedReader r = new BufferedReader(new InputStreamReader(topicList, StandardCharsets.UTF_8));
        for (String l; (l = r.readLine()) != null; ) {
            l = l.trim();
            if (l.isEmpty() || l.startsWith("#")) continue;
            Topic t = new Topic();
            int gt = l.indexOf('>');
            for (String w : (gt < 0 ? l : l.substring(0, gt)).trim().split("\\s+")) t.from.add(entry(w));
            if (gt < 0) t.to.addAll(t.from);
            else for (String w : l.substring(gt + 1).trim().split("\\s+")) t.to.add(entry(w));
            topics.add(t);
        }
    }

    private Entry entry(String w) {
        Entry e = new Entry();
        if (w.contains("_")) {
            e.phrase = ArabicText.fold(w.replace('_', ' '), false).text;
            return e;
        }
        boolean any = w.endsWith("*");
        Lex x = analyse(any ? w.substring(0, w.length() - 1) : w);
        e.fold = x.fold;
        e.bare = x.bare;
        e.own = x.root;
        e.root = any ? x.root : null;
        return e;
    }

    // ---- words ----

    private static boolean letter(char c) { return c >= 'ء' && c <= 'ي' || c == 'ٱ' || ArabicText.isMark(c) && c != 'ـ' || c == 'ـ' || c >= '0' && c <= '9' || c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '٠' && c <= '٩'; }

    interface Each { void word(int start, int end); }

    static void words(String s, Each e) {
        int b = -1;
        for (int i = 0; i <= s.length(); i++) {
            boolean in = i < s.length() && letter(s.charAt(i)) && s.charAt(i) != '\u200F' && s.charAt(i) != '\u200E';
            if (in && b < 0) b = i;
            else if (!in && b >= 0) {
                e.word(b, i);
                b = -1;
            }
        }
    }

    private Lex analyse(String raw) {
        Lex x = new Lex();
        x.fold = ArabicText.fold(raw, false).text;
        x.fold2 = raw.indexOf('\u0670') >= 0 ? ArabicText.fold(raw, true).text : x.fold;
        List<Roots.Reading> r = x.fold.length() < 2 ? new ArrayList<>() : roots.read(raw.indexOf('\u0670') >= 0 ? x.fold2 : raw, 2);
        if (r.isEmpty()) {
            x.bare = x.fold;
            return x;
        }
        Roots.Reading a = r.get(0);
        x.root = a.root;
        x.bare = ArabicText.fold(a.stem, false).text;
        if (r.size() > 1) {
            double gap = a.score - r.get(1).score;
            if (gap < 4) {
                x.root2 = r.get(1).root;
                x.second = 1 / (1 + Math.exp(gap / 2)) * 1.4;
            }
        }
        Integer v = vecAt.get(x.root + "|" + x.bare);
        x.own = v != null;
        if (v == null) v = vecAt.get(x.root);
        if (v != null) x.vec = v;
        return x;
    }

    private Lex lex(String raw) {
        Lex x = seen.get(raw);
        if (x == null) {
            x = analyse(raw);
            x.id = lexicon.size();
            lexicon.add(x);
            seen.put(raw, x);
        }
        return x;
    }

    private int[] lexes(String s) {
        List<Integer> l = new ArrayList<>();
        words(s, (b, e) -> {
            Lex x = lex(s.substring(b, e));
            if (!Roots.stop(x.fold)) l.add(x.id);
        });
        int[] r = new int[l.size()];
        for (int i = 0; i < r.length; i++) r[i] = l.get(i);
        return r;
    }

    void add(Doc d) {
        d.titleLex = lexes(d.heading.isEmpty() || d.heading.equals(d.title) ? d.title : d.title + " " + d.heading);
        d.bookLex = lexes(d.book);
        d.bodyLex = lexes(d.body);
        d.notesLex = lexes(d.notes);
        d.folded = ArabicText.fold(d.title + " | " + d.body, false).text;
        averageLength = (averageLength * docs.size() + d.bodyLex.length) / (docs.size() + 1);
        docs.add(d);
    }

    private double similar(int a, int b) {
        int s = 0;
        for (int k = 0, i = a * dims, j = b * dims; k < dims; k++) s += vecs[i + k] * vecs[j + k];
        return s / (norm[a] * norm[b]);
    }

    // ---- matching one typed word ----

    private static final double SAME = 1, STEM = .95, TOPIC = .74, DIRECT = .5;

    private final class Asked {
        Lex x;
        float[] match; // by lexicon id
        boolean[] near; // reached through meaning only
        final List<String> phrases = new ArrayList<>();
        double idf;
        boolean soft;
    }

    private static boolean same(Entry e, Lex x) {
        if (e.phrase != null) return false;
        return e.fold.equals(x.fold) || e.bare.equals(x.bare) && (e.bare.length() > 2 || e.own != null && e.own.equals(x.root)) || e.root != null && (e.root.equals(x.root) || e.root.equals(x.root2) && x.second > .5);
    }

    private Asked ask(String raw, String all) {
        Asked q = new Asked();
        Lex x = q.x = analyse(raw);
        q.soft = SOFT.contains(x.fold);
        q.match = new float[lexicon.size()];
        q.near = new boolean[lexicon.size()];
        List<Entry> to = new ArrayList<>();
        for (Topic t : topics) for (Entry e : t.from) if (e.phrase != null ? all.contains(e.phrase) && e.phrase.contains(x.fold) : same(e, x)) {
            to.addAll(t.to);
            break;
        }
        for (Entry e : to) if (e.phrase != null) q.phrases.add(e.phrase);
        boolean found = false;
        for (Lex y : lexicon) {
            if (Roots.stop(y.fold) && !y.fold.equals(x.fold)) continue;
            double m = wording(x, y);
            if (m >= .8) found = true;
            double r = root(x, y);
            m = Math.max(m, r);
            boolean near = false;
            if (m < TOPIC) for (Entry e : to) if (same(e, y)) {
                near = m < DIRECT;
                m = TOPIC;
                break;
            }
            if (m < .5 && x.vec >= 0 && y.vec >= 0 && x.root != null && !x.root.equals(y.root) && !q.soft) {
                double s = similar(x.vec, y.vec);
                if (s > .66) {
                    double k = .5 * (s - .5) / .45;
                    if (k > m) {
                        m = k;
                        near = true;
                    }
                }
            }
            q.match[y.id] = (float) m;
            q.near[y.id] = near;
        }
        if (!found && x.fold.length() >= 4 && to.isEmpty()) for (Lex y : lexicon) { // a slip of the finger
            if (q.match[y.id] < .6 && (oneOff(x.fold, y.fold) || oneOff(x.bare, y.bare) && x.bare.length() >= 4)) {
                q.match[y.id] = .6f;
                q.near[y.id] = false;
            }
        }
        return q;
    }

    private static double wording(Lex x, Lex y) {
        String q = x.fold;
        if (q.equals(y.fold) || q.equals(y.fold2)) return SAME;
        if (x.bare.length() > 1 && x.bare.equals(y.bare) && (x.root == null || x.root.equals(y.root))) return STEM;
        if (q.length() < 2) return 0;
        if (y.fold.startsWith(q) || y.bare.startsWith(q) || y.fold2.startsWith(q)) return q.length() >= 4 ? .85 : q.length() == 3 ? .7 : .52;
        if (q.length() >= 3 && (y.fold.contains(q) || y.fold2.contains(q))) return q.length() >= 5 ? .8 : q.length() == 4 ? .6 : .3;
        return 0;
    }

    private double root(Lex x, Lex y) {
        if (x.root == null || y.root == null) return 0;
        double k = x.root.equals(y.root) ? 1 : x.root.equals(y.root2) ? y.second : y.root.equals(x.root2) ? x.second : 0;
        if (k < .25) return 0;
        double close = .8;
        // one root may carry far meanings (أذان، إذن، استئذان): usage tells them apart
        if (x.own && y.own && x.vec >= 0 && y.vec >= 0) close = Math.max(.2, Math.min(1, (similar(x.vec, y.vec) - .3) / .5));
        return .8 * Math.min(1, k) * close;
    }

    private static boolean oneOff(String a, String b) {
        if (Math.abs(a.length() - b.length()) > 1 || a.charAt(0) != b.charAt(0) && a.length() < 5) return false;
        int i = 0, j = 0, miss = 0;
        while (i < a.length() && j < b.length()) {
            if (a.charAt(i) == b.charAt(j)) { i++; j++; continue; }
            if (++miss > 1) return false;
            if (i + 1 < a.length() && j + 1 < b.length() && a.charAt(i) == b.charAt(j + 1) && a.charAt(i + 1) == b.charAt(j)) { i += 2; j += 2; } // swapped
            else if (a.length() > b.length()) i++;
            else if (a.length() < b.length()) j++;
            else { i++; j++; }
        }
        return miss + (a.length() - i) + (b.length() - j) <= 1;
    }

    private String lastQuery;
    private List<Asked> lastAsked;

    /** The same query is asked again for every result it highlights, so the last one is kept. */
    private synchronized List<Asked> parse(String query) {
        if (!query.equals(lastQuery)) {
            lastAsked = parseNew(query);
            lastQuery = query;
        }
        return lastAsked;
    }

    private List<Asked> parseNew(String query) {
        List<Asked> l = new ArrayList<>();
        String all = ArabicText.fold(query, false).text.trim();
        List<String> ws = new ArrayList<>();
        words(query, (b, e) -> ws.add(query.substring(b, e)));
        boolean only = true;
        for (String w : ws) if (!Roots.stop(ArabicText.fold(w, false).text)) only = false;
        for (String w : ws) if (only && ArabicText.fold(w, false).text.length() > 1 || !Roots.stop(ArabicText.fold(w, false).text)) l.add(ask(w, all));
        boolean real = false;
        for (Asked q : l) real |= !q.soft;
        if (!real) for (Asked q : l) q.soft = false;
        return l;
    }

    private static double best(int[] lex, Asked q, boolean near) {
        double m = 0;
        for (int i : lex) if (near || !q.near[i]) m = Math.max(m, q.match[i]);
        return m;
    }

    List<Hit> find(String query) {
        List<Asked> qs = parse(query);
        List<Hit> out = new ArrayList<>();
        if (qs.isEmpty()) return out;
        for (Asked q : qs) {
            if (q.idf > 0) continue;
            int df = 0;
            for (Doc d : docs) if (best(d.titleLex, q, false) >= .7 || best(d.bodyLex, q, false) >= .7) df++;
            q.idf = Math.log(1 + docs.size() / (1.0 + df)) * (q.soft ? .15 : 1);
        }
        String all = ArabicText.fold(query, false).text.trim();
        for (Doc d : docs) {
            double sum = 0, have = 0, want = 0;
            boolean direct = true, exact = true;
            for (Asked q : qs) {
                double t = best(d.titleLex, q, true), b = best(d.bodyLex, q, true), n = best(d.notesLex, q, false), k = best(d.bookLex, q, true);
                for (String p : q.phrases) if (d.folded.contains(p)) b = Math.max(b, TOPIC + .05);
                double often = 0;
                for (int i : d.bodyLex) if (q.match[i] >= .6) often += q.match[i];
                double len = 1 + .12 * (d.bodyLex.length / averageLength - 1);
                double s = 3 * t * t * (d.first ? 1 : .8) + b * b * (1 + .22 * Math.log(1 + often)) / Math.max(.8, len) + .25 * n * n + .5 * k * k;
                double m = Math.max(Math.max(t, b), Math.max(n, k * .9));
                sum += q.idf * s;
                want += q.idf;
                have += q.idf * Math.min(1, m / .7);
                if (!q.soft && Math.max(Math.max(t, b), n) < .84) exact = false;
                if (!q.soft && Math.max(Math.max(best(d.titleLex, q, false), best(d.bodyLex, q, false)), n) < DIRECT) direct = false;
            }
            if (have <= 0 || sum <= 0) continue;
            double cover = have / want, score = sum * Math.pow(.15 + .85 * cover, 2);
            if (qs.size() > 1 && d.folded.contains(all)) score *= 1.6;
            Hit h = new Hit();
            h.doc = d;
            h.score = score;
            h.direct = direct;
            h.exact = exact;
            out.add(h);
        }
        Collections.sort(out, (a, b) -> Double.compare(b.score, a.score));
        return trim(out);
    }

    /** Keeps the tail out: weak matches of a common root, and distant meanings. */
    private static List<Hit> trim(List<Hit> l) {
        double top = 0;
        for (Hit h : l) top = Math.max(top, h.score);
        List<Hit> r = new ArrayList<>();
        int near = 0;
        for (Hit h : l) {
            if (!h.exact && (h.direct ? h.score < Math.max(.5, top * .05) : h.score < Math.max(1, top * .16) || near >= 15)) continue;
            if (!h.direct) near++;
            r.add(h);
        }
        return r;
    }

    /** Ranges of the words in a text that answer the query, for highlighting. */
    List<int[]> marks(String text, String query) {
        List<Asked> qs = parse(query);
        List<int[]> r = new ArrayList<>();
        words(text, (b, e) -> {
            Lex x = seen.get(text.substring(b, e));
            if (x == null) return;
            for (Asked q : qs) if ((!q.soft || qs.size() == 1) && x.id < q.match.length && q.match[x.id] >= (q.near[x.id] ? .42 : .45)) {
                r.add(new int[]{b, e});
                return;
            }
        });
        return r;
    }

    int size() { return lexicon.size(); }
}
