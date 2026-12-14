package com.odzayrose.ai;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Account slots + app settings. Only the main process touches this. */
public final class Store {
    public static final int MAX_ACCOUNTS = 9;
    public static final String DEFAULT_URL = "https://muse.ai";

    public static final class Account {
        public int slot;          // 1..9, stable; decides process + data dir
        public String name;
        public String url;
        public int color;         // avatar palette index
        public boolean markedLogin;
        public long createdAt;
        public long lastOpenedAt; // 0 = never
    }

    private Store() {}

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences("nazamulti", Context.MODE_PRIVATE);
    }

    public static List<Account> loadAccounts(Context ctx) {
        List<Account> out = new ArrayList<>();
        try {
            String raw = prefs(ctx).getString("accounts", null);
            if (raw != null) {
                JSONArray arr = new JSONArray(raw);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    Account a = new Account();
                    a.slot = o.getInt("slot");
                    a.name = o.optString("name", "Akun " + a.slot);
                    a.url = o.optString("url", DEFAULT_URL);
                    a.color = o.optInt("color", a.slot - 1);
                    a.markedLogin = o.optBoolean("markedLogin", false);
                    a.createdAt = o.optLong("createdAt", System.currentTimeMillis());
                    a.lastOpenedAt = o.optLong("lastOpenedAt", 0);
                    out.add(a);
                }
            }
        } catch (Exception ignored) {}
        if (out.isEmpty()) {
            Account a = new Account();
            a.slot = 1;
            a.name = "Akun 1";
            a.url = DEFAULT_URL;
            a.color = 0;
            a.createdAt = System.currentTimeMillis();
            out.add(a);
            saveAccounts(ctx, out);
        }
        return out;
    }

    public static void saveAccounts(Context ctx, List<Account> accounts) {
        try {
            JSONArray arr = new JSONArray();
            for (Account a : accounts) {
                JSONObject o = new JSONObject();
                o.put("slot", a.slot);
                o.put("name", a.name);
                o.put("url", a.url);
                o.put("color", a.color);
                o.put("markedLogin", a.markedLogin);
                o.put("createdAt", a.createdAt);
                o.put("lastOpenedAt", a.lastOpenedAt);
                arr.put(o);
            }
            prefs(ctx).edit().putString("accounts", arr.toString()).apply();
        } catch (Exception ignored) {}
    }

    public static int nextFreeSlot(List<Account> accounts) {
        boolean[] used = new boolean[MAX_ACCOUNTS + 1];
        for (Account a : accounts) if (a.slot >= 1 && a.slot <= MAX_ACCOUNTS) used[a.slot] = true;
        for (int i = 1; i <= MAX_ACCOUNTS; i++) if (!used[i]) return i;
        return -1;
    }

    /** WebView data dir for a slot (suffix set in the account process). */
    public static File webViewDir(Context ctx, int slot) {
        File base = new File(ctx.getApplicationInfo().dataDir);
        return new File(base, "app_webview_acc" + slot);
    }

    public static long dirSize(File f) {
        if (f == null || !f.exists()) return 0;
        if (f.isFile()) return f.length();
        long total = 0;
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) total += dirSize(k);
        return total;
    }

    public static boolean deleteRecursive(File f) {
        if (f == null || !f.exists()) return true;
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) for (File k : kids) deleteRecursive(k);
        }
        return f.delete();
    }

    // ---- settings ----
    public static boolean darkTheme(Context ctx) { return prefs(ctx).getBoolean("dark", true); }
    public static void setDarkTheme(Context ctx, boolean v) { prefs(ctx).edit().putBoolean("dark", v).apply(); }
    public static boolean desktopMode(Context ctx) { return prefs(ctx).getBoolean("desktop", false); }
    public static void setDesktopMode(Context ctx, boolean v) { prefs(ctx).edit().putBoolean("desktop", v).apply(); }
    public static String defaultUrl(Context ctx) { return prefs(ctx).getString("defaultUrl", DEFAULT_URL); }
    public static void setDefaultUrl(Context ctx, String v) { prefs(ctx).edit().putString("defaultUrl", v).apply(); }
}
