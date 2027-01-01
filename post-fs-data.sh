#!/system/bin/sh
# Dolby Atmos 64-bit Studio v3.0.0 - post-fs-data.sh
# Pure vendor-only SELinux contexts + 2-strike Anti-Bootloop Guard

MODPATH="${0%/*}"
LOGFILE="$MODPATH/debug-pfsd.log"
BACKUP_DIR="/data/adb/dolby_pixel7_backup"
BOOT_CNT_FILE="$BACKUP_DIR/.boot_attempts"
exec 2>"$LOGFILE"
set -x

# --- ANTI-BOOTLOOP GUARD (Stage 1: incomplete boots) ---
mkdir -p "$BACKUP_DIR"
BOOT_GUARD=1
[ -f "$MODPATH/config.env" ] && BOOT_GUARD="$(grep '^BOOT_GUARD=' "$MODPATH/config.env" | head -n 1 | cut -d= -f2)"
[ -z "$BOOT_GUARD" ] && BOOT_GUARD=1

if [ "$BOOT_GUARD" = "1" ]; then
  ATTEMPTS=0
  [ -f "$BOOT_CNT_FILE" ] && ATTEMPTS="$(cat "$BOOT_CNT_FILE" 2>/dev/null | tr -cd '0-9')"
  [ -z "$ATTEMPTS" ] && ATTEMPTS=0
  ATTEMPTS=$((ATTEMPTS + 1))
  echo "$ATTEMPTS" > "$BOOT_CNT_FILE"
  sync

  if [ "$ATTEMPTS" -ge 2 ]; then
    touch "$MODPATH/disable" "$MODPATH/skip_mount"
    sed -i 's|^description=.*|description=[SAFE-MODE] Auto-disabled after incomplete boot or SystemUI crash loop. Tap WebUI to re-arm.|' "$MODPATH/module.prop"
    rm -f "$BOOT_CNT_FILE"
    sync
    exit 0
  fi
fi

# Prepare /data/vendor/dolby directory
DOLBY_DATA=/data/vendor/dolby
mkdir -p "$DOLBY_DATA"
chown 1013:1013 "$DOLBY_DATA" 2>/dev/null || chown 0:0 "$DOLBY_DATA"
chmod 0770 "$DOLBY_DATA"
chcon u:object_r:vendor_data_file:s0 "$DOLBY_DATA" 2>/dev/null || true

# Apply proper vendor ownership & SELinux contexts (ONLY vendor/ — never touches webroot/ or /system/!)
if [ -d "$MODPATH/system/vendor" ]; then
  find "$MODPATH/system/vendor" -type d -exec chown 0:2000 {} + -exec chmod 0755 {} +
  find "$MODPATH/system/vendor" -type f -exec chown 0:0 {} + -exec chmod 0644 {} +
  chcon -R u:object_r:vendor_file:s0 "$MODPATH/system/vendor" 2>/dev/null || true
  [ -d "$MODPATH/system/vendor/etc" ] && chcon -R u:object_r:vendor_configs_file:s0 "$MODPATH/system/vendor/etc" 2>/dev/null || true
  for shim in libhidldlbs.so libutdlb.so; do
    [ -f "$MODPATH/system/vendor/lib64/$shim" ] && chcon u:object_r:same_process_hal_file:s0 "$MODPATH/system/vendor/lib64/$shim" 2>/dev/null || true
  done
  if [ -d "$MODPATH/system/vendor/bin" ]; then
    chmod 0751 "$MODPATH/system/vendor/bin"
    [ -d "$MODPATH/system/vendor/bin/hw" ] && chmod 0751 "$MODPATH/system/vendor/bin/hw"
    find "$MODPATH/system/vendor/bin" -type f -exec chown 0:2000 {} + -exec chmod 0755 {} +
  fi
fi
