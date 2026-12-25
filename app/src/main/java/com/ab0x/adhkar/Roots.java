package com.ab0x.adhkar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Finds the root of an Arabic word: مؤذن and أذان both give ء ذ ن. A word is read as clitics + ending + pattern + root, and
 * the likeliest reading wins. The likelihoods were learned from open hadith collections (tools/search), so there is no word
 * list here and words never seen before are handled the same way. Plain Java, shared with the trainer.
 */
final class Roots {
    static final class Reading {
        String root, stem;
        double score;
        short conj, prep, person, pattern, infl, encl, fix;
    }

    static final String[] CONJ = {"", "و", "ف", "ء"}, PREP = {"", "ال", "ب", "ل", "ك", "س", "بال", "كال", "لل"}, PERSON = {"", "ي", "ت", "ن", "ا", "ء"};
    static final String[] INFL = {"", "ة", "ت", "ات", "ان", "ين", "ون", "وا", "تم", "تما", "تن", "نا", "ن", "ا", "و", "ي", "ية", "يات", "يون", "يين"};
    private static final String[] JOINED = {"", "ت", "ت", "ات", "ا", "ي", "و", "و", "تمو", "تما", "تن", "نا", "ن", "ا", "و", "ي", "يت", "يات", "يو", "يي"};
    static final String[] ENCL = {"", "ه", "ها", "هم", "هما", "هن", "ك", "كم", "كما", "كن", "نا", "ني", "ي"};
    /** How a missing or weak root letter was filled in: none, first, last, doubled, middle, then letter changes. */
    static final int FIXES = 14;
    /** 1 2 3 4 are root letters. v: takes a person prefix (يفعل، افعل), n: noun, b: both. */
    static final String[] PATTERNS = {
            "b123", "b1ا23", "bت123", "bت1ا23", "vن123", "v1ت23", "vست123", "v1ط23", "v1د23", "vت23", "v23", "b12", "vست12", "vن12", "v1ت2", "b1ا2", "bت1ا2", "b1234", "bت1234",
            "nم123", "nم1ا23", "nمت123", "nمت1ا23", "nمن123", "nم1ت23", "nمست123", "nم1ط23", "nم1د23", "nمت23", "nم23", "nم12", "nمست12", "nم1ت2", "nم12و3", "nم12ا3", "nم12ي3", "nم1234", "nم1ا23و",
            "n12ا3", "n12و3", "n12ي3", "nا12ا3", "nء12ا3", "nا1ت2ا3", "nان12ا3", "nاست12ا3", "nت12ي3", "nت12ا3", "n1وا23", "n12اء3", "nم1ا2ي3", "nء1ا23", "nء1ا2ي3", "nا1ا23", "nا1ا2ي3", "nت1ا2ي3", "n1ا2و3", "n1ي2ا3",
            "n123اء", "nء123اء", "nا123اء", "n12اء", "nء12اء", "nا12اء", "nا1ت2اء", "nاست12اء", "n123ا", "n1و23", "n1ي23", "n12ي", "nم12و", "n23", "nم1ا2",
            "n123ا4", "n123و4", "n123ي4", "n12ا34", "n12ا3ي4", "n12و34", "n12ي34", "nم2ا3"};

    private static final String STOP = " من في على الى عن ان انه انها انهم انما اني انا انت انتم هو هي هم هن نحن هذا هذه ذلك ذلكم تلك هولاء اولءك الذي التي الذين اللذان ما لا لم لن لو لولا ليس الا او ام اذا اذ ثم قد كل بل بين حتي حيث كما كم كيف مع منه منها منهم منك منا مني فيه فيها فيهم فيك فينا عليه عليها عليهم عليك علي علينا عليكم اليه اليها اليهم اليك الي الينا به بها بهم بك بي بنا له لها لهم لك لي لنا لكم عنه عنها عنهم عنك عني عنا وهو وهي وهم فهو فهي ولا ولم وما فلا فلم فما وان فان بان لان كان وكان فكان كانت كانوا يكون تكون كنت كنا وكنت يا ايها اي ايضا عند عنده بعد قبل غير هل قال وقال فقال قالت فقالت قالوا فقالوا يقول تقول قلت قلنا يقال فيقول وقالت وقل قل حدثنا حدثني اخبرنا اخبرني وحدثنا واخبرنا سمعت ابن بن ابي ابو ابا بنت رضي صلي وسلم عليه احد هنا هناك لعل كي لكي لدي نعم الان ولو وقد فقد ولقد لقد وانا وانه وذلك فاذا واذا ومن فمن وفي ففي وعن وعلي والي مما عما فيما ";
    private static final java.util.Set<String> STOPS = new java.util.HashSet<>(Arrays.asList(STOP.trim().split(" ")));

