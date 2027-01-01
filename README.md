# Dolby Atmos 64-bit Studio — Universal (`v9.1.0`)

A universal pure 64-bit **Dolby Atmos DAX3 3.8.5.20** Studio module built for **any `arm64-v8a` Android 11–16+ device using HIDL audio (`audio_effects.xml`)** — works with **KernelSU Next**, **KernelSU**, **APatch**, and **Magisk**.

- **Developer:** **PikaBhau**
- **DSP Base:** Motorola Edge 30 Ultra (`eqs`) `DAX3_3.8.5.20_r1` (`@ShadoV90`-modified 64-bit `libswdap.so`)
- **Latest Release:** `v9.1.0` (supports **in-app OTA updates** via `updateJson` in KernelSU Next / Magisk / APatch!)
- **Primary Tested Device:** Google Pixel 7 (`panther` / `gs201`) — Lunaris AOSP v3.15 (Android 16)

---

## Features

- **Material 3 Expressive Animated UI** — shared between the KernelSU Next **WebUI** and the standalone **Dolby Atmos** companion app (`io.pixel7.dolby.qs`):
  - Dark warm obsidian base with luminous pastel periwinkle (`#B1CAFF`) hero card, ambient aurora shimmer, and sweeping highlight on toggle/switch.
  - **Mode-reactive waveform visualizer** whose rhythm, height, and spread adapt to every mode (`Dynamic`, `Movie/Video`, `Music`, `Game`, `Work`, `Casual`, `Mood`, `Bass Extreme`, `Concert Hall`, `Night Mode`, `Studio Flat`, `Custom`).
  - Tactile tap ripples, staggered spring entrance, spring checkmark pop, rotating power pulse, animated floating 3-tab pill navigation, staggered EQ bar wave-in, and bouncy toasts (respects `prefers-reduced-motion`).
- **Dual-Engine Zero-Gap Playback** — switches modes and toggles ON/OFF in **< 5 ms with zero audio pause** and **zero `audioserver` restarts**:
  - **Layer 1:** Real Moto `DAX3_3.8.5.20` `libswdap.so` Binder IPC (`DlbCrossfadeProcess` + synchronous native crash-guard).
  - **Layer 2 (`Live Punch`):** Public Android session-0 AudioFX engine (`LoudnessEnhancer`, `BassBoost`, `Virtualizer`, `Equalizer`) for unmistakable day-and-night ON/OFF contrast on every ROM.
