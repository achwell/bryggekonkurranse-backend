#!/usr/bin/env bash
set -euo pipefail

reset=false
if [[ ${1:-} == --reset ]]; then
    reset=true
    shift
fi

usage() {
    echo "Bruk: $0 [--reset] [MariaDB-tilkoblingsvalg] databasenavn"
    echo "  --reset  Nullstill Bryggetest og kjør deretter alle fem oppsettskriptene."
}

if [[ ${1:-} == --help ]]; then
    usage
    exit 0
fi

if (( $# == 0 )); then
    usage >&2
    exit 2
fi

script_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
sql_files=(
    "$script_dir/01-testdata.sql"
    "$script_dir/02-testdata-judging.sql"
    "$script_dir/03-testdata-category-finals.sql"
    "$script_dir/04-testdata-overall-final.sql"
    "$script_dir/05-testdata-publish-results.sql"
)
if [[ $reset == true ]]; then
    sql_files=("$script_dir/reset-testdata.sql" "${sql_files[@]}")
fi

cat -- "${sql_files[@]}" | mariadb --batch "$@" --skip-force
