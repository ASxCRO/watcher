#!/usr/bin/env bash
# Jednokratni uvoz neizmijenjenog dijela izvornog stabla iz arhive F-Droida.
set -euo pipefail
test ! -e settings.gradle.kts || exit 0
temp=$(mktemp -d)
trap 'rm -rf "$temp"' EXIT
file=nodomain.freeyourgadget.gadgetbridge_257_src.tar.gz
for endpoint in https://f-droid.org/repo https://f-droid.org/archive; do
  if curl --fail --location --retry 2 "$endpoint/$file" -o "$temp/source.tgz" && echo "cecf87d6d20c1f557b54e6fc09bb8cadfa3b773ce8c923ba6dd2e45fdb86925c  $temp/source.tgz" | sha256sum -c -; then
    mkdir "$temp/upstream"
    tar -xzf "$temp/source.tgz" --strip-components=1 -C "$temp/upstream" --exclude='*/local.properties' --exclude='*/.github' --exclude='*/.git'
    cp -an "$temp/upstream/." .
    test -f settings.gradle.kts
    exit 0
  fi
done
exit 1
