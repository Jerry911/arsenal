#!/usr/bin/env sh
# Builds the Docker image with the version of backend/pom.xml (the only place the version is written), so it never has to be typed:
#   ./docker-build.sh                    -> arsenal:1.2.0, arsenal:1.2 and arsenal:latest
#   ./docker-build.sh --no-cache         extra arguments go to docker build
#   IMAGE=registry.example.be/arsenal ./docker-build.sh    another image name
# Then: docker compose up -d   (docker-compose.yml uses arsenal:latest)
set -eu
cd "$(dirname "$0")"
VERSION=$(tr -d '\r' < backend/pom.xml | sed -n 's:^    <version>\([^<]*\)</version>:\1:p' | head -1)
[ -n "$VERSION" ] || { echo "No <version> found in backend/pom.xml" >&2; exit 1; }
IMAGE=${IMAGE:-arsenal}
MINOR=$(echo "$VERSION" | cut -d. -f1-2)
echo "Building $IMAGE:$VERSION (also $IMAGE:$MINOR and $IMAGE:latest)"
docker build --build-arg VERSION="$VERSION" -t "$IMAGE:$VERSION" -t "$IMAGE:$MINOR" -t "$IMAGE:latest" "$@" .
