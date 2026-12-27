#!/usr/bin/env bash
set -euo pipefail
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/io/github/asxcro/watcher/{Titles,Modes,CallerText,LinkEngine}.java watcher-tests/{PolicyTest,LinkTest}.java
java -ea -cp "$out" io.github.asxcro.watcher.PolicyTest
java -ea -cp "$out" io.github.asxcro.watcher.LinkTest
python3 watcher-tests/packages.py
