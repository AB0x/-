package com.ab0x.adhkar;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.View;

/**
 * The ground of every screen: two pale tones that circle the page once in several minutes, with a soft sheen that wanders.
 * Each step is smaller than one shade of colour, so the change is never seen happening. Two redraws a second are enough.
 */
final class Pearl extends View {
    private static final long STEP = 500, BREATH = 170_000, CIRCLE = 330_000, DRIFT = 211_000;
    private final Paint ground = new Paint(Paint.DITHER_FLAG), sheen = new Paint(Paint.DITHER_FLAG);
    private final Runnable tick = this::tick;
    private boolean live;

    Pearl(Context c) { super(c); }

    private boolean moves() {
        return Store.get(getContext()).motion() && Theme.toneA != Theme.toneB && ValueAnimator.areAnimatorsEnabled()
                && !getContext().getSystemService(PowerManager.class).isPowerSaveMode();
    }

    @Override
    protected void onWindowVisibilityChanged(int v) {
        super.onWindowVisibilityChanged(v);
        live = v == VISIBLE;
        refresh();
    }

    /** Call after the colours or the motion setting change. */
    void refresh() {
        removeCallbacks(tick);
        invalidate();
        if (live && moves()) postDelayed(tick, STEP);
    }

    private void tick() {
        invalidate();
        if (live && moves()) postDelayed(tick, STEP);
    }

    private static double wave(long now, long period) { return Math.sin(2 * Math.PI * (now % period) / period); }

    @Override
    protected void onDraw(Canvas k) {
        float w = getWidth(), h = getHeight();
        long now = moves() ? SystemClock.elapsedRealtime() : 0;
        // The tones stay apart at all times: they lean towards each other a little, never meet.
        float lean = (float) (0.09 + 0.09 * wave(now, BREATH));
        int a = Theme.mix(Theme.toneA, Theme.toneB, lean), b = Theme.mix(Theme.toneB, Theme.toneA, lean);
        double turn = Math.toRadians(62) + 2 * Math.PI * (now % CIRCLE) / CIRCLE;
        float r = (float) Math.hypot(w, h) / 2, dx = (float) Math.cos(turn) * r, dy = (float) Math.sin(turn) * r;
        ground.setShader(new LinearGradient(w / 2 - dx, h / 2 - dy, w / 2 + dx, h / 2 + dy, a, b, Shader.TileMode.CLAMP));
        k.drawRect(0, 0, w, h, ground);
        if (Theme.toneA == Theme.toneB) return;
        float cx = w * (float) (0.4 + 0.3 * wave(now, DRIFT)), cy = h * (float) (0.22 + 0.14 * wave(now, BREATH));
        sheen.setShader(new RadialGradient(cx, cy, h * 0.55f, Theme.dark ? 0x0BFFFFFF : 0x5CFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        k.drawRect(0, 0, w, h, sheen);
    }
}
