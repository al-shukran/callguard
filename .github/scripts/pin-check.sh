#!/usr/bin/env bash
# Fails unless every "uses" value in the YAML files under .github is one of:
#   - owner/repo[/path]@<40 hex commit SHA>
#   - docker://image@sha256:<64 hex>
#   - a local action or workflow under ./.github/
# A tag can move to other code; a commit SHA cannot.
# The files are parsed with yq, so quoting, flow style, anchors and comments do not matter.
#
# Usage: pin-check.sh [repo-root]
set -euo pipefail

cd "${1:-.}"
pinned='^"([A-Za-z0-9_.-]+/[A-Za-z0-9_./-]+@[0-9a-fA-F]{40}|docker://[^@"]+@sha256:[0-9a-f]{64}|\./\.github/[A-Za-z0-9_./-]+)"$'

files="$(find .github -type f \( -name '*.yml' -o -name '*.yaml' \))"
if [ -z "$files" ]; then
  echo "::error::No YAML files found under .github"
  exit 1
fi

failed=0
while IFS= read -r file; do
  if ! values="$(yq 'explode(.) | .. | select(tag == "!!map") | select(has("uses")) | .uses | @json' "$file")"; then
    echo "::error file=$file::Cannot parse $file"
    failed=1
    continue
  fi
  while IFS= read -r value; do
    [ -n "$value" ] || continue
    if [[ ! $value =~ $pinned || $value == *..* ]]; then
      echo "::error file=$file::Pin to a full commit SHA: $value"
      failed=1
    fi
  done <<<"$values"
done <<<"$files"

exit "$failed"
