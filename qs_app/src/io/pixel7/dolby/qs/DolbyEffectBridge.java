package io.pixel7.dolby.qs;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.audiofx.AudioEffect;
import android.media.audiofx.BassBoost;
import android.media.audiofx.Equalizer;
import android.media.audiofx.LoudnessEnhancer;
import android.media.audiofx.Virtualizer;
import android.util.Log;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Dual-Engine Zero-Gap DSP Controller with Always-On Control/Enable Listeners & Auto Re-Lock.
 * DSP Base: Motorola Edge 30 Ultra (eqs) DAX3_3.8.5.20_r1 (@ShadoV90 libswdap.so)
 * Developer: PikaBhau
 */
final class DolbyEffectBridge {
    private static final String TAG = "DolbyEffectBridge";

    static final UUID EFFECT_TYPE_NULL = UUID.fromString("ec7178ec-e5e1-4432-a3f4-4657e6795210");
    static final UUID EFFECT_TYPE_DAP  = UUID.fromString("9d4921da-8225-4f29-aefa-39537a04bcaa");

    static final int EFFECT_PARAM_ENABLE = 0;
    static final int EFFECT_PARAM_CPDP_VALUES = 5;
    static final int EFFECT_PARAM_PROFILE = 0xA000000;
    static final int EFFECT_PARAM_SET_PROFILE_PARAMETER = 0x1000000;

    static final int PARAM_HEADPHONE_VIRTUALIZER    = 101;
    static final int PARAM_SPEAKER_VIRTUALIZER      = 102;
    static final int PARAM_VOLUME_LEVELER_ENABLE    = 103;
    static final int PARAM_IEQ_PRESET               = 104;
    static final int PARAM_DIALOGUE_ENHANCER_ENABLE = 105;
    static final int PARAM_DIALOGUE_ENHANCER_AMOUNT = 108;
    static final int PARAM_GEQ_BAND_GAINS           = 110;
    static final int PARAM_BASS_ENHANCER_ENABLE     = 111;
    static final int PARAM_STEREO_WIDENING_AMOUNT   = 113;

    private static volatile boolean hiddenApiOpened = false;
    private static volatile boolean daxDisabledByGuard = false;
    private static volatile boolean daxActive = false;
    private static volatile boolean punchActive = false;
    private static volatile String lastError = "";
    private static volatile Context appCtx = null;
    private static volatile boolean reapplying = false;
    private static final AtomicInteger relockCount = new AtomicInteger(0);

    private static AudioEffect daxEffect = null;
    private static Method setParamMethod = null;

    // Layer 2: 100% public zero-gap Android AudioFX session-0 engine
    private static LoudnessEnhancer loudness = null;
    private static BassBoost bassBoost = null;
    private static Virtualizer virtualizer = null;
    private static Equalizer equalizer = null;

    private static final AudioEffect.OnControlStatusChangeListener CONTROL_LISTENER =
        (effect, hasControl) -> {
            if (!hasControl && !reapplying && appCtx != null) {
                ProfileStore.Config cfg = ProfileStore.load(appCtx);
                if (cfg.enabled == 1 && cfg.keepAlive == 1) {
                    relockCount.incrementAndGet();
                    reapplying = true;
                    try { applyConfig(appCtx, cfg); } finally { reapplying = false; }
                }
            }
        };

    private static final AudioEffect.OnEnableStatusChangeListener ENABLE_LISTENER =
        (effect, enabled) -> {
            if (!enabled && !reapplying && appCtx != null) {
                ProfileStore.Config cfg = ProfileStore.load(appCtx);
                if (cfg.enabled == 1 && cfg.keepAlive == 1) {
                    relockCount.incrementAndGet();
                    reapplying = true;
                    try { applyConfig(appCtx, cfg); } finally { reapplying = false; }
                }
            }
        };

    static void initCrashGuard(Context ctx) {
        if (ctx == null) return;
        appCtx = ctx.getApplicationContext();
        SharedPreferences p = ProfileStore.prefs(ctx);
        if (p.getBoolean("dax_probing", false)) {
            daxDisabledByGuard = true;
            lastError = "DAX3 native attach skipped after prior crash (using Live Punch Engine)";
            p.edit().putBoolean("dax_probing", false).putBoolean("dax_blocked", true).commit();
        } else if (p.getBoolean("dax_blocked", false)) {
            daxDisabledByGuard = true;
        }
    }

