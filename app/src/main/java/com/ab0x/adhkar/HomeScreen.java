package com.ab0x.adhkar;

import android.graphics.drawable.ColorDrawable;
import android.text.format.DateFormat;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Index, bookmarks and notes. */
final class HomeScreen extends Screen {
    static final int INDEX = 0, SAVED = 1, NOTES = 2;
    private int tab = INDEX;
    private FrameLayout box;
    private ListView index;
    private IndexAdapter adapter;

    HomeScreen(MainActivity a) { super(a); }

    @Override
    View build() {
        box = new FrameLayout(a);
        if (index != null) place = index.onSaveInstanceState();
        index = null;
        shown = -1;
        return box;
    }

    @Override
    void onShow() { render(); }

    @Override
    List<Rail.Item> rail() {
        return Arrays.asList(
                shortcuts(),
                new Rail.Item(R.drawable.ic_index, "الفهرس", () -> open(INDEX, null)).on(tab == INDEX),
                new Rail.Item(R.drawable.ic_saved, "المحفوظات", () -> open(SAVED, null)).on(tab == SAVED),
                new Rail.Item(R.drawable.ic_note, "الملاحظات", () -> open(NOTES, null)).on(tab == NOTES),
                new Rail.Item(R.drawable.ic_search, "بحث", () -> a.push(new SearchScreen(a))),
                new Rail.Item(R.drawable.ic_settings, "الإعدادات", () -> a.push(new SettingsScreen(a))));
    }

    @Override
    float inlay() { return 1f; }

    void open(int t, String book) {
        a.panel.close(true);
        tab = t;
        render();
        a.refreshRail();
        if (t == INDEX && book != null) {
            if (store().folded(book)) {
                store().folded(book, false);
                adapter.refresh();
            }
            int i = adapter.position(book);
            if (i >= 0) index.post(() -> index.setSelection(i + index.getHeaderViewsCount()));
        }
    }

    /** Back from another tab goes to the index first. */
    boolean toIndex() {
        if (tab == INDEX) return false;
        open(INDEX, null);
        return true;
    }

    private int shown = -1;
    private android.os.Parcelable place;

    private void render() {
        View old = box.getChildAt(0);
        android.os.Parcelable at = shown == tab && tab != INDEX && old instanceof ListView ? ((ListView) old).onSaveInstanceState() : null;
        box.removeAllViews();
        ListView now = (ListView) (tab == INDEX ? index() : tab == SAVED ? saved() : notes());
        box.addView(now);
        if (at != null) now.onRestoreInstanceState(at);
        shown = tab;
    }

    static ListView list(MainActivity a) {
        ListView l = new ListView(a);
        l.setDivider(new ColorDrawable(Theme.line));
        l.setDividerHeight(1);
        l.setHeaderDividersEnabled(false);
        l.setFooterDividersEnabled(false);
        l.setSelector(Ui.touch(a, null, 0));
        l.setVerticalScrollbarPosition(View.SCROLLBAR_POSITION_RIGHT);
        l.setClipToPadding(false);
        l.setPadding(0, 0, 0, Ui.dp(a, 24));
        Ui.soften(l);
        l.setOnScrollListener(new android.widget.AbsListView.OnScrollListener() {
            @Override public void onScrollStateChanged(android.widget.AbsListView v, int s) {}
            @Override public void onScroll(android.widget.AbsListView v, int first, int n, int all) {
                if (v.isAttachedToWindow() && v.getChildCount() > 0) a.scrolled(first == 0 ? -v.getChildAt(0).getTop() : 1 << 20);
            }
        });
        return l;
    }

