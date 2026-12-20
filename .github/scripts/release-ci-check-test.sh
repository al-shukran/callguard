#!/usr/bin/env bash
# Self-test for release-ci-check.sh. A stub gh serves each case's API reply, and the test checks the exit code.
# Run locally with: bash .github/scripts/release-ci-check-test.sh
set -euo pipefail

script_dir="$(cd "$(dirname "$0")" && pwd)"
check="$script_dir/release-ci-check.sh"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
failures=0
sha=0123456789abcdef0123456789abcdef01234567

# The stub logs its arguments, prints $REPLY_FILE through the --jq filter, and fails when GH_FAIL=1.
mkdir "$work/bin"
cat > "$work/bin/gh" <<'STUB'
#!/usr/bin/env bash
printf '%s\n' "$*" > "$ARGS_FILE"
[ "${GH_FAIL:-0}" = 1 ] && { echo "gh: HTTP 502" >&2; exit 1; }
filter=""
while [ "$#" -gt 0 ]; do
  if [ "$1" = --jq ]; then filter="$2"; shift; fi
  shift
done
# gh exits 1 when its --jq filter fails.
if [ -n "$filter" ]; then jq -r "$filter" "$REPLY_FILE" || exit 1; else cat "$REPLY_FILE"; fi
STUB
chmod +x "$work/bin/gh"

# expect <exit code> <name> <API reply> [GH_FAIL]
expect() {
  local status=0
  printf '%s' "$3" > "$work/reply"
  PATH="$work/bin:$PATH" GITHUB_REPOSITORY=example/callguard REPLY_FILE="$work/reply" ARGS_FILE="$work/args" \
    GH_FAIL="${4:-0}" bash "$check" "$sha" >/dev/null 2>&1 || status=$?
  if [ "$status" -ne "$1" ]; then
    echo "FAIL: $2: expected exit $1, got $status"
    failures=$((failures + 1))
  fi
}

expect 0 one-success '{"workflow_runs":[{"conclusion":"failure"},{"conclusion":"success"}]}'
expect 1 failure-only '{"workflow_runs":[{"conclusion":"failure"}]}'
expect 1 cancelled-only '{"workflow_runs":[{"conclusion":"cancelled"}]}'
expect 1 still-running '{"workflow_runs":[{"conclusion":null}]}'
expect 1 no-runs '{"workflow_runs":[]}'
expect 1 api-error '{}' 1
expect 1 null-runs '{"workflow_runs":null}'
# gh exits 0 but the reply is not a count. A bare [ "$green" -lt 1 ] errors here and lets the release through.
expect 1 empty-reply ''

status=0
bash "$check" >/dev/null 2>&1 || status=$?
if [ "$status" -ne 2 ]; then
  echo "FAIL: no-argument: expected exit 2, got $status"
  failures=$((failures + 1))
fi

# Only push runs of ci.yml on master for this commit count.
expect 0 query '{"workflow_runs":[{"conclusion":"success"}]}'
for want in "repos/example/callguard/actions/workflows/ci.yml/runs?" "event=push" "branch=master" "head_sha=$sha"; do
  if ! grep -qF "$want" "$work/args"; then
    echo "FAIL: query: missing $want"
    failures=$((failures + 1))
  fi
done

if [ "$failures" -ne 0 ]; then
  echo "$failures case(s) failed"
  exit 1
fi
echo "release-ci-check: all cases passed"
