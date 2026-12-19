#!/usr/bin/env bash
# Fails unless <branch> already contains <commit>. release.yml runs it so that only a commit on master is released.
# Usage: release-ref-check.sh <commit> <branch>
set -euo pipefail

if [ "$#" -ne 2 ]; then
  echo "usage: $0 <commit> <branch>" >&2
  exit 2
fi
commit="$1"
branch="$2"

if git merge-base --is-ancestor "$commit" "$branch" 2>/dev/null; then
  echo "$commit is on $branch"
else
  echo "::error::$commit is not on $branch. Tag a commit that $branch contains."
  exit 1
fi
