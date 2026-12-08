#!/usr/bin/env bash
# Builds and signs the release APK to upload to GitHub Releases.
#
# F-Droid builds the same tag and checks that its APK is identical to this one apart from
# the signature (reproducible build), then publishes this developer-signed APK.
# See https://f-droid.org/docs/Reproducible_Builds/
#
# Usage (from the repository root, with the release tag checked out):
#   tools/release-apk.sh /path/to/release-key.jks key-alias
set -euo pipefail

KEYSTORE=${1:?usage: tools/release-apk.sh KEYSTORE KEY_ALIAS}
ALIAS=${2:?usage: tools/release-apk.sh KEYSTORE KEY_ALIAS}

fail() { echo "ERROR: $*" >&2; exit 1; }

# 1. Exactly the tagged commit, with no local changes (the commit is embedded in the APK)
TAG=$(git describe --exact-match --tags HEAD 2>/dev/null) || fail "HEAD is not a tag. Run: git checkout vX.Y.Z"
[ -z "$(git status --porcelain)" ] || fail "the working tree has local changes (git status)"
VERSION=${TAG#v}

# 2. No personal settings that change the APK (cospendHost would change the manifest)
if [ -f local.properties ] && grep -q '^cospendHost' local.properties; then
    fail "comment out cospendHost in local.properties for release builds"
fi

# 3. JDK 21, like the F-Droid build server (other versions produce different DEX files)
JAVA_MAJOR=$(java -version 2>&1 | sed -n 's/.*version "\([0-9]*\).*/\1/p' | head -1)
[ "$JAVA_MAJOR" = "21" ] || fail "JDK 21 is required (found: $JAVA_MAJOR). Set JAVA_HOME to a JDK 21."

# 4. apksigner from build-tools 34 (35+ produces APKs that F-Droid cannot verify)
SDK_DIR=${ANDROID_HOME:-$(sed -n 's/^sdk.dir=//p' local.properties 2>/dev/null)}
APKSIGNER="$SDK_DIR/build-tools/34.0.0/apksigner"
[ -x "$APKSIGNER" ] || fail "$APKSIGNER not found. Install it: sdkmanager \"build-tools;34.0.0\""

# 5. Clean build of the published flavor
./gradlew --stop >/dev/null 2>&1 || true
./gradlew clean assembleNormalRelease --no-daemon --no-build-cache

UNSIGNED=app/build/outputs/apk/normal/release/app-normal-release-unsigned.apk
[ -f "$UNSIGNED" ] || fail "$UNSIGNED was not built"

# 6. Sign
mkdir -p dist
OUT="dist/ErdibanApp-$VERSION.apk"
"$APKSIGNER" sign --ks "$KEYSTORE" --ks-key-alias "$ALIAS" --out "$OUT" "$UNSIGNED"
rm -f "$OUT.idsig"
"$APKSIGNER" verify "$OUT"

echo
echo "Signed APK: $OUT"
echo "Upload it to the GitHub release of $TAG with exactly this file name."
echo
echo "Signing certificate (AllowedAPKSigningKeys in the F-Droid metadata):"
"$APKSIGNER" verify --print-certs "$OUT" | sed -n 's/.*SHA-256 digest: //p' | head -1
