package com.ab0x.adhkar;

import android.content.Intent;

/** Emulator test hooks; does nothing in the released build. */
final class Debug {
    private Debug() {}

    static void handle(MainActivity a, Intent i) {
        if (i.hasExtra("theme")) {
            int t = i.getIntExtra("theme", 0);
            i.removeExtra("theme");
            if (Store.get(a).theme() != t) {
                Store.get(a).theme(t);
                a.recreate();
                return;
            }
        }
        String q = i.getStringExtra("q");
        if (q != null) {
            i.removeExtra("q");
            SearchScreen s = new SearchScreen(a);
            a.push(s);
            s.query(q);
        }
        if (i.getBooleanExtra("report", false)) {
            i.removeExtra("report");
            new Thread(() -> {
                try {
                    android.util.Log.i("ADHKAR", "REPORT " + Original.report(a).getPath() + " apk " + Original.copy(a).length());
                } catch (Throwable e) {
                    android.util.Log.e("ADHKAR", "REPORT FAILED", e);
                }
            }).start();
        }
    }
}
