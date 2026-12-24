package com.ab0x.adhkar;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Books and their chapters. In pick mode a check shows what is already in the shortcuts. */
final class IndexAdapter extends BaseAdapter {
    private final Context c;
    private final boolean pick;
    final List<Object> rows = new ArrayList<>();

    IndexAdapter(Context c, boolean pick) {
        this.c = c;
        this.pick = pick;
        refresh();
    }

    void refresh() {
        rows.clear();
        Store st = Store.get(c);
        for (Content.Book b : Content.get(c).books) {
            rows.add(b);
            if (pick || !st.folded(b.id)) rows.addAll(b.chapters);
        }
        notifyDataSetChanged();
    }

    int position(String bookId) {
        for (int i = 0; i < rows.size(); i++) if (rows.get(i) instanceof Content.Book && ((Content.Book) rows.get(i)).id.equals(bookId)) return i;
        return -1;
    }

    @Override public int getCount() { return rows.size(); }
    @Override public Object getItem(int i) { return rows.get(i); }
    @Override public long getItemId(int i) { return i; }
    @Override public int getViewTypeCount() { return 2; }
    @Override public int getItemViewType(int i) { return rows.get(i) instanceof Content.Book ? 0 : 1; }

    @Override
    public View getView(int i, View v, ViewGroup parent) {
        Object o = rows.get(i);
        boolean book = o instanceof Content.Book;
        LinearLayout r = (LinearLayout) v;
        if (r == null) {
            r = Ui.row(c);
            TextView t = book ? Ui.text(c, "", 20, Theme.kufiBold, Theme.accent) : Ui.text(c, "", 21, Theme.naskh, Theme.text);
            ImageView ic = Ui.icon(c, R.drawable.ic_check, Theme.accent);
            LinearLayout.LayoutParams p = Ui.lp(Ui.dp(c, 26), Ui.dp(c, 26));
            p.setMarginEnd(Ui.dp(c, 12));
            r.addView(ic, p);
            r.addView(t, Ui.grow());
            r.addView(Ui.text(c, "", 14, Theme.kufi, Theme.muted), Ui.lp(Ui.WRAP, Ui.WRAP));
            r.setPadding(Ui.dp(c, 20), Ui.dp(c, book ? 14 : 4), Ui.dp(c, 20), Ui.dp(c, book ? 12 : 4));
            r.setMinimumHeight(Ui.dp(c, 54));
            if (book) r.setBackgroundColor(Theme.surface);
        }
        ImageView ic = (ImageView) r.getChildAt(0);
        TextView t = (TextView) r.getChildAt(1), n = (TextView) r.getChildAt(2);
        String id = book ? ((Content.Book) o).id : ((Content.Chapter) o).id;
        t.setText(book ? ((Content.Book) o).title : ((Content.Chapter) o).title);
        if (pick) {
            boolean in = Store.get(c).shortcutFor(id) != null;
            ic.setImageResource(in ? R.drawable.ic_check : R.drawable.ic_add);
            ic.setImageTintList(android.content.res.ColorStateList.valueOf(in ? Theme.accent : Theme.muted));
            r.setContentDescription(t.getText() + (in ? "، مضاف" : ""));
            n.setText("");
        } else {
            ic.setVisibility(View.GONE);
            if (book) n.setText(Store.get(c).folded(id) ? ArabicText.digits(((Content.Book) o).chapters.size()) : "");
            else {
                int k = ((Content.Chapter) o).pages.size();
                n.setText(k > 1 ? ArabicText.digits(k) : "");
            }
        }
        return r;
    }
}
