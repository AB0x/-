package com.ab0x.adhkar;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;

import java.util.ArrayList;
import java.util.List;

/** Long-press on the app icon shows the user's own first shortcuts plus search. */
final class Launcher {
    private Launcher() {}

    static void sync(Context c) {
        ShortcutManager m = c.getSystemService(ShortcutManager.class);
        if (m == null) return;
        List<ShortcutInfo> l = new ArrayList<>();
        Content content = Content.get(c);
        int max = Math.min(4, m.getMaxShortcutCountPerActivity());
        for (Store.Shortcut s : Store.get(c).shortcuts) {
            if (l.size() >= max - 1) break;
            if (content.chapter(s.target) == null && content.book(s.target) == null) continue;
            l.add(make(c, "t_" + s.target, s.title, Icons.res(s.icon), s.target, l.size()));
        }
        l.add(make(c, "search", "بحث", R.drawable.ic_search, "search", l.size()));
        try {
            m.setDynamicShortcuts(l);
        } catch (RuntimeException ignored) {
            // Rate limited by the system; the next start syncs again.
        }
    }

    private static ShortcutInfo make(Context c, String id, String label, int icon, String target, int rank) {
        Bitmap b = Bitmap.createBitmap(216, 216, Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(b);
        k.drawColor(0xFF0E4A33);
        Drawable d = c.getDrawable(icon).mutate();
        d.setTint(0xFFFFFFFF);
        d.setBounds(66, 66, 150, 150);
        d.draw(k);
        return new ShortcutInfo.Builder(c, id).setShortLabel(label).setLongLabel(label).setRank(rank)
                .setIcon(Icon.createWithAdaptiveBitmap(b))
                .setIntent(new Intent(c, MainActivity.class).setAction(Intent.ACTION_VIEW)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra(MainActivity.TARGET, target))
                .build();
    }
}
