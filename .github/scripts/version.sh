#!/usr/bin/env sh
# Prints the project version. The ONLY place the version is kept is <version> in backend/pom.xml.
set -eu
cd "$(dirname "$0")/../.."
VERSION=$(tr -d '\r' < backend/pom.xml | sed -n 's:^    <version>\([^<]*\)</version>:\1:p' | head -1)
[ -n "$VERSION" ] || { echo "No <version> found in backend/pom.xml" >&2; exit 1; }
echo "$VERSION"
