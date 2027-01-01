package io.pixel7.dolby.qs;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Receives gapless apply/toggle/set_mode broadcasts from dolby_ctl.sh (KernelSU Next WebUI).
 * Developer: PikaBhau
 */
public class DolbyReceiver extends BroadcastReceiver {
    public static final String ACTION_APPLY = "io.pixel7.dolby.qs.ACTION_APPLY";
    public static final String ACTION_TOGGLE = "io.pixel7.dolby.qs.ACTION_TOGGLE";
    public static final String ACTION_SET_MODE = "io.pixel7.dolby.qs.ACTION_SET_MODE";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        DolbyEffectBridge.initCrashGuard(context);
        String act = intent.getAction();
        ProfileStore.Config cfg = ProfileStore.load(context);

        if (ACTION_TOGGLE.equals(act)) {
            cfg.enabled = cfg.enabled == 1 ? 0 : 1;
        } else if (ACTION_SET_MODE.equals(act)) {
            String m = intent.getStringExtra("mode");
            if (m != null) {
                ProfileStore.applyPreset(cfg, m);
                cfg.enabled = 1;
            }
        } else if (ACTION_APPLY.equals(act)) {
            if (intent.hasExtra("enabled")) cfg.enabled = intent.getIntExtra("enabled", cfg.enabled);
            if (intent.hasExtra("mode")) cfg.mode = ProfileStore.normMode(intent.getStringExtra("mode"));
            if (intent.hasExtra("bass_enable")) cfg.bassEnable = intent.getBooleanExtra("bass_enable", cfg.bassEnable);
            if (intent.hasExtra("virt_enable")) cfg.virtEnable = intent.getBooleanExtra("virt_enable", cfg.virtEnable);
            if (intent.hasExtra("vol_lev_enable")) cfg.volLevEnable = intent.getBooleanExtra("vol_lev_enable", cfg.volLevEnable);
            if (intent.hasExtra("dialog_enable")) cfg.dialogEnable = intent.getBooleanExtra("dialog_enable", cfg.dialogEnable);
            if (intent.hasExtra("dialog_amt")) cfg.dialogAmt = intent.getIntExtra("dialog_amt", cfg.dialogAmt);
            if (intent.hasExtra("stereo_widen")) cfg.stereoWiden = intent.getIntExtra("stereo_widen", cfg.stereoWiden);
            if (intent.hasExtra("ieq_preset")) cfg.ieqPreset = intent.getIntExtra("ieq_preset", cfg.ieqPreset);
            if (intent.hasExtra("geq_curve")) {
                cfg.geqCurve = ProfileStore.parseIntArray(intent.getStringExtra("geq_curve"));
            }
            if (intent.hasExtra("auto_switch")) cfg.autoSwitch = intent.getBooleanExtra("auto_switch", cfg.autoSwitch == 1) ? 1 : 0;
            if (intent.hasExtra("device_memory")) cfg.deviceMemory = intent.getBooleanExtra("device_memory", cfg.deviceMemory == 1) ? 1 : 0;
        } else {
            return;
        }

        ProfileStore.save(context, cfg);
        if (cfg.deviceMemory == 1) {
            ProfileStore.rememberDevice(context, ProfileStore.currentRouteKey(context), cfg.enabled, cfg.mode);
        }
        DolbyEffectBridge.applyConfig(context, cfg);
        DolbyTileService.requestRefresh(context);
        DolbyMonitorService.syncServiceState(context);
    }
}
