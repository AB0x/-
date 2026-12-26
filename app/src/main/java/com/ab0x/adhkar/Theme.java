package com.ab0x.adhkar;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.widget.TextView;

/**
 * Colours and fonts. The look is mother-of-pearl inlay: a pale ground that drifts between two close tones,
 * a fine eight-pointed star pattern, and the buttons on a slim strip of deep green. Two warm grounds sit beside it:
 * plain beige for tired eyes, and an old scroll with worn edges, sepia ink and a leather strip.
 */
final class Theme {
    private Theme() {}

    static final String[] PALETTES = {"لؤلؤي", "ندى", "فجر", "رمل", "سادة"};
    /** Light pair, then dark pair. */
    private static final int[][] TONES = {
            {0xFFFDF1EB, 0xFFE3EFF4, 0xFF211A1C, 0xFF0F1B1F},
            {0xFFF7F8E8, 0xFFE0F2ED, 0xFF191E12, 0xFF0D1D1C},
            {0xFFFFF0E3, 0xFFECE8FA, 0xFF231915, 0xFF161424},
            {0xFFFBF2DD, 0xFFEFEDE8, 0xFF211B11, 0xFF141414},
            {0xFFFFFFFF, 0xFFFFFFFF, 0xFF111413, 0xFF111413}};

    static final int LIGHT = 0, DARK = 1, BEIGE = 2, SCROLL = 3;
    static int look;
    static boolean dark, night;
    /** ornament: star pattern; dot: the first button; capLine, shade: edge and shadow of the strip. */
    static int ornament, dotA, dotB, capLine, shade, press, select, cardLine, toast;
    static int spine, onSpine, onSpineDim, spineSel, capA, capB, toneA, toneB, card, cardA, cardB, surface, line, text, muted, accent, mark, scrim, danger;
    static Typeface naskh, kufi, kufiBold, display;
    static int weight;
    private static Typeface amiri, wide;

    static boolean night(Configuration c) { return (c.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES; }

    static int tone(int palette, int i) { return TONES[palette][dark ? 2 + i : i]; }

    static void load(Context c) {
        Store st = Store.get(c);
        int t = st.theme();
        look = t == 3 ? BEIGE : t == 4 ? SCROLL : t == 2 || t == 0 && night ? DARK : LIGHT;
        dark = look == DARK;
        toneA = tone(st.palette(), 0);
        toneB = tone(st.palette(), 1);
        spine = 0xFF0E4A33;
        onSpine = 0xFFFFFFFF;
        onSpineDim = 0xFFCFE4DA;
        spineSel = 0x2BFFFFFF;
        capA = dark ? 0xFF17473A : 0xFF1A5B43;
        capB = dark ? 0xFF0C2A21 : 0xFF0D3B2B;
        card = dark ? 0xFF1D2426 : 0xFFFCFBFA;
        cardA = dark ? 0xFF24242A : 0xFFFFFCFA;
        cardB = dark ? 0xFF172325 : 0xFFF3F8F9;
        surface = dark ? 0x14FFFFFF : 0x9EFFFFFF;
        line = dark ? 0x1FFFFFFF : 0x1F0E4A33;
        text = dark ? 0xFFE9EFEC : 0xFF13201A;
        muted = dark ? 0xFF9FB0A9 : 0xFF52645B;
        accent = dark ? 0xFF6FD3A4 : 0xFF0F7044;
        mark = dark ? 0xFF7A5A12 : 0xFFFFE08A;
        scrim = dark ? 0x80000000 : 0x40101C17;
        danger = dark ? 0xFFFF9A8C : 0xFFB3261E;
        dotA = 0xFFFFF8F4;
        dotB = 0xFFDDEDEE;
        capLine = 0x26FFFFFF;
        shade = 0xFF0A2E21;
        press = dark ? 0x33FFFFFF : 0x220E4A33;
        cardLine = dark ? 0x1FFFFFFF : 0xCCFFFFFF;
        toast = dark ? 0xFF2A3A32 : 0xFF1D2B24;
        if (look == BEIGE || look == SCROLL) warm(look == SCROLL);
        else ornament = accent;
        select = accent & 0xFFFFFF | (dark ? 0x66000000 : 0x50000000);
        if (kufi == null) {
            amiri = Typeface.createFromAsset(c.getAssets(), "fonts/amiri.ttf");
            wide = Typeface.createFromAsset(c.getAssets(), "fonts/wide.ttf");
            kufi = new Typeface.Builder(c.getAssets(), "fonts/notokufi.ttf").setFontVariationSettings("'wght' 400").build();
            kufiBold = new Typeface.Builder(c.getAssets(), "fonts/notokufi.ttf").setFontVariationSettings("'wght' 650").build();
            display = new Typeface.Builder(c.getAssets(), "fonts/reemkufi.ttf").setFontVariationSettings("'wght' 650").build();
        }
        naskh = st.face() == 1 ? wide : amiri;
        weight = st.weight();
    }

    /** Beige keeps the green strip; the scroll goes further, to sepia ink and leather. */
    private static void warm(boolean scroll) {
        toneA = scroll ? 0xFFEAD7AD : 0xFFF8F0DF;
        toneB = scroll ? 0xFFE0CB9C : 0xFFF1E5CD;
        card = scroll ? 0xFFF1E1BC : 0xFFFBF5E8;
        cardA = scroll ? 0xFFF6E8C8 : 0xFFFDF8ED;
        cardB = scroll ? 0xFFEBD8AC : 0xFFF5EBD7;
        cardLine = scroll ? 0x669A6A2C : 0xCCFFFBF2;
        surface = scroll ? 0x66FFF7E0 : 0x99FFFCF4;
        line = scroll ? 0x337A5426 : 0x24594222;
        text = scroll ? 0xFF2E2012 : 0xFF33291C;
        muted = scroll ? 0xFF684D2C : 0xFF6B5B45;
        accent = scroll ? 0xFF87321A : 0xFF276245;
        ornament = scroll ? 0xFF9A6A2C : accent;
        mark = scroll ? 0xFFF5BE4E : 0xFFFFD978;
        press = 0x24684018;
        scrim = 0x4D2A1C0C;
        dotA = scroll ? 0xFFFFF6DF : 0xFFFFFAEF;
        dotB = scroll ? 0xFFE6CD9A : 0xFFEADFC6;
        if (!scroll) return;
        spine = 0xFF5A3418;
        onSpineDim = 0xFFEBD8B4;
        onSpine = 0xFFFFF8E6;
        capA = 0xFF6E4524;
        capB = 0xFF42260F;
        capLine = 0x66D9B36A;
        shade = 0xFF3A200B;
        toast = 0xFF3A2413;
    }

    /** Thickens the adhkar letters by outlining them in their own colour. Size, spacing and text stay the same. */
    static void ink(TextView v) {
        Paint p = v.getPaint();
        p.setStyle(weight > 0 ? Paint.Style.FILL_AND_STROKE : Paint.Style.FILL);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(v.getTextSize() * weight * 0.0043f);
        v.invalidate();
    }

    static int mix(int a, int b, float k) {
        int r = 0;
        for (int s = 0; s < 32; s += 8) r |= Math.round((a >>> s & 255) * (1 - k) + (b >>> s & 255) * k) << s;
        return r;
    }
}
