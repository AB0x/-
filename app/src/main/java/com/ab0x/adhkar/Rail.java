package com.ab0x.adhkar;

import android.content.Context;
import android.graphics.Paint;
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
    private static final int SLOTS = 6;
    private final LinearLayout col;
    private int width, icon;
    private float label;
    private int room;
    private boolean tight;
    private View hang;
    private List<Item> main, tools;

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

    /** Reads the user's sizes. Labels shrink with a slim strip and disappear when they could no longer be read. */
    private void measureUp() {
        Store s = Store.get(getContext());
        width = s.barWidth();
        icon = Math.min(s.barIcon(), width - 14);
        label = 0;
        tight = false;
        if (!s.barLabels()) return;
        Paint p = new Paint();
        p.setTypeface(Theme.kufiBold);
        p.setTextSize(100);
        float wide = width - 4, one = p.measureText("المختصرات") / 100f, k = getResources().getConfiguration().fontScale;
        label = Math.min(11.5f, wide / one / k);
        if (label < 8.5f) label = 0;
        tight = room > 0 && Ui.dp(getContext(), group() + 16) > room; // a phone on its side: icons alone fit
        if (tight) label = 0;
    }

    static int space(Context c) { return Store.get(c).barWidth() + 2 * GAP; }

    /** room: height in pixels between the system bars, keyboard not counted. */
    void pad(int bottom, int lift, int room) {
        int g = Ui.dp(getContext(), 8);
        this.room = room;
        boolean was = tight;
        measureUp();
        if (was != tight && main != null) set(main, tools);
        col.setPadding(0, g, 0, bottom + g + (tight ? 0 : lift));
    }

    /** Applies new sizes from the customise panel at once. */
    void restyle() {
        measureUp();
        getLayoutParams().width = Ui.dp(getContext(), space(getContext()));
        requestLayout();
        if (main != null) set(main, tools);
    }

    private int labelHeight() { return label == 0 ? 0 : Math.round(label * 1.5f); }
    private int slot() { return icon + 13 + labelHeight(); }
    private int firstSlot() { return width - 12 + 8 + labelHeight(); }
    private int group() { return firstSlot() + (SLOTS - 1) * slot() + 16; }

    void set(List<Item> main, List<Item> tools) {
        this.main = main;
        this.tools = tools;
        col.removeAllViews();
        Context c = getContext();
        if (!tools.isEmpty()) {
            LinearLayout.LayoutParams p = Ui.lp(Ui.dp(c, width), Ui.WRAP);
            p.bottomMargin = Ui.dp(c, 12);
            col.addView(strip(tools), p);
        }
        LinearLayout hang = Ui.col(c);
        this.hang = hang;
        hang.setClipChildren(false);
        hang.setMinimumHeight(Ui.dp(c, group()));
        hang.addView(strip(main), Ui.lp(Ui.dp(c, width), Ui.WRAP));
        col.addView(hang, Ui.lp(Ui.dp(c, width), Ui.WRAP));
        post(() -> scrollTo(0, this.hang.getTop() - Ui.dp(c, 8))); // on a short screen, start at the main group
    }

    private LinearLayout strip(List<Item> items) {
        Context c = getContext();
        LinearLayout s = Ui.col(c);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{Theme.capA, Theme.capB});
        g.setCornerRadius(Ui.dp(c, width) / 2f);
        g.setStroke(Ui.dp(c, 1), 0x26FFFFFF);
        s.setBackground(g);
        s.setClipToOutline(true);
        s.setElevation(Ui.dp(c, 5));
        if (Build.VERSION.SDK_INT >= 28) {
            s.setOutlineSpotShadowColor(0xFF0A2E21);
            s.setOutlineAmbientShadowColor(0xFF0A2E21);
        }
        s.setPadding(0, Ui.dp(c, 6), 0, Ui.dp(c, 10));
        for (Item it : items) s.addView(button(it), Ui.lp(Ui.MATCH, Ui.dp(c, it.primary ? firstSlot() : slot())));
        return s;
    }

    private View button(Item it) {
        Context c = getContext();
        LinearLayout b = Ui.col(c);
        b.setGravity(Gravity.CENTER);
        boolean lit = it.on || it.primary;
        ImageView ic = Ui.icon(c, it.icon, it.primary ? Theme.spine : lit ? Theme.onSpine : Theme.onSpineDim);
        ic.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int w = it.primary ? width - 12 : width - 14, h = it.primary ? width - 12 : icon + 6, px = Ui.dp(c, (w - icon) / 2f), py = Ui.dp(c, (h - icon) / 2f);
        ic.setPadding(px, py, px, py);
        if (it.primary) {
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFFFFF8F4, 0xFFDDEDEE});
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
            LinearLayout.LayoutParams p = Ui.lp(Ui.MATCH, Ui.dp(c, labelHeight() + 2));
            if (it.primary) p.topMargin = Ui.dp(c, 2);
            b.addView(t, p);
        }
        b.setContentDescription(it.label);
        b.setSelected(it.on);
        b.setBackground(Ui.touch(c, null, width / 2f, 0x33FFFFFF));
        b.setEnabled(it.enabled);
        b.setAlpha(it.enabled ? 1f : 0.35f);
        b.setOnClickListener(v -> it.run.run());
        return b;
    }
}
