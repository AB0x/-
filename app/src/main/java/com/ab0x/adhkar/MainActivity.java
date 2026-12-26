package com.ab0x.adhkar;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayDeque;
import java.util.Locale;

public class MainActivity extends Activity {
    static final String TARGET = "target";
    private final ArrayDeque<Screen> stack = new ArrayDeque<>();
    private FrameLayout body, overlay;
    private Inlay inlay;
    Pearl pearl;
    int insL, insT, insR, insB, navB;
    private boolean typing;
    /** While the customise panel is open the strip shows its tabs. */
    java.util.function.Supplier<java.util.List<Rail.Item>> railOverride;
    Rail rail;
    Panel panel;
    private FrameLayout root;
    private Grip grip;
    private LinearLayout bar;
    private Runnable hideBar;

    @Override
    protected void attachBaseContext(Context base) {
        // The app is Arabic whatever the phone language is, so system menus (copy, share) follow it.
        // Only the language is overridden; everything else keeps following the phone.
        Configuration cfg = new Configuration();
        cfg.fontScale = 0;
        cfg.setLocale(new Locale("ar"));
        super.attachBaseContext(base.createConfigurationContext(cfg));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Theme.night = Theme.night(getApplicationContext().getResources().getConfiguration());
        Theme.load(this);
        buildFrame();
        stack.push(new HomeScreen(this));
        if (b != null && b.getString("page") != null) {
            Content.Page p = Content.get(this).page(b.getString("page"));
            if (p != null) stack.push(new ReaderScreen(this, p, null));
        }
        show(0);
        if (b == null) handle(getIntent());
        Launcher.sync(this);
        Search.warm(this);
        Daily.schedule(this);
        if (Content.get(this).sample && Original.installed(this)) importBook();
    }

    private boolean importing;

