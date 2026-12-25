package com.ab0x.adhkar;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Small helpers for building screens in code. */
final class Ui {
    private Ui() {}

    static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    static TextView text(Context c, CharSequence t, float sp, Typeface f, int color) {
        TextView v = new TextView(c);
        v.setText(t);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        v.setTypeface(f);
        v.setTextColor(color);
        v.setTextDirection(View.TEXT_DIRECTION_RTL);
        v.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        if (f == Theme.naskh) Theme.ink(v);
        return v;
    }

    static ImageView icon(Context c, int res, int color) {
        ImageView v = new ImageView(c);
        v.setImageResource(res);
        v.setImageTintList(ColorStateList.valueOf(color));
        v.setScaleType(ImageView.ScaleType.CENTER);
        return v;
    }

    static ScrollView scroll(Context c) {
        ScrollView s = new ScrollView(c);
        s.setVerticalScrollbarPosition(View.SCROLLBAR_POSITION_RIGHT);
        soften(s);
        return s;
    }

    /** Lets text melt into the ground at the edges instead of being cut by a line. */
    static void soften(View v) {
        v.setVerticalFadingEdgeEnabled(true);
        v.setFadingEdgeLength(dp(v.getContext(), 22));
        v.setScrollBarStyle(View.SCROLLBARS_OUTSIDE_OVERLAY);
        v.setScrollBarSize(dp(v.getContext(), 3));
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            GradientDrawable t = round(Theme.accent & 0x00FFFFFF | 0x66000000, dp(v.getContext(), 2));
            v.setVerticalScrollbarThumbDrawable(t);
        }
    }

    static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w, h); }

    static LinearLayout.LayoutParams grow() { return new LinearLayout.LayoutParams(0, WRAP, 1f); }

    static GradientDrawable round(int color, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusPx);
        return g;
    }

    /** Touch feedback over an optional background. */
    static Drawable touch(Context c, Drawable bg, float radiusDp) { return touch(c, bg, radiusDp, Theme.dark ? 0x33FFFFFF : 0x220E4A33); }

    static Drawable touch(Context c, Drawable bg, float radiusDp, int press) {
        return new RippleDrawable(ColorStateList.valueOf(press), bg, round(Color.WHITE, dp(c, radiusDp)));
    }

    static View line(Context c) {
        View v = new View(c);
        v.setBackgroundColor(Theme.line);
        return v;
    }

    /** Icon and label row used by panels and settings. Icon sits on the right, next to the thumb. */
    static LinearLayout item(Context c, int icon, String label, int color, View.OnClickListener l) {
        LinearLayout r = row(c);
        r.setMinimumHeight(dp(c, 54));
        r.setPadding(dp(c, 16), dp(c, 6), dp(c, 16), dp(c, 6));
        if (icon != 0) {
            LinearLayout.LayoutParams p = lp(dp(c, 26), dp(c, 26));
            p.setMarginEnd(dp(c, 14));
            r.addView(icon(c, icon, color == Theme.text ? Theme.accent : color), p);
        }
        r.addView(text(c, label, 15, Theme.kufi, color), grow());
        r.setBackground(touch(c, null, 0));
        r.setOnClickListener(l);
        return r;
    }

    /** Message for an empty list. */
    static TextView empty(Context c, String t) {
        TextView v = text(c, t, 15, Theme.kufi, Theme.muted);
        v.setLineSpacing(dp(c, 6), 1f);
        v.setPadding(dp(c, 24), dp(c, 32), dp(c, 24), dp(c, 32));
        return v;
    }
}
