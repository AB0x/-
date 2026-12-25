package com.ab0x.adhkar;

import android.view.View;

import java.util.List;

/** One full screen: content on the left, its buttons on the rail. */
abstract class Screen {
    final MainActivity a;
    View view;

    Screen(MainActivity a) { this.a = a; }

    abstract View build();
    /** Main buttons, first one on top. */
    abstract List<Rail.Item> rail();
    /** Occasional buttons, in their own group above. */
    List<Rail.Item> tools() { return java.util.Collections.emptyList(); }
    /** How visible the star pattern behind the heading is. */
    float inlay() { return 0f; }
    /** Called every time the screen comes to the front. */
    void onShow() {}
    void onHide() {}

    Content content() { return Content.get(a); }
    Store store() { return Store.get(a); }

    Rail.Item back() { return new Rail.Item(R.drawable.ic_back, "رجوع", a::back); }
    Rail.Item indexButton() { return new Rail.Item(R.drawable.ic_index, "الفهرس", () -> a.home(HomeScreen.INDEX, null)); }
    Rail.Item shortcuts() { return new Rail.Item(R.drawable.ic_shortcuts, "المختصرات", a::openShortcuts).primary(); }
}
