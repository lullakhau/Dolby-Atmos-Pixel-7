#!/system/bin/sh
# Dolby Atmos 64-bit Studio v9.1.0 (Universal arm64) - Backend Controller
# DSP Base: Moto Edge 30 Ultra (eqs) DAX3_3.8.5.20_r1 (@ShadoV90 libswdap.so)
# Developer: PikaBhau
# Pure POSIX sh + awk (zero external deps on Android)

MODPATH="${0%/*}"
BACKUP_DIR="/data/adb/dolby_pixel7_backup"
[ -n "$DOLBY_MODPATH" ] && MODPATH="$DOLBY_MODPATH"
[ -n "$DOLBY_BACKUP_DIR" ] && BACKUP_DIR="$DOLBY_BACKUP_DIR"

CFG_BAK="$BACKUP_DIR/config.env"
CFG_MOD="$MODPATH/config.env"
APP_PROF_FILE="$BACKUP_DIR/app_profiles.json"
DEV_MEM_FILE="$BACKUP_DIR/device_memory.json"
STOCK_DAX="$BACKUP_DIR/dax-default.xml.stock"
MOD_DAX="$MODPATH/system/vendor/etc/dolby/dax-default.xml"
VENDOR_DAX="/vendor/etc/dolby/dax-default.xml"
EFFECTS_BAK="$BACKUP_DIR/audio_effects.xml.stock"
EFFECTS_MOD="$MODPATH/system/vendor/etc/audio_effects.xml"
QS_APK="$MODPATH/DolbyQSTile.apk"
QS_PKG="io.pixel7.dolby.qs"

clamp_int() {
  local val="$1" min="$2" max="$3" def="$4"
  case "$val" in
    ''|*[!0-9-]*) val="$def" ;;
  esac
  [ "$val" -lt "$min" ] && val="$min"
  [ "$val" -gt "$max" ] && val="$max"
  echo "$val"
}

norm_bool() {
  case "$1" in
    true|1|on|yes) echo "true" ;;
    *) echo "false" ;;
  esac
}

norm_mode() {
  case "$1" in
    cinema|movie) echo "movie" ;;
    voice|work) echo "work" ;;
    dynamic|music|game|casual|mood|bass|concert|night|flat|custom) echo "$1" ;;
    *) echo "dynamic" ;;
  esac
}

read_cfg_var() {
  local key="$1" def="$2" f=""
  [ -f "$CFG_MOD" ] && f="$CFG_MOD"
  [ -f "$CFG_BAK" ] && f="$CFG_BAK"
  if [ -n "$f" ]; then
    local v
    v="$(grep "^${key}=" "$f" 2>/dev/null | head -n 1 | cut -d= -f2-)"
    [ -n "$v" ] && { echo "$v"; return; }
  fi
  echo "$def"
}

json_escape() {
  printf '%s' "$1" | sed 's/\\/\\\\/g; s/"/\\"/g; s/\r//g' | awk 'BEGIN{ORS=""}{if(NR>1)printf "\\n"; print}'
}

detect_meta() {
  for m in magic_mount_rs meta-overlayfs hybrid_mount nomount; do
    if [ -d "/data/adb/modules/$m" ] && [ ! -f "/data/adb/modules/$m/disable" ] && [ ! -f "/data/adb/modules/$m/remove" ]; then
      echo "$m"
      return
    fi
  done
  echo "none"
}

mode_label() {
  case "$(norm_mode "$1")" in
    dynamic) echo "Dynamic" ;;
    movie)   echo "Movie/Video" ;;
    music)   echo "Music" ;;
    game)    echo "Game" ;;
    work)    echo "Work" ;;
    casual)  echo "Casual" ;;
    mood)    echo "Mood" ;;
    bass)    echo "Bass Extreme" ;;
    concert) echo "Concert Hall" ;;
    night)   echo "Night Mode" ;;
    flat)    echo "Studio Flat" ;;
    custom)  echo "Custom" ;;
    *)       echo "Dynamic" ;;
  esac
}

mode_profile_id() {
  case "$(norm_mode "$1")" in
    dynamic) echo 0 ;;
    movie)   echo 1 ;;
    music)   echo 2 ;;
    game)    echo 8 ;;
    work)    echo 9 ;;
    *)       echo 3 ;;
  esac
}

