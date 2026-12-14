package com.odzayrose.ai;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Message;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

/**
 * One account = one Android process = one WebView data directory.
 * Subclasses Acc1..Acc9 are declared in the manifest, each with its own
 * android:process, so cookies/storage/logins never mix between accounts.
 */
public class AccountActivity extends BaseActivity {
    public static final class Acc1 extends AccountActivity { @Override int slot() { return 1; } }
    public static final class Acc2 extends AccountActivity { @Override int slot() { return 2; } }
    public static final class Acc3 extends AccountActivity { @Override int slot() { return 3; } }
    public static final class Acc4 extends AccountActivity { @Override int slot() { return 4; } }
    public static final class Acc5 extends AccountActivity { @Override int slot() { return 5; } }
    public static final class Acc6 extends AccountActivity { @Override int slot() { return 6; } }
    public static final class Acc7 extends AccountActivity { @Override int slot() { return 7; } }
    public static final class Acc8 extends AccountActivity { @Override int slot() { return 8; } }
    public static final class Acc9 extends AccountActivity { @Override int slot() { return 9; } }

    int slot() { return 1; }

    private WebView web;
    private ProgressBar progress;
    private TextView titleView;
    private String startUrl = Store.DEFAULT_URL;
    private String accountName = "";
    private ValueCallback<Uri[]> fileCallback;
    private PermissionRequest pendingPermission;
    private static final int REQ_FILE = 41;
    private static final int REQ_MEDIA = 42;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Must run before any WebView exists in this process.
        if (Build.VERSION.SDK_INT >= 28) {
            try { WebView.setDataDirectorySuffix("acc" + slot()); } catch (Exception ignored) {}
        }

        Intent intent = getIntent();
        accountName = intent.getStringExtra("name");
        if (accountName == null) accountName = "Akun " + slot();
        String url = intent.getStringExtra("url");
        if (url != null && !url.isEmpty()) startUrl = url;
        boolean dark = intent.getBooleanExtra("dark", true);
        boolean desktop = intent.getBooleanExtra("desktop", false);
        applySystemBars(dark);
        Ui.Palette p = Ui.palette(dark);

        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(p.bg);

        // ---- top bar ----
        LinearLayout bar = Ui.row(this);
        bar.setBackgroundColor(p.surface);
        bar.setPadding(Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10));

        TextView back = Ui.text(this, "‹  " + getString(R.string.back_list), 15, p.accent, true);
        back.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        Ui.ripple(back, 0x22000000);
        back.setOnClickListener(v -> finish());
        bar.addView(back);

        titleView = Ui.text(this, accountName, 17, p.text, true);
        titleView.setGravity(Gravity.CENTER);
        titleView.setSingleLine(true);
        bar.addView(titleView, Ui.weightLp(1));

        TextView reload = iconButton("↻", p);
        reload.setContentDescription(getString(R.string.reload));
        reload.setOnClickListener(v -> { if (web != null) web.reload(); });
        bar.addView(reload);

        TextView home = iconButton("⌂", p);
        home.setContentDescription(getString(R.string.home));
        home.setOnClickListener(v -> { if (web != null) web.loadUrl(startUrl); });
        bar.addView(home);

        root.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgress(0);
        root.addView(progress, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 3)));

        // ---- web view ----
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setSupportMultipleWindows(true);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        // Present as regular mobile Chrome (drops the "; wv" marker that makes
        // some sign-in pages refuse embedded browsers outright).
        String ua = s.getUserAgentString();
        if (ua != null) {
            ua = ua.replace("; wv", "");
            if (desktop) {
                ua = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) "
                        + "Chrome/126.0.0.0 Safari/537.36";
            }
            s.setUserAgentString(ua);
        }
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String scheme = uri.getScheme();
                if ("http".equals(scheme) || "https".equals(scheme)) return false;
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                } catch (ActivityNotFoundException ignored) {}
                return true;
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                progress.setVisibility(View.VISIBLE);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                progress.setVisibility(View.INVISIBLE);
                CookieManager.getInstance().flush();
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progress.setProgress(newProgress);
                progress.setVisibility(newProgress >= 100 ? View.INVISIBLE : View.VISIBLE);
            }

            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                Intent pick = params.createIntent();
                try {
                    startActivityForResult(pick, REQ_FILE);
                    return true;
                } catch (ActivityNotFoundException e) {
                    fileCallback = null;
                    return false;
                }
            }

            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                // Voice/video inside the account page (e.g. Muse voice chat).
                boolean needAudio = false, needVideo = false;
                for (String r : request.getResources()) {
                    if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(r)) needAudio = true;
                    if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(r)) needVideo = true;
                }
                java.util.List<String> ask = new java.util.ArrayList<>();
                if (needAudio && checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                        != PackageManager.PERMISSION_GRANTED) ask.add(Manifest.permission.RECORD_AUDIO);
                if (needVideo && checkSelfPermission(Manifest.permission.CAMERA)
                        != PackageManager.PERMISSION_GRANTED) ask.add(Manifest.permission.CAMERA);
                if (ask.isEmpty()) {
                    request.grant(request.getResources());
                } else {
                    pendingPermission = request;
                    requestPermissions(ask.toArray(new String[0]), REQ_MEDIA);
                }
            }

            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture,
                                          Message resultMsg) {
                // Open popups (sign-in flows) in the same isolated WebView.
                WebView popup = new WebView(AccountActivity.this);
                popup.setWebViewClient(new WebViewClient() {
                    @Override
                    public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                        web.loadUrl(req.getUrl().toString());
                        return true;
                    }
                });
                WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
                transport.setWebView(popup);
                resultMsg.sendToTarget();
                return true;
            }
        });

        web.setDownloadListener((dlUrl, userAgent, contentDisposition, mimeType, contentLength) -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(dlUrl)));
            } catch (Exception e) {
                Toast.makeText(this, dlUrl, Toast.LENGTH_LONG).show();
            }
        });

        FrameLayout holder = new FrameLayout(this);
        holder.addView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(holder, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        setContentView(root);

        if (savedInstanceState != null) {
            web.restoreState(savedInstanceState);
        } else {
            web.loadUrl(startUrl);
        }
    }

    private TextView iconButton(String glyph, Ui.Palette p) {
        TextView b = Ui.text(this, glyph, 20, p.text, false);
        b.setGravity(Gravity.CENTER);
        b.setPadding(Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 12), Ui.dp(this, 4));
        Ui.ripple(b, 0x22000000);
        return b;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_FILE && fileCallback != null) {
            Uri[] result = null;
            if (resultCode == RESULT_OK && data != null) {
                if (data.getClipData() != null) {
                    int n = data.getClipData().getItemCount();
                    result = new Uri[n];
                    for (int i = 0; i < n; i++) result[i] = data.getClipData().getItemAt(i).getUri();
                } else if (data.getData() != null) {
                    result = new Uri[]{data.getData()};
                }
            }
            fileCallback.onReceiveValue(result);
            fileCallback = null;
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_MEDIA && pendingPermission != null) {
            boolean allGranted = grantResults.length > 0;
            for (int g : grantResults) if (g != PackageManager.PERMISSION_GRANTED) allGranted = false;
            if (allGranted) pendingPermission.grant(pendingPermission.getResources());
            else pendingPermission.deny();
            pendingPermission = null;
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (web != null) web.saveState(outState);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (web != null) web.onPause();
        CookieManager.getInstance().flush();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) web.onResume();
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            ViewGroup parent = (ViewGroup) web.getParent();
            if (parent != null) parent.removeView(web);
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }
}
