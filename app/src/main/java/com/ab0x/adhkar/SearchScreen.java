package com.ab0x.adhkar;

import android.text.Editable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.BackgroundColorSpan;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Search with the field at the bottom, above the keyboard. See {@link Finder} for what counts as a match. */
final class SearchScreen extends Screen {
    private final List<Finder.Hit> hits = new ArrayList<>();
    private String shown = "";
    private static final String HINT = "اكتب كلمة أو موضوعًا، مثل: أذان، سفر، ضيق، مطر";
    private ListView list;
    private EditText field;
    private TextView info;
    private BaseAdapter adapter;
    private final Runnable run = this::search;
    private boolean first = true;

    SearchScreen(MainActivity a) { super(a); }

    @Override
    View build() {
        String had = field == null ? "" : field.getText().toString();
        LinearLayout v = Ui.col(a);
        ListView l = list = HomeScreen.list(a);
        l.setStackFromBottom(false);
        adapter = new BaseAdapter() {
            @Override public int getCount() { return hits.size(); }
            @Override public Object getItem(int i) { return hits.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View o, ViewGroup g) {
                Finder.Hit h = hits.get(i);
                Content.Page p = (Content.Page) h.doc.tag;
                LinearLayout r = Ui.col(a);
                r.setPadding(Ui.dp(a, 20), Ui.dp(a, 12), Ui.dp(a, 12), Ui.dp(a, 12));
                r.addView(Ui.text(a, marked(p.chapter.title), 15, Theme.kufiBold, Theme.accent));
                TextView t = Ui.text(a, around(p.body.isEmpty() ? p.notes : p.body), 20, Theme.naskh, Theme.text);
                t.setMaxLines(3);
                r.addView(t);
                r.addView(Ui.text(a, p.chapter.book.title + (h.direct ? "" : "  ·  قريب في المعنى"), 12.5f, Theme.kufi, Theme.muted));
                return r;
            }
        };
        l.setAdapter(adapter);
        l.setOnItemClickListener((p, x, i, id) -> {
            a.hideKeyboard();
            a.push(new ReaderScreen(a, (Content.Page) hits.get(i).doc.tag, shown));
        });
        v.addView(l, new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f));
        info = Ui.text(a, hits.isEmpty() ? HINT : count(), 12.5f, Theme.kufi, Theme.muted);
        info.setPadding(Ui.dp(a, 20), Ui.dp(a, 6), Ui.dp(a, 12), Ui.dp(a, 2));
        v.addView(info, Ui.lp(Ui.MATCH, Ui.WRAP));
        field = new EditText(a);
        field.setText(had);
        field.setHint("ابحث في الأذكار");
        field.setHintTextColor(Theme.muted);
        field.setTextColor(Theme.text);
        field.setTypeface(Theme.naskh);
        field.setTextSize(21);
        Theme.ink(field);
        field.setSingleLine(true);
        field.setTextDirection(View.TEXT_DIRECTION_RTL);
        field.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_FULLSCREEN);
        field.setBackground(Ui.round(Theme.surface, Ui.dp(a, 22)));
        field.setPadding(Ui.dp(a, 16), Ui.dp(a, 8), Ui.dp(a, 16), Ui.dp(a, 8));
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int b, int c, int d) {}
            @Override public void onTextChanged(CharSequence s, int b, int c, int d) {}
            @Override public void afterTextChanged(Editable e) {
                field.removeCallbacks(run);
                field.postDelayed(run, 120);
            }
        });
        field.setOnEditorActionListener((x, i, k) -> { a.hideKeyboard(); return true; });
        LinearLayout.LayoutParams p = Ui.lp(Ui.MATCH, Ui.WRAP);
        p.setMargins(Ui.dp(a, 16), Ui.dp(a, 6), Ui.dp(a, 10), Ui.dp(a, 12));
        v.addView(field, p);
        return v;
    }

    @Override
    void onShow() {
        if (first) focus();
        first = false;
    }

    @Override
    void onHide() { a.hideKeyboard(); }

    void query(String q) { field.setText(q); }

    private void focus() {
        field.requestFocus();
        field.postDelayed(() -> a.getSystemService(InputMethodManager.class).showSoftInput(field, 0), 220);
    }

    @Override
    List<Rail.Item> rail() {
        return Arrays.asList(
                shortcuts(),
                indexButton(),
                new Rail.Item(R.drawable.ic_close, "مسح", () -> { field.setText(""); focus(); }),
                back());
    }

    private String count() { return "عدد الصفحات: " + ArabicText.digits(hits.size()); }

    private void search() {
        String q = field.getText().toString().trim();
        if (ArabicText.fold(q, false).text.trim().length() < 2) {
            Search.cancel();
            hits.clear();
            shown = "";
            info.setText(HINT);
            adapter.notifyDataSetChanged();
            return;
        }
        if (hits.isEmpty()) info.setText("يجري البحث…");
        Search.ask(a, q, found -> {
            hits.clear();
            hits.addAll(found);
            shown = q;
            info.setText(found.isEmpty() ? "لا نتائج. جرّب كلمة أخرى للموضوع نفسه." : count());
            adapter.notifyDataSetChanged();
            list.setSelection(0);
        });
    }

    private CharSequence marked(String s) {
        SpannableString r = new SpannableString(s);
        for (int[] m : Search.marks(a, s, shown)) r.setSpan(new BackgroundColorSpan(Theme.mark), m[0], m[1], Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return r;
    }

    /** The part of the page with the most matching words, those words marked. */
    private CharSequence around(String s) {
        List<int[]> ms = Search.marks(a, s, shown);
        int from = 0, most = 0;
        for (int i = 0; i < ms.size(); i++) {
            int n = 0;
            while (i + n < ms.size() && ms.get(i + n)[1] - ms.get(i)[0] < 130) n++;
            if (n > most) {
                most = n;
                from = ms.get(i)[0];
            }
        }
        int b = from > 45 ? s.lastIndexOf(' ', from - 35) + 1 : 0;
        int e = s.length() - b > 190 ? s.indexOf(' ', b + 170) : s.length();
        if (e < 0) e = s.length();
        String pre = b > 0 ? "… " : "";
        SpannableString r = new SpannableString(pre + s.substring(b, e).replace('\n', ' ') + (e < s.length() ? " …" : ""));
        int d = pre.length() - b;
        for (int[] m : ms) if (m[0] >= b && m[1] <= e) r.setSpan(new BackgroundColorSpan(Theme.mark), m[0] + d, m[1] + d, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return r;
    }
}
