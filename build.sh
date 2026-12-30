#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
export JAVA_HOME="$PROJECT_DIR/.toolchain/jdk17"
export ANDROID_HOME="$PROJECT_DIR/.toolchain/android-sdk"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export ANDROID_USER_HOME="$PROJECT_DIR/.toolchain/android-user"
export GRADLE_USER_HOME="$PROJECT_DIR/.toolchain/gradle-home"
mkdir -p "$ANDROID_USER_HOME" "$GRADLE_USER_HOME"
export PATH="$JAVA_HOME/bin:$PROJECT_DIR/.toolchain/gradle/gradle-8.11.1/bin:$ANDROID_HOME/platform-tools:$PATH"

AAPT2_ARM64="$ANDROID_HOME/build-tools/35.0.0/aapt2"

cmd="${1:-build}"
shift || true

case "$cmd" in
  build)
    exec gradle -Pandroid.aapt2FromMavenOverride="$AAPT2_ARM64" assembleDebug "$@"
    ;;
  install)
    gradle -Pandroid.aapt2FromMavenOverride="$AAPT2_ARM64" assembleDebug
    HOME="$ANDROID_USER_HOME" adb install -r "$PROJECT_DIR/app/build/outputs/apk/debug/app-debug.apk"
    ;;
  adb)
    HOME="$ANDROID_USER_HOME" exec adb "$@"
    ;;
  gradle)
    exec gradle -Pandroid.aapt2FromMavenOverride="$AAPT2_ARM64" "$@"
    ;;
  *)
    echo "Usage: ./build.sh [build | install | adb <args...> | gradle <args...>]"
    exit 1
    ;;
esac
