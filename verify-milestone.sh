#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
milestone="${1:?Usage: ./verify-milestone.sh M1}"
case "$milestone" in M[1-5]) ;; *) exit 2 ;; esac
mkdir -p artifacts/verification
for gate in assembleDebug test lint; do
  ./gradlew "$gate" > "artifacts/verification/${milestone}-${gate}.log" 2>&1 || { cat "artifacts/verification/${milestone}-${gate}.log"; exit 1; }
done
cp app/build/outputs/apk/debug/app-debug.apk "artifacts/app-debug-${milestone}.apk"
sha256sum "artifacts/app-debug-${milestone}.apk" > "artifacts/verification/${milestone}.sha256"
