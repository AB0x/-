package com.ab0x.adhkar;

import android.content.Context;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * The one place for buttons: a slim strip on the right. The main group hangs from its first button, which stays at the same
 * height on every screen so the thumb always finds it; occasional tools sit in a second group above.
 */
final class Rail extends ScrollView {
    static final class Item {
        final int icon;
        final String label;
        final Runnable run;
        boolean on, enabled = true, primary;

        Item(int icon, String label, Runnable run) { this.icon = icon; this.label = label; this.run = run; }
        Item on(boolean v) { on = v; return this; }
        Item enabled(boolean v) { enabled = v; return this; }
        Item primary() { primary = true; return this; }
    }

    static final int GAP = 7; // space each side of the strip
    static final int SLIM = 40, WIDE = 120, LONG = 50; // limits of the user's sizes
    private static final int SLOTS = 6;
    private final LinearLayout col;
    private int width, icon, gap;
    private float label, toolLabel;
    private int room, lift;
    private boolean tight;
    private View hang, strip;
    private List<Item> main, tools;
    /** Told whenever the strip has moved or changed size. */
    Runnable moved;

    Rail(Context c) {
        super(c);
        setFillViewport(true);
        setVerticalScrollBarEnabled(false);
        setClipToPadding(false);
        col = Ui.col(c);
        col.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        col.setClipToPadding(false);
        col.setClipChildren(false);
        addView(col, new LayoutParams(Ui.MATCH, Ui.WRAP));
        measureUp();
    }

    /** Width of the strip in dp: the user's width times the overall size, never more than about a third of the screen. */
    private static int width(Context c) {
        Store s = Store.get(c);
        int most = Math.min(132, Math.round(c.getResources().getConfiguration().screenWidthDp * 0.36f));
        return Math.max(34, Math.min(most, Math.round(s.barWidth() * s.barScale() / 100f)));
    }

    /** Reads the user's sizes. Labels shrink with a slim strip and disappear when they could no longer be read. */
    private void measureUp() {
        Store s = Store.get(getContext());
        float k = s.barScale() / 100f;
        width = width(getContext());
        icon = Math.min(Math.round(s.barIcon() * k), width - 14);
        gap = Math.min(6, s.barGap());
        label = 0;
        tight = false;
        if (s.barLabels()) {
            Paint p = new Paint();
            p.setTypeface(Theme.kufiBold);
            p.setTextSize(100);
            float wide = width - 4, one = p.measureText("المختصرات") / 100f, f = getResources().getConfiguration().fontScale;
            label = Math.min(Math.max(9.5f, 11.5f * k), wide / one / f);
            if (label < 8.5f) label = 0;
            tight = room > 0 && Ui.dp(getContext(), group() + 16) > room; // a phone on its side: icons alone fit
            if (tight) label = 0;
        }
        gap = Math.min(s.barGap(), Math.max(gap, longest()));
        toolLabel = label;
        int all = Ui.dp(getContext(), group() + 4 * slot(true) + 16 + 12 + 16) + lift;
        if (room > 0 && all > room) toolLabel = 0; // the second group gives way first, so everything stays on screen
    }

    /** The most space between buttons that this screen has room for. */
    int longest() {
        if (room <= 0) return LONG;
        int was = gap;
        gap = 0;
        float free = (room - lift) / getResources().getDisplayMetrics().density - 16 - group();
        gap = was;
        return Math.max(0, Math.min(LONG, (int) (free / SLOTS)));
    }

    static int space(Context c) { return width(c) + 2 * GAP; }

    /** room: height in pixels between the system bars, keyboard not counted. */
    void pad(int bottom, int lift, int room) {
        int g = Ui.dp(getContext(), 8);
        this.room = room;
        this.lift = lift;
        int was = group() * 1000 + width;
        float names = toolLabel;
        measureUp();
        if ((was != group() * 1000 + width || names != toolLabel) && main != null) set(main, tools);
        col.setPadding(0, g, 0, bottom + g + (tight ? 0 : lift));
    }

    /** Applies new sizes from the customise panel at once. */
    void restyle() {
        measureUp();
        getLayoutParams().width = Ui.dp(getContext(), space(getContext()));
        requestLayout();
        if (main != null) set(main, tools);
    }

    /** Top left corner of the main strip, in this view's coordinates. */
    void corner(Rect r) {
        r.set(0, 0, 0, 0);
        if (strip == null || strip.getParent() == null) return;
        offsetDescendantRectToMyCoords(strip, r);
        r.offset(0, -getScrollY());
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (moved != null) moved.run();
    }