# Xiaomi Pad 7-caliber high-impact tuning presets (dramatic ON/OFF & unmistakable mode separation)
load_mode_preset() {
  local m
  m="$(norm_mode "$1")"
  MODE="$m"
  case "$m" in
    dynamic)
      BASS_ENABLE=true;  BASS_BOOST=256; BASS_CUTOFF=180; VIRTUAL_BASS=true
      VIRT_ENABLE=true;  SURROUND_BOOST=72; SURR_DEC=true; REVERB_SUPP=false
      VOL_LEV_ENABLE=true; VOL_LEV_AMT=6; VOLMAX_BOOST=128; CALIB_BOOST=48
      DIALOG_ENABLE=true; DIALOG_AMT=7; STEREO_WIDEN=96
      IEQ_ENABLE=true; IEQ_PRESET=2; IEQ_AMT=10
      GEQ_ENABLE=true; GEQ_CURVE="104,96,80,48,16,-8,-8,16,40,64,72,64,56,64,80,96,104,96,80,56"
      ;;
    movie)
      BASS_ENABLE=true;  BASS_BOOST=304; BASS_CUTOFF=200; VIRTUAL_BASS=true
      VIRT_ENABLE=true;  SURROUND_BOOST=96; SURR_DEC=true; REVERB_SUPP=false
      VOL_LEV_ENABLE=true; VOL_LEV_AMT=7; VOLMAX_BOOST=144; CALIB_BOOST=56
      DIALOG_ENABLE=true; DIALOG_AMT=14; STEREO_WIDEN=128
      IEQ_ENABLE=true; IEQ_PRESET=1; IEQ_AMT=12
      GEQ_ENABLE=true; GEQ_CURVE="144,136,112,72,24,-16,-32,-24,16,56,96,112,96,64,56,72,96,104,88,64"
      ;;
    music)
      BASS_ENABLE=true;  BASS_BOOST=272; BASS_CUTOFF=160; VIRTUAL_BASS=true
      VIRT_ENABLE=true;  SURROUND_BOOST=64; SURR_DEC=true; REVERB_SUPP=true
      VOL_LEV_ENABLE=true; VOL_LEV_AMT=4; VOLMAX_BOOST=120; CALIB_BOOST=48
      DIALOG_ENABLE=false; DIALOG_AMT=0; STEREO_WIDEN=108
      IEQ_ENABLE=true; IEQ_PRESET=3; IEQ_AMT=11
      GEQ_ENABLE=true; GEQ_CURVE="128,112,96,64,24,-16,-24,-8,16,40,56,64,72,88,96,104,112,104,88,64"
      ;;
    game)
      BASS_ENABLE=true;  BASS_BOOST=144; BASS_CUTOFF=140; VIRTUAL_BASS=false
      VIRT_ENABLE=true;  SURROUND_BOOST=96; SURR_DEC=true; REVERB_SUPP=true
      VOL_LEV_ENABLE=true; VOL_LEV_AMT=8; VOLMAX_BOOST=136; CALIB_BOOST=52
      DIALOG_ENABLE=true; DIALOG_AMT=12; STEREO_WIDEN=144
      IEQ_ENABLE=true; IEQ_PRESET=1; IEQ_AMT=12
      GEQ_ENABLE=true; GEQ_CURVE="-40,-32,-16,8,24,40,64,88,112,136,152,144,128,112,96,80,64,48,32,16"
      ;;
    work)
      BASS_ENABLE=false; BASS_BOOST=0;   BASS_CUTOFF=100; VIRTUAL_BASS=false
      VIRT_ENABLE=false; SURROUND_BOOST=0;  SURR_DEC=false; REVERB_SUPP=true
      VOL_LEV_ENABLE=true; VOL_LEV_AMT=9; VOLMAX_BOOST=128; CALIB_BOOST=44
      DIALOG_ENABLE=true; DIALOG_AMT=16; STEREO_WIDEN=0
      IEQ_ENABLE=true; IEQ_PRESET=1; IEQ_AMT=10
      GEQ_ENABLE=true; GEQ_CURVE="-144,-128,-96,-56,-16,32,80,120,152,152,144,128,96,56,16,-16,-48,-64,-80,-80"
      ;;
    casual)
      BASS_ENABLE=true;  BASS_BOOST=192; BASS_CUTOFF=160; VIRTUAL_BASS=true
      VIRT_ENABLE=true;  SURROUND_BOOST=48; SURR_DEC=true; REVERB_SUPP=false
      VOL_LEV_ENABLE=true; VOL_LEV_AMT=5; VOLMAX_BOOST=104; CALIB_BOOST=36
      DIALOG_ENABLE=true; DIALOG_AMT=6; STEREO_WIDEN=64
      IEQ_ENABLE=true; IEQ_PRESET=2; IEQ_AMT=8
      GEQ_ENABLE=true; GEQ_CURVE="72,64,56,36,16,0,0,16,32,48,48,40,32,32,40,48,48,40,28,16"
      ;;
    mood)
      BASS_ENABLE=true;  BASS_BOOST=288; BASS_CUTOFF=180; VIRTUAL_BASS=true
      VIRT_ENABLE=true;  SURROUND_BOOST=92; SURR_DEC=true; REVERB_SUPP=false
      VOL_LEV_ENABLE=true; VOL_LEV_AMT=5; VOLMAX_BOOST=128; CALIB_BOOST=48
      DIALOG_ENABLE=false; DIALOG_AMT=0; STEREO_WIDEN=152
      IEQ_ENABLE=true; IEQ_PRESET=3; IEQ_AMT=12
      GEQ_ENABLE=true; GEQ_CURVE="128,120,104,72,40,16,0,8,24,40,48,36,28,40,64,80,96,88,72,48"
      ;;
    bass)
      BASS_ENABLE=true;  BASS_BOOST=368; BASS_CUTOFF=220; VIRTUAL_BASS=true
      VIRT_ENABLE=true;  SURROUND_BOOST=56; SURR_DEC=true; REVERB_SUPP=false
      VOL_LEV_ENABLE=true; VOL_LEV_AMT=4; VOLMAX_BOOST=144; CALIB_BOOST=56
      DIALOG_ENABLE=false; DIALOG_AMT=0; STEREO_WIDEN=84
      IEQ_ENABLE=true; IEQ_PRESET=3; IEQ_AMT=12
      GEQ_ENABLE=true; GEQ_CURVE="192,184,168,144,112,64,24,-16,-24,-16,8,24,40,48,40,32,40,48,32,16"
      ;;
    concert)
      BASS_ENABLE=true;  BASS_BOOST=240; BASS_CUTOFF=180; VIRTUAL_BASS=true
      VIRT_ENABLE=true;  SURROUND_BOOST=96; SURR_DEC=true; REVERB_SUPP=false
      VOL_LEV_ENABLE=true; VOL_LEV_AMT=4; VOLMAX_BOOST=128; CALIB_BOOST=48
      DIALOG_ENABLE=false; DIALOG_AMT=0; STEREO_WIDEN=160
      IEQ_ENABLE=true; IEQ_PRESET=3; IEQ_AMT=11
      GEQ_ENABLE=true; GEQ_CURVE="112,104,88,64,40,16,8,24,48,64,64,48,40,56,80,96,112,104,88,64"
      ;;
    night)
      BASS_ENABLE=false; BASS_BOOST=64;  BASS_CUTOFF=120; VIRTUAL_BASS=false
      VIRT_ENABLE=true;  SURROUND_BOOST=32; SURR_DEC=true; REVERB_SUPP=true
      VOL_LEV_ENABLE=true; VOL_LEV_AMT=10; VOLMAX_BOOST=144; CALIB_BOOST=40
      DIALOG_ENABLE=true; DIALOG_AMT=14; STEREO_WIDEN=48
      IEQ_ENABLE=true; IEQ_PRESET=2; IEQ_AMT=9
      GEQ_ENABLE=true; GEQ_CURVE="-96,-80,-56,-24,0,16,40,64,88,96,88,72,56,40,16,-8,-24,-40,-48,-56"
      ;;
    flat)
      BASS_ENABLE=false; BASS_BOOST=0;   BASS_CUTOFF=120; VIRTUAL_BASS=false
      VIRT_ENABLE=false; SURROUND_BOOST=0;  SURR_DEC=false; REVERB_SUPP=false
      VOL_LEV_ENABLE=false; VOL_LEV_AMT=0; VOLMAX_BOOST=0; CALIB_BOOST=0
      DIALOG_ENABLE=false; DIALOG_AMT=0; STEREO_WIDEN=0
      IEQ_ENABLE=false; IEQ_PRESET=2; IEQ_AMT=0
      GEQ_ENABLE=false; GEQ_CURVE="0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0"
      ;;
    *)
      return 1
      ;;
  esac
  return 0
}

ensure_json_files() {
  mkdir -p "$BACKUP_DIR"
  [ -f "$APP_PROF_FILE" ] || echo '{}' > "$APP_PROF_FILE"
  [ -f "$DEV_MEM_FILE" ] || echo '{}' > "$DEV_MEM_FILE"
}

