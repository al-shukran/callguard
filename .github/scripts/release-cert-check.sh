#!/usr/bin/env bash
# Fails unless <new.apk> verifies and has the same signing certificates as <previous.apk>.
# release.yml runs it so that an APK signed with another key is never published as an update.
# Usage: release-cert-check.sh <new.apk> <previous.apk>. APKSIGNER names the apksigner binary.
set -euo pipefail

if [ "$#" -ne 2 ]; then
  echo "usage: $0 <new.apk> <previous.apk>" >&2
  exit 2
fi
apksigner="${APKSIGNER:-apksigner}"

# Prints the sorted SHA-256 digests of the signer certificates. Fails when the APK does not verify.
digests() {
  local out
  out="$("$apksigner" verify --print-certs "$1")" || return 1
  printf '%s\n' "$out" | sed -n 's/^Signer #[0-9]* certificate SHA-256 digest: //p' | sort
}

if ! new="$(digests "$1")" || [ -z "$new" ]; then
  echo "::error::$1 does not verify or has no signer certificate."
  exit 1
fi
if ! previous="$(digests "$2")" || [ -z "$previous" ]; then
  echo "::error::$2 does not verify or has no signer certificate."
  exit 1
fi
if [ "$new" != "$previous" ]; then
  echo "::error::$1 is signed with another certificate than $2."
  exit 1
fi
echo "Signing certificate matches the previous release: $new"