- **Samsung S26 Ultra (One UI 8.5) Features (v9.1.0)** — **Adapt Sound** (`Off`/`Under 30`/`30–60`/`Over 60`/`Soft`/`Clear`) with built-in **Quick Hearing Check**, **UHQ Upscaler** (`Off`/`Bit`/`Bit & BW`), **Boost Dialogue** voice isolation, **Loudness Normalization**, and one-tap **Genre EQ Presets** (`Balanced`/`Pop`/`Classic`/`Jazz`/`Rock`/`Bass+`/`Treble+`).
- **Xiaomi 18 Pro Max (HyperOS 4) Features (v9.1.0)** — **Sound Engine Selector** (`Dolby Atmos`/`HyperSound`/`Original`), **Earphone / IEM Acoustic Match** (`Standard`/`In-Ear`/`Over-Ear`/`TWS Buds`), **L/R Channel Balance** (`-10..+10` via `master_balance`), and **Speaker Clean** (30s pulsing 165 Hz sonic ejector).
- **10+ Distinct Modes + 10/20-Band Graphic Equalizer** — including native Moto `Game=8` & `Voice=9` profiles plus full bass, virtual bass, surround, stereo widening, dialogue, volume leveler, loudness lift, and IEQ tone sliders.
- **Per-App Audio Profiles & Per-Device Audio Memory** — automatic app-based profile switching (`Auto-switch profiles` + searchable `Manage App Profiles`) and independent saved profiles for **Speaker**, **Headphones**, **Bluetooth**, and **USB Audio**.
- **Always-On Keep-Alive Protection (v9.0.0)** — Persistent foreground service (non-`persistent`/`directBootAware`) + `OnControlStatusChangeListener` / `OnEnableStatusChangeListener` + `AudioPlaybackCallback` + root Doze whitelist & standby bucket `active` + `onTaskRemoved` auto-restart + notification quick actions (`Turn Off` / `Next Mode`) so effects **never drop out**.
- **Spatial Sound Mode (`Off`/`Standard`/`Wide`/`Theater`/`360° Spatial`), Bass Cutoff Hz (`80–260Hz`), Volume Leveler (`0–10`), IEQ Amount (`0–16`), Reverb Suppression & Auto-Enable on Headphones/BT.**
- **Pro Studio Tools** — Instant **A/B Compare**, **Quick Tone Sculpt** macros (Bass/Vocal/Air), **My Presets** (save/load custom EQ & spatial profiles), offline **Sound Audition** test tones (55Hz/110Hz/1kHz/10kHz/Stereo Pan/Pink Noise), **Safe Headroom Limiter**, **Haptic Feedback**, **Sleep Timer** (15/30/60m), **JSON Export/Import Backup**, **Copy Diagnostic Report**, and **Android Launcher Long-Press Shortcuts**.
- **Quick Settings Tile** — one-tap ON/OFF toggle with live mode subtitle.
- **Automatic OTA Updates** — shows an **Update** button directly in **KernelSU Next** (and Magisk/APatch) whenever a new release is pushed.
- **Bootloop-Safe Architecture** — zero `/system/priv-app/` APKs, zero `/system/etc/permissions/`, zero `persistent` / `directBootAware` flags, zero boot-time `audioserver` kills, conditional shims (`libhidlbase`/`libutils` never shadow ROM libs), and a 2-stage SystemUI + `audioserver` 30-second stability guard.

---

## What You Need (Requirements)

| Requirement | Details |
| --- | --- |
| **Architecture** | Any **`arm64-v8a` (64-bit audio)** Android device. *(32-bit-only `armeabi-v7a` devices are not supported.)* |
| **Android Version** | Android 11 – Android 16 (SDK 30 – 36). Also compatible with Android 17 ROMs that keep HIDL `audio_effects.xml`. |
| **Audio HAL** | **HIDL Audio Effects** (`/vendor/etc/audio_effects.xml`, `/odm/etc/audio_effects.xml`, or `/system/etc/audio_effects.xml`). *Does not support AIDL-only `audio_effects_config.xml` — the installer checks and aborts safely.* |
| **Root Manager** | **KernelSU Next** (recommended), **KernelSU**, **APatch**, or **Magisk**. |
| **Metamodule (KSU / KSU Next)** | **`magic_mount_rs`** (recommended), `meta-overlayfs`, `hybrid_mount`, or `nomount`. *(Not needed on Magisk.)* |
| **No Conflicting Dolby** | ROM must **not** already ship built-in Dolby Atmos (`vendor.dolby.hardware.dms@2.0-service` / `LunarisDolby`), and remove any other Dolby module before flashing. |
| **Optional Permissions** | Grant root to **Dolby Atmos** once in KernelSU Next for **Per-App Auto-Switch**, **Force Reload Audio HAL**, and kernel diagnostics. |

---

## How to Install