cmd_get_config() {
  local enabled mode endpoint bass_en bass_boost bass_cut vbass virt_en surr_boost surr_dec rev_supp
  local vl_en vl_amt vmax calib dlg_en dlg_amt stereo_w ieq_en ieq_pre ieq_amt geq_en geq_curve
  local stream_mode boot_guard live_reload auto_switch dev_mem
  enabled="$(read_cfg_var ENABLED 1)"
  mode="$(norm_mode "$(read_cfg_var MODE dynamic)")"
  endpoint="$(read_cfg_var ENDPOINT both)"
  bass_en="$(read_cfg_var BASS_ENABLE true)"
  bass_boost="$(read_cfg_var BASS_BOOST 256)"
  bass_cut="$(read_cfg_var BASS_CUTOFF 180)"
  vbass="$(read_cfg_var VIRTUAL_BASS true)"
  virt_en="$(read_cfg_var VIRT_ENABLE true)"
  surr_boost="$(read_cfg_var SURROUND_BOOST 72)"
  surr_dec="$(read_cfg_var SURR_DEC true)"
  rev_supp="$(read_cfg_var REVERB_SUPP false)"
  vl_en="$(read_cfg_var VOL_LEV_ENABLE true)"
  vl_amt="$(read_cfg_var VOL_LEV_AMT 6)"
  vmax="$(read_cfg_var VOLMAX_BOOST 128)"
  calib="$(read_cfg_var CALIB_BOOST 48)"
  dlg_en="$(read_cfg_var DIALOG_ENABLE true)"
  dlg_amt="$(read_cfg_var DIALOG_AMT 7)"
  stereo_w="$(read_cfg_var STEREO_WIDEN 96)"
  ieq_en="$(read_cfg_var IEQ_ENABLE true)"
  ieq_pre="$(read_cfg_var IEQ_PRESET 2)"
  ieq_amt="$(read_cfg_var IEQ_AMT 10)"
  geq_en="$(read_cfg_var GEQ_ENABLE true)"
  geq_curve="$(read_cfg_var GEQ_CURVE 104,96,80,48,16,-8,-8,16,40,64,72,64,56,64,80,96,104,96,80,56)"
  stream_mode="$(read_cfg_var STREAM_MODE 0)"
  boot_guard="$(read_cfg_var BOOT_GUARD 1)"
  live_reload="$(read_cfg_var LIVE_RELOAD 0)"
  safe_hr="$(read_cfg_var SAFE_HEADROOM 1)"
  keep_alive="$(read_cfg_var KEEP_ALIVE 1)"
  auto_hp="$(read_cfg_var AUTO_ENABLE_HP 0)"
  sp_mode="$(read_cfg_var SPATIAL_MODE standard)"
  snd_eng="$(read_cfg_var SOUND_ENGINE dolby)"
  adapt_snd="$(read_cfg_var ADAPT_SOUND off)"
  uhq_mode="$(read_cfg_var UHQ_MODE off)"
  boost_dlg="$(read_cfg_var BOOST_DIALOGUE false)"
  loud_norm="$(read_cfg_var LOUDNESS_NORM false)"
  ep_match="$(read_cfg_var EARPHONE_MATCH standard)"
  lr_bal="$(read_cfg_var LR_BALANCE 0)"
  auto_switch="$(read_cfg_var AUTO_SWITCH 0)"
  dev_mem="$(read_cfg_var DEVICE_MEMORY 0)"

  cat <<EOF
{"enabled":$enabled,"mode":"$mode","modeLabel":"$(mode_label "$mode")","profileId":$(mode_profile_id "$mode"),"endpoint":"$endpoint","bassEnable":$bass_en,"bassBoost":$bass_boost,"bassCutoff":$bass_cut,"virtualBass":$vbass,"virtEnable":$virt_en,"surroundBoost":$surr_boost,"surrDec":$surr_dec,"reverbSupp":$rev_supp,"volLevEnable":$vl_en,"volLevAmt":$vl_amt,"volmaxBoost":$vmax,"calibBoost":$calib,"dialogEnable":$dlg_en,"dialogAmt":$dlg_amt,"stereoWiden":$stereo_w,"ieqEnable":$ieq_en,"ieqPreset":$ieq_pre,"ieqAmt":$ieq_amt,"geqEnable":$geq_en,"geqCurve":"$geq_curve","streamMode":$stream_mode,"bootGuard":$boot_guard,"liveReload":$live_reload,"safeHeadroom":$safe_hr,"keepAlive":$keep_alive,"autoEnableHp":$auto_hp,"spatialMode":"$sp_mode","soundEngine":"$snd_eng","adaptSound":"$adapt_snd","uhqMode":"$uhq_mode","boostDialogue":$boost_dlg,"loudnessNorm":$loud_norm,"earphoneMatch":"$ep_match","lrBalance":$lr_bal,"autoSwitch":$auto_switch,"deviceMemory":$dev_mem}
EOF
}

cmd_status() {
  ensure_json_files
  local dev model rel sdk abi sel meta dms_pid sysui_pid af_pid effects_ok lshal_ok af_ok safe_mode attempts qs_installed
  dev="$(getprop ro.product.device 2>/dev/null)"
  model="$(getprop ro.product.model 2>/dev/null)"
  rel="$(getprop ro.build.version.release 2>/dev/null)"
  sdk="$(getprop ro.build.version.sdk 2>/dev/null)"
  abi="$(getprop ro.product.cpu.abi 2>/dev/null)"
  sel="$(getenforce 2>/dev/null || echo unknown)"
  meta="$(detect_meta)"
  dms_pid="$(pidof vendor.dolby.hardware.dms@2.0-service 2>/dev/null)"
  sysui_pid="$(pidof com.android.systemui 2>/dev/null)"
  af_pid="$(pidof audioserver 2>/dev/null)"
  effects_ok=false
  grep -q 'libswdap.so' /vendor/etc/audio_effects.xml 2>/dev/null && effects_ok=true
  lshal_ok=false
  lshal 2>/dev/null | grep -q 'vendor.dolby.hardware.dms@2.0::IDms/default' && lshal_ok=true
  af_ok=false
  dumpsys media.audio_flinger 2>/dev/null | grep -qiE 'dap_mod|libswdap|9d4921da' && af_ok=true
  safe_mode=false
  [ -f "$MODPATH/disable" ] && [ -f "$MODPATH/skip_mount" ] && safe_mode=true
  qs_installed=false
  pm path "$QS_PKG" >/dev/null 2>&1 && qs_installed=true
  attempts=0
  [ -f "$BACKUP_DIR/.boot_attempts" ] && attempts="$(cat "$BACKUP_DIR/.boot_attempts" 2>/dev/null | tr -cd '0-9')"
  [ -z "$attempts" ] && attempts=0
  local cfg app_prof dev_mem
  cfg="$(cmd_get_config)"
  app_prof="$(cat "$APP_PROF_FILE" 2>/dev/null)"
  [ -z "$app_prof" ] && app_prof="{}"
  dev_mem="$(cat "$DEV_MEM_FILE" 2>/dev/null)"
  [ -z "$dev_mem" ] && dev_mem="{}"

  printf '{"version":"9.1.0","dspBase":"Moto DAX3 3.8.5.20","developer":"PikaBhau","device":"%s","model":"%s","android":"%s","sdk":"%s","abi":"%s","selinux":"%s","metamodule":"%s","dmsPid":"%s","sysuiPid":"%s","afPid":"%s","effectsMounted":%s,"vintfActive":%s,"audioFlingerLoaded":%s,"qsInstalled":%s,"safeMode":%s,"bootAttempts":%s,"config":%s,"appProfiles":%s,"deviceMemoryMap":%s}\n' \
    "$(json_escape "$dev")" "$(json_escape "$model")" "$(json_escape "$rel")" "$(json_escape "$sdk")" \
    "$(json_escape "$abi")" "$(json_escape "$sel")" "$(json_escape "$meta")" "$(json_escape "$dms_pid")" \
    "$(json_escape "$sysui_pid")" "$(json_escape "$af_pid")" "$effects_ok" "$lshal_ok" "$af_ok" \
    "$qs_installed" "$safe_mode" "$attempts" "$cfg" "$app_prof" "$dev_mem"
}

