#!/usr/bin/env bash
set -euo pipefail

goal="${1:-check}"
if [[ "$goal" != "check" && "$goal" != "format" ]]; then
  echo "Usage: $0 [check|format]" >&2
  exit 2
fi

cd "$(dirname "$0")/.."
ktlint_bin="${KTLINT_BIN:-target/ktlint}"
if [[ ! -x "$ktlint_bin" ]]; then
  mkdir -p "$(dirname "$ktlint_bin")"
  curl -fL "https://github.com/ktlint/ktlint/releases/download/2.0.0-ALPHA-5/ktlint" -o "$ktlint_bin"
  chmod +x "$ktlint_bin"
fi
if [[ "$goal" == "format" ]]; then
  "$ktlint_bin" --format src/main/kotlin src/test/kotlin
else
  "$ktlint_bin" src/main/kotlin src/test/kotlin
fi
