package com.ab0x.adhkar;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.RectF;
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
        return Theme.look < Theme.BEIGE && Store.get(getContext()).motion() && Theme.toneA != Theme.toneB && ValueAnimator.areAnimatorsEnabled()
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

    // ---- the old scroll: a stained sheet, fibres over it, and the sheet curling away at top and bottom ----

    private static Bitmap sheet;
    private Paint leaf, grain;

    static Bitmap sheet(Context c) {
        if (sheet == null) sheet = BitmapFactory.decodeResource(c.getResources(), R.drawable.scroll_sheet);
        return sheet;
    }

    private void scroll(Canvas k, float w, float h) {
        if (grain == null) {
            leaf = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
            grain = new Paint(Paint.FILTER_BITMAP_FLAG);
            BitmapShader s = new BitmapShader(BitmapFactory.decodeResource(getResources(), R.drawable.scroll_grain), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
            Matrix m = new Matrix();
            m.setScale(Ui.dp(getContext(), 256) / 512f, Ui.dp(getContext(), 256) / 512f);
            s.setLocalMatrix(m);
            grain.setShader(s);
            grain.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.MULTIPLY));
        }
        k.save();
        if (w > h) { // the sheet is tall: turn it on a wide screen
            k.translate(w, 0);
            k.rotate(90);
            k.drawBitmap(sheet(getContext()), null, new RectF(0, 0, h, w), leaf);
        } else k.drawBitmap(sheet(getContext()), null, new RectF(0, 0, w, h), leaf);
        k.restore();
        k.drawRect(0, 0, w, h, grain);
        float r = Ui.dp(getContext(), 30);
        int[] c = {0x666B451C, 0x338A5F2C, 0x55FFF3D0, 0x00FFF3D0};
        ground.setShader(new LinearGradient(0, 0, 0, r, c, new float[]{0, .45f, .7f, 1}, Shader.TileMode.CLAMP));
        k.drawRect(0, 0, w, r, ground);
        ground.setShader(new LinearGradient(0, h, 0, h - r, c, new float[]{0, .45f, .7f, 1}, Shader.TileMode.CLAMP));
        k.drawRect(0, h - r, w, h, ground);
    }

    @Override
    protected void onDraw(Canvas k) {
        float w = getWidth(), h = getHeight();
        if (Theme.look == Theme.SCROLL) {
            scroll(k, w, h);
            return;
        }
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
        sheen.setShader(new RadialGradient(cx, cy, h * 0.55f, Theme.dark ? 0x0BFFFFFF : Theme.look == Theme.BEIGE ? 0x38FFFDF5 : 0x5CFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        k.drawRect(0, 0, w, h, sheen);
    }
}