# Patch ALL 8 profiles (0..7), ALL 8 GEQ presets (0..7), AND remove Sony Xperia 5 V speaker-specific chokers!
patch_dax_xml() {
  local src="$1" dst="$2"
  local enabled_flag="$3"
  local endpoint="$4" bass_en="$5" bass_boost="$6" bass_cut="$7" vbass="$8"
  local virt_en="$9" surr_boost="${10}" surr_dec="${11}" rev_supp="${12}"
  local vl_en="${13}" vl_amt="${14}" vmax="${15}" calib="${16}"
  local dlg_en="${17}" dlg_amt="${18}" ieq_en="${19}" ieq_pre="${20}" ieq_amt="${21}"
  local geq_en="${22}" geq_curve="${23}"
  local tmp="${dst}.tmp.$$"

  local vol_modeler="true" vl_out="-192" vb_gain="64" vb_sub='harmonic_2="0" harmonic_3="-64" harmonic_4="-128"'
  local spk_vm_cal="64"
  if [ "$enabled_flag" = "0" ] || [ "$vmax" = "0" -a "$calib" = "0" ]; then
    vol_modeler="false"
    vl_out="-256"
    vb_gain="0"
    vb_sub='harmonic_2="-32" harmonic_3="-144" harmonic_4="-192"'
    spk_vm_cal="0"
  fi

  awk \
    -v ep_target="$endpoint" \
    -v bass_en="$bass_en" \
    -v bass_boost="$bass_boost" \
    -v bass_cut="$bass_cut" \
    -v vbass="$vbass" \
    -v vb_gain="$vb_gain" \
    -v vb_sub="$vb_sub" \
    -v virt_en="$virt_en" \
    -v surr_boost="$surr_boost" \
    -v surr_dec="$surr_dec" \
    -v rev_supp="$rev_supp" \
    -v vl_en="$vl_en" \
    -v vl_amt="$vl_amt" \
    -v vl_out="$vl_out" \
    -v vol_modeler="$vol_modeler" \
    -v vmax="$vmax" \
    -v calib="$calib" \
    -v spk_vm_cal="$spk_vm_cal" \
    -v dlg_en="$dlg_en" \
    -v dlg_amt="$dlg_amt" \
    -v ieq_en="$ieq_en" \
    -v ieq_pre="$ieq_pre" \
    -v ieq_amt="$ieq_amt" \
    -v geq_en="$geq_en" \
    -v geq_curve="$geq_curve" '
  function ep_matches(ep) {
    if (ep_target == "both") return (ep == "speaker" || ep == "headphone" || ep == "other")
    return (ep == ep_target)
  }
  function set_val(line, newval) {
    sub(/value="[^"]*"/, "value=\"" newval "\"", line)
    return line
  }
  BEGIN {
    n = split(geq_curve, g, ",")
    for (i = 1; i <= 20; i++) {
      if (i > n || g[i] == "") g[i] = 0
    }
    in_profile = 0
    in_ep = ""
    in_tuning_ep = ""
    in_geq_preset = 0
    band_idx = 0
  }
  {
    line = $0

    if (line ~ /<profile id="[0-9]"/) in_profile = 1
    if (line ~ /<\/profile>/) { in_profile = 0; in_ep = "" }

    if (in_profile && match(line, /<endpoint_type id="[^"]+"/)) {
      s = substr(line, RSTART, RLENGTH)
      sub(/.*id="/, "", s); sub(/".*/, "", s)
      in_ep = s
    } else if (line ~ /<\/endpoint_type>/) {
      in_ep = ""
    }

    if (match(line, /<tuning [^>]*endpoint_type="[^"]+"/)) {
      s = substr(line, RSTART, RLENGTH)
      sub(/.*endpoint_type="/, "", s); sub(/".*/, "", s)
      in_tuning_ep = s
    } else if (line ~ /<\/tuning>/) {
      in_tuning_ep = ""
    }

    if (line ~ /<preset id="[0-9]" type="geq">/) {
      in_geq_preset = 1
      band_idx = 0
    } else if (line ~ /<\/preset>/) {
      in_geq_preset = 0
    }

    # Profile-level parameters
    if (in_profile && in_ep == "") {
      if (line ~ /<reverb-suppression-enable /) line = set_val(line, rev_supp)
      else if (line ~ /<mi-adaptive-virtualizer-steering-enable /) line = set_val(line, virt_en)
      else if (line ~ /<volume-modeler-enable /) line = set_val(line, vol_modeler)
    }

    # Endpoint-level parameters
    if (in_profile && in_ep != "" && ep_matches(in_ep)) {
      if (line ~ /<include ieq_preset="/) sub(/ieq_preset="[^"]*"/, "ieq_preset=\"" ieq_pre "\"", line)
      else if (line ~ /<ieq-enable /) line = set_val(line, ieq_en)
      else if (line ~ /<ieq-amount /) line = set_val(line, ieq_amt)
      else if (line ~ /<calibration-boost /) line = set_val(line, calib)
      else if (line ~ /<dialog-enhancer-enable /) line = set_val(line, dlg_en)
      else if (line ~ /<dialog-enhancer-amount /) line = set_val(line, dlg_amt)
      else if (line ~ /<surround-decoder-enable /) line = set_val(line, surr_dec)
      else if (line ~ /<surround-boost /) line = set_val(line, surr_boost)
      else if (line ~ /<volmax-boost /) line = set_val(line, vmax)
      else if (line ~ /<volume-leveler-enable /) line = set_val(line, vl_en)
      else if (line ~ /<volume-leveler-amount /) line = set_val(line, vl_amt)
      else if (line ~ /<volume-leveler-out-target /) line = set_val(line, vl_out)
      else if (line ~ /<graphic-equalizer-enable /) line = set_val(line, geq_en)
      else if (line ~ /<virtualizer-enable /) line = set_val(line, virt_en)
      else if (line ~ /<bass-enhancer-enable /) line = set_val(line, bass_en)
      else if (line ~ /<virtual-bass-process-enable /) line = set_val(line, vbass)
    }

    # De-choke Sony Xperia 5 V speaker tuning & apply clean Pixel 7 high-impact tuning
    if (in_tuning_ep != "") {
      if (in_tuning_ep == "speaker") {
        if (line ~ /<complex-equalizer-enable /) line = set_val(line, "false")
        else if (line ~ /<audio-optimizer-enable /) line = set_val(line, "false")
        else if (line ~ /<bass-mbdrc-enable /) line = set_val(line, "false")
        else if (line ~ /<regulator-speaker-dist-enable /) line = set_val(line, "false")
        else if (line ~ /<volume-modeler-calibration /) line = set_val(line, spk_vm_cal)
      }
      if (ep_matches(in_tuning_ep)) {
        if (line ~ /<bass-enhancer-boost /) line = set_val(line, bass_boost)
        else if (line ~ /<bass-enhancer-cutoff-frequency /) line = set_val(line, bass_cut)
        else if (line ~ /<virtual-bass-overall-gain /) line = set_val(line, vb_gain)
        else if (line ~ /<virtual-bass-subgains /) line = "      <virtual-bass-subgains " vb_sub "/>"
      }
    }

    # Patch all 20 GEQ bands across presets 0..7 (1/16 dB units: -192..192)
    if (in_geq_preset && line ~ /<band_geq /) {
      band_idx++
      if (band_idx >= 1 && band_idx <= 20) {
        sub(/gain="[^"]*"/, "gain=\"" g[band_idx] "\"", line)
      }
    }

    print line
  }
  ' "$src" > "$tmp" || { rm -f "$tmp"; exit 1; }

  if ! grep -q '</device_data>' "$tmp" || ! grep -q '<bass-enhancer-boost ' "$tmp" || ! grep -q '<band_geq ' "$tmp"; then
    rm -f "$tmp"
    echo "ERROR: Patched dax-default.xml failed sanity check!" >&2
    exit 1
  fi
  mv -f "$tmp" "$dst"
}

sanitize_geq_curve() {
  local raw="$1" out="" cnt=0
  IFS=','
  for v in $raw; do
    v="$(clamp_int "$v" -192 192 0)"
    if [ "$cnt" -eq 0 ]; then out="$v"; else out="$out,$v"; fi
    cnt=$((cnt + 1))
    [ "$cnt" -ge 20 ] && break
  done
  unset IFS
  while [ "$cnt" -lt 20 ]; do
    if [ "$cnt" -eq 0 ]; then out="0"; else out="$out,0"; fi
    cnt=$((cnt + 1))
  done
  echo "$out"
}

write_cfg() {
  mkdir -p "$BACKUP_DIR"
  cat > "$CFG_BAK" <<EOF
ENABLED=$ENABLED
MODE=$MODE
ENDPOINT=$ENDPOINT
BASS_ENABLE=$BASS_ENABLE
BASS_BOOST=$BASS_BOOST
BASS_CUTOFF=$BASS_CUTOFF
VIRTUAL_BASS=$VIRTUAL_BASS
VIRT_ENABLE=$VIRT_ENABLE
SURROUND_BOOST=$SURROUND_BOOST
SURR_DEC=$SURR_DEC
REVERB_SUPP=$REVERB_SUPP
VOL_LEV_ENABLE=$VOL_LEV_ENABLE
VOL_LEV_AMT=$VOL_LEV_AMT
VOLMAX_BOOST=$VOLMAX_BOOST
CALIB_BOOST=$CALIB_BOOST
DIALOG_ENABLE=$DIALOG_ENABLE
DIALOG_AMT=$DIALOG_AMT
STEREO_WIDEN=$STEREO_WIDEN
IEQ_ENABLE=$IEQ_ENABLE
IEQ_PRESET=$IEQ_PRESET
IEQ_AMT=$IEQ_AMT
GEQ_ENABLE=$GEQ_ENABLE
GEQ_CURVE=$GEQ_CURVE
STREAM_MODE=$STREAM_MODE
BOOT_GUARD=$BOOT_GUARD
LIVE_RELOAD=$LIVE_RELOAD
SAFE_HEADROOM=$SAFE_HEADROOM
KEEP_ALIVE=$KEEP_ALIVE
AUTO_ENABLE_HP=$AUTO_ENABLE_HP
SPATIAL_MODE=$SPATIAL_MODE
SOUND_ENGINE=$SOUND_ENGINE
ADAPT_SOUND=$ADAPT_SOUND
UHQ_MODE=$UHQ_MODE
BOOST_DIALOGUE=$BOOST_DIALOGUE
LOUDNESS_NORM=$LOUDNESS_NORM
EARPHONE_MATCH=$EARPHONE_MATCH
LR_BALANCE=$LR_BALANCE
AUTO_SWITCH=$AUTO_SWITCH
DEVICE_MEMORY=$DEVICE_MEMORY
EOF
  cp -af "$CFG_BAK" "$CFG_MOD"
}

