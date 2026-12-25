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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Search with the field at the bottom, above the keyboard. Ignores diacritics and hamza forms. */
final class SearchScreen extends Screen {
    private static final class Hit { Content.Page p; CharSequence text; }

    private final Map<Content.Page, ArabicText.Folded[]> forms = new HashMap<>();
    private final List<Hit> hits = new ArrayList<>();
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
        ListView l = HomeScreen.list(a);
        l.setStackFromBottom(false);
        adapter = new BaseAdapter() {
            @Override public int getCount() { return hits.size(); }
            @Override public Object getItem(int i) { return hits.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View o, ViewGroup g) {
                Hit h = hits.get(i);
                LinearLayout r = Ui.col(a);
                r.setPadding(Ui.dp(a, 20), Ui.dp(a, 10), Ui.dp(a, 12), Ui.dp(a, 12));
                TextView t = Ui.text(a, h.text, 20, Theme.naskh, Theme.text);
                t.setMaxLines(3);
                r.addView(t);
                r.addView(Ui.text(a, h.p.chapter.book.title + " ‹ " + h.p.chapter.title, 12.5f, Theme.kufi, Theme.muted));
                return r;
            }
        };
        l.setAdapter(adapter);
        l.setOnItemClickListener((p, x, i, id) -> {
            a.hideKeyboard();
            a.push(new ReaderScreen(a, hits.get(i).p, field.getText().toString()));
        });
        v.addView(l, new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f));
        info = Ui.text(a, "", 12.5f, Theme.kufi, Theme.muted);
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

    private void search() {
        String q = field.getText().toString();
        hits.clear();
        String fq = ArabicText.fold(q, false).text.trim();
        if (fq.length() >= 2) {
            for (Content.Chapter c : content().chapters) {
                boolean inTitle = ArabicText.fold(c.title, false).text.contains(fq);
                for (Content.Page p : c.pages) {
                    String s = p.notes.isEmpty() ? p.body : p.body + "\n" + p.notes;
                    ArabicText.Folded[] f = forms.get(p);
                    if (f == null) forms.put(p, f = ArabicText.forms(s));
                    List<int[]> m = ArabicText.find(s, f, q);
                    if (m.isEmpty() && !(inTitle && p.index == 0)) continue;
                    Hit h = new Hit();
                    h.p = p;
                    h.text = m.isEmpty() ? ArabicText.excerpt(s, 110) : around(s, m.get(0));
                    hits.add(h);
                }
            }
            info.setText(hits.isEmpty() ? "لا نتائج. جرّب كلمة أقصر أو جزءًا من الكلمة." : "عدد الصفحات: " + ArabicText.digits(hits.size()));
        } else info.setText("");
        adapter.notifyDataSetChanged();
    }

    private static CharSequence around(String s, int[] m) {
        int b = m[0] > 45 ? s.lastIndexOf(' ', m[0] - 35) + 1 : 0;
        int e = s.length() - m[1] > 80 ? s.indexOf(' ', m[1] + 60) : s.length();
        if (e < 0) e = s.length();
        String pre = b > 0 ? "… " : "";
        SpannableString r = new SpannableString(pre + s.substring(b, e).replace('\n', ' ') + (e < s.length() ? " …" : ""));
        int d = pre.length() - b;
        r.setSpan(new BackgroundColorSpan(Theme.mark), m[0] + d, m[1] + d, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return r;
    }
}
