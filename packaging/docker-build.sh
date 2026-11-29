#!/usr/bin/env bash
# Builds the Docker image locally (e.g. on a NAS) and tags it with the version from backend/pom.xml,
# so there is no second version number to keep up to date:
#   ./packaging/docker-build.sh            -> arsenal:1.1.0 and arsenal:latest
#   IMAGE=myregistry/arsenal ./packaging/docker-build.sh
set -euo pipefail
cd "$(dirname "$0")/.."
VERSION="$(.github/scripts/version.sh)"
IMAGE="${IMAGE:-arsenal}"
docker build -t "$IMAGE:$VERSION" -t "$IMAGE:latest" --label "org.opencontainers.image.version=$VERSION" .
echo "Built $IMAGE:$VERSION"
