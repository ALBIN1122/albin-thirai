#!/usr/bin/env bash
# Builds the release APK and publishes it as the latest update.
# Usage: scripts/publish-update.sh "What's new, one change per line"
# Raise versionCode and versionName in app/build.gradle.kts first.
set -euo pipefail
cd "$(dirname "$0")/.."
[ -f keystore/keystore.properties ] || { echo "keystore/keystore.properties and its .jks are missing: every update must be signed with the same key." >&2; exit 1; }
notes="${1:?Give the release notes as the first argument}"
version=$(sed -n 's/.*versionName = "\(.*\)".*/\1/p' app/build.gradle.kts)
python3 scripts/check_regex_icu.py || { [ $? -eq 1 ] && exit 1; }
gradle_cmd=$([ -x ./gradlew ] && echo ./gradlew || echo gradle)
$gradle_cmd testReleaseUnitTest assembleRelease -q
mkdir -p updates
cp app/build/outputs/apk/release/app-release.apk updates/AlbinThirai.apk
python3 - "$version" "$notes" <<'PY'
import json, sys
json.dump({
    "version": sys.argv[1],
    "notes": sys.argv[2],
    "apk": f"https://raw.githubusercontent.com/ALBIN1122/albin-thirai/main/updates/AlbinThirai.apk",
}, open("updates/update.json", "w"), ensure_ascii=False, indent=2)
PY
echo "Built $version. Commit updates/ and push to main: installed apps will offer the update."
