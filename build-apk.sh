#!/usr/bin/env bash
set -euo pipefail
umask 077

project_dir="$(cd -- "$(dirname -- "$0")" && pwd)"
sdk_root="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
: "${sdk_root:?Defina ANDROID_SDK_ROOT para o SDK do Android.}"
tools_dir="$sdk_root/build-tools/${AURORA_BUILD_TOOLS_VERSION:-35.0.0}"
platform="$sdk_root/platforms/android-35/android.jar"
apk="${1:-$project_dir/build/AURA-OS-1.42.2-Liquid-Glass.apk}"
keystore="${AURORA_TEST_KEYSTORE:-$project_dir/.aurora/aurora-testing.p12}"
key_password="${AURORA_TEST_KEY_PASSWORD:-aurora-test-only}"
export AURORA_TEST_KEY_PASSWORD="$key_password"

build_dir="$(mktemp -d)"
trap 'rm -rf -- "$build_dir"' EXIT
mkdir -p -- "$build_dir/gen" "$build_dir/classes" "$build_dir/dex" "$(dirname -- "$apk")" "$(dirname -- "$keystore")"

# Use the same installation identity as the distributed Home/Biblioteca build.
AURORA_TEST_APP_ID="${AURORA_TEST_APP_ID-com.aurora.launcher.biblioteca}"
manifest="$project_dir/AndroidManifest.xml"
manifest_flags=()
if [[ -n "${AURORA_TEST_APP_ID:-}" ]]; then
    if [[ ! "$AURORA_TEST_APP_ID" =~ ^com\.aurora\.launcher\.[a-z][a-z0-9_.]*$ ]]; then
        echo "ID de teste inválido." >&2
        exit 1
    fi
    manifest_flags=(--rename-manifest-package "$AURORA_TEST_APP_ID" --custom-package com.aurora.launcher)
fi

"$tools_dir/aapt2" compile --dir "$project_dir/res" -o "$build_dir/resources.zip"
"$tools_dir/aapt2" link -I "$platform" --manifest "$manifest" "${manifest_flags[@]}" \
    -A "$project_dir/assets" --java "$build_dir/gen" -o "$build_dir/unsigned.apk" "$build_dir/resources.zip"

mapfile -d '' sources < <(find "$project_dir/src" "$build_dir/gen" -type f -name '*.java' -print0)
if command -v javac >/dev/null; then
    compiler=(javac)
else
    compiler=(java -m jdk.compiler/com.sun.tools.javac.Main)
fi
"${compiler[@]}" -source 8 -target 8 -Xlint:-options -encoding UTF-8 \
    -classpath "$platform:$project_dir/libs/vosk.jar:$project_dir/libs/jna.jar" -d "$build_dir/classes" "${sources[@]}"

mapfile -d '' classes < <(find "$build_dir/classes" -type f -name '*.class' -print0)
"$tools_dir/d8" --lib "$platform" --min-api 26 --output "$build_dir/dex" "${classes[@]}" "$project_dir"/libs/*.jar
zip -jq "$build_dir/unsigned.apk" "$build_dir/dex/classes.dex"
mkdir -p "$build_dir/lib"
cp -R "$project_dir/native-libs/arm64-v8a" "$build_dir/lib/"
(cd "$build_dir" && zip -q -9 -r unsigned.apk lib)
"$tools_dir/zipalign" -f 4 "$build_dir/unsigned.apk" "$build_dir/aligned.apk"

if [[ ! -f "$keystore" && -n "${AURORA_TEST_KEYSTORE:-}" ]]; then
    printf 'Chave de assinatura não encontrada: %s\n' "$keystore" >&2
    exit 1
fi
if [[ ! -f "$keystore" && -f "$project_dir/build/aurora-testing.p12" ]]; then
    install -m 0600 "$project_dir/build/aurora-testing.p12" "$keystore"
fi
if [[ ! -f "$keystore" ]]; then
    keytool -genkeypair -keystore "$keystore" -storetype PKCS12 \
        -storepass:env AURORA_TEST_KEY_PASSWORD -keypass:env AURORA_TEST_KEY_PASSWORD \
        -alias aurora-test -keyalg RSA -keysize 2048 -validity 10000 \
        -dname 'CN=Aurora Launcher Test' >/dev/null
fi
"$tools_dir/apksigner" sign --ks "$keystore" --ks-key-alias aurora-test \
    --ks-pass env:AURORA_TEST_KEY_PASSWORD --key-pass env:AURORA_TEST_KEY_PASSWORD \
    --out "$build_dir/signed.apk" "$build_dir/aligned.apk"
"$tools_dir/apksigner" verify --verbose "$build_dir/signed.apk"
"$tools_dir/zipalign" -c 4 "$build_dir/signed.apk"
install -m 0644 "$build_dir/signed.apk" "$apk"
printf 'APK: %s\n' "$apk"
