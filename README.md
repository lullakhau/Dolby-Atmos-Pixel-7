# Dolby Atmos Pixel 7 (`v6.0.0`)

A pure 64-bit **Dolby Atmos DAX3 3.8.5.20** Studio module designed for **Google Pixel 7 series (`gs201`)** devices running **KernelSU Next** (also compatible with KernelSU, APatch, and Magisk).

- **Developer:** **PikaBhau**
- **DSP Base:** Motorola Edge 30 Ultra (`eqs`) `DAX3_3.8.5.20_r1` (`@ShadoV90`-modified 64-bit `libswdap.so`)
- **Latest Release:** `v6.0.0` (`DolbyAtmos-Pixel7-64bit-KSUNext-v6.0.0.zip`)

---

## Features

- **Material 3 Expressive UI** — shared between the KernelSU Next **WebUI** and the standalone **Dolby Atmos** companion app (`io.pixel7.dolby.qs`): dark warm obsidian surface, pastel periwinkle (`#B1CAFF`) hero card with animated waveform visualizer, 3-column profile grid, and floating pill bottom navigation.
- **10+ Distinct Audio Modes** — `Dynamic`, `Movie/Video`, `Music`, `Game` (native Profile `8`), `Work` (native Voice Profile `9`), `Casual`, `Mood`, plus expandable `Bass Extreme`, `Concert Hall`, `Night Mode`, `Studio Flat`, and `Custom`.
- **Dual-Engine Zero-Gap Playback** — switches modes and toggles ON/OFF in **< 5 ms with zero audio pause** and **zero `audioserver` restarts**:
  - **Layer 1:** Real Moto `DAX3_3.8.5.20` `libswdap.so` Binder IPC (with built-in `DlbCrossfadeProcess` and synchronous crash-guard).
  - **Layer 2 (`Live Punch`):** Public Android session-0 AudioFX engine (`LoudnessEnhancer`, `BassBoost`, `Virtualizer`, `Equalizer`) for unmistakable day-and-night ON/OFF contrast across ROMs.
- **10/20-Band Graphic Equalizer & Spatial Sliders** — customize Bass Boost, Virtual Bass, Surround Virtualizer, Stereo Widening, Dialogue Enhancer, Volume Leveler, Loudness Lift, and Intelligent EQ tone (`Detailed` / `Balanced` / `Warm`).
- **Per-App Audio Profiles** — turn on **Auto-switch profiles** and assign modes per app inside **Manage App Profiles** (searchable list with app icons).
- **Per-Device Audio Memory** — remembers your Dolby ON/OFF state and mode separately for **Speaker**, **Headphones**, **Bluetooth**, and **USB Audio**.
- **Quick Settings Tile** — one-tap ON/OFF toggle from the QS shade showing the active profile subtitle.
- **Bootloop-Safe Architecture** — zero `/system/priv-app/` APKs, zero `/system/etc/permissions/`, zero `persistent` / `directBootAware` flags, zero boot-time `audioserver` kills, and a 2-stage SystemUI + `audioserver` stability guard.

---

## What You Need (Requirements)

| Requirement | Details |
| --- | --- |
| **Device** | **Google Pixel 7 (`panther`)** — also expected to work on **Pixel 7 Pro (`cheetah`)** and **Pixel 7a (`lynx`)** (same Tensor G2 `gs201` 64-bit platform). |
| **Architecture** | `arm64-v8a` (pure 64-bit audio HAL). |
| **Android Version** | Android 11 – Android 16 (SDK 30 – 36). Primary target: **Lunaris AOSP v3.15 (Android 16)**. |
| **Audio HAL** | **HIDL Audio Effects** (`/vendor/etc/audio_effects.xml`). *Does not support AIDL-only `audio_effects_config.xml` — the installer checks and aborts safely.* |
| **Root Manager** | **KernelSU Next** (recommended), **KernelSU**, **APatch**, or **Magisk**. |
| **Metamodule (KSU / KSU Next)** | **`magic_mount_rs`** (recommended), `meta-overlayfs`, `hybrid_mount`, or `nomount`. *(Not needed on Magisk.)* |
| **No Conflicting Dolby** | ROM must **not** already ship built-in Dolby Atmos (`vendor.dolby.hardware.dms@2.0-service` / `LunarisDolby`), and remove any other Dolby Magisk/KSU module before flashing. |
| **Recommended Safety Net** | Custom recovery (e.g., **OrangeFox** or **TWRP**) or ADB access just in case you ever want to manually delete a module. |

### Optional Permissions (for Companion App)
- **Root access (KernelSU Next Superuser):** Only needed for **Per-App Auto-Switch** (`GET_USAGE_STATS` auto-grant), **Force Reload Audio HAL**, and kernel diagnostics in Settings.
- **Notifications (`POST_NOTIFICATIONS`):** Optional silent status notification shown only when **Auto-switch profiles** or **Per-device audio memory** is enabled.

---

## How to Install

### Method 1 — KernelSU Next (Recommended)
1. Make sure no other Dolby Atmos module is installed, and verify **`magic_mount_rs`** (or another mount metamodule) is active in KernelSU Next.
2. Download **`DolbyAtmos-Pixel7-64bit-KSUNext-v6.0.0.zip`** from the **Releases** page.
3. Open **KernelSU Next → Modules → Install** and select the downloaded `.zip`.
4. Wait for the install log to finish (`v6.0.0 Installed! (Dev: PikaBhau)`), then **reboot**.
5. Wait **~30 seconds after unlocking** your phone — the SystemUI stability guard verifies your boot, clears the boot counter, and automatically installs/upgrades the standalone **Dolby Atmos** companion app (`io.pixel7.dolby.qs`, v6.0.0).