### Method 1 — KernelSU Next (Recommended)
1. Remove any other Dolby Atmos module and ensure a mount metamodule (e.g. **`magic_mount_rs`**) is active.
2. Download the latest **`DolbyAtmos-Universal-64bit-v9.1.0.zip`** from the **[Releases](https://github.com/lullakhau/Dolby-Atmos-Pixel-7/releases/latest)** page (**Assets** section).
3. Open **KernelSU Next → Modules → Install** and select the `.zip`.
4. **Reboot** once installation completes.
5. Wait **~30 seconds after unlocking** — the SystemUI stability guard confirms a clean boot and automatically installs/upgrades the standalone **Dolby Atmos** app (`io.pixel7.dolby.qs`).

### Method 2 — Magisk / APatch
1. Remove any conflicting Dolby module first.
2. Flash **`DolbyAtmos-Universal-64bit-v9.1.0.zip`** in the **Modules** tab.
3. **Reboot** and wait ~30 seconds after unlock.

### Post-Install Setup
1. Open **Dolby Atmos** from your app drawer (or **KernelSU Next → Modules → Dolby Atmos → WebUI**).
2. Confirm the hero pill badge displays **`DAX3 + Punch`** or **`Live Punch`**.
3. Open **Settings → Add Dolby Tile to Quick Settings** to pin the instant toggle tile.
4. *(Optional)* Grant root to **Dolby Atmos** once in KernelSU Next for **Auto-switch profiles** and full diagnostics.

### Upgrading & Automatic OTA Updates
- From **`v9.1.0` onward**, **KernelSU Next** (and Magisk/APatch) will automatically show an **Update** button whenever a new version is released via `updateJson`!
- Upgrading from `v4.0.0`–`v6.0.0`? Simply flash `v9.1.0` right over your current version — the internal module ID (`DolbyAtmosPixel7`) is kept unchanged so it upgrades cleanly in place.

---

## Device & Custom ROM Compatibility

| Brand / ROM | Expected Support | Notes |
| --- | --- | --- |
| **Google Pixel (7 / 7 Pro / 7a & other `arm64` HIDL Pixels)** | Yes | Pixel 7 (`panther`) is the primary verified target. |
| **OnePlus / Oppo / Realme / Motorola / Xiaomi / Poco / Redmi / Nothing / Sony / Asus** | Yes (if `arm64` + HIDL) | Must expose `audio_effects.xml` and have no built-in conflicting Dolby daemon. |
| **AOSP Custom ROMs (A11–A16, A17 w/ HIDL)** | Yes | LineageOS, crDroid, Evolution X, PixelOS, DerpFest, RisingOS, Lunaris AOSP, etc. |
| **32-bit-only or AIDL-only ROMs** | No | Installer safely aborts without modifying your system. |

---

## For Maintainers — Publishing a New Update
1. Bump `version` and `versionCode` in `module.prop` (and `qs_app/AndroidManifest.xml` / `service.sh` `TARGET_VC` if updating the APK) and add notes to `CHANGELOG.md`.
2. Commit and push to `main`, then push a matching tag (e.g. `git tag v7.1.0 && git push origin v7.1.0`).
3. GitHub Actions (`release.yml`) automatically builds the ZIP, publishes the Release with the ZIP under **Assets**, and updates `update.json` on `main` — KernelSU Next notifies users automatically!

---

## Troubleshooting & Recovery
- **No sound difference or `Standby` badge:** Open **Settings → Run Live Diagnostics** and check if `dap_mod` is registered and DMS is running; tap **Force Reload Audio HAL** once if needed.
- **Per-App Auto-Switch not switching:** Grant root to **Dolby Atmos** in KernelSU Next (or enable Usage Access in Android Settings).
- **Safe Mode (Anti-Bootloop Guard):** If `SystemUI` or `audioserver` restarts repeatedly during boot, the module auto-creates `disable` + `skip_mount`. Open WebUI and tap **Clear Safe Mode & Re-Arm**.
- **Manual recovery (OrangeFox / TWRP):** Delete `/data/adb/modules/DolbyAtmosPixel7` and reboot.
- **Uninstall:** Remove the module from KernelSU Next / Magisk / APatch and reboot; `uninstall.sh` removes backups and `io.pixel7.dolby.qs`.

---

## Credits
- **Developer & Tuner:** **PikaBhau**
- **DSP Base:** Motorola Edge 30 Ultra (`eqs`) `DAX3_3.8.5.20_r1` (`libswdap.so` modified by `@ShadoV90`; layout inspired by `reiryuki` ports)
- **Clean `libswvqe.so`:** Sony Xperia 5 V 64-bit DAX3 (avoids obsolete `libhidltransport.so` dependency)
- **Dolby™ & Motorola™** own their respective proprietary DSP blobs and trademarks.
