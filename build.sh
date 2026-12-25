#!/usr/bin/env bash
# Builds the app in a Podman container and copies the APK to dist/.
#
#   bash build.sh            tests, lint and debug APK
#   bash build.sh release    tests, lint and signed release APK
#
# A release needs a keystore and signing/signing.properties with storeFile (path from
# the project folder), storePassword, keyAlias and keyPassword. Git ignores signing/.
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")"

IMAGE=localhost/crypto-price-tracker-build
CACHE_VOLUME=crypto-price-tracker-cache

mode=${1:-debug}
case "$mode" in
    debug)   task=assembleDebug;  apk=app/build/outputs/apk/debug/app-debug.apk ;;
    release) task=signReleaseApk; apk=app/build/outputs/apk/release/app-release.apk ;;
    *) echo "Usage: bash build.sh [debug|release]" >&2; exit 2 ;;
esac

if [[ $mode == release && ! -f signing/signing.properties ]]; then
    echo "signing/signing.properties is missing" >&2
    exit 1
fi

# Read from stdin, so no project files are sent to the image build.
podman build -t "$IMAGE" - < Containerfile

podman run --rm \
    -v "$PWD:/project:Z" \
    -v "$CACHE_VOLUME:/cache" \
    "$IMAGE" \
    sh ./gradlew --no-daemon test lint "$task"

version=$(sed -n "s/^ *versionName '\(.*\)'.*/\1/p" app/build.gradle)
mkdir -p dist
target="dist/crypto-price-tracker-$version-$mode.apk"
cp "$apk" "$target"
echo "APK: $target"
