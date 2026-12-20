#!/usr/bin/env bash
# Fails unless CI has a green push run on master for <commit>. release.yml runs it before the release job asks for approval.
# Not a security boundary: the tagged commit supplies this file. The release environment reviewer gates the release.
# Usage: release-ci-check.sh <commit>   (needs GH_TOKEN and GITHUB_REPOSITORY)
set -euo pipefail

if [ "$#" -ne 1 ]; then
  echo "usage: $0 <commit>" >&2
  exit 2
fi
commit="$1"

green="$(gh api "repos/$GITHUB_REPOSITORY/actions/workflows/ci.yml/runs?event=push&branch=master&head_sha=$commit&per_page=100" \
  --jq '[.workflow_runs[] | select(.conclusion == "success")] | length')"
# Fail closed: only a positive count passes, so an empty or garbled reply stops the release too.
if ! [[ "$green" =~ ^[0-9]+$ ]] || [ "$green" -lt 1 ]; then
  echo "::error::CI has no green run on master for $commit. Let CI pass on that commit, then re-run the failed jobs."
  exit 1
fi
echo "CI passed on $commit ($green green run(s))."
