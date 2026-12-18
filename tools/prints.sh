#!/usr/bin/env bash
# Instala o APK debug no emulador/relogio conectado e tira print de cada tela.
# Uso: ANDROID_SERIAL=emulator-5554 tools/prints.sh <pasta-saida>
set -euo pipefail
OUT="${1:?pasta de saida}"
mkdir -p "$OUT"
APK="${APK:-$(dirname "$0")/../app/build/outputs/apk/release/app-release.apk}"

echo "[1/3] esperando o aparelho terminar o boot (polling 5 s)"
for i in $(seq 1 40); do
    s=$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)
    echo "  t=$((i * 5))s boot=${s:-nao}"
    if [ "$s" = "1" ]; then
        break
    fi
    sleep 5
done

echo "[2/3] instalando"
adb install -r "$APK" >/dev/null
adb shell settings put system screen_off_timeout 600000 || true

tela() {
    adb shell am force-stop app.vicefit
    adb shell am start -n app.vicefit/.MainActivity --es tela "$1" >/dev/null
    sleep "$2"
    adb exec-out screencap -p > "$OUT/$3.png"
    echo "  $3: $(stat -c %s "$OUT/$3.png") bytes"
}

echo "[3/3] prints"
tela home 2.5 home
tela fitness 2.5 fitness
tela cat/FORCA 2.5 categoria
tela ex/remada 2.5 exercicio
tela objetivos 2.5 objetivos
tela status 2.5 status
tela wasted 2.5 wasted
tela cumprida 5 cumprida
echo "pronto"