### Method 2 — Magisk / APatch
1. Remove any conflicting Dolby module first.
2. Flash **`DolbyAtmos-Pixel7-64bit-KSUNext-v6.0.0.zip`** in the **Modules** tab.
3. **Reboot** and wait ~30 seconds after unlock for the companion app to auto-install.

### Post-Install Setup
1. Open the **Dolby Atmos** app from your app drawer (or open **KernelSU Next → Modules → Dolby Atmos → WebUI**).
2. Check the pill badge on the top-right of the blue hero card:
   - **`DAX3 + Punch`** — both Moto DAX3 Binder IPC and Live Punch FX are active (best experience).
   - **`Live Punch`** — public zero-gap AudioFX engine is active (still delivers instant day-and-night ON/OFF difference).
3. Go to **Settings → Add Dolby Tile to Quick Settings** to pin the one-tap toggle to your QS shade.
4. *(Optional)* Grant root to **Dolby Atmos** once in KernelSU Next if you want to use **Auto-switch profiles**, **Force Reload Audio HAL**, or full kernel diagnostics.
5. Play music and flip **Use Dolby Atmos** ON/OFF or switch between `Dynamic`, `Movie/Video`, `Music`, `Game`, `Work`, and `Bass Extreme` — transitions are instant with zero playback pause.

### Upgrading from v4.0.0 / v5.0.0
- Simply flash `v6.0.0` directly over your previous version in KernelSU Next and reboot.
- The installer automatically upgrades `Dolby Atmos` to `v6.0.0` (including handling signing-key changes cleanly) and switches defaults to `STREAM_MODE=0` and `LIVE_RELOAD=0` for gapless playback.

---

## Device & Custom ROM Compatibility

| Device / ROM | Supported? | Notes |
| --- | --- | --- |
| **Pixel 7 (`panther`)** | Yes | Primary target (`gs201`, 64-bit audio). |
| **Pixel 7 Pro (`cheetah`)** | Expected Yes | Same `gs201` SoC & 64-bit HIDL audio stack. Fine-tune EQ for enclosure acoustics if desired. |
| **Pixel 7a (`lynx`)** | Expected Yes | Same `gs201` SoC & 64-bit HIDL audio stack. Fine-tune EQ for enclosure acoustics if desired. |
| **AOSP Custom ROMs (A11–A16)** | Yes (if HIDL) | LineageOS, crDroid, Evolution X, PixelOS, DerpFest, RisingOS, Lunaris AOSP, etc. — must have `/vendor/etc/audio_effects.xml` and no built-in Dolby. |
| **AIDL-only ROMs** | No | Installer safely aborts if only `audio_effects_config.xml` exists. |

---

## Troubleshooting & Recovery

- **No sound difference or `Standby` badge:** Open **Settings → Run Live Diagnostics** and check whether `dap_mod` is registered and DMS is running. You can tap **Force Reload Audio HAL** once if needed.
- **Per-App Auto-Switch not switching:** Grant root to **Dolby Atmos** in KernelSU Next so `GET_USAGE_STATS` is allowed, or enable Usage Access manually in Android Settings.
- **Companion app crashes on an unusual ROM:** v6.0.0 includes a native crash-guard for hidden `AudioEffect` APIs and a built-in native fallback screen if WebView fails; crash traces are saved to `last_crash.txt` inside app-private storage.
- **Anti-Bootloop Guard (Safe Mode):** If `SystemUI` or `audioserver` restarts repeatedly during boot, the module automatically creates `disable` and `skip_mount` flags for the next boot. Open the WebUI and tap **Clear Safe Mode & Re-Arm** once resolved.
- **Manual removal via recovery (OrangeFox / TWRP):** Delete `/data/adb/modules/DolbyAtmosPixel7` and reboot.

---

## Uninstall
Remove **Dolby Atmos 64-bit Studio** from KernelSU Next / Magisk / APatch and reboot. `uninstall.sh` automatically removes `/data/adb/dolby_pixel7_backup`, cached DAX3 databases, and the `io.pixel7.dolby.qs` companion app.

---

## Repository Structure
- `system/vendor/` — Pure 64-bit `arm64-v8a` Moto Edge 30 Ultra `DAX3_3.8.5.20_r1` binaries, VINTF manifest, and de-choked `dax-default.xml`.
- `optional_deps/lib64/` & `system_support/` — Conditional dependencies & private shims (only installed if missing from the ROM; never shadow native libs).
- `webroot/index.html` — Shared Material 3 Expressive UI (KernelSU Next WebUI + bundled in APK).
- `qs_app/` — Full Java/Android source for the standalone `io.pixel7.dolby.qs` companion app and Quick Settings tile (signing keystore excluded).
- `dolby_ctl.sh`, `customize.sh`, `service.sh`, `post-fs-data.sh`, `patch_audio_effects.sh`, `sepolicy.rule`, `uninstall.sh` — Installer, backend controller, SELinux rules, and SystemUI-aware Anti-Bootloop Guard.

---

## Credits
- **Developer & Tuner:** **PikaBhau**
- **DSP Base:** Motorola Edge 30 Ultra (`eqs`) `DAX3_3.8.5.20_r1` (`libswdap.so` modified by `@ShadoV90`; module layout inspired by `reiryuki` ports)
- **Clean `libswvqe.so`:** Sony Xperia 5 V 64-bit DAX3 (avoids obsolete `libhidltransport.so` dependency)
- **Dolby™ & Motorola™** own their respective proprietary DSP blobs and trademarks.
