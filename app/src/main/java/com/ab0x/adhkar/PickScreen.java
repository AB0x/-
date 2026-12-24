package com.ab0x.adhkar;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.ListView;

import java.util.Collections;
import java.util.List;

/** Choose chapters, or whole books, for the shortcuts. Tapping again removes. */
final class PickScreen extends Screen {
    PickScreen(MainActivity a) { super(a); }

    @Override
    View build() {
        ListView l = HomeScreen.list(a);
        LinearLayout h = Ui.col(a);
        h.setPadding(Ui.dp(a, 20), Ui.dp(a, 18), Ui.dp(a, 20), Ui.dp(a, 14));
        h.addView(Ui.text(a, "إضافة مختصرات", 26, Theme.kufiBold, Theme.text));
        h.addView(Ui.text(a, "اضغط على الفصول التي تريدها، أو على عنوان الكتاب كله.", 15, Theme.kufi, Theme.muted));
        l.addHeaderView(h, null, false);
        IndexAdapter ad = new IndexAdapter(a, true);
        l.setAdapter(ad);
        l.setFastScrollEnabled(ad.getCount() > 40);
        l.setOnItemClickListener((p, v, i, id) -> {
            Object o = p.getItemAtPosition(i);
            if (o instanceof Content.Chapter) store().toggleShortcut(((Content.Chapter) o).id, ((Content.Chapter) o).title);
            else if (o instanceof Content.Book) store().toggleShortcut(((Content.Book) o).id, ((Content.Book) o).title);
            ad.notifyDataSetChanged();
        });
        return l;
    }

    @Override
    List<Rail.Item> rail() { return Collections.singletonList(new Rail.Item(R.drawable.ic_check, "تم", a::back).primary()); }
}
