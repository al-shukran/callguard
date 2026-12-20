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

# Prints the sorted SHA-256 digests of the signer certificates. Fails when the APK does not verify or
# apksigner prints no digest; then apksigner's own output goes to stderr, so the log shows the cause.
digests() {
  local out found
  if ! out="$("$apksigner" verify --print-certs "$1" 2>&1)"; then
    printf 'apksigner verify --print-certs %s failed:\n%s\n' "$1" "$out" >&2
    return 1
  fi
  # build-tools 36 prints "Signer #1 certificate SHA-256 digest: <hex>"; build-tools 37 prints one line per
  # scheme, "V2 Signer: certificate SHA-256 digest: <hex>". sort -u folds one key listed under several schemes.
  found="$(printf '%s\n' "$out" |
    sed -n -E 's/^(Signer #[0-9]+|V[0-9]+(\.[0-9]+)? Signer( #[0-9]+)?:) certificate SHA-256 digest: //p' | sort -u)"
  if [ -z "$found" ]; then
    printf 'apksigner printed no signer certificate digest for %s:\n%s\n' "$1" "$out" >&2
    return 1
  fi
  printf '%s\n' "$found"
}

if ! new="$(digests "$1")"; then
  echo "::error::$1 does not verify or has no signer certificate."
  exit 1
fi
if ! previous="$(digests "$2")"; then
  echo "::error::$2 does not verify or has no signer certificate."
  exit 1
fi
if [ "$new" != "$previous" ]; then
  echo "::error::$1 is signed with another certificate than $2."
  exit 1
fi
echo "Signing certificate matches the previous release: $new"
