#!/usr/bin/env bash
# Show the rule and relative filename, never the matching line or the secret.
set -euo pipefail
input=$(realpath "${1:?report directory required}")
test -d "$input"
output=$(mktemp -d)
trap 'rm -f "$output/findings.json"; rmdir "$output"' EXIT
if ! docker run --rm --user "$(id -u):$(id -g)" -v "$input:/evidence:ro" -v "$output:/out" \
    ghcr.io/gitleaks/gitleaks:v8.30.1 dir /evidence --redact \
    --report-format=json --report-path=/out/findings.json; then
    if test -f "$output/findings.json"; then
        jq -r '.[] | [.RuleID, .File, (.StartLine | tostring)] | @tsv' "$output/findings.json"
    fi
    exit 1
fi
