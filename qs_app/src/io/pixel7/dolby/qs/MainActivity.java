package io.pixel7.dolby.qs;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.StatusBarManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executors;

/**
 * Unbreakable Material 3 Expressive Companion App for Dolby Atmos 64-bit Studio v9.1.0.
 * - Sets content view BEFORE touching WindowInsetsController.
 * - Defers AudioEffect attach (with native JNI crash guard) so UI always opens in < 100 ms.
 * - Falls back to a sleek native dark Material 3 UI if WebView ever throws on any Android 16 ROM.
 * Developer: PikaBhau
 */
public class MainActivity extends Activity {
    private static final String TAG = "DolbyMain";
    private WebView webView;
    private String cachedAppsJson = null;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        installCrashLogger();
        super.onCreate(savedInstanceState);

        try {
            DolbyEffectBridge.initCrashGuard(this);
        } catch (Throwable t) {
            Log.w(TAG, "guard init err", t);
        }

        // Paint dark root background immediately (never flashes white)
        try {
            getWindow().getDecorView().setBackgroundColor(Color.parseColor("#141316"));
        } catch (Throwable ignored) {}

        // Try loading shared Material 3 Expressive WebView UI first; fallback to native UI if WebView fails
        boolean webOk = false;
        try {
            webView = new WebView(this);
            webView.setBackgroundColor(Color.parseColor("#141316"));
            WebSettings ws = webView.getSettings();
            ws.setJavaScriptEnabled(true);
            ws.setDomStorageEnabled(true);
            ws.setAllowFileAccess(true);
            ws.setSupportZoom(false);
            ws.setDisplayZoomControls(false);
            webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
            webView.setVerticalScrollBarEnabled(false);

            webView.addJavascriptInterface(new DolbyBridgeJS(), "DolbyNative");
            webView.setWebViewClient(new WebViewClient() {
                @Override
                public void onPageFinished(WebView view, String url) {
                    super.onPageFinished(view, url);
                    try { view.requestApplyInsets(); } catch (Throwable ignored) {}
                }
            });

            webView.setOnApplyWindowInsetsListener((v, insets) -> {
                try {
                    float density = getResources().getDisplayMetrics().density;
                    int topPx = Math.round(insets.getInsets(WindowInsets.Type.statusBars() | WindowInsets.Type.displayCutout()).top / density);
                    int botPx = Math.round(insets.getInsets(WindowInsets.Type.navigationBars()).bottom / density);
                    final WebView wv = webView;
                    if (wv != null) {
                        v.post(() -> {
                            try {
                                wv.evaluateJavascript("window.__dolbySetInsets&&window.__dolbySetInsets(" + topPx + "," + botPx + ")", null);
                            } catch (Throwable ignored) {}
                        });
                    }
                } catch (Throwable ignored) {}
                return insets;
            });

            handleShortcutIntent(getIntent());
        setContentView(webView);
            webView.loadUrl("file:///android_asset/index.html");
            webOk = true;
        } catch (Throwable t) {
            saveCrash("WebViewInit", t);
            webView = null;
            setContentView(buildNativeFallbackView(t.getClass().getSimpleName() + ": " + t.getMessage()));
        }

