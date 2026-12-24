package com.ab0x.adhkar;

/** Icons the user can give a shortcut. */
final class Icons {
    private Icons() {}

    static final String[] KEYS = {"sun", "moon", "daynight", "mosque", "bed", "book", "dua", "heart", "shield", "star",
            "water", "food", "clothes", "home", "travel", "car", "rain", "health", "people", "public"};
    private static final int[] RES = {R.drawable.ic_s_sun, R.drawable.ic_s_moon, R.drawable.ic_s_daynight, R.drawable.ic_s_mosque,
            R.drawable.ic_s_bed, R.drawable.ic_s_book, R.drawable.ic_s_dua, R.drawable.ic_s_heart, R.drawable.ic_s_shield, R.drawable.ic_s_star,
            R.drawable.ic_s_water, R.drawable.ic_s_food, R.drawable.ic_s_clothes, R.drawable.ic_s_home, R.drawable.ic_s_travel, R.drawable.ic_s_car,
            R.drawable.ic_s_rain, R.drawable.ic_s_health, R.drawable.ic_s_people, R.drawable.ic_s_public};
    static final String[] NAMES = {"شمس", "قمر", "صباح ومساء", "مسجد", "سرير", "كتاب", "دعاء", "قلب", "درع", "نجمة",
            "ماء", "طعام", "لباس", "بيت", "سفر", "سيارة", "مطر", "مرض", "ناس", "عالم"};

    private static final String[][] HINTS = {
            {"daynight", "الصباح والمساء"}, {"sun", "الصباح", "الاستيقاظ"}, {"moon", "المساء", "الليل", "الوتر"}, {"bed", "النوم", "المنام"},
            {"water", "الوضوء", "الغسل", "الخلاء"}, {"mosque", "الصلاة", "المسجد", "الاذان", "الركوع", "السجود", "التشهد", "القنوت", "الحج"},
            {"food", "الطعام", "الاكل", "الشرب", "الصيام", "الافطار"}, {"clothes", "الثوب", "اللباس"}, {"home", "المنزل", "البيت"},
            {"travel", "السفر", "المسافر"}, {"car", "الركوب", "الدابه"}, {"rain", "المطر", "الاستسقاء", "الريح", "الرعد"},
            {"health", "المريض", "المرض", "الرقيه", "الجنازه", "الميت"}, {"people", "السلام", "النكاح", "الاستئذان"}, {"shield", "الكرسي", "العدو", "الجهاد"},
            {"dua", "دعاء", "الدعاء", "ادعيه", "الاستغفار"}, {"star", "فضل"}, {"book", "القران", "سوره"}};

    static int res(String key) {
        for (int i = 0; i < KEYS.length; i++) if (KEYS[i].equals(key)) return RES[i];
        return R.drawable.ic_s_book;
    }

    static String guess(String title) {
        String t = ArabicText.fold(title, false).text;
        for (String[] h : HINTS)
            for (int i = 1; i < h.length; i++) if (t.contains(ArabicText.fold(h[i], false).text)) return h[0];
        return "book";
    }
}
