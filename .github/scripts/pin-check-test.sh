#!/usr/bin/env bash
# Self-test for pin-check.sh. Each case writes one workflow file and checks the exit code.
# Run locally with: bash .github/scripts/pin-check-test.sh
set -euo pipefail

script_dir="$(cd "$(dirname "$0")" && pwd)"
check="$script_dir/pin-check.sh"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
failures=0
sha=1111111111111111111111111111111111111111

# expect <exit code> <name> <workflow content>
expect() {
  local dir="$work/$2" status=0
  mkdir -p "$dir/.github/workflows"
  printf '%s\n' "$3" >"$dir/.github/workflows/w.yml"
  bash "$check" "$dir" >/dev/null 2>&1 || status=$?
  if [ "$status" -ne "$1" ]; then
    echo "FAIL: $2: expected exit $1, got $status"
    failures=$((failures + 1))
  fi
}

expect 0 pinned "steps:
  - uses: a/b@$sha # v1"
expect 0 quoted "steps:
  - uses: \"a/b/c@$sha\""
expect 0 local "steps:
  - uses: ./.github/actions/setup"
expect 0 docker-digest "steps:
  - uses: docker://alpine@sha256:$sha${sha:0:24}"
expect 0 comment-only "# uses: a/b@v4
steps: []"

expect 1 tag "steps:
  - uses: a/b@v4"
expect 1 short-sha "steps:
  - uses: a/b@1111111"
expect 1 comment-local "steps:
  - uses: a/b@v4 # uses: ./x"
expect 1 comment-sha "steps:
  - uses: a/b@v4 # @$sha"
expect 1 extra-space "steps:
  -   uses: a/b@v4"
expect 1 quoted-key "steps:
  - \"uses\": a/b@v4"
expect 1 flow-map "steps: [{ uses: a/b@v4 }]"
expect 1 space-before-colon "steps:
  - uses : a/b@v4"
expect 1 next-line "steps:
  - uses:
      a/b@v4"
expect 1 anchor "x: &ref a/b@v4
steps:
  - uses: *ref"
expect 1 reusable-workflow "jobs:
  call:
    uses: a/b/.github/workflows/w.yml@main"
expect 1 docker-tag "steps:
  - uses: docker://alpine:3"
expect 1 local-outside-github "steps:
  - uses: ./tools/action"
expect 1 local-traversal "steps:
  - uses: ./.github/../tools/action"
expect 1 empty-value "steps:
  - uses:"
expect 1 invalid-yaml "steps: ["

if [ "$failures" -ne 0 ]; then
  exit 1
fi
echo "pin-check: all cases passed"