    static void resetCrashGuard(Context ctx) {
        daxDisabledByGuard = false;
        if (ctx != null) {
            appCtx = ctx.getApplicationContext();
            ProfileStore.prefs(ctx).edit().putBoolean("dax_probing", false).putBoolean("dax_blocked", false).apply();
        }
    }

    static int getRelockCount() {
        return relockCount.get();
    }

    private static void attachListeners(AudioEffect fx) {
        if (fx == null) return;
        try { fx.setControlStatusListener(CONTROL_LISTENER); } catch (Throwable ignored) {}
        try { fx.setEnableStatusListener(ENABLE_LISTENER); } catch (Throwable ignored) {}
    }

    private static synchronized void openHiddenApis() {
        if (hiddenApiOpened) return;
        try {
            Method forName = Class.class.getDeclaredMethod("forName", String.class);
            Method getDeclaredMethod = Class.class.getDeclaredMethod("getDeclaredMethod", String.class, Class[].class);
            Class<?> vmRuntimeClass = (Class<?>) forName.invoke(null, "dalvik.system.VMRuntime");
            Method getRuntime = (Method) getDeclaredMethod.invoke(vmRuntimeClass, "getRuntime", new Class<?>[0]);
            Method setExemptions = (Method) getDeclaredMethod.invoke(vmRuntimeClass, "setHiddenApiExemptions", new Class<?>[]{String[].class});
            Object vmRuntime = getRuntime.invoke(null);
            setExemptions.invoke(vmRuntime, (Object) new String[]{"L"});
            hiddenApiOpened = true;
        } catch (Throwable t) {
            lastError = "hiddenApi: " + t.getMessage();
            Log.w(TAG, lastError);
        }
    }

    static synchronized boolean ensureDaxAttached(Context ctx) {
        if (ctx != null) appCtx = ctx.getApplicationContext();
        if (daxDisabledByGuard) return false;
        if (daxEffect != null && setParamMethod != null) {
            try {
                if (daxEffect.hasControl()) {
                    daxActive = true;
                    return true;
                }
                daxEffect.release();
            } catch (Throwable ignored) {}
            daxEffect = null;
        }
        if (!isEffectRegistered()) {
            daxActive = false;
            lastError = "dap_mod not registered in AudioFlinger";
            return false;
        }
        openHiddenApis();
        SharedPreferences p = ctx != null ? ProfileStore.prefs(ctx) : null;
        if (p != null) p.edit().putBoolean("dax_probing", true).commit();
        try {
            Constructor<AudioEffect> ctor = AudioEffect.class.getDeclaredConstructor(
                UUID.class, UUID.class, int.class, int.class);
            ctor.setAccessible(true);
            daxEffect = ctor.newInstance(EFFECT_TYPE_NULL, EFFECT_TYPE_DAP, 0, 0);
            setParamMethod = AudioEffect.class.getDeclaredMethod("setParameter", int.class, byte[].class);
            setParamMethod.setAccessible(true);
            attachListeners(daxEffect);
            daxActive = true;
            lastError = "";
            if (p != null) p.edit().putBoolean("dax_probing", false).apply();
            return true;
        } catch (Throwable t) {
            daxEffect = null;
            daxActive = false;
            lastError = t.getClass().getSimpleName() + ": " + t.getMessage();
            if (p != null) p.edit().putBoolean("dax_probing", false).apply();
            return false;
        }
    }

    private static synchronized void ensurePunchAttached() {
        try {
            if (loudness != null && !loudness.hasControl()) {
                try { loudness.release(); } catch (Throwable ignored) {}
                loudness = null;
            }
            if (loudness == null) {
                loudness = new LoudnessEnhancer(0);
                attachListeners(loudness);
            }
        } catch (Throwable ignored) { loudness = null; }
        try {
            if (bassBoost != null && !bassBoost.hasControl()) {
                try { bassBoost.release(); } catch (Throwable ignored) {}
                bassBoost = null;
            }
            if (bassBoost == null) {
                bassBoost = new BassBoost(200, 0);
                attachListeners(bassBoost);
            }
        } catch (Throwable ignored) { bassBoost = null; }
        try {
            if (virtualizer != null && !virtualizer.hasControl()) {
                try { virtualizer.release(); } catch (Throwable ignored) {}
                virtualizer = null;
            }
            if (virtualizer == null) {
                virtualizer = new Virtualizer(200, 0);
                attachListeners(virtualizer);
            }
        } catch (Throwable ignored) { virtualizer = null; }
        try {
            if (equalizer != null && !equalizer.hasControl()) {
                try { equalizer.release(); } catch (Throwable ignored) {}
                equalizer = null;
            }
            if (equalizer == null) {
                equalizer = new Equalizer(200, 0);
                attachListeners(equalizer);
            }
        } catch (Throwable ignored) { equalizer = null; }
        punchActive = (loudness != null || bassBoost != null || virtualizer != null || equalizer != null);
    }

