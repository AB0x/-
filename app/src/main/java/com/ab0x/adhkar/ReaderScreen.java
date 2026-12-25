package com.ab0x.adhkar;

import android.text.Layout;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Arrays;
import java.util.List;

/** One page of the book. */
final class ReaderScreen extends Screen implements SwipeFrame.Listener {
    Content.Page page;
    private final String query;
    private SwipeFrame frame;
    private TextView title, text, notes, counter, path;
    private float size;

    ReaderScreen(MainActivity a, Content.Page p, String query) {
        super(a);
        page = p;
        this.query = query;
    }

    @Override
    View build() {
        LinearLayout v = Ui.col(a);
        frame = new SwipeFrame(a, this);
        v.addView(frame, new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f));
        LinearLayout f = Ui.row(a);
        f.setPadding(Ui.dp(a, 20), 0, Ui.dp(a, 12), 0);
        f.setMinimumHeight(Ui.dp(a, 44));
        f.setBackground(Ui.touch(a, null, 0));
        counter = Ui.text(a, "", 14, Theme.kufiBold, Theme.accent);
        LinearLayout.LayoutParams p = Ui.lp(Ui.WRAP, Ui.WRAP);
        p.setMarginEnd(Ui.dp(a, 14));
        f.addView(counter, p);
        path = Ui.text(a, "", 12.5f, Theme.kufi, Theme.muted);
        path.setSingleLine(true);
        path.setEllipsize(android.text.TextUtils.TruncateAt.END);
        f.addView(path, Ui.grow());
        f.setOnClickListener(x -> a.home(HomeScreen.INDEX, page.chapter.book.id));
        v.addView(f, Ui.lp(Ui.MATCH, Ui.WRAP));
        size = store().textSize();
        return v;
    }

    @Override
    void onShow() {
        size = store().textSize();
        View old = frame.getChildAt(0);
        int y = old == null ? 0 : old.getScrollY();
        show(0);
        View now = frame.getChildAt(0);
        if (y > 0) now.post(() -> now.scrollTo(0, y));
    }

    @Override
    List<Rail.Item> rail() {
        boolean saved = store().bookmarked(page.id());
        return Arrays.asList(
                new Rail.Item(R.drawable.ic_shortcuts, "المختصرات", this::shortcutsHere).primary(),
                new Rail.Item(R.drawable.ic_index, "الفهرس", () -> a.home(HomeScreen.INDEX, page.chapter.book.id)),
                new Rail.Item(R.drawable.ic_next, "التالي", () -> turn(1)).enabled(content().step(page, 1) != null),
                new Rail.Item(R.drawable.ic_prev, "السابق", () -> turn(-1)).enabled(content().step(page, -1) != null),
                new Rail.Item(saved ? R.drawable.ic_saved : R.drawable.ic_save, saved ? "محفوظة" : "حفظ", () -> {
                    store().toggleBookmark(page.id());
                    a.tick(a.rail);
                    a.refreshRail();
                }).on(saved),
                new Rail.Item(R.drawable.ic_note, "ملاحظة", this::note).on(store().noteForPage(page.id()) != null));
    }

    @Override
    List<Rail.Item> tools() {
        return Arrays.asList(
                back(),
                new Rail.Item(R.drawable.ic_text, "الشكل", () -> Customize.open(a, Customize.TEXT)),
                new Rail.Item(R.drawable.ic_share, "مشاركة", () -> a.share(asText(page))),
                new Rail.Item(R.drawable.ic_copy, "نسخ", () -> a.copy(asText(page))));
    }

    /** The shared list, plus one row to add or remove the chapter being read. */
    private void shortcutsHere() {
        boolean was = a.panel.open();
        a.openShortcuts();
        if (was) return;
        Content.Chapter c = page.chapter;
        boolean in = store().shortcutFor(c.id) != null;
        a.panel.footer(Ui.item(a, in ? R.drawable.ic_delete : R.drawable.ic_add, in ? "إزالة هذا الفصل" : "إضافة هذا الفصل", Theme.accent, v -> {
            boolean now = store().toggleShortcut(c.id, c.title);
            Launcher.sync(a);
            a.panel.close(true);
            a.say(now ? "أُضيف إلى المختصرات" : "أُزيل من المختصرات", null, null);
        }));
    }

    static String asText(Content.Page p) {
        StringBuilder b = new StringBuilder(p.heading()).append("\n\n").append(p.body);
        if (!p.notes.isEmpty()) b.append("\n\n").append(p.notes);
        return b.toString();
    }

    @Override
    public boolean turn(int d) {
        Content.Page n = content().step(page, d);
        if (n == null) return false;
        a.panel.close(false);
        page = n;
        show(d);
        a.refreshRail();
        return true;
    }

    @Override
    public void zoom(float f, boolean end) {
        size = Math.max(16, Math.min(44, size * f));
        applySize();
        if (end) store().textSize(Math.round(size));
    }

    private void applySize() {
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, Math.max(20, size * 0.95f));
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        if (notes != null) notes.setTextSize(TypedValue.COMPLEX_UNIT_SP, Math.max(15, size * 0.74f));
        for (TextView t : new TextView[]{text, notes}) {
            if (t == null) continue;
            Theme.ink(t);
            t.setText(t.getText()); // selectable text keeps an old drawing unless it is set again
            // A leftover cursor would make the page jump to it on the next draw.
            if (t.getText() instanceof android.text.Spannable) android.text.Selection.removeSelection((android.text.Spannable) t.getText());
        }
    }

    private void show(int d) {
        ScrollView s = Ui.scroll(a);
        s.setFillViewport(true);
        LinearLayout v = Ui.col(a);
        v.setPadding(Ui.dp(a, 20), Ui.dp(a, 18), Ui.dp(a, 12), Ui.dp(a, 28));

        title = Ui.text(a, page.heading(), 22, Theme.display, Theme.accent);
        title.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        LinearLayout.LayoutParams p = Ui.lp(Ui.MATCH, Ui.WRAP);
        p.bottomMargin = Ui.dp(a, 2);
        v.addView(title, p);
        LinearLayout.LayoutParams rule = Ui.lp(Ui.MATCH, Ui.dp(a, 20));
        rule.bottomMargin = Ui.dp(a, 14);
        v.addView(new Inlay.Rule(a), rule);
        if (!page.sub.isEmpty()) {
            TextView u = Ui.text(a, page.sub, 19, Theme.naskh, Theme.accent);
            u.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            LinearLayout.LayoutParams l = Ui.lp(Ui.MATCH, Ui.WRAP);
            l.bottomMargin = Ui.dp(a, 16);
            v.addView(u, l);
        }

        text = Ui.text(a, styled(page.body), size, Theme.naskh, Theme.text);
        text.setTextIsSelectable(true);
        text.setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE);
        text.setLineSpacing(0, store().spacing() / 100f);
        text.setHighlightColor(Theme.dark ? 0x665CCB97 : 0x550F7A4A);
        v.addView(text, Ui.lp(Ui.MATCH, Ui.WRAP));

        notes = null;
        if (!page.notes.isEmpty()) {
            LinearLayout.LayoutParams l = Ui.lp(Ui.dp(a, 120), Ui.dp(a, 1));
            l.setMargins(0, Ui.dp(a, 22), 0, Ui.dp(a, 10));
            l.gravity = Gravity.START;
            View hair = new View(a);
            int ac = Theme.accent & 0xFFFFFF;
            hair.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.RIGHT_LEFT, new int[]{0x80000000 | ac, ac}));
            v.addView(hair, l);
            notes = Ui.text(a, styled(page.notes), size * 0.74f, Theme.naskh, Theme.muted);
            notes.setTextIsSelectable(true);
            notes.setLineSpacing(0, store().spacing() / 100f);
            notes.setHighlightColor(text.getHighlightColor());
            v.addView(notes, Ui.lp(Ui.MATCH, Ui.WRAP));
        }
        if (!page.no.isEmpty()) {
            TextView n = Ui.text(a, "[ " + page.no + " ]", 16, Theme.naskh, Theme.accent);
            n.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            LinearLayout.LayoutParams l = Ui.lp(Ui.MATCH, Ui.WRAP);
            l.topMargin = Ui.dp(a, 20);
            v.addView(n, l);
        }
        Store.Note mine = store().noteForPage(page.id());
        if (mine != null) {
            LinearLayout k = Ui.col(a);
            k.setPadding(Ui.dp(a, 14), Ui.dp(a, 10), Ui.dp(a, 14), Ui.dp(a, 12));
            k.setBackground(Ui.touch(a, Ui.round(Theme.surface, Ui.dp(a, 18)), 18));
            k.addView(Ui.text(a, "ملاحظتي", 13, Theme.kufiBold, Theme.accent));
            k.addView(Ui.text(a, mine.text, 18, Theme.naskh, Theme.text));
            k.setOnClickListener(x -> note());
            LinearLayout.LayoutParams l = Ui.lp(Ui.MATCH, Ui.WRAP);
            l.topMargin = Ui.dp(a, 24);
            v.addView(k, l);
        }
        s.addView(v, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        applySize();
        frame.setPage(s, d);
        counter.setText(ArabicText.digits(page.index + 1) + " من " + ArabicText.digits(page.chapter.pages.size()));
        path.setText(page.chapter.book.title + " ‹ " + page.chapter.title);
    }

    /** Brackets and ayah signs: green, and kept fine when the letters are thickened, or their inside would fill up. */
    private static final class Mark extends ForegroundColorSpan {
        Mark() { super(Theme.accent); }
        @Override
        public void updateDrawState(android.text.TextPaint p) {
            super.updateDrawState(p);
            p.setStrokeWidth(Math.min(p.getStrokeWidth(), p.getTextSize() * 0.012f));
        }
    }

    /** Colour only: ﴿ ﴾ and ayah signs in green, search matches highlighted. The characters stay as stored. */
    private CharSequence styled(String s) {
        SpannableString r = new SpannableString(s);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c != '\uFD3F' && c != '\uFD3E' && c != '\u06DD') continue;
            int e = i + 1;
            while (c == '\u06DD' && e < s.length() && s.charAt(e) >= '\u0660' && s.charAt(e) <= '\u0669') e++;
            r.setSpan(new Mark(), i, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (query != null) for (int[] m : ArabicText.find(s, ArabicText.forms(s), query))
            r.setSpan(new BackgroundColorSpan(Theme.mark), m[0], m[1], Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return r;
    }

    private void note() {
        Store.Note n = store().noteForPage(page.id());
        a.push(new NoteScreen(a, n == null ? 0 : n.id, page.id()));
    }

    /** New size, thickness, face or spacing from the customise panel, applied to the page as it stands. */
    void restyle() {
        size = store().textSize();
        for (TextView t : new TextView[]{text, notes}) {
            if (t == null) continue;
            t.setTypeface(Theme.naskh);
            t.setLineSpacing(0, store().spacing() / 100f);
        }
        View s = frame.getChildAt(0);
        int y = s.getScrollY(); // setting selectable text again can nudge the page; keep the reader's place
        applySize();
        s.post(() -> s.scrollTo(0, y));
    }
}
