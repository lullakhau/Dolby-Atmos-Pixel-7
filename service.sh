#!/system/bin/sh
# Dolby Atmos 64-bit Studio v9.1.0 (Universal) - service.sh
# DSP Base: Moto Edge 30 Ultra (eqs) DAX3_3.8.5.20_r1 (@ShadoV90)
# Developer: PikaBhau
# SystemUI-Aware Anti-Bootloop Guard: NEVER kills audioserver on boot,
# and ONLY clears .boot_attempts after BOTH SystemUI AND audioserver stay stable for 30s!

MODPATH="${0%/*}"
LOGFILE="$MODPATH/debug-service.log"
BACKUP_DIR="/data/adb/dolby_pixel7_backup"
BOOT_CNT_FILE="$BACKUP_DIR/.boot_attempts"
QS_PKG="io.pixel7.dolby.qs"
TARGET_VC=910
exec 2>"$LOGFILE"
set -x

update_desc() {
  local status_tag="$1" msg="$2"
  local base="Zero-priv-app 64-bit Dolby Atmos DAX3 Studio by PikaBhau (Universal arm64)."
  sed -i "s|^description=.*|description=${base} Status: ${status_tag} ${msg}|" "$MODPATH/module.prop"
}

trigger_safe_disable() {
  local reason="$1"
  touch "$MODPATH/disable" "$MODPATH/skip_mount"
  update_desc "[SAFE-MODE]" "$reason — auto-disabled for next boot."
  sync
}

# 1. Wait for Android boot_completed
WAIT=0
until [ "$(getprop sys.boot_completed)" = "1" ] || [ "$WAIT" -ge 120 ]; do
  sleep 2
  WAIT=$((WAIT + 2))
done
[ "$(getprop sys.boot_completed)" != "1" ] && { trigger_safe_disable "boot_completed timeout"; exit 1; }

# 2. ANTI-BOOTLOOP GUARD (Stage 2: verify SystemUI AND audioserver stay stable for 30s!)
SYSUI_WAIT=0
while [ -z "$(pidof com.android.systemui)" ] && [ "$SYSUI_WAIT" -lt 45 ]; do
  sleep 3
  SYSUI_WAIT=$((SYSUI_WAIT + 3))
done

SYSUI_PID_1="$(pidof com.android.systemui)"
AF_PID_1="$(pidof audioserver)"
if [ -z "$SYSUI_PID_1" ]; then
  trigger_safe_disable "SystemUI failed to start"
  exit 1
fi

sleep 15
SYSUI_PID_2="$(pidof com.android.systemui)"
AF_PID_2="$(pidof audioserver)"
sleep 15
SYSUI_PID_3="$(pidof com.android.systemui)"
AF_PID_3="$(pidof audioserver)"

if [ -z "$SYSUI_PID_3" ] || [ "$SYSUI_PID_1" != "$SYSUI_PID_2" ] || [ "$SYSUI_PID_2" != "$SYSUI_PID_3" ]; then
  trigger_safe_disable "SystemUI unstable/restarting"
  exit 1
fi
if [ -z "$AF_PID_3" ] || [ "$AF_PID_1" != "$AF_PID_2" ] || [ "$AF_PID_2" != "$AF_PID_3" ]; then
  trigger_safe_disable "audioserver unstable/restarting"
  exit 1
fi

# SystemUI & audioserver confirmed rock-solid! Safe to clear boot counter.
rm -f "$BOOT_CNT_FILE"

# Install/upgrade standalone Dolby Atmos QS companion app (regular user app, zero priv-app risk!)
if [ -f "$MODPATH/DolbyQSTile.apk" ]; then
  CUR_VC="$(dumpsys package "$QS_PKG" 2>/dev/null | grep -m1 'versionCode=' | sed 's/.*versionCode=\([0-9]*\).*/\1/')"
  [ -z "$CUR_VC" ] && CUR_VC=0
  if [ "$CUR_VC" -lt "$TARGET_VC" ]; then
    OUT="$(pm install -r -g "$MODPATH/DolbyQSTile.apk" 2>&1)"
    if echo "$OUT" | grep -q "UPDATE_INCOMPATIBLE"; then
      pm uninstall "$QS_PKG" >/dev/null 2>&1 || true
      pm install -g "$MODPATH/DolbyQSTile.apk" >/dev/null 2>&1 || true
    fi
  fi
  appops set "$QS_PKG" GET_USAGE_STATS allow >/dev/null 2>&1 || true
  appops set "$QS_PKG" RUN_ANY_IN_BACKGROUND allow >/dev/null 2>&1 || true
  appops set "$QS_PKG" START_FOREGROUND allow >/dev/null 2>&1 || true
  dumpsys deviceidle whitelist +"$QS_PKG" >/dev/null 2>&1 || true
  am set-standby-bucket "$QS_PKG" active >/dev/null 2>&1 || true
fi

# 3. Ensure safe runtime props (no spoofing, keeps native Pixel Spatial Audio)
resetprop -n ro.audio.ignore_effects false
resetprop -n persist.vendor.audio_fx.current dolby
resetprop -n ro.vendor.dolby.dax.version DAX3_3.8.5.20_r1
resetprop -n ro.dolby.mod_uuid false
resetprop -n ro.dolby.music_stream false
resetprop -n vendor.audio.dolby.ds2.enabled false
resetprop -n vendor.audio.dolby.ds2.hardbypass false

