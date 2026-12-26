#!/usr/bin/env bash
# Pokreni iz kloniranog repozitorija ili raspakiranog izvornog ZIP-a.
set -euo pipefail
cd "$(dirname "$0")"
if [[ -n "${JAVA_HOME:-}" ]]; then export PATH="$JAVA_HOME/bin:$PATH"; fi
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
if [[ -z "$sdk" || ! -d "$sdk/platforms/android-37.0" || ! -d "$sdk/build-tools/37.0.0" ]]; then
    echo 'Postavi ANDROID_HOME na SDK s platformom android-37.0 i alatima 37.0.0.' >&2
    exit 2
fi
export ANDROID_HOME="$sdk"
bash watcher-tests/restore-source.sh
bash watcher-tests/check.sh
variant=${1:-debug}
case "$variant" in
    debug) task=assembleMainlineDebug ;;
    release) task=assembleMainlineRelease ;;
    *) echo 'Koristi bash watcher.sh debug ili bash watcher.sh release.' >&2; exit 2 ;;
esac
bash gradlew --no-daemon --max-workers=1 -Pkotlin.compiler.execution.strategy=in-process ":app:$task"
dir="app/build/outputs/apk/mainline/$variant"
apk=$(find "$dir" -maxdepth 1 -name '*.apk' -print -quit)
test -s "$apk"
tools="$sdk/build-tools/37.0.0"
mkdir -p build/watcher
if [[ "$variant" = release ]]; then
    : "${WATCHER_KEYSTORE:?Postavi put do ključa izvan repozitorija.}"
    : "${WATCHER_ALIAS:?Nedostaje alias ključa.}"
    : "${WATCHER_STORE_PASSWORD:?Nedostaje lozinka spremnika.}"
    : "${WATCHER_KEY_PASSWORD:?Nedostaje lozinka ključa.}"
    "$tools/apksigner" sign --ks "$WATCHER_KEYSTORE" --ks-key-alias "$WATCHER_ALIAS" --ks-pass env:WATCHER_STORE_PASSWORD --key-pass env:WATCHER_KEY_PASSWORD --out build/watcher/Watcher-release.apk "$apk"
else
    cp "$apk" build/watcher/Watcher-debug.apk
fi
apk="build/watcher/Watcher-$variant.apk"
"$tools/apksigner" verify "$apk"
"$tools/zipalign" -c -P 16 4 "$apk"
"$tools/aapt2" dump permissions "$apk" > "build/watcher/permissions-$variant.txt"
if grep -E 'android.permission.(INTERNET|RECEIVE_SMS|READ_SMS|SEND_SMS|READ_CALL_LOG|QUERY_ALL_PACKAGES)' "build/watcher/permissions-$variant.txt"; then exit 1; fi
sha256sum "$apk" | tee "$apk.sha256"
