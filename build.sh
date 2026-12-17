#!/usr/bin/env bash
# Build locally with a JDK, Android SDK and a pinned Gradle distribution.
set -eu -o pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:=${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
export ANDROID_HOME
if [[ ! -r "$ANDROID_HOME/platforms/android-36/android.jar" ]]; then
    echo 'Android SDK platform 36 is required. Set ANDROID_HOME to its SDK directory.' >&2
    exit 2
fi
version=8.11.1
sha=f397b287023acdba1e9f6fc5ea72d22dd63669d59ed4a289a29b1a76eee151c6
cache="${XDG_CACHE_HOME:-$HOME/.cache}/harbour-client"
if [[ ! -x "$cache/gradle-$version/bin/gradle" ]]; then
    mkdir -p "$cache"
    tmp="$(mktemp -d "$cache/download.XXXXXX")"
    trap 'rm -rf -- "$tmp"' EXIT
    curl --fail --show-error --location --proto '=https' --proto-redir '=https' \
        "https://services.gradle.org/distributions/gradle-$version-bin.zip" -o "$tmp/gradle.zip"
    printf '%s  %s\n' "$sha" "$tmp/gradle.zip" | sha256sum --check -
    unzip -q "$tmp/gradle.zip" -d "$tmp"
    mv -T "$tmp/gradle-$version" "$cache/gradle-$version"
fi
JAVA_EXEC=java
if [[ -n "${JAVA_HOME:-}" ]]; then JAVA_EXEC="$JAVA_HOME/bin/java"; fi
PATH="$(dirname "$(command -v "$JAVA_EXEC")"):$PATH" bash check.sh
"$cache/gradle-$version/bin/gradle" --no-daemon :app:assembleDebug
echo "APK in app/build/outputs/apk/debug/app-debug.apk"
