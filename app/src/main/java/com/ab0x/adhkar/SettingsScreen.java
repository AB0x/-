package com.ab0x.adhkar;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.util.Arrays;
import java.util.List;

final class SettingsScreen extends Screen {
    private LinearLayout v;

    SettingsScreen(MainActivity a) { super(a); }

    @Override
    View build() {
        ScrollView s = Ui.scroll(a);
        v = Ui.col(a);
        v.setPadding(0, Ui.dp(a, 18), 0, Ui.dp(a, 24));
        s.addView(v);
        s.setOnScrollChangeListener((w, x, y, ox, oy) -> a.scrolled(y));
        return s;
    }

    @Override
    void onShow() { render(); }

    @Override
    List<Rail.Item> rail() { return Arrays.asList(shortcuts(), indexButton(), back()); }

    @Override
    float inlay() { return 1f; }

    private void head(String t) {
        View h = Ui.text(a, t, 16, Theme.kufiBold, Theme.accent);
        h.setPadding(Ui.dp(a, 20), Ui.dp(a, 18), Ui.dp(a, 12), Ui.dp(a, 4));
        v.addView(h);
    }

    private void render() {
        v.removeAllViews();
        View t = Ui.text(a, "الإعدادات", 34, Theme.display, Theme.text);
        t.setPadding(Ui.dp(a, 20), 0, Ui.dp(a, 12), 0);
        v.addView(t);

        head("المختصرات");
        v.addView(Ui.item(a, R.drawable.ic_shortcuts, "تعديل قائمة المختصرات", Theme.text, x -> a.editShortcuts()));

        head("تخصيص الشكل");
        v.addView(Ui.item(a, R.drawable.ic_text, "النص: السُّمك والحجم والخط", Theme.text, x -> Customize.open(a, Customize.TEXT)));
        v.addView(Ui.item(a, R.drawable.ic_bar, "شريط الأزرار: الحجم والأيقونات", Theme.text, x -> Customize.open(a, Customize.BAR)));
        v.addView(Ui.item(a, R.drawable.ic_palette, "الخلفية: فاتح أو داكن أو بيج أو مخطوطة", Theme.text, x -> Customize.open(a, Customize.COLORS)));

        head("حديث اليوم");
        String from = Daily.sourceName(a);
        v.addView(Ui.item(a, R.drawable.ic_s_book, (from.isEmpty() ? "إشعار يومي" : "إشعار من «" + from + "»") + ": " + DailyPanel.count(store().dailyCount()), Theme.text, x -> DailyPanel.open(a, () -> { if (a.top() == this) render(); })));

        head("القراءة");
        boolean k = store().keepOn();
        v.addView(Ui.item(a, k ? R.drawable.ic_box_on : R.drawable.ic_box_off, "إبقاء الشاشة مضاءة أثناء القراءة", Theme.text, x -> {
            store().keepOn(!k);
            render();
        }));

        head("النصوص");
        v.addView(Ui.item(a, R.drawable.ic_download, content().sample ? "نقل نصوص «حصن المؤمن»" : "إعادة نقل النصوص من الأصل", Theme.text, x -> a.push(new ImportScreen(a))));

        if (!content().keyText.isEmpty()) v.addView(Ui.item(a, R.drawable.ic_s_book, "رموز مصادر الأحاديث", Theme.text, x -> {
            LinearLayout b = a.panel.begin(content().keyTitle);
            android.widget.TextView m = Ui.text(a, content().keyText, 19, Theme.naskh, Theme.text);
            m.setTextIsSelectable(true);
            m.setPadding(Ui.dp(a, 16), 0, Ui.dp(a, 16), Ui.dp(a, 8));
            b.addView(m);
        }));

        View about = Ui.text(a, "النص المعروض: " + content().source
                + (content().sample ? "\nنص القرآن من مشروع quran-json (رخصة CC BY 4.0)، وقورن بنسخة ثانية فتطابقا." : "")
                + "\nالخطوط: Amiri وNoto Kufi Arabic وReem Kufi، والخط الأعرض معدّل عن Scheherazade New من SIL (رخصة OFL). الأيقونات: Material Icons (رخصة Apache 2.0). نموذج البحث مُدرَّب على نصوص hadith-api المفتوحة.\nالتطبيق يعمل دون إنترنت، ولا يطلب إلا إذن الإشعارات إذا شغّلت «حديث اليوم».\nالإصدار " + ArabicText.digits(BuildConfig.VERSION_NAME), 12.5f, Theme.kufi, Theme.muted);
        about.setPadding(Ui.dp(a, 20), Ui.dp(a, 24), Ui.dp(a, 12), 0);
        v.addView(about);
    }
}
