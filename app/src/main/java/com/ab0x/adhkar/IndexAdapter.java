package com.ab0x.adhkar;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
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

    private static String chapters(int n) {
        if (n == 1) return "فصل واحد";
        if (n == 2) return "فصلان";
        int m = n % 100;
        return ArabicText.digits(n) + (m >= 3 && m <= 10 ? " فصول" : m >= 11 ? " فصلًا" : " فصل");
    }

    @Override public int getCount() { return rows.size(); }
    @Override public Object getItem(int i) { return rows.get(i); }
    @Override public long getItemId(int i) { return i; }
    @Override public int getViewTypeCount() { return 2; }
    @Override public int getItemViewType(int i) { return rows.get(i) instanceof Content.Book ? 0 : 1; }

    /** Hairline under a chapter, left out before the next book. */
    private static final class Under extends android.graphics.drawable.Drawable {
        private final android.graphics.Paint p = new android.graphics.Paint();
        private final int side, end;
        boolean show;
        Under(Context c) {
            p.setColor(Theme.line);
            p.setStrokeWidth(Math.max(1, Ui.dp(c, 0.7f)));
            side = Ui.dp(c, 20);
            end = Ui.dp(c, 12);
        }
        @Override public void draw(android.graphics.Canvas k) {
            android.graphics.Rect b = getBounds();
            if (show) k.drawLine(b.left + side, b.bottom - 1, b.right - end, b.bottom - 1, p);
        }
        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(android.graphics.ColorFilter f) {}
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    private LinearLayout make(boolean book) {
        LinearLayout r = Ui.row(c);
        TextView t = book ? Ui.text(c, "", 16, Theme.kufiBold, Theme.accent) : Ui.text(c, "", 21, Theme.naskh, Theme.text);
        ImageView ic = Ui.icon(c, R.drawable.ic_check, Theme.accent);
        int s = Ui.dp(c, book && !pick ? 18 : 26);
        LinearLayout.LayoutParams p = Ui.lp(s, s);
        p.setMarginEnd(Ui.dp(c, 10));
        r.addView(ic, p);
        r.addView(t, book ? Ui.lp(Ui.WRAP, Ui.WRAP) : Ui.grow());
        if (book) { // fine line running out from the title
            View l = new View(c);
            int a = Theme.accent & 0xFFFFFF;
            l.setBackground(new GradientDrawable(GradientDrawable.Orientation.RIGHT_LEFT, new int[]{0x66000000 | a, a}));
            LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(0, Math.max(1, Ui.dp(c, 1)), 1f);
            q.setMarginStart(Ui.dp(c, 12));
            r.addView(l, q);
        }
        TextView n = Ui.text(c, "", 12.5f, Theme.kufi, Theme.muted);
        LinearLayout.LayoutParams q = Ui.lp(Ui.WRAP, Ui.WRAP);
        q.setMarginStart(Ui.dp(c, 8));
        r.addView(n, q);
        r.setPadding(Ui.dp(c, 20), Ui.dp(c, book ? 20 : 5), Ui.dp(c, 12), Ui.dp(c, book ? 6 : 5));
        r.setMinimumHeight(Ui.dp(c, book ? 58 : 54));
        if (!book) r.setBackground(new Under(c));
        return r;
    }

    @Override
    public View getView(int i, View v, ViewGroup parent) {
        Object o = rows.get(i);
        boolean book = o instanceof Content.Book;
        LinearLayout r = v == null ? make(book) : (LinearLayout) v;
        ImageView ic = (ImageView) r.getChildAt(0);
        TextView t = (TextView) r.getChildAt(1), n = (TextView) r.getChildAt(r.getChildCount() - 1);
        String id = book ? ((Content.Book) o).id : ((Content.Chapter) o).id;
        t.setText(book ? ((Content.Book) o).title : ((Content.Chapter) o).title);
        if (!book) {
            Under u = (Under) r.getBackground();
            u.show = i + 1 < rows.size() && rows.get(i + 1) instanceof Content.Chapter;
            r.invalidate();
        }
        if (pick) {
            boolean in = Store.get(c).shortcutFor(id) != null;
            ic.setImageResource(in ? R.drawable.ic_check : R.drawable.ic_add);
            ic.setImageTintList(ColorStateList.valueOf(in ? Theme.accent : Theme.muted));
            r.setContentDescription(t.getText() + (in ? "، مضاف" : ""));
        } else {
            boolean folded = book && Store.get(c).folded(id);
            ic.setVisibility(book ? View.VISIBLE : View.GONE);
            if (book) {
                ic.setImageTintList(null);
                ic.setScaleType(ImageView.ScaleType.FIT_XY);
                ic.setImageDrawable(new Inlay.Star(c, !folded));
            }
            n.setText(folded ? chapters(((Content.Book) o).chapters.size()) : "");
        }
        n.setVisibility(n.length() == 0 ? View.GONE : View.VISIBLE);
        return r;
    }
}
