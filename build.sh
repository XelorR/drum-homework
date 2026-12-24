#!/usr/bin/env bash
# Build Drum Homework APK on Arch Linux / CachyOS.
#   ./build.sh            -> installs deps (once), builds dist/drum-homework.apk
#   ./build.sh --install  -> also installs to a USB-connected phone via adb
set -euo pipefail
cd "$(dirname "$0")"

GRADLE_VERSION=8.10.2
CMDLINE_TOOLS_ZIP=commandlinetools-linux-11076708_latest.zip
SDK="${ANDROID_HOME:-$HOME/Android/Sdk}"
TOOLS="$PWD/.tools"

log() { printf '\n\033[1;35m==> %s\033[0m\n' "$*"; }

# 1. System packages
PKGS=(jdk17-openjdk unzip curl)
[[ "${1:-}" == "--install" ]] && PKGS+=(android-tools)
MISSING=()
for p in "${PKGS[@]}"; do pacman -Q "$p" &>/dev/null || MISSING+=("$p"); done
if ((${#MISSING[@]})); then
  log "Installing: ${MISSING[*]}"
  sudo pacman -S --needed --noconfirm "${MISSING[@]}"
fi
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
export PATH="$JAVA_HOME/bin:$PATH"
java -version 2>&1 | head -1

# 2. Gradle (pinned, local to repo)
GRADLE="$TOOLS/gradle-$GRADLE_VERSION/bin/gradle"
if [[ ! -x "$GRADLE" ]]; then
  log "Downloading Gradle $GRADLE_VERSION"
  mkdir -p "$TOOLS"
  curl -fL -o "$TOOLS/gradle.zip" "https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip"
  unzip -q -o "$TOOLS/gradle.zip" -d "$TOOLS" && rm "$TOOLS/gradle.zip"
fi

# 3. Android SDK
SDKMANAGER="$SDK/cmdline-tools/latest/bin/sdkmanager"
if [[ ! -x "$SDKMANAGER" ]]; then
  log "Downloading Android command-line tools to $SDK"
  mkdir -p "$SDK/cmdline-tools"
  curl -fL -o "$TOOLS/cmdline.zip" "https://dl.google.com/android/repository/$CMDLINE_TOOLS_ZIP"
  rm -rf "$SDK/cmdline-tools/latest" "$SDK/cmdline-tools/cmdline-tools"
  unzip -q -o "$TOOLS/cmdline.zip" -d "$SDK/cmdline-tools"
  mv "$SDK/cmdline-tools/cmdline-tools" "$SDK/cmdline-tools/latest"
  rm "$TOOLS/cmdline.zip"
fi
export ANDROID_HOME="$SDK"
if [[ ! -d "$SDK/platforms/android-35" || ! -d "$SDK/build-tools/35.0.0" ]]; then
  log "Installing SDK packages (accepting licenses)"
  yes | "$SDKMANAGER" --licenses >/dev/null || true
  "$SDKMANAGER" "platform-tools" "platforms;android-35" "build-tools;35.0.0"
fi
echo "sdk.dir=$SDK" > local.properties

# 4. Build
log "Building APK"
"$GRADLE" --no-daemon assembleDebug
mkdir -p dist
cp app/build/outputs/apk/debug/app-debug.apk dist/drum-homework.apk
log "Done: $PWD/dist/drum-homework.apk"

if [[ "${1:-}" == "--install" ]]; then
  log "Installing to device"
  adb install -r dist/drum-homework.apk
fi
