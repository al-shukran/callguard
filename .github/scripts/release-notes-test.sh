#!/usr/bin/env bash
# Self-test for release-notes.sh. Writes a small changelog and checks the exit code and output of each case.
# Run locally with: bash .github/scripts/release-notes-test.sh
set -euo pipefail

script_dir="$(cd "$(dirname "$0")" && pwd)"
notes="$script_dir/release-notes.sh"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
failures=0

cat >"$work/CHANGELOG.md" <<'EOF'
# Changelog

## [Unreleased]

- Not released yet.

## [1.2.0] - 2026-12-20

### Added

- Entry of 1.2.0.

## [1.2.0-rc1] - 2026-12-19

- Entry of the release candidate.

## [1.1.0] - 2026-12-01

### Added

## [1.0.0] - 2026-11-01

- Entry of 1.0.0.

[1.0.0]: https://example.invalid/1.0.0
EOF

# expect <exit code> <name> <version> [text the output must contain] [text the output must not contain]
expect() {
  local status=0
  bash "$notes" "$3" "$work/CHANGELOG.md" >"$work/out" 2>/dev/null || status=$?
  if [ "$status" -ne "$1" ]; then
    echo "FAIL: $2: expected exit $1, got $status"
    failures=$((failures + 1))
  elif [ -n "${4:-}" ] && ! grep -qF -- "$4" "$work/out"; then
    echo "FAIL: $2: output lacks '$4'"
    failures=$((failures + 1))
  elif [ -n "${5:-}" ] && grep -qF -- "$5" "$work/out"; then
    echo "FAIL: $2: output has '$5'"
    failures=$((failures + 1))
  fi
}

expect 0 section-with-entries 1.2.0 "- Entry of 1.2.0." "release candidate"
expect 0 last-section-stops-at-links 1.0.0 "- Entry of 1.0.0." "https://example.invalid"
expect 0 prerelease-section 1.2.0-rc1 "- Entry of the release candidate." "Entry of 1.2.0."
expect 1 section-without-entries 1.1.0
expect 1 missing-section 9.9.9
expect 1 prefix-of-a-version 1.2

if [ "$failures" -ne 0 ]; then
  echo "$failures case(s) failed"
  exit 1
fi
echo "release-notes: all cases passed"
