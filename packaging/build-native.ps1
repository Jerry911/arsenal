# Builds a native, self-contained Arsenal application for Windows with jpackage.
# The result bundles its own Java runtime: no Java installation needed.
#
#   .\packaging\build-native.ps1              # portable folder, zipped (no extra tools needed)
#   .\packaging\build-native.ps1 -Type msi    # installer, requires the WiX Toolset on the PATH
#
# Requirements: JDK 25+, Maven 3.9+, Node.js 22+
param([string]$Type = "app-image")
$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..")

[xml]$pom = Get-Content backend/pom.xml
$version = $pom.project.version
$out = "packaging/out"

Write-Host "==> Building Arsenal $version ($Type)"
mvn -B -q -f backend/pom.xml -DskipTests package
if ($LASTEXITCODE -ne 0) { throw "Maven build failed" }

if (Test-Path $out) { Remove-Item -Recurse -Force $out }
New-Item -ItemType Directory -Force "$out/input" | Out-Null
Copy-Item backend/target/arsenal.jar "$out/input/"

$jpArgs = @(
  "--type", $Type,
  "--name", "Arsenal",
  "--app-version", $version,
  "--vendor", "Arsenal contributors",
  "--copyright", "GPL-3.0-or-later",
  "--description", "Weapon and licence manager for Belgian sport shooters",
  "--input", "$out/input",
  "--main-jar", "arsenal.jar",
  "--java-options", "-Dspring.profiles.active=desktop",
  "--java-options", "-XX:MaxRAMPercentage=50",
  "--jlink-options", "--strip-debug --no-man-pages --no-header-files",
  "--icon", "packaging/icons/arsenal.ico",
  "--dest", $out
)
if ($Type -ne "app-image") {
  $jpArgs += @("--win-menu", "--win-shortcut", "--win-dir-chooser", "--win-menu-group", "Arsenal",
               "--win-upgrade-uuid", "6f1d0c62-6a7e-4b8e-9d0a-3b1a2f9c7e11")
}
& jpackage @jpArgs
if ($LASTEXITCODE -ne 0) { throw "jpackage failed" }

if ($Type -eq "app-image") {
  Compress-Archive -Path "$out/Arsenal" -DestinationPath "$out/arsenal-$version-windows-x64.zip" -Force
}
Write-Host "==> Done:"
Get-ChildItem $out -Exclude input | Select-Object Name
