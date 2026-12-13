#!/usr/bin/env bash
set -euo pipefail
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
src=app/src/main/java/tw/local/ailinksync
javac -encoding UTF-8 -d "$out" "$src"/{Parser,CalendarPlan,ImportPlan,SummaryParser,DetailScan,ImportReview,A7Codec,EightPacket,EightSession,HoltekCandidate,HoltekBodyFatCandidate,HoltekMeasurementCandidate,A6Frame,HandshakeSession,HandshakeTea,BackgroundCapture,MeasurementJournal,AlgorithmIdentity,PublishedBiaModels,BiaApplicability,ResearchCapture}.java tests/*.java
failed=0
for test in tests/*.java; do
  echo "Running $test"
  java -cp "$out" "tw.local.ailinksync.$(basename "$test" .java)" || failed=1
done
exit "$failed"
