package io.pixel7.dolby.qs;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Shared state, presets, Per-App Audio Profiles, Per-Device Audio Memory, and Always-On settings.
 * Developer: PikaBhau
 */
final class ProfileStore {
    private static final String PREFS = "dolby_pixel7_v5";
    private static final ExecutorService DISK_EXEC = Executors.newSingleThreadExecutor();

    static final String[] CYCLE_MODES = new String[]{
        "dynamic", "movie", "music", "game", "work", "casual", "mood", "bass", "concert", "night"
    };

    static final class Config {
        int enabled = 1;
        String mode = "dynamic";
        String endpoint = "both";
        boolean bassEnable = true;
        int bassBoost = 256;
        int bassCutoff = 180;
        boolean virtualBass = true;
        boolean virtEnable = true;
        int surroundBoost = 72;
        int stereoWiden = 96;
        String spatialMode = "standard"; // off | standard | wide | theater | 360
        boolean reverbSupp = false;
        boolean dialogEnable = true;
        int dialogAmt = 7;
        boolean volLevEnable = true;
        int volLevAmt = 6;
        int calibBoost = 48;
        int ieqPreset = 2;
        int ieqAmt = 10;
        int[] geqCurve = new int[]{104,96,80,48,16,-8,-8,16,40,64,72,64,56,64,80,96,104,96,80,56};
        int autoSwitch = 0;
        int deviceMemory = 0;
        int autoEnableHp = 0;
        int keepAlive = 1;
        int liveReload = 0;
        int safeHeadroom = 1;
        // v9.1.0 Flagship Fusion (Samsung S26 Ultra + Xiaomi 18 Pro Max)
        String soundEngine = "dolby";        // dolby | hypersound | original
        String adaptSound = "off";           // off | u30 | 30_60 | o60 | soft | clear
        String uhqMode = "off";              // off | bit | bit_bw
        boolean boostDialogue = false;
        boolean loudnessNorm = false;
        String earphoneMatch = "standard";   // standard | in_ear | over_ear | tws
        int lrBalance = 0;                   // -10 .. +10

        JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("enabled", enabled);
                o.put("mode", mode);
                o.put("modeLabel", modeLabel(mode));
                o.put("profileId", profileIdForMode(mode));
                o.put("endpoint", endpoint);
                o.put("bassEnable", bassEnable);
                o.put("bassBoost", bassBoost);
                o.put("bassCutoff", bassCutoff);
                o.put("virtualBass", virtualBass);
                o.put("virtEnable", virtEnable);
                o.put("surroundBoost", surroundBoost);
                o.put("stereoWiden", stereoWiden);
                o.put("spatialMode", spatialMode);
                o.put("reverbSupp", reverbSupp);
                o.put("dialogEnable", dialogEnable);
                o.put("dialogAmt", dialogAmt);
                o.put("volLevEnable", volLevEnable);
                o.put("volLevAmt", volLevAmt);
                o.put("calibBoost", calibBoost);
                o.put("ieqPreset", ieqPreset);
                o.put("ieqAmt", ieqAmt);
                o.put("geqCurve", joinIntArray(geqCurve));
                o.put("autoSwitch", autoSwitch);
                o.put("deviceMemory", deviceMemory);
                o.put("autoEnableHp", autoEnableHp);
                o.put("keepAlive", keepAlive);
                o.put("liveReload", liveReload);
                o.put("safeHeadroom", safeHeadroom);
                o.put("soundEngine", soundEngine);
                o.put("adaptSound", adaptSound);
                o.put("uhqMode", uhqMode);
                o.put("boostDialogue", boostDialogue);
                o.put("loudnessNorm", loudnessNorm);
                o.put("earphoneMatch", earphoneMatch);
                o.put("lrBalance", lrBalance);
            } catch (Throwable ignored) {}
            return o;
        }
    }

    static String nextMode(String cur) {
        String m = normMode(cur);
        for (int i = 0; i < CYCLE_MODES.length; i++) {
            if (CYCLE_MODES[i].equals(m)) {
                return CYCLE_MODES[(i + 1) % CYCLE_MODES.length];
            }
        }
        return "dynamic";
    }

    static String normMode(String m) {
        if (m == null) return "dynamic";
        switch (m) {
            case "cinema":
            case "movie": return "movie";
            case "voice":
            case "work": return "work";
            case "dynamic":
            case "music":
            case "game":
            case "casual":
            case "mood":
            case "bass":
            case "concert":
            case "night":
            case "flat":
            case "custom": return m;
            default: return "dynamic";
        }
    }

    static String modeLabel(String id) {
        switch (normMode(id)) {
            case "movie":   return "Movie/Video";
            case "music":   return "Music";
            case "game":    return "Game";
            case "work":    return "Work";
            case "casual":  return "Casual";
            case "mood":    return "Mood";
            case "bass":    return "Bass Extreme";
            case "concert": return "Concert Hall";
            case "night":   return "Night Mode";
            case "flat":    return "Studio Flat";
            case "custom":  return "Custom";
            default:        return "Dynamic";
        }
    }

    static int profileIdForMode(String id) {
        switch (normMode(id)) {
            case "dynamic": return 0;
            case "movie":   return 1;
            case "music":   return 2;
            case "game":    return 8;
            case "work":    return 9;
            default:        return 3;
        }
    }

    static void applySpatialMode(Config c, String sp) {
        if (sp == null) return;
        c.spatialMode = sp;
        switch (sp) {
            case "off":
                c.virtEnable = false; c.surroundBoost = 0; c.stereoWiden = 0; break;
            case "wide":
                c.virtEnable = true; c.surroundBoost = 80; c.stereoWiden = 128; break;
            case "theater":
                c.virtEnable = true; c.surroundBoost = 96; c.stereoWiden = 148; break;
            case "360":
                c.virtEnable = true; c.surroundBoost = 96; c.stereoWiden = 160; break;
            default: // standard
                c.spatialMode = "standard";
                c.virtEnable = true; c.surroundBoost = 64; c.stereoWiden = 92; break;
        }
    }

    static void applyPreset(Config c, String modeId) {
        String m = normMode(modeId);
        c.mode = m;
        switch (m) {
            case "movie":
                c.bassEnable = true; c.bassBoost = 304; c.bassCutoff = 200; c.virtualBass = true;
                c.virtEnable = true; c.surroundBoost = 96; c.stereoWiden = 128; c.spatialMode = "theater";
                c.reverbSupp = false; c.dialogEnable = true; c.dialogAmt = 14;
                c.volLevEnable = true; c.volLevAmt = 7; c.calibBoost = 56;
                c.ieqPreset = 1; c.ieqAmt = 12;
                c.geqCurve = new int[]{144,136,112,72,24,-16,-32,-24,16,56,96,112,96,64,56,72,96,104,88,64};
                break;
            case "music":
                c.bassEnable = true; c.bassBoost = 272; c.bassCutoff = 160; c.virtualBass = true;
                c.virtEnable = true; c.surroundBoost = 64; c.stereoWiden = 108; c.spatialMode = "wide";
                c.reverbSupp = true; c.dialogEnable = false; c.dialogAmt = 0;
                c.volLevEnable = true; c.volLevAmt = 4; c.calibBoost = 48;
                c.ieqPreset = 3; c.ieqAmt = 11;
                c.geqCurve = new int[]{128,112,96,64,24,-16,-24,-8,16,40,56,64,72,88,96,104,112,104,88,64};
                break;
            case "game":
                c.bassEnable = true; c.bassBoost = 144; c.bassCutoff = 140; c.virtualBass = false;
                c.virtEnable = true; c.surroundBoost = 96; c.stereoWiden = 144; c.spatialMode = "360";
                c.reverbSupp = true; c.dialogEnable = true; c.dialogAmt = 12;
                c.volLevEnable = true; c.volLevAmt = 8; c.calibBoost = 52;
                c.ieqPreset = 1; c.ieqAmt = 12;
                c.geqCurve = new int[]{-40,-32,-16,8,24,40,64,88,112,136,152,144,128,112,96,80,64,48,32,16};
                break;
            case "work":
                c.bassEnable = false; c.bassBoost = 0; c.bassCutoff = 100; c.virtualBass = false;
                c.virtEnable = false; c.surroundBoost = 0; c.stereoWiden = 0; c.spatialMode = "off";
                c.reverbSupp = true; c.dialogEnable = true; c.dialogAmt = 16;
                c.volLevEnable = true; c.volLevAmt = 9; c.calibBoost = 44;
                c.ieqPreset = 1; c.ieqAmt = 10;
                c.geqCurve = new int[]{-144,-128,-96,-56,-16,32,80,120,152,152,144,128,96,56,16,-16,-48,-64,-80,-80};
                break;
            case "casual":
                c.bassEnable = true; c.bassBoost = 192; c.bassCutoff = 160; c.virtualBass = true;
                c.virtEnable = true; c.surroundBoost = 48; c.stereoWiden = 64; c.spatialMode = "standard";
                c.reverbSupp = false; c.dialogEnable = true; c.dialogAmt = 6;
                c.volLevEnable = true; c.volLevAmt = 5; c.calibBoost = 36;
                c.ieqPreset = 2; c.ieqAmt = 8;
                c.geqCurve = new int[]{72,64,56,36,16,0,0,16,32,48,48,40,32,32,40,48,48,40,28,16};
                break;
            case "mood":
                c.bassEnable = true; c.bassBoost = 288; c.bassCutoff = 180; c.virtualBass = true;
                c.virtEnable = true; c.surroundBoost = 92; c.stereoWiden = 152; c.spatialMode = "theater";
                c.reverbSupp = false; c.dialogEnable = false; c.dialogAmt = 0;
                c.volLevEnable = true; c.volLevAmt = 5; c.calibBoost = 48;
                c.ieqPreset = 3; c.ieqAmt = 12;
                c.geqCurve = new int[]{128,120,104,72,40,16,0,8,24,40,48,36,28,40,64,80,96,88,72,48};
                break;
            case "bass":
                c.bassEnable = true; c.bassBoost = 368; c.bassCutoff = 220; c.virtualBass = true;
                c.virtEnable = true; c.surroundBoost = 56; c.stereoWiden = 84; c.spatialMode = "standard";
                c.reverbSupp = false; c.dialogEnable = false; c.dialogAmt = 0;
                c.volLevEnable = true; c.volLevAmt = 4; c.calibBoost = 56;
                c.ieqPreset = 3; c.ieqAmt = 12;
                c.geqCurve = new int[]{192,184,168,144,112,64,24,-16,-24,-16,8,24,40,48,40,32,40,48,32,16};
                break;
            case "concert":
                c.bassEnable = true; c.bassBoost = 240; c.bassCutoff = 180; c.virtualBass = true;
                c.virtEnable = true; c.surroundBoost = 96; c.stereoWiden = 160; c.spatialMode = "360";
                c.reverbSupp = false; c.dialogEnable = false; c.dialogAmt = 0;
                c.volLevEnable = true; c.volLevAmt = 4; c.calibBoost = 48;
                c.ieqPreset = 3; c.ieqAmt = 11;
                c.geqCurve = new int[]{112,104,88,64,40,16,8,24,48,64,64,48,40,56,80,96,112,104,88,64};
                break;
            case "night":
                c.bassEnable = false; c.bassBoost = 64; c.bassCutoff = 120; c.virtualBass = false;
                c.virtEnable = true; c.surroundBoost = 32; c.stereoWiden = 48; c.spatialMode = "standard";
                c.reverbSupp = true; c.dialogEnable = true; c.dialogAmt = 14;
                c.volLevEnable = true; c.volLevAmt = 10; c.calibBoost = 40;
                c.ieqPreset = 2; c.ieqAmt = 9;
                c.geqCurve = new int[]{-96,-80,-56,-24,0,16,40,64,88,96,88,72,56,40,16,-8,-24,-40,-48,-56};
                break;
            case "flat":
                c.bassEnable = false; c.bassBoost = 0; c.bassCutoff = 120; c.virtualBass = false;
                c.virtEnable = false; c.surroundBoost = 0; c.stereoWiden = 0; c.spatialMode = "off";
                c.reverbSupp = false; c.dialogEnable = false; c.dialogAmt = 0;
                c.volLevEnable = false; c.volLevAmt = 0; c.calibBoost = 0;
                c.ieqPreset = 2; c.ieqAmt = 0;
                c.geqCurve = new int[20];
                break;
            default: // dynamic
                c.mode = "dynamic";
                c.bassEnable = true; c.bassBoost = 256; c.bassCutoff = 180; c.virtualBass = true;
                c.virtEnable = true; c.surroundBoost = 72; c.stereoWiden = 96; c.spatialMode = "standard";
                c.reverbSupp = false; c.dialogEnable = true; c.dialogAmt = 7;
                c.volLevEnable = true; c.volLevAmt = 6; c.calibBoost = 48;
                c.ieqPreset = 2; c.ieqAmt = 10;
                c.geqCurve = new int[]{104,96,80,48,16,-8,-8,16,40,64,72,64,56,64,80,96,104,96,80,56};
                break;
        }
    }

    static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static Config load(Context ctx) {
        SharedPreferences p = prefs(ctx);
        Config c = new Config();
        c.enabled = p.getInt("enabled", 1);
        c.mode = normMode(p.getString("mode", "dynamic"));
        c.endpoint = p.getString("endpoint", "both");
        c.bassEnable = p.getBoolean("bassEnable", true);
        c.bassBoost = p.getInt("bassBoost", 256);
        c.bassCutoff = p.getInt("bassCutoff", 180);
        c.virtualBass = p.getBoolean("virtualBass", true);
        c.virtEnable = p.getBoolean("virtEnable", true);
        c.surroundBoost = p.getInt("surroundBoost", 72);
        c.stereoWiden = p.getInt("stereoWiden", 96);
        c.spatialMode = p.getString("spatialMode", "standard");
        c.reverbSupp = p.getBoolean("reverbSupp", false);
        c.dialogEnable = p.getBoolean("dialogEnable", true);
        c.dialogAmt = p.getInt("dialogAmt", 7);
        c.volLevEnable = p.getBoolean("volLevEnable", true);
        c.volLevAmt = p.getInt("volLevAmt", 6);
        c.calibBoost = p.getInt("calibBoost", 48);
        c.ieqPreset = p.getInt("ieqPreset", 2);
        c.ieqAmt = p.getInt("ieqAmt", 10);
        c.geqCurve = parseIntArray(p.getString("geqCurve", joinIntArray(c.geqCurve)));
        c.autoSwitch = p.getInt("autoSwitch", 0);
        c.deviceMemory = p.getInt("deviceMemory", 0);
        c.autoEnableHp = p.getInt("autoEnableHp", 0);
        c.keepAlive = p.getInt("keepAlive", 1);
        c.liveReload = p.getInt("liveReload", 0);
        c.safeHeadroom = p.getInt("safeHeadroom", 1);
        c.soundEngine = p.getString("soundEngine", "dolby");
        c.adaptSound = p.getString("adaptSound", "off");
        c.uhqMode = p.getString("uhqMode", "off");
        c.boostDialogue = p.getBoolean("boostDialogue", false);
        c.loudnessNorm = p.getBoolean("loudnessNorm", false);
        c.earphoneMatch = p.getString("earphoneMatch", "standard");
        c.lrBalance = p.getInt("lrBalance", 0);
        return c;
    }

    static void save(Context ctx, Config c) {
        prefs(ctx).edit()
            .putInt("enabled", c.enabled)
            .putString("mode", c.mode)
            .putString("endpoint", c.endpoint)
            .putBoolean("bassEnable", c.bassEnable)
            .putInt("bassBoost", c.bassBoost)
            .putInt("bassCutoff", c.bassCutoff)
            .putBoolean("virtualBass", c.virtualBass)
            .putBoolean("virtEnable", c.virtEnable)
            .putInt("surroundBoost", c.surroundBoost)
            .putInt("stereoWiden", c.stereoWiden)
            .putString("spatialMode", c.spatialMode)
            .putBoolean("reverbSupp", c.reverbSupp)
            .putBoolean("dialogEnable", c.dialogEnable)
            .putInt("dialogAmt", c.dialogAmt)
            .putBoolean("volLevEnable", c.volLevEnable)
            .putInt("volLevAmt", c.volLevAmt)
            .putInt("calibBoost", c.calibBoost)
            .putInt("ieqPreset", c.ieqPreset)
            .putInt("ieqAmt", c.ieqAmt)
            .putString("geqCurve", joinIntArray(c.geqCurve))
            .putInt("autoSwitch", c.autoSwitch)
            .putInt("deviceMemory", c.deviceMemory)
            .putInt("autoEnableHp", c.autoEnableHp)
            .putInt("keepAlive", c.keepAlive)
            .putInt("liveReload", c.liveReload)
            .putInt("safeHeadroom", c.safeHeadroom)
            .putString("soundEngine", c.soundEngine)
            .putString("adaptSound", c.adaptSound)
            .putString("uhqMode", c.uhqMode)
            .putBoolean("boostDialogue", c.boostDialogue)
            .putBoolean("loudnessNorm", c.loudnessNorm)
            .putString("earphoneMatch", c.earphoneMatch)
            .putInt("lrBalance", c.lrBalance)
            .apply();
    }

    /**
     * Builds the final 20-band GEQ curve by layering Samsung S26 Ultra (Adapt Sound,
     * UHQ Upscaler, Boost Dialogue) and Xiaomi 18 Pro Max (HyperSound, Earphone Match)
     * compensation curves on top of the active preset/custom EQ.
     */
    static int[] effectiveGeqCurve(Config c) {
        int[] out = new int[20];
        if (c == null || "original".equals(c.soundEngine)) return out;
        if (c.geqCurve != null) {
            for (int i = 0; i < 20 && i < c.geqCurve.length; i++) out[i] = c.geqCurve[i];
        }
        // Xiaomi HyperSound style: crisp wide natural Hi-Fi sheen, clean low-mids
        if ("hypersound".equals(c.soundEngine)) {
            int[] hs = {16,12,8,0,-8,-12,-8,0,8,16,20,16,12,16,24,28,32,28,20,16};
            for (int i = 0; i < 20; i++) out[i] += hs[i];
        }
        // Samsung Adapt Sound hearing-age / ear profile compensation
        if ("u30".equals(c.adaptSound)) {
            int[] d = {0,0,0,0,0,0,0,0,0,0,0,4,8,10,12,14,16,18,16,12};
            for (int i = 0; i < 20; i++) out[i] += d[i];
        } else if ("30_60".equals(c.adaptSound)) {
            int[] d = {-4,0,0,0,0,0,4,8,12,16,20,24,26,28,30,32,28,24,18,12};
            for (int i = 0; i < 20; i++) out[i] += d[i];
        } else if ("o60".equals(c.adaptSound)) {
            int[] d = {-12,-8,-4,0,4,8,16,24,32,40,46,48,50,52,48,44,40,32,24,16};
            for (int i = 0; i < 20; i++) out[i] += d[i];
        } else if ("soft".equals(c.adaptSound)) {
            int[] d = {12,14,14,12,8,4,0,-4,-8,-12,-16,-18,-22,-26,-28,-30,-32,-28,-24,-20};
            for (int i = 0; i < 20; i++) out[i] += d[i];
        } else if ("clear".equals(c.adaptSound)) {
            int[] d = {-8,-6,-4,0,4,8,12,18,24,30,34,36,38,36,32,28,24,20,16,12};
            for (int i = 0; i < 20; i++) out[i] += d[i];
        }
        // Samsung UHQ Upscaler harmonic air extension
        if ("bit".equals(c.uhqMode)) {
            int[] u = {0,0,0,0,0,0,0,0,0,0,0,0,4,8,12,16,20,24,22,18};
            for (int i = 0; i < 20; i++) out[i] += u[i];
        } else if ("bit_bw".equals(c.uhqMode)) {
            int[] u = {0,0,0,0,0,0,0,0,0,0,0,4,10,18,24,30,36,40,38,32};
            for (int i = 0; i < 20; i++) out[i] += u[i];
        }
        // Samsung Boost Dialogue (voice isolation: cuts rumble, lifts speech intelligibility)
        if (c.boostDialogue) {
            int[] dlg = {-48,-44,-36,-24,-16,-8,8,28,40,48,48,44,36,28,12,0,-8,-12,-16,-20};
            for (int i = 0; i < 20; i++) out[i] += dlg[i];
        }
        // Xiaomi Earphone / IEM Acoustic Match
        if ("in_ear".equals(c.earphoneMatch)) {
            int[] em = {24,18,10,4,0,0,0,0,4,4,0,-8,-14,-16,-14,-8,0,8,12,8};
            for (int i = 0; i < 20; i++) out[i] += em[i];
        } else if ("over_ear".equals(c.earphoneMatch)) {
            int[] em = {8,12,12,8,4,0,0,0,4,8,8,4,4,8,14,20,24,28,32,26};
            for (int i = 0; i < 20; i++) out[i] += em[i];
        } else if ("tws".equals(c.earphoneMatch)) {
            int[] em = {16,14,8,4,0,-4,0,8,12,12,8,4,8,12,16,20,20,16,12,8};
            for (int i = 0; i < 20; i++) out[i] += em[i];
        }
        for (int i = 0; i < 20; i++) {
            out[i] = Math.max(-192, Math.min(192, out[i]));
        }
        return out;
    }

    static void applyMasterBalanceAsync(int bal) {
        final int clamped = Math.max(-10, Math.min(10, bal));
        final String fval = String.format(java.util.Locale.US, "%.2f", clamped / 10.0f);
        DISK_EXEC.execute(() ->
            ShellHelper.runRoot("settings put system master_balance " + fval + " >/dev/null 2>&1 || true"));
    }

    static JSONObject loadAppProfiles(Context ctx) {
        try { return new JSONObject(prefs(ctx).getString("appProfiles", "{}")); }
        catch (Throwable t) { return new JSONObject(); }
    }

    static void saveAppProfiles(Context ctx, String json) {
        try {
            JSONObject obj = new JSONObject(json);
            prefs(ctx).edit().putString("appProfiles", obj.toString()).apply();
            final String safe = obj.toString().replace("'", "");
            DISK_EXEC.execute(() -> ShellHelper.runRoot(
                "mkdir -p /data/adb/dolby_pixel7_backup && printf '%s' '" + safe + "' > /data/adb/dolby_pixel7_backup/app_profiles.json"));
        } catch (Throwable ignored) {}
    }

    static JSONObject loadDeviceMemory(Context ctx) {
        try { return new JSONObject(prefs(ctx).getString("deviceMemoryMap", "{}")); }
        catch (Throwable t) { return new JSONObject(); }
    }

    static void rememberDevice(Context ctx, String routeKey, int enabled, String mode) {
        try {
            JSONObject map = loadDeviceMemory(ctx);
            JSONObject entry = new JSONObject();
            entry.put("enabled", enabled);
            entry.put("mode", normMode(mode));
            map.put(routeKey, entry);
            prefs(ctx).edit().putString("deviceMemoryMap", map.toString()).apply();
        } catch (Throwable ignored) {}
    }

    static void syncToModuleAsync(Config c) {
        final String env =
            "ENABLED=" + c.enabled + "\n" +
            "MODE=" + c.mode + "\n" +
            "ENDPOINT=" + c.endpoint + "\n" +
            "BASS_ENABLE=" + c.bassEnable + "\n" +
            "BASS_BOOST=" + c.bassBoost + "\n" +
            "BASS_CUTOFF=" + c.bassCutoff + "\n" +
            "VIRTUAL_BASS=" + c.virtualBass + "\n" +
            "VIRT_ENABLE=" + c.virtEnable + "\n" +
            "SURROUND_BOOST=" + c.surroundBoost + "\n" +
            "STEREO_WIDEN=" + c.stereoWiden + "\n" +
            "SPATIAL_MODE=" + c.spatialMode + "\n" +
            "REVERB_SUPP=" + c.reverbSupp + "\n" +
            "DIALOG_ENABLE=" + c.dialogEnable + "\n" +
            "DIALOG_AMT=" + c.dialogAmt + "\n" +
            "VOL_LEV_ENABLE=" + c.volLevEnable + "\n" +
            "VOL_LEV_AMT=" + c.volLevAmt + "\n" +
            "CALIB_BOOST=" + c.calibBoost + "\n" +
            "IEQ_PRESET=" + c.ieqPreset + "\n" +
            "IEQ_AMT=" + c.ieqAmt + "\n" +
            "GEQ_ENABLE=true\n" +
            "GEQ_CURVE=" + joinIntArray(c.geqCurve) + "\n" +
            "AUTO_SWITCH=" + c.autoSwitch + "\n" +
            "DEVICE_MEMORY=" + c.deviceMemory + "\n" +
            "AUTO_ENABLE_HP=" + c.autoEnableHp + "\n" +
            "KEEP_ALIVE=" + c.keepAlive + "\n" +
            "LIVE_RELOAD=" + c.liveReload + "\n" +
            "SAFE_HEADROOM=" + c.safeHeadroom + "\n" +
            "SOUND_ENGINE=" + c.soundEngine + "\n" +
            "ADAPT_SOUND=" + c.adaptSound + "\n" +
            "UHQ_MODE=" + c.uhqMode + "\n" +
            "BOOST_DIALOGUE=" + c.boostDialogue + "\n" +
            "LOUDNESS_NORM=" + c.loudnessNorm + "\n" +
            "EARPHONE_MATCH=" + c.earphoneMatch + "\n" +
            "LR_BALANCE=" + c.lrBalance + "\n";

        DISK_EXEC.execute(() -> {
            String cmd = "TMP=/data/local/tmp/dolby_sync.env; cat <<'EOF' > \"$TMP\"\n" +
                env + "EOF\nDOLBY_OFFLINE_TEST=1 sh " + ShellHelper.CTL + " apply \"$TMP\" >/dev/null 2>&1; rm -f \"$TMP\"";
            ShellHelper.runRoot(cmd);
        });
    }

    static String joinIntArray(int[] arr) {
        if (arr == null || arr.length == 0) return "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < arr.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(arr[i]);
        }
        return sb.toString();
    }

    static int[] parseIntArray(String raw) {
        int[] out = new int[20];
        if (raw == null || raw.trim().isEmpty()) return out;
        String[] parts = raw.split(",");
        for (int i = 0; i < 20 && i < parts.length; i++) {
            try { out[i] = Integer.parseInt(parts[i].trim()); }
            catch (Throwable ignored) {}
        }
        return out;
    }

    static String currentRouteKey(Context ctx) {
        try {
            android.media.AudioManager am = (android.media.AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return "speaker";
            android.media.AudioDeviceInfo[] devs = am.getDevices(android.media.AudioManager.GET_DEVICES_OUTPUTS);
            for (android.media.AudioDeviceInfo d : devs) {
                int t = d.getType();
                if (t == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    t == android.media.AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    t == android.media.AudioDeviceInfo.TYPE_BLE_SPEAKER) return "bluetooth";
            }
            for (android.media.AudioDeviceInfo d : devs) {
                int t = d.getType();
                if (t == android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    t == android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES) return "headphone";
            }
            for (android.media.AudioDeviceInfo d : devs) {
                int t = d.getType();
                if (t == android.media.AudioDeviceInfo.TYPE_USB_HEADSET ||
                    t == android.media.AudioDeviceInfo.TYPE_USB_DEVICE) return "usb";
            }
        } catch (Throwable ignored) {}
        return "speaker";
    }

    static String routeDisplayName(String key) {
        switch (key) {
            case "bluetooth": return "Bluetooth";
            case "headphone": return "Headphones";
            case "usb":       return "USB Audio";
            default:          return "Speaker";
        }
    }
}
