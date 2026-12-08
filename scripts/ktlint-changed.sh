#!/usr/bin/env bash
set -euo pipefail

goal="${1:-check}"
if [[ "$goal" != "check" && "$goal" != "format" ]]; then
  echo "Usage: $0 [check|format]" >&2
  exit 2
fi

cd "$(dirname "$0")/.."

includes=()
while IFS= read -r file; do
  case "$file" in
    src/main/kotlin/*) includes+=("${file#src/main/kotlin/}") ;;
    src/test/kotlin/*) includes+=("${file#src/test/kotlin/}") ;;
  esac
done < <(
  {
    git diff --name-only --diff-filter=ACMR HEAD -- '*.kt'
    git ls-files --others --exclude-standard -- '*.kt'
  } | sort -u
)

if ((${#includes[@]} == 0)); then
  echo "No changed Kotlin files to ${goal}."
  exit 0
fi

include_list="$(IFS=,; echo "${includes[*]}")"
echo "ktlint ${goal} on ${#includes[@]} changed Kotlin files"
./mvnw "ktlint:${goal}" "-Dktlint.includes=${include_list}"
