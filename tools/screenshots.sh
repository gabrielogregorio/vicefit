#!/usr/bin/env bash
# Installs the release APK on the connected emulator/watch and takes a screenshot of each screen.
# Usage: ANDROID_SERIAL=emulator-5554 tools/screenshots.sh <output-dir> [lang]     (lang: en, pt, es; default en)
set -euo pipefail
OUT="${1:?output dir}"
LANG_CODE="${2:-en}"
mkdir -p "$OUT"
APK="${APK:-$(dirname "$0")/../app/build/outputs/apk/release/app-release.apk}"

echo "[1/3] waiting for the device to finish booting (polling every 5 s)"
for i in $(seq 1 40); do
    s=$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)
    echo "  t=$((i * 5))s boot=${s:-no}"
    if [ "$s" = "1" ]; then
        break
    fi
    sleep 5
done

echo "[2/3] installing"
adb install -r "$APK" >/dev/null
adb shell settings put system screen_off_timeout 600000 || true

shot() {
    adb shell am force-stop app.vicefit
    adb shell am start -n app.vicefit/.MainActivity --es screen "$1" --es lang "$LANG_CODE" >/dev/null
    sleep "$2"
    adb exec-out screencap -p > "$OUT/$3.png"
    echo "  $3: $(stat -c %s "$OUT/$3.png") bytes"
}

echo "[3/3] screenshots ($LANG_CODE)"
shot home 2.5 home
shot fitness 2.5 fitness
shot category/STRENGTH 3 category
shot exercise/row 3 exercise
shot goals 2.5 goals
shot status 2.5 status
shot settings 2.5 settings
shot history 2.5 history
shot wasted 2.5 wasted
shot mission 5 mission
echo "done"
