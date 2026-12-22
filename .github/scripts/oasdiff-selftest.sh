#!/usr/bin/env bash
# Runs openapi-compat.sh with the real oasdiff on tests/ci/oasdiff fixtures to prove that
# .github/oasdiff/severity-levels.txt and the exit-code mapping behave as AC5 requires.
# Fixture names end in .breaking.yaml (expect 1), .compatible.yaml (expect 0) or .error.yaml (expect 2).
set -uo pipefail

dir=tests/ci/oasdiff
gate=.github/scripts/openapi-compat.sh
failures=0 total=0

for revision in "$dir"/cases/*.yaml; do
  name=$(basename "$revision" .yaml)
  case "${name##*.}" in
    breaking) expected=1 ;;
    compatible) expected=0 ;;
    error) expected=2 ;;
    *) echo "unknown expectation in $name" >&2; exit 2 ;;
  esac
  EVENT_NAME=pull_request APPROVED_LABEL=false GITHUB_STEP_SUMMARY=/dev/null \
    BASE_SPEC_FILE="$dir/base.yaml" REVISION_SPEC_FILE="$revision" \
    bash "$gate" >/dev/null 2>&1
  actual=$?
  total=$((total + 1))
  if ((actual == expected)); then
    printf 'ok    %-52s exit=%s\n' "$name" "$actual"
  else
    printf 'FAIL  %-52s exit=%s expected=%s\n' "$name" "$actual" "$expected"
    failures=$((failures + 1))
  fi
done

echo "$((total - failures))/$total fixtures classified as expected"
((total > 0 && failures == 0))
