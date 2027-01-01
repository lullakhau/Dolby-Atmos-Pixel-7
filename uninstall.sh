#!/system/bin/sh
# Dolby Atmos 64-bit Studio v8.0.0 Universal (Dev: PikaBhau) - uninstall.sh
LOGDIR="/data/adb/logs"
mkdir -p "$LOGDIR"
exec 2>"$LOGDIR/DolbyAtmosPixel7_uninstall.log"
set -x

rm -f /data/vendor/dolby/dax_sqlite3.db
rm -rf /data/adb/dolby_pixel7_backup
pm uninstall io.pixel7.dolby.qs >/dev/null 2>&1 || true
resetprop -p --delete persist.vendor.dolby.loglevel 2>/dev/null || true
