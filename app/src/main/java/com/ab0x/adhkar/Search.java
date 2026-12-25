package com.ab0x.adhkar;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Prepares the finder for the current book once, off the main thread, and answers queries in order. */
final class Search {
    private Search() {}

    private static final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "search");
        t.setPriority(Thread.MIN_PRIORITY + 1);
        return t;
    });
    private static final Handler ui = new Handler(Looper.getMainLooper());
    private static volatile Finder ready;
    private static volatile Content of;
    private static volatile int latest;

    interface Answer { void done(List<Finder.Hit> hits); }

    /** Call early so the first search is instant. */
    static void warm(Context c) {
        Context app = c.getApplicationContext();
        worker.execute(() -> finder(app));
    }

    private static Finder finder(Context c) {
        Content now = Content.get(c);
        if (ready != null && of == now) return ready;
        long t = SystemClock.elapsedRealtime();
        try (InputStream model = c.getAssets().open("search.bin"); InputStream topics = c.getAssets().open("topics.txt")) {
            Finder f = new Finder(model, topics);
            for (Content.Chapter h : now.chapters) for (Content.Page p : h.pages) f.add(new Finder.Doc(h.title, p.title, h.book.title, p.body, p.notes, p.index == 0, p));
            of = now;
            ready = f;
            Log.i("ADHKAR", "SEARCH READY " + (SystemClock.elapsedRealtime() - t) + " ms, " + f.size() + " words");
            return f;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Answers on the main thread; a newer query silently replaces an older one. */
    static void ask(Context c, String query, Answer a) {
        Context app = c.getApplicationContext();
        int mine = ++latest;
        worker.execute(() -> {
            if (mine != latest) return;
            List<Finder.Hit> h = finder(app).find(query);
            ui.post(() -> { if (mine == latest) a.done(h); });
        });
    }

    static void cancel() { latest++; }

    /** Words in a text that answer the query. Empty until the finder is ready. */
    static List<int[]> marks(Context c, String text, String query) {
        Finder f = ready;
        return f == null || of != Content.get(c) ? new java.util.ArrayList<>() : f.marks(text, query);
    }
}
