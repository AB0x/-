package com.ab0x.adhkar;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.io.File;
import java.util.Arrays;
import java.util.List;

/** The texts come from the original app installed on this phone, so nobody retypes them. */
final class ImportScreen extends Screen {
    private boolean busy;

    ImportScreen(MainActivity a) { super(a); }

    @Override
    View build() {
        ScrollView s = new ScrollView(a);
        LinearLayout v = Ui.col(a);
        int g = Ui.dp(a, 20);
        v.setPadding(g, Ui.dp(a, 18), g, Ui.dp(a, 24));
        v.addView(Ui.text(a, "نصوص «حصن المؤمن»", 26, Theme.kufiBold, Theme.text));
        boolean in = Original.installed(a);
        String t = "تُنقل النصوص حرفًا بحرف من التطبيق الأصلي المثبّت على هذا الجوال، دون إعادة كتابة.\n\n" + (in
                ? "التطبيق الأصلي موجود على هذا الجوال.\n\n١. اضغط «إرسال» على اليمين.\n٢. اختر Claude وأرسل الملف في محادثة هذا التطبيق.\n٣. يصلك بعدها تحديث ينقل النصوص كلها.\n\nالملف نصي صغير يصف طريقة تخزين النصوص في التطبيق الأصلي، مع أسطر قليلة منها. لا يحوي شيئًا من بياناتك."
                : "التطبيق الأصلي غير مثبّت على هذا الجوال. ثبّته من متجر Play ثم ارجع إلى هنا.");
        View b = Ui.text(a, t, 18, Theme.kufi, Theme.text);
        ((android.widget.TextView) b).setLineSpacing(Ui.dp(a, 5), 1f);
        b.setPadding(0, Ui.dp(a, 12), 0, 0);
        v.addView(b);
        s.addView(v);
        return s;
    }

    @Override
    void onShow() {}

    @Override
    List<Rail.Item> rail() {
        if (!Original.installed(a)) return Arrays.asList(back(), new Rail.Item(R.drawable.ic_download, "المتجر", this::store_).primary());
        return Arrays.asList(back(),
                new Rail.Item(R.drawable.ic_download, "نسخة كاملة", () -> send(true)),
                new Rail.Item(R.drawable.ic_send, "إرسال", () -> send(false)).primary());
    }

    private void store_() {
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + Original.PKG)));
        } catch (ActivityNotFoundException e) {
            a.say("متجر Play غير متاح على هذا الجوال", null, null);
        }
    }

    private void send(boolean whole) {
        if (busy) return;
        busy = true;
        a.say("يجري تجهيز الملف…", null, null);
        new Thread(() -> {
            try {
                File f = whole ? Original.copy(a) : Original.report(a);
                a.runOnUiThread(() -> {
                    busy = false;
                    Uri u = FileShare.uri(a, f);
                    Intent i = new Intent(Intent.ACTION_SEND).setType(FileShare.type(f.getName())).putExtra(Intent.EXTRA_STREAM, u)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    i.setClipData(android.content.ClipData.newRawUri(f.getName(), u));
                    a.startActivity(Intent.createChooser(i, null));
                });
            } catch (Throwable e) {
                a.runOnUiThread(() -> {
                    busy = false;
                    a.say("تعذّر تجهيز الملف: " + e.getMessage(), null, null);
                });
            }
        }).start();
    }
}