    /**
     * Lightweight heartbeat called by DolbyMonitorService & AudioPlaybackCallback.
     * Detects if Android / AudioFlinger dropped control or disabled any effect while ON,
     * and silently re-locks it in < 3 ms with zero audio gap.
     */
    static synchronized void ensureEnforced(Context ctx) {
        if (ctx != null) appCtx = ctx.getApplicationContext();
        ProfileStore.Config cfg = ctx != null ? ProfileStore.load(ctx) : null;
        if (cfg == null || cfg.enabled != 1 || "original".equals(cfg.soundEngine)) return;

        boolean dropped = false;
        try {
            if (!daxDisabledByGuard && isEffectRegistered()) {
                if (daxEffect == null || !daxEffect.hasControl() || !daxEffect.getEnabled()) dropped = true;
            }
        } catch (Throwable t) { dropped = true; }
        try {
            if (loudness == null || !loudness.hasControl()) dropped = true;
            else if (!"flat".equals(cfg.mode) && cfg.calibBoost > 0 && !loudness.getEnabled()) dropped = true;
        } catch (Throwable t) { dropped = true; }
        try {
            if (equalizer == null || !equalizer.hasControl()) dropped = true;
            else if (!"flat".equals(cfg.mode) && !equalizer.getEnabled()) dropped = true;
        } catch (Throwable t) { dropped = true; }
        try {
            if (cfg.bassEnable && cfg.bassBoost > 0) {
                if (bassBoost == null || !bassBoost.hasControl() || !bassBoost.getEnabled()) dropped = true;
            }
        } catch (Throwable t) { dropped = true; }
        try {
            if (cfg.virtEnable && cfg.stereoWiden > 0) {
                if (virtualizer == null || !virtualizer.hasControl() || !virtualizer.getEnabled()) dropped = true;
            }
        } catch (Throwable t) { dropped = true; }

        if (dropped) {
            relockCount.incrementAndGet();
            applyConfig(ctx, cfg);
        }
    }

    static boolean isActive() { return daxActive || punchActive; }
    static boolean isDaxActive() { return daxActive && daxEffect != null; }
    static boolean isPunchActive() { return punchActive; }
    static String getLastError() { return lastError == null ? "" : lastError; }

    static String engineLabel() {
        if (daxActive && punchActive) return "DAX3 + Punch";
        if (daxActive) return "DAX3 3.8.5";
        if (punchActive) return "Live Punch";
        return "Standby";
    }

