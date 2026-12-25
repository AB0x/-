package com.ab0x.adhkar;

import android.annotation.SuppressLint;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.util.Arrays;
import java.util.List;

/** Add, remove, rename, reorder and re-icon the shortcuts. The drag handle is on the right. */
final class ShortcutsScreen extends Screen {
    private LinearLayout list;
    private ScrollView scroll;

    ShortcutsScreen(MainActivity a) { super(a); }

    @Override
    View build() {
        scroll = Ui.scroll(a);
        LinearLayout v = Ui.col(a);
        v.setPadding(0, Ui.dp(a, 18), 0, Ui.dp(a, 24));
        View t = Ui.text(a, "تعديل المختصرات", 26, Theme.display, Theme.text);
        t.setPadding(Ui.dp(a, 20), 0, Ui.dp(a, 12), 0);
        v.addView(t);
        View h = Ui.text(a, "اسحب المقبض لتغيير الترتيب، واضغط على المختصر لتعديله أو حذفه.", 13, Theme.kufi, Theme.muted);
        h.setPadding(Ui.dp(a, 20), Ui.dp(a, 4), Ui.dp(a, 12), Ui.dp(a, 14));
        v.addView(h);
        list = Ui.col(a);
        v.addView(list, Ui.lp(Ui.MATCH, Ui.WRAP));
        scroll.addView(v, new FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
        return scroll;
    }

    @Override
    void onShow() { render(); }

    @Override
    void onHide() { Launcher.sync(a); }

    @Override
    List<Rail.Item> rail() {
        return Arrays.asList(
                new Rail.Item(R.drawable.ic_add, "إضافة", () -> a.push(new PickScreen(a))).primary(),
                new Rail.Item(R.drawable.ic_palette, "الشكل", () -> Customize.open(a, Customize.BAR)),
                new Rail.Item(R.drawable.ic_restore, "استعادة", this::restore),
                back());
    }

    private void render() {
        list.removeAllViews();
        if (store().shortcuts.isEmpty()) list.addView(Ui.empty(a, "القائمة فارغة. اضغط «إضافة» على اليمين لاختيار الفصول."));
        for (Store.Shortcut s : store().shortcuts) list.addView(row(s), Ui.lp(Ui.MATCH, Ui.dp(a, 68)));
    }

    @SuppressLint("ClickableViewAccessibility")
    private View row(Store.Shortcut s) {
        LinearLayout r = Ui.row(a);
        r.setPadding(Ui.dp(a, 16), 0, Ui.dp(a, 2), 0);
        r.setBackground(Ui.touch(a, null, 18));
        ImageView h = Ui.icon(a, R.drawable.ic_drag, Theme.muted);
        h.setContentDescription("تغيير ترتيب " + s.title);
        h.setOnTouchListener(new Drag(r));
        r.addView(h, Ui.lp(Ui.dp(a, 52), Ui.MATCH));
        LinearLayout.LayoutParams p = Ui.lp(Ui.dp(a, 26), Ui.dp(a, 26));
        p.setMarginEnd(Ui.dp(a, 14));
        r.addView(Ui.icon(a, Icons.res(s.icon), Theme.accent), p);
        LinearLayout c = Ui.col(a);
        android.widget.TextView t = Ui.text(a, s.title, 15, Theme.kufi, Theme.text);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        c.addView(t);
        Content.Chapter ch = content().chapter(s.target);
        String where = ch != null ? ch.book.title + (ch.title.equals(s.title) ? "" : " ‹ " + ch.title) : content().book(s.target) != null ? "كتاب كامل" : "غير موجود في النصوص الحالية";
        android.widget.TextView w = Ui.text(a, where, 12.5f, Theme.kufi, Theme.muted);
        w.setSingleLine(true);
        w.setEllipsize(android.text.TextUtils.TruncateAt.END);
        c.addView(w);
        r.addView(c, Ui.grow());
        r.setOnClickListener(v -> menu(s));
        return r;
    }

    private void menu(Store.Shortcut s) {
        LinearLayout b = a.panel.begin(s.title);
        b.addView(Ui.item(a, R.drawable.ic_edit, "تغيير الاسم", Theme.text, v -> a.panel.prompt("اسم المختصر", s.title, "حفظ الاسم", n -> {
            s.title = n;
            changed();
        })));
        b.addView(Ui.item(a, Icons.res(s.icon), "تغيير الرمز", Theme.text, v -> icons(s)));
        int i = store().shortcuts.indexOf(s);
        if (i > 0) b.addView(Ui.item(a, R.drawable.ic_up, "نقل إلى الأعلى", Theme.text, v -> move(i, i - 1)));
        if (i < store().shortcuts.size() - 1) b.addView(Ui.item(a, R.drawable.ic_down, "نقل إلى الأسفل", Theme.text, v -> move(i, i + 1)));
        b.addView(Ui.item(a, R.drawable.ic_delete, "حذف", Theme.danger, v -> {
            store().shortcuts.remove(s);
            changed();
            a.panel.close(true);
            a.say("حُذف «" + s.title + "»", "تراجع", () -> {
                store().shortcuts.add(Math.min(i, store().shortcuts.size()), s);
                changed();
            });
        }));
    }

    private void icons(Store.Shortcut s) {
        LinearLayout b = a.panel.begin("اختر رمزًا");
        GridLayout g = new GridLayout(a);
        g.setColumnCount(4);
        g.setPadding(Ui.dp(a, 12), 0, Ui.dp(a, 12), Ui.dp(a, 8));
        for (int i = 0; i < Icons.KEYS.length; i++) {
            String k = Icons.KEYS[i];
            boolean on = k.equals(s.icon);
            ImageView v = Ui.icon(a, Icons.res(k), on ? Theme.card : Theme.text);
            v.setContentDescription(Icons.NAMES[i]);
            v.setBackground(Ui.touch(a, on ? Ui.round(Theme.accent, Ui.dp(a, 14)) : null, 14));
            v.setOnClickListener(x -> {
                s.icon = k;
                changed();
                a.panel.close(true);
            });
            GridLayout.LayoutParams p = new GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
            p.width = 0;
            p.height = Ui.dp(a, 56);
            p.setGravity(Gravity.FILL_HORIZONTAL);
            g.addView(v, p);
        }
        b.addView(g, Ui.lp(Ui.MATCH, Ui.WRAP));
    }

    private void move(int from, int to) {
        List<Store.Shortcut> l = store().shortcuts;
        l.add(to, l.remove(from));
        changed();
        a.panel.close(true);
    }

    private void changed() {
        store().saveShortcuts();
        render();
    }

    private void restore() {
        LinearLayout b = a.panel.begin("استعادة القائمة الأولى؟");
        b.addView(Ui.item(a, R.drawable.ic_restore, "استعادة، ويُحذف تعديلي", Theme.danger, v -> {
            store().resetShortcuts(content());
            render();
            a.panel.close(true);
        }));
        b.addView(Ui.item(a, R.drawable.ic_close, "إبقاء قائمتي", Theme.text, v -> a.panel.close(true)));
    }

    /** Drags a row by its handle; the others slide out of the way, and the order is saved on release. */
    private final class Drag implements View.OnTouchListener {
        private final View row;
        private float y0;
        private int from, to;
        private boolean done;

        Drag(View row) { this.row = row; }

        @SuppressLint("ClickableViewAccessibility")
        @Override
        public boolean onTouch(View v, MotionEvent e) {
            // Removing the touched row sends it a cancel; without this the list would be rebuilt inside itself.
            if (done) return true;
            int h = row.getHeight();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    scroll.requestDisallowInterceptTouchEvent(true);
                    y0 = e.getRawY();
                    from = to = list.indexOfChild(row);
                    row.setBackground(Ui.round(Theme.card, Ui.dp(a, 18)));
                    row.setElevation(Ui.dp(a, 6));
                    a.tick(v);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dy = e.getRawY() - y0;
                    dy = Math.max(-from * h, Math.min((list.getChildCount() - 1 - from) * h, dy));
                    row.setTranslationY(dy);
                    int t = from + Math.round(dy / h);
                    if (t != to) {
                        to = t;
                        a.tick(v);
                        for (int j = 0; j < list.getChildCount(); j++) {
                            if (j == from) continue;
                            float ty = j > from && j <= to ? -h : j < from && j >= to ? h : 0;
                            list.getChildAt(j).animate().translationY(ty).setDuration(120).start();
                        }
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    done = true;
                    if (to != from) store().shortcuts.add(to, store().shortcuts.remove(from));
                    list.post(ShortcutsScreen.this::changed);
                    return true;
            }
            return false;
        }
    }
}
