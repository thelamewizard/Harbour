package dev.harbour.client;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.webkit.CookieManager;
import android.webkit.PermissionRequest;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.ByteArrayInputStream;
import java.lang.ref.WeakReference;

/** A single isolated site, no delegation to another app and no native password or account API. */
public final class MainActivity extends Activity {
    private static final int PAPER = 0xffeef6f5, MINT = 0xff84e3c5, INK = 0xff0b171e,
            SOFT = 0xffb6cbd2, PANEL = 0xff162e39, WARN = 0xffffc891;
    private static final int MIC_REQUEST = 91;
    private static long serial;
    private LinearLayout root;
    private TextView origin;
    private Button context, end;
    private SiteView site;
    private AlertDialog micDialog, menu;
    private PermissionRequest pending;
    private long requestId, voiceId;
    private boolean visible, paused, desktop, light, awaitingAndroid;
    private String notice;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        VoiceService.owner = new WeakReference<>(this);
        WebView.setWebContentsDebuggingEnabled(false);
        desktop = getPreferences(MODE_PRIVATE).getBoolean("desktop", true);
        light = getPreferences(MODE_PRIVATE).getBoolean("light", false);
        root = column();
        root.setBackgroundColor(INK);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                Insets i = insets.getInsets(WindowInsets.Type.systemBars() |
                        WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(i.left, i.top, i.right, i.bottom);
                return insets;
            });
        }
        if (Build.VERSION.SDK_INT >= 33)
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::back);
        setContentView(root);
        landing();
    }

    @Override protected void onStart() {
        super.onStart();
        visible = true;
        updatePause();
    }
    @Override protected void onStop() {
        visible = false;
        if (site != null) site.arm(false);
        if (pending != null && !awaitingAndroid) cancelMic(true);
        updatePause();
        super.onStop();
    }
    @Override protected void onDestroy() {
        if (VoiceService.owner.get() == this) VoiceService.owner.clear();
        close(false, false);
        super.onDestroy();
    }
    @SuppressWarnings("deprecation") @Override public void onBackPressed() { back(); }
    private void back() {
        if (site == null) { finish(); return; }
        if (site.armed()) { site.arm(false); return; }
        if (voiceId != 0) { moveTaskToBack(true); return; }
        if (site.canGoBack()) site.goBack(); else askClose();
    }

    private void updatePause() {
        if (site == null) return;
        boolean next = WebPolicy.shouldPause(visible, voiceId != 0, pending != null);
        if (paused == next) return;
        paused = next;
        if (paused) { site.onPause(); site.pauseTimers(); }
        else { site.resumeTimers(); site.onResume(); }
    }

    private void landing() {
        root.removeAllViews();
        ScrollView scroll = new ScrollView(this);
        root.addView(scroll, -1, -1);
        LinearLayout content = column();
        content.setPadding(dp(22), dp(30), dp(22), dp(24));
        scroll.addView(content);
        LinearLayout mark = new LinearLayout(this);
        mark.setGravity(Gravity.CENTER_VERTICAL);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_harbour);
        mark.addView(logo, dp(44), dp(44));
        mark.addView(label("  Harbour", 25, PAPER, true));
        add(content, mark, 0);
        add(content, label("ANDROID   /   EXPERIMENTAL", 12, MINT, true), 32);
        add(content, label("Your servers, in one app", 29, PAPER, true), 8);
        add(content, label("Sign in directly on discord.com inside Harbour. Use your existing account and server roles. No bot or separate Discord installation is needed.", 16, SOFT, false), 10);
        if (notice != null) add(content, label(notice, 15, WARN, false), 14);
        LinearLayout panel = column();
        panel.setBackground(shape(PANEL));
        panel.setPadding(dp(14), dp(14), dp(14), dp(16));
        add(content, panel, 22);
        CheckBox full = check("Request desktop site", desktop);
        full.setOnCheckedChangeListener((v, enabled) -> {
            desktop = enabled;
            getPreferences(MODE_PRIVATE).edit().putBoolean("desktop", enabled).apply();
        });
        add(panel, full, 0);
        add(panel, label("Try this layout for voice rooms and moderation menus. Pinch to zoom, or rotate your phone.", 14, SOFT, false), 0);
        CheckBox low = check("Reduce image loading", light);
        low.setOnCheckedChangeListener((v, enabled) -> images(enabled));
        add(panel, low, 12);
        add(panel, label("Skip new images while reading or talking. Leave this off during sign-in if a verification image is needed.", 14, SOFT, false), 0);
        Button start = button("Open discord.com", true);
        start.setOnClickListener(v -> openSite());
        add(content, start, 18);
        add(content, label("Discord does not support mobile browsers. Sign-in, voice and moderator menus may be unavailable. Use End after calls to stop the voice session.", 14, WARN, false), 18);
        add(content, label("The site can keep you signed in. Use Log Out in Discord on a shared phone. Harbour is independent of Discord.", 13, SOFT, false), 12);
    }

    private void images(boolean reduce) {
        light = reduce;
        getPreferences(MODE_PRIVATE).edit().putBoolean("light", reduce).apply();
        if (site != null) site.getSettings().setLoadsImagesAutomatically(!reduce);
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void openSite() {
        notice = null;
        root.removeAllViews();
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(6), dp(3), dp(6), dp(3));
        origin = label("discord.com", 13, MINT, true);
        origin.setPadding(dp(5), 0, dp(3), 0);
        origin.setMaxLines(2);
        bar.addView(origin, new LinearLayout.LayoutParams(0, -2, 1));
        context = button("Mod", false);
        context.setOnClickListener(v -> {
            if (site != null && site.armed()) site.arm(false); else modGuide();
        });
        bar.addView(context);
        end = button("End", false);
        end.setTextColor(WARN);
        end.setOnClickListener(v -> askClose());
        bar.addView(end);
        Button options = button("Menu", false);
        options.setOnClickListener(v -> options());
        bar.addView(options);
        root.addView(bar, -1, -2);
        site = new SiteView(this, this::updateBar);
        site.setBackgroundColor(INK);
        WebSettings s = site.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setGeolocationEnabled(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setSupportMultipleWindows(true);
        s.setSupportZoom(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setMediaPlaybackRequiresUserGesture(true);
        s.setLoadsImagesAutomatically(!light);
        if (desktop) s.setUserAgentString(WebPolicy.siteAgent(s.getUserAgentString(), true));
        CookieManager.getInstance().setAcceptThirdPartyCookies(site, false);
        site.setWebViewClient(new SiteClient());
        site.setWebChromeClient(new WebChromeClient() {
            private final SiteView page = site;
            @Override public void onPermissionRequest(PermissionRequest request) {
                if (page == site) requestMic(request); else request.deny();
            }
            @Override public void onPermissionRequestCanceled(PermissionRequest request) {
                if (request == pending) cancelMic(false);
            }
        });
        // A previous WebView renderer may have exited with timers paused globally.
        site.resumeTimers();
        site.setDownloadListener((url, ua, disposition, mime, length) -> toast("Downloads are disabled in this build."));
        root.addView(site, new LinearLayout.LayoutParams(-1, 0, 1));
        updateBar();
        site.loadUrl(WebPolicy.HOME);
    }

    private void updateBar() {
        if (site == null) return;
        origin.setText(site.armed() ? "Tap a target" : (voiceId != 0 ? "Voice on" : "discord.com"));
        context.setText(site.armed() ? "Cancel" : "Mod");
        end.setVisibility(voiceId != 0 ? View.VISIBLE : View.GONE);
    }

    private final class SiteClient extends WebViewClient {
        @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            if (!request.isForMainFrame()) return !"https".equals(request.getUrl().getScheme())
                    && !"about".equals(request.getUrl().getScheme()) && !"blob".equals(request.getUrl().getScheme());
            if (WebPolicy.discord(request.getUrl().toString())) return false;
            toast("Harbour keeps navigation on discord.com.");
            return true;
        }
        @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            if (request.isForMainFrame() && !WebPolicy.discord(request.getUrl().toString()))
                return new WebResourceResponse("text/plain", "UTF-8", new ByteArrayInputStream(new byte[0]));
            return null;
        }
        @Override public void onPageStarted(WebView view, String url, Bitmap icon) {
            if (view != site) return;
            site.arm(false);
            if (!WebPolicy.discord(url)) {
                view.stopLoading();
                notice = "This page left discord.com. The view was closed.";
                close(true, false);
            }
        }
        @Override public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
            if (view == site && request.isForMainFrame())
                toast("Discord could not load. Check your network, then use Menu to reload.");
        }
        @Override public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
            if (view == site) {
                notice = "The web session closed unexpectedly. Reopen Discord to reconnect.";
                close(true, true);
            }
            return true;
        }
    }

    private boolean audioRequest(PermissionRequest r) {
        if (site == null || r == null) return false;
        String[] resources = r.getResources();
        return WebPolicy.eligibleAudio(r.getOrigin().toString(), site.getUrl(), visible,
                resources.length == 1 && PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(resources[0]));
    }
    private boolean allowedByAndroid() {
        return checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
    }
    private void requestMic(PermissionRequest request) {
        if (pending != null || awaitingAndroid || !audioRequest(request)) {
            request.deny();
            return;
        }
        if (voiceId != 0 && !allowedByAndroid()) {
            request.deny();
            endVoice(voiceId);
            return;
        }
        if (voiceId != 0) {
            request.grant(new String[]{PermissionRequest.RESOURCE_AUDIO_CAPTURE});
            return;
        }
        pending = request;
        micDialog = new AlertDialog.Builder(this)
                .setTitle("Allow voice on discord.com?")
                .setMessage("Allow the site to use your microphone, including with the screen locked, until you end this session. You can turn on an ongoing notification for quick access to End. The site may keep access after leaving a room.")
                .setPositiveButton("Enable voice", (dialog, which) -> {
                    if (!audioRequest(pending)) { cancelMic(true); return; }
                    boolean notify = Build.VERSION.SDK_INT >= 33 &&
                            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED;
                    if (allowedByAndroid() && !notify) { startVoice(); return; }
                    awaitingAndroid = true;
                    String[] permissions = notify ?
                        new String[]{Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS}
                        : new String[]{Manifest.permission.RECORD_AUDIO};
                    requestPermissions(permissions, MIC_REQUEST);
                })
                .setNegativeButton("Deny", (dialog, which) -> cancelMic(true))
                .setOnCancelListener(d -> cancelMic(true)).create();
        micDialog.show();
    }
    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code != MIC_REQUEST) return;
        awaitingAndroid = false;
        if (pending == null) return;
        if (results.length == 0 || !allowedByAndroid() || !audioRequest(pending)) {
            cancelMic(true);
            toast("Microphone unavailable. Try joining again when Harbour is visible.");
        } else startVoice();
    }
    private void startVoice() {
        if (!allowedByAndroid() || !audioRequest(pending)) { cancelMic(true); return; }
        requestId = ++serial;
        try {
            startForegroundService(new Intent(this, VoiceService.class)
                    .setAction(VoiceService.START).putExtra(VoiceService.SESSION, requestId));
        } catch (RuntimeException blocked) { voiceFailed(requestId); }
    }
    boolean awaitingVoice(long id) {
        return requestId == id && id != 0 && pending != null;
    }
    boolean voiceReady(long id) {
        if (!awaitingVoice(id)) return false;
        if (!audioRequest(pending) || !allowedByAndroid()) { cancelMic(true); return false; }
        PermissionRequest r = pending;
        requestId = 0;
        pending = null;
        voiceId = id;
        try {
            r.grant(new String[]{PermissionRequest.RESOURCE_AUDIO_CAPTURE});
        } catch (IllegalStateException invalid) {
            voiceId = 0;
            updatePause();
            return false;
        }
        updateBar();
        updatePause();
        return true;
    }
    void voiceFailed(long id) {
        if (id != requestId && id != voiceId) return;
        if (voiceId != 0) endVoice(id); else cancelMic(true);
        toast("Android could not start a voice session.");
    }
    void endVoice(long id) {
        if (id != 0 && voiceId == id) {
            notice = "Voice ended. Reopen Discord to continue.";
            close(true, false);
        }
    }
    private void cancelMic(boolean deny) {
        PermissionRequest r = pending;
        pending = null;
        requestId = 0;
        if (micDialog != null) { micDialog.dismiss(); micDialog = null; }
        if (r != null && deny) {
            try { r.deny(); } catch (IllegalStateException alreadyCancelled) { /* request no longer live */ }
        }
        updatePause();
    }

    private void options() {
        if (site == null) return;
        site.arm(false);
        String[] items = {"Open channel or message link",
                light ? "Load images" : "Reduce image loading",
                "Reload discord.com", "Close web session"};
        menu = new AlertDialog.Builder(this).setTitle("Harbour")
            .setItems(items, (d, i) -> {
                if (site == null) return;
                switch (i) {
                    case 0: openLink(); break;
                    case 1: images(!light); break;
                    case 2:
                        if (voiceId != 0) toast("End voice before reloading.");
                        else site.reload();
                        break;
                    default: askClose();
                }
            }).setNegativeButton("Cancel", null).show();
    }
    private void openLink() {
        EditText input = new EditText(this);
        input.setHint("Discord channel or message link");
        input.setSingleLine(true);
        input.setSaveEnabled(false);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        LinearLayout container = column();
        container.setPadding(dp(18), dp(8), dp(18), dp(4));
        container.addView(input);
        AlertDialog dlg = new AlertDialog.Builder(this).setTitle("Open in Harbour").setView(container)
                .setMessage(voiceId != 0 ? "Loading another page may interrupt your call. Use Discord’s channel list to stay connected." :
                        "Only server channel and message links on discord.com can be opened.")
                .setPositiveButton("Open", null).setNegativeButton("Cancel", null).create();
        menu = dlg;
        dlg.show();
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            try {
                String chosen = WebPolicy.destination(input.getText().toString());
                dlg.dismiss();
                if (site != null) site.loadUrl(chosen);
            } catch (IllegalArgumentException invalid) {
                input.setError("Paste a link beginning with https://discord.com/channels/ from a server.");
            }
        });
    }
    private void modGuide() {
        LinearLayout instructions = column();
        instructions.setPadding(dp(20), dp(4), dp(20), dp(12));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(instructions);
        add(instructions, label("Select Right-click, then tap a member or message once to request its Discord menu. You can also use the site’s own menus.", 15, PAPER, false), 8);
        add(instructions, label("Check the server and member before choosing an action. Your current Discord permissions apply.", 14, SOFT, false), 10);
        for (WebPolicy.Guide guide : WebPolicy.Guide.values()) {
            add(instructions, label(guide.title + " · " + guide.permission, 15, MINT, true), 14);
            add(instructions, label(guide.help, 14, PAPER, false), 4);
        }
        menu = new AlertDialog.Builder(this).setTitle("Moderation").setView(scroll)
                .setPositiveButton("Right-click", (d, which) -> { if (site != null) site.arm(true); })
                .setNegativeButton("Close", null).show();
    }
    private void askClose() {
        menu = new AlertDialog.Builder(this).setTitle(voiceId == 0 ? "Close the site?" : "End voice and close the site?")
                .setMessage("This stops any call and releases the page. Unsent work may be lost. You may stay signed in.")
                .setPositiveButton("Close session", (d, which) -> close(true, false))
                .setNegativeButton("Cancel", null).show();
    }
    private void close(boolean returnHome, boolean rendererGone) {
        if (menu != null) { menu.dismiss(); menu = null; }
        SiteView old = site;
        site = null;
        voiceId = 0;
        cancelMic(!rendererGone);
        stopService(new Intent(this, VoiceService.class));
        if (old != null) {
            root.removeView(old);
            if (!rendererGone) {
                if (paused) old.resumeTimers();
                old.stopLoading();
                old.setWebChromeClient(null);
                old.setWebViewClient(new WebViewClient());
            }
            old.destroy();
        }
        paused = false;
        if (returnHome && !isFinishing() && !isDestroyed()) landing();
    }

    private CheckBox check(String text, boolean enabled) {
        CheckBox box = new CheckBox(this);
        box.setText(text);
        box.setChecked(enabled);
        box.setTextColor(PAPER);
        box.setTextSize(16);
        box.setMinHeight(dp(48));
        return box;
    }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }
    private void add(LinearLayout parent, View child, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top);
        parent.addView(child, p);
    }
    private TextView label(String value, int size, int colour, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(colour);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLineSpacing(0, 1.09f);
        return t;
    }
    private GradientDrawable shape(int colour) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(colour);
        bg.setCornerRadius(dp(14));
        return bg;
    }
    private Button button(String text, boolean primary) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(primary ? INK : MINT);
        b.setTextSize(16);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setPadding(dp(16), dp(12), dp(16), dp(12));
        b.setMinHeight(dp(48));
        b.setMinWidth(dp(64));
        b.setBackgroundTintList(null);
        b.setBackground(shape(primary ? MINT : PANEL));
        return b;
    }
}