    /** Copies the book from the original app. Runs by itself the first time the original is found on the phone. */
    void importBook() {
        if (importing) return;
        importing = true;
        say("يجري نقل نصوص «حصن المؤمن»…", null, null);
        new Thread(() -> {
            BookImport.Result r = null;
            Throwable err = null;
            try {
                r = BookImport.run(getApplicationContext());
            } catch (Throwable e) {
                err = e;
                android.util.Log.e("ADHKAR", "IMPORT FAILED", e);
            }
            BookImport.Result ok = r;
            Throwable bad = err;
            runOnUiThread(() -> {
                importing = false;
                if (isDestroyed()) return;
                if (ok == null) {
                    say("لم يكتمل النقل، ولم يتغير شيء: " + bad.getMessage(), null, null);
                    return;
                }
                Content.reload();
                Search.warm(this);
                Store.get(this).afterImport(Content.get(this));
                Launcher.sync(this);
                while (stack.size() > 1) stack.pop().onHide();
                rebuild();
                ((HomeScreen) top()).open(HomeScreen.INDEX, null);
                LinearLayout b = panel.begin("اكتمل نقل «حصن المؤمن»");
                TextView t = Ui.text(this, "الصفحات: " + ArabicText.digits(ok.pages) + "\nالفصول: " + ArabicText.digits(ok.chapters) + "\nالكتب: " + ArabicText.digits(ok.books)
                        + "\n\nقورنت كل صفحة بالأصل فطابقته حرفًا بحرف. يمكنك الآن الاستغناء عن التطبيق الأصلي."
                        + (ok.named ? "" : "\n\nتعذّر التأكد من أسماء الكتب، فظهرت مرقّمة."), 15, Theme.kufi, Theme.text);
                t.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 12));
                b.addView(t);
                panel.footer(Ui.item(this, R.drawable.ic_check, "تم", Theme.accent, v -> panel.close(true)));
            });
        }).start();
    }

    /** Applies a theme change in place, so the user stays on the same screen. */
    void rebuild() {
        panel.close(false);
        railOverride = null;
        top().onHide();
        Theme.load(this);
        for (Screen s : stack) s.view = null;
        buildFrame();
        show(0);
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        boolean was = Theme.dark;
        Theme.night = Theme.night(c);
        Theme.load(this);
        if (was != Theme.dark) rebuild();
    }

    /** Keeps screen readers on the open panel. */
    void hideContent(boolean hide) {
        body.setImportantForAccessibility(hide ? View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS : View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
    }

    private void buildFrame() {
        splash();
        bar = null;
        getWindow().setBackgroundDrawable(new ColorDrawable(Theme.mix(Theme.toneA, Theme.toneB, 0.5f)));
        FrameLayout root = new FrameLayout(this);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); // the strip is physically on the right
        FrameLayout.LayoutParams all = new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH);
        pearl = new Pearl(this);
        root.addView(pearl, all);
        inlay = new Inlay(this);
        inlay.setAlpha(0f);
        root.addView(inlay, new FrameLayout.LayoutParams(Ui.MATCH, Ui.dp(this, 270), Gravity.TOP));
        body = new FrameLayout(this);
        body.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.addView(body, all);
        overlay = new FrameLayout(this);
        overlay.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.addView(overlay, all);
        rail = new Rail(this);
        root.addView(rail, new FrameLayout.LayoutParams(Ui.dp(this, Rail.space(this)), Ui.MATCH, Gravity.RIGHT));
        rail.moved = () -> { if (grip != null) grip.place(); };
        grip = null;
        this.root = root;
        setContentView(root);
        panel = new Panel(this, overlay);
        layout();

        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            getWindow().setNavigationBarContrastEnforced(false);
            WindowInsetsController ic = getWindow().getInsetsController();
            int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            if (ic != null) ic.setSystemBarsAppearance(Theme.dark ? 0 : light, light);
            root.setOnApplyWindowInsetsListener((v, in) -> {
                Insets s = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                int ime = in.getInsets(WindowInsets.Type.ime()).bottom;
                insL = s.left;
                insT = s.top;
                insR = s.right;
                navB = s.bottom;
                typing = ime > s.bottom;
                insB = Math.max(s.bottom, ime);
                layout();
                return WindowInsets.CONSUMED;
            });
            root.requestApplyInsets();
        } else {
            getWindow().setStatusBarColor(Theme.spine);
            getWindow().setNavigationBarColor(Color.BLACK);
        }
    }

    /** The handle that resizes the strip, shown only while it is being customised. */
    void grip(Grip g) {
        if (grip != null) root.removeView(grip);
        grip = g;
        if (g == null) return;
        root.addView(g, new FrameLayout.LayoutParams(Ui.dp(this, Grip.SIZE), Ui.dp(this, Grip.SIZE), Gravity.TOP | Gravity.LEFT));
        g.place();
    }

    /** The start-up screen takes the chosen ground too, so opening the app does not flash white. */
    private void splash() {
        if (Build.VERSION.SDK_INT < 31) return;
        int t = Store.get(this).theme();
        getSplashScreen().setSplashScreenTheme(t == 1 ? R.style.Splash_Light : t == 2 ? R.style.Splash_Dark : t == 3 ? R.style.Splash_Beige : t == 4 ? R.style.Splash_Scroll : R.style.App);
    }

    /** Room taken on the right by the strip and the screen edge. */
    int barSpace() { return Ui.dp(this, Rail.space(this)) + insR; }

    /** Places everything around the system bars, the keyboard and the strip. */
    void layout() {
        body.setPadding(insL, insT, barSpace() - Ui.dp(this, Rail.GAP - 1), insB);
        ((FrameLayout.LayoutParams) rail.getLayoutParams()).rightMargin = insR;
        ((FrameLayout.LayoutParams) rail.getLayoutParams()).topMargin = insT;
        rail.getLayoutParams().width = Ui.dp(this, Rail.space(this));
        rail.requestLayout();
        padRail();
        panel.pad();
    }

    void padRail() {
        int h = getWindowManager().getDefaultDisplay().getHeight();
        if (Build.VERSION.SDK_INT >= 30) h = getWindowManager().getCurrentWindowMetrics().getBounds().height();
        rail.pad(insB, typing ? 0 : Ui.dp(this, Store.get(this).barLift()), h - insT - navB);
    }

    /** After the customise panel: other screens pick up the new text and sizes the next time they are drawn. */
    void restyled() {
        for (Screen s : stack) if (s != top() || !(s instanceof ReaderScreen)) s.view = null;
        layout();
        if (top().view == null) show(0);
        else refreshRail();
    }

    /** Star pattern follows the heading: full at the top of a list, gone once it has scrolled away. */
    void scrolled(int px) {
        float want = top().inlay();
        inlay.animate().cancel();
        inlay.setAlpha(want * Math.max(0f, 1f - px / (float) Ui.dp(this, 170)));
    }

    // ---- navigation ----

    Screen top() { return stack.peek(); }

    void push(Screen s) {
        panel.close(false);
        Screen o = top();
        if (o != null) o.onHide();
        stack.push(s);
        show(1);
    }

    void replace(Screen s) {
        Screen o = stack.pop();
        o.onHide();
        stack.push(s);
        show(0);
    }

    void back() {
        if (panel.open()) {
            panel.close(true);
            return;
        }
        if (stack.size() <= 1) {
            HomeScreen h = (HomeScreen) top();
            if (!h.toIndex()) finish();
            return;
        }
        stack.pop().onHide();
        show(-1);
    }

    void home(int tab, String book) {
        while (stack.size() > 1) stack.pop().onHide();
        HomeScreen h = (HomeScreen) top();
        show(-1);
        h.open(tab, book);
    }

    /** dir: 1 forward, -1 back, 0 none. New screens come from the left, as pages do in Arabic. */
    private void show(int dir) {
        Screen s = top();
        if (s.view == null) s.view = s.build();
        body.removeAllViews();
        body.addView(s.view, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        s.onShow();
        refreshRail();
        inlay.animate().cancel();
        inlay.animate().alpha(s.inlay()).setDuration(260).start();
        boolean keep = s instanceof ReaderScreen && Store.get(this).keepOn();
        if (keep) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        s.view.setTranslationX(0);
        s.view.setAlpha(1f);
        if (dir != 0) {
            s.view.setAlpha(0f);
            s.view.setTranslationX(-dir * Ui.dp(this, 28));
            s.view.animate().alpha(1f).translationX(0).setDuration(150).start();
        }
    }

    void refreshRail() {
        if (railOverride != null) rail.set(railOverride.get(), java.util.Collections.emptyList());
        else rail.set(top().rail(), top().tools());
    }

    @Override
    public void onBackPressed() { back(); }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        handle(i);
    }

    private void handle(Intent i) {
        String t = i == null ? null : i.getStringExtra(TARGET);
        if (t != null) {
            panel.close(false);
            while (stack.size() > 1) stack.pop().onHide();
            show(0);
            go(t);
        }
        if (BuildConfig.DEBUG && i != null) Debug.handle(this, i);
    }

    static final String PAGE = "page:";
    static final int ASK = 7;
    /** Runs once the user has answered the notification permission. */
    Runnable answered;

    @Override
    public void onRequestPermissionsResult(int code, String[] what, int[] got) {
        super.onRequestPermissionsResult(code, what, got);
        if (code == ASK && answered != null) answered.run();
        answered = null;
    }

    /** Opens a shortcut target: a chapter id, a book id, "search", or one page (from the hadith of the day). */
    void go(String target) {
        if (target.startsWith(PAGE)) {
            Content.Page p = Content.get(this).page(target.substring(PAGE.length()));
            if (p != null) push(new ReaderScreen(this, p, null));
            return;
        }
        if ("search".equals(target)) {
            push(new SearchScreen(this));
            return;
        }
        Content c = Content.get(this);
        Content.Chapter ch = c.chapter(target);
        if (ch != null) push(new ReaderScreen(this, ch.pages.get(0), null));
        else if (c.book(target) != null && c.book(target).chapters.size() == 1) push(new ReaderScreen(this, c.book(target).chapters.get(0).pages.get(0), null));
        else if (c.book(target) != null) home(HomeScreen.INDEX, target);
        else say("هذا الفصل غير موجود في النصوص الحالية", null, null);
    }

    @Override
    protected void onSaveInstanceState(Bundle o) {
        super.onSaveInstanceState(o);
        if (top() instanceof ReaderScreen) o.putString("page", ((ReaderScreen) top()).page.id());
    }

    @Override
    protected void onPause() {
        top().onHide();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (top().view != null) top().onShow();
    }

    // ---- shortcuts panel ----

    void openShortcuts() {
        if (panel.open()) {
            panel.close(true);
            return;
        }
        LinearLayout b = panel.begin("المختصرات");
        Store st = Store.get(this);
        if (st.shortcuts.isEmpty()) b.addView(Ui.empty(this, "لا مختصرات بعد. أضف الفصول التي تفتحها كثيرًا."));
        for (Store.Shortcut s : st.shortcuts) {
            boolean ok = Content.get(this).chapter(s.target) != null || Content.get(this).book(s.target) != null;
            LinearLayout r = Ui.item(this, Icons.res(s.icon), s.title, ok ? Theme.text : Theme.muted, v -> {
                panel.close(false);
                go(s.target);
            });
            r.setOnLongClickListener(v -> {
                panel.close(false);
                editShortcuts();
                return true;
            });
            b.addView(r, Ui.lp(Ui.MATCH, Ui.WRAP));
        }
        LinearLayout f = Ui.item(this, R.drawable.ic_edit, "تعديل القائمة", Theme.accent, v -> {
            panel.close(false);
            editShortcuts();
        });
        panel.footer(f);
    }

    void editShortcuts() {
        if (!(top() instanceof ShortcutsScreen)) push(new ShortcutsScreen(this));
    }

    // ---- shared actions ----

    void say(String msg, String action, Runnable run) {
        if (bar != null) overlay.removeView(bar);
        if (hideBar != null) overlay.removeCallbacks(hideBar);
        LinearLayout b = bar = Ui.row(this);
        b.setBackground(Ui.round(Theme.toast, Ui.dp(this, 18)));
        b.setElevation(Ui.dp(this, 6));
        b.setPadding(Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 14), Ui.dp(this, 4));
        if (action != null) { // action first = right side
            TextView t = Ui.text(this, action, 14, Theme.kufiBold, 0xFF7FE0B2);
            t.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
            t.setBackground(Ui.touch(this, null, 10));
            t.setOnClickListener(v -> {
                overlay.removeView(b);
                run.run();
            });
            b.addView(t, Ui.lp(Ui.WRAP, Ui.WRAP));
        }
        TextView m = Ui.text(this, msg, 13.5f, Theme.kufi, 0xFFF1F7F4);
        m.setPadding(Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12));
        b.addView(m, Ui.grow());
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP, Gravity.BOTTOM);
        int g = Ui.dp(this, 12);
        p.setMargins(insL + g, g, barSpace(), insB + g);
        overlay.addView(b, p);
        hideBar = () -> overlay.removeView(b);
        overlay.postDelayed(hideBar, action == null ? 2200 : 5000);
    }

    void copy(String text) {
        getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("أذكار", text));
        say("نُسخ النص", null, null);
    }

    void share(String text) {
        startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null));
    }

    void tick(View v) { v.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); }

    void hideKeyboard() { getSystemService(InputMethodManager.class).hideSoftInputFromWindow(body.getWindowToken(), 0); }
}
