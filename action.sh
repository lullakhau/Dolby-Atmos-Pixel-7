#!/system/bin/sh
# Dolby Atmos 64-bit (Pixel 7 / panther / gs201) - KernelSU Next Action Button
MODPATH="${0%/*}"
sh "$MODPATH/dolby_ctl.sh" diag

# If auto-disabled by Anti-Bootloop Guard, show recovery instruction
if [ -f "$MODPATH/disable" ] && [ -f "$MODPATH/skip_mount" ]; then
  echo " "
  echo "[!] Module is currently in SAFE-MODE (auto-disabled)."
  echo "    Open the WebUI and tap 'Re-Arm Module' to retry after fixing."
fi

# Restart DMS automatically if stopped and module is active
if [ ! -f "$MODPATH/disable" ] && [ -z "$(pidof vendor.dolby.hardware.dms@2.0-service)" ]; then
  echo " "
  echo "[*] DMS stopped — attempting live restart..."
  DMS_BIN="/vendor/bin/hw/vendor.dolby.hardware.dms@2.0-service"
  [ ! -x "$DMS_BIN" ] && DMS_BIN="$MODPATH/system/vendor/bin/hw/vendor.dolby.hardware.dms@2.0-service"
  "$DMS_BIN" >/dev/null 2>&1 &
  sleep 2
  echo "    New DMS PID: $(pidof vendor.dolby.hardware.dms@2.0-service || echo FAILED)"
fi
