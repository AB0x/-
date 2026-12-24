package com.ab0x.adhkar;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Typeface;

/** Colours and fonts. The rail is the spine of an Arabic book: deep green, bound on the right. */
final class Theme {
    private Theme() {}

    static boolean dark, night;
    static int spine, onSpine, onSpineDim, spineSel, bg, surface, line, text, muted, accent, mark, scrim, danger;
    static Typeface naskh, kufi, kufiBold, display;

    static boolean night(Configuration c) { return (c.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES; }

    static void load(Context c) {
        int t = Store.get(c).theme();
        dark = t == 2 || (t == 0 && night);
        spine = dark ? 0xFF0A3023 : 0xFF0E4A33;
        onSpine = 0xFFF3FAF6;
        onSpineDim = 0xFFB9D6C8;
        spineSel = dark ? 0xFF17513B : 0xFF1C6B4B;
        bg = dark ? 0xFF101714 : 0xFFFFFFFF;
        surface = dark ? 0xFF18221D : 0xFFF1F6F3;
        line = dark ? 0xFF27352E : 0xFFDCE7E1;
        text = dark ? 0xFFE8EFEB : 0xFF13201A;
        muted = dark ? 0xFF9DB0A6 : 0xFF586B61;
        accent = dark ? 0xFF5CCB97 : 0xFF0F7A4A;
        mark = dark ? 0xFF7A5A12 : 0xFFFFE08A;
        scrim = 0x73000000;
        danger = dark ? 0xFFFF9A8C : 0xFFB3261E;
        if (naskh == null) {
            naskh = Typeface.createFromAsset(c.getAssets(), "fonts/amiri.ttf");
            kufi = new Typeface.Builder(c.getAssets(), "fonts/notokufi.ttf").setFontVariationSettings("'wght' 400").build();
            kufiBold = new Typeface.Builder(c.getAssets(), "fonts/notokufi.ttf").setFontVariationSettings("'wght' 650").build();
            display = new Typeface.Builder(c.getAssets(), "fonts/reemkufi.ttf").setFontVariationSettings("'wght' 650").build();
        }
    }
}
