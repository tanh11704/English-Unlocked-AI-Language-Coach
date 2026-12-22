#!/usr/bin/env bash
# Breaking-change gate for api/API_SPEC.yaml.
#
# Inputs (env):
#   EVENT_NAME      pull_request | push
#   BASE_REF        commit to compare with (PR: HEAD^1 of the merge commit, push: github.event.before)
#   APPROVED_LABEL  "true" when the PR carries breaking-change-approved
#   OASDIFF         oasdiff binary (default: oasdiff)
#   BASE_SPEC_FILE / REVISION_SPEC_FILE  compare two files instead (used by oasdiff-selftest.sh)
#
# Exit codes: 0 compatible or report-only, 1 breaking change on a PR without the label,
# 2 tool or input error. The label and push mode only waive breaking changes, never errors.
set -uo pipefail

readonly BREAKING=1 TOOL_ERROR=2
oasdiff=${OASDIFF:-oasdiff}
levels=.github/oasdiff/severity-levels.txt
spec=${REVISION_SPEC_FILE:-api/API_SPEC.yaml}
event=${EVENT_NAME:-}

fail() {
  echo "::error::$1" >&2
  exit "$TOOL_ERROR"
}

[[ "$event" == pull_request || "$event" == push ]] || fail "EVENT_NAME must be pull_request or push, got '$event'"

if [[ -n "${BASE_SPEC_FILE:-}" ]]; then
  base=$BASE_SPEC_FILE
else
  base_ref=${BASE_REF:-}
  [[ -n "$base_ref" ]] || fail "BASE_REF is required"
  if [[ "$base_ref" =~ ^0+$ ]]; then
    # Only the push that creates main has no previous commit; a PR always has a base.
    [[ "$event" == push ]] || fail "pull request has no base commit to compare with"
    echo "First push to main: no previous commit to compare with, skipping."
    exit 0
  fi
  if ! git cat-file -e "$base_ref^{commit}" 2>/dev/null && [[ "$base_ref" =~ ^[0-9a-f]{40}$ ]]; then
    git fetch --no-tags --depth=1 origin "$base_ref" >/dev/null 2>&1 || true
  fi
  base="$(mktemp)"
  trap 'rm -f "$base"' EXIT
  git show "$base_ref:api/API_SPEC.yaml" >"$base" 2>/dev/null || fail "cannot read api/API_SPEC.yaml at $base_ref"
fi

if [[ "$event" == pull_request && "${APPROVED_LABEL:-false}" != true ]]; then
  enforce=true
else
  enforce=false
fi

{
  echo "### OpenAPI changes"
  "$oasdiff" changelog "$base" "$spec" --format markdown
} >>"${GITHUB_STEP_SUMMARY:-/dev/stdout}" || fail "oasdiff changelog failed"

if [[ "$enforce" == true ]]; then
  "$oasdiff" breaking "$base" "$spec" --severity-levels "$levels" --fail-on ERR
  status=$?
  if ((status == 0)); then exit 0; fi
  if ((status == BREAKING)); then
    echo "::error::Breaking API change. Add the breaking-change-approved label if it is intended." >&2
    exit "$BREAKING"
  fi
  fail "oasdiff breaking failed with exit code $status"
fi

if [[ "$event" == push ]]; then
  echo "Push to main: reporting breaking changes without failing."
else
  echo "breaking-change-approved label present: reporting breaking changes without failing."
fi
"$oasdiff" breaking "$base" "$spec" --severity-levels "$levels" || fail "oasdiff breaking failed"
