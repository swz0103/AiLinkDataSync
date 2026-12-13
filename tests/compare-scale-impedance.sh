#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
src=app/src/main/java/tw/local/ailinksync
javac -encoding UTF-8 -d "$out" "$src"/{HoltekCandidate,HoltekBodyFatCandidate,HoltekMeasurementCandidate}.java tests/research/ScaleImpedanceBenchmark.java
java -cp "$out" tw.local.ailinksync.ScaleImpedanceBenchmark
