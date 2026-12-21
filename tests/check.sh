#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
trap 'rm -rf "$OUT"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -source 17 -target 17 -d "$OUT" app/src/main/java/dev/buildlens/offline/Analyzer.java tests/Check.java
java -cp "$OUT" Check