    static boolean isEffectRegistered() {
        try {
            AudioEffect.Descriptor[] list = AudioEffect.queryEffects();
            if (list == null) return false;
            for (AudioEffect.Descriptor d : list) {
                if (EFFECT_TYPE_DAP.equals(d.uuid) || EFFECT_TYPE_DAP.equals(d.type)) return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }

    private static synchronized int sendRaw(byte[] data) {
        if (daxEffect == null || setParamMethod == null) return -1;
        try {
            Object res = setParamMethod.invoke(daxEffect, EFFECT_PARAM_CPDP_VALUES, data);
            return (res instanceof Integer) ? (Integer) res : 0;
        } catch (Throwable t) {
            lastError = "setParam: " + t.getMessage();
            daxActive = false;
            try { daxEffect.release(); } catch (Throwable ignored) {}
            daxEffect = null;
            return -1;
        }
    }

    private static int setIntParam(int param, int value) {
        ByteBuffer buf = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN);
        buf.putInt(param);
        buf.putInt(1);
        buf.putInt(value);
        return sendRaw(buf.array());
    }

    private static int setDapParam(int profile, int paramId, int... values) {
        int len = values.length;
        ByteBuffer buf = ByteBuffer.allocate((4 + len) * 4).order(ByteOrder.LITTLE_ENDIAN);
        buf.putInt(EFFECT_PARAM_SET_PROFILE_PARAMETER);
        buf.putInt(len + 1);
        buf.putInt(profile);
        buf.putInt(paramId);
        for (int v : values) buf.putInt(v);
        return sendRaw(buf.array());
    }

    private static void applyPunchLayer(ProfileStore.Config cfg) {
        ensurePunchAttached();
        boolean isOrig = "original".equals(cfg.soundEngine);
        boolean isHyper = "hypersound".equals(cfg.soundEngine);
        boolean on = cfg.enabled == 1 && !isOrig;
        String mode = ProfileStore.normMode(cfg.mode);

        int gainMb = 0, bassStr = 0, virtStr = 0;
        if (on && !"flat".equals(mode)) {
            gainMb = Math.max(0, Math.min(800, Math.round(cfg.calibBoost * 8.5f)));
            if (cfg.volLevEnable && cfg.volLevAmt > 0) {
                gainMb += (cfg.volLevAmt - 4) * 28;
            }
            if ("night".equals(mode)) gainMb = 380;
            else if ("work".equals(mode)) gainMb = 320;
            else if ("movie".equals(mode)) gainMb = Math.max(gainMb, 540);
            else if ("bass".equals(mode)) gainMb = Math.max(gainMb, 520);
            else if ("game".equals(mode)) gainMb = Math.max(gainMb, 480);
            else if ("music".equals(mode)) gainMb = Math.max(gainMb, 440);
            else if ("concert".equals(mode)) gainMb = Math.max(gainMb, 480);
            else if ("mood".equals(mode)) gainMb = Math.max(gainMb, 460);

            // Samsung UHQ Upscaler clean headroom lift
            if ("bit".equals(cfg.uhqMode)) gainMb += 25;
            else if ("bit_bw".equals(cfg.uhqMode)) gainMb += 45;

            // Samsung Loudness Normalization keeps dynamics even & balanced
            if (cfg.loudnessNorm) gainMb = Math.round((gainMb + 380) * 0.5f);

            // Xiaomi HyperSound keeps crisp natural clarity instead of heavy compression
            if (isHyper) gainMb = Math.round(gainMb * 0.92f);

            gainMb = Math.max(120, Math.min(760, gainMb));
            if (cfg.safeHeadroom == 1 && gainMb > 420) gainMb = 420;

            if (cfg.bassEnable && !cfg.boostDialogue) {
                bassStr = Math.max(0, Math.min(1000, Math.round(cfg.bassBoost * 2.55f)));
                if ("bass".equals(mode)) bassStr = 960;
                else if ("movie".equals(mode)) bassStr = Math.max(bassStr, 720);
                else if ("music".equals(mode)) bassStr = Math.max(bassStr, 620);
                else if ("mood".equals(mode)) bassStr = Math.max(bassStr, 660);
                if (isHyper) bassStr = Math.max(240, Math.round(bassStr * 0.85f));
            }
            if (cfg.virtEnable) {
                virtStr = Math.max(0, Math.min(1000, Math.round(cfg.stereoWiden * 6.0f)));
                if ("360".equals(cfg.spatialMode) || "concert".equals(mode)) virtStr = 960;
                else if ("theater".equals(cfg.spatialMode)) virtStr = Math.max(virtStr, 880);
                else if ("wide".equals(cfg.spatialMode)) virtStr = Math.max(virtStr, 740);
                else if ("game".equals(mode)) virtStr = Math.max(virtStr, 920);
                if (isHyper) virtStr = Math.min(1000, Math.max(virtStr, 760));
                if ("bit_bw".equals(cfg.uhqMode)) virtStr = Math.min(1000, virtStr + 80);
                if ("over_ear".equals(cfg.earphoneMatch)) virtStr = Math.min(1000, virtStr + 90);
            }
        }

        try {
            if (loudness != null) {
                loudness.setTargetGain(gainMb);
                loudness.setEnabled(on && gainMb > 0);
            }
        } catch (Throwable ignored) {}
        try {
            if (bassBoost != null) {
                if (bassBoost.getStrengthSupported()) bassBoost.setStrength((short) bassStr);
                bassBoost.setEnabled(on && bassStr > 0);
            }
        } catch (Throwable ignored) {}
        try {
            if (virtualizer != null) {
                if (virtualizer.getStrengthSupported()) virtualizer.setStrength((short) virtStr);
                virtualizer.setEnabled(on && virtStr > 0);
            }
        } catch (Throwable ignored) {}
        try {
            if (equalizer != null) {
                int[] eff = ProfileStore.effectiveGeqCurve(cfg);
                if (on && eff.length == 20) {
                    short bands = equalizer.getNumberOfBands();
                    short[] range = equalizer.getBandLevelRange();
                    short minMb = range != null && range.length > 0 ? range[0] : -1500;
                    short maxMb = range != null && range.length > 1 ? range[1] : 1500;
                    for (short b = 0; b < bands; b++) {
                        int idx = Math.min(19, Math.round((b / Math.max(1f, (float) (bands - 1))) * 19f));
                        int mb = Math.round((eff[idx] / 16f) * 100f);
                        equalizer.setBandLevel(b, (short) Math.max(minMb, Math.min(maxMb, mb)));
                    }
                    boolean hasComp = !"off".equals(cfg.adaptSound) || !"off".equals(cfg.uhqMode) || cfg.boostDialogue || !"standard".equals(cfg.earphoneMatch) || isHyper;
                    equalizer.setEnabled(!"flat".equals(mode) || hasComp);
                } else {
                    equalizer.setEnabled(false);
                }
            }
        } catch (Throwable ignored) {}
    }

    static synchronized boolean applyConfig(Context ctx, ProfileStore.Config cfg) {
        if (ctx != null) appCtx = ctx.getApplicationContext();
        boolean isOrig = "original".equals(cfg.soundEngine);
        boolean on = cfg.enabled == 1 && !isOrig;
        boolean okDax = false;
        reapplying = true;
        try {
            if (ensureDaxAttached(ctx)) {
                try {
                    int profile = ProfileStore.profileIdForMode(cfg.mode);
                    if (on) {
                        int[] eff = ProfileStore.effectiveGeqCurve(cfg);
                        int dlgEn = (cfg.dialogEnable || cfg.boostDialogue) ? 1 : 0;
                        int dlgAmt = cfg.boostDialogue ? Math.max(cfg.dialogAmt, 14) : cfg.dialogAmt;
                        int vlEn = (cfg.volLevEnable || cfg.loudnessNorm) ? 1 : 0;
                        int widen = cfg.stereoWiden;
                        if ("hypersound".equals(cfg.soundEngine)) widen = Math.min(160, widen + 20);
                        if ("bit_bw".equals(cfg.uhqMode)) widen = Math.min(160, widen + 16);
                        if ("over_ear".equals(cfg.earphoneMatch)) widen = Math.min(160, widen + 12);

                        setIntParam(EFFECT_PARAM_PROFILE, profile);
                        setDapParam(profile, PARAM_BASS_ENHANCER_ENABLE, (cfg.bassEnable && !cfg.boostDialogue) ? 1 : 0);
                        setDapParam(profile, PARAM_HEADPHONE_VIRTUALIZER, cfg.virtEnable ? 1 : 0);
                        setDapParam(profile, PARAM_SPEAKER_VIRTUALIZER, cfg.virtEnable ? 1 : 0);
                        setDapParam(profile, PARAM_VOLUME_LEVELER_ENABLE, vlEn);
                        setDapParam(profile, PARAM_DIALOGUE_ENHANCER_ENABLE, dlgEn);
                        setDapParam(profile, PARAM_DIALOGUE_ENHANCER_AMOUNT, dlgAmt);
                        setDapParam(profile, PARAM_STEREO_WIDENING_AMOUNT, widen);
                        setDapParam(profile, PARAM_IEQ_PRESET, "hypersound".equals(cfg.soundEngine) ? 1 : cfg.ieqPreset);
                        setDapParam(profile, PARAM_GEQ_BAND_GAINS, eff);
                        setIntParam(EFFECT_PARAM_ENABLE, 1);
                        daxEffect.setEnabled(true);
                    } else {
                        setIntParam(EFFECT_PARAM_ENABLE, 0);
                        daxEffect.setEnabled(false);
                    }
                    okDax = true;
                } catch (Throwable t) {
                    lastError = "applyDax: " + t.getMessage();
                    daxActive = false;
                }
            }
            applyPunchLayer(cfg);
        } finally {
            reapplying = false;
        }
        return okDax || punchActive;
    }

    static synchronized boolean applyConfig(ProfileStore.Config cfg) {
        return applyConfig(appCtx, cfg);
    }
}
