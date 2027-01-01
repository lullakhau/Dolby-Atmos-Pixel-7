# Changelog

## v7.0.0 — Universal 64-bit Edition (by PikaBhau)
- **KernelSU Next OTA Updates:** Added `updateJson` + automated GitHub Actions release pipeline (`release.yml`) so future updates automatically show an **Update** button inside KernelSU Next (and Magisk / APatch).
- **Universal 64-bit Positioning:** Generalized module labels, installer banner, diagnostics, UI, and documentation for **any `arm64-v8a` Android 11–16+ device with HIDL `audio_effects.xml`** (Pixel, OnePlus, Motorola, Xiaomi/Poco/Redmi, Realme, Nothing, Sony, Asus, etc.). Kept module `id=DolbyAtmosPixel7` unchanged so existing users upgrade seamlessly.
- **Material 3 Expressive Animations:**
  - Staggered spring entrance animations across header, hero card, and cards.
  - Ambient aurora drift + sweeping shimmer highlight on the active hero card.
  - **Mode-reactive waveform visualizer** — speed, height, and spread adapt to every mode (`Dynamic`, `Movie/Video`, `Music`, `Game`, `Work`, `Bass Extreme`, `Concert Hall`, `Night Mode`, `Studio Flat`, etc.).
  - Tactile tap ripple bursts, spring checkmark pop, rotating power icon pulse, animated floating bottom navigation, staggered EQ bar wave-in, and bouncy toasts (respects `prefers-reduced-motion`).
- **Companion App `v7.0.0` (`io.pixel7.dolby.qs`):** Rebuilt with the animated Material 3 Expressive UI and updated universal labels.

## v6.0.0 — Moto DAX3 3.8.5.20 & Dual-Engine Zero-Gap
- Upgraded DSP base from Sony Xperia 5 V to **Motorola Edge 30 Ultra (`eqs`) `DAX3_3.8.5.20_r1`** (`@ShadoV90`-modified 64-bit `libswdap.so`) with 10 native profiles (`Game=8`, `Voice=9`) and de-choked speaker tunings.
- Added Dual-Engine Zero-Gap DSP (DAX3 Binder IPC + public session-0 `Live Punch` AudioFX engine).
- Fixed SELinux rules for app IPC, defaulted to `STREAM_MODE=0` / `LIVE_RELOAD=0`, and crash-proofed `io.pixel7.dolby.qs` with native fallback UI.
