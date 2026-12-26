package com.ab0x.adhkar;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.text.Layout;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.AlignmentSpan;
import android.util.Log;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.TreeSet;

/**
 * Hadith of the day: a page of one book in the notification bar, some times a day. One alarm is set at a time, for the next
 * showing; it is set again after each showing, after a restart, and when the clock or the time zone changes.
 */
public final class Daily extends BroadcastReceiver {
    static final String CHANNEL = "daily";
    private static final String SHOW = "com.ab0x.adhkar.SHOW_HADITH";
    private static final int MINUTE = 60_000;

    @Override
    public void onReceive(Context c, Intent i) {
        boolean show = SHOW.equals(i.getAction());
        PendingResult r = goAsync();
        Context app = c.getApplicationContext();
        new Thread(() -> {
            try {
                if (show && Store.get(app).dailyCount() > 0) show(app);
                schedule(app);
            } catch (RuntimeException e) {
                Log.e("ADHKAR", "DAILY FAILED", e);
            } finally {
                r.finish();
            }
        }).start();
    }

    // ---- where the texts come from ----

    /** Id of the chosen book or chapter; by default the one called جامع الدعاء. Null if there is none. */
    static String source(Context c) {
        Content k = Content.get(c);
        String s = Store.get(c).word("dailyBook");
        if (k.book(s) != null || k.chapter(s) != null) return s;
        for (Content.Book b : k.books) if (general(b.title)) return b.id;
        for (Content.Chapter h : k.chapters) if (general(h.title)) return h.id;
        return null;
    }

    private static boolean general(String title) {
        String t = ArabicText.fold(title, false).text;
        return t.contains("جامع") && (t.contains("الدعاء") || t.contains("الدعوات") || t.contains("الادعي"));
    }

    static String sourceName(Context c) {
        String s = source(c);
        if (s == null) return "";
        Content k = Content.get(c);
        return k.book(s) != null ? k.book(s).title : k.chapter(s).title;
    }

    static List<Content.Page> pages(Context c) {
        String s = source(c);
        List<Content.Page> r = new ArrayList<>();
        if (s == null) return r;
        Content k = Content.get(c);
        List<Content.Chapter> from = k.book(s) != null ? k.book(s).chapters : Collections.singletonList(k.chapter(s));
        for (Content.Chapter h : from) for (Content.Page p : h.pages) if (!p.body.trim().isEmpty()) r.add(p);
        return r;
    }

    /** Goes through every page once, in mixed order, before any page comes again. */
    private static Content.Page next(Context c) {
        List<Content.Page> all = pages(c);
        if (all.isEmpty()) return null;
        Store st = Store.get(c);
        long today = LocalDate.now().toEpochDay();
        Content.Page old = Content.get(c).page(st.word("dailyPage"));
        if (st.dailySame() && st.number("dailyDay") == today && all.contains(old)) return old;
        String key = source(c) + "/" + all.size();
        long seed = st.number("dailySeed"), at = st.number("dailyAt");
        if (!key.equals(st.word("dailyKey")) || at >= all.size()) {
            st.set("dailyKey", key);
            st.set("dailySeed", seed = System.nanoTime());
            at = 0;
        }
        Collections.shuffle(all, new Random(seed));
        if (at == 0 && all.size() > 1 && all.get(0) == old) at++; // a new round never opens with the page just shown
        Content.Page p = all.get((int) at);
        st.set("dailyAt", at + 1);
        st.set("dailyDay", today);
        st.set("dailyPage", p.id());
        return p;
    }

    // ---- showing ----

    static void channel(Context c) {
        NotificationChannel n = new NotificationChannel(CHANNEL, "حديث اليوم", NotificationManager.IMPORTANCE_DEFAULT);
        n.setSound(null, null); // arrives quietly; the phone's own settings can add a sound
        n.enableVibration(false);
        n.setShowBadge(false);
        c.getSystemService(NotificationManager.class).createNotificationChannel(n);
    }

    /** Arabic sits on the right even when the phone itself is in English. Placement only; the characters are untouched. */
    private static CharSequence right(String s) {
        SpannableString r = new SpannableString(s);
        r.setSpan(new AlignmentSpan.Standard(Layout.Alignment.ALIGN_NORMAL), 0, s.length(), Spanned.SPAN_INCLUSIVE_INCLUSIVE);
        return r;
    }

    /** Puts the next hadith in the notification bar in place of the last one. False if there is nothing to show. */
    static boolean show(Context c) {
        Content.Page p = next(c);
        if (p == null) return false;
        channel(c);
        CharSequence text = right(p.body.trim());
        Intent open = new Intent(c, MainActivity.class).setAction(Intent.ACTION_VIEW).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(MainActivity.TARGET, MainActivity.PAGE + p.id());
        c.getSystemService(NotificationManager.class).notify(1, new Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_s_book).setColor(0xFF0E4A33)
                .setContentTitle(right(p.heading())).setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text))
                .setSubText(p.chapter.book.title).setShowWhen(true).setVisibility(Notification.VISIBILITY_PUBLIC).setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(c, 2, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)).build());
        Store.get(c).set("dailyLast", System.currentTimeMillis());
        Log.i("ADHKAR", "DAILY SHOWN " + p.id());
        return true;
    }

    // ---- when ----

    /** Minutes of the day, spread evenly from one hour to the other; the hours may pass midnight. */
    static List<Integer> times(int count, int from, int to) {
        TreeSet<Integer> r = new TreeSet<>();
        int span = (to - from + 24) % 24 * 60;
        for (int i = 0; i < count; i++) {
            int m = count == 1 ? 0 : span == 0 ? i * 1440 / count : i * span / (count - 1);
            r.add((from * 60 + m) % 1440);
        }
        return new ArrayList<>(r);
    }

    static List<Integer> times(Context c) {
        Store s = Store.get(c);
        return times(s.dailyCount(), s.dailyFrom(), s.dailyTo());
    }

    /** Sets the one alarm. Safe to call at any time. */
    static void schedule(Context c) {
        Store st = Store.get(c);
        AlarmManager m = c.getSystemService(AlarmManager.class);
        PendingIntent p = PendingIntent.getBroadcast(c, 1, new Intent(c, Daily.class).setAction(SHOW), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        List<Integer> times = times(c);
        if (times.isEmpty()) {
            m.cancel(p);
            return;
        }
        ZonedDateTime now = ZonedDateTime.now(), at = null;
        long seen = Math.max(st.number("dailyLast"), st.number("dailySet"));
        for (int d = 0; at == null; d++) for (int t : times) {
            ZonedDateTime x = now.toLocalDate().plusDays(d).atTime(t / 60, t % 60).atZone(now.getZone());
            long late = now.toInstant().toEpochMilli() - x.toInstant().toEpochMilli();
            if (late > 90 * MINUTE || late >= 0 && x.toInstant().toEpochMilli() <= seen) continue;
            at = late >= 0 ? now.plusSeconds(3) : x; // due while the phone was off, or not delivered yet: show it now
            break;
        }
        m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toInstant().toEpochMilli(), p);
        Log.i("ADHKAR", "DAILY NEXT " + at.toLocalDateTime());
    }
}
