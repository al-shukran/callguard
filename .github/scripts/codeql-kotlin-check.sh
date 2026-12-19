#!/usr/bin/env bash
# Fails unless the CodeQL source archive holds every Kotlin source file of the app. A java-kotlin database without
# them still analyzes and uploads cleanly, so a scan that checks no Kotlin code would pass unnoticed (#53).
#
# Usage: codeql-kotlin-check.sh <source-archive-dir> [repo-root]
set -euo pipefail

archive="$1"
root="$(cd "${2:-.}" && pwd)"

# An empty or "/" archive would check the checkout against itself and always pass.
if [ ! -d "$archive" ] || [ "$archive" -ef / ]; then
  echo "::error::Not a CodeQL source archive directory: '$archive'"
  exit 1
fi

sources="$(cd "$root" && find app/src/main -type f -name '*.kt' | sort)"
if [ -z "$sources" ]; then
  echo "::error::No Kotlin sources found under $root/app/src/main"
  exit 1
fi

missing=0
while IFS= read -r file; do
  if [ ! -f "$archive$root/$file" ]; then
    echo "::error file=$file::CodeQL did not extract $file"
    missing=$((missing + 1))
  fi
done <<<"$sources"

total="$(wc -l <<<"$sources" | tr -d ' ')"
if [ "$missing" -ne 0 ]; then
  echo "::error::CodeQL extracted $((total - missing)) of $total Kotlin source files"
  exit 1
fi
echo "CodeQL extracted all $total Kotlin source files"
