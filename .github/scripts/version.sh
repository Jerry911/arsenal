#!/usr/bin/env bash
# Prints the project version. The ONLY place the version is kept is <version> in backend/pom.xml.
set -euo pipefail
cd "$(dirname "$0")/../.."
python3 - <<'PY'
import xml.etree.ElementTree as ET
ns = {"m": "http://maven.apache.org/POM/4.0.0"}
print(ET.parse("backend/pom.xml").getroot().find("m:version", ns).text.strip())
PY
