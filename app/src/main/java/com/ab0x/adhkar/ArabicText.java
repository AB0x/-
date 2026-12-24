package com.ab0x.adhkar;

import java.util.ArrayList;
import java.util.List;

/** Search folding. Used only to compare; the displayed text is never changed. */
final class ArabicText {
    private ArabicText() {}

    static String digits(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (char c : s.toCharArray()) b.append(c >= '0' && c <= '9' ? (char) ('\u0660' + c - '0') : c);
        return b.toString();
    }

    static String digits(int n) { return digits(Integer.toString(n)); }

    static boolean isMark(char c) {
        return (c >= 0x0610 && c <= 0x061A) || (c >= 0x064B && c <= 0x065F) || c == 0x0670 || c == 0x0640
                || (c >= 0x06D6 && c <= 0x06ED && c != 0x06DD && c != 0x06DE && c != 0x06E9)
                || (c >= 0x08D3 && c <= 0x08FF) || c == 0x200F || c == 0x200E || c == 0x200D || c == 0x200C;
    }

    private static char fold(char c) {
        switch (c) {
            case '\u0622': case '\u0623': case '\u0625': case '\u0671': return '\u0627';
            case '\u0649': case '\u0626': case '\u06CC': return '\u064A';
            case '\u0624': return '\u0648';
            case '\u0629': return '\u0647';
            default: return c >= '0' && c <= '9' ? (char) ('\u0660' + c - '0') : Character.toLowerCase(c);
        }
    }

    /** Folded text plus, for every folded character, where it came from in the original. */
    static final class Folded {
        String text;
        int[] at;
        int end;
    }

    /** dagger: write the small dagger alef as a normal alef, so typing الكتاب also finds the Uthmani spelling. */
    static Folded fold(String s, boolean dagger) {
        StringBuilder b = new StringBuilder(s.length());
        int[] at = new int[s.length()];
        boolean space = true;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == 0x0670 && dagger) {
                if (b.length() > 0 && b.charAt(b.length() - 1) == '\u0627') continue;
                at[b.length()] = i;
                b.append('\u0627');
                continue;
            }
            if (isMark(c)) continue;
            if (Character.isWhitespace(c) || c == '\u00A0') {
                if (space) continue;
                at[b.length()] = i;
                b.append(' ');
                space = true;
                continue;
            }
            space = false;
            at[b.length()] = i;
            b.append(fold(c));
        }
        Folded f = new Folded();
        f.text = b.toString();
        f.at = at;
        f.end = s.length();
        return f;
    }

    /** All matches as [start, end) ranges in the original text. */
    static List<int[]> find(String original, Folded[] forms, String query) {
        List<int[]> r = new ArrayList<>();
        String q = fold(query, false).text.trim();
        if (q.isEmpty()) return r;
        for (Folded f : forms) {
            for (int i = f.text.indexOf(q); i >= 0; i = f.text.indexOf(q, i + q.length())) {
                int s = f.at[i], last = i + q.length() - 1, e = f.at[last] + 1;
                while (e < original.length() && isMark(original.charAt(e))) e++;
                r.add(new int[]{s, e});
            }
            if (!r.isEmpty()) break;
        }
        return r;
    }

    static Folded[] forms(String s) { return new Folded[]{fold(s, false), fold(s, true)}; }

    /** One-line excerpt; never cuts between a letter and its marks. */
    static String excerpt(String s, int max) {
        String t = s.replace('\n', ' ').trim();
        if (t.length() <= max) return t;
        int e = t.lastIndexOf(' ', max);
        return t.substring(0, e > max / 2 ? e : max) + " …";
    }
}
