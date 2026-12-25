package com.ab0x.adhkar;

import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.List;

/** Write a note. Saved by itself when leaving; an empty note is dropped. */
final class NoteScreen extends Screen {
    private long id;
    private final String page;
    private EditText field;
    private boolean deleted;

    NoteScreen(MainActivity a, long id, String page) {
        super(a);
        this.id = id;
        this.page = page == null ? "" : page;
    }

    @Override
    View build() {
        LinearLayout v = Ui.col(a);
        v.setPadding(Ui.dp(a, 20), Ui.dp(a, 18), Ui.dp(a, 12), Ui.dp(a, 8));
        v.addView(Ui.text(a, "ملاحظة", 26, Theme.display, Theme.text));
        Content.Page p = content().page(page);
        if (p != null) v.addView(Ui.text(a, p.chapter.book.title + " ‹ " + p.chapter.title, 13, Theme.kufi, Theme.muted));
        field = new EditText(a);
        field.setBackground(null);
        field.setHint("اكتب الفائدة هنا");
        field.setHintTextColor(Theme.muted);
        field.setTextColor(Theme.text);
        field.setTypeface(Theme.naskh);
        field.setTextSize(21);
        Theme.ink(field);
        field.setGravity(Gravity.TOP | Gravity.START);
        field.setTextDirection(View.TEXT_DIRECTION_RTL);
        field.setPadding(0, Ui.dp(a, 14), 0, Ui.dp(a, 14));
        Store.Note n = store().note(id);
        if (n != null) field.setText(n.text);
        v.addView(field, new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f));
        if (n == null) {
            field.requestFocus();
            field.postDelayed(() -> a.getSystemService(InputMethodManager.class).showSoftInput(field, 0), 220);
        }
        return v;
    }

    @Override
    void onHide() {
        a.hideKeyboard();
        if (deleted) return;
        String t = field.getText().toString().trim();
        Store.Note n = store().note(id);
        if (t.isEmpty()) {
            if (n != null) store().notes.remove(n);
        } else if (n == null) {
            n = new Store.Note();
            n.id = id = System.currentTimeMillis();
            n.page = page;
            n.time = n.id;
            n.text = t;
            store().notes.add(0, n);
        } else if (!n.text.equals(t)) {
            n.text = t;
            n.time = System.currentTimeMillis();
        }
        store().saveNotes();
    }

    @Override
    List<Rail.Item> rail() {
        List<Rail.Item> l = new ArrayList<>();
        l.add(new Rail.Item(R.drawable.ic_delete, "حذف", () -> {
            LinearLayout b = a.panel.begin("حذف الملاحظة؟");
            b.addView(Ui.item(a, R.drawable.ic_delete, "حذف", Theme.danger, v -> {
                Store.Note n = store().note(id);
                if (n != null) store().notes.remove(n);
                store().saveNotes();
                deleted = true;
                a.panel.close(false);
                a.back();
            }));
            b.addView(Ui.item(a, R.drawable.ic_close, "إبقاء", Theme.text, v -> a.panel.close(true)));
        }));
        l.add(new Rail.Item(R.drawable.ic_share, "مشاركة", () -> {
            String t = field.getText().toString().trim();
            if (!t.isEmpty()) a.share(t);
        }));
        Content.Page p = content().page(page);
        if (p != null) l.add(new Rail.Item(R.drawable.ic_s_book, "الصفحة", () -> a.replace(new ReaderScreen(a, p, null))));
        java.util.Collections.reverse(l);
        l.add(0, new Rail.Item(R.drawable.ic_check, "تم", a::back).primary());
        return l;
    }
}
