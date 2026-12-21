#!/usr/bin/env bash
# Fails unless release.yml keeps its release gates (#47):
#   1. every job that reads a secret runs in the protected release environment,
#   2. that job needs the checks job, which checks the tag is on master and matches versionName,
#   3. the release notes come from CHANGELOG.md, not from generated notes,
#   4. the release build reads no Gradle cache that another ref could have written.
# Usage: release-workflow-check.sh [workflow]   (default .github/workflows/release.yml)
set -euo pipefail

workflow="${1:-.github/workflows/release.yml}"
failures=0
fail() {
  echo "::error file=$workflow::$1"
  failures=$((failures + 1))
}
has() { grep -qF -- "$1" "$workflow"; }

# Jobs are the two-space keys under "jobs:". Print each job that reads a secret but has no release environment.
unprotected="$(awk '
  /^jobs:/ { in_jobs = 1; next }
  in_jobs && /^[^ #]/ { in_jobs = 0 }
  in_jobs && /^  [A-Za-z0-9_-]+:/ { flush(); job = $1; sub(/:$/, "", job); secret = 0; env = 0; next }
  in_jobs && /secrets\./ { secret = 1 }
  in_jobs && /^    environment: release$/ { env = 1 }
  function flush() { if (job != "" && secret && !env) print job }
  END { flush() }
' "$workflow")"
[ -z "$unprotected" ] || fail "job(s) read secrets outside the release environment: $unprotected"
has "environment: release" || fail "no job runs in the release environment"
has "needs: checks" || fail "the release job does not need the checks job"
has 'release-ref-check.sh "$GITHUB_SHA" origin/master' || fail "no check that the tagged commit is on master"
has 'if [ "v$version" != "$TAG" ]; then' || fail "no check that the tag matches versionName"
has "release-notes.sh" || fail "the release notes do not come from CHANGELOG.md (release-notes.sh)"
has "body_path:" || fail "the release does not publish the CHANGELOG.md notes (body_path)"
if has "generate_release_notes: true"; then fail "the release uses generated notes"; fi
has "cache-disabled: true" || fail "the release build may read a Gradle cache another ref wrote (cache-disabled)"

if [ "$failures" -ne 0 ]; then
  echo "$failures release gate(s) missing in $workflow"
  exit 1
fi
echo "release-workflow-check: $workflow keeps its release gates"
