#!/usr/bin/env bash
# Self-test for release-workflow-check.sh. Removes one gate at a time from release.yml and checks the exit code.
# Run locally with: bash .github/scripts/release-workflow-check-test.sh
set -euo pipefail

script_dir="$(cd "$(dirname "$0")" && pwd)"
check="$script_dir/release-workflow-check.sh"
workflow="$script_dir/../workflows/release.yml"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
failures=0

# expect <exit code> <name> <sed script applied to release.yml>
expect() {
  local status=0
  sed "$3" "$workflow" >"$work/release.yml"
  bash "$check" "$work/release.yml" >/dev/null 2>&1 || status=$?
  if [ "$status" -ne "$1" ]; then
    echo "FAIL: $2: expected exit $1, got $status"
    failures=$((failures + 1))
  fi
}

expect 0 current-workflow ''
expect 1 no-release-environment '/^    environment: release$/d'
expect 1 secret-in-checks-job 's/GH_TOKEN: \${{ github.token }}/GH_TOKEN: \${{ secrets.CALLGUARD_KEY_PASSWORD }}/'
expect 1 no-needs-checks '/needs: checks/d'
expect 1 no-master-check '/release-ref-check.sh/d'
expect 1 no-version-check 's/"v$version" != "$TAG"/"$TAG" = ""/'
expect 1 no-changelog-notes '/release-notes.sh/d'
expect 1 generated-notes 's/body_path: .*/generate_release_notes: true/'
expect 1 gradle-cache '/cache-disabled: true/d'

if [ "$failures" -ne 0 ]; then
  echo "$failures case(s) failed"
  exit 1
fi
echo "release-workflow-check: all cases passed"