    /** log likelihoods, learned. */
    final double[] conj = new double[CONJ.length], prep = new double[PREP.length], person = new double[PERSON.length], pattern = new double[PATTERNS.length],
            infl = new double[INFL.length], encl = new double[ENCL.length], fix = new double[FIXES];
    final Map<String, Double> root = new HashMap<>();
    double unseen = -14;

    /** Function words carry no topic; folded form. */
    static boolean stop(String folded) { return folded.length() < 2 || STOPS.contains(folded); }

    /** Letters only, hamza kept apart from alef. */
    static String skeleton(String w) {
        StringBuilder b = new StringBuilder(w.length() + 1);
        for (int i = 0; i < w.length(); i++) {
            char c = w.charAt(i);
            if (ArabicText.isMark(c)) continue;
            switch (c) {
                case 'آ': b.append("ءا"); break;
                case 'أ': case 'إ': case 'ؤ': case 'ئ': b.append('ء'); break;
                case 'ٱ': b.append('ا'); break;
                case 'ى': case 'ی': b.append('ي'); break;
                case 'ک': b.append('ك'); break;
                default: if (c >= 'ء' && c <= 'ي') b.append(c);
            }
        }
        return b.toString();
    }

    private static String alternatives(char c, int slot, char before) {
        switch (c) {
            case 'ا': return slot == 1 ? "ء" : "ويء";
            case 'و': return slot == 1 ? "وء" : "ويء";
            case 'ي': return slot == 1 ? "يو" : "يوء";
            case 'ء': return slot == 2 && before == 'ا' ? "ءوي" : "ء"; // قائم من قوم
            case 'ة': return "";
            default: return null;
        }
    }

    private static int change(char from, char to, int slot) {
        if (slot == 1 && to == 'ي') return 12; // few roots begin with ي; it is nearly always "he"
        if (from == to || from == 'ا' && to == 'ء' && slot == 1) return 0;
        if (from == 'ا') return to == 'و' ? 5 : to == 'ي' ? 6 : 11;
        if (from == 'و') return to == 'ي' ? 7 : 8;
        if (from == 'ي') return to == 'و' ? 9 : 10;
        return 11;
    }

    /** All readings of a word with their pattern pieces; scores are filled by {@link #read}. */
    List<Reading> readings(String word) {
        String w = skeleton(word);
        List<Reading> out = new ArrayList<>();
        int marks = doubled(word);
        if (w.length() < 2 || w.length() > 16) return out;
        for (short c = 0; c < CONJ.length; c++) {
            if (!w.startsWith(CONJ[c])) continue;
            String a = w.substring(CONJ[c].length());
            for (short p = 0; p < PREP.length; p++) {
                if (!a.startsWith(PREP[p])) continue;
                String b = a.substring(PREP[p].length());
                // ال at the start is the article: الحق is from حقق, not لحق
                boolean hiddenArticle = p != 1 && b.length() > 4 && b.startsWith("ال") || p == 3 && b.startsWith("ل") && b.length() > 3;
                boolean art = p == 1 || p >= 6, future = p == 5, only = p == 2 || p == 4;
                for (short e = 0; e < ENCL.length; e++) {
                    if (e > 0 && (art || !b.endsWith(ENCL[e]))) continue;
                    String d = b.substring(0, b.length() - ENCL[e].length());
                    for (short i = 0; i < INFL.length; i++) {
                        String end = e == 0 ? INFL[i] : JOINED[i];
                        if (!d.endsWith(end) || (art && i >= 6 && i <= 14 && i != 6)) continue;
                        if (e > 0 && i == 2) continue; // same shape as the joined ة
                        String f = d.substring(0, d.length() - end.length());
                        if (f.length() < 2) continue;
                        boolean noun = art || only || i == 1 || i == 3 || i >= 16;
                        for (short q = 0; q < PERSON.length; q++) {
                            if (!f.startsWith(PERSON[q]) || (q > 0 && noun) || (future && (q == 0 || q == 4))) continue;
                            String g = f.substring(PERSON[q].length());
                            if (g.length() < 2 || g.length() > 7 || hiddenArticle && g.length() < 5) continue;
                            for (short t = 0; t < PATTERNS.length; t++) {
                                String pat = PATTERNS[t];
                                char kind = pat.charAt(0);
                                if (pat.length() - 1 != g.length() || (kind == 'n' && q > 0) || (kind == 'v' && q == 0)) continue;
                                int from = CONJ[c].length() + PREP[p].length() + PERSON[q].length();
                                match(g, pat, marks < 0 ? -1 : marks >> from, c, p, q, t, i, e, out);
                            }
                        }
                    }
                }
            }
        }
        return out;
    }

