package com.ab0x.adhkar;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Slides out from the rail and sits at the bottom right. Replaces dialogs, whose buttons would land on the left. */
final class Panel {
    private final MainActivity a;
    private final FrameLayout host;
    private FrameLayout layer;
    private LinearLayout card;
    private Runnable closed;
    private boolean customizing;

    Panel(MainActivity a, FrameLayout host) { this.a = a; this.host = host; }

    boolean open() { return layer != null; }

    /** Starts a new panel and returns the column to fill. */
    LinearLayout begin(String title) { return begin(title, true); }

    LinearLayout begin(String title, boolean dim) {
        close(false);
        Context c = a;
        layer = new FrameLayout(c);
        if (dim) layer.setBackgroundColor(Theme.scrim);
        a.hideContent(true);
        layer.setOnClickListener(v -> close(true));
        layer.setContentDescription("إغلاق");
        card = Ui.col(c);
        card.setClickable(true);
        card.setElevation(Ui.dp(c, 12));
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{Theme.cardA, Theme.cardB});
        g.setCornerRadius(Ui.dp(c, 24));
        g.setStroke(Ui.dp(c, 1), Theme.dark ? 0x1FFFFFFF : 0xCCFFFFFF);
        card.setBackground(g);
        card.setClipToOutline(true);
        card.setPadding(0, Ui.dp(c, 10), 0, Ui.dp(c, 8));
        if (title != null) {
            TextView t = Ui.text(c, title, 16, Theme.kufiBold, Theme.accent);
            t.setPadding(Ui.dp(c, 16), Ui.dp(c, 8), Ui.dp(c, 16), Ui.dp(c, 8));
            card.addView(t, Ui.lp(Ui.MATCH, Ui.WRAP));
        }
        ScrollView s = Ui.scroll(c);
        LinearLayout body = Ui.col(c);
        s.addView(body, new FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
        card.addView(s, new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f) {{ height = Ui.WRAP; }});
        pad();
        int w = width();
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(w, Ui.WRAP, Gravity.BOTTOM | Gravity.RIGHT);
        p.bottomMargin = p.topMargin = Ui.dp(c, 10);
        layer.addView(card, p);
        host.addView(layer, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        card.setTranslationX(w);
        layer.setAlpha(0f);
        layer.animate().alpha(1f).setDuration(140).start();
        card.animate().translationX(0).setDuration(180).start();
        return body;
    }

    /** Keeps the card clear of the strip, the system bars and the keyboard. */
    void pad() {
        if (layer == null) return;
        layer.setPadding(a.insL, a.insT, a.barSpace(), a.insB);
        if (card.getLayoutParams() == null) return;
        card.getLayoutParams().width = width();
        card.requestLayout();
    }

    boolean customizing() { return customizing; }
    void customizing(boolean v) { customizing = v; }

    private int width() {
        int full = host.getWidth() > 0 ? host.getWidth() : a.getResources().getDisplayMetrics().widthPixels;
        return Math.min(Ui.dp(a, 320), full - layer.getPaddingLeft() - layer.getPaddingRight() - Ui.dp(a, 14));
    }

    /** Runs once, when this panel goes away for any reason. */
    void onClose(Runnable r) { closed = r; }

    /** Fixed row under the scrolling part, closest to the thumb. */
    void footer(View v) {
        card.addView(Ui.line(a), Ui.lp(Ui.MATCH, Ui.dp(a, 1)));
        card.addView(v, Ui.lp(Ui.MATCH, Ui.WRAP));
    }

    void close(boolean animate) {
        if (layer == null) return;
        a.hideContent(false);
        FrameLayout l = layer;
        LinearLayout k = card;
        layer = null;
        card = null;
        Runnable done = closed;
        closed = null;
        customizing = false;
        if (done != null) host.post(done);
        View f = l.findFocus();
        if (f != null) a.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(f.getWindowToken(), 0);
        if (!animate) {
            host.removeView(l);
            return;
        }
        l.setOnClickListener(null);
        l.setClickable(false);
        k.animate().translationX(k.getWidth()).setDuration(130).start();
        l.animate().alpha(0f).setDuration(130).withEndAction(() -> host.removeView(l)).start();
    }

    interface TextResult { void done(String s); }

    void prompt(String title, String initial, String action, TextResult r) {
        LinearLayout b = begin(title);
        EditText e = new EditText(a);
        e.setTypeface(Theme.naskh);
        e.setTextSize(20);
        Theme.ink(e);
        e.setTextColor(Theme.text);
        e.setSingleLine(true);
        e.setTextDirection(View.TEXT_DIRECTION_RTL);
        e.setText(initial);
        e.setSelection(e.length());
        LinearLayout.LayoutParams p = Ui.lp(Ui.MATCH, Ui.WRAP);
        p.setMargins(Ui.dp(a, 12), 0, Ui.dp(a, 12), Ui.dp(a, 8));
        b.addView(e, p);
        Runnable ok = () -> {
            String s = e.getText().toString().trim();
            close(true);
            if (!s.isEmpty()) r.done(s);
        };
        footer(Ui.item(a, R.drawable.ic_check, action, Theme.text, v -> ok.run()));
        e.setOnEditorActionListener((v, i, k) -> { ok.run(); return true; });
        e.requestFocus();
        e.postDelayed(() -> a.getSystemService(InputMethodManager.class).showSoftInput(e, 0), 200);
    }
}
