package io.pixel7.dolby.qs;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/**
 * Instant Zero-Gap Quick Settings Tile for Dolby Atmos v6.0.0.
 * Uses Dual-Engine DolbyEffectBridge (< 5 ms, zero audio pause!).
 * Developer: PikaBhau
 */
public class DolbyTileService extends TileService {
    private final Handler main = new Handler(Looper.getMainLooper());

    static void requestRefresh(Context ctx) {
        try {
            requestListeningState(ctx, new ComponentName(ctx, DolbyTileService.class));
        } catch (Throwable ignored) {}
    }

    @Override
    public void onStartListening() {
        super.onStartListening();
        DolbyEffectBridge.initCrashGuard(this);
        ProfileStore.Config cfg = ProfileStore.load(this);
        applyTileState(cfg.enabled == 1, cfg.enabled == 1 ? ProfileStore.modeLabel(cfg.mode) : "Off");
    }

    @Override
    public void onClick() {
        super.onClick();
        DolbyEffectBridge.initCrashGuard(this);
        ProfileStore.Config cfg = ProfileStore.load(this);
        cfg.enabled = cfg.enabled == 1 ? 0 : 1;
        ProfileStore.save(this, cfg);
        if (cfg.deviceMemory == 1) {
            ProfileStore.rememberDevice(this, ProfileStore.currentRouteKey(this), cfg.enabled, cfg.mode);
        }

        // Instant zero-gap toggle (< 5 ms, NO audio pause, NO audioserver restart!)
        DolbyEffectBridge.applyConfig(this, cfg);
        DolbyMonitorService.syncServiceState(this);
        main.post(() -> applyTileState(cfg.enabled == 1,
            cfg.enabled == 1 ? ProfileStore.modeLabel(cfg.mode) : "Off"));

        ProfileStore.syncToModuleAsync(cfg);
    }

    private void applyTileState(boolean active, String subtitle) {
        try {
            Tile tile = getQsTile();
            if (tile == null) return;
            tile.setIcon(Icon.createWithResource(this, R.drawable.ic_dolby_tile));
            tile.setLabel("Dolby Atmos");
            tile.setState(active ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
            if (Build.VERSION.SDK_INT >= 29) {
                tile.setSubtitle(subtitle);
            }
            tile.updateTile();
        } catch (Throwable ignored) {}
    }
}
