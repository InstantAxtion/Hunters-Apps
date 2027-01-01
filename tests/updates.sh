#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p build/tests
jar=build/tests/json.jar
if [[ ! -f "$jar" ]]; then
    curl -fsSL https://repo.maven.apache.org/maven2/org/json/json/20250517/json-20250517.jar -o "$jar"
fi
echo "3ea61b2a06e31edf1c91134fe9106b0ebb16628be169f3db75bc7a2b06b45796  $jar" | sha256sum -c -
# Legacy client is test-only. Keep checking that older installations find new releases.
javac -cp "$jar" -d build/tests app/java/com/instantaxtion/hunters/{ReleaseFeed,App}.java tests/legacy/GitHub.java tests/{Updates,ReleaseFeedTest}.java
java -ea -cp "$jar:build/tests" com.instantaxtion.hunters.ReleaseFeedTest "$@"
java -ea -cp "$jar:build/tests" com.instantaxtion.hunters.Updates "$@"
if [[ $# -gt 0 ]]; then
    for file in build/*-live.apk; do
        "$ANDROID_HOME/build-tools/35.0.0/apksigner" verify --print-certs "$file"
        "$ANDROID_HOME/build-tools/35.0.0/aapt" dump badging "$file" | grep '^package:'
    done
fi
