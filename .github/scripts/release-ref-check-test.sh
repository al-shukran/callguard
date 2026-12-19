#!/usr/bin/env bash
# Self-test for release-ref-check.sh. Builds a small repository and checks the exit code of each case.
# Run locally with: bash .github/scripts/release-ref-check-test.sh
set -euo pipefail

script_dir="$(cd "$(dirname "$0")" && pwd)"
check="$script_dir/release-ref-check.sh"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
failures=0

git -C "$work" init -q -b master
commit() { git -C "$work" -c user.name=test -c user.email=test@example.invalid commit -q --allow-empty -m "$1"; git -C "$work" rev-parse HEAD; }
on_master="$(commit first)"
git -C "$work" checkout -q -b side
off_master="$(commit side)"
git -C "$work" checkout -q master

# expect <exit code> <name> <commit>
expect() {
  local status=0
  (cd "$work" && bash "$check" "$3" master) >/dev/null 2>&1 || status=$?
  if [ "$status" -ne "$1" ]; then
    echo "FAIL: $2: expected exit $1, got $status"
    failures=$((failures + 1))
  fi
}

expect 0 on-master "$on_master"
expect 1 off-master "$off_master"
expect 1 unknown-commit 1111111111111111111111111111111111111111

if [ "$failures" -ne 0 ]; then
  echo "$failures case(s) failed"
  exit 1
fi
echo "release-ref-check: all cases passed"
