package com.ab0x.adhkar;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipFile;

/**
 * Copies the book from the original app installed on this phone: assets/hisnulmumin.sqlite for the pages and its string
 * resources for the kitab names. Every page is then compared with the source before it is put to use.
 */
final class BookImport {
    private BookImport() {}

    static final class Result { int pages, chapters, books; boolean named; }

    private static final class Row { int id, category; String title, content, footnote; }

    static Result run(Context c) throws Exception {
        PackageManager pm = c.getPackageManager();
        File db = new File(c.getCacheDir(), "import.sqlite");
        try (ZipFile z = new ZipFile(pm.getApplicationInfo(Original.PKG, 0).sourceDir);
             InputStream in = z.getInputStream(z.getEntry("assets/hisnulmumin.sqlite")); OutputStream o = new FileOutputStream(db)) {
            byte[] b = new byte[65536];
            for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
        }
        TreeMap<Integer, String> names = new TreeMap<>();
        Map<Integer, String> sectionOf = new LinkedHashMap<>();
        List<Row> rows = new ArrayList<>();
        try (SQLiteDatabase s = SQLiteDatabase.openDatabase(db.getPath(), null, SQLiteDatabase.OPEN_READONLY | SQLiteDatabase.NO_LOCALIZED_COLLATORS)) {
            try (Cursor k = s.rawQuery("select id, section, name from category order by id", null)) {
                while (k.moveToNext()) {
                    names.put(k.getInt(0), text(k, 2));
                    sectionOf.put(k.getInt(0), text(k, 1));
                }
            }
            try (Cursor k = s.rawQuery("select id, title, content, footnote, category_id from contents order by id", null)) {
                while (k.moveToNext()) {
                    Row r = new Row();
                    r.id = k.getInt(0);
                    r.title = text(k, 1);
                    r.content = text(k, 2);
                    r.footnote = text(k, 3);
                    r.category = k.getInt(4);
                    if (!names.containsKey(r.category)) throw new IllegalStateException("page " + r.id + " has no chapter");
                    rows.add(r);
                }
            }
        } finally {
            db.delete();
        }
        if (rows.isEmpty()) throw new IllegalStateException("no pages");

        // Arabic strings whatever the phone language is.
        Configuration ar = new Configuration();
        ar.fontScale = 0;
        ar.setLocale(new Locale("ar"));
        Resources res = c.createPackageContext(Original.PKG, 0).createConfigurationContext(ar).getResources();
        TreeMap<Integer, String> headers = new TreeMap<>();
        for (int i = 0; i < 60; i++) {
            String h = string(res, "header" + i);
            if (h != null) headers.put(i, h);
        }
        Map<String, String> bookName = bookNames(names, sectionOf, headers);

        Map<Integer, JSONArray> pagesOf = new LinkedHashMap<>();
        for (Integer id : names.keySet()) pagesOf.put(id, new JSONArray());
        String about = headers.get(0);
        for (Row r : rows) {
            JSONObject p = new JSONObject().put("no", Integer.toString(r.id)).put("title", r.title).put("body", r.content).put("notes", r.footnote);
            // header0 is the full title of the author's biography, the first page of the book.
            if (r.id == rows.get(0).id && about != null && !bookName.containsValue(about)) p.put("sub", about);
            pagesOf.get(r.category).put(p);
        }
        Map<String, JSONObject> books = new LinkedHashMap<>();
        for (Integer id : names.keySet()) {
            String s = sectionOf.get(id);
            JSONObject b = books.get(s);
            if (b == null) books.put(s, b = new JSONObject().put("id", "s" + s).put("title", bookName.get(s)).put("chapters", new JSONArray()));
            b.getJSONArray("chapters").put(new JSONObject().put("id", "c" + id).put("title", names.get(id)).put("pages", pagesOf.get(id)));
        }
        String v = pm.getPackageInfo(Original.PKG, 0).versionName;
        JSONObject out = new JSONObject().put("sample", false).put("books", new JSONArray(books.values()))
                .put("source", "حصن المؤمن من أذكار وأدعية النبي ﷺ، للشيخ أبي عبد الرحمن عبد الله بن أحمد الإرياني. نُقل من تطبيق «حصن المؤمن» الإصدار " + v);
        String key = string(res, "question4"), keyText = string(res, "answer4");
        if (key != null && keyText != null) out.put("keyTitle", key).put("keyText", keyText);

        String json = out.toString();
        Content made = Content.parse(json);
        out.put("shortcuts", suggest(made));
        json = out.toString();

        File tmp = new File(c.getFilesDir(), "content.tmp");
        try (OutputStream o = new FileOutputStream(tmp)) {
            o.write(json.getBytes(StandardCharsets.UTF_8));
        }
        Content back;
        try (InputStream in = new java.io.FileInputStream(tmp)) {
            back = Content.parse(Content.readAll(in));
        }
        verify(back, rows, names);
        if (!tmp.renameTo(Content.importedFile(c))) throw new IllegalStateException("cannot save");

        Result r = new Result();
        r.pages = rows.size();
        r.chapters = back.chapters.size();
        r.books = back.books.size();
        r.named = !bookName.containsValue(null) && headers.containsValue(bookName.get(sectionOf.get(names.lastKey())));
        return r;
    }