# 4. Start vendor.dolby.hardware.dms@2.0-service cleanly (NEVER kills audioserver on boot!)
DMS_BIN="/vendor/bin/hw/vendor.dolby.hardware.dms@2.0-service"
[ ! -x "$DMS_BIN" ] && DMS_BIN="$MODPATH/system/vendor/bin/hw/vendor.dolby.hardware.dms@2.0-service"

start_dms() {
  chmod 0755 "$DMS_BIN" 2>/dev/null
  chown 0:2000 "$DMS_BIN" 2>/dev/null
  killall vendor.dolby.hardware.dms@2.0-service 2>/dev/null
  sleep 1
  "$DMS_BIN" >/dev/null 2>&1 &
}

start_dms
sleep 3

ACTIVE_MODE="dynamic"
ACTIVE_EN="1"
[ -f "$BACKUP_DIR/config.env" ] && ACTIVE_MODE="$(grep '^MODE=' "$BACKUP_DIR/config.env" | head -n 1 | cut -d= -f2)"
[ -f "$BACKUP_DIR/config.env" ] && ACTIVE_EN="$(grep '^ENABLED=' "$BACKUP_DIR/config.env" | head -n 1 | cut -d= -f2)"
[ -z "$ACTIVE_MODE" ] && ACTIVE_MODE="dynamic"
[ -z "$ACTIVE_EN" ] && ACTIVE_EN="1"

# Push saved state once to live gapless AudioEffect bridge (zero audio pause)
if pm path "$QS_PKG" >/dev/null 2>&1; then
  am broadcast -a io.pixel7.dolby.qs.ACTION_APPLY -n "${QS_PKG}/.DolbyReceiver" \
    --ei enabled "$ACTIVE_EN" --es mode "$ACTIVE_MODE" >/dev/null 2>&1 || true
fi

DMS_PID="$(pidof vendor.dolby.hardware.dms@2.0-service)"
MOUNTED_EFFECTS=0
grep -q 'libswdap.so' /vendor/etc/audio_effects.xml 2>/dev/null && MOUNTED_EFFECTS=1
LSHAL_OK=0
lshal 2>/dev/null | grep -q 'vendor.dolby.hardware.dms@2.0::IDms/default' && LSHAL_OK=1

if [ "$MOUNTED_EFFECTS" -eq 0 ]; then
  update_desc "[WARN]" "audio_effects.xml not mounted (check magic_mount_rs)"
elif [ -z "$DMS_PID" ]; then
  update_desc "[WARN]" "DMS daemon stopped — tap Action/WebUI"
elif [ "$ACTIVE_EN" = "0" ]; then
  update_desc "[BYPASS]" "OFF · DMS PID $DMS_PID · SystemUI Safe"
elif [ "$LSHAL_OK" -eq 0 ]; then
  update_desc "[WARN]" "Mode: $ACTIVE_MODE | DMS PID $DMS_PID | VINTF pending"
else
  update_desc "[OK]" "ON · $ACTIVE_MODE | DMS PID $DMS_PID | Gapless Ready"
fi

# 5. Lightweight watchdog (keeps DMS alive, trips Safe Mode on repeated audioserver/SystemUI crashes)
LOG_STOPPED=0
LAST_AF_PID="$AF_PID_3"
LAST_UI_PID="$SYSUI_PID_3"
CRASH_CNT=0
while true; do
  sleep 25
  if [ "$LOG_STOPPED" -eq 0 ] && [ -f "$LOGFILE" ]; then
    SZ="$(du -k "$LOGFILE" 2>/dev/null | awk '{print $1}')"
    if [ "${SZ:-0}" -gt 64 ]; then
      exec 2>/dev/null
      set +x
      LOG_STOPPED=1
    fi
  fi
  CUR_AF="$(pidof audioserver)"
  CUR_UI="$(pidof com.android.systemui)"
  if { [ -n "$LAST_AF_PID" ] && [ "$CUR_AF" != "$LAST_AF_PID" ]; } || { [ -n "$LAST_UI_PID" ] && [ "$CUR_UI" != "$LAST_UI_PID" ]; }; then
    CRASH_CNT=$((CRASH_CNT + 1))
    if [ "$CRASH_CNT" -ge 3 ]; then
      trigger_safe_disable "Repeated SystemUI/audioserver restarts"
      break
    fi
  else
    CRASH_CNT=0
  fi
  LAST_AF_PID="$CUR_AF"
  LAST_UI_PID="$CUR_UI"
  [ -z "$(pidof vendor.dolby.hardware.dms@2.0-service)" ] && start_dms
  # Keep Always-On DolbyMonitorService alive while Dolby is enabled so AudioEffects never drop
  if [ "$(grep '^ENABLED=' "$BACKUP_DIR/config.env" 2>/dev/null | head -n 1 | cut -d= -f2)" != "0" ] && \
     [ "$(grep '^KEEP_ALIVE=' "$BACKUP_DIR/config.env" 2>/dev/null | head -n 1 | cut -d= -f2)" != "0" ]; then
    if pm path "$QS_PKG" >/dev/null 2>&1 && [ -z "$(pidof "$QS_PKG")" ]; then
      am start-foreground-service -n "${QS_PKG}/.DolbyMonitorService" >/dev/null 2>&1 || true
    fi
  fi
done
