package io.pixel7.dolby.qs;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

import org.json.JSONObject;

/**
 * Lightweight optional monitor service (NOT persistent, NOT directBootAware).
 * Only runs when Auto-switch profiles OR Per-device audio memory is enabled!
 * Fully guarded against Android 14-16 ForegroundServiceStartNotAllowedException.
 * Developer: PikaBhau
 */
public class DolbyMonitorService extends Service {
    private static final String CH_ID = "dolby_monitor";
    private static final int NOTIF_ID = 701;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private AudioManager audioManager;
    private UsageStatsManager usageStats;
    private PowerManager powerManager;

    private String lastRoute = "";
    private String lastApp = "";
    private boolean appOverrideActive = false;
    private String preAppMode = "dynamic";
    private int preAppEnabled = 1;

    private final AudioDeviceCallback deviceCallback = new AudioDeviceCallback() {
        @Override
        public void onAudioDevicesAdded(AudioDeviceInfo[] addedDevices) {
            onRouteMaybeChanged();
        }
        @Override
        public void onAudioDevicesRemoved(AudioDeviceInfo[] removedDevices) {
            onRouteMaybeChanged();
        }
    };

    private final Runnable appPoll = new Runnable() {
        @Override
        public void run() {
            ProfileStore.Config cfg = ProfileStore.load(DolbyMonitorService.this);
            if (cfg.autoSwitch == 0 && cfg.deviceMemory == 0) {
                stopSelf();
                return;
            }
            if (cfg.autoSwitch == 1 && powerManager != null && powerManager.isInteractive()) {
                checkForegroundApp(cfg);
            }
            handler.postDelayed(this, 1600);
        }
    };

    static void syncServiceState(Context ctx) {
        try {
            ProfileStore.Config cfg = ProfileStore.load(ctx);
            Intent i = new Intent(ctx, DolbyMonitorService.class);
            if (cfg.autoSwitch == 1 || cfg.deviceMemory == 1) {
                ctx.startForegroundService(i);
            } else {
                ctx.stopService(i);
            }
        } catch (Throwable ignored) {}
    }

    @Override
    public void onCreate() {
        super.onCreate();
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        usageStats = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
        powerManager = (PowerManager) getSystemService(Context.POWER_SERVICE);
        createChannel();
        try {
            startForeground(NOTIF_ID, buildNotification("Monitoring active"));
        } catch (Throwable ignored) {
            stopSelf();
            return;
        }

        lastRoute = ProfileStore.currentRouteKey(this);
        if (audioManager != null) {
            try { audioManager.registerAudioDeviceCallback(deviceCallback, handler); } catch (Throwable ignored) {}
        }
        handler.postDelayed(appPoll, 1200);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(appPoll);
        if (audioManager != null) {
            try { audioManager.unregisterAudioDeviceCallback(deviceCallback); } catch (Throwable ignored) {}
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void onRouteMaybeChanged() {
        ProfileStore.Config cfg = ProfileStore.load(this);
        if (cfg.deviceMemory != 1) return;
        String now = ProfileStore.currentRouteKey(this);
        if (now.equals(lastRoute)) return;
        lastRoute = now;

        JSONObject map = ProfileStore.loadDeviceMemory(this);
        if (map.has(now)) {
            JSONObject saved = map.optJSONObject(now);
            if (saved != null) {
                int en = saved.optInt("enabled", cfg.enabled);
                String mode = ProfileStore.normMode(saved.optString("mode", cfg.mode));
                cfg.enabled = en;
                ProfileStore.applyPreset(cfg, mode);
                ProfileStore.save(this, cfg);
                DolbyEffectBridge.applyConfig(this, cfg);
                DolbyTileService.requestRefresh(this);
                updateNotification(ProfileStore.routeDisplayName(now) + " · " + (en == 1 ? ProfileStore.modeLabel(mode) : "Off"));
            }
        }
    }

    private void checkForegroundApp(ProfileStore.Config cfg) {
        if (usageStats == null) return;
        long now = System.currentTimeMillis();
        String fg = null;
        try {
            UsageEvents events = usageStats.queryEvents(now - 5000, now);
            UsageEvents.Event e = new UsageEvents.Event();
            while (events.hasNextEvent()) {
                events.getNextEvent(e);
                if (e.getEventType() == UsageEvents.Event.ACTIVITY_RESUMED) {
                    fg = e.getPackageName();
                }
            }
        } catch (Throwable ignored) {}
        if (fg == null || fg.equals(lastApp) || fg.equals(getPackageName())) return;
        lastApp = fg;

        JSONObject map = ProfileStore.loadAppProfiles(this);
        if (map.has(fg)) {
            String target = map.optString(fg, "");
            if (target.isEmpty()) return;
            if (!appOverrideActive) {
                preAppMode = cfg.mode;
                preAppEnabled = cfg.enabled;
                appOverrideActive = true;
            }
            if ("off".equals(target)) {
                cfg.enabled = 0;
            } else {
                cfg.enabled = 1;
                ProfileStore.applyPreset(cfg, target);
            }
            ProfileStore.save(this, cfg);
            DolbyEffectBridge.applyConfig(this, cfg);
            DolbyTileService.requestRefresh(this);
            updateNotification("Auto: " + (cfg.enabled == 1 ? ProfileStore.modeLabel(cfg.mode) : "Off"));
        } else if (appOverrideActive) {
            appOverrideActive = false;
            cfg.enabled = preAppEnabled;
            ProfileStore.applyPreset(cfg, preAppMode);
            ProfileStore.save(this, cfg);
            DolbyEffectBridge.applyConfig(this, cfg);
            DolbyTileService.requestRefresh(this);
            updateNotification("Restored: " + (cfg.enabled == 1 ? ProfileStore.modeLabel(cfg.mode) : "Off"));
        }
    }

    private void createChannel() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            NotificationChannel ch = new NotificationChannel(CH_ID, "Dolby Auto-Profiles", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Smart per-app and per-device Dolby Atmos profile switching");
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        } catch (Throwable ignored) {}
    }

    private Notification buildNotification(String text) {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CH_ID)
            .setSmallIcon(R.drawable.ic_dolby_tile)
            .setContentTitle("Dolby Atmos")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pi)
            .build();
    }

    private void updateNotification(String text) {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NOTIF_ID, buildNotification(text));
        } catch (Throwable ignored) {}
    }
}
