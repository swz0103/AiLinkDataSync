#!/usr/bin/env bash
# Local use only. Pipe private report properties from outside the repository.
set -euo pipefail
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
src=app/src/main/java/tw/local/ailinksync
javac -encoding UTF-8 -d "$out" "$src"/{HoltekCandidate,HoltekBodyFatCandidate,HoltekMeasurementCandidate,HoltekCompositionCandidate}.java tests/research/AiLinkReportComparison.java
java -cp "$out" tw.local.ailinksync.AiLinkReportComparison
