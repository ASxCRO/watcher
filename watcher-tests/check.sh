#!/usr/bin/env bash
set -euo pipefail
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/io/github/asxcro/watcher/{Route,DaySeries,Titles,Modes,CallerText,Rules,LinkEngine}.java watcher-tests/{RouteTest,DayTest,PolicyTest,ShieldTest,LinkTest}.java
java -ea -cp "$out" io.github.asxcro.watcher.PolicyTest
java -ea -cp "$out" io.github.asxcro.watcher.LinkTest
java -ea -cp "$out" io.github.asxcro.watcher.ShieldTest
java -ea -cp "$out" io.github.asxcro.watcher.DayTest
java -ea -cp "$out" io.github.asxcro.watcher.RouteTest
python3 watcher-tests/packages.py