    /** Bit k set: letter k of the skeleton carries a shadda. -1 when the word has no vowel marks, so nothing is known. */
    private static int doubled(String w) {
        int k = -1, bits = 0, seen = 0;
        for (int i = 0; i < w.length(); i++) {
            char c = w.charAt(i);
            if (c == 'ّ' && k >= 0) bits |= 1 << k;
            if (c >= 'ً' && c <= 'ْ') seen++;
            if (!ArabicText.isMark(c) && (c >= 'ء' && c <= 'ي' || c == 'ٱ')) k += c == 'آ' ? 2 : 1;
        }
        return seen * 2 < k ? -1 : bits;
    }

    private void match(String g, String pat, int marks, short c, short p, short q, short t, short i, short e, List<Reading> out) {
        char[] r = new char[5];
        for (int k = 0; k < g.length(); k++) {
            char x = pat.charAt(k + 1), y = g.charAt(k);
            if (x >= '1' && x <= '4') r[x - '0'] = y;
            else if (x != y && !(x == 'ء' && y == 'ا' && k == 0)) return;
        }
        if (pat.contains("ط2") && "صضطظ".indexOf(r[1]) < 0 || pat.contains("د2") && "زدذ".indexOf(r[1]) < 0) return;
        boolean quad = r[4] != 0;
        String[] slots = new String[quad ? 4 : 3];
        for (int s = 1; s <= slots.length; s++) {
            if (r[s] == 0) {
                if (s == 1) slots[0] = pat.contains("ت2") ? "وءت" : "و"; // يصل، يتقي، يتخذ
                else if (s == 3) slots[2] = "وي" + (r[2] == 0 ? "" : r[2]); // دعت، رب
                else return;
            } else {
                int at = pat.indexOf((char) ('0' + s)) - 1;
                String alt = alternatives(r[s], s, at > 0 ? g.charAt(at - 1) : 0);
                slots[s - 1] = alt == null ? String.valueOf(r[s]) : alt;
                if (quad && alt != null && r[s] == 'ا') return;
            }
            if (slots[s - 1].isEmpty()) return;
        }
        boolean two = !quad && r[3] == 0 && r[1] != 0;
        // A vowelled word tells a doubled root (رَبّ) from a lost weak letter (قُم).
        int at2 = pat.indexOf('2') - 1;
        boolean dbl = marks >= 0 && (marks >> at2 & 1) == 1, told = marks >= 0;
        for (char x : slots[0].toCharArray()) for (char y : slots[1].toCharArray()) {
            if (x == y) continue;
            int f1 = r[1] == 0 ? 1 : change(r[1], x, 1), f2 = change(r[2], y, 2);
            for (char z : slots[2].toCharArray()) {
                if (quad) for (char u : slots[3].toCharArray()) add(g, "" + x + y + z + u, 13, c, p, q, t, i, e, out);
                else {
                    if (z == 'و' && (y == 'و' || y == 'ي')) continue; // no such roots
                    if (x == 'ء' && z == 'ء') continue;
                    if (r[3] == 0 && r[2] != 0 && told && dbl != (z == r[2])) continue;
                    int f3 = r[3] != 0 ? change(r[3], z, 3) : z == r[2] ? 3 : 2;
                    add(g, "" + x + y + z, Math.max(f1, Math.max(f2, f3)), c, p, q, t, i, e, out);
                }
            }
            if (two && !dbl) for (char m : new char[]{'و', 'ي'}) if (x != m) add(g, "" + x + m + y, 4, c, p, q, t, i, e, out); // قم، كن
        }
    }

