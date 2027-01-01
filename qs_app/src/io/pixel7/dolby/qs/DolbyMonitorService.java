package io.pixel7.dolby.qs;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.bluetooth.BluetoothA2dp;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.media.AudioPlaybackConfiguration;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;

import org.json.JSONObject;

import java.util.List;

/**
 * Always-On Keep-Alive, Route Memory, Auto-Enable, and Per-App Profile Service.
 * Keeps session-0 Dolby Atmos effects permanently locked (zero drop-outs on track change,
 * Bluetooth reconnect, calls, or app swipe-away) with notification quick actions.
 * Developer: PikaBhau
 */
public class DolbyMonitorService extends Service {
    private static final String CH_ID = "dolby_monitor";
    private static final int NOTIF_ID = 701;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private AudioManager audioManager;
    private UsageStatsManager usageStats;
    private PowerManager powerManager;
    private boolean receiversRegistered = false;

    private String lastRoute = "";
    private String lastApp = "";
    private boolean appOverrideActive = false;
    private String preAppMode = "dynamic";
    private int preAppEnabled = 1;
    private int tickCount = 0;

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

    private final AudioManager.AudioPlaybackCallback playbackCallback =
        new AudioManager.AudioPlaybackCallback() {
            @Override
            public void onPlaybackConfigChanged(List<AudioPlaybackConfiguration> configs) {
                ProfileStore.Config cfg = ProfileStore.load(DolbyMonitorService.this);
                if (cfg.enabled == 1 && cfg.keepAlive == 1) {
                    DolbyEffectBridge.ensureEnforced(DolbyMonitorService.this);
                }
            }
        };

