#!/system/bin/sh
# Dolby Atmos 64-bit Studio v9.1.0 - Universal 64-bit (arm64-v8a) Android 11-16+ (HIDL Audio)
# DSP Base: Moto Edge 30 Ultra (eqs) DAX3_3.8.5.20_r1 (@ShadoV90)
# Developer: PikaBhau
# ZERO /system/priv-app APKs, ZERO /system/etc/permissions, ZERO SystemUI touchpoints!

SKIPUNZIP=0
ui_print " "
ui_print "================================================"
ui_print "  Dolby Atmos 64-bit Studio v9.1.0 (Universal) by PikaBhau  "
ui_print "  DSP: Moto DAX3 3.8.5.20 (@ShadoV90 libswdap)  "
ui_print "  Dual-Engine Zero-Gap | Crash-Proof QS App     "
ui_print "================================================"
ui_print " "

get_prop_val() { getprop "$1" 2>/dev/null; }
get_opt() { [ -f "$2" ] && grep "^${1}=" "$2" | head -n 1 | cut -d= -f2-; }
patch_so_name() {
  [ -f "$1" ] || return 0
  if grep -qa "$2" "$1" 2>/dev/null; then
    sed -i "s|${2}|${3}|g" "$1"
  fi
}

API="$(get_prop_val ro.build.version.sdk)"
[ -z "$API" ] && API=30
REL="$(get_prop_val ro.build.version.release)"
ARCH="$(get_prop_val ro.product.cpu.abi)"
DEVICE="$(get_prop_val ro.product.device)"
MODEL="$(get_prop_val ro.product.model)"
OPTIONALS="/data/media/0/optionals.prop"

ui_print "- Device : ${MODEL:-unknown} (${DEVICE:-unknown})"
ui_print "- Android: ${REL:-?} (API ${API})"
ui_print "- Arch   : ${ARCH:-unknown}"

[ "$ARCH" != "arm64-v8a" ] && abort "! Pure 64-bit module requires arm64-v8a (got: $ARCH)."
[ "$API" -lt 30 ] && abort "! Android 11+ (API 30+) required (got: API $API)."

# Check magic_mount_rs & /system/vendor symlink
if [ "$KSU" = "true" ] || [ -n "$KSU_VER" ]; then
  ui_print "- Root   : KernelSU / KernelSU Next (${KSU_VER:-active})"
  META_FOUND=""
  for m in magic_mount_rs meta-overlayfs hybrid_mount nomount; do
    if [ -d "/data/adb/modules/$m" ] && [ ! -f "/data/adb/modules/$m/disable" ] && [ ! -f "/data/adb/modules/$m/remove" ]; then
      META_FOUND="$m"
      break
    fi
  done
  [ -n "$META_FOUND" ] && ui_print "- Mount  : $META_FOUND active" || ui_print "! WARNING: No metamodule detected (install magic_mount_rs)."
  if [ "$META_FOUND" = "magic_mount_rs" ]; then
    [ -L /system/vendor ] && ui_print "  * /system/vendor -> $(readlink /system/vendor) OK" || ui_print "  ! WARNING: /system/vendor is not a symlink!"
  fi
fi
ui_print " "

# Verify HIDL 7.0 vs AIDL-only audio effects HAL
EFFECTS_SRC=""
if [ -f /vendor/etc/audio_effects.xml ]; then
  EFFECTS_SRC="/vendor/etc/audio_effects.xml"
elif [ -f /odm/etc/audio_effects.xml ]; then
  EFFECTS_SRC="/odm/etc/audio_effects.xml"
elif [ -f /system/etc/audio_effects.xml ]; then
  EFFECTS_SRC="/system/etc/audio_effects.xml"
fi

if [ -f /vendor/etc/audio_effects_config.xml ] && [ -z "$EFFECTS_SRC" ]; then
  abort "! Device uses AIDL-only audio_effects_config.xml. Aborting safely."
