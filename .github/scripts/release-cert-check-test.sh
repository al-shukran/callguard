#!/usr/bin/env bash
# Self-test for release-cert-check.sh. A stub apksigner prints each fake APK's content and fails on an
# APK that contains "UNSIGNED". Run locally with: bash .github/scripts/release-cert-check-test.sh
set -euo pipefail

script_dir="$(cd "$(dirname "$0")" && pwd)"
check="$script_dir/release-cert-check.sh"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
failures=0

cat >"$work/apksigner" <<'EOF'
#!/usr/bin/env bash
[ "$1" = verify ] && [ "$2" = --print-certs ] || exit 64
cat "$3" || exit 1
! grep -q UNSIGNED "$3"
EOF
chmod +x "$work/apksigner"

cert() { printf 'Signer #1 certificate DN: CN=test\nSigner #1 certificate SHA-256 digest: %s\n' "$1"; }
cert aaaa >"$work/key-a.apk"
cert aaaa >"$work/key-a-again.apk"
cert bbbb >"$work/key-b.apk"
echo "UNSIGNED" >"$work/unsigned.apk"
echo "Verifies" >"$work/no-signer.apk"
{ cert aaaa; printf 'Signer #2 certificate SHA-256 digest: cccc\n'; } >"$work/two-signers.apk"

# expect <exit code> <name> <args...>
expect() {
  local want="$1" name="$2" status=0
  shift 2
  APKSIGNER="$work/apksigner" bash "$check" "$@" >/dev/null 2>&1 || status=$?
  if [ "$status" -ne "$want" ]; then
    echo "FAIL: $name: expected exit $want, got $status"
    failures=$((failures + 1))
  fi
}

expect 0 same-key "$work/key-a.apk" "$work/key-a-again.apk"
expect 1 other-key "$work/key-b.apk" "$work/key-a.apk"
expect 1 new-unsigned "$work/unsigned.apk" "$work/key-a.apk"
expect 1 previous-unsigned "$work/key-a.apk" "$work/unsigned.apk"
expect 1 no-signer "$work/no-signer.apk" "$work/no-signer.apk"
expect 1 extra-signer "$work/two-signers.apk" "$work/key-a.apk"
expect 1 missing-file "$work/missing.apk" "$work/key-a.apk"
expect 2 one-argument "$work/key-a.apk"
expect 2 three-arguments "$work/key-a.apk" "$work/key-a.apk" "$work/key-a.apk"

if [ "$failures" -ne 0 ]; then
  echo "$failures case(s) failed"
  exit 1
fi
echo "release-cert-check: all cases passed"
