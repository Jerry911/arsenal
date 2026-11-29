#!/usr/bin/env bash
# Prints the CHANGELOG.md section of one version (without its heading), e.g. release-notes.sh 1.1.0
# Exits with an error when CHANGELOG.md has no section for that version.
set -euo pipefail
cd "$(dirname "$0")/../.."
VERSION="${1:?usage: release-notes.sh <version>}"
NOTES="$(awk -v v="$VERSION" '
  /^## \[/ { if (found) exit; if (index($0, "## [" v "]") == 1) { found = 1; next } }
  found && /^\[[^]]+\]: / { exit }
  found { print }
' CHANGELOG.md)"
if [[ -z "${NOTES//[$'\t\r\n ']/}" ]]; then
  echo "CHANGELOG.md has no section '## [$VERSION]'. Add release notes before raising the version." >&2
  exit 1
fi
printf '%s\n' "$NOTES"
