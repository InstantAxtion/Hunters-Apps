#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK directory}"
tools="$ANDROID_HOME/build-tools/35.0.0"
keys="${HUNTERS_SIGNING_DIR:-$HOME/.config/hunters-signing}"
if [[ ${1:-} == --dev ]]; then
    keys="$PWD/build/test-signing"
fi
umask 077
mkdir -p build/cache
work=$(mktemp -d "$PWD/build/compile.XXXXXX")
./gradlew :app:assembleRelease --console=plain
"$tools/zipalign" -P 16 -f 4 app/build/outputs/apk/release/app-release-unsigned.apk "$work/aligned.apk"

# Refuse to sign a build that reintroduces installation privileges or APK payloads.
"$tools/aapt" dump permissions "$work/aligned.apk" > "$work/permissions"
unzip -Z1 "$work/aligned.apk" > "$work/entries"
if grep -Eq 'INSTALL_PACKAGES|UPDATE_PACKAGES_WITHOUT_USER_ACTION' "$work/permissions" ||
    grep -Eiq '\.apk$' "$work/entries"; then
    echo "Unexpected package installer permission or embedded APK" >&2
    exit 1
fi

if [[ ! -f "$keys/hunters.p12" ]]; then
    if [[ -e "$keys/signing.pass" || ${1:-} != --dev ]]; then
        echo "Missing original signing key. Restore your signing directory first." >&2
        exit 1
    fi
    mkdir -p "$keys"
    openssl rand -hex 32 > "$keys/signing.pass"
    keytool -genkeypair -keystore "$keys/hunters.p12" -storetype PKCS12 -alias hunters \
        -keyalg RSA -keysize 3072 -validity 12000 -dname "CN=Hunters Android" \
        -storepass:file "$keys/signing.pass" -keypass:file "$keys/signing.pass"
fi
"$tools/apksigner" sign --ks "$keys/hunters.p12" --ks-pass "file:$keys/signing.pass" \
    --ks-key-alias hunters --out "$work/Hunters-Everything-App.apk" "$work/aligned.apk"
"$tools/apksigner" verify --print-certs "$work/Hunters-Everything-App.apk" | tee "$work/certificate.txt"
if [[ ${1:-} != --dev ]]; then
    grep -q 'certificate SHA-256 digest: f607f9fd2bac7f3c3083471b7eddd863da3c45c29cb32052ae9398c31b8db705' "$work/certificate.txt" ||
        { echo 'Unexpected release signing certificate' >&2; exit 1; }
fi
"$tools/zipalign" -c -P 16 4 "$work/Hunters-Everything-App.apk"
cp "$work/Hunters-Everything-App.apk" build/Hunters-Everything-App.apk
sha256sum build/Hunters-Everything-App.apk
if [[ ${1:-} != --dev ]]; then
    package=$("$tools/aapt" dump badging build/Hunters-Everything-App.apk | sed -n '1p')
    code=$(printf '%s' "$package" | cut -d"'" -f4)
    version=$(printf '%s' "$package" | cut -d"'" -f6)
    [[ $code =~ ^[0-9]+$ && $version =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]
    printf '{"versionCode":%s,"tag":"v%s","sha256":"%s"}\n' "$code" "$version" \
        "$(sha256sum build/Hunters-Everything-App.apk | cut -d' ' -f1)" >build/latest.json
fi