    @Override
    protected void onScrollChanged(int l, int t, int ol, int ot) {
        super.onScrollChanged(l, t, ol, ot);
        if (moved != null) moved.run();
    }

    private static int high(float label) { return label == 0 ? 0 : Math.round(label * 1.5f); }
    /** The round first button. It stops growing with the strip, so a wide strip is a wide strip and not one big button. */
    private int circle() { return Math.min(width - 12, icon + 26); }
    private int slot(boolean tool) { return tool ? icon + 11 + high(toolLabel) : icon + 7 + high(label) + gap; }
    private int firstSlot() { return circle() + 2 + high(label) + gap; }
    private int group() { return firstSlot() + (SLOTS - 1) * slot(false) + 16; }

    void set(List<Item> main, List<Item> tools) {
        this.main = main;
        this.tools = tools;
        col.removeAllViews();
        Context c = getContext();
        if (!tools.isEmpty()) {
            LinearLayout.LayoutParams p = Ui.lp(Ui.dp(c, width), Ui.WRAP);
            p.bottomMargin = Ui.dp(c, 12);
            col.addView(strip(tools, true), p);
        }
        LinearLayout hang = Ui.col(c);
        this.hang = hang;
        hang.setClipChildren(false);
        hang.setMinimumHeight(Ui.dp(c, group()));
        hang.addView(strip = strip(main, false), Ui.lp(Ui.dp(c, width), Ui.WRAP));
        col.addView(hang, Ui.lp(Ui.dp(c, width), Ui.WRAP));
        post(() -> scrollTo(0, this.hang.getTop() - Ui.dp(c, 8))); // on a short screen, start at the main group
    }

    private LinearLayout strip(List<Item> items, boolean tool) {
        Context c = getContext();
        LinearLayout s = Ui.col(c);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{Theme.capA, Theme.capB});
        g.setCornerRadius(Ui.dp(c, Math.min(width / 2f, 34)));
        g.setStroke(Ui.dp(c, 1), Theme.capLine);
        s.setBackground(g);
        s.setClipToOutline(true);
        s.setElevation(Ui.dp(c, 5));
        if (Build.VERSION.SDK_INT >= 28) {
            s.setOutlineSpotShadowColor(Theme.shade);
            s.setOutlineAmbientShadowColor(Theme.shade);
        }
        s.setPadding(0, Ui.dp(c, 6), 0, Ui.dp(c, 10));
        for (Item it : items) s.addView(button(it, tool), Ui.lp(Ui.MATCH, Ui.dp(c, it.primary ? firstSlot() : slot(tool))));
        return s;
    }

    private View button(Item it, boolean tool) {
        Context c = getContext();
        float label = tool ? toolLabel : this.label;
        LinearLayout b = Ui.col(c);
        b.setGravity(Gravity.CENTER);
        boolean lit = it.on || it.primary;
        ImageView ic = Ui.icon(c, it.icon, it.primary ? Theme.spine : lit ? Theme.onSpine : Theme.onSpineDim);
        ic.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int w = it.primary ? circle() : Math.min(width - 14, icon + 34), h = it.primary ? circle() : icon + 6, px = Ui.dp(c, (w - icon) / 2f), py = Ui.dp(c, (h - icon) / 2f);
        ic.setPadding(px, py, px, py);
        if (it.primary) {
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{Theme.dotA, Theme.dotB});
            g.setShape(GradientDrawable.OVAL);
            ic.setBackground(g);
            ic.setElevation(Ui.dp(c, 2));
        } else if (it.on) ic.setBackground(Ui.round(Theme.spineSel, 99999));
        b.addView(ic, Ui.lp(Ui.dp(c, w), Ui.dp(c, h)));
        if (label > 0) {
            TextView t = Ui.text(c, it.label, label, lit ? Theme.kufiBold : Theme.kufi, lit ? Theme.onSpine : Theme.onSpineDim);
            t.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            t.setGravity(Gravity.CENTER);
            t.setIncludeFontPadding(false);
            t.setSingleLine(true);
            LinearLayout.LayoutParams p = Ui.lp(Ui.MATCH, Ui.dp(c, high(label) + 2));
            if (it.primary) p.topMargin = Ui.dp(c, 2);
            b.addView(t, p);
        }
        b.setContentDescription(it.label);
        b.setSelected(it.on);
        b.setBackground(Ui.touch(c, null, Math.min(width / 2f, 34), 0x33FFFFFF));
        b.setEnabled(it.enabled);
        b.setAlpha(it.enabled ? 1f : 0.35f);
        b.setOnClickListener(v -> it.run.run());
        return b;
    }
}