    /** Reads the saved file again and compares every character with the original database. */
    private static void verify(Content c, List<Row> rows, Map<Integer, String> names) {
        Map<String, Content.Page> byNo = new LinkedHashMap<>();
        for (Content.Chapter ch : c.chapters) for (Content.Page p : ch.pages) byNo.put(p.no, p);
        if (byNo.size() != rows.size()) throw new IllegalStateException("page count " + byNo.size() + "/" + rows.size());
        for (Row r : rows) {
            Content.Page p = byNo.get(Integer.toString(r.id));
            if (p == null || !p.title.equals(r.title) || !p.body.equals(r.content) || !p.notes.equals(r.footnote)
                    || !p.chapter.id.equals("c" + r.category) || !p.chapter.title.equals(names.get(r.category)))
                throw new IllegalStateException("page " + r.id + " differs");
        }
    }

    private static String text(Cursor k, int i) {
        String s = k.getString(i);
        return s == null ? "" : s;
    }

    private static String string(Resources r, String name) {
        int id = r.getIdentifier(name, "string", Original.PKG);
        return id == 0 ? null : r.getString(id);
    }

    /** Chapters whose kitab is known for certain, used to line up the headerN strings with the section numbers. */
    private static final String[][] ANCHORS = {
            {"ما يقوله المريض وما يقال عنده", "المرض والموت"},
            {"دعاء الكرب", "للأمور العارضات"},
            {"أذكار الركوع", "كتاب أذكار الصلاة"},
            {"فضل التسبيح والتحميد", "الذكر"},
    };

    /** Section code -> kitab name. If the names cannot be lined up beyond doubt, sections get plain numbers instead of a guess. */
    static Map<String, String> bookNames(Map<Integer, String> chapters, Map<Integer, String> sectionOf, Map<Integer, String> headers) {
        Map<String, String> r = new LinkedHashMap<>();
        Integer shift = null;
        for (int k = -2; k <= 2; k++) {
            int ok = 0, bad = 0;
            for (String[] a : ANCHORS) {
                String want = ArabicText.fold(a[1], false).text, part = ArabicText.fold(a[0], false).text;
                for (Map.Entry<Integer, String> e : chapters.entrySet()) {
                    if (!ArabicText.fold(e.getValue(), false).text.contains(part)) continue;
                    String h = headers.get(number(sectionOf.get(e.getKey())) + k);
                    if (h != null && ArabicText.fold(h, false).text.contains(want)) ok++;
                    else bad++;
                    break;
                }
            }
            if (ok >= 3 && bad == 0) shift = shift == null ? k : Integer.valueOf(99);
        }
        for (String s : sectionOf.values()) {
            if (r.containsKey(s)) continue;
            int n = number(s);
            String h = shift == null || shift == 99 ? null : headers.get(n + shift);
            if (n == 1) h = "المقدمة"; // as the original's index shows it
            r.put(s, h != null ? h : "القسم " + n);
        }
        return r;
    }

    private static int number(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (RuntimeException e) {
            return -100;
        }
    }

    /** First shortcuts: the original's three (morning and evening, prayer, sleep), then a few for common occasions. */
    private static JSONArray suggest(Content c) throws Exception {
        JSONArray r = new JSONArray();
        String[][] want = {{"الصباح والمساء"}, {"أذكار الصلاة"}, {"أذكار النوم", "النوم"}, {"السفر", "المسافر"}, {"أذكار المرض", "المريض"}, {"دعاء الكرب"}};
        java.util.Set<String> used = new java.util.HashSet<>();
        for (String[] w : want) {
            String id = null, title = null;
            for (String q : w) {
                String f = ArabicText.fold(q, false).text;
                for (Content.Book b : c.books) if (id == null && ArabicText.fold(b.title, false).text.contains(f)) { id = b.id; title = b.title; }
                for (Content.Chapter h : c.chapters) if (id == null && ArabicText.fold(h.title, false).text.contains(f)) { id = h.id; title = h.title; }
            }
            if (id == null || !used.add(id)) continue;
            title = title.replaceFirst("^\\s*[0-9\u0660-\u0669]+\\s*-\\s*", "").replaceFirst("^كتاب ", "");
            r.put(new JSONObject().put("target", id).put("title", title).put("icon", Icons.guess(title)));
        }
        return r;
    }
}
