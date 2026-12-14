package com.odzayrose.ai;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small programmatic UI toolkit: palette, shapes, text, buttons, avatars. */
public final class Ui {
    private Ui() {}

    public static final class Palette {
        public final boolean dark;
        public final int bg, surface, card, cardAlt, text, muted, accent, accentSoft,
                onAccent, danger, dangerSoft, border, chipBg, chipText, navBg;
        Palette(boolean dark) {
            this.dark = dark;
            if (dark) {
                bg = 0xFF0A0F1E; surface = 0xFF111830; card = 0xFF151D38; cardAlt = 0xFF0E2A2C;
                text = 0xFFF1F5F9; muted = 0xFF94A3B8; accent = 0xFF2DD4BF; accentSoft = 0xFF99F6E4;
                onAccent = 0xFF04211D; danger = 0xFFF87171; dangerSoft = 0xFF3B1D24;
                border = 0xFF26315C; chipBg = 0xFF123B33; chipText = 0xFF5EEAD4; navBg = 0xFF0D1428;
            } else {
                bg = 0xFFF4F7FB; surface = 0xFFFFFFFF; card = 0xFFFFFFFF; cardAlt = 0xFFE6FFFA;
                text = 0xFF0F172A; muted = 0xFF64748B; accent = 0xFF0D9488; accentSoft = 0xFFCCFBF1;
                onAccent = 0xFFFFFFFF; danger = 0xFFDC2626; dangerSoft = 0xFFFEE2E2;
                border = 0xFFE2E8F0; chipBg = 0xFFCCFBF1; chipText = 0xFF0F766E; navBg = 0xFFFFFFFF;
            }
        }
    }

    public static Palette palette(boolean dark) { return new Palette(dark); }

    public static int dp(Context ctx, float v) {
        return Math.round(v * ctx.getResources().getDisplayMetrics().density);
    }

    public static GradientDrawable rounded(int color, float radiusDp, Context ctx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(ctx, radiusDp));
        return g;
    }

    public static GradientDrawable roundedStroke(int color, float radiusDp, int strokeColor,
                                                float strokeDp, Context ctx) {
        GradientDrawable g = rounded(color, radiusDp, ctx);
        g.setStroke(dp(ctx, strokeDp), strokeColor);
        return g;
    }

    public static GradientDrawable dashed(int color, float radiusDp, int strokeColor, Context ctx) {
        GradientDrawable g = rounded(color, radiusDp, ctx);
        g.setStroke(dp(ctx, 1.5f), strokeColor, dp(ctx, 6), dp(ctx, 5));
        return g;
    }

    public static GradientDrawable gradient(int c1, int c2, float radiusDp, Context ctx) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{c1, c2});
        g.setCornerRadius(dp(ctx, radiusDp));
        return g;
    }

    public static void ripple(View v, int rippleColor) {
        try {
            v.setForeground(new RippleDrawable(
                    ColorStateList.valueOf(rippleColor), null, null));
        } catch (Throwable ignored) {}
        v.setClickable(true);
        v.setFocusable(true);
    }

    public static TextView text(Context ctx, String s, float sizeSp, int color, boolean bold) {
        TextView t = new TextView(ctx);
        t.setText(s);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        t.setTypeface(Typeface.create("sans", bold ? Typeface.BOLD : Typeface.NORMAL));
        t.setIncludeFontPadding(false);
        return t;
    }

    public static TextView button(Context ctx, String label, int bg, int fg, float radiusDp) {
        TextView b = text(ctx, label, 14, fg, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(rounded(bg, radiusDp, ctx));
        b.setPadding(dp(ctx, 14), dp(ctx, 13), dp(ctx, 14), dp(ctx, 13));
        ripple(b, 0x33000000);
        return b;
    }

    public static TextView chip(Context ctx, String label, int bg, int fg) {
        TextView c = text(ctx, label, 11, fg, true);
        c.setGravity(Gravity.CENTER);
        c.setBackground(rounded(bg, 20, ctx));
        c.setPadding(dp(ctx, 10), dp(ctx, 5), dp(ctx, 10), dp(ctx, 5));
        return c;
    }

    // avatar gradient pairs
    public static final int[][] AVATAR_COLORS = {
        {0xFF2DD4BF, 0xFF0D9488}, {0xFFA78BFA, 0xFF7C3AED}, {0xFFF472B6, 0xFFDB2777},
        {0xFFFBBF24, 0xFFD97706}, {0xFF38BDF8, 0xFF2563EB}, {0xFF34D399, 0xFF059669},
        {0xFFFB7185, 0xFFE11D48}, {0xFF818CF8, 0xFF4F46E5}, {0xFFF97316, 0xFFEA580C},
    };

    /** Circular gradient avatar with initial + optional status dot. */
    public static FrameLayout avatar(Context ctx, String name, int colorIdx, int sizeDp,
                                     Boolean online) {
        FrameLayout wrap = new FrameLayout(ctx);
        int size = dp(ctx, sizeDp);
        wrap.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        int[] pair = AVATAR_COLORS[Math.floorMod(colorIdx, AVATAR_COLORS.length)];
        TextView circle = text(ctx, initial(name), sizeDp * 0.42f, Color.WHITE, true);
        circle.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, pair);
        g.setShape(GradientDrawable.OVAL);
        circle.setBackground(g);
        wrap.addView(circle, new FrameLayout.LayoutParams(size, size));
        if (online != null) {
            View dot = new View(ctx);
            int d = dp(ctx, Math.max(10, sizeDp / 4));
            GradientDrawable dg = new GradientDrawable();
            dg.setShape(GradientDrawable.OVAL);
            dg.setColor(online ? 0xFF22C55E : 0xFF64748B);
            dg.setStroke(dp(ctx, 2), 0xFF0A0F1E);
            dot.setBackground(dg);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(d, d);
            lp.gravity = Gravity.BOTTOM | Gravity.END;
            wrap.addView(dot, lp);
        }
        return wrap;
    }

    public static String initial(String name) {
        if (name == null) return "?";
        String t = name.trim();
        if (t.isEmpty()) return "?";
        // Prefer the first letter; for "Akun 1" style names show the letter too.
        return t.substring(0, 1).toUpperCase();
    }

    public static LinearLayout column(Context ctx) {
        LinearLayout l = new LinearLayout(ctx);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context ctx) {
        LinearLayout l = new LinearLayout(ctx);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static View spacer(Context ctx, int heightDp) {
        View v = new View(ctx);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, heightDp)));
        return v;
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static LinearLayout.LayoutParams weightLp(float weight) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight);
    }

    public static String humanBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        String[] units = {"KB", "MB", "GB"};
        double v = bytes;
        int i = -1;
        while (v >= 1024 && i < units.length - 1) { v /= 1024; i++; }
        return String.format(java.util.Locale.US, "%.1f %s", v, units[i]);
    }
}
