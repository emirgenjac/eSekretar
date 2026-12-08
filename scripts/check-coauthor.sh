#!/usr/bin/env bash
# Fail if any commit in RANGE has Co-authored-by for Cursor or Claude.
# Usage: check-coauthor.sh <base>..<head>
set -euo pipefail

range="${1:-}"
if [ -z "$range" ]; then
  echo "Nedostaje raspon commitova, npr. base..head." >&2
  exit 2
fi

found=0
while read -r sha; do
  [ -z "$sha" ] && continue
  body="$(git log -1 --format=%B "$sha")"
  if printf '%s\n' "$body" | grep -Eiq 'co-authored-by:.*(cursor|claude)'; then
    echo "Commit $sha ima Co-authored-by Cursor ili Claude:"
    printf '%s\n' "$body" | grep -Ein 'co-authored-by:.*(cursor|claude)' || true
    found=1
  fi
done < <(git rev-list "$range")

if [ "$found" -ne 0 ]; then
  echo "PR se ne može spojiti dok se te linije ne uklone iz poruka commitova." >&2
  exit 1
fi

echo "Nema Co-authored-by Cursor ili Claude u $range."
