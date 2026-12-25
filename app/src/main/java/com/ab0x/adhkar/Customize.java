package com.ab0x.adhkar;

import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.Arrays;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;

/** Text, button strip and colours, changed live over the page being read. Its tabs take over the strip while it is open. */
final class Customize {
    static final int TEXT = 0, BAR = 1, COLORS = 2;
    private final MainActivity a;
    private int tab;
    private TextView sample;
    private LinearLayout b;

    private Customize(MainActivity a) { this.a = a; }

    static void open(MainActivity a, int tab) { new Customize(a).show(tab); }

    private Store st() { return Store.get(a); }

    private void show(int t) {
        tab = t;
        sample = null;
        b = a.panel.begin(t == TEXT ? "النص" : t == BAR ? "شريط الأزرار" : "الألوان", false);
        a.railOverride = () -> Arrays.asList(
                new Rail.Item(R.drawable.ic_check, "تم", () -> a.panel.close(true)).primary(),
                new Rail.Item(R.drawable.ic_text, "النص", () -> show(TEXT)).on(tab == TEXT),
                new Rail.Item(R.drawable.ic_bar, "الشريط", () -> show(BAR)).on(tab == BAR),
                new Rail.Item(R.drawable.ic_palette, "الألوان", () -> show(COLORS)).on(tab == COLORS));
        a.refreshRail();
        a.panel.onClose(() -> {
            if (a.panel.customizing()) return; // only moved to another tab
            a.railOverride = null;
            a.restyled();
        });
        a.panel.customizing(true);
        if (t == TEXT) text();
        else if (t == BAR) bar();
        else colors();
        a.panel.footer(Ui.item(a, R.drawable.ic_restore, "استعادة الشكل الأول", Theme.muted, v -> {
            st().resetLook();
            Theme.load(a);
            again();
        }));
    }

    /** Rebuilds everything and comes back to the same tab: needed when dark mode or all values change. */
    private void again() {
        int t = tab;
        a.panel.customizing(false);
        a.railOverride = null;
        a.rebuild();
        open(a, t);
    }

    // ---- text ----

    private void text() {
        boolean reading = a.top() instanceof ReaderScreen;
        if (!reading) {
            sample = Ui.text(a, ArabicText.excerpt(Content.get(a).page(Content.get(a).chapters.get(Math.min(4, Content.get(a).chapters.size() - 1)).id + "#0").body, 46), st().textSize(), Theme.naskh, Theme.text);
            sample.setPadding(Ui.dp(a, 18), 0, Ui.dp(a, 18), Ui.dp(a, 4));
            sample.setMinHeight(Ui.dp(a, 96));
            b.addView(sample);
        }
        slider("سُمك الخط", 0, 10, st().weight(), ArabicText::digits, v -> { st().set("weight", v); textChanged(); }, null);
        slider("حجم الخط", 16, 44, st().textSize(), ArabicText::digits, v -> { st().textSize(v); textChanged(); }, null);
        slider("تباعد الأسطر", 90, 160, st().spacing(), v -> ArabicText.digits(v) + "٪", v -> { st().set("spacing", v); textChanged(); }, null);
        String[] f = {"خط أميري", "خط أعرض"};
        for (int i = 0; i < 2; i++) {
            int k = i;
            choice(f[i], st().face() == i, () -> {
                st().set("face", k);
                Theme.load(a);
                textChanged();
                show(TEXT);
            });
        }
    }

    private void textChanged() {
        Theme.load(a);
        if (a.top() instanceof ReaderScreen) ((ReaderScreen) a.top()).restyle();
        if (sample != null) {
            sample.setTypeface(Theme.naskh);
            sample.setTextSize(st().textSize());
            sample.setLineSpacing(0, st().spacing() / 100f);
            Theme.ink(sample);
        }
    }

    // ---- button strip ----

    private void bar() {
        Runnable settle = a::layout; // the card moves only when the finger lifts, so the slider stays still under it
        slider("عرض الشريط", 46, 84, st().barWidth(), ArabicText::digits, v -> { st().set("barWidth", v); a.rail.restyle(); }, settle);
        slider("حجم الأيقونات", 20, 38, st().barIcon(), ArabicText::digits, v -> { st().set("barIcon", v); a.rail.restyle(); }, settle);
        slider("ارتفاع الأزرار", 0, 240, st().barLift(), ArabicText::digits, v -> { st().set("barLift", v); a.padRail(); }, settle);
        boolean on = st().barLabels();
        check("أسماء الأزرار", on, () -> {
            st().set("barLabels", !on);
            a.rail.restyle();
            show(BAR);
        });
        TextView n = Ui.text(a, "تختفي الأسماء وحدها إذا ضاق الشريط عنها.", 12.5f, Theme.kufi, Theme.muted);
        n.setPadding(Ui.dp(a, 18), 0, Ui.dp(a, 18), Ui.dp(a, 12));
        b.addView(n);
    }

