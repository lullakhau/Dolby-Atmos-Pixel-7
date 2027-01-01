# Changelog

## v8.0.0 — Pro Studio Edition (by PikaBhau)
- **Instant A/B Sound Compare:** Tap the new **A/B** pill on the hero card to flip straight between processed Dolby Atmos and raw stock audio in real time.
- **Quick Tone Sculpt Macros:** Three expressive sliders (**Bass Punch**, **Vocal Clarity**, **Air & Treble**) dynamically sculpt all 20 EQ bands in one swipe.
- **My Presets (Custom User Presets):** Save, load, overwrite, and delete your own custom EQ + spatial profiles (e.g. *My IEMs*, *Car BT*, *Late Night*).
- **Built-in Offline Sound Audition:** Zero-permission Web Audio API test tones (**Sub-Bass 55Hz**, **Punch 110Hz**, **Vocal 1kHz**, **Air 10kHz**, **Stereo L/R Pan**, **Pink Noise**) to instantly test clarity, sub-bass, and soundstage.
- **Safe Headroom Limiter:** Gentle cap on loudness lift (ON by default) to protect small phone speakers from distortion at 100% volume; toggle OFF for full uncapped boost.
- **Haptic Feedback:** Crisp tick vibration on toggles, mode switches, and preset taps (toggleable in Settings).
- **Sleep / Auto-Off Timer:** Built-in `15m` / `30m` / `60m` countdown timer that automatically turns Dolby Atmos off.
- **Export / Import JSON Backup & Copy Diagnostic Report:** Share or restore your full configuration, custom presets, and per-app profiles in one tap, or copy a clean diagnostic report for bug reports.
- **Android Launcher Long-Press App Shortcuts:** Long-press the **Dolby Atmos** icon for 1-tap **Toggle On/Off**, **Dynamic**, **Movie/Video**, **Music**, and **Bass Extreme**.

## v7.0.0 — Universal 64-bit Edition (by PikaBhau)
- Added KernelSU Next OTA updates (`updateJson` + automated GitHub Actions release pipeline).
- Generalized module for any `arm64-v8a` Android 11–16+ device with HIDL `audio_effects.xml`.
- Added Material 3 Expressive animations (staggered entrance, aurora shimmer, mode-reactive waveform visualizer, tap ripples, spring checkmark pop, bouncy toasts).

## v6.0.0 — Moto DAX3 3.8.5.20 & Dual-Engine Zero-Gap
- Upgraded DSP base to **Motorola Edge 30 Ultra (`eqs`) `DAX3_3.8.5.20_r1`** (`@ShadoV90`-modified 64-bit `libswdap.so`) with 10 native profiles (`Game=8`, `Voice=9`) and de-choked speaker tunings.
- Added Dual-Engine Zero-Gap DSP (DAX3 Binder IPC + public session-0 `Live Punch` AudioFX engine).
- Fixed SELinux rules for app IPC, defaulted to `STREAM_MODE=0` / `LIVE_RELOAD=0`, and crash-proofed `io.pixel7.dolby.qs`.
