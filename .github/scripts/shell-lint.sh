#!/usr/bin/env bash
# Lint shell scripts (*.sh) using ShellCheck.
# Usage: shell-lint.sh [path...]  (defaults to repository root)
set -euo pipefail

shellcheck_bin="${SHELLCHECK:-shellcheck}"
if (($# > 0)); then
  targets=("$@")
else
  targets=("$(cd "$(dirname "$0")/../.." && pwd)")
fi

files=()
while IFS= read -r -d '' file; do
  files+=("$file")
done < <(
  find "${targets[@]}" \
    \( -name .git -o -name node_modules -o -name build -o -name .gradle -o -name .next -o -name DerivedData \) -prune \
    -o -name '*.sh' -type f -print0
)

if ((${#files[@]} == 0)); then
  echo "shell-lint: no *.sh files found under: ${targets[*]}" >&2
  exit 1
fi

"$shellcheck_bin" "${files[@]}"
