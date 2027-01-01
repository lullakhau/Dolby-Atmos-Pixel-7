#!/system/bin/sh
# Non-destructive audio_effects.xml patcher for Pixel 7 (panther/gs201) 64-bit Dolby Atmos v3
# Usage: sh patch_audio_effects.sh <input_xml> <output_xml> [stream_mode: 0|1|2]
#   0 = register libraries & effects only
#   1 = attach dap_mod ONLY to <stream type="music"> (v3 default, safe for calls/alarms/haptics)
#   2 = attach dap_mod to music + dvl_* to music/ring/alarm/system/notification
# Preserves all stock Pixel 7 effects (libspatialaudio.so, liboffloadeffect.so, haptics, etc.)

IN_XML="$1"
OUT_XML="$2"
APPLY_STREAMS="${3:-1}"

if [ -z "$IN_XML" ] || [ -z "$OUT_XML" ] || [ ! -f "$IN_XML" ]; then
  echo "Usage: $0 <input_xml> <output_xml> [0|1|2]" >&2
  exit 1
fi

TMP_XML="${OUT_XML}.tmp.$$"

awk -v apply_streams="$APPLY_STREAMS" '
BEGIN { in_postprocess = 0 }
/<!-- Dolby Atmos DAX3/ { next }
/<library[[:space:]]/ && ($0 ~ /libswdap\.so|libswgamedap\.so|libswvqe\.so|libdlbvol\.so|name="(dap|dap_mod|vqe|vqe_mod|gamedap|gamedap_mod|dvl|dvl_mod)"/) { next }
/<effect[[:space:]]/ && ($0 ~ /9d4921da-8225-4f29-aefa-39537a04bcaa|3783c334-d3a0-4d13-874f-0032e5fb80e2|64a0f614-7fa4-48b8-b081-d59dc954616f|40f66c8b-5aa5-4345-8919-53ec431aaa98|21d14087-558a-4f21-94a9-5002dce64bce|6aff229c-30c6-4cc8-9957-dbfe5c1bd7f6|874db4d8-051d-4b7b-bd95-a3bebc837e9e|1f0091e3-6ad8-40fe-9b09-5948f9a26e7e|name="(dap|dap_mod|vqe|vqe_mod|gamedap|gamedap_mod|dvl_music|dvl_ring|dvl_alarm|dvl_system|dvl_notification|dlb_music_listener|dlb_ring_listener|dlb_alarm_listener|dlb_system_listener|dlb_notification_listener)"/) { next }
/<apply[[:space:]]/ && ($0 ~ /effect="(dap|dap_mod|vqe|vqe_mod|gamedap|gamedap_mod|dvl_music|dvl_ring|dvl_alarm|dvl_system|dvl_notification|dlb_music_listener|dlb_ring_listener|dlb_alarm_listener|dlb_system_listener|dlb_notification_listener)"/) { next }

{
  print $0

  if ($0 ~ /<libraries[[:space:]]*>/) {
    print "        <!-- Dolby Atmos DAX3 (64-bit vendor/lib64/soundfx) -->"
    print "        <library name=\"dap_mod\" path=\"libswdap.so\"/>"
    print "        <library name=\"vqe_mod\" path=\"libswvqe.so\"/>"
    print "        <library name=\"gamedap_mod\" path=\"libswgamedap.so\"/>"
    print "        <library name=\"dvl_mod\" path=\"libdlbvol.so\"/>"
  } else if ($0 ~ /<effects[[:space:]]*>/) {
    print "        <!-- Dolby Atmos DAX3 Effects -->"
    print "        <effect name=\"dap_mod\" library=\"dap_mod\" uuid=\"9d4921da-8225-4f29-aefa-39537a04bcaa\"/>"
    print "        <effect name=\"vqe_mod\" library=\"vqe_mod\" uuid=\"64a0f614-7fa4-48b8-b081-d59dc954616f\"/>"
    print "        <effect name=\"gamedap_mod\" library=\"gamedap_mod\" uuid=\"3783c334-d3a0-4d13-874f-0032e5fb80e2\"/>"
    print "        <effect name=\"dvl_music\" library=\"dvl_mod\" uuid=\"40f66c8b-5aa5-4345-8919-53ec431aaa98\"/>"
    print "        <effect name=\"dvl_ring\" library=\"dvl_mod\" uuid=\"21d14087-558a-4f21-94a9-5002dce64bce\"/>"
    print "        <effect name=\"dvl_alarm\" library=\"dvl_mod\" uuid=\"6aff229c-30c6-4cc8-9957-dbfe5c1bd7f6\"/>"
    print "        <effect name=\"dvl_system\" library=\"dvl_mod\" uuid=\"874db4d8-051d-4b7b-bd95-a3bebc837e9e\"/>"
    print "        <effect name=\"dvl_notification\" library=\"dvl_mod\" uuid=\"1f0091e3-6ad8-40fe-9b09-5948f9a26e7e\"/>"
  }

  if (apply_streams == "1" || apply_streams == "2") {
    if ($0 ~ /<postprocess[[:space:]]*>/) {
      in_postprocess = 1
    } else if ($0 ~ /<\/postprocess[[:space:]]*>/) {
      in_postprocess = 0
    } else if (in_postprocess == 1) {
      if ($0 ~ /<stream[[:space:]]+type="music"[[:space:]]*>/) {
        print "            <apply effect=\"dap_mod\"/>"
        if (apply_streams == "2") print "            <apply effect=\"dvl_music\"/>"
      } else if (apply_streams == "2") {
        if ($0 ~ /<stream[[:space:]]+type="ring"[[:space:]]*>/) {
          print "            <apply effect=\"dvl_ring\"/>"
        } else if ($0 ~ /<stream[[:space:]]+type="alarm"[[:space:]]*>/) {
          print "            <apply effect=\"dvl_alarm\"/>"
        } else if ($0 ~ /<stream[[:space:]]+type="system"[[:space:]]*>/) {
          print "            <apply effect=\"dvl_system\"/>"
        } else if ($0 ~ /<stream[[:space:]]+type="notification"[[:space:]]*>/) {
          print "            <apply effect=\"dvl_notification\"/>"
        }
      }
    }
  }
}
' "$IN_XML" > "$TMP_XML" || {
  rm -f "$TMP_XML"
  exit 1
}

if ! grep -q 'libswdap.so' "$TMP_XML" || ! grep -q '9d4921da-8225-4f29-aefa-39537a04bcaa' "$TMP_XML" || ! grep -q '</audio_effects_conf>' "$TMP_XML"; then
  echo "ERROR: Patched XML failed sanity checks!" >&2
  rm -f "$TMP_XML"
  exit 1
fi

mv -f "$TMP_XML" "$OUT_XML"
exit 0
