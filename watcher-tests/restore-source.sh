#!/usr/bin/env bash
# Obnovi samo neizmijenjene datoteke. Sačuvaj lokalne izmjene.
set -euo pipefail
test ! -e settings.gradle.kts || exit 0
temp=$(mktemp -d)
trap 'rm -rf "$temp"' EXIT
cat vendor/source.tgz.[0-9][0-9] > "$temp/source.tgz"
echo "cecf87d6d20c1f557b54e6fc09bb8cadfa3b773ce8c923ba6dd2e45fdb86925c  $temp/source.tgz" | sha256sum -c -
mkdir "$temp/upstream"
tar -xzf "$temp/source.tgz" --strip-components=1 -C "$temp/upstream" --exclude='*/local.properties' --exclude='*/.github' --exclude='*/.git'
cp -an "$temp/upstream/." .
test -f settings.gradle.kts
