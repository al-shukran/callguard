#!/usr/bin/env bash
# Self-test for codeql-kotlin-check.sh. Each case builds a fake repo and source archive and checks the exit code.
# Run locally with: bash .github/scripts/codeql-kotlin-check-test.sh
set -euo pipefail

script_dir="$(cd "$(dirname "$0")" && pwd)"
check="$script_dir/codeql-kotlin-check.sh"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
failures=0

# expect <exit code> <name> <files in the repo> <files in the archive>
expect() {
  local repo="$work/$2/repo" archive="$work/$2/archive" status=0 file
  mkdir -p "$repo" "$archive"
  repo="$(cd "$repo" && pwd)"
  for file in $3; do mkdir -p "$(dirname "$repo/$file")" && touch "$repo/$file"; done
  for file in $4; do mkdir -p "$(dirname "$archive$repo/$file")" && touch "$archive$repo/$file"; done
  bash "$check" "$archive" "$repo" >/dev/null 2>&1 || status=$?
  if [ "$status" -ne "$1" ]; then
    echo "FAIL: $2: expected exit $1, got $status"
    failures=$((failures + 1))
  fi
}

a=app/src/main/java/A.kt
b=app/src/main/java/b/B.kt

expect 0 all-extracted "$a $b" "$a $b"
expect 0 tests-not-needed "$a app/src/test/java/T.kt" "$a"
expect 1 nothing-extracted "$a $b" ""
expect 1 only-xml-extracted "$a app/src/main/AndroidManifest.xml" "app/src/main/AndroidManifest.xml"
expect 1 one-missing "$a $b" "$a"
expect 1 no-kotlin-sources "app/src/main/AndroidManifest.xml" "app/src/main/AndroidManifest.xml"

if [ "$failures" -ne 0 ]; then
  exit 1
fi
echo "codeql-kotlin-check: all cases passed"
