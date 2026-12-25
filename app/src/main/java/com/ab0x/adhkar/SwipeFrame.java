package com.ab0x.adhkar;

import android.content.Context;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.TextView;

/** Turns pages by swiping like a paper Arabic book: drag right for the next page. Pinch changes the text size. */
final class SwipeFrame extends FrameLayout {
    interface Listener {
        /** +1 next, -1 previous; returns false if there is no such page. */
        boolean turn(int d);
        void zoom(float factor, boolean end);
    }

    private final int slop;
    private final Listener l;
    private final ScaleGestureDetector scale;
    private VelocityTracker vt;
    private float x0, y0;
    private boolean dragging, scaling;

    SwipeFrame(Context c, Listener l) {
        super(c);
        this.l = l;
        slop = ViewConfiguration.get(c).getScaledPagingTouchSlop();
        scale = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScaleBegin(ScaleGestureDetector d) { return scaling = true; }
            @Override public boolean onScale(ScaleGestureDetector d) { l.zoom(d.getScaleFactor(), false); return true; }
            @Override public void onScaleEnd(ScaleGestureDetector d) { l.zoom(1f, true); }
        });
        scale.setQuickScaleEnabled(false);
    }

    private static boolean selecting(View v) {
        View f = v.findFocus();
        return f instanceof TextView && ((TextView) f).hasSelection();
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                x0 = e.getX();
                y0 = e.getY();
                dragging = scaling = false;
                if (vt != null) vt.recycle();
                vt = VelocityTracker.obtain();
                scale.onTouchEvent(e);
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                scale.onTouchEvent(e);
                return true;
            case MotionEvent.ACTION_MOVE:
                float dx = Math.abs(e.getX() - x0), dy = Math.abs(e.getY() - y0);
                if (dx > slop && dx > dy * 1.8f && !selecting(this)) {
                    dragging = true;
                    x0 += Math.signum(e.getX() - x0) * slop; // a quick flick may arrive as one big step: count all of it
                    if (vt != null) vt.addMovement(e);
                    return true;
                }
        }
        if (vt != null) vt.addMovement(e);
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        scale.onTouchEvent(e);
        View v = getChildAt(0);
        if (vt == null) vt = VelocityTracker.obtain();
        vt.addMovement(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                if (dragging && !scaling && v != null) v.setTranslationX(e.getX() - x0);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (dragging && !scaling && v != null) {
                    vt.computeCurrentVelocity(1000);
                    float dx = e.getX() - x0, vx = vt.getXVelocity(), min = 500 * getResources().getDisplayMetrics().density;
                    boolean go = e.getActionMasked() == MotionEvent.ACTION_UP
                            && (Math.abs(dx) > getWidth() * 0.3f || (Math.abs(vx) > min && Math.signum(vx) == Math.signum(dx)));
                    if (!go || !l.turn(dx > 0 ? 1 : -1)) v.animate().translationX(0).setDuration(150).start();
                }
                dragging = false;
                break;
        }
        return true;
    }

    /** Puts a new page in place; d says which side it enters from. */
    void setPage(View page, int d) {
        float w = getWidth();
        removeAllViews();
        addView(page, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        if (d != 0 && w > 0) {
            page.setTranslationX(-d * w * 0.35f);
            page.setAlpha(0f);
            page.animate().translationX(0).alpha(1f).setDuration(170).start();
        }
    }
}
