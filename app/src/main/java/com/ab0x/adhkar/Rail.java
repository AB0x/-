package com.ab0x.adhkar;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** The one place for buttons: a spine on the right edge, stacked from the bottom where the right thumb rests. */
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

    static final int WIDTH = 72;
    private final LinearLayout col;

    Rail(Context c) {
        super(c);
        setFillViewport(true);
        setVerticalScrollBarEnabled(false);
        setBackgroundColor(Theme.spine);
        col = Ui.col(c);
        col.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        addView(col, new LayoutParams(Ui.MATCH, Ui.WRAP));
    }

    void pad(int bottom) { col.setPadding(0, Ui.dp(getContext(), 8), 0, bottom + Ui.dp(getContext(), 14)); }

    void set(List<Item> items) {
        col.removeAllViews();
        Context c = getContext();
        for (Item it : items) {
            LinearLayout b = Ui.col(c);
            b.setGravity(Gravity.CENTER);
            boolean lit = it.on || it.primary;
            ImageView ic = Ui.icon(c, it.icon, it.primary ? Theme.spine : lit ? Theme.onSpine : Theme.onSpineDim);
            if (it.primary) ic.setBackground(Ui.round(Theme.onSpine, 99999));
            else if (it.on) ic.setBackground(Ui.round(Theme.spineSel, 99999));
            b.addView(ic, Ui.lp(Ui.dp(c, it.primary ? 52 : 48), Ui.dp(c, it.primary ? 52 : 30)));
            TextView t = Ui.text(c, it.label, 13, lit ? Theme.kufiBold : Theme.kufi, lit ? Theme.onSpine : Theme.onSpineDim);
            t.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            t.setMaxLines(1);
            b.addView(t, Ui.lp(Ui.WRAP, Ui.WRAP));
            b.setPadding(0, Ui.dp(c, 5), 0, Ui.dp(c, 5));
            b.setMinimumHeight(Ui.dp(c, 60));
            b.setContentDescription(it.label);
            b.setSelected(it.on);
            b.setBackground(Ui.touch(c, null, 12));
            b.setEnabled(it.enabled);
            b.setAlpha(it.enabled ? 1f : 0.35f);
            b.setOnClickListener(v -> it.run.run());
            col.addView(b, Ui.lp(Ui.MATCH, Ui.WRAP));
        }
        post(() -> scrollTo(0, col.getHeight())); // on a short screen, start at the thumb end
    }
}
