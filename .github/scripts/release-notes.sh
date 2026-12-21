#!/usr/bin/env bash
# Prints the CHANGELOG.md section of <version>, heading included. release.yml publishes it as the release notes.
# Fails when the section is missing or has no "- " entry, so a release cannot ship without notes.
# Usage: release-notes.sh <version> <changelog>   (version without the "v", for example 0.3.0)
set -euo pipefail

if [ "$#" -ne 2 ]; then
  echo "usage: $0 <version> <changelog>" >&2
  exit 2
fi
version="$1"
changelog="$2"

# The section ends at the next "## [" heading or at the link references at the end of the file.
notes="$(awk -v h="## [$version]" '
  index($0, h) == 1 { f = 1; print; next }
  f && (/^## \[/ || /^\[[^]]+\]: /) { exit }
  f
' "$changelog")"

if ! grep -q '^- ' <<<"$notes"; then
  echo "::error::$changelog has no entries under ## [$version]. Add them before tagging v$version."
  exit 1
fi
printf '%s\n' "$notes"
