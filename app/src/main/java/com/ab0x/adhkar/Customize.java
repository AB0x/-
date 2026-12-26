package com.ab0x.adhkar;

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
        b = a.panel.begin(t == TEXT ? "النص" : t == BAR ? "شريط الأزرار" : "الخلفية والألوان", false);
        a.railOverride = () -> Arrays.asList(
                new Rail.Item(R.drawable.ic_check, "تم", () -> a.panel.close(true)).primary(),
                new Rail.Item(R.drawable.ic_text, "النص", () -> show(TEXT)).on(tab == TEXT),
                new Rail.Item(R.drawable.ic_bar, "الشريط", () -> show(BAR)).on(tab == BAR),
                new Rail.Item(R.drawable.ic_palette, "الألوان", () -> show(COLORS)).on(tab == COLORS));
        a.refreshRail();
        a.panel.onClose(() -> {
            if (a.panel.customizing()) return; // only moved to another tab
            a.railOverride = null;
            a.grip(null);
            a.restyled();
        });
        a.panel.customizing(true);
        a.grip(null);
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

    private SeekBar wide, tall, icons;

    private void bar() {
        Runnable settle = () -> { // the card moves only when the finger lifts, so the slider stays still under it
            a.layout();
            sync();
        };
        TextView n = Ui.text(a, "اسحب المقبض عند زاوية الشريط: يمينًا ويسارًا للعرض، وأعلى وأسفل للطول.", 13, Theme.kufi, Theme.muted);
        n.setPadding(Ui.dp(a, 18), 0, Ui.dp(a, 18), Ui.dp(a, 6));
        b.addView(n);
        slider("حجم الشريط كله", 70, 170, st().barScale(), v -> ArabicText.digits(v) + "٪", v -> { st().set("barScale", v); a.rail.restyle(); }, settle);
        wide = slider("عرض الشريط", Rail.SLIM, Rail.WIDE, st().barWidth(), ArabicText::digits, v -> {
            st().set("barWidth", v);
            if (st().barIcon() > v - 14) st().set("barIcon", v - 14); // icons give way to a slimmer strip
            a.rail.restyle();
        }, settle);
        tall = slider("طول الشريط", 0, Rail.LONG, st().barGap(), ArabicText::digits, v -> { st().set("barGap", v); a.rail.restyle(); }, settle);
        icons = slider("حجم الأيقونات", 20, 48, st().barIcon(), ArabicText::digits, v -> {
            st().set("barIcon", v);
            if (st().barWidth() < v + 14) st().set("barWidth", v + 14); // and the strip grows with bigger ones
            a.rail.restyle();
        }, settle);
        slider("البعد عن أسفل الشاشة", 0, 240, st().barLift(), ArabicText::digits, v -> { st().set("barLift", v); a.padRail(); }, settle);
        sync();
        boolean on = st().barLabels();
        check("أسماء الأزرار", on, () -> {
            st().set("barLabels", !on);
            a.rail.restyle();
            show(BAR);
        });
        n = Ui.text(a, "تختفي الأسماء وحدها إذا ضاق الشريط عنها.", 12.5f, Theme.kufi, Theme.muted);
        n.setPadding(Ui.dp(a, 18), 0, Ui.dp(a, 18), Ui.dp(a, 12));
        b.addView(n);
        a.grip(new Grip(a, () -> {
            if (st().barIcon() > st().barWidth() - 14) st().set("barIcon", st().barWidth() - 14);
            a.rail.restyle();
            sync();
        }, settle));
    }

    /** Sliders show what the handle, or another slider, has just changed. */
    private void sync() {
        tall.setMax(Math.max(1, a.rail.longest()));
        tall.setProgress(Math.min(st().barGap(), a.rail.longest()));
        wide.setProgress(st().barWidth());
        icons.setProgress(st().barIcon());
    }

    // ---- colours ----

    private static final String[] GROUNDS = {"فاتح", "داكن", "بيج مريح للعين", "مخطوطة قديمة", "حسب الجوال: فاتح أو داكن"};
    private static final int[] GROUND_ID = {1, 2, 3, 4, 0};

    private void colors() {
        for (int i = 0; i < GROUNDS.length; i++) {
            int id = GROUND_ID[i];
            swatch(GROUNDS[i], st().theme() == id, ground(id), () -> {
                if (st().theme() == id) return;
                st().theme(id);
                again();
            });
        }
        if (Theme.look >= Theme.BEIGE) return; // these two have colours of their own
        TextView h = Ui.text(a, "درجة اللون", 15, Theme.kufiBold, Theme.accent);
        h.setPadding(Ui.dp(a, 18), Ui.dp(a, 12), Ui.dp(a, 18), Ui.dp(a, 4));
        b.addView(h);
        for (int i = 0; i < Theme.PALETTES.length; i++) {
            int k = i;
            swatch(Theme.PALETTES[i], st().palette() == i, new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{Theme.tone(i, 0), Theme.tone(i, 1)}), () -> {
                st().set("palette", k);
                Theme.load(a);
                a.pearl.refresh();
                show(COLORS);
            });
        }
        boolean m = st().motion();
        check("تدرّج يتغيّر ببطء", m, () -> {
            st().set("motion", !m);
            a.pearl.refresh();
            show(COLORS);
        });
    }

    private GradientDrawable ground(int id) {
        int[] c = id == 1 ? new int[]{0xFFFFFFFF, 0xFFF1F3F3} : id == 2 ? new int[]{0xFF24282A, 0xFF111413} : id == 3 ? new int[]{0xFFF8F0DF, 0xFFF1E5CD}
                : id == 4 ? new int[]{0xFFEBD8AC, 0xFFC79E62} : new int[]{0xFFFFFFFF, 0xFFFFFFFF, 0xFF111413, 0xFF111413};
        return new GradientDrawable(id == 0 ? GradientDrawable.Orientation.LEFT_RIGHT : GradientDrawable.Orientation.TL_BR, c);
    }

    private void swatch(String name, boolean on, GradientDrawable g, Runnable pick) {
        LinearLayout r = Ui.item(a, 0, name, Theme.text, v -> pick.run());
        r.setMinimumHeight(Ui.dp(a, 50));
        r.setSelected(on);
        g.setShape(GradientDrawable.OVAL);
        g.setStroke(Ui.dp(a, on ? 2.5f : 1), on ? Theme.accent : Theme.muted & 0x66FFFFFF);
        View c = new View(a);
        c.setBackground(g);
        LinearLayout.LayoutParams p = Ui.lp(Ui.dp(a, 34), Ui.dp(a, 34));
        p.setMarginEnd(Ui.dp(a, 14));
        r.addView(c, 0, p);
        b.addView(r, Ui.lp(Ui.MATCH, Ui.WRAP));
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

    private SeekBar slider(String name, int min, int max, int value, IntFunction<String> show, IntConsumer change, Runnable end) {
        return Ui.slider(a, b, name, min, max, value, show, change, end);
    }
}