    private final BroadcastReceiver routeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            handler.postDelayed(() -> {
                onRouteMaybeChanged();
                ProfileStore.Config cfg = ProfileStore.load(DolbyMonitorService.this);
                if (cfg.enabled == 1 && cfg.keepAlive == 1) {
                    DolbyEffectBridge.ensureEnforced(DolbyMonitorService.this);
                }
            }, 350);
        }
    };

    private final Runnable heartbeat = new Runnable() {
        @Override
        public void run() {
            ProfileStore.Config cfg = ProfileStore.load(DolbyMonitorService.this);
            boolean needAlive = (cfg.keepAlive == 1 && cfg.enabled == 1)
                || cfg.autoSwitch == 1 || cfg.deviceMemory == 1 || cfg.autoEnableHp == 1;
            if (!needAlive) {
                stopSelf();
                return;
            }
            tickCount++;
            boolean activeScreen = powerManager != null && powerManager.isInteractive();
            boolean playing = audioManager != null && audioManager.isMusicActive();

            // Always verify live AudioEffects when Dolby is ON and user is listening or screen is on
            if (cfg.enabled == 1 && cfg.keepAlive == 1 && (activeScreen || playing)) {
                DolbyEffectBridge.ensureEnforced(DolbyMonitorService.this);
            }
            // Check foreground app every 1.6s when Auto-Switch is ON and screen is interactive
            if (cfg.autoSwitch == 1 && activeScreen) {
                checkForegroundApp(cfg);
            }
            // Keep notification subtitle fresh every ~12s
            if (tickCount % 3 == 0) {
                updateNotification(buildStatusLine(cfg));
            }
            handler.postDelayed(this, cfg.autoSwitch == 1 ? 1600 : 4500);
        }
    };

    static void syncServiceState(Context ctx) {
        try {
            ProfileStore.Config cfg = ProfileStore.load(ctx);
            Intent i = new Intent(ctx, DolbyMonitorService.class);
            boolean needAlive = (cfg.keepAlive == 1 && cfg.enabled == 1)
                || cfg.autoSwitch == 1 || cfg.deviceMemory == 1 || cfg.autoEnableHp == 1;
            if (needAlive) {
                ctx.startForegroundService(i);
            } else {
                ctx.stopService(i);
            }
        } catch (Throwable ignored) {}
    }

    @Override
    public void onCreate() {
        super.onCreate();
        DolbyEffectBridge.initCrashGuard(this);
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        usageStats = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
        powerManager = (PowerManager) getSystemService(Context.POWER_SERVICE);
        createChannel();

        ProfileStore.Config cfg = ProfileStore.load(this);
        try {
            startForeground(NOTIF_ID, buildNotification(buildStatusLine(cfg)));
        } catch (Throwable ignored) {
            stopSelf();
            return;
        }

        lastRoute = ProfileStore.currentRouteKey(this);
        if (audioManager != null) {
            try { audioManager.registerAudioDeviceCallback(deviceCallback, handler); } catch (Throwable ignored) {}
            try { audioManager.registerAudioPlaybackCallback(playbackCallback, handler); } catch (Throwable ignored) {}
        }
        try {
            IntentFilter f = new IntentFilter();
            f.addAction(Intent.ACTION_HEADSET_PLUG);
            f.addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED);
            f.addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
            registerReceiver(routeReceiver, f);
            receiversRegistered = true;
        } catch (Throwable ignored) {}

        // Immediately enforce live DSP state on service startup
        DolbyEffectBridge.applyConfig(this, cfg);
        handler.postDelayed(heartbeat, 1500);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        ProfileStore.Config cfg = ProfileStore.load(this);
        DolbyEffectBridge.applyConfig(this, cfg);
        updateNotification(buildStatusLine(cfg));
        return START_STICKY;
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        // Keep Dolby Atmos alive even if user swipes the app away from Recents!
        try {
            ProfileStore.Config cfg = ProfileStore.load(this);
            if ((cfg.keepAlive == 1 && cfg.enabled == 1) || cfg.autoSwitch == 1 || cfg.deviceMemory == 1) {
                Intent restart = new Intent(this, DolbyMonitorService.class);
                PendingIntent pi = PendingIntent.getService(
                    this, 102, restart, PendingIntent.FLAG_ONE_SHOT | PendingIntent.FLAG_IMMUTABLE);
                AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
                if (am != null) {
                    am.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + 1200, pi);
                }
            }
        } catch (Throwable ignored) {}
        super.onTaskRemoved(rootIntent);
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(heartbeat);
        if (audioManager != null) {
            try { audioManager.unregisterAudioDeviceCallback(deviceCallback); } catch (Throwable ignored) {}
            try { audioManager.unregisterAudioPlaybackCallback(playbackCallback); } catch (Throwable ignored) {}
        }
        if (receiversRegistered) {
            try { unregisterReceiver(routeReceiver); } catch (Throwable ignored) {}
            receiversRegistered = false;
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private String buildStatusLine(ProfileStore.Config cfg) {
        String route = ProfileStore.routeDisplayName(ProfileStore.currentRouteKey(this));
        if (cfg.enabled != 1) return "Off · " + route;
        int locks = DolbyEffectBridge.getRelockCount();
        String base = ProfileStore.modeLabel(cfg.mode) + " · " + route;
        return locks > 0 ? (base + " · Guard " + locks + "x") : base;
    }

    private void onRouteMaybeChanged() {
        ProfileStore.Config cfg = ProfileStore.load(this);
        String now = ProfileStore.currentRouteKey(this);
        boolean routeChanged = !now.equals(lastRoute);
        lastRoute = now;

        // Auto-Enable on Headphones / Bluetooth / USB
        if (routeChanged && cfg.autoEnableHp == 1 && !"speaker".equals(now) && cfg.enabled == 0) {
            cfg.enabled = 1;
            ProfileStore.save(this, cfg);
            DolbyEffectBridge.applyConfig(this, cfg);
            DolbyTileService.requestRefresh(this);
            updateNotification(buildStatusLine(cfg));
            return;
        }

        if (routeChanged && cfg.deviceMemory == 1) {
            JSONObject map = ProfileStore.loadDeviceMemory(this);
            if (map.has(now)) {
                JSONObject saved = map.optJSONObject(now);
                if (saved != null) {
                    cfg.enabled = saved.optInt("enabled", cfg.enabled);
                    ProfileStore.applyPreset(cfg, saved.optString("mode", cfg.mode));
                    ProfileStore.save(this, cfg);
                    DolbyEffectBridge.applyConfig(this, cfg);
                    DolbyTileService.requestRefresh(this);
                    updateNotification(buildStatusLine(cfg));
                    return;
                }
            }
        }

        if (cfg.enabled == 1 && cfg.keepAlive == 1) {
            DolbyEffectBridge.ensureEnforced(this);
            updateNotification(buildStatusLine(cfg));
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
            updateNotification(buildStatusLine(cfg));
        } else if (appOverrideActive) {
            appOverrideActive = false;
            cfg.enabled = preAppEnabled;
            ProfileStore.applyPreset(cfg, preAppMode);
            ProfileStore.save(this, cfg);
            DolbyEffectBridge.applyConfig(this, cfg);
            DolbyTileService.requestRefresh(this);
            updateNotification(buildStatusLine(cfg));
        }
    }

    private void createChannel() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            NotificationChannel ch = new NotificationChannel(CH_ID, "Dolby Atmos Protection", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Keeps Dolby Atmos active in the background with instant quick actions");
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        } catch (Throwable ignored) {}
    }

    private Notification buildNotification(String text) {
        ProfileStore.Config cfg = ProfileStore.load(this);
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent piOpen = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE);

        Intent toggle = new Intent(DolbyReceiver.ACTION_TOGGLE).setPackage(getPackageName());
        PendingIntent piToggle = PendingIntent.getBroadcast(this, 1, toggle, PendingIntent.FLAG_IMMUTABLE);

        Intent next = new Intent(DolbyReceiver.ACTION_NEXT_MODE).setPackage(getPackageName());
        PendingIntent piNext = PendingIntent.getBroadcast(this, 2, next, PendingIntent.FLAG_IMMUTABLE);

        return new Notification.Builder(this, CH_ID)
            .setSmallIcon(R.drawable.ic_dolby_tile)
            .setContentTitle("Dolby Atmos")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(piOpen)
            .addAction(new Notification.Action.Builder(
                null, cfg.enabled == 1 ? "Turn Off" : "Turn On", piToggle).build())
            .addAction(new Notification.Action.Builder(
                null, "Next Mode", piNext).build())
            .build();
    }

    private void updateNotification(String text) {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NOTIF_ID, buildNotification(text));
        } catch (Throwable ignored) {}
    }
}