apply_xml_from_vars() {
  [ ! -f "$STOCK_DAX" ] && [ -f "$MOD_DAX" ] && cp -af "$MOD_DAX" "$STOCK_DAX"
  [ -f "$STOCK_DAX" ] || { echo '{"ok":false,"error":"Missing stock dax-default.xml backup"}'; return 1; }
  mkdir -p "$(dirname "$MOD_DAX")"

  if [ "$ENABLED" = "0" ]; then
    patch_dax_xml "$STOCK_DAX" "$MOD_DAX" "0" \
      "both" "false" "0" "120" "false" \
      "false" "0" "false" "false" \
      "false" "0" "0" "0" \
      "false" "0" "false" "2" "0" \
      "false" "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0"
  else
    patch_dax_xml "$STOCK_DAX" "$MOD_DAX" "1" \
      "$ENDPOINT" "$BASS_ENABLE" "$BASS_BOOST" "$BASS_CUTOFF" "$VIRTUAL_BASS" \
      "$VIRT_ENABLE" "$SURROUND_BOOST" "$SURR_DEC" "$REVERB_SUPP" \
      "$VOL_LEV_ENABLE" "$VOL_LEV_AMT" "$VOLMAX_BOOST" "$CALIB_BOOST" \
      "$DIALOG_ENABLE" "$DIALOG_AMT" "$IEQ_ENABLE" "$IEQ_PRESET" "$IEQ_AMT" \
      "$GEQ_ENABLE" "$GEQ_CURVE"
  fi
}

update_module_prop() {
  local pid status_txt
  pid="$(pidof vendor.dolby.hardware.dms@2.0-service 2>/dev/null)"
  if [ "$ENABLED" = "1" ]; then
    status_txt="[OK] ON · $(mode_label "$MODE") ($ENDPOINT) · DMS PID ${pid:-starting}"
  else
    status_txt="[BYPASS] OFF · Transparent Audio · DMS PID ${pid:-starting}"
  fi
  sed -i "s|^description=.*|description=Zero-priv-app 64-bit Dolby Atmos DAX3 Studio by PikaBhau (Universal arm64). Status: ${status_txt}|" "$MODPATH/module.prop" 2>/dev/null || true
}

# GAPLESS live switch via AudioEffect Binder IPC (ZERO audio pause, ZERO audioserver kill!)
notify_qs_bridge() {
  [ "${DOLBY_OFFLINE_TEST:-0}" = "1" ] && return 0
  if pm path "$QS_PKG" >/dev/null 2>&1; then
    am broadcast \
      -a io.pixel7.dolby.qs.ACTION_APPLY \
      -n "${QS_PKG}/.DolbyReceiver" \
      --ei enabled "$ENABLED" \
      --es mode "$MODE" \
      --ei profile "$(mode_profile_id "$MODE")" \
      --ez bass_enable "$BASS_ENABLE" \
      --ez virt_enable "$VIRT_ENABLE" \
      --ez vol_lev_enable "$VOL_LEV_ENABLE" \
      --ez dialog_enable "$DIALOG_ENABLE" \
      --ei dialog_amt "$DIALOG_AMT" \
      --ei stereo_widen "$STEREO_WIDEN" \
      --ei ieq_preset "$IEQ_PRESET" \
      --ez geq_enable "$GEQ_ENABLE" \
      --es geq_curve "$GEQ_CURVE" \
      --ez auto_switch "$([ "$AUTO_SWITCH" = "1" ] && echo true || echo false)" \
      --ez device_memory "$([ "$DEVICE_MEMORY" = "1" ] && echo true || echo false)" \
      >/dev/null 2>&1 || true
  fi
}

reload_dolby_live() {
  [ "${DOLBY_OFFLINE_TEST:-0}" = "1" ] && return 0

  chcon u:object_r:vendor_configs_file:s0 "$MOD_DAX" 2>/dev/null || true
  chmod 0644 "$MOD_DAX" 2>/dev/null || true

  # 1. Instant gapless Binder IPC (< 5 ms, zero audio pause!)
  notify_qs_bridge

  # 2. Only hard-restart audio HAL if user EXPLICITLY enabled legacy hard reload
  if [ "$LIVE_RELOAD" = "1" ]; then
    if [ -f "$VENDOR_DAX" ] && ! cmp -s "$MOD_DAX" "$VENDOR_DAX" 2>/dev/null; then
      umount "$VENDOR_DAX" 2>/dev/null || true
      mount -o bind "$MOD_DAX" "$VENDOR_DAX" 2>/dev/null || true
    fi
    rm -f /data/vendor/dolby/dax_sqlite3.db
    DMS_BIN="/vendor/bin/hw/vendor.dolby.hardware.dms@2.0-service"
    [ ! -x "$DMS_BIN" ] && DMS_BIN="$MODPATH/system/vendor/bin/hw/vendor.dolby.hardware.dms@2.0-service"
    killall vendor.dolby.hardware.dms@2.0-service 2>/dev/null || true
    sleep 1
    [ -x "$DMS_BIN" ] && "$DMS_BIN" >/dev/null 2>&1 &
    sleep 1
    killall android.hardware.audio.service audioserver 2>/dev/null || true
    sleep 1
  fi

  update_module_prop
}