fi
[ -z "$EFFECTS_SRC" ] && abort "! Could not locate audio_effects.xml."

ui_print "- Audio XML: $EFFECTS_SRC"
[ -f /vendor/lib64/soundfx/libspatialaudio.so ] && ui_print "- Native Pixel Spatial Audio preserved."

# Reset prior backup counters & safe mode flags on fresh install
BACKUP_DIR="/data/adb/dolby_pixel7_backup"
mkdir -p "$BACKUP_DIR"
rm -f "$BACKUP_DIR/.boot_attempts" "$BACKUP_DIR/.sysui_restarts" "$MODPATH/disable" "$MODPATH/skip_mount"

# Save pristine stock audio_effects.xml & dax-default.xml
if [ ! -f "$BACKUP_DIR/audio_effects.xml.stock" ] && ! grep -q 'libswdap.so' "$EFFECTS_SRC" 2>/dev/null; then
  cp -af "$EFFECTS_SRC" "$BACKUP_DIR/audio_effects.xml.stock"
fi
cp -af "$MODPATH/system/vendor/etc/dolby/dax-default.xml" "$BACKUP_DIR/dax-default.xml.stock"

PATCH_INPUT="$EFFECTS_SRC"
[ -f "$BACKUP_DIR/audio_effects.xml.stock" ] && PATCH_INPUT="$BACKUP_DIR/audio_effects.xml.stock"

# Default STREAM_MODE=1: AudioFlinger attaches & enables dap_mod on music streams automatically (no daxService.apk needed!)
STREAM_MODE=1
OPT_SM="$(get_opt dolby.stream_mode "$OPTIONALS")"
[ -n "$OPT_SM" ] && STREAM_MODE="$OPT_SM"

