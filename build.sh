#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK directory}"
tools="$ANDROID_HOME/build-tools/35.0.0"
platform="$ANDROID_HOME/platforms/android-35/android.jar"
keys="${HUNTERS_SIGNING_DIR:-$HOME/.config/hunters-signing}"
if [[ ${1:-} == --dev ]]; then
    keys="$PWD/build/test-signing"
fi
umask 077
mkdir -p build/cache
work=$(mktemp -d "$PWD/build/compile.XXXXXX")
mkdir -p "$work"/{gen,classes,dex,assets/downloads}

bundle() {
    local file="build/cache/$1.apk"
    if [[ ! -f "$file" ]]; then
        curl -q -fsSL --proto '=https' -H 'Accept: application/vnd.github.raw+json' \
            "https://api.github.com/repos/InstantAxtion/$2/git/blobs/$3" -o "$work/$1.apk"
        echo "$4  $work/$1.apk" | sha256sum --check
        mv "$work/$1.apk" "$file"
    fi
    echo "$4  $file" | sha256sum --check
    "$tools/apksigner" verify "$file"
    cp "$file" "$work/assets/downloads/$1.apk"
}
bundle DriftPlayer Drift ed8024f144c456e3e54b969f6821b86767d59db1 90761ed3e189965293b87fdf45575b11ab0043a24db90c37bef4be96d39ffb85
bundle WIMPD WIMPD 806f82888cb2cdfc8ba42ea2b2d63daec8d68702 0bc50a87fe200e79ea60c7a4bcfbe448fa47dbdad7d5bda353e7398a83422792
cp app/assets/* "$work/assets/"

"$tools/aapt2" compile --dir app/res -o "$work/res.zip"
"$tools/aapt2" link -I "$platform" --manifest app/AndroidManifest.xml --java "$work/gen" \
    -A "$work/assets" -0 apk -o "$work/unsigned.apk" "$work/res.zip"
javac -encoding UTF-8 -Xlint:-options -source 8 -target 8 -bootclasspath "$platform" \
    -cp "$tools/core-lambda-stubs.jar" -d "$work/classes" $(find app/java "$work/gen" -name '*.java')
"$tools/d8" --release --lib "$platform" --min-api 26 --output "$work/dex" $(find "$work/classes" -name '*.class')
zip -qj "$work/unsigned.apk" "$work/dex/classes.dex"
"$tools/zipalign" -P 16 -f 4 "$work/unsigned.apk" "$work/aligned.apk"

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
    --ks-key-alias hunters --out "$work/Hunters-All-in-One-App.apk" "$work/aligned.apk"
"$tools/apksigner" verify --print-certs "$work/Hunters-All-in-One-App.apk" | tee "$work/certificate.txt"
if [[ ${1:-} != --dev ]]; then
    grep -q 'certificate SHA-256 digest: f607f9fd2bac7f3c3083471b7eddd863da3c45c29cb32052ae9398c31b8db705' "$work/certificate.txt" ||
        { echo 'Unexpected release signing certificate' >&2; exit 1; }
fi
"$tools/zipalign" -c -P 16 4 "$work/Hunters-All-in-One-App.apk"
cp "$work/Hunters-All-in-One-App.apk" build/Hunters-All-in-One-App.apk
sha256sum build/Hunters-All-in-One-App.apk