load_current_vars() {
  ENABLED="$(clamp_int "$(read_cfg_var ENABLED 1)" 0 1 1)"
  MODE="$(norm_mode "$(read_cfg_var MODE dynamic)")"
  ENDPOINT="$(read_cfg_var ENDPOINT both)"
  BASS_ENABLE="$(norm_bool "$(read_cfg_var BASS_ENABLE true)")"
  BASS_BOOST="$(clamp_int "$(read_cfg_var BASS_BOOST 256)" 0 384 256)"
  BASS_CUTOFF="$(clamp_int "$(read_cfg_var BASS_CUTOFF 180)" 40 400 180)"
  VIRTUAL_BASS="$(norm_bool "$(read_cfg_var VIRTUAL_BASS true)")"
  VIRT_ENABLE="$(norm_bool "$(read_cfg_var VIRT_ENABLE true)")"
  SURROUND_BOOST="$(clamp_int "$(read_cfg_var SURROUND_BOOST 72)" 0 96 72)"
  SURR_DEC="$(norm_bool "$(read_cfg_var SURR_DEC true)")"
  REVERB_SUPP="$(norm_bool "$(read_cfg_var REVERB_SUPP false)")"
  VOL_LEV_ENABLE="$(norm_bool "$(read_cfg_var VOL_LEV_ENABLE true)")"
  VOL_LEV_AMT="$(clamp_int "$(read_cfg_var VOL_LEV_AMT 6)" 0 10 6)"
  VOLMAX_BOOST="$(clamp_int "$(read_cfg_var VOLMAX_BOOST 128)" 0 192 128)"
  CALIB_BOOST="$(clamp_int "$(read_cfg_var CALIB_BOOST 48)" 0 96 48)"
  DIALOG_ENABLE="$(norm_bool "$(read_cfg_var DIALOG_ENABLE true)")"
  DIALOG_AMT="$(clamp_int "$(read_cfg_var DIALOG_AMT 7)" 0 16 7)"
  STEREO_WIDEN="$(clamp_int "$(read_cfg_var STEREO_WIDEN 96)" 0 160 96)"
  IEQ_ENABLE="$(norm_bool "$(read_cfg_var IEQ_ENABLE true)")"
  IEQ_PRESET="$(clamp_int "$(read_cfg_var IEQ_PRESET 2)" 1 3 2)"
  IEQ_AMT="$(clamp_int "$(read_cfg_var IEQ_AMT 10)" 0 16 10)"
  GEQ_ENABLE="$(norm_bool "$(read_cfg_var GEQ_ENABLE true)")"
  GEQ_CURVE="$(sanitize_geq_curve "$(read_cfg_var GEQ_CURVE 104,96,80,48,16,-8,-8,16,40,64,72,64,56,64,80,96,104,96,80,56)")"
  STREAM_MODE="$(clamp_int "$(read_cfg_var STREAM_MODE 0)" 0 2 0)"
  BOOT_GUARD="$(clamp_int "$(read_cfg_var BOOT_GUARD 1)" 0 1 1)"
  LIVE_RELOAD="$(clamp_int "$(read_cfg_var LIVE_RELOAD 0)" 0 1 0)"
  SAFE_HEADROOM="$(clamp_int "$(read_cfg_var SAFE_HEADROOM 1)" 0 1 1)"
  KEEP_ALIVE="$(clamp_int "$(read_cfg_var KEEP_ALIVE 1)" 0 1 1)"
  AUTO_ENABLE_HP="$(clamp_int "$(read_cfg_var AUTO_ENABLE_HP 0)" 0 1 0)"
  SPATIAL_MODE="$(read_cfg_var SPATIAL_MODE standard)"
  SOUND_ENGINE="$(read_cfg_var SOUND_ENGINE dolby)"
  ADAPT_SOUND="$(read_cfg_var ADAPT_SOUND off)"
  UHQ_MODE="$(read_cfg_var UHQ_MODE off)"
  BOOST_DIALOGUE="$(norm_bool "$(read_cfg_var BOOST_DIALOGUE false)")"
  LOUDNESS_NORM="$(norm_bool "$(read_cfg_var LOUDNESS_NORM false)")"
  EARPHONE_MATCH="$(read_cfg_var EARPHONE_MATCH standard)"
  LR_BALANCE="$(clamp_int "$(read_cfg_var LR_BALANCE 0)" -10 10 0)"
  AUTO_SWITCH="$(clamp_int "$(read_cfg_var AUTO_SWITCH 0)" 0 1 0)"
  DEVICE_MEMORY="$(clamp_int "$(read_cfg_var DEVICE_MEMORY 0)" 0 1 0)"
}

cmd_apply() {
  load_current_vars
  local infile="${1:-}"
  if [ -n "$infile" ] && [ -f "$infile" ]; then
    . "$infile"
  else
    while IFS='=' read -r k v; do
      [ -z "$k" ] && continue
      case "$k" in
        ENABLED) ENABLED="$v" ;;
        MODE) MODE="$v" ;;
        ENDPOINT) ENDPOINT="$v" ;;
        BASS_ENABLE) BASS_ENABLE="$v" ;;
        BASS_BOOST) BASS_BOOST="$v" ;;
        BASS_CUTOFF) BASS_CUTOFF="$v" ;;
        VIRTUAL_BASS) VIRTUAL_BASS="$v" ;;
        VIRT_ENABLE) VIRT_ENABLE="$v" ;;
        SURROUND_BOOST) SURROUND_BOOST="$v" ;;
        SURR_DEC) SURR_DEC="$v" ;;
        REVERB_SUPP) REVERB_SUPP="$v" ;;
        VOL_LEV_ENABLE) VOL_LEV_ENABLE="$v" ;;
        VOL_LEV_AMT) VOL_LEV_AMT="$v" ;;
        VOLMAX_BOOST) VOLMAX_BOOST="$v" ;;
        CALIB_BOOST) CALIB_BOOST="$v" ;;
        DIALOG_ENABLE) DIALOG_ENABLE="$v" ;;
        DIALOG_AMT) DIALOG_AMT="$v" ;;
        STEREO_WIDEN) STEREO_WIDEN="$v" ;;
        IEQ_ENABLE) IEQ_ENABLE="$v" ;;
        IEQ_PRESET) IEQ_PRESET="$v" ;;
        IEQ_AMT) IEQ_AMT="$v" ;;
        GEQ_ENABLE) GEQ_ENABLE="$v" ;;
        GEQ_CURVE) GEQ_CURVE="$v" ;;
        STREAM_MODE) STREAM_MODE="$v" ;;
        SAFE_HEADROOM) SAFE_HEADROOM="$v" ;;
        KEEP_ALIVE) KEEP_ALIVE="$v" ;;
        AUTO_ENABLE_HP) AUTO_ENABLE_HP="$v" ;;
        SPATIAL_MODE) SPATIAL_MODE="$v" ;;
        SOUND_ENGINE) SOUND_ENGINE="$v" ;;
        ADAPT_SOUND) ADAPT_SOUND="$v" ;;
        UHQ_MODE) UHQ_MODE="$v" ;;
        BOOST_DIALOGUE) BOOST_DIALOGUE="$v" ;;
        LOUDNESS_NORM) LOUDNESS_NORM="$v" ;;
        EARPHONE_MATCH) EARPHONE_MATCH="$v" ;;
        LR_BALANCE) LR_BALANCE="$v" ;;
        BOOT_GUARD) BOOT_GUARD="$v" ;;
        LIVE_RELOAD) LIVE_RELOAD="$v" ;;
        AUTO_SWITCH) AUTO_SWITCH="$v" ;;
        DEVICE_MEMORY) DEVICE_MEMORY="$v" ;;
      esac
    done
  fi

  MODE="$(norm_mode "$MODE")"
  case "$ENDPOINT" in
    speaker|headphone|both) ;;
    *) ENDPOINT="both" ;;
  esac
  ENABLED="$(clamp_int "$ENABLED" 0 1 1)"
  BASS_ENABLE="$(norm_bool "$BASS_ENABLE")"
  BASS_BOOST="$(clamp_int "$BASS_BOOST" 0 384 256)"
  BASS_CUTOFF="$(clamp_int "$BASS_CUTOFF" 40 400 180)"
  VIRTUAL_BASS="$(norm_bool "$VIRTUAL_BASS")"
  VIRT_ENABLE="$(norm_bool "$VIRT_ENABLE")"
  SURROUND_BOOST="$(clamp_int "$SURROUND_BOOST" 0 96 72)"
  SURR_DEC="$(norm_bool "$SURR_DEC")"
  REVERB_SUPP="$(norm_bool "$REVERB_SUPP")"
  VOL_LEV_ENABLE="$(norm_bool "$VOL_LEV_ENABLE")"
  VOL_LEV_AMT="$(clamp_int "$VOL_LEV_AMT" 0 10 6)"
  VOLMAX_BOOST="$(clamp_int "$VOLMAX_BOOST" 0 192 128)"
  CALIB_BOOST="$(clamp_int "$CALIB_BOOST" 0 96 48)"
  DIALOG_ENABLE="$(norm_bool "$DIALOG_ENABLE")"
  DIALOG_AMT="$(clamp_int "$DIALOG_AMT" 0 16 7)"
  STEREO_WIDEN="$(clamp_int "$STEREO_WIDEN" 0 160 96)"
  IEQ_ENABLE="$(norm_bool "$IEQ_ENABLE")"
  IEQ_PRESET="$(clamp_int "$IEQ_PRESET" 1 3 2)"
  IEQ_AMT="$(clamp_int "$IEQ_AMT" 0 16 10)"
  GEQ_ENABLE="$(norm_bool "$GEQ_ENABLE")"
  GEQ_CURVE="$(sanitize_geq_curve "$GEQ_CURVE")"
  STREAM_MODE="$(clamp_int "$STREAM_MODE" 0 2 0)"
  BOOT_GUARD="$(clamp_int "$BOOT_GUARD" 0 1 1)"
  LIVE_RELOAD="$(clamp_int "$LIVE_RELOAD" 0 1 0)"
  BOOST_DIALOGUE="$(norm_bool "$BOOST_DIALOGUE")"
  LOUDNESS_NORM="$(norm_bool "$LOUDNESS_NORM")"
  LR_BALANCE="$(clamp_int "$LR_BALANCE" -10 10 0)"
  AUTO_SWITCH="$(clamp_int "$AUTO_SWITCH" 0 1 0)"
  DEVICE_MEMORY="$(clamp_int "$DEVICE_MEMORY" 0 1 0)"

  write_cfg
  apply_xml_from_vars || exit 1

  if [ -f "$EFFECTS_BAK" ] && [ -f "$MODPATH/patch_audio_effects.sh" ]; then
    sh "$MODPATH/patch_audio_effects.sh" "$EFFECTS_BAK" "$EFFECTS_MOD" "$STREAM_MODE" 2>/dev/null || true
    chcon u:object_r:vendor_configs_file:s0 "$EFFECTS_MOD" 2>/dev/null || true
  fi

  reload_dolby_live
  if [ "$ENABLED" = "1" ]; then
    printf '{"ok":true,"enabled":1,"mode":"%s","modeLabel":"%s","endpoint":"%s","gapless":%s,"message":"%s applied"}\n' \
      "$MODE" "$(mode_label "$MODE")" "$ENDPOINT" "$([ "$LIVE_RELOAD" = "0" ] && echo true || echo false)" "$(mode_label "$MODE")"
  else
    printf '{"ok":true,"enabled":0,"mode":"%s","modeLabel":"%s","gapless":%s,"message":"Dolby Atmos Off"}\n' \
      "$MODE" "$(mode_label "$MODE")" "$([ "$LIVE_RELOAD" = "0" ] && echo true || echo false)"
  fi
}

