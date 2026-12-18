#!/usr/bin/env bash
# Run Sehat5 on a real phone and watch it.
#
#   scripts/phone.sh                  build, install (keeps your data), open the app, show Sehat5 logs
#   scripts/phone.sh logs             only the logs (Ctrl+C to stop)
#   scripts/phone.sh fresh            uninstall first (wipes the app's data on the phone), then as above
#   scripts/phone.sh pair HOST:PORT   wireless debugging, step 1 (asks for the 6-digit pairing code)
#   scripts/phone.sh connect HOST:PORT wireless debugging, step 2
#   scripts/phone.sh shot [name]      screenshot from the phone into ./phone-shots/
#
# Needs the models once: scripts/fetch_models.sh
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SDK="${ANDROID_HOME:-$(sed -n 's/^sdk.dir=//p' "$ROOT/local.properties" 2>/dev/null)}"
ADB="${SDK:-$HOME/Library/Android/sdk}/platform-tools/adb"
[ -x "$ADB" ] || ADB=adb
PKG=com.team1032.sehat5

need_phone() {
  local n
  n=$("$ADB" devices | awk 'NR>1 && $2=="device"' | wc -l | tr -d ' ')
  if [ "$n" = "0" ]; then
    echo "No phone found. Check: USB debugging is on, the cable carries data, and you tapped 'Allow' on the phone."
    "$ADB" devices -l; exit 1
  fi
  if [ "$n" != "1" ]; then echo "More than one device; set ANDROID_SERIAL to one of:"; "$ADB" devices -l; exit 1; fi
}

logs() { "$ADB" logcat -c; "$ADB" logcat -v time -s Sehat5:V AndroidRuntime:E; }

case "${1:-run}" in
  run|fresh)
    need_phone
    [ -s "$ROOT/app/src/main/assets/models/pose_landmarker_lite.task" ] || "$ROOT/scripts/fetch_models.sh"
    (cd "$ROOT" && ./gradlew -q assembleDebug)
    [ "${1:-run}" = fresh ] && "$ADB" uninstall "$PKG" >/dev/null 2>&1 || true
    "$ADB" install -r "$ROOT/app/build/outputs/apk/debug/app-debug.apk"
    "$ADB" shell am start -n "$PKG/.MainActivity" >/dev/null
    echo "Sehat5 is open on: $("$ADB" shell getprop ro.product.model | tr -d '\r') (Android $("$ADB" shell getprop ro.build.version.release | tr -d '\r'), PAGE_SIZE $("$ADB" shell getconf PAGE_SIZE | tr -d '\r'))"
    echo "Logs below (Ctrl+C stops the logs, not the app):"
    logs
    ;;
  logs) need_phone; logs ;;
  pair) "$ADB" pair "${2:?usage: scripts/phone.sh pair HOST:PORT}" ;;
  connect) "$ADB" connect "${2:?usage: scripts/phone.sh connect HOST:PORT}" ;;
  shot)
    need_phone; mkdir -p "$ROOT/phone-shots"
    f="$ROOT/phone-shots/${2:-shot-$(date +%H%M%S)}.png"
    "$ADB" exec-out screencap -p > "$f"; echo "$f"
    ;;
  *) sed -n '2,11p' "$0"; exit 1 ;;
esac
