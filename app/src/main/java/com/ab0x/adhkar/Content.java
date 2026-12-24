package com.ab0x.adhkar;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The book: kitab -> bab -> pages. Texts are shown exactly as stored; nothing here edits them. */
final class Content {
    static final class Page {
        String no, title, sub, body, notes;
        Chapter chapter;
        int index;
        String id() { return chapter.id + "#" + index; }
        String heading() { return title.isEmpty() ? chapter.title : title; }
    }

    static final class Chapter {
        String id, title;
        Book book;
        int order;
        final List<Page> pages = new ArrayList<>();
    }

    static final class Book {
        String id, title;
        final List<Chapter> chapters = new ArrayList<>();
    }

    static final class Suggested { String target, title, icon; }

    boolean sample;
    String source = "", keyTitle = "", keyText = "";
    final List<Book> books = new ArrayList<>();
    final List<Chapter> chapters = new ArrayList<>();
    final List<Suggested> suggested = new ArrayList<>();
    private final Map<String, Chapter> chapterById = new HashMap<>();
    private final Map<String, Book> bookById = new HashMap<>();

    private static Content cached;

    static File importedFile(Context c) { return new File(c.getFilesDir(), "content.json"); }

    static synchronized Content get(Context c) {
        if (cached != null) return cached;
        File f = importedFile(c);
        if (f.exists()) {
            try (InputStream in = new FileInputStream(f)) {
                return cached = parse(readAll(in));
            } catch (Exception ignored) {
                // Fall back to the bundled content if the imported file is unreadable.
            }
        }
        try (InputStream in = c.getAssets().open("content.json")) {
            return cached = parse(readAll(in));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Call after an import so the next reader sees the new book. */
    static synchronized void reload() { cached = null; }

    static Content parse(String json) throws Exception {
        JSONObject o = new JSONObject(json);
        Content r = new Content();
        r.sample = o.optBoolean("sample");
        r.source = o.optString("source");
        r.keyTitle = o.optString("keyTitle");
        r.keyText = o.optString("keyText");
        JSONArray bs = o.getJSONArray("books");
        for (int i = 0; i < bs.length(); i++) {
            JSONObject b = bs.getJSONObject(i);
            Book book = new Book();
            book.id = b.getString("id");
            book.title = b.getString("title");
            r.books.add(book);
            r.bookById.put(book.id, book);
            JSONArray cs = b.getJSONArray("chapters");
            for (int j = 0; j < cs.length(); j++) {
                JSONObject c = cs.getJSONObject(j);
                Chapter ch = new Chapter();
                ch.id = c.getString("id");
                ch.title = c.getString("title");
                ch.book = book;
                ch.order = r.chapters.size();
                JSONArray ps = c.getJSONArray("pages");
                for (int k = 0; k < ps.length(); k++) {
                    JSONObject p = ps.getJSONObject(k);
                    Page pg = new Page();
                    pg.no = p.optString("no");
                    pg.title = p.optString("title");
                    pg.sub = p.optString("sub");
                    pg.body = p.getString("body");
                    pg.notes = p.optString("notes");
                    pg.chapter = ch;
                    pg.index = k;
                    ch.pages.add(pg);
                }
                if (ch.pages.isEmpty()) continue;
                book.chapters.add(ch);
                r.chapters.add(ch);
                r.chapterById.put(ch.id, ch);
            }
        }
        JSONArray ss = o.optJSONArray("shortcuts");
        for (int i = 0; ss != null && i < ss.length(); i++) {
            JSONObject s = ss.getJSONObject(i);
            Suggested g = new Suggested();
            g.target = s.getString("target");
            g.title = s.getString("title");
            g.icon = s.optString("icon", "book");
            r.suggested.add(g);
        }
        return r;
    }

    Chapter chapter(String id) { return chapterById.get(id); }

    Book book(String id) { return bookById.get(id); }

    Page page(String id) {
        int h = id == null ? -1 : id.lastIndexOf('#');
        if (h < 0) return null;
        Chapter c = chapter(id.substring(0, h));
        if (c == null) return null;
        try {
            int i = Integer.parseInt(id.substring(h + 1));
            return i >= 0 && i < c.pages.size() ? c.pages.get(i) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Next (+1) or previous (-1) page, moving into the neighbouring chapter at the ends. */
    Page step(Page p, int d) {
        int i = p.index + d;
        if (i >= 0 && i < p.chapter.pages.size()) return p.chapter.pages.get(i);
        int c = p.chapter.order + d;
        if (c < 0 || c >= chapters.size()) return null;
        List<Page> ps = chapters.get(c).pages;
        return d > 0 ? ps.get(0) : ps.get(ps.size() - 1);
    }

    static String readAll(InputStream in) throws java.io.IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[16384];
        for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
        return new String(o.toByteArray(), StandardCharsets.UTF_8);
    }
}
