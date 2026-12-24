package com.ab0x.adhkar;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.util.TypedValue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Reads the original app's own package file, which Android lets any app read once the package is visible to it. */
final class Original {
    private Original() {}

    static final String PKG = "com.alburaawi.hisnulmumin";

    static boolean installed(Context c) {
        try {
            c.getPackageManager().getApplicationInfo(PKG, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    private static File dir(Context c) {
        File d = new File(c.getCacheDir(), "share");
        d.mkdirs();
        return d;
    }

    static File copy(Context c) throws Exception {
        File out = new File(dir(c), "hisn-almumin.apk");
        try (InputStream in = new FileInputStream(c.getPackageManager().getApplicationInfo(PKG, 0).sourceDir); OutputStream o = new FileOutputStream(out)) {
            pipe(in, o);
        }
        return out;
    }

    /** A small text file: which files hold the texts, and a few lines of each. */
    static File report(Context c) throws Exception {
        PackageManager pm = c.getPackageManager();
        PackageInfo pi = pm.getPackageInfo(PKG, 0);
        ApplicationInfo ai = pm.getApplicationInfo(PKG, 0);
        StringBuilder b = new StringBuilder("ADHKAR REPORT 1\n");
        b.append("package ").append(PKG).append(" version ").append(pi.versionName).append(" (").append(pi.versionCode).append(") target ").append(ai.targetSdkVersion).append('\n');
        List<String> apks = new ArrayList<>();
        apks.add(ai.sourceDir);
        if (ai.splitSourceDirs != null) Collections.addAll(apks, ai.splitSourceDirs);
        for (String path : apks) {
            b.append("\n== FILES ").append(new File(path).getName()).append(" ==\n");
            try (ZipFile z = new ZipFile(path)) {
                List<ZipEntry> deep = new ArrayList<>();
                List<? extends ZipEntry> all = Collections.list(z.entries());
                int skipped = 0;
                for (ZipEntry e : all) {
                    String n = e.getName();
                    boolean data = n.startsWith("assets/") || n.startsWith("res/raw") || n.startsWith("res/xml") || n.endsWith(".dex") || n.endsWith(".arsc");
                    if (!data) {
                        skipped++;
                        continue;
                    }
                    byte[] d = read(z, e);
                    b.append(n).append("  size=").append(d.length).append(" arabic8=").append(arabic8(d)).append(" arabic16=").append(arabic16(d)).append('\n');
                    if (n.startsWith("assets/") || n.startsWith("res/raw")) deep.add(e);
                }
                b.append("(other files: ").append(skipped).append(")\n");
                for (ZipEntry e : deep) if (b.length() < 260_000) look(c, e.getName(), read(z, e), b);
            }
        }
        try {
            strings(pm.getResourcesForApplication(PKG), b);
        } catch (Exception e) {
            b.append("resources: ").append(e).append('\n');
        }
        File f = new File(dir(c), "hisn-almumin-report.txt");
        try (OutputStream o = new FileOutputStream(f)) {
            o.write(b.toString().getBytes(StandardCharsets.UTF_8));
        }
        return f;
    }

    private static void look(Context c, String name, byte[] d, StringBuilder b) throws IOException {
        String head = new String(d, 0, Math.min(16, d.length), StandardCharsets.ISO_8859_1);
        if (head.startsWith("SQLite format 3")) {
            File t = new File(c.getCacheDir(), "probe.db");
            try (OutputStream o = new FileOutputStream(t)) {
                o.write(d);
            }
            b.append("\n== DATABASE ").append(name).append(" ==\n");
            try (SQLiteDatabase db = SQLiteDatabase.openDatabase(t.getPath(), null, SQLiteDatabase.OPEN_READONLY | SQLiteDatabase.NO_LOCALIZED_COLLATORS)) {
                List<String> tables = new ArrayList<>();
                try (Cursor k = db.rawQuery("select type,name,sql from sqlite_master", null)) {
                    while (k.moveToNext()) {
                        b.append(k.getString(0)).append(' ').append(k.getString(1)).append(": ").append(k.getString(2)).append('\n');
                        if ("table".equals(k.getString(0))) tables.add(k.getString(1));
                    }
                }
                for (String s : tables) {
                    String q = "\"" + s.replace("\"", "\"\"") + "\"";
                    try (Cursor k = db.rawQuery("select * from " + q + " limit 4", null); Cursor n = db.rawQuery("select count(*) from " + q, null)) {
                        n.moveToFirst();
                        b.append("\n-- ").append(s).append(" rows=").append(n.getInt(0)).append('\n');
                        while (k.moveToNext()) {
                            for (int i = 0; i < k.getColumnCount(); i++)
                                b.append("  ").append(k.getColumnName(i)).append(" = ").append(k.getType(i) == Cursor.FIELD_TYPE_BLOB ? "blob " + k.getBlob(i).length : cut(k.getString(i), 700)).append('\n');
                            b.append("  .\n");
                        }
                    } catch (RuntimeException e) {
                        b.append("  ").append(e).append('\n');
                    }
                }
            } catch (RuntimeException e) {
                b.append(e).append('\n');
            }
            t.delete();
        } else if (arabic8(d) > 40) {
            b.append("\n== TEXT ").append(name).append(" ==\n").append(cut(new String(d, 0, Math.min(d.length, 9000), StandardCharsets.UTF_8), 1800)).append('\n');
        } else if (arabic16(d) > 40) {
            b.append("\n== TEXT16 ").append(name).append(" ==\n").append(cut(new String(d, 0, Math.min(d.length, 9000), StandardCharsets.UTF_16LE), 1800)).append('\n');
        } else if (d.length > 2000 && !name.matches("(?i).*\\.(ttf|otf|png|jpg|jpeg|webp|gif|mp3|ogg|svg)")) {
            b.append("\n== OTHER ").append(name).append(" == ");
            for (int i = 0; i < Math.min(48, d.length); i++) b.append(String.format(java.util.Locale.US, "%02x", d[i]));
            b.append('\n');
        }
    }

    private static void strings(Resources r, StringBuilder b) {
        b.append("\n== RESOURCES ==\n");
        for (int type = 1; type < 40; type++) {
            int miss = 0, longOnes = 0, shown = 0;
            for (int i = 0; i < 6000 && miss < 40; i++) {
                int id = 0x7f000000 | type << 16 | i;
                String kind, name;
                try {
                    kind = r.getResourceTypeName(id);
                    name = r.getResourceEntryName(id);
                    miss = 0;
                } catch (Resources.NotFoundException e) {
                    miss++;
                    continue;
                }
                try {
                    if (kind.equals("string")) {
                        TypedValue v = new TypedValue();
                        r.getValue(id, v, true);
                        String s = v.string == null ? "" : r.getText(id).toString();
                        if (arabic8(s.getBytes(StandardCharsets.UTF_8)) < 30) continue;
                        longOnes++;
                        if (shown++ < 60) b.append("string ").append(name).append(" len=").append(s.length()).append(": ").append(cut(s, shown < 6 ? 700 : 90)).append('\n');
                    } else if (kind.equals("array")) {
                        CharSequence[] a = r.getTextArray(id);
                        b.append("array ").append(name).append(" items=").append(a.length).append('\n');
                        for (int k = 0; k < Math.min(shown++ < 8 ? 3 : 1, a.length); k++) b.append("   ").append(cut(String.valueOf(a[k]), 500)).append('\n');
                    }
                } catch (RuntimeException e) {
                    b.append(kind).append(' ').append(name).append(": ").append(e).append('\n');
                }
            }
            if (longOnes > 0) b.append("(arabic strings: ").append(longOnes).append(")\n");
        }
    }

    private static String cut(String s, int n) {
        if (s == null) return "null";
        s = s.replace("\r", "\\r").replace("\n", "\\n");
        return s.length() <= n ? s : s.substring(0, n) + " …(" + s.length() + ")";
    }

    private static int arabic8(byte[] d) {
        int n = 0;
        for (byte x : d) if ((x & 0xFF) >= 0xD8 && (x & 0xFF) <= 0xDB) n++;
        return n;
    }

    private static int arabic16(byte[] d) {
        int n = 0;
        for (int i = 1; i < d.length; i += 2) if (d[i] == 6) n++;
        return n;
    }

    private static byte[] read(ZipFile z, ZipEntry e) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        try (InputStream in = z.getInputStream(e)) {
            pipe(in, o);
        }
        return o.toByteArray();
    }

    private static void pipe(InputStream in, OutputStream o) throws IOException {
        byte[] b = new byte[65536];
        for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
    }
}
