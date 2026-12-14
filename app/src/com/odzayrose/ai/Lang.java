package com.odzayrose.ai;

import android.content.Context;
import android.content.res.Configuration;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** In-app language selection, persisted in a plain file so the per-account
 *  processes can read the current choice fresh on every launch. */
public final class Lang {
    // tag, native name
    public static final String[][] LANGUAGES = {
        {"id", "Bahasa Indonesia"},
        {"en", "English"},
        {"ms", "Bahasa Melayu"},
        {"es", "Español"},
        {"pt", "Português"},
        {"fr", "Français"},
        {"de", "Deutsch"},
        {"it", "Italiano"},
        {"ar", "العربية"},
        {"hi", "हिन्दी"},
        {"ja", "日本語"},
        {"ko", "한국어"},
        {"zh-CN", "简体中文"},
        {"ru", "Русский"},
        {"tr", "Türkçe"},
        {"vi", "Tiếng Việt"},
        {"th", "ไทย"},
    };

    private Lang() {}

    public static String readTag(Context ctx) {
        try {
            File f = new File(ctx.getFilesDir(), "lang.txt");
            if (f.exists()) {
                try (FileInputStream in = new FileInputStream(f)) {
                    byte[] buf = new byte[(int) Math.min(f.length(), 32)];
                    int n = in.read(buf);
                    if (n > 0) {
                        String tag = new String(buf, 0, n, StandardCharsets.UTF_8).trim();
                        for (String[] l : LANGUAGES) if (l[0].equals(tag)) return tag;
                    }
                }
            }
        } catch (Exception ignored) {}
        return "id";
    }

    public static void writeTag(Context ctx, String tag) {
        try (FileOutputStream out = new FileOutputStream(new File(ctx.getFilesDir(), "lang.txt"))) {
            out.write(tag.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {}
    }

    public static String nativeName(String tag) {
        for (String[] l : LANGUAGES) if (l[0].equals(tag)) return l[1];
        return tag;
    }

    public static Context wrap(Context base) {
        try {
            return wrapInner(base);
        } catch (Throwable t) {
            return base;
        }
    }

    private static Context wrapInner(Context base) {
        Locale locale = Locale.forLanguageTag(readTag(base));
        Locale.setDefault(locale);
        Configuration cfg = new Configuration(base.getResources().getConfiguration());
        cfg.setLocale(locale);
        cfg.setLayoutDirection(locale);
        return base.createConfigurationContext(cfg);
    }
}