case "$EFFECTS_SRC" in
  /odm/*)    EFFECTS_DST="$MODPATH/system/vendor/odm/etc/audio_effects.xml" ;;
  /system/*) EFFECTS_DST="$MODPATH/system/etc/audio_effects.xml" ;;
  *)         EFFECTS_DST="$MODPATH/system/vendor/etc/audio_effects.xml" ;;
esac
mkdir -p "$(dirname "$EFFECTS_DST")"

ui_print "- Patching audio_effects.xml (music stream_mode=$STREAM_MODE)..."
sh "$MODPATH/patch_audio_effects.sh" "$PATCH_INPUT" "$EFFECTS_DST" "$STREAM_MODE" \
  || abort "! Failed to patch audio_effects.xml!"

# Conditionally copy libsqlite.so / libstagefright_foundation.so ONLY if NOT already on /vendor/lib64/
# (NEVER shadows Pixel 7's native vendor libraries!)
ui_print "- Checking vendor dependency libs (never shadows ROM libs)..."
for lib in libsqlite.so libstagefright_foundation.so; do
  if [ -f "/vendor/lib64/$lib" ]; then
    ui_print "  * Using ROM native /vendor/lib64/$lib"
  elif [ -f "/system/lib64/$lib" ] && [ "$lib" = "libsqlite.so" ]; then
    # Vendor namespace may not expose /system/lib64/libsqlite.so; install vendor copy safely if absent from /vendor/lib64
    ui_print "  * Installing vendor/lib64/$lib (absent in /vendor/lib64)"
    cp -af "$MODPATH/optional_deps/lib64/$lib" "$MODPATH/system/vendor/lib64/$lib"
  else
    ui_print "  * Installing vendor/lib64/$lib (absent in /vendor/lib64)"
    cp -af "$MODPATH/optional_deps/lib64/$lib" "$MODPATH/system/vendor/lib64/$lib"
  fi
done
rm -rf "$MODPATH/optional_deps"

# Private 64-bit symbol shims (NEVER touches /system/lib64/ or /apex/ or vendor/lib64/hw!)
ui_print "- Checking 64-bit HIDL/libutils symbols..."
SEARCH_UTILS="$(find /apex /system/lib64 /vendor/lib64 -maxdepth 4 -type f -name 'libutils.so' 2>/dev/null)"
SEARCH_HIDL="$(find /apex /system/lib64 /vendor/lib64 -maxdepth 4 -type f -name 'libhidlbase.so' 2>/dev/null)"

NEED_UTILS_SHIM=1
for u in $SEARCH_UTILS; do
  grep -qa '_ZN7android23sp_report_stack_pointerEv' "$u" 2>/dev/null && NEED_UTILS_SHIM=0 && break
done

NEED_HIDL_SHIM=1
for h in $SEARCH_HIDL; do
  grep -qa '_ZN7android8hardware23getOrCreateCachedBinderEPNS_4hidl4base4V1_05IBaseE' "$h" 2>/dev/null && NEED_HIDL_SHIM=0 && break
done

if [ "$NEED_HIDL_SHIM" -eq 1 ]; then
  ui_print "  * Installing private vendor/lib64/libhidldlbs.so"
  cp -af "$MODPATH/system_support/lib64/libhidlbase.so" "$MODPATH/system/vendor/lib64/libhidldlbs.so"
  for bin in "$MODPATH/system/vendor/bin/hw/"* "$MODPATH/system/vendor/lib64/"*.so "$MODPATH/system/vendor/lib64/soundfx/"*.so; do
    patch_so_name "$bin" "libhidlbase.so" "libhidldlbs.so"
  done
else
  ui_print "  * libhidlbase.so symbol OK (native)."
fi

if [ "$NEED_UTILS_SHIM" -eq 1 ]; then
  ui_print "  * Installing private vendor/lib64/libutdlb.so"
  cp -af "$MODPATH/system_support/lib64/libutils.so" "$MODPATH/system/vendor/lib64/libutdlb.so"
  for bin in "$MODPATH/system/vendor/bin/hw/"* "$MODPATH/system/vendor/lib64/"*.so "$MODPATH/system/vendor/lib64/soundfx/"*.so; do
    patch_so_name "$bin" "libutils.so" "libutdlb.so"
  done
else
  ui_print "  * libutils.so symbol OK (native)."
fi
rm -rf "$MODPATH/system_support"

# Optional custom dax-default.xml
if [ "$(get_opt dolby.mod_xml "$OPTIONALS")" = "1" ] && [ -f /data/media/0/dax-default.xml ]; then
  cp -af /data/media/0/dax-default.xml "$MODPATH/system/vendor/etc/dolby/dax-default.xml"
fi

# Initialize/upgrade WebUI config
if [ ! -f "$BACKUP_DIR/config.env" ]; then
  cat > "$BACKUP_DIR/config.env" <<EOF
ENABLED=1
MODE=dynamic
ENDPOINT=both
BASS_ENABLE=true
BASS_BOOST=256
BASS_CUTOFF=180
VIRTUAL_BASS=true
VIRT_ENABLE=true
SURROUND_BOOST=72
SURR_DEC=true
REVERB_SUPP=false
VOL_LEV_ENABLE=true
VOL_LEV_AMT=6
VOLMAX_BOOST=128
CALIB_BOOST=48
DIALOG_ENABLE=true
DIALOG_AMT=7
STEREO_WIDEN=96
IEQ_ENABLE=true
IEQ_PRESET=2
IEQ_AMT=10
GEQ_ENABLE=true
GEQ_CURVE=104,96,80,48,16,-8,-8,16,40,64,72,64,56,64,80,96,104,96,80,56
STREAM_MODE=$STREAM_MODE
BOOT_GUARD=1
LIVE_RELOAD=0
SAFE_HEADROOM=1
KEEP_ALIVE=1
AUTO_ENABLE_HP=0
SPATIAL_MODE=standard
AUTO_SWITCH=0
DEVICE_MEMORY=0
EOF
else
  # Ensure new v5.0.0 keys exist on upgrade & default to gapless switching
  grep -q '^ENABLED=' "$BACKUP_DIR/config.env" || echo 'ENABLED=1' >> "$BACKUP_DIR/config.env"
  grep -q '^SURR_DEC=' "$BACKUP_DIR/config.env" || echo 'SURR_DEC=true' >> "$BACKUP_DIR/config.env"
  grep -q '^REVERB_SUPP=' "$BACKUP_DIR/config.env" || echo 'REVERB_SUPP=false' >> "$BACKUP_DIR/config.env"
  grep -q '^CALIB_BOOST=' "$BACKUP_DIR/config.env" || echo 'CALIB_BOOST=48' >> "$BACKUP_DIR/config.env"
  grep -q '^STEREO_WIDEN=' "$BACKUP_DIR/config.env" || echo 'STEREO_WIDEN=96' >> "$BACKUP_DIR/config.env"
  grep -q '^AUTO_SWITCH=' "$BACKUP_DIR/config.env" || echo 'AUTO_SWITCH=0' >> "$BACKUP_DIR/config.env"
  grep -q '^KEEP_ALIVE=' "$BACKUP_DIR/config.env" || echo 'KEEP_ALIVE=1' >> "$BACKUP_DIR/config.env"
  grep -q '^AUTO_ENABLE_HP=' "$BACKUP_DIR/config.env" || echo 'AUTO_ENABLE_HP=0' >> "$BACKUP_DIR/config.env"
  grep -q '^SPATIAL_MODE=' "$BACKUP_DIR/config.env" || echo 'SPATIAL_MODE=standard' >> "$BACKUP_DIR/config.env"
  grep -q '^SAFE_HEADROOM=' "$BACKUP_DIR/config.env" || echo 'SAFE_HEADROOM=1' >> "$BACKUP_DIR/config.env"
  grep -q '^DEVICE_MEMORY=' "$BACKUP_DIR/config.env" || echo 'DEVICE_MEMORY=0' >> "$BACKUP_DIR/config.env"
  sed -i 's/^LIVE_RELOAD=1$/LIVE_RELOAD=0/' "$BACKUP_DIR/config.env" 2>/dev/null || true
  sed -i 's/^STREAM_MODE=1$/STREAM_MODE=0/' "$BACKUP_DIR/config.env" 2>/dev/null || true
  grep -q '^LIVE_RELOAD=' "$BACKUP_DIR/config.env" || echo 'LIVE_RELOAD=0' >> "$BACKUP_DIR/config.env"
fi
[ -f "$BACKUP_DIR/app_profiles.json" ] || echo '{}' > "$BACKUP_DIR/app_profiles.json"
[ -f "$BACKUP_DIR/device_memory.json" ] || echo '{}' > "$BACKUP_DIR/device_memory.json"
cp -af "$BACKUP_DIR/config.env" "$MODPATH/config.env"

rm -f /data/vendor/dolby/dax_sqlite3.db

# Safe base permissions (scoped strictly to system/vendor — NEVER touches webroot/!)
set_perm_recursive "$MODPATH/system/vendor" 0 2000 0755 0644
set_perm "$MODPATH/system/vendor/bin/hw/vendor.dolby.hardware.dms@2.0-service" 0 2000 0755
chmod 0755 "$MODPATH"/*.sh 2>/dev/null

ui_print " "
ui_print "================================================"
ui_print "  v9.1.0 Installed! (Universal · PikaBhau)             "
ui_print "  - DSP: Moto Edge 30 Ultra DAX3 3.8.5.20       "
ui_print "  - Dual-Engine Zero-Gap (no audio pause!)      "
ui_print "  - Animated M3 Dolby Atmos App (v9.1.0)     "
ui_print "  - Zero /system/priv-app APKs (SystemUI-safe!) "
ui_print "  - Per-App Profiles & Per-Device Audio Memory  "
ui_print "  Reboot your device now!                      "
ui_print "================================================"
ui_print " "
