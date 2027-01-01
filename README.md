# Dolby Atmos Pixel 7 (`v6.0.0`)

Pure 64-bit **Dolby Atmos DAX3 3.8.5.20** Studio module for **Google Tensor G2 (`gs201`)** devices running **KernelSU Next** (+ `magic_mount_rs`) or Magisk/APatch.

- **Developer:** **PikaBhau**
- **DSP Base:** Motorola Edge 30 Ultra (`eqs`) `DAX3_3.8.5.20_r1` (`@ShadoV90`-modified 64-bit `libswdap.so`)
- **Latest Release:** `v6.0.0` (`DolbyAtmos-Pixel7-64bit-KSUNext-v6.0.0.zip`)

---

## Features
- **Material 3 Expressive UI** (shared between KernelSU Next WebUI and standalone **Dolby Atmos** app `io.pixel7.dolby.qs`): pastel periwinkle `#B1CAFF` hero card with animated capsule waveform visualizer, 3-column profile grid, floating centered 3-tab pill navigation, and 10/20-band EQ.
- **10+ Distinct Modes:** `Dynamic`, `Movie/Video`, `Music`, `Game` (native Profile `8`), `Work` (native Voice Profile `9`), `Casual`, `Mood`, plus expandable `Bass Extreme`, `Concert Hall`, `Night Mode`, `Studio Flat`, and `Custom`.
- **Dual-Engine Zero-Gap DSP:** Real Moto `DAX3_3.8.5.20` Binder IPC (with synchronous native crash guard) + 100% public session-0 AudioFX punch layer (`LoudnessEnhancer`, `BassBoost`, `Virtualizer`, `Equalizer`) — instant `< 5 ms` switching, zero audio pause, zero `audioserver` restarts.
- **Per-App Audio Profiles & Per-Device Audio Memory:** Automatic app-based profile switching (`Auto-switch profiles` + searchable `Manage App Profiles`) and independent saved profiles for Speaker, Headphones, Bluetooth, and USB Audio.
- **Quick Settings Tile:** One-tap instant ON/OFF with active mode subtitle.
- **Bootloop-Safe Design:** Zero `/system/priv-app/` APKs, zero `/system/etc/permissions/`, zero `persistent`/`directBootAware` flags, zero boot-time `audioserver` kills, 2-stage SystemUI + `audioserver` 30-second stability guard.

---

## Device & ROM Compatibility

| Device / ROM | Expected Support | Notes |
| --- | --- | --- |
| **Pixel 7 (`panther`)** | Yes | Primary target (`gs201`, 64-bit audio) |
| **Pixel 7 Pro (`cheetah`)** | Yes | Same `gs201` platform & 64-bit audio stack |
| **Pixel 7a (`lynx`)** | Yes | Same `gs201` platform & 64-bit audio stack |
| **Other AOSP Custom ROMs (Android 11–16)** | Yes (if HIDL) | LineageOS, crDroid, Evolution X, PixelOS, DerpFest, RisingOS, Lunaris AOSP, etc. — requires **HIDL `audio_effects.xml`** (installer safely aborts on AIDL-only `audio_effects_config.xml`) and **no conflicting built-in Dolby** (`vendor.dolby.hardware.dms@2.0-service`). |
| **Stock / Android 16+ AIDL-only ROMs** | No | Installer checks and aborts safely without modifying your device. |

---

## Installation
1. Download `DolbyAtmos-Pixel7-64bit-KSUNext-v6.0.0.zip` from **Releases** (or package this repo root).
2. Flash in **KernelSU Next** (with `magic_mount_rs` / `meta-overlayfs`), APatch, or Magisk, then reboot.
3. ~30s after unlock, the standalone **Dolby Atmos** app (`io.pixel7.dolby.qs`, v6.0.0) auto-installs.
4. Open **Dolby Atmos → Settings → Add Dolby Tile to Quick Settings** and check **Audio Engine** (`DAX3 + Punch` or `Live Punch`).

---

## Repository Structure
- `system/vendor/` — Pure 64-bit `arm64-v8a` Moto DAX3 3.8.5.20 DSP binaries, VINTF manifest, and de-choked `dax-default.xml`.
- `optional_deps/lib64/` & `system_support/` — Conditional dependencies & private shims (never shadow native ROM libs).
- `webroot/index.html` — Shared Material 3 Expressive UI (KernelSU Next WebUI + bundled in APK).
- `qs_app/` — Full Android source for the standalone `io.pixel7.dolby.qs` companion app & QS tile (build keystore excluded).
- `dolby_ctl.sh`, `customize.sh`, `service.sh`, `post-fs-data.sh`, `patch_audio_effects.sh`, `sepolicy.rule` — Installer, backend controller, SELinux rules, and SystemUI-aware Anti-Bootloop Guard.
