package com.odzayrose.ai;

import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.net.VpnService;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.wireguard.android.backend.Tunnel;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends BaseActivity {
    private Ui.Palette p;
    private List<Store.Account> accounts = new ArrayList<>();
    private int tab = 0;
    private FrameLayout content;
    private TextView vpnPill;
    private final List<LinearLayout> navItems = new ArrayList<>();
    private String searchQuery = "";
    private LinearLayout gridBox;
    private String publicIp = null;
    private String latency = null;
    private boolean netChecking = false;
    private TextView rxView, txView;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private static final int REQ_VPN = 51;
    private static final int REQ_CONF_FILE = 52;

    private static final Class<?>[] ACCOUNT_CLASSES = {
        AccountActivity.Acc1.class, AccountActivity.Acc2.class, AccountActivity.Acc3.class,
        AccountActivity.Acc4.class, AccountActivity.Acc5.class, AccountActivity.Acc6.class,
        AccountActivity.Acc7.class, AccountActivity.Acc8.class, AccountActivity.Acc9.class,
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        p = Ui.palette(Store.darkTheme(this));
        applySystemBars(p.dark);
        if (showCrashReportIfAny()) return;
        accounts = Store.loadAccounts(this);

        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(p.bg);
        root.addView(buildHeader());
        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(buildBottomNav());
        setContentView(root);

        VpnManager.get(this).setListener((state, error) -> runOnUiThread(() -> {
            updateVpnPill();
            if (error != null) {
                toast(getString(R.string.vpn_failed, error));
            } else if (state == Tunnel.State.UP) {
                toast(getString(R.string.vpn_connected_msg));
                fetchNetworkInfo(true);
            } else if (state == Tunnel.State.DOWN) {
                fetchNetworkInfo(true);
            }
            if (tab == 2 || tab == 1) showTab(tab);
        }));

        showTab(savedInstanceState != null ? savedInstanceState.getInt("tab", 0) : 0);
        fetchNetworkInfo(false);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("tab", tab);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateVpnPill();
        handler.postDelayed(statsTick, 1200);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(statsTick);
    }

    private final Runnable statsTick = new Runnable() {
        @Override public void run() {
            if (tab == 2 && rxView != null && txView != null) {
                long[] s = VpnManager.get(MainActivity.this).stats();
                rxView.setText(s != null ? Ui.humanBytes(s[0]) : "—");
                txView.setText(s != null ? Ui.humanBytes(s[1]) : "—");
            }
            handler.postDelayed(this, 1500);
        }
    };

    // ================= header & navigation =================

    private View buildHeader() {
        LinearLayout header = Ui.row(this);
        header.setPadding(Ui.dp(this, 20), Ui.dp(this, 18), Ui.dp(this, 20), Ui.dp(this, 8));
        LinearLayout titles = Ui.column(this);
        titles.addView(Ui.text(this, getString(R.string.app_name), 30, p.text, true));
        TextView tag = Ui.text(this, getString(R.string.tagline), 13, p.muted, false);
        LinearLayout.LayoutParams tagLp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        tagLp.topMargin = Ui.dp(this, 3);
        titles.addView(tag, tagLp);
        header.addView(titles, Ui.weightLp(1));

        vpnPill = Ui.chip(this, "", p.chipBg, p.chipText);
        vpnPill.setTextSize(13);
        vpnPill.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 10));
        Ui.ripple(vpnPill, 0x22000000);
        vpnPill.setOnClickListener(v -> showTab(2));
        header.addView(vpnPill);
        updateVpnPill();
        return header;
    }

    private void updateVpnPill() {
        if (vpnPill == null) return;
        try { updateVpnPillInner(); } catch (Throwable ignored) {}
    }

    private void updateVpnPillInner() {
        boolean active = VpnManager.get(this).isUp() || VpnManager.systemVpnActive(this);
        vpnPill.setText(active ? getString(R.string.vpn_active) : getString(R.string.vpn_inactive));
        vpnPill.setBackground(Ui.rounded(active ? p.chipBg : p.card, 24, this));
        vpnPill.setTextColor(active ? p.chipText : p.muted);
    }

    private View buildBottomNav() {
        LinearLayout nav = Ui.row(this);
        nav.setBackgroundColor(p.navBg);
        nav.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 12));
        int[] icons = {R.drawable.ic_tab_accounts, R.drawable.ic_tab_monitor,
                R.drawable.ic_tab_vpn, R.drawable.ic_tab_settings};
        int[] labels = {R.string.tab_accounts, R.string.tab_monitor,
                R.string.tab_vpn, R.string.tab_settings};
        navItems.clear();
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            LinearLayout item = Ui.column(this);
            item.setGravity(Gravity.CENTER);
            item.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 7));
            ImageView icon = new ImageView(this);
            try { icon.setImageResource(icons[i]); } catch (Throwable ignored) {}
            item.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 24), Ui.dp(this, 24)));
            TextView label = Ui.text(this, getString(labels[i]), 12, p.muted, true);
            label.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams llp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            llp.topMargin = Ui.dp(this, 3);
            item.addView(label, llp);
            Ui.ripple(item, 0x22000000);
            item.setOnClickListener(v -> showTab(idx));
            navItems.add(item);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lp.leftMargin = Ui.dp(this, 4);
            lp.rightMargin = Ui.dp(this, 4);
            nav.addView(item, lp);
        }
        return nav;
    }

    private void paintNav() {
        for (int i = 0; i < navItems.size(); i++) {
            LinearLayout item = navItems.get(i);
            boolean sel = i == tab;
            item.setBackground(sel ? Ui.rounded(p.dark ? 0xFF123B33 : p.accentSoft, 18, this) : null);
            ImageView icon = (ImageView) item.getChildAt(0);
            icon.setColorFilter(sel ? p.accent : p.muted);
            TextView label = (TextView) item.getChildAt(1);
            label.setTextColor(sel ? p.accent : p.muted);
        }
    }

    private void showTab(int idx) {
        tab = idx;
        paintNav();
        content.removeAllViews();
        View v;
        switch (idx) {
            case 1: v = buildMonitorTab(); break;
            case 2: v = buildVpnTab(); break;
            case 3: v = buildSettingsTab(); break;
            default: v = buildAccountsTab(); break;
        }
        content.addView(v, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private ScrollView scrollColumn(LinearLayout col) {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        col.setPadding(Ui.dp(this, 20), Ui.dp(this, 10), Ui.dp(this, 20), Ui.dp(this, 24));
        sv.addView(col, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return sv;
    }

    // ================= accounts tab =================

    private View buildAccountsTab() {
        LinearLayout col = Ui.column(this);
        LinearLayout head = Ui.row(this);
        head.addView(Ui.text(this, getString(R.string.accounts_title), 19, p.text, true),
                Ui.weightLp(1));
        int logged = 0;
        for (Store.Account a : accounts) if (a.markedLogin) logged++;
        head.addView(Ui.text(this, getString(R.string.accounts_count, logged, Store.MAX_ACCOUNTS),
                13, p.muted, false));
        col.addView(head);
        col.addView(Ui.spacer(this, 14));

        EditText search = styledInput(getString(R.string.search_hint), searchQuery);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                searchQuery = s.toString();
                rebuildGrid();
            }
        });
        col.addView(search);
        col.addView(Ui.spacer(this, 16));

        gridBox = Ui.column(this);
        col.addView(gridBox);
        rebuildGrid();
        return scrollColumn(col);
    }

    private void rebuildGrid() {
        if (gridBox == null) return;
        gridBox.removeAllViews();
        List<Store.Account> visible = new ArrayList<>();
        String q = searchQuery.trim().toLowerCase(Locale.ROOT);
        for (Store.Account a : accounts) {
            if (q.isEmpty() || a.name.toLowerCase(Locale.ROOT).contains(q)) visible.add(a);
        }
        if (visible.isEmpty()) {
            TextView empty = Ui.text(this, getString(R.string.search_no_result), 14, p.muted, false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, Ui.dp(this, 32), 0, Ui.dp(this, 32));
            gridBox.addView(empty);
            return;
        }
        long latest = 0;
        for (Store.Account a : accounts) latest = Math.max(latest, a.lastOpenedAt);

        List<View> cells = new ArrayList<>();
        for (Store.Account a : visible) cells.add(accountCard(a, a.lastOpenedAt > 0 && a.lastOpenedAt == latest));
        if (q.isEmpty() && accounts.size() < Store.MAX_ACCOUNTS) cells.add(addCard());

        for (int i = 0; i < cells.size(); i += 3) {
            LinearLayout rowLayout = Ui.row(this);
            rowLayout.setGravity(Gravity.TOP);
            for (int j = 0; j < 3; j++) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1);
                if (j > 0) lp.leftMargin = Ui.dp(this, 12);
                if (i + j < cells.size()) {
                    rowLayout.addView(cells.get(i + j), lp);
                } else {
                    rowLayout.addView(new View(this), lp);
                }
            }
            LinearLayout.LayoutParams rowLp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) rowLp.topMargin = Ui.dp(this, 12);
            gridBox.addView(rowLayout, rowLp);
        }
    }

    private View accountCard(Store.Account a, boolean isLatest) {
        FrameLayout wrap = new FrameLayout(this);
        LinearLayout card = Ui.column(this);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 16));
        card.setBackground(isLatest
                ? Ui.roundedStroke(p.cardAlt, 22, p.accent, 1.5f, this)
                : Ui.roundedStroke(p.card, 22, p.border, 1, this));
        Ui.ripple(card, 0x22000000);
        card.addView(Ui.avatar(this, a.name, a.color, 62, a.markedLogin));
        TextView name = Ui.text(this, a.name, 15, p.text, true);
        name.setGravity(Gravity.CENTER);
        name.setSingleLine(true);
        LinearLayout.LayoutParams nameLp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        nameLp.topMargin = Ui.dp(this, 10);
        card.addView(name, nameLp);
        String status = isLatest ? getString(R.string.active_now)
                : (a.markedLogin ? getString(R.string.login_chip)
                                  : getString(R.string.not_login_chip));
        TextView st = Ui.text(this, status, 12, isLatest ? p.accent : p.muted, false);
        st.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams stLp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        stLp.topMargin = Ui.dp(this, 3);
        card.addView(st, stLp);

        card.setOnClickListener(v -> showAccountSheet(a));
        card.setOnLongClickListener(v -> { openAccount(a); return true; });

        wrap.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (isLatest) {
            TextView badge = Ui.chip(this, getString(R.string.monitored), p.accent, p.onAccent);
            badge.setTextSize(9);
            badge.setPadding(Ui.dp(this, 8), Ui.dp(this, 3), Ui.dp(this, 8), Ui.dp(this, 3));
            FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.gravity = Gravity.TOP | Gravity.END;
            blp.topMargin = Ui.dp(this, 8);
            blp.rightMargin = Ui.dp(this, 8);
            wrap.addView(badge, blp);
        }
        return wrap;
    }

    private View addCard() {
        LinearLayout card = Ui.column(this);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 16));
        card.setBackground(Ui.dashed(Color.TRANSPARENT, 22, p.muted, this));
        Ui.ripple(card, 0x22000000);
        TextView plus = Ui.text(this, "+", 40, p.accent, false);
        plus.setGravity(Gravity.CENTER);
        // match avatar height roughly
        plus.setHeight(Ui.dp(this, 62));
        card.addView(plus);
        TextView label = Ui.text(this, getString(R.string.add_account), 15, p.accent, true);
        label.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams llp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.topMargin = Ui.dp(this, 10);
        card.addView(label, llp);
        TextView sub = Ui.text(this, getString(R.string.tap_to_add), 12, p.muted, false);
        sub.setGravity(Gravity.CENTER);
        card.addView(sub);
        card.setOnClickListener(v -> showEditAccountDialog(null));
        return card;
    }

    private void openAccount(Store.Account a) {
        a.lastOpenedAt = System.currentTimeMillis();
        Store.saveAccounts(this, accounts);
        Intent intent = new Intent(this, ACCOUNT_CLASSES[a.slot - 1]);
        intent.putExtra("name", a.name);
        intent.putExtra("url", a.url);
        intent.putExtra("dark", p.dark);
        intent.putExtra("desktop", Store.desktopMode(this));
        startActivity(intent);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    private String relativeTime(long when) {
        if (when <= 0) return getString(R.string.never);
        long diffMin = (System.currentTimeMillis() - when) / 60000;
        if (diffMin < 1) return getString(R.string.just_now);
        if (diffMin < 60) return getString(R.string.minutes_ago, (int) diffMin);
        long diffH = diffMin / 60;
        if (diffH < 24) return getString(R.string.hours_ago, (int) diffH);
        return getString(R.string.days_ago, (int) (diffH / 24));
    }

    // ================= account sheet & dialogs =================

    private Dialog makeDialog(View view, boolean bottomSheet) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setContentView(view);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            if (bottomSheet) {
                w.setGravity(Gravity.BOTTOM);
                w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
            } else {
                w.setGravity(Gravity.CENTER);
                w.setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.92),
                        ViewGroup.LayoutParams.WRAP_CONTENT);
            }
        }
        return d;
    }

    private LinearLayout sheetContainer() {
        LinearLayout col = Ui.column(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(p.surface);
        float r = Ui.dp(this, 28);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        col.setBackground(bg);
        col.setPadding(Ui.dp(this, 22), Ui.dp(this, 12), Ui.dp(this, 22), Ui.dp(this, 26));
        View handle = new View(this);
        handle.setBackground(Ui.rounded(p.border, 3, this));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 5));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        hlp.bottomMargin = Ui.dp(this, 18);
        col.addView(handle, hlp);
        return col;
    }

    private LinearLayout dialogContainer() {
        LinearLayout col = Ui.column(this);
        col.setBackground(Ui.rounded(p.surface, 24, this));
        col.setPadding(Ui.dp(this, 22), Ui.dp(this, 22), Ui.dp(this, 22), Ui.dp(this, 22));
        return col;
    }

    private void showAccountSheet(Store.Account a) {
        LinearLayout col = sheetContainer();

        LinearLayout head = Ui.row(this);
        head.addView(Ui.avatar(this, a.name, a.color, 56, a.markedLogin));
        LinearLayout titles = Ui.column(this);
        titles.addView(Ui.text(this, a.name, 20, p.text, true));
        TextView sub = Ui.text(this, a.url.replace("https://", "").replace("http://", ""),
                13, p.muted, false);
        titles.addView(sub);
        LinearLayout.LayoutParams tlp = Ui.weightLp(1);
        tlp.leftMargin = Ui.dp(this, 14);
        head.addView(titles, tlp);
        head.addView(Ui.chip(this,
                a.markedLogin ? "● " + getString(R.string.login_chip)
                              : getString(R.string.not_login_chip),
                a.markedLogin ? p.chipBg : p.card,
                a.markedLogin ? p.chipText : p.muted));
        col.addView(head);
        col.addView(Ui.spacer(this, 18));

        col.addView(infoRow(getString(R.string.status_session),
                a.markedLogin ? getString(R.string.session_login_detected)
                              : getString(R.string.session_not_login)));
        col.addView(infoRow(getString(R.string.last_opened), relativeTime(a.lastOpenedAt)));
        boolean vpnActive = VpnManager.get(this).isUp() || VpnManager.systemVpnActive(this);
        String vpnLine = vpnActive
                ? getString(R.string.vpn_connected_msg) + (publicIp != null ? " · " + publicIp : "")
                : getString(R.string.vpn_inactive);
        col.addView(infoRow(getString(R.string.tab_vpn), vpnLine));
        col.addView(Ui.spacer(this, 18));

        Dialog dialog = makeDialog(col, true);

        TextView open = Ui.button(this, getString(R.string.open_account), p.accent, p.onAccent, 16);
        open.setOnClickListener(v -> { dialog.dismiss(); openAccount(a); });
        col.addView(open);
        col.addView(Ui.spacer(this, 10));

        LinearLayout row1 = Ui.row(this);
        TextView rename = Ui.button(this, getString(R.string.rename_edit),
                p.dark ? 0xFF1E293B : 0xFFE2E8F0, p.text, 16);
        rename.setOnClickListener(v -> { dialog.dismiss(); showEditAccountDialog(a); });
        row1.addView(rename, Ui.weightLp(1));
        TextView del = Ui.button(this, getString(R.string.delete), p.dangerSoft, p.danger, 16);
        LinearLayout.LayoutParams delLp = Ui.weightLp(1);
        delLp.leftMargin = Ui.dp(this, 10);
        del.setOnClickListener(v -> {
            dialog.dismiss();
            confirm(getString(R.string.delete_confirm_title),
                    getString(R.string.delete_confirm_msg, a.name), () -> {
                        accounts.remove(a);
                        Store.saveAccounts(this, accounts);
                        new Thread(() -> Store.deleteRecursive(Store.webViewDir(this, a.slot))).start();
                        showTab(tab);
                    });
        });
        row1.addView(del, delLp);
        col.addView(row1);
        col.addView(Ui.spacer(this, 10));

        LinearLayout row2 = Ui.row(this);
        TextView avatarBtn = Ui.button(this, getString(R.string.set_avatar), p.accentSoft,
                p.dark ? 0xFF04211D : 0xFF0F766E, 16);
        avatarBtn.setOnClickListener(v -> { dialog.dismiss(); showColorPicker(a); });
        row2.addView(avatarBtn, Ui.weightLp(1));
        TextView mark = Ui.button(this,
                a.markedLogin ? getString(R.string.unmark_login) : getString(R.string.mark_login),
                p.accentSoft, p.dark ? 0xFF04211D : 0xFF0F766E, 16);
        LinearLayout.LayoutParams markLp = Ui.weightLp(1);
        markLp.leftMargin = Ui.dp(this, 10);
        mark.setOnClickListener(v -> {
            a.markedLogin = !a.markedLogin;
            Store.saveAccounts(this, accounts);
            dialog.dismiss();
            showTab(tab);
        });
        row2.addView(mark, markLp);
        col.addView(row2);
        col.addView(Ui.spacer(this, 14));

        TextView clear = Ui.text(this, getString(R.string.clear_session_data), 14, p.danger, true);
        clear.setGravity(Gravity.CENTER);
        clear.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        Ui.ripple(clear, 0x22000000);
        clear.setOnClickListener(v -> {
            dialog.dismiss();
            confirm(getString(R.string.clear_data_title), getString(R.string.clear_data_msg), () -> {
                a.markedLogin = false;
                Store.saveAccounts(this, accounts);
                new Thread(() -> {
                    Store.deleteRecursive(Store.webViewDir(this, a.slot));
                    runOnUiThread(() -> { toast(getString(R.string.cleared)); showTab(tab); });
                }).start();
            });
        });
        col.addView(clear);

        dialog.show();
    }

    private View infoRow(String label, String value) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        row.addView(Ui.text(this, label, 14, p.muted, false), Ui.weightLp(1));
        TextView v = Ui.text(this, value, 14, p.text, true);
        v.setGravity(Gravity.END);
        row.addView(v);
        return row;
    }

    private EditText styledInput(String hint, String value) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(value);
        e.setTextColor(p.text);
        e.setHintTextColor(p.muted);
        e.setTextSize(15);
        e.setSingleLine(true);
        e.setBackground(Ui.roundedStroke(p.card, 16, p.border, 1, this));
        e.setPadding(Ui.dp(this, 16), Ui.dp(this, 13), Ui.dp(this, 16), Ui.dp(this, 13));
        return e;
    }

    private void showEditAccountDialog(Store.Account existing) {
        boolean isNew = existing == null;
        if (isNew && accounts.size() >= Store.MAX_ACCOUNTS) {
            toast(getString(R.string.max_accounts_reached));
            return;
        }
        LinearLayout col = dialogContainer();
        col.addView(Ui.text(this,
                getString(isNew ? R.string.new_account : R.string.edit_account), 19, p.text, true));
        col.addView(Ui.spacer(this, 16));
        col.addView(Ui.text(this, getString(R.string.account_name), 13, p.muted, true));
        col.addView(Ui.spacer(this, 6));
        int slot = isNew ? Store.nextFreeSlot(accounts) : existing.slot;
        EditText nameInput = styledInput(getString(R.string.account_name),
                isNew ? ("Akun " + slot) : existing.name);
        col.addView(nameInput);
        col.addView(Ui.spacer(this, 14));
        col.addView(Ui.text(this, getString(R.string.start_url), 13, p.muted, true));
        col.addView(Ui.spacer(this, 6));
        EditText urlInput = styledInput(Store.DEFAULT_URL,
                isNew ? Store.defaultUrl(this) : existing.url);
        urlInput.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        col.addView(urlInput);
        col.addView(Ui.spacer(this, 20));

        Dialog dialog = makeDialog(col, false);
        LinearLayout buttons = Ui.row(this);
        TextView cancel = Ui.button(this, getString(R.string.cancel),
                p.dark ? 0xFF1E293B : 0xFFE2E8F0, p.text, 14);
        cancel.setOnClickListener(v -> dialog.dismiss());
        buttons.addView(cancel, Ui.weightLp(1));
        TextView save = Ui.button(this, getString(R.string.save), p.accent, p.onAccent, 14);
        LinearLayout.LayoutParams saveLp = Ui.weightLp(1);
        saveLp.leftMargin = Ui.dp(this, 10);
        save.setOnClickListener(v -> {
            String name = nameInput.getText().toString().trim();
            if (name.isEmpty()) { toast(getString(R.string.name_empty)); return; }
            String url = normalizeUrl(urlInput.getText().toString().trim());
            if (isNew) {
                Store.Account a = new Store.Account();
                a.slot = slot;
                a.name = name;
                a.url = url;
                a.color = slot - 1;
                a.createdAt = System.currentTimeMillis();
                accounts.add(a);
            } else {
                existing.name = name;
                existing.url = url;
            }
            Store.saveAccounts(this, accounts);
            dialog.dismiss();
            toast(getString(R.string.saved));
            showTab(tab);
        });
        buttons.addView(save, saveLp);
        col.addView(buttons);
        dialog.show();
    }

    private String normalizeUrl(String url) {
        if (url.isEmpty()) return Store.defaultUrl(this);
        if (!url.startsWith("http://") && !url.startsWith("https://")) return "https://" + url;
        return url;
    }

    private void showColorPicker(Store.Account a) {
        LinearLayout col = dialogContainer();
        col.addView(Ui.text(this, getString(R.string.choose_color), 18, p.text, true));
        col.addView(Ui.spacer(this, 18));
        Dialog dialog = makeDialog(col, false);
        for (int r = 0; r < 3; r++) {
            LinearLayout row = Ui.row(this);
            row.setGravity(Gravity.CENTER);
            for (int c = 0; c < 3; c++) {
                int idx = r * 3 + c;
                // Padding must go on a wrapper, not on the avatar itself:
                // the avatar circle has a fixed size, so padding it clips
                // the circle on the right and bottom edges.
                FrameLayout cell = new FrameLayout(this);
                int cellSize = Ui.dp(this, 68);
                cell.setLayoutParams(new LinearLayout.LayoutParams(cellSize, cellSize));
                FrameLayout av = Ui.avatar(this, a.name, idx, 56, null);
                FrameLayout.LayoutParams avLp = new FrameLayout.LayoutParams(
                        Ui.dp(this, 56), Ui.dp(this, 56));
                avLp.gravity = Gravity.CENTER;
                cell.addView(av, avLp);
                Ui.ripple(cell, 0x22000000);
                cell.setOnClickListener(v -> {
                    a.color = idx;
                    Store.saveAccounts(this, accounts);
                    dialog.dismiss();
                    showTab(tab);
                });
                row.addView(cell);
            }
            col.addView(row);
        }
        dialog.show();
    }

    private void confirm(String title, String message, Runnable action) {
        LinearLayout col = dialogContainer();
        col.addView(Ui.text(this, title, 18, p.text, true));
        col.addView(Ui.spacer(this, 10));
        TextView msg = Ui.text(this, message, 14, p.muted, false);
        msg.setLineSpacing(0, 1.25f);
        col.addView(msg);
        col.addView(Ui.spacer(this, 20));
        Dialog dialog = makeDialog(col, false);
        LinearLayout buttons = Ui.row(this);
        TextView cancel = Ui.button(this, getString(R.string.cancel),
                p.dark ? 0xFF1E293B : 0xFFE2E8F0, p.text, 14);
        cancel.setOnClickListener(v -> dialog.dismiss());
        buttons.addView(cancel, Ui.weightLp(1));
        TextView ok = Ui.button(this, getString(R.string.delete), p.danger, Color.WHITE, 14);
        LinearLayout.LayoutParams okLp = Ui.weightLp(1);
        okLp.leftMargin = Ui.dp(this, 10);
        ok.setOnClickListener(v -> { dialog.dismiss(); action.run(); });
        buttons.addView(ok, okLp);
        col.addView(buttons);
        dialog.show();
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    /** If the previous launch crashed, show the captured stack trace instead
     *  of the normal UI so it can be copied and sent for fixing. */
    private boolean showCrashReportIfAny() {
        try {
            java.io.File f = new java.io.File(getFilesDir(), "crash.txt");
            if (!f.exists() || f.length() == 0) return false;
            byte[] raw = new byte[(int) Math.min(f.length(), 60000)];
            try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
                int off = 0, n;
                while ((n = in.read(raw, off, raw.length - off)) > 0) off += n;
            }
            String report = new String(raw, StandardCharsets.UTF_8);

            LinearLayout col = Ui.column(this);
            col.setBackgroundColor(p.bg);
            col.setPadding(Ui.dp(this, 20), Ui.dp(this, 24), Ui.dp(this, 20), Ui.dp(this, 24));
            col.addView(Ui.text(this, "Aplikasi berhenti", 22, p.text, true));
            col.addView(Ui.spacer(this, 8));
            TextView explain = Ui.text(this,
                    "Maaf, aplikasi crash pada pembukaan sebelumnya. Ketuk "
                            + "\"Salin laporan\" lalu kirim isinya ke pembuat aplikasi "
                            + "agar bisa diperbaiki, atau ketuk \"Coba lagi\".",
                    14, p.muted, false);
            explain.setLineSpacing(0, 1.3f);
            col.addView(explain);
            col.addView(Ui.spacer(this, 16));

            TextView trace = Ui.text(this, report, 11, p.text, false);
            trace.setTypeface(Typeface.MONOSPACE);
            trace.setTextIsSelectable(true);
            trace.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
            ScrollView sv = new ScrollView(this);
            sv.setBackground(Ui.roundedStroke(p.card, 16, p.border, 1, this));
            sv.addView(trace);
            col.addView(sv, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
            col.addView(Ui.spacer(this, 16));

            LinearLayout buttons = Ui.row(this);
            TextView copy = Ui.button(this, "Salin laporan", p.accent, p.onAccent, 14);
            copy.setOnClickListener(v -> {
                android.content.ClipboardManager cm = (android.content.ClipboardManager)
                        getSystemService(CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("crash", report));
                    toast("Laporan tersalin");
                }
            });
            buttons.addView(copy, Ui.weightLp(1));
            TextView retry = Ui.button(this, "Coba lagi",
                    p.dark ? 0xFF1E293B : 0xFFE2E8F0, p.text, 14);
            LinearLayout.LayoutParams retryLp = Ui.weightLp(1);
            retryLp.leftMargin = Ui.dp(this, 10);
            retry.setOnClickListener(v -> {
                //noinspection ResultOfMethodCallIgnored
                f.delete();
                recreate();
            });
            buttons.addView(retry, retryLp);
            col.addView(buttons);
            setContentView(col);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    // ================= monitor tab =================

    private View statCard(String label, String value, int valueColor) {
        LinearLayout card = Ui.column(this);
        card.setBackground(Ui.roundedStroke(p.card, 20, p.border, 1, this));
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        card.addView(Ui.text(this, label, 12, p.muted, true));
        TextView v = Ui.text(this, value, 22, valueColor, true);
        LinearLayout.LayoutParams vlp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.topMargin = Ui.dp(this, 6);
        card.addView(v, vlp);
        return card;
    }

    private View buildMonitorTab() {
        LinearLayout col = Ui.column(this);
        col.addView(Ui.text(this, getString(R.string.monitor_title), 19, p.text, true));
        col.addView(Ui.spacer(this, 16));

        int logged = 0;
        long storage = 0;
        for (Store.Account a : accounts) {
            if (a.markedLogin) logged++;
            storage += Store.dirSize(Store.webViewDir(this, a.slot));
        }
        boolean vpnActive = VpnManager.get(this).isUp() || VpnManager.systemVpnActive(this);

        LinearLayout row1 = Ui.row(this);
        row1.addView(statCard(getString(R.string.total_accounts),
                accounts.size() + " / " + Store.MAX_ACCOUNTS, p.text), Ui.weightLp(1));
        View c2 = statCard(getString(R.string.marked_login), String.valueOf(logged), p.accent);
        LinearLayout.LayoutParams c2lp = Ui.weightLp(1);
        c2lp.leftMargin = Ui.dp(this, 12);
        row1.addView(c2, c2lp);
        col.addView(row1);
        col.addView(Ui.spacer(this, 12));

        LinearLayout row2 = Ui.row(this);
        row2.addView(statCard(getString(R.string.vpn_status),
                vpnActive ? getString(R.string.vpn_active) : getString(R.string.vpn_inactive),
                vpnActive ? p.accent : p.muted), Ui.weightLp(1));
        View c4 = statCard(getString(R.string.storage_used), Ui.humanBytes(storage), p.text);
        LinearLayout.LayoutParams c4lp = Ui.weightLp(1);
        c4lp.leftMargin = Ui.dp(this, 12);
        row2.addView(c4, c4lp);
        col.addView(row2);
        col.addView(Ui.spacer(this, 12));

        LinearLayout netCard = Ui.column(this);
        netCard.setBackground(Ui.roundedStroke(p.card, 20, p.border, 1, this));
        netCard.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        netCard.addView(infoRow(getString(R.string.public_ip),
                netChecking ? getString(R.string.checking)
                        : (publicIp != null ? publicIp : "—")));
        netCard.addView(infoRow(getString(R.string.latency),
                netChecking ? getString(R.string.checking)
                        : (latency != null ? latency : "—")));
        netCard.addView(Ui.spacer(this, 10));
        TextView refresh = Ui.button(this, getString(R.string.refresh), p.accentSoft,
                p.dark ? 0xFF04211D : 0xFF0F766E, 14);
        refresh.setOnClickListener(v -> fetchNetworkInfo(true));
        netCard.addView(refresh);
        col.addView(netCard);
        col.addView(Ui.spacer(this, 20));

        col.addView(Ui.text(this, getString(R.string.last_activity), 16, p.text, true));
        col.addView(Ui.spacer(this, 10));
        List<Store.Account> sorted = new ArrayList<>(accounts);
        sorted.sort((x, y) -> Long.compare(y.lastOpenedAt, x.lastOpenedAt));
        boolean any = false;
        for (Store.Account a : sorted) {
            if (a.lastOpenedAt <= 0) continue;
            any = true;
            LinearLayout row = Ui.row(this);
            row.setBackground(Ui.roundedStroke(p.card, 18, p.border, 1, this));
            row.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
            Ui.ripple(row, 0x22000000);
            row.addView(Ui.avatar(this, a.name, a.color, 42, a.markedLogin));
            TextView name = Ui.text(this, a.name, 15, p.text, true);
            LinearLayout.LayoutParams nlp = Ui.weightLp(1);
            nlp.leftMargin = Ui.dp(this, 12);
            row.addView(name, nlp);
            row.addView(Ui.text(this, relativeTime(a.lastOpenedAt), 13, p.muted, false));
            row.setOnClickListener(v -> showAccountSheet(a));
            LinearLayout.LayoutParams rlp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = Ui.dp(this, 10);
            col.addView(row, rlp);
        }
        if (!any) {
            col.addView(Ui.text(this, getString(R.string.no_activity), 14, p.muted, false));
        }
        return scrollColumn(col);
    }

    // ================= VPN tab =================

    private View buildVpnTab() {
        LinearLayout col = Ui.column(this);
        VpnManager vpn = VpnManager.get(this);
        boolean up = vpn.isUp();
        boolean otherVpn = !up && VpnManager.systemVpnActive(this);

        LinearLayout hero = Ui.column(this);
        hero.setGravity(Gravity.CENTER_HORIZONTAL);
        hero.setBackground(Ui.gradient(
                up ? 0xFF0F766E : (p.dark ? 0xFF1E293B : 0xFFE2E8F0),
                up ? 0xFF115E59 : (p.dark ? 0xFF111830 : 0xFFF1F5F9), 26, this));
        hero.setPadding(Ui.dp(this, 20), Ui.dp(this, 28), Ui.dp(this, 20), Ui.dp(this, 28));
        ImageView shield = new ImageView(this);
        try { shield.setImageResource(R.drawable.ic_tab_vpn); } catch (Throwable ignored) {}
        shield.setColorFilter(up ? Color.WHITE : p.muted);
        hero.addView(shield, new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 56)));
        TextView title = Ui.text(this, getString(R.string.vpn_title), 20,
                up ? Color.WHITE : p.text, true);
        LinearLayout.LayoutParams tlp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = Ui.dp(this, 12);
        hero.addView(title, tlp);
        TextView status = Ui.text(this,
                vpn.isBusy() ? getString(R.string.vpn_connecting)
                        : up ? getString(R.string.vpn_active)
                        : otherVpn ? getString(R.string.vpn_other_active)
                        : getString(R.string.vpn_inactive),
                14, up ? 0xFFCCFBF1 : p.muted, false);
        status.setGravity(Gravity.CENTER);
        hero.addView(status);
        col.addView(hero);
        col.addView(Ui.spacer(this, 16));

        LinearLayout info = Ui.column(this);
        info.setBackground(Ui.roundedStroke(p.card, 20, p.border, 1, this));
        info.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 10));
        String endpoint = vpn.endpoint();
        info.addView(infoRow(getString(R.string.vpn_endpoint),
                endpoint != null ? endpoint : getString(R.string.vpn_no_config)));
        info.addView(infoRow(getString(R.string.public_ip),
                netChecking ? getString(R.string.checking)
                        : (publicIp != null ? publicIp : "—")));
        LinearLayout statsRow = Ui.row(this);
        statsRow.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        statsRow.addView(Ui.text(this, getString(R.string.vpn_rx), 14, p.muted, false),
                Ui.weightLp(1));
        rxView = Ui.text(this, "—", 14, p.text, true);
        statsRow.addView(rxView);
        statsRow.addView(Ui.text(this, "    " + getString(R.string.vpn_tx) + "  ",
                14, p.muted, false));
        txView = Ui.text(this, "—", 14, p.text, true);
        statsRow.addView(txView);
        info.addView(statsRow);
        col.addView(info);
        col.addView(Ui.spacer(this, 16));

        TextView mainBtn = Ui.button(this,
                up ? getString(R.string.vpn_disconnect) : getString(R.string.vpn_connect),
                up ? p.danger : p.accent, up ? Color.WHITE : p.onAccent, 16);
        mainBtn.setOnClickListener(v -> {
            if (vpn.isBusy()) return;
            if (up) {
                vpn.disconnect();
                showTab(2);
            } else if (!vpn.hasConfig()) {
                showImportOptions();
            } else {
                Intent prep = VpnService.prepare(this);
                if (prep != null) {
                    startActivityForResult(prep, REQ_VPN);
                } else {
                    vpn.connect();
                    showTab(2);
                }
            }
        });
        col.addView(mainBtn);
        col.addView(Ui.spacer(this, 10));

        LinearLayout row = Ui.row(this);
        TextView importBtn = Ui.button(this, getString(R.string.vpn_import), p.accentSoft,
                p.dark ? 0xFF04211D : 0xFF0F766E, 14);
        importBtn.setOnClickListener(v -> showImportOptions());
        row.addView(importBtn, Ui.weightLp(1));
        TextView sysBtn = Ui.button(this, getString(R.string.system_vpn_settings),
                p.dark ? 0xFF1E293B : 0xFFE2E8F0, p.text, 14);
        LinearLayout.LayoutParams sysLp = Ui.weightLp(1);
        sysLp.leftMargin = Ui.dp(this, 10);
        sysBtn.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Settings.ACTION_VPN_SETTINGS));
            } catch (Exception e) {
                try { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
                catch (Exception ignored) {}
            }
        });
        row.addView(sysBtn, sysLp);
        col.addView(row);

        if (vpn.hasConfig()) {
            col.addView(Ui.spacer(this, 14));
            TextView remove = Ui.text(this, getString(R.string.vpn_remove_config),
                    14, p.danger, true);
            remove.setGravity(Gravity.CENTER);
            remove.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            Ui.ripple(remove, 0x22000000);
            remove.setOnClickListener(v -> confirm(getString(R.string.vpn_remove_config),
                    getString(R.string.vpn_no_config), () -> {
                        if (vpn.isUp()) vpn.disconnect();
                        vpn.removeConfig();
                        showTab(2);
                    }));
            col.addView(remove);
        }

        col.addView(Ui.spacer(this, 18));
        TextView note = Ui.text(this, getString(R.string.vpn_note), 13, p.muted, false);
        note.setLineSpacing(0, 1.3f);
        col.addView(note);
        return scrollColumn(col);
    }

    private void showImportOptions() {
        LinearLayout col = dialogContainer();
        col.addView(Ui.text(this, getString(R.string.vpn_import), 18, p.text, true));
        col.addView(Ui.spacer(this, 16));
        Dialog dialog = makeDialog(col, false);
        TextView paste = Ui.button(this, getString(R.string.vpn_import_paste),
                p.accent, p.onAccent, 14);
        paste.setOnClickListener(v -> { dialog.dismiss(); showPasteConfigDialog(); });
        col.addView(paste);
        col.addView(Ui.spacer(this, 10));
        TextView file = Ui.button(this, getString(R.string.vpn_import_file),
                p.dark ? 0xFF1E293B : 0xFFE2E8F0, p.text, 14);
        file.setOnClickListener(v -> {
            dialog.dismiss();
            Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            pick.addCategory(Intent.CATEGORY_OPENABLE);
            pick.setType("*/*");
            try { startActivityForResult(pick, REQ_CONF_FILE); }
            catch (Exception e) { toast(e.getMessage()); }
        });
        col.addView(file);
        dialog.show();
    }

    private void showPasteConfigDialog() {
        LinearLayout col = dialogContainer();
        col.addView(Ui.text(this, getString(R.string.vpn_import_paste), 18, p.text, true));
        col.addView(Ui.spacer(this, 14));
        EditText input = new EditText(this);
        input.setHint(getString(R.string.vpn_paste_hint));
        input.setTextColor(p.text);
        input.setHintTextColor(p.muted);
        input.setTextSize(13);
        input.setTypeface(Typeface.MONOSPACE);
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setBackground(Ui.roundedStroke(p.card, 16, p.border, 1, this));
        input.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        input.setMinLines(8);
        input.setMaxLines(12);
        col.addView(input);
        col.addView(Ui.spacer(this, 16));
        Dialog dialog = makeDialog(col, false);
        LinearLayout buttons = Ui.row(this);
        TextView cancel = Ui.button(this, getString(R.string.cancel),
                p.dark ? 0xFF1E293B : 0xFFE2E8F0, p.text, 14);
        cancel.setOnClickListener(v -> dialog.dismiss());
        buttons.addView(cancel, Ui.weightLp(1));
        TextView save = Ui.button(this, getString(R.string.save), p.accent, p.onAccent, 14);
        LinearLayout.LayoutParams saveLp = Ui.weightLp(1);
        saveLp.leftMargin = Ui.dp(this, 10);
        save.setOnClickListener(v -> {
            String text = input.getText().toString().trim();
            try {
                VpnManager.get(this).saveConfig(text);
                dialog.dismiss();
                toast(getString(R.string.vpn_config_saved));
                showTab(2);
            } catch (Exception e) {
                toast(getString(R.string.vpn_invalid_config,
                        e.getMessage() != null ? e.getMessage() : ""));
            }
        });
        buttons.addView(save, saveLp);
        col.addView(buttons);
        dialog.show();
    }

    // ================= settings tab =================

    private View settingRow(String label, String value, View.OnClickListener click) {
        LinearLayout row = Ui.row(this);
        row.setBackground(Ui.roundedStroke(p.card, 18, p.border, 1, this));
        row.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        Ui.ripple(row, 0x22000000);
        row.addView(Ui.text(this, label, 15, p.text, true), Ui.weightLp(1));
        if (value != null) row.addView(Ui.text(this, value + "  ›", 14, p.muted, false));
        if (click != null) row.setOnClickListener(click);
        LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 12);
        row.setLayoutParams(lp);
        return row;
    }

    private View buildSettingsTab() {
        LinearLayout col = Ui.column(this);
        col.addView(Ui.text(this, getString(R.string.settings_title), 19, p.text, true));
        col.addView(Ui.spacer(this, 16));

        col.addView(settingRow(getString(R.string.language),
                Lang.nativeName(Lang.readTag(this)), v -> showLanguagePicker()));

        // theme segmented
        LinearLayout themeCard = Ui.column(this);
        themeCard.setBackground(Ui.roundedStroke(p.card, 18, p.border, 1, this));
        themeCard.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        themeCard.addView(Ui.text(this, getString(R.string.theme), 15, p.text, true));
        themeCard.addView(Ui.spacer(this, 12));
        LinearLayout seg = Ui.row(this);
        TextView darkBtn = Ui.button(this, getString(R.string.theme_dark),
                p.dark ? p.accent : (p.dark ? 0xFF1E293B : 0xFFE2E8F0),
                p.dark ? p.onAccent : p.text, 14);
        darkBtn.setOnClickListener(v -> {
            if (!Store.darkTheme(this)) { Store.setDarkTheme(this, true); recreate(); }
        });
        seg.addView(darkBtn, Ui.weightLp(1));
        TextView lightBtn = Ui.button(this, getString(R.string.theme_light),
                !p.dark ? p.accent : 0xFF1E293B,
                !p.dark ? p.onAccent : p.text, 14);
        LinearLayout.LayoutParams lightLp = Ui.weightLp(1);
        lightLp.leftMargin = Ui.dp(this, 10);
        lightBtn.setOnClickListener(v -> {
            if (Store.darkTheme(this)) { Store.setDarkTheme(this, false); recreate(); }
        });
        seg.addView(lightBtn, lightLp);
        themeCard.addView(seg);
        LinearLayout.LayoutParams themeLp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        themeLp.bottomMargin = Ui.dp(this, 12);
        col.addView(themeCard, themeLp);

        // desktop mode toggle
        LinearLayout deskRow = Ui.row(this);
        deskRow.setBackground(Ui.roundedStroke(p.card, 18, p.border, 1, this));
        deskRow.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        LinearLayout deskTitles = Ui.column(this);
        deskTitles.addView(Ui.text(this, getString(R.string.desktop_mode), 15, p.text, true));
        deskTitles.addView(Ui.text(this, getString(R.string.desktop_mode_desc), 12, p.muted, false));
        deskRow.addView(deskTitles, Ui.weightLp(1));
        deskRow.addView(toggle(Store.desktopMode(this), on -> Store.setDesktopMode(this, on)));
        LinearLayout.LayoutParams deskLp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        deskLp.bottomMargin = Ui.dp(this, 12);
        col.addView(deskRow, deskLp);

        col.addView(settingRow(getString(R.string.default_start_url),
                Store.defaultUrl(this).replace("https://", ""), v -> showDefaultUrlDialog()));

        col.addView(Ui.spacer(this, 8));
        TextView about = Ui.text(this, getString(R.string.about) + "\n"
                + getString(R.string.version_fmt, "2.4"), 13, p.muted, false);
        about.setLineSpacing(0, 1.4f);
        col.addView(about);
        return scrollColumn(col);
    }

    private interface ToggleListener { void onChange(boolean on); }

    private View toggle(boolean initial, ToggleListener listener) {
        FrameLayout track = new FrameLayout(this);
        final boolean[] state = {initial};
        View knob = new View(this);
        Runnable paint = () -> {
            track.setBackground(Ui.rounded(state[0] ? p.accent : p.border, 16, this));
            GradientDrawable kg = new GradientDrawable();
            kg.setShape(GradientDrawable.OVAL);
            kg.setColor(Color.WHITE);
            knob.setBackground(kg);
            FrameLayout.LayoutParams klp = new FrameLayout.LayoutParams(
                    Ui.dp(this, 24), Ui.dp(this, 24));
            klp.gravity = Gravity.CENTER_VERTICAL | (state[0] ? Gravity.END : Gravity.START);
            klp.leftMargin = Ui.dp(this, 3);
            klp.rightMargin = Ui.dp(this, 3);
            knob.setLayoutParams(klp);
        };
        track.addView(knob);
        track.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 54), Ui.dp(this, 30)));
        paint.run();
        Ui.ripple(track, 0x22000000);
        track.setOnClickListener(v -> {
            state[0] = !state[0];
            paint.run();
            listener.onChange(state[0]);
        });
        return track;
    }

    private void showLanguagePicker() {
        LinearLayout col = dialogContainer();
        col.addView(Ui.text(this, getString(R.string.language), 18, p.text, true));
        col.addView(Ui.spacer(this, 10));
        Dialog dialog = makeDialog(col, false);
        ScrollView sv = new ScrollView(this);
        LinearLayout list = Ui.column(this);
        String current = Lang.readTag(this);
        for (String[] lang : Lang.LANGUAGES) {
            LinearLayout row = Ui.row(this);
            row.setPadding(Ui.dp(this, 10), Ui.dp(this, 13), Ui.dp(this, 10), Ui.dp(this, 13));
            Ui.ripple(row, 0x22000000);
            boolean sel = lang[0].equals(current);
            row.addView(Ui.text(this, lang[1], 15, sel ? p.accent : p.text, sel),
                    Ui.weightLp(1));
            if (sel) row.addView(Ui.text(this, "✓", 16, p.accent, true));
            row.setOnClickListener(v -> {
                Lang.writeTag(this, lang[0]);
                dialog.dismiss();
                recreate();
            });
            list.addView(row);
        }
        sv.addView(list);
        col.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 420)));
        dialog.show();
    }

    private void showDefaultUrlDialog() {
        LinearLayout col = dialogContainer();
        col.addView(Ui.text(this, getString(R.string.default_start_url), 18, p.text, true));
        col.addView(Ui.spacer(this, 14));
        EditText input = styledInput(Store.DEFAULT_URL, Store.defaultUrl(this));
        input.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        col.addView(input);
        col.addView(Ui.spacer(this, 16));
        Dialog dialog = makeDialog(col, false);
        LinearLayout buttons = Ui.row(this);
        TextView cancel = Ui.button(this, getString(R.string.cancel),
                p.dark ? 0xFF1E293B : 0xFFE2E8F0, p.text, 14);
        cancel.setOnClickListener(v -> dialog.dismiss());
        buttons.addView(cancel, Ui.weightLp(1));
        TextView save = Ui.button(this, getString(R.string.save), p.accent, p.onAccent, 14);
        LinearLayout.LayoutParams saveLp = Ui.weightLp(1);
        saveLp.leftMargin = Ui.dp(this, 10);
        save.setOnClickListener(v -> {
            Store.setDefaultUrl(this, normalizeUrl(input.getText().toString().trim()));
            dialog.dismiss();
            showTab(3);
        });
        buttons.addView(save, saveLp);
        col.addView(buttons);
        dialog.show();
    }

    // ================= network info & results =================

    private void fetchNetworkInfo(boolean force) {
        if (netChecking) return;
        if (!force && publicIp != null) return;
        netChecking = true;
        if (tab == 1 || tab == 2) showTab(tab);
        new Thread(() -> {
            String ip = null;
            String lat = null;
            try {
                HttpURLConnection c = (HttpURLConnection)
                        new URL("https://api.ipify.org?format=text").openConnection();
                c.setConnectTimeout(6000);
                c.setReadTimeout(6000);
                try (BufferedReader r = new BufferedReader(
                        new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8))) {
                    ip = r.readLine();
                }
                c.disconnect();
            } catch (Exception ignored) {}
            try {
                long t0 = System.currentTimeMillis();
                HttpURLConnection c = (HttpURLConnection)
                        new URL("https://muse.ai").openConnection();
                c.setRequestMethod("HEAD");
                c.setConnectTimeout(6000);
                c.setReadTimeout(6000);
                c.setInstanceFollowRedirects(false);
                c.getResponseCode();
                lat = (System.currentTimeMillis() - t0) + " ms";
                c.disconnect();
            } catch (Exception ignored) {}
            final String fIp = ip;
            final String fLat = lat != null ? lat : getString(R.string.unreachable);
            runOnUiThread(() -> {
                publicIp = fIp;
                latency = fLat;
                netChecking = false;
                updateVpnPill();
                if (tab == 1 || tab == 2) showTab(tab);
            });
        }, "net-info").start();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_VPN) {
            if (resultCode == RESULT_OK) {
                VpnManager.get(this).connect();
                showTab(2);
            } else {
                toast(getString(R.string.vpn_permission_denied));
            }
        } else if (requestCode == REQ_CONF_FILE && resultCode == RESULT_OK
                && data != null && data.getData() != null) {
            Uri uri = data.getData();
            new Thread(() -> {
                StringBuilder sb = new StringBuilder();
                String error = null;
                try (InputStream in = getContentResolver().openInputStream(uri);
                     BufferedReader r = new BufferedReader(
                             new InputStreamReader(in, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = r.readLine()) != null) sb.append(line).append('\n');
                } catch (Exception e) {
                    error = e.getMessage();
                }
                final String text = sb.toString();
                final String fError = error;
                runOnUiThread(() -> {
                    if (fError != null) {
                        toast(getString(R.string.vpn_invalid_config, fError));
                        return;
                    }
                    try {
                        VpnManager.get(this).saveConfig(text.trim());
                        toast(getString(R.string.vpn_config_saved));
                        showTab(2);
                    } catch (Exception e) {
                        toast(getString(R.string.vpn_invalid_config,
                                e.getMessage() != null ? e.getMessage() : ""));
                    }
                });
            }, "conf-import").start();
        }
    }
}
