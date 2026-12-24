package com.ab0x.adhkar;

import android.view.View;

import java.util.List;

/** One full screen: content on the left, its buttons on the rail. */
abstract class Screen {
    final MainActivity a;
    View view;

    Screen(MainActivity a) { this.a = a; }

    abstract View build();
    abstract List<Rail.Item> rail();
    /** Called every time the screen comes to the front. */
    void onShow() {}
    void onHide() {}

    Content content() { return Content.get(a); }
    Store store() { return Store.get(a); }

    Rail.Item back() { return new Rail.Item(R.drawable.ic_back, "رجوع", a::back); }
    Rail.Item shortcuts() { return new Rail.Item(R.drawable.ic_shortcuts, "المختصرات", a::openShortcuts).primary(); }
}
