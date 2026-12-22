#!/usr/bin/env bash
set -euo pipefail

repo_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
source_file="$repo_dir/docs/database-and-workflows.md"
checked_in_svg="$repo_dir/docs/database-er-diagram.svg"

if ! command -v mmdc >/dev/null 2>&1; then
  echo "Mermaid CLI (mmdc) is required. Install it with: npm install --global @mermaid-js/mermaid-cli" >&2
  exit 2
fi

temporary_dir="$(mktemp -d)"
trap 'rm -rf "$temporary_dir"' EXIT
mmdc -i "$source_file" -o "$temporary_dir/render.svg" >/dev/null

rendered_svg="$temporary_dir/render-1.svg"
if [[ ! -f "$rendered_svg" ]]; then
  echo "Mermaid CLI did not produce the expected ER diagram SVG." >&2
  exit 2
fi

if ! cmp -s "$rendered_svg" "$checked_in_svg"; then
  echo "The checked-in ER diagram is out of date. Regenerate it with:" >&2
  echo "  mmdc -i docs/database-and-workflows.md -o /tmp/database-er-diagram.svg" >&2
  echo "  cp /tmp/database-er-diagram-1.svg docs/database-er-diagram.svg" >&2
  exit 1
fi

echo "ER diagram SVG is up to date."
