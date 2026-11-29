#!/usr/bin/env bash
# Builds a native, self-contained Arsenal application for the current OS with jpackage.
# The result bundles its own Java runtime: no Java installation needed on the target machine.
#
#   ./packaging/build-native.sh               # app-image (portable folder), then zipped
#   ./packaging/build-native.sh deb           # Linux installer (.deb)   - also: rpm
#   ./packaging/build-native.sh dmg           # macOS disk image         - also: pkg
#
# Windows: use packaging\build-native.ps1
# Requirements: JDK 25+, Maven 3.9+, Node.js 22+
set -euo pipefail
cd "$(dirname "$0")/.."

TYPE="${1:-app-image}"
VERSION="$(sh .github/scripts/version.sh)"   # through sh: works without the execute permission (lost via Windows, a zip, ...)
OUT="packaging/out"

echo "==> Building Arsenal $VERSION ($TYPE)"
if [[ ! -f backend/target/arsenal.jar || "${SKIP_BUILD:-false}" != "true" ]]; then
  mvn -B -q -f backend/pom.xml -DskipTests package
fi

rm -rf "$OUT"
mkdir -p "$OUT/input"
cp backend/target/arsenal.jar "$OUT/input/"

ARGS=(
  --type "$TYPE"
  --name Arsenal
  --app-version "$VERSION"
  --vendor "Arsenal contributors"
  --copyright "GPL-3.0-or-later"
  --description "Weapon and licence manager for Belgian sport shooters"
  --input "$OUT/input"
  --main-jar arsenal.jar
  --java-options "-Dspring.profiles.active=desktop"
  --java-options "-XX:MaxRAMPercentage=50"
  --jlink-options "--strip-debug --no-man-pages --no-header-files"
  --dest "$OUT"
)

case "$(uname -s)" in
  Darwin)
    ARGS+=(--icon packaging/icons/arsenal.icns --mac-package-identifier com.pleysje.arsenal --mac-package-name Arsenal)
    ;;
  Linux)
    ARGS+=(--icon packaging/icons/arsenal.png)
    if [[ "$TYPE" == "deb" || "$TYPE" == "rpm" ]]; then
      ARGS+=(--linux-shortcut --linux-menu-group Utility --linux-app-category utils --linux-package-name arsenal)
    fi
    ;;
esac

jpackage "${ARGS[@]}"

if [[ "$TYPE" == "app-image" ]]; then
  OS="$(uname -s | tr '[:upper:]' '[:lower:]')"; ARCH="$(uname -m)"
  (cd "$OUT" && if [[ "$OS" == "darwin" ]]; then ditto -c -k --keepParent Arsenal.app "arsenal-$VERSION-macos-$ARCH.zip"; else tar czf "arsenal-$VERSION-linux-$ARCH.tar.gz" Arsenal; fi)
fi
echo "==> Done:"
ls -1 "$OUT" | grep -v input