        // Apply system-bar styling strictly AFTER setContentView()
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                WindowInsetsController ic = getWindow().getInsetsController();
                if (ic != null) {
                    ic.setSystemBarsAppearance(0,
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS |
                        WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
                }
            }
        } catch (Throwable ignored) {}

        // Warm up Dual-Engine DSP AFTER the first frame renders (never blocks or crashes launch!)
        final boolean notifyWeb = webOk;
        mainHandler.postDelayed(() -> Executors.newSingleThreadExecutor().execute(() -> {
            try {
                ProfileStore.Config cfg = ProfileStore.load(MainActivity.this);
                DolbyEffectBridge.applyConfig(MainActivity.this, cfg);
                DolbyMonitorService.syncServiceState(MainActivity.this);
                if (notifyWeb) {
                    mainHandler.post(() -> {
                        if (webView != null) {
                            try {
                                webView.evaluateJavascript("window.__dolbyOnNativeUpdate&&window.__dolbyOnNativeUpdate()", null);
                            } catch (Throwable ignored) {}
                        }
                    });
                }
            } catch (Throwable t) {
                saveCrash("DeferredDSP", t);
            }
        }), 350);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleShortcutIntent(intent);
        if (webView != null) {
            try { webView.evaluateJavascript("window.__dolbyOnNativeUpdate&&window.__dolbyOnNativeUpdate()", null); } catch (Throwable ignored) {}
        }
    }

    private void handleShortcutIntent(Intent intent) {
        if (intent == null) return;
        String act = intent.getStringExtra("shortcut_action");
        if (act == null || act.isEmpty()) return;
        intent.removeExtra("shortcut_action");
        try {
            ProfileStore.Config cfg = ProfileStore.load(this);
            if ("toggle".equals(act)) {
                cfg.enabled = cfg.enabled == 1 ? 0 : 1;
            } else {
                ProfileStore.applyPreset(cfg, act);
                cfg.enabled = 1;
            }
            ProfileStore.save(this, cfg);
            DolbyEffectBridge.applyConfig(this, cfg);
            DolbyTileService.requestRefresh(this);
            ProfileStore.syncToModuleAsync(cfg);
            Toast.makeText(this, cfg.enabled == 1 ? ("Dolby Atmos: " + ProfileStore.modeLabel(cfg.mode)) : "Dolby Atmos: Off", Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) {}
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) {
            try {
                webView.evaluateJavascript("window.__dolbyOnNativeUpdate&&window.__dolbyOnNativeUpdate()", null);
            } catch (Throwable ignored) {}
        }
    }

    private void installCrashLogger() {
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            saveCrash("Uncaught-" + t.getName(), e);
            if (prev != null) prev.uncaughtException(t, e);
        });
    }

    private void saveCrash(String tag, Throwable t) {
        try {
            StringWriter sw = new StringWriter();
            t.printStackTrace(new PrintWriter(sw));
            File f = new File(getFilesDir(), "last_crash.txt");
            try (FileOutputStream fos = new FileOutputStream(f)) {
                fos.write((tag + "\n" + sw.toString()).getBytes());
            }
        } catch (Throwable ignored) {}
    }

    private View buildNativeFallbackView(String err) {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Color.parseColor("#141316"));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        root.setPadding(pad, dp(52), pad, dp(36));

        TextView title = new TextView(this);
        title.setText("Dolby Atmos");
        title.setTextColor(Color.parseColor("#EDE8E1"));
        title.setTextSize(30);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("v9.0.0 · Developer: PikaBhau · Native Safe Mode");
        sub.setTextColor(Color.parseColor("#AAA59F"));
        sub.setTextSize(13);
        sub.setPadding(0, dp(2), 0, dp(18));
        root.addView(sub);

        ProfileStore.Config cfg = ProfileStore.load(this);
        Button powerBtn = makePillBtn(
            cfg.enabled == 1 ? "Dolby Atmos: ON (" + ProfileStore.modeLabel(cfg.mode) + ")" : "Dolby Atmos: OFF",
            "#B1CAFF", "#0B214C");
        powerBtn.setOnClickListener(v -> {
            ProfileStore.Config c = ProfileStore.load(this);
            c.enabled = c.enabled == 1 ? 0 : 1;
            ProfileStore.save(this, c);
            DolbyEffectBridge.applyConfig(this, c);
            DolbyTileService.requestRefresh(this);
            powerBtn.setText(c.enabled == 1 ? "Dolby Atmos: ON (" + ProfileStore.modeLabel(c.mode) + ")" : "Dolby Atmos: OFF");
        });
        root.addView(powerBtn);

        TextView modesLbl = new TextView(this);
        modesLbl.setText("Choose a profile");
        modesLbl.setTextColor(Color.parseColor("#EDE8E1"));
        modesLbl.setTextSize(16);
        modesLbl.setTypeface(null, Typeface.BOLD);
        modesLbl.setPadding(0, dp(20), 0, dp(10));
        root.addView(modesLbl);

        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(2);
        String[] modes = {"dynamic","movie","music","game","work","casual","mood","bass","concert","night"};
        for (String m : modes) {
            Button b = makePillBtn(ProfileStore.modeLabel(m), "#333136", "#EDE8E1");
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = 0;
            lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            lp.setMargins(dp(4), dp(4), dp(4), dp(4));
            b.setLayoutParams(lp);
            b.setOnClickListener(v -> {
                ProfileStore.Config c = ProfileStore.load(this);
                ProfileStore.applyPreset(c, m);
                c.enabled = 1;
                ProfileStore.save(this, c);
                DolbyEffectBridge.applyConfig(this, c);
                DolbyTileService.requestRefresh(this);
                powerBtn.setText("Dolby Atmos: ON (" + ProfileStore.modeLabel(m) + ")");
                Toast.makeText(this, "Switched to " + ProfileStore.modeLabel(m), Toast.LENGTH_SHORT).show();
            });
            grid.addView(b);
        }
        root.addView(grid);

        Button tileBtn = makePillBtn("Add Tile to Quick Settings", "#2B2A2F", "#B1CAFF");
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(18);
        tileBtn.setLayoutParams(tlp);
        tileBtn.setOnClickListener(v -> triggerAddTile());
        root.addView(tileBtn);

        TextView note = new TextView(this);
        note.setText("WebView fallback reason: " + err);
        note.setTextColor(Color.parseColor("#FFD27D"));
        note.setTextSize(11);
        note.setPadding(0, dp(16), 0, 0);
        root.addView(note);

        sv.addView(root);
        return sv;
    }

    private Button makePillBtn(String text, String bgHex, String fgHex) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.parseColor(fgHex));
        b.setTextSize(14);
        b.setTypeface(null, Typeface.BOLD);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor(bgHex));
        gd.setCornerRadius(dp(20));
        b.setBackground(gd);
        b.setPadding(dp(16), dp(14), dp(16), dp(14));
        b.setGravity(Gravity.CENTER);
        return b;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void triggerAddTile() {
        runOnUiThread(() -> {
            try {
                if (Build.VERSION.SDK_INT >= 33) {
                    StatusBarManager sbm = getSystemService(StatusBarManager.class);
                    if (sbm != null) {
                        sbm.requestAddTileService(
                            new ComponentName(MainActivity.this, DolbyTileService.class),
                            "Dolby Atmos",
                            Icon.createWithResource(MainActivity.this, R.drawable.ic_dolby_tile),
                            getMainExecutor(),
                            result -> Toast.makeText(MainActivity.this,
                                result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED
                                    ? "Added Dolby Atmos tile!"
                                    : (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED
                                        ? "Tile is already in Quick Settings"
                                        : "Add Dolby Atmos from QS edit panel"),
                                Toast.LENGTH_SHORT).show()
                        );
                        return;
                    }
                }
            } catch (Throwable ignored) {}
            Toast.makeText(MainActivity.this, "Swipe down Quick Settings > Edit to add Dolby Atmos", Toast.LENGTH_LONG).show();
        });
    }

    private final class DolbyBridgeJS {
        @JavascriptInterface
        public String getState() {
            ProfileStore.Config cfg = ProfileStore.load(MainActivity.this);
            String routeKey = ProfileStore.currentRouteKey(MainActivity.this);
            JSONObject root = new JSONObject();
            try {
                root.put("version", "9.1.0");
                root.put("dspBase", "Moto DAX3 3.8.5.20");
                root.put("developer", "PikaBhau");
                root.put("device", Build.DEVICE);
                root.put("model", Build.MODEL);
                root.put("android", Build.VERSION.RELEASE);
                root.put("sdk", String.valueOf(Build.VERSION.SDK_INT));
                root.put("metamodule", "magic_mount_rs");
                root.put("effectsMounted", DolbyEffectBridge.isEffectRegistered());
                root.put("vintfActive", DolbyEffectBridge.isDaxActive());
                root.put("bridgeActive", DolbyEffectBridge.isActive());
                root.put("engineLabel", DolbyEffectBridge.engineLabel());
                root.put("relockCount", DolbyEffectBridge.getRelockCount());
                android.os.PowerManager pmgr = (android.os.PowerManager) getSystemService(POWER_SERVICE);
                root.put("batteryExempt", pmgr != null && pmgr.isIgnoringBatteryOptimizations(getPackageName()));
                root.put("qsInstalled", true);
                root.put("route", ProfileStore.routeDisplayName(routeKey));
                root.put("config", cfg.toJson());
                root.put("appProfiles", ProfileStore.loadAppProfiles(MainActivity.this));
                root.put("deviceMemoryMap", ProfileStore.loadDeviceMemory(MainActivity.this));
            } catch (Throwable ignored) {}
            return root.toString();
        }

        @JavascriptInterface
        public String toggle() {
            ProfileStore.Config cfg = ProfileStore.load(MainActivity.this);
            cfg.enabled = cfg.enabled == 1 ? 0 : 1;
            ProfileStore.save(MainActivity.this, cfg);
            if (cfg.deviceMemory == 1) {
                ProfileStore.rememberDevice(MainActivity.this, ProfileStore.currentRouteKey(MainActivity.this), cfg.enabled, cfg.mode);
            }
            boolean ok = DolbyEffectBridge.applyConfig(MainActivity.this, cfg);
            DolbyTileService.requestRefresh(MainActivity.this);
            DolbyMonitorService.syncServiceState(MainActivity.this);
            ProfileStore.syncToModuleAsync(cfg);

            JSONObject out = new JSONObject();
            try {
                out.put("ok", true);
                out.put("enabled", cfg.enabled);
                out.put("bridgeActive", ok);
                out.put("engineLabel", DolbyEffectBridge.engineLabel());
                out.put("message", cfg.enabled == 1 ? ("Dolby Atmos On · " + ProfileStore.modeLabel(cfg.mode)) : "Dolby Atmos Off");
            } catch (Throwable ignored) {}
            return out.toString();
        }

        @JavascriptInterface
        public String setMode(String modeId) {
            ProfileStore.Config cfg = ProfileStore.load(MainActivity.this);
            ProfileStore.applyPreset(cfg, modeId);
            cfg.enabled = 1;
            ProfileStore.save(MainActivity.this, cfg);
            if (cfg.deviceMemory == 1) {
                ProfileStore.rememberDevice(MainActivity.this, ProfileStore.currentRouteKey(MainActivity.this), 1, cfg.mode);
            }
            boolean ok = DolbyEffectBridge.applyConfig(MainActivity.this, cfg);
            DolbyTileService.requestRefresh(MainActivity.this);
            DolbyMonitorService.syncServiceState(MainActivity.this);
            ProfileStore.syncToModuleAsync(cfg);

            JSONObject out = new JSONObject();
            try {
                out.put("ok", true);
                out.put("enabled", 1);
                out.put("mode", cfg.mode);
                out.put("bridgeActive", ok);
                out.put("engineLabel", DolbyEffectBridge.engineLabel());
                out.put("message", "Switched to " + ProfileStore.modeLabel(cfg.mode));
            } catch (Throwable ignored) {}
            return out.toString();
        }

        @JavascriptInterface
        public String applyCustom(String jsonPayload) {
            ProfileStore.Config cfg = ProfileStore.load(MainActivity.this);
            try {
                JSONObject j = new JSONObject(jsonPayload);
                cfg.enabled = j.optInt("enabled", cfg.enabled);
                cfg.mode = ProfileStore.normMode(j.optString("mode", cfg.mode));
                cfg.endpoint = j.optString("endpoint", cfg.endpoint);
                cfg.bassEnable = j.optBoolean("bassEnable", cfg.bassEnable);
                cfg.bassBoost = j.optInt("bassBoost", cfg.bassBoost);
                cfg.virtualBass = j.optBoolean("virtualBass", cfg.virtualBass);
                cfg.virtEnable = j.optBoolean("virtEnable", cfg.virtEnable);
                cfg.stereoWiden = j.optInt("stereoWiden", cfg.stereoWiden);
                cfg.dialogEnable = j.optBoolean("dialogEnable", cfg.dialogEnable);
                cfg.dialogAmt = j.optInt("dialogAmt", cfg.dialogAmt);
                cfg.volLevEnable = j.optBoolean("volLevEnable", cfg.volLevEnable);
                cfg.calibBoost = j.optInt("calibBoost", cfg.calibBoost);
                cfg.bassCutoff = j.optInt("bassCutoff", cfg.bassCutoff);
                cfg.spatialMode = j.optString("spatialMode", cfg.spatialMode);
                cfg.reverbSupp = j.optBoolean("reverbSupp", cfg.reverbSupp);
                cfg.volLevAmt = j.optInt("volLevAmt", cfg.volLevAmt);
                cfg.ieqPreset = j.optInt("ieqPreset", cfg.ieqPreset);
                cfg.ieqAmt = j.optInt("ieqAmt", cfg.ieqAmt);
                cfg.soundEngine = j.optString("soundEngine", cfg.soundEngine);
                cfg.adaptSound = j.optString("adaptSound", cfg.adaptSound);
                cfg.uhqMode = j.optString("uhqMode", cfg.uhqMode);
                cfg.boostDialogue = j.optBoolean("boostDialogue", cfg.boostDialogue);
                cfg.loudnessNorm = j.optBoolean("loudnessNorm", cfg.loudnessNorm);
                cfg.earphoneMatch = j.optString("earphoneMatch", cfg.earphoneMatch);
                if (j.has("lrBalance")) {
                    cfg.lrBalance = Math.max(-10, Math.min(10, j.optInt("lrBalance", cfg.lrBalance)));
                    ProfileStore.applyMasterBalanceAsync(cfg.lrBalance);
                }
                if (j.has("geqCurve")) {
                    cfg.geqCurve = ProfileStore.parseIntArray(j.optString("geqCurve"));
                }
            } catch (Throwable ignored) {}
            ProfileStore.save(MainActivity.this, cfg);
            boolean ok = DolbyEffectBridge.applyConfig(MainActivity.this, cfg);
            DolbyTileService.requestRefresh(MainActivity.this);
            DolbyMonitorService.syncServiceState(MainActivity.this);
            ProfileStore.syncToModuleAsync(cfg);

            JSONObject out = new JSONObject();
            try {
                out.put("ok", true);
                out.put("bridgeActive", ok);
                out.put("engineLabel", DolbyEffectBridge.engineLabel());
                out.put("message", "Custom tuning applied live");
            } catch (Throwable ignored) {}
            return out.toString();
        }

        @JavascriptInterface
        public void setBalance(int val) {
            ProfileStore.Config cfg = ProfileStore.load(MainActivity.this);
            cfg.lrBalance = Math.max(-10, Math.min(10, val));
            ProfileStore.save(MainActivity.this, cfg);
            ProfileStore.applyMasterBalanceAsync(cfg.lrBalance);
            ProfileStore.syncToModuleAsync(cfg);
        }

        @JavascriptInterface
        public void setPref(String key, String val) {
            ProfileStore.Config cfg = ProfileStore.load(MainActivity.this);
            int iv = "1".equals(val) || "true".equalsIgnoreCase(val) ? 1 : 0;
            boolean bval = iv == 1;
            if ("autoSwitch".equals(key)) {
                cfg.autoSwitch = iv;
                if (iv == 1) {
                    Executors.newSingleThreadExecutor().execute(() ->
                        ShellHelper.runRoot("appops set io.pixel7.dolby.qs GET_USAGE_STATS allow >/dev/null 2>&1 || true"));
                }
            } else if ("deviceMemory".equals(key)) {
                cfg.deviceMemory = iv;
                if (iv == 1) {
                    ProfileStore.rememberDevice(MainActivity.this, ProfileStore.currentRouteKey(MainActivity.this), cfg.enabled, cfg.mode);
                }
            } else if ("liveReload".equals(key)) {
                cfg.liveReload = iv;
            } else if ("safeHeadroom".equals(key)) {
                cfg.safeHeadroom = iv;
                DolbyEffectBridge.applyConfig(MainActivity.this, cfg);
            } else if ("keepAlive".equals(key)) {
                cfg.keepAlive = iv;
            } else if ("autoEnableHp".equals(key)) {
                cfg.autoEnableHp = iv;
            } else if ("soundEngine".equals(key)) {
                cfg.soundEngine = val;
                DolbyEffectBridge.applyConfig(MainActivity.this, cfg);
            } else if ("adaptSound".equals(key)) {
                cfg.adaptSound = val;
                DolbyEffectBridge.applyConfig(MainActivity.this, cfg);
            } else if ("uhqMode".equals(key)) {
                cfg.uhqMode = val;
                DolbyEffectBridge.applyConfig(MainActivity.this, cfg);
            } else if ("boostDialogue".equals(key)) {
                cfg.boostDialogue = bval;
                DolbyEffectBridge.applyConfig(MainActivity.this, cfg);
            } else if ("loudnessNorm".equals(key)) {
                cfg.loudnessNorm = bval;
                DolbyEffectBridge.applyConfig(MainActivity.this, cfg);
            } else if ("earphoneMatch".equals(key)) {
                cfg.earphoneMatch = val;
                DolbyEffectBridge.applyConfig(MainActivity.this, cfg);
            }
            ProfileStore.save(MainActivity.this, cfg);
            ProfileStore.syncToModuleAsync(cfg);
            DolbyMonitorService.syncServiceState(MainActivity.this);
        }

        @JavascriptInterface
        public String listApps() {
            if (cachedAppsJson != null) return cachedAppsJson;
            try {
                PackageManager pm = getPackageManager();
                Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                List<ApplicationInfo> apps = new ArrayList<>();
                for (android.content.pm.ResolveInfo ri : pm.queryIntentActivities(q, 0)) {
                    ApplicationInfo ai = ri.activityInfo.applicationInfo;
                    if (ai.packageName.equals(getPackageName())) continue;
                    boolean exists = false;
                    for (ApplicationInfo x : apps) {
                        if (x.packageName.equals(ai.packageName)) { exists = true; break; }
                    }
                    if (!exists) apps.add(ai);
                }
                Collections.sort(apps, (a, b) ->
                    pm.getApplicationLabel(a).toString().compareToIgnoreCase(pm.getApplicationLabel(b).toString()));

                JSONArray arr = new JSONArray();
                for (ApplicationInfo ai : apps) {
                    try {
                        JSONObject o = new JSONObject();
                        o.put("pkg", ai.packageName);
                        o.put("label", pm.getApplicationLabel(ai).toString());
                        o.put("icon", drawableToBase64(pm.getApplicationIcon(ai)));
                        arr.put(o);
                    } catch (Throwable ignored) {}
                }
                cachedAppsJson = arr.toString();
                return cachedAppsJson;
            } catch (Throwable t) {
                return "[]";
            }
        }

        @JavascriptInterface
        public void haptic() {
            mainHandler.post(() -> {
                try {
                    View v = webView != null ? webView : getWindow().getDecorView();
                    v.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
                } catch (Throwable ignored) {}
            });
        }

        @JavascriptInterface
        public void saveCustomPresets(String json) {
            try {
                ProfileStore.prefs(MainActivity.this).edit().putString("customPresets", json).apply();
            } catch (Throwable ignored) {}
        }

        @JavascriptInterface
        public void saveAppProfiles(String json) {
            ProfileStore.saveAppProfiles(MainActivity.this, json);
        }

        @JavascriptInterface
        public void requestIgnoreBattery() {
            runOnUiThread(() -> {
                try {
                    android.os.PowerManager pmgr = (android.os.PowerManager) getSystemService(POWER_SERVICE);
                    if (pmgr != null && pmgr.isIgnoringBatteryOptimizations(getPackageName())) {
                        Toast.makeText(MainActivity.this, "Already exempted from battery optimization!", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Intent i = new Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                    i.setData(android.net.Uri.parse("package:" + getPackageName()));
                    startActivity(i);
                } catch (Throwable t) {
                    Toast.makeText(MainActivity.this, "Open App Info > Battery > Unrestricted", Toast.LENGTH_LONG).show();
                }
            });
        }

        @JavascriptInterface
        public void requestAddTile() {
            triggerAddTile();
        }

        @JavascriptInterface
        public String reloadAudioHal() {
            ShellHelper.Result r = ShellHelper.runRoot("sh " + ShellHelper.CTL + " reload_audio");
            DolbyEffectBridge.resetCrashGuard(MainActivity.this);
            DolbyEffectBridge.applyConfig(MainActivity.this, ProfileStore.load(MainActivity.this));
            return r.out.isEmpty() ? "{\"ok\":false,\"message\":\"Grant root to reload HAL\"}" : r.out;
        }

        @JavascriptInterface
        public String runDiag() {
            StringBuilder sb = new StringBuilder();
            sb.append("Engine     : ").append(DolbyEffectBridge.engineLabel()).append("\n");
            sb.append("DAX3 IPC   : ").append(DolbyEffectBridge.isDaxActive() ? "LIVE (Moto 3.8.5.20)" : "STANDBY");
            if (!DolbyEffectBridge.getLastError().isEmpty()) {
                sb.append(" (").append(DolbyEffectBridge.getLastError()).append(")");
            }
            sb.append("\nPunch FX   : ").append(DolbyEffectBridge.isPunchActive() ? "ACTIVE (Zero-Gap)" : "OFF");
            ProfileStore.Config dc = ProfileStore.load(MainActivity.this);
            sb.append("\nKeep-Alive : ").append(dc.keepAlive == 1 ? "ON" : "OFF").append(" (Re-locked ").append(DolbyEffectBridge.getRelockCount()).append("x)");
            sb.append("\nStyle/EQ   : ").append(dc.soundEngine).append(" | Adapt=").append(dc.adaptSound).append(" | UHQ=").append(dc.uhqMode).append(" | Match=").append(dc.earphoneMatch).append(" | Bal=").append(dc.lrBalance);
            sb.append("\nRegistered : ").append(DolbyEffectBridge.isEffectRegistered() ? "YES (dap_mod)" : "NO");
            sb.append("\nRoute      : ").append(ProfileStore.routeDisplayName(ProfileStore.currentRouteKey(MainActivity.this)));
            sb.append("\n\n");
            ShellHelper.Result r = ShellHelper.runRoot("sh " + ShellHelper.CTL + " diag");
            sb.append(r.out.isEmpty() ? "(Grant root to Dolby Atmos for full kernel diagnostics)" : r.out);
            return sb.toString();
        }

        @JavascriptInterface
        public void reset() {
            ProfileStore.Config cfg = ProfileStore.load(MainActivity.this);
            cfg.enabled = 1;
            ProfileStore.applyPreset(cfg, "dynamic");
            ProfileStore.save(MainActivity.this, cfg);
            DolbyEffectBridge.applyConfig(MainActivity.this, cfg);
            DolbyTileService.requestRefresh(MainActivity.this);
            DolbyMonitorService.syncServiceState(MainActivity.this);
            ProfileStore.syncToModuleAsync(cfg);
        }
    }

    private static String drawableToBase64(Drawable d) {
        try {
            Bitmap bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            d.setBounds(0, 0, 64, 64);
            d.draw(c);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            bmp.compress(Bitmap.CompressFormat.PNG, 80, baos);
            bmp.recycle();
            return Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
        } catch (Throwable t) {
            return "";
        }
    }
}
