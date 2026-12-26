package com.ab0x.adhkar;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Everything the user owns: shortcuts, bookmarks, notes, settings. */
final class Store {
    static final class Shortcut {
        String target, title, icon;
        Shortcut(String target, String title, String icon) { this.target = target; this.title = title; this.icon = icon; }
    }

    static final class Note {
        long id, time;
        String text = "", page = "";
    }

    private static Store one;
    private final SharedPreferences p;
    final List<Shortcut> shortcuts = new ArrayList<>();
    final List<String> bookmarks = new ArrayList<>();
    final List<Note> notes = new ArrayList<>();

    static synchronized Store get(Context c) {
        if (one == null) one = new Store(c.getApplicationContext());
        return one;
    }

    private Store(Context c) {
        p = c.getSharedPreferences("adhkar", Context.MODE_PRIVATE);
        String s = p.getString("shortcuts", null);
        if (s == null) resetShortcuts(Content.get(c));
        else try {
            JSONArray a = new JSONArray(s);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                shortcuts.add(new Shortcut(o.getString("target"), o.getString("title"), o.getString("icon")));
            }
        } catch (JSONException ignored) { }
        try {
            JSONArray a = new JSONArray(p.getString("bookmarks", "[]"));
            for (int i = 0; i < a.length(); i++) bookmarks.add(a.getString(i));
        } catch (JSONException ignored) { }
        try {
            JSONArray a = new JSONArray(p.getString("notes", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Note n = new Note();
                n.id = o.getLong("id");
                n.time = o.getLong("time");
                n.text = o.getString("text");
                n.page = o.optString("page");
                notes.add(n);
            }
        } catch (JSONException ignored) { }
    }

    // ---- shortcuts ----

    void resetShortcuts(Content c) {
        shortcuts.clear();
        for (Content.Suggested g : c.suggested) shortcuts.add(new Shortcut(g.target, g.title, g.icon));
        saveShortcuts();
    }

    /** After an import: keep what still points somewhere, drop the rest. */
    void afterImport(Content c) {
        shortcuts.removeIf(s -> c.chapter(s.target) == null && c.book(s.target) == null);
        if (shortcuts.isEmpty()) resetShortcuts(c);
        else saveShortcuts();
        bookmarks.removeIf(b -> c.page(b) == null);
        saveBookmarks();
    }

    void saveShortcuts() {
        JSONArray a = new JSONArray();
        try {
            for (Shortcut s : shortcuts) a.put(new JSONObject().put("target", s.target).put("title", s.title).put("icon", s.icon));
        } catch (JSONException ignored) { }
        p.edit().putString("shortcuts", a.toString()).apply();
    }

    Shortcut shortcutFor(String target) {
        for (Shortcut s : shortcuts) if (s.target.equals(target)) return s;
        return null;
    }

    /** Adds or removes; returns true if it is now in the list. */
    boolean toggleShortcut(String target, String title) {
        Shortcut s = shortcutFor(target);
        if (s != null) shortcuts.remove(s);
        else shortcuts.add(new Shortcut(target, title, Icons.guess(title)));
        saveShortcuts();
        return s == null;
    }

    // ---- bookmarks ----

    boolean bookmarked(String page) { return bookmarks.contains(page); }

    boolean toggleBookmark(String page) {
        boolean add = !bookmarks.remove(page);
        if (add) bookmarks.add(0, page);
        saveBookmarks();
        return add;
    }

    void saveBookmarks() { p.edit().putString("bookmarks", new JSONArray(bookmarks).toString()).apply(); }

    // ---- notes ----

    void saveNotes() {
        JSONArray a = new JSONArray();
        try {
            for (Note n : notes) a.put(new JSONObject().put("id", n.id).put("time", n.time).put("text", n.text).put("page", n.page));
        } catch (JSONException ignored) { }
        p.edit().putString("notes", a.toString()).apply();
    }

    Note note(long id) {
        for (Note n : notes) if (n.id == id) return n;
        return null;
    }

    Note noteForPage(String page) {
        for (Note n : notes) if (n.page.equals(page)) return n;
        return null;
    }

    // ---- settings ----

    int textSize() { return p.getInt("textSize", 23); }
    void textSize(int v) { p.edit().putInt("textSize", v).apply(); }
    /** 0 to 10; how much thicker than the plain letters. */
    int weight() { return p.getInt("weight", 5); }
    int face() { return p.getInt("face", 0); }
    int spacing() { return p.getInt("spacing", 110); }
    int barWidth() { return p.getInt("barWidth", 60); }
    int barIcon() { return p.getInt("barIcon", 28); }
    /** Whole strip, in percent: buttons, names and width together. */
    int barScale() { return p.getInt("barScale", 100); }
    /** Space between the buttons; it makes the strip longer. */
    int barGap() { return p.getInt("barGap", 6); }
    int barLift() { return p.getInt("barLift", 10); }
    boolean barLabels() { return p.getBoolean("barLabels", true); }
    int palette() { return Math.max(0, Math.min(Theme.PALETTES.length - 1, p.getInt("palette", 0))); }
    boolean motion() { return p.getBoolean("motion", true); }
    void set(String key, int v) { p.edit().putInt(key, v).apply(); }
    void set(String key, boolean v) { p.edit().putBoolean(key, v).apply(); }
    void resetLook() {
        SharedPreferences.Editor e = p.edit();
        for (String k : new String[]{"textSize", "weight", "face", "spacing", "barWidth", "barScale", "barGap", "barIcon", "barLift", "barLabels", "palette", "motion", "theme"}) e.remove(k);
        e.apply();
    }
    /** 0 follow phone, 1 light, 2 dark, 3 beige, 4 old scroll */
    int theme() { return p.getInt("theme", 0); }
    void theme(int v) { p.edit().putInt("theme", v).commit(); }

    // ---- hadith of the day ----

    /** Times a day, 0 when off. */
    int dailyCount() { return p.getInt("dailyCount", 0); }
    /** Hours, 0 to 23. */
    int dailyFrom() { return p.getInt("dailyFrom", 8); }
    int dailyTo() { return p.getInt("dailyTo", 21); }
    /** The same hadith all day instead of a new one each time. */
    boolean dailySame() { return p.getBoolean("dailySame", false); }
    long number(String key) { return p.getLong(key, 0); }
    void set(String key, long v) { p.edit().putLong(key, v).apply(); }
    String word(String key) { return p.getString(key, ""); }
    void set(String key, String v) { p.edit().putString(key, v).apply(); }

    boolean keepOn() { return p.getBoolean("keepOn", true); }
    void keepOn(boolean v) { p.edit().putBoolean("keepOn", v).apply(); }
    boolean folded(String book) { return p.getBoolean("fold_" + book, false); }
    void folded(String book, boolean v) { p.edit().putBoolean("fold_" + book, v).apply(); }
}
