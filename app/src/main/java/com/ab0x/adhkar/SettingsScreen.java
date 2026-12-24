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
        return s;
    }

    @Override
    void onShow() { render(); }

    @Override
    List<Rail.Item> rail() { return Arrays.asList(back(), shortcuts()); }

    private void head(String t) {
        View h = Ui.text(a, t, 16, Theme.kufiBold, Theme.accent);
        h.setPadding(Ui.dp(a, 20), Ui.dp(a, 18), Ui.dp(a, 20), Ui.dp(a, 4));
        v.addView(h);
    }

    private void choice(String t, boolean on, Runnable r) {
        LinearLayout i = Ui.item(a, on ? R.drawable.ic_radio_on : R.drawable.ic_radio_off, t, Theme.text, x -> r.run());
        i.setSelected(on);
        v.addView(i, Ui.lp(Ui.MATCH, Ui.WRAP));
    }

    private void render() {
        v.removeAllViews();
        View t = Ui.text(a, "الإعدادات", 34, Theme.display, Theme.text);
        t.setPadding(Ui.dp(a, 20), 0, Ui.dp(a, 20), 0);
        v.addView(t);

        head("المختصرات");
        v.addView(Ui.item(a, R.drawable.ic_shortcuts, "تعديل قائمة المختصرات", Theme.text, x -> a.editShortcuts()));

        head("المظهر");
        String[] n = {"حسب الجوال", "فاتح", "داكن"};
        for (int i = 0; i < 3; i++) {
            int k = i;
            choice(n[i], store().theme() == i, () -> {
                store().theme(k);
                a.rebuild();
            });
        }

        head("القراءة");
        v.addView(Ui.item(a, R.drawable.ic_add, "تكبير الخط", Theme.text, x -> size(2)));
        v.addView(Ui.item(a, R.drawable.ic_remove, "تصغير الخط", Theme.text, x -> size(-2)));
        View p = Ui.text(a, ArabicText.excerpt(content().chapters.get(0).pages.get(0).body, 60), store().textSize(), Theme.naskh, Theme.text);
        p.setPadding(Ui.dp(a, 20), Ui.dp(a, 4), Ui.dp(a, 20), Ui.dp(a, 8));
        v.addView(p);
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
                + "\nالخطوط: Amiri وNoto Kufi Arabic وReem Kufi (رخصة OFL). الأيقونات: Material Icons (رخصة Apache 2.0).\nالتطبيق يعمل دون إنترنت ولا يطلب أي إذن.\nالإصدار " + ArabicText.digits(BuildConfig.VERSION_NAME), 12.5f, Theme.kufi, Theme.muted);
        about.setPadding(Ui.dp(a, 20), Ui.dp(a, 24), Ui.dp(a, 20), 0);
        v.addView(about);
    }

    private void size(int d) {
        store().textSize(Math.max(16, Math.min(44, store().textSize() + d)));
        render();
    }
}