    private View title(String t, String sub) {
        LinearLayout h = Ui.col(a);
        h.setPadding(Ui.dp(a, 20), Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 10));
        h.addView(Ui.text(a, t, 34, Theme.display, Theme.text));
        if (sub != null) h.addView(Ui.text(a, sub, 13, Theme.kufi, Theme.muted));
        return h;
    }

    // ---- index ----

    private View index() {
        if (index != null) {
            adapter.refresh();
            return index;
        }
        index = list(a);
        index.setDivider(null);
        LinearLayout h = Ui.col(a);
        h.addView(title("أذكار", null));
        if (content().sample) h.addView(sampleCard());
        index.addHeaderView(h, null, false);
        adapter = new IndexAdapter(a, false);
        index.setAdapter(adapter);
        index.setFastScrollEnabled(adapter.getCount() > 40);
        if (place != null) index.onRestoreInstanceState(place);
        place = null;
        index.setOnItemClickListener((p, v, i, id) -> {
            Object o = p.getItemAtPosition(i);
            if (o instanceof Content.Chapter) a.push(new ReaderScreen(a, ((Content.Chapter) o).pages.get(0), null));
            else if (o instanceof Content.Book) {
                String b = ((Content.Book) o).id;
                store().folded(b, !store().folded(b));
                adapter.refresh();
            }
        });
        index.setOnItemLongClickListener((p, v, i, id) -> {
            Object o = p.getItemAtPosition(i);
            boolean book = o instanceof Content.Book;
            if (!book && !(o instanceof Content.Chapter)) return false;
            String t = book ? ((Content.Book) o).id : ((Content.Chapter) o).id, n = book ? ((Content.Book) o).title : ((Content.Chapter) o).title;
            boolean in = store().toggleShortcut(t, n);
            Launcher.sync(a);
            a.say(in ? "أُضيف إلى المختصرات" : "أُزيل من المختصرات", "تراجع", () -> {
                store().toggleShortcut(t, n);
                Launcher.sync(a);
            });
            return true;
        });
        return index;
    }

    private View sampleCard() {
        LinearLayout b = Ui.col(a);
        b.setPadding(Ui.dp(a, 16), Ui.dp(a, 12), Ui.dp(a, 16), Ui.dp(a, 12));
        b.setBackground(Ui.touch(a, Ui.round(Theme.surface, Ui.dp(a, 18)), 18));
        b.addView(Ui.text(a, "نصوص «حصن المؤمن» لم تُنقل بعد", 15, Theme.kufiBold, Theme.text));
        b.addView(Ui.text(a, "المعروض الآن آيات من القرآن الكريم. اضغط هنا لنقل النصوص من التطبيق الأصلي.", 13, Theme.kufi, Theme.muted));
        b.setOnClickListener(v -> a.push(new ImportScreen(a)));
        FrameLayout w = new FrameLayout(a);
        w.setPadding(Ui.dp(a, 20), Ui.dp(a, 4), Ui.dp(a, 10), Ui.dp(a, 6));
        w.addView(b);
        return w;
    }

    // ---- bookmarks ----

    private View saved() {
        List<Content.Page> ps = new ArrayList<>();
        for (String id : store().bookmarks) {
            Content.Page p = content().page(id);
            if (p != null) ps.add(p);
        }
        ListView l = list(a);
        l.addHeaderView(title("المحفوظات", null), null, false);
        if (ps.isEmpty()) l.addFooterView(Ui.empty(a, "لم تحفظ شيئًا بعد. افتح أي صفحة ثم اضغط «حفظ» على اليمين."), null, false);
        l.setAdapter(new Rows(ps.size()) {
            @Override
            View row(int i) {
                Content.Page p = ps.get(i);
                return entry(R.drawable.ic_saved, "إزالة من المحفوظات", ArabicText.excerpt(p.body, 90), p.chapter.book.title + " ‹ " + p.chapter.title, () -> {
                    int at = store().bookmarks.indexOf(p.id());
                    store().toggleBookmark(p.id());
                    render();
                    a.say("أُزيلت من المحفوظات", "تراجع", () -> {
                        store().bookmarks.add(Math.max(0, Math.min(at, store().bookmarks.size())), p.id());
                        store().saveBookmarks();
                        render();
                    });
                });
            }
        });
        l.setOnItemClickListener((p, v, i, id) -> {
            int k = i - l.getHeaderViewsCount();
            if (k >= 0 && k < ps.size()) a.push(new ReaderScreen(a, ps.get(k), null));
        });
        return l;
    }

    // ---- notes ----

    private View notes() {
        List<Store.Note> ns = store().notes;
        ListView l = list(a);
        LinearLayout h = Ui.col(a);
        h.addView(title("الملاحظات", null));
        h.addView(Ui.item(a, R.drawable.ic_add, "ملاحظة جديدة", Theme.accent, v -> a.push(new NoteScreen(a, 0, ""))), Ui.lp(Ui.MATCH, Ui.WRAP));
        l.addHeaderView(h, null, false);
        if (ns.isEmpty()) l.addFooterView(Ui.empty(a, "دوّن فائدة هنا، أو من داخل أي صفحة بزر «ملاحظة»."), null, false);
        l.setAdapter(new Rows(ns.size()) {
            @Override
            View row(int i) {
                Store.Note n = ns.get(i);
                Content.Page p = content().page(n.page);
                String when = ArabicText.digits(DateFormat.format("yyyy/M/d  H:mm", n.time).toString());
                return entry(R.drawable.ic_edit, "تعديل", ArabicText.excerpt(n.text, 90), p == null ? when : p.chapter.title + "  ·  " + when,
                        () -> a.push(new NoteScreen(a, n.id, n.page)));
            }
        });
        l.setOnItemClickListener((p, v, i, id) -> {
            int k = i - l.getHeaderViewsCount();
            if (k >= 0 && k < ns.size()) a.push(new NoteScreen(a, ns.get(k).id, ns.get(k).page));
        });
        return l;
    }

    // ---- shared rows ----

    private abstract static class Rows extends BaseAdapter {
        private final int n;
        Rows(int n) { this.n = n; }
        abstract View row(int i);
        @Override public int getCount() { return n; }
        @Override public Object getItem(int i) { return i; }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int i, View v, ViewGroup g) { return row(i); }
    }

    /** Text with its place in the book; the row button sits on the right. */
    private View entry(int icon, String iconLabel, String text, String path, Runnable onIcon) {
        LinearLayout r = Ui.row(a);
        r.setPadding(Ui.dp(a, 20), Ui.dp(a, 8), Ui.dp(a, 2), Ui.dp(a, 10));
        ImageView ic = Ui.icon(a, icon, Theme.accent);
        ic.setContentDescription(iconLabel);
        ic.setBackground(Ui.touch(a, null, 24));
        ic.setFocusable(false);
        ic.setOnClickListener(v -> onIcon.run());
        r.addView(ic, Ui.lp(Ui.dp(a, 48), Ui.dp(a, 48)));
        LinearLayout c = Ui.col(a);
        TextView t = Ui.text(a, text, 20, Theme.naskh, Theme.text);
        t.setMaxLines(2);
        c.addView(t);
        c.addView(Ui.text(a, path, 12.5f, Theme.kufi, Theme.muted));
        LinearLayout.LayoutParams p = Ui.grow();
        p.setMarginStart(Ui.dp(a, 6));
        r.addView(c, p);
        r.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        return r;
    }
}
