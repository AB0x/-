package com.ab0x.adhkar;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;

/** Star-and-cross pattern, as set in pearl on old woodwork, fading out below the page heading. Also the small star marks. */
final class Inlay extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path tiles = new Path();

    Inlay(Context c) {
        super(c);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Ui.dp(c, 1) * 0.8f);
    }

    /** Eight-pointed star made of two turned squares. */
    static void star(Path d, float cx, float cy, float r) {
        for (int i = 0; i < 16; i++) {
            double t = Math.PI / 8 * i;
            float q = i % 2 == 0 ? r : r * 0.765f, x = cx + q * (float) Math.cos(t), y = cy + q * (float) Math.sin(t);
            if (i == 0) d.moveTo(x, y);
            else d.lineTo(x, y);
        }
        d.close();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        tiles.rewind();
        float t = Ui.dp(getContext(), 46);
        for (float y = 0; y < h + t; y += t) for (float x = w; x > -t; x -= t) star(tiles, x, y, t / 2);
        int c = Theme.ornament & 0xFFFFFF;
        p.setShader(new LinearGradient(w * 0.62f, 0, w * 0.4f, h * 0.95f, 0x4D000000 | c, c, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas k) { k.drawPath(tiles, p); }

    /** A single star; with a heart when the section is open. */
    static final class Star extends Drawable {
        private final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float px;
        private final boolean full;

        Star(Context c, boolean full) {
            px = Ui.dp(c, 1);
            this.full = full;
        }

        @Override
        public void draw(Canvas k) {
            Rect b = getBounds();
            float r = Math.min(b.width(), b.height()) / 2f - px;
            Path d = new Path();
            star(d, b.exactCenterX(), b.exactCenterY(), r);
            q.setColor(Theme.ornament);
            q.setStyle(Paint.Style.STROKE);
            q.setStrokeWidth(px * 1.3f);
            k.drawPath(d, q);
            if (!full) return;
            q.setStyle(Paint.Style.FILL);
            d.rewind();
            star(d, b.exactCenterX(), b.exactCenterY(), r * 0.42f);
            k.drawPath(d, q);
        }

        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter f) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** Line, star, line: closes a chapter heading. */
    static final class Rule extends View {
        private final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Star star;

        Rule(Context c) {
            super(c);
            star = new Star(c, true);
        }

        @Override
        protected void onDraw(Canvas k) {
            float w = getWidth(), cy = getHeight() / 2f, px = Ui.dp(getContext(), 1), gap = px * 15, len = Math.min(w / 2 - gap, px * 82), cx = w / 2;
            int c = Theme.ornament, off = c & 0xFFFFFF;
            q.setShader(new LinearGradient(cx - gap - len, 0, cx - gap, 0, off, c, Shader.TileMode.CLAMP));
            k.drawRect(cx - gap - len, cy - px / 2, cx - gap, cy + px / 2, q);
            q.setShader(new LinearGradient(cx + gap, 0, cx + gap + len, 0, c, off, Shader.TileMode.CLAMP));
            k.drawRect(cx + gap, cy - px / 2, cx + gap + len, cy + px / 2, q);
            int r = Math.round(px * 8);
            star.setBounds(Math.round(cx) - r, Math.round(cy) - r, Math.round(cx) + r, Math.round(cy) + r);
            star.draw(k);
        }
    }
}
