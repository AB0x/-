package com.ab0x.adhkar;

import android.annotation.SuppressLint;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

/** Handle on the corner of the button strip: pull it sideways for the width, up or down for the length. */
@SuppressLint("ViewConstructor")
final class Grip extends View {
    static final int SIZE = 52;
    private final MainActivity a;
    private final Runnable changed, settled;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect at = new Rect();
    private float x0, y0;
    private int width0, gap0;

    Grip(MainActivity a, Runnable changed, Runnable settled) {
        super(a);
        this.a = a;
        this.changed = changed;
        this.settled = settled;
        setContentDescription("تغيير حجم الشريط بالسحب");
        setElevation(Ui.dp(a, 14));
        setOutlineProvider(null);
    }

    /** Follows the strip's corner; most of the touch area lies outside the strip. */
    void place() {
        if (getParent() == null) return;
        a.rail.corner(at);
        FrameLayout.LayoutParams r = (FrameLayout.LayoutParams) a.rail.getLayoutParams();
        int left = ((View) getParent()).getWidth() - r.rightMargin - r.width; // the strip's own left may be a layout behind
        setTranslationX(left + Ui.dp(a, Rail.GAP) - Ui.dp(a, SIZE - 20));
        setTranslationY(r.topMargin + at.top - Ui.dp(a, SIZE - 20));
    }

    @Override
    protected void onDraw(Canvas k) {
        float d = Ui.dp(a, 1), c = getWidth() / 2f, r = d * 14;
        p.setStyle(Paint.Style.FILL);
        p.setColor(Theme.card);
        k.drawCircle(c, c, r, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(Theme.accent);
        p.setStrokeWidth(d * 1.6f);
        k.drawCircle(c, c, r, p);
        float e = d * 5.5f, h = d * 5;
        p.setStrokeWidth(d * 2);
        k.drawLine(c - e, c - e, c + e, c + e, p);
        k.drawLine(c - e, c - e, c - e + h, c - e, p);
        k.drawLine(c - e, c - e, c - e, c - e + h, p);
        k.drawLine(c + e, c + e, c + e - h, c + e, p);
        k.drawLine(c + e, c + e, c + e, c + e - h, p);
    }

    @SuppressLint("ClickableViewAccessibility") // the sliders in the panel do the same without dragging
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        Store s = Store.get(a);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                x0 = e.getRawX();
                y0 = e.getRawY();
                width0 = Rail.space(a) - 2 * Rail.GAP;
                gap0 = Math.min(s.barGap(), a.rail.longest());
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                return true;
            case MotionEvent.ACTION_MOVE:
                float px = getResources().getDisplayMetrics().density;
                int w = Math.round((width0 + (x0 - e.getRawX()) / px) * 100 / s.barScale()), g = Math.round(gap0 + (y0 - e.getRawY()) / px / 6);
                w = Math.max(Rail.SLIM, Math.min(Rail.WIDE, w));
                g = Math.max(0, Math.min(a.rail.longest(), g));
                if (w == s.barWidth() && g == s.barGap()) return true;
                s.set("barWidth", w);
                s.set("barGap", g);
                changed.run();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                settled.run();
        }
        return true;
    }
}
