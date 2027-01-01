# Changelog

## v9.0.0 — Always-On Keep-Alive Edition (by PikaBhau)
- **Fixed Effects Dropping Out After Time (Always-On Keep-Alive):**
  - Previously `DolbyMonitorService` stopped itself when Per-App Auto-Switch and Device Memory were off, allowing Android to kill the process and destroy session-0 AudioEffects.
  - Added **`Always-On Keep-Alive`** (ON by default): keeps `DolbyMonitorService` running whenever Dolby Atmos is enabled, with `onTaskRemoved()` auto-restart if swiped from Recents.
  - Added **`OnControlStatusChangeListener` & `OnEnableStatusChangeListener`** on every active effect (`daxEffect`, `LoudnessEnhancer`, `BassBoost`, `Virtualizer`, `Equalizer`) plus a lightweight heartbeat & **`AudioPlaybackCallback`** that silently re-locks any dropped effect in `< 3 ms` with zero audio gap.
  - Added root **Doze whitelist** (`dumpsys deviceidle whitelist`), `RUN_ANY_IN_BACKGROUND allow`, `START_FOREGROUND allow`, and `active` standby bucket in `service.sh`, plus a **1-tap `Allow Unrestricted Battery`** button in Settings.
  - Added **Notification Quick Actions** (**`Turn Off`/`Turn On`** and **`Next Mode`**) and `BOOT_COMPLETED` / `MY_PACKAGE_REPLACED` receiver restore.
- **New Dolby Atmos Features (Inspired by Xiaomi, Samsung, OnePlus, Moto & Sony):**
  - **Spatial Sound Mode Selector:** `Off` / `Standard` / `Wide` / `Theater` / `360° Spatial`.
  - **Bass Cutoff Frequency Selector:** `80Hz` / `120Hz` / `160Hz` / `180Hz` / `220Hz` / `260Hz`.
  - **Volume Leveler Strength Slider (`0–10`)** & **Intelligent EQ Amount Slider (`0–16`)**.
  - **Reverb Suppression Toggle** (cleans up muddy echoes).
  - **Auto-Enable on Headphones / Bluetooth / USB DAC.**
  - Live **Keep-Alive status badge** (`Protected` / `Re-locked Nx`).

## v8.0.0 — Pro Studio Edition
- Instant A/B Sound Compare, Quick Tone Sculpt macros, Custom Saved Presets, Offline Sound Audition test tones, Safe Headroom Limiter, Haptic Feedback, Sleep Timer, JSON Export/Import Backup, Copy Diagnostic Report, and Android Launcher App Shortcuts.

## v7.0.0 — Universal 64-bit Edition
- Automatic KernelSU Next OTA updates (`updateJson` + GitHub Actions `release.yml`), Universal `arm64-v8a` branding, and Material 3 Expressive animations.

## v6.0.0 — Moto DAX3 3.8.5.20 & Dual-Engine Zero-Gap
- Moto Edge 30 Ultra `DAX3_3.8.5.20_r1` (`@ShadoV90` 64-bit `libswdap.so`), Dual-Engine Zero-Gap DSP, SELinux app IPC fix, and crash-proof `io.pixel7.dolby.qs`.