cmd_toggle() {
  load_current_vars
  if [ "$ENABLED" = "1" ]; then
    ENABLED=0
  else
    ENABLED=1
  fi
  write_cfg
  apply_xml_from_vars || exit 1
  reload_dolby_live
  if [ "$ENABLED" = "1" ]; then
    printf '{"ok":true,"enabled":1,"mode":"%s","modeLabel":"%s","message":"Dolby Atmos On · %s"}\n' \
      "$MODE" "$(mode_label "$MODE")" "$(mode_label "$MODE")"
  else
    printf '{"ok":true,"enabled":0,"mode":"%s","modeLabel":"%s","message":"Dolby Atmos Off"}\n' \
      "$MODE" "$(mode_label "$MODE")"
  fi
}

cmd_set_mode() {
  local target="$1"
  load_current_vars
  if ! load_mode_preset "$target"; then
    echo '{"ok":false,"error":"Unknown mode"}'
    exit 1
  fi
  ENABLED=1
  write_cfg
  apply_xml_from_vars || exit 1
  reload_dolby_live
  printf '{"ok":true,"enabled":1,"mode":"%s","modeLabel":"%s","message":"Switched to %s"}\n' \
    "$MODE" "$(mode_label "$MODE")" "$(mode_label "$MODE")"
}

cmd_set_prefs() {
  load_current_vars
  while [ "$#" -gt 0 ]; do
    case "$1" in
      auto_switch=*)   AUTO_SWITCH="$(clamp_int "${1#*=}" 0 1 0)" ;;
      device_memory=*) DEVICE_MEMORY="$(clamp_int "${1#*=}" 0 1 0)" ;;
      live_reload=*)   LIVE_RELOAD="$(clamp_int "${1#*=}" 0 1 0)" ;;
      safe_headroom=*) SAFE_HEADROOM="$(clamp_int "${1#*=}" 0 1 1)" ;;
      keep_alive=*)    KEEP_ALIVE="$(clamp_int "${1#*=}" 0 1 1)" ;;
      auto_enable_hp=*) AUTO_ENABLE_HP="$(clamp_int "${1#*=}" 0 1 0)" ;;
      spatial_mode=*)  SPATIAL_MODE="${1#*=}" ;;
      sound_engine=*)  SOUND_ENGINE="${1#*=}" ;;
      adapt_sound=*)   ADAPT_SOUND="${1#*=}" ;;
      uhq_mode=*)      UHQ_MODE="${1#*=}" ;;
      boost_dialogue=*) BOOST_DIALOGUE="$(norm_bool "${1#*=}")" ;;
      loudness_norm=*) LOUDNESS_NORM="$(norm_bool "${1#*=}")" ;;
      earphone_match=*) EARPHONE_MATCH="${1#*=}" ;;
      lr_balance=*)    LR_BALANCE="$(clamp_int "${1#*=}" -10 10 0)"; apply_master_balance "$LR_BALANCE" ;;
      stream_mode=*)   STREAM_MODE="$(clamp_int "${1#*=}" 0 2 0)" ;;
      boot_guard=*)    BOOT_GUARD="$(clamp_int "${1#*=}" 0 1 1)" ;;
      endpoint=*)      ENDPOINT="${1#*=}" ;;
    esac
    shift
  done
  write_cfg
  notify_qs_bridge
  printf '{"ok":true,"autoSwitch":%s,"deviceMemory":%s,"liveReload":%s,"streamMode":%s}\n' \
    "$AUTO_SWITCH" "$DEVICE_MEMORY" "$LIVE_RELOAD" "$STREAM_MODE"
}

cmd_save_app_profiles() {
  ensure_json_files
  local tmp="${APP_PROF_FILE}.tmp.$$"
  if [ -n "$1" ] && [ -f "$1" ]; then
    cp -f "$1" "$tmp"
  else
    cat > "$tmp"
  fi
  # Basic JSON object sanity guard
  if grep -q '^{' "$tmp" 2>/dev/null && grep -q '}$' "$tmp" 2>/dev/null; then
    mv -f "$tmp" "$APP_PROF_FILE"
    chmod 0644 "$APP_PROF_FILE"
    notify_qs_bridge
    echo '{"ok":true,"message":"App profiles saved"}'
  else
    rm -f "$tmp"
    echo '{"ok":false,"error":"Invalid app_profiles JSON"}'
    exit 1
  fi
}

cmd_save_device_memory() {
  ensure_json_files
  local tmp="${DEV_MEM_FILE}.tmp.$$"
  if [ -n "$1" ] && [ -f "$1" ]; then
    cp -f "$1" "$tmp"
  else
    cat > "$tmp"
  fi
  if grep -q '^{' "$tmp" 2>/dev/null && grep -q '}$' "$tmp" 2>/dev/null; then
    mv -f "$tmp" "$DEV_MEM_FILE"
    chmod 0644 "$DEV_MEM_FILE"
    echo '{"ok":true,"message":"Device memory saved"}'
  else
    rm -f "$tmp"
    echo '{"ok":false,"error":"Invalid device_memory JSON"}'
    exit 1
  fi
}

cmd_list_apps() {
  # Returns installed third-party / launchable package names as JSON array of strings (for WebUI Manage App Profiles)
  local pkgs
  pkgs="$(pm list packages -3 2>/dev/null | sed 's/^package://' | sort)"
  [ -z "$pkgs" ] && { echo '[]'; return; }
  awk 'BEGIN{printf "["} NR>1{printf ","} {gsub(/"/,""); printf "\"%s\"",$0} END{print "]"}' <<EOF
$pkgs
EOF
}