    private void add(String g, String root, int fix, short c, short p, short q, short t, short i, short e, List<Reading> out) {
        Reading r = new Reading();
        r.root = root;
        r.stem = g;
        r.fix = (short) fix;
        r.conj = c; r.prep = p; r.person = q; r.pattern = t; r.infl = i; r.encl = e;
        out.add(r);
    }

    double score(Reading r) {
        Double k = root.get(r.root);
        return (k == null ? unseen : k) + conj[r.conj] + prep[r.prep] + person[r.person] + pattern[r.pattern] + infl[r.infl] + encl[r.encl] + fix[r.fix];
    }

    /** Everyday words whose root cannot be seen in their letters. */
    private static final Map<String, String> ODD = new HashMap<>();
    static {
        for (String l : new String[]{"ناس ءنس", "الله ءله", "لله ءله", "اللهم ءله", "ماء موه", "مياه موه", "سماء سمو", "اسم سمو", "اسماء سمو", "ابن بني", "نبي نبء", "انبياء نبء", "ام ءمم", "اب ءبو", "اخ ءخو",
                "اخت ءخو", "فم فوه", "شيء شيء", "اشياء شيء", "دم دمو", "يد يدي", "سنة سنو", "شفة شفه", "امراة مرء", "نساء نسو", "ملاءكة ملك", "ذرية ذرر", "تقوي وقي", "تراث ورث", "اتكال وكل", "تقي وقي", "قيامة قوم", "استخارة خير", "استخير خير", "استخيرك خير", "هم همم", "حق حقق", "حي حيي", "اءمة ءمم", "امة ءمم", "امهات ءمم", "ابناء بني", "بنات بني", "بنت بني", "بنون بني", "بنين بني", "ايام يوم", "يوم يوم", "يومه يوم", "اهوال هول", "تراب ترب",
                "اعداء عدو", "اباء ءبو", "يمين يمن", "ايمان ءمن", "شر شرر", "شرور شرر", "شياطين شطن", "شيطان شطن", "اية ءيي", "ايات ءيي", "مدينة مدن", "سيارة سير", "طاءرة طير", "طيارة طير", "قطار قطر"}) {
            String[] t = l.split(" ");
            ODD.put(t[0], t[1]);
        }
    }

    private static String odd(String word) {
        String w = skeleton(word).replace('ء', 'ا').replace("اا", "ا");
        for (int k = 0; k < 4; k++) {
            String s = k == 0 ? w : k == 1 ? (w.length() > 3 && w.startsWith("ال") ? w.substring(2) : null)
                    : k == 2 ? (w.length() > 3 && "وفبلك".indexOf(w.charAt(0)) >= 0 ? w.substring(1) : null)
                    : w.length() > 4 && "وفبك".indexOf(w.charAt(0)) >= 0 && w.startsWith("ال", 1) ? w.substring(3) : null;
            if (s == null) continue;
            for (Map.Entry<String, String> e : ODD.entrySet()) if (s.equals(e.getKey().replace('ء', 'ا').replace("اا", "ا"))) return e.getValue();
        }
        return null;
    }

    /** Best reading for each of the likeliest roots, best first, at most max. */
    List<Reading> read(String word, int max) {
        String known = odd(word);
        if (known != null) {
            Reading r = new Reading();
            r.root = known;
            r.stem = skeleton(word).replaceFirst("^[وف]?(ال|بال|لل)", "");
            return new ArrayList<>(java.util.Collections.singletonList(r));
        }
        Map<String, Reading> best = new HashMap<>();
        for (Reading r : readings(word)) {
            r.score = score(r);
            Reading b = best.get(r.root);
            if (b == null || r.score > b.score) best.put(r.root, r);
        }
        List<Reading> l = new ArrayList<>(best.values());
        l.sort((a, b) -> Double.compare(b.score, a.score));
        return l.size() > max ? new ArrayList<>(l.subList(0, max)) : l;
    }
}