    // ---- colours ----

    private void colors() {
        for (int i = 0; i < Theme.PALETTES.length; i++) {
            int k = i;
            boolean on = st().palette() == i;
            LinearLayout r = Ui.item(a, 0, Theme.PALETTES[i], Theme.text, v -> {
                st().set("palette", k);
                Theme.load(a);
                a.pearl.refresh();
                show(COLORS);
            });
            r.setMinimumHeight(Ui.dp(a, 50));
            r.setSelected(on);
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{Theme.tone(i, 0), Theme.tone(i, 1)});
            g.setShape(GradientDrawable.OVAL);
            g.setStroke(Ui.dp(a, on ? 2.5f : 1), on ? Theme.accent : Theme.muted & 0x66FFFFFF);
            View c = new View(a);
            c.setBackground(g);
            LinearLayout.LayoutParams p = Ui.lp(Ui.dp(a, 34), Ui.dp(a, 34));
            p.setMarginEnd(Ui.dp(a, 14));
            r.addView(c, 0, p);
            b.addView(r, Ui.lp(Ui.MATCH, Ui.WRAP));
        }
        boolean m = st().motion();
        check("تدرّج يتغيّر ببطء", m, () -> {
            st().set("motion", !m);
            a.pearl.refresh();
            show(COLORS);
        });
        String[] n = {"فاتح أو داكن حسب الجوال", "فاتح دائمًا", "داكن دائمًا"};
        for (int i = 0; i < 3; i++) {
            int k = i;
            choice(n[i], st().theme() == i, () -> {
                st().theme(k);
                again();
            });
        }
    }

    // ---- controls ----

    private void choice(String t, boolean on, Runnable r) {
        LinearLayout i = Ui.item(a, on ? R.drawable.ic_radio_on : R.drawable.ic_radio_off, t, Theme.text, v -> r.run());
        i.setSelected(on);
        i.setMinimumHeight(Ui.dp(a, 48));
        b.addView(i, Ui.lp(Ui.MATCH, Ui.WRAP));
    }

    private void check(String t, boolean on, Runnable r) {
        LinearLayout i = Ui.item(a, on ? R.drawable.ic_box_on : R.drawable.ic_box_off, t, Theme.text, v -> r.run());
        i.setSelected(on);
        b.addView(i, Ui.lp(Ui.MATCH, Ui.WRAP));
    }

    private void slider(String name, int min, int max, int value, IntFunction<String> show, IntConsumer change, Runnable end) {
        LinearLayout c = Ui.col(a), top = Ui.row(a);
        c.setPadding(Ui.dp(a, 18), Ui.dp(a, 6), Ui.dp(a, 18), Ui.dp(a, 8));
        top.addView(Ui.text(a, name, 15, Theme.kufi, Theme.text), Ui.grow());
        TextView v = Ui.text(a, show.apply(value), 15, Theme.kufiBold, Theme.accent);
        top.addView(v, Ui.lp(Ui.WRAP, Ui.WRAP));
        c.addView(top, Ui.lp(Ui.MATCH, Ui.WRAP));
        SeekBar s = new SeekBar(a);
        s.setMin(min);
        s.setMax(max);
        s.setProgress(value);
        s.setContentDescription(name);
        s.setThumbTintList(ColorStateList.valueOf(Theme.accent));
        s.setProgressTintList(ColorStateList.valueOf(Theme.accent));
        s.setProgressBackgroundTintList(ColorStateList.valueOf(Theme.muted));
        s.setPadding(Ui.dp(a, 12), Ui.dp(a, 8), Ui.dp(a, 12), Ui.dp(a, 8));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar x, int p, boolean user) {
                v.setText(show.apply(p));
                if (user) change.accept(p);
            }
            @Override public void onStartTrackingTouch(SeekBar x) { x.getParent().requestDisallowInterceptTouchEvent(true); }
            @Override public void onStopTrackingTouch(SeekBar x) { if (end != null) end.run(); }
        });
        c.addView(s, Ui.lp(Ui.MATCH, Ui.WRAP));
        b.addView(c, Ui.lp(Ui.MATCH, Ui.WRAP));
    }
}