cmd_reset() {
  load_current_vars
  ENABLED=1
  ENDPOINT=both
  STREAM_MODE=0
  BOOT_GUARD=1
  LIVE_RELOAD=0
  load_mode_preset dynamic
  write_cfg
  apply_xml_from_vars || exit 1
  reload_dolby_live
  echo '{"ok":true,"enabled":1,"mode":"dynamic","modeLabel":"Dynamic","message":"Reset to Dynamic studio tuning."}'
}

cmd_rearm() {
  rm -f "$MODPATH/disable" "$MODPATH/skip_mount" "$BACKUP_DIR/.boot_attempts"
  sed -i 's|^description=.*|description=Zero-priv-app 64-bit Dolby Atmos DAX3 Studio by PikaBhau (Universal arm64). Status: [OK] Re-armed — reboot to activate|' "$MODPATH/module.prop" 2>/dev/null || true
  echo '{"ok":true,"message":"Safe Mode cleared & Anti-Bootloop Guard re-armed. Reboot to apply."}'
}

cmd_reload_audio() {
  load_current_vars
  apply_xml_from_vars || exit 1
  chcon u:object_r:vendor_configs_file:s0 "$MOD_DAX" 2>/dev/null || true
  chmod 0644 "$MOD_DAX" 2>/dev/null || true
  if [ -f "$VENDOR_DAX" ] && ! cmp -s "$MOD_DAX" "$VENDOR_DAX" 2>/dev/null; then
    umount "$VENDOR_DAX" 2>/dev/null || true
    mount -o bind "$MOD_DAX" "$VENDOR_DAX" 2>/dev/null || true
  fi
  rm -f /data/vendor/dolby/dax_sqlite3.db
  DMS_BIN="/vendor/bin/hw/vendor.dolby.hardware.dms@2.0-service"
  [ ! -x "$DMS_BIN" ] && DMS_BIN="$MODPATH/system/vendor/bin/hw/vendor.dolby.hardware.dms@2.0-service"
  killall vendor.dolby.hardware.dms@2.0-service 2>/dev/null || true
  sleep 1
  [ -x "$DMS_BIN" ] && "$DMS_BIN" >/dev/null 2>&1 &
  sleep 1
  killall android.hardware.audio.service audioserver 2>/dev/null || true
  sleep 2
  local af_pid
  af_pid="$(pidof audioserver 2>/dev/null)"
  if [ -n "$af_pid" ]; then
    notify_qs_bridge
    printf '{"ok":true,"message":"Audio HAL reloaded with fresh DAX3 tuning (PID %s)."}\n' "$af_pid"
  else
    echo '{"ok":false,"error":"AudioServer is restarting — give it a second."}'
  fi
}

cmd_install_qs() {
  if [ ! -f "$QS_APK" ]; then
    echo '{"ok":false,"error":"DolbyQSTile.apk not found in module directory."}'
    exit 1
  fi
  local out
  out="$(pm install -r -g "$QS_APK" 2>&1)"
  if echo "$out" | grep -q "UPDATE_INCOMPATIBLE"; then
    pm uninstall "$QS_PKG" >/dev/null 2>&1 || true
    out="$(pm install -g "$QS_APK" 2>&1)"
  fi
  if echo "$out" | grep -q "Success"; then
    appops set "$QS_PKG" GET_USAGE_STATS allow >/dev/null 2>&1 || true
    echo '{"ok":true,"message":"Installed Dolby Atmos QS v9.1.0! Grant root once if prompted."}'
  else
    printf '{"ok":false,"error":"%s"}\n' "$(json_escape "$out")"
  fi
}

apply_master_balance() {
  local raw="$(clamp_int "${1:-0}" -10 10 0)"
  local fval
  fval="$(awk -v v="$raw" 'BEGIN{printf "%.2f", v/10}')"
  settings put system master_balance "$fval" >/dev/null 2>&1 || true
}

cmd_set_balance() {
  load_current_vars
  LR_BALANCE="$(clamp_int "${1:-0}" -10 10 0)"
  write_cfg
  apply_master_balance "$LR_BALANCE"
  printf '{"ok":true,"lrBalance":%s}
' "$LR_BALANCE"
}

cmd_diag() {
  echo "=== Dolby Atmos 64-bit Studio v9.1.0 (Universal) Diagnostics ==="
  echo "DSP Base : Moto Edge 30 Ultra DAX3_3.8.5.20_r1 (@ShadoV90)"
  echo "Dev      : PikaBhau"
  echo "Device   : $(getprop ro.product.model) ($(getprop ro.product.device))"
  echo "Android  : $(getprop ro.build.version.release) (SDK $(getprop ro.build.version.sdk))"
  echo "SELinux  : $(getenforce 2>/dev/null || echo unknown)"
  echo "MetaMod  : $(detect_meta)"
  echo "SystemUI : $(pidof com.android.systemui || echo MISSING)"
  echo "Power    : $([ "$(read_cfg_var ENABLED 1)" = "1" ] && echo ON || echo OFF_BYPASS)"
  echo "Mode     : $(mode_label "$(read_cfg_var MODE dynamic)") ($(read_cfg_var ENDPOINT both))"
  echo "Gapless  : $([ "$(read_cfg_var LIVE_RELOAD 0)" = "0" ] && echo ON_IPC || echo LEGACY_HAL_RESTART)"
  echo "AutoApp  : $([ "$(read_cfg_var AUTO_SWITCH 0)" = "1" ] && echo ON || echo OFF)"
  echo "DevMem   : $([ "$(read_cfg_var DEVICE_MEMORY 0)" = "1" ] && echo ON || echo OFF)"
  echo "QS App   : $(pm path "$QS_PKG" >/dev/null 2>&1 && echo INSTALLED || echo NOT_INSTALLED)"
  echo "BootCnt  : $(cat "$BACKUP_DIR/.boot_attempts" 2>/dev/null || echo 0)"
  echo "SafeMode : $([ -f "$MODPATH/disable" ] && [ -f "$MODPATH/skip_mount" ] && echo ON || echo OFF)"
  echo "DMS PID  : $(pidof vendor.dolby.hardware.dms@2.0-service || echo STOPPED)"
  echo "Effects  : $(grep -q 'libswdap.so' /vendor/etc/audio_effects.xml 2>/dev/null && echo MOUNTED || echo NOT_MOUNTED)"
  echo "VINTF    : $(lshal 2>/dev/null | grep -q 'vendor.dolby.hardware.dms@2.0::IDms/default' && echo ACTIVE || echo MISSING)"
  echo " "
  echo "--- AudioFlinger ---"
  dumpsys media.audio_flinger 2>/dev/null | grep -iE 'dap_mod|libswdap|9d4921da|dolby' | head -n 10 || echo "(start music playback to inspect)"
  echo " "
  echo "--- Recent Dolby AVC Denials ---"
  dmesg 2>/dev/null | grep 'avc: denied' | grep -iE 'dolby|dms|dax' | tail -n 8 || echo "None"
}

case "$1" in
  status)             cmd_status ;;
  get_config)         cmd_get_config ;;
  apply)              shift; cmd_apply "$@" ;;
  toggle)             cmd_toggle ;;
  set_mode)           shift; cmd_set_mode "$1" ;;
  set_prefs)          shift; cmd_set_prefs "$@" ;;
  set_balance)        shift; cmd_set_balance "$1" ;;
  save_app_profiles)  shift; cmd_save_app_profiles "$@" ;;
  save_device_memory) shift; cmd_save_device_memory "$@" ;;
  list_apps)          cmd_list_apps ;;
  reset)              cmd_reset ;;
  rearm)              cmd_rearm ;;
  reload_audio)       cmd_reload_audio ;;
  install_qs)         cmd_install_qs ;;
  diag)               cmd_diag ;;
  *)
    echo "Usage: $0 {status|get_config|apply [file]|toggle|set_mode <id>|set_prefs ...|save_app_profiles [file]|save_device_memory [file]|list_apps|reset|rearm|reload_audio|install_qs|diag}" >&2
    exit 1
    ;;
esac
