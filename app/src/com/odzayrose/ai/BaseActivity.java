package com.odzayrose.ai;

import android.app.Activity;
import android.content.Context;
import android.os.Build;
import android.view.View;
import android.view.Window;
import android.view.WindowInsetsController;

public abstract class BaseActivity extends Activity {
    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(Lang.wrap(newBase));
    }

    protected void applySystemBars(boolean dark) {
        // Never let status-bar styling crash the app. On some OEM builds
        // (HyperOS) Window.getInsetsController() throws NPE when called
        // before the decor view exists, so force the decor view first and
        // guard the whole thing.
        try {
            Window w = getWindow();
            Ui.Palette p = Ui.palette(dark);
            w.setStatusBarColor(p.bg);
            w.setNavigationBarColor(p.bg);
            View decor = w.getDecorView();
            if (Build.VERSION.SDK_INT >= 30) {
                WindowInsetsController c = w.getInsetsController();
                if (c != null) {
                    int flags = dark ? 0
                            : (WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                               | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
                    c.setSystemBarsAppearance(flags,
                            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
                }
            } else if (decor != null) {
                int vis = decor.getSystemUiVisibility();
                if (!dark) vis |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                else vis &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                decor.setSystemUiVisibility(vis);
            }
        } catch (Throwable ignored) {}
    }
}
