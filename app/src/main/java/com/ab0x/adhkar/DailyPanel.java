package com.ab0x.adhkar;

import android.Manifest;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.provider.Settings;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Settings of the hadith of the day: how many times, between which hours, from which book. */
final class DailyPanel {
    private final MainActivity a;
    private final Runnable closed;
    private TextView when;

    private DailyPanel(MainActivity a, Runnable closed) { this.a = a; this.closed = closed; }

    static void open(MainActivity a, Runnable closed) { new DailyPanel(a, closed).show(); }

    /** "3 times a day" in Arabic. */
    static String count(int n) {
        return n == 0 ? "متوقف" : n == 1 ? "مرة في اليوم" : n == 2 ? "مرتان في اليوم" : ArabicText.digits(n) + (n <= 10 ? " مرات" : " مرة") + " في اليوم";
    }

    private static String clock(int minutes) {
        int h = minutes / 60 % 24, m = minutes % 60;
        return ArabicText.digits((h + 11) % 12 + 1 + (m == 0 ? "" : (m < 10 ? ":0" : ":") + m)) + (h < 12 ? " ص" : " م");
    }

    private Store st() { return Store.get(a); }

    private boolean allowed() { return a.getSystemService(NotificationManager.class).areNotificationsEnabled(); }

    private void show() {
        LinearLayout b = a.panel.begin("حديث اليوم");
        a.panel.onClose(closed);
        String name = Daily.sourceName(a);
        TextView t = Ui.text(a, name.isEmpty() ? "لم أجد كتاب «جامع الدعاء» في النصوص الحالية. اختر الكتاب من الأسفل." : "حديث من «" + name + "» يظهر في شريط الإشعارات. اضغط عليه لفتح صفحته كاملة.", 13, Theme.kufi, Theme.muted);
        t.setPadding(Ui.dp(a, 18), 0, Ui.dp(a, 18), Ui.dp(a, 6));
        b.addView(t);
        if (st().dailyCount() > 0 && !allowed()) b.addView(Ui.item(a, R.drawable.ic_close, "الإشعارات ممنوعة. اضغط هنا للسماح بها.", Theme.danger, v -> settings(false)));

        Runnable save = () -> {
            st().set("dailySet", System.currentTimeMillis());
            Daily.schedule(a);
            if (st().dailyCount() > 0) ask();
        };
        Ui.slider(a, b, "عدد المرات", 0, 12, st().dailyCount(), DailyPanel::count, v -> { st().set("dailyCount", v); times(); }, save);
        Ui.slider(a, b, "من الساعة", 0, 23, st().dailyFrom(), v -> clock(v * 60), v -> { st().set("dailyFrom", v); times(); }, save);
        Ui.slider(a, b, "إلى الساعة", 0, 23, st().dailyTo(), v -> clock(v * 60), v -> { st().set("dailyTo", v); times(); }, save);
        when = Ui.text(a, "", 13, Theme.kufi, Theme.muted);
        when.setPadding(Ui.dp(a, 18), 0, Ui.dp(a, 18), Ui.dp(a, 8));
        b.addView(when);
        times();
        boolean same = st().dailySame();
        LinearLayout k = Ui.item(a, same ? R.drawable.ic_box_on : R.drawable.ic_box_off, "الحديث نفسه طوال اليوم", Theme.text, v -> {
            st().set("dailySame", !same);
            show();
        });
        k.setSelected(same);
        b.addView(k, Ui.lp(Ui.MATCH, Ui.WRAP));
        b.addView(Ui.item(a, R.drawable.ic_s_book, "الكتاب: " + (name.isEmpty() ? "اختر" : name), Theme.text, v -> books()), Ui.lp(Ui.MATCH, Ui.WRAP));
        b.addView(Ui.item(a, R.drawable.ic_settings, "صوت الإشعار من إعدادات الجوال", Theme.text, v -> settings(true)), Ui.lp(Ui.MATCH, Ui.WRAP));
        a.panel.footer(Ui.item(a, R.drawable.ic_bell, "أظهر حديثًا الآن", Theme.accent, v -> now()));
    }

    private void times() {
        StringBuilder s = new StringBuilder();
        for (int m : Daily.times(a)) s.append(s.length() == 0 ? "الأوقات تقريبًا: " : "، ").append(clock(m));
        when.setText(s.length() == 0 ? "حرّك «عدد المرات» للتشغيل." : s);
    }

    /** Android 13 and later show notifications only after the user agrees. */
    private boolean ask() {
        if (Build.VERSION.SDK_INT < 33 || a.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return false;
        a.answered = () -> { if (a.panel.open()) show(); };
        a.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, MainActivity.ASK);
        return true;
    }

    private void now() {
        if (ask()) {
            Runnable then = a.answered;
            a.answered = () -> {
                then.run();
                if (allowed()) now();
            };
        } else if (!allowed()) settings(false);
        else a.say(Daily.show(a) ? "ظهر في شريط الإشعارات" : "اختر الكتاب أولًا", null, null);
    }

    private void settings(boolean sound) {
        Daily.channel(a);
        Intent i = new Intent(sound ? Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS : Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, a.getPackageName()).putExtra(Settings.EXTRA_CHANNEL_ID, Daily.CHANNEL);
        a.panel.close(false);
        a.startActivity(i);
    }

    private void books() {
        LinearLayout b = a.panel.begin("الكتاب");
        a.panel.onClose(closed);
        String now = Daily.source(a);
        for (Content.Book k : Content.get(a).books) {
            boolean on = k.id.equals(now);
            LinearLayout r = Ui.item(a, on ? R.drawable.ic_radio_on : R.drawable.ic_radio_off, k.title, Theme.text, v -> {
                st().set("dailyBook", k.id);
                show();
            });
            r.setSelected(on);
            b.addView(r, Ui.lp(Ui.MATCH, Ui.WRAP));
        }
    }
}
