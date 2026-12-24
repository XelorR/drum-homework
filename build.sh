#!/usr/bin/env bash
# Build Drum Homework APK on Arch/CachyOS, Ubuntu, Debian, Fedora, openSUSE or macOS.
#   ./build.sh            -> installs deps (once), builds dist/drum-homework.apk
#   ./build.sh --install  -> also installs to a USB-connected phone via adb
# Keep it compatible with bash 3.2, which is what macOS ships.
set -euo pipefail
cd "$(dirname "$0")"

GRADLE_VERSION=8.10.2
CMDLINE_TOOLS_VERSION=11076708
TOOLS="$PWD/.tools"

log() { printf '\n\033[1;35m==> %s\033[0m\n' "$*"; }
die() { printf 'Error: %s\n' "$*" >&2; exit 1; }

INSTALL=0
case "${1:-}" in
  "") ;;
  --install) INSTALL=1 ;;
  *) die "usage: $0 [--install]" ;;
esac

# 0. Platform
ARCH="$(uname -m)"
case "$(uname -s)" in
  Darwin)
    OS=mac; FAMILY=mac
    SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
    ;;
  Linux)
    OS=linux
    # Google ships the Android build tools (aapt2) for x86_64 Linux only
    [[ "$ARCH" == x86_64 ]] || die "Linux on $ARCH is not supported by the Android build tools"
    SDK="${ANDROID_HOME:-$HOME/Android/Sdk}"
    ID=""; ID_LIKE=""
    [[ -r /etc/os-release ]] && . /etc/os-release
    case " $ID $ID_LIKE " in
      *" arch "*)                   FAMILY=arch ;;
      *" debian "*|*" ubuntu "*)    FAMILY=debian ;;
      *" fedora "*)                 FAMILY=fedora ;;
      *suse*)                       FAMILY=suse ;;
      *)                            FAMILY=unknown ;;
    esac
    ;;
  *) die "unsupported system: $(uname -s)" ;;
esac

# 1. System packages
as_root() { if [[ $(id -u) == 0 ]]; then "$@"; else sudo "$@"; fi; }

pkg_install() {
  log "Installing: $*"
  case "$FAMILY" in
    arch)   as_root pacman -S --needed --noconfirm "$@" ;;
    debian) as_root apt-get update && as_root apt-get install -y "$@" ;;
    fedora) as_root dnf install -y "$@" ;;
    suse)   as_root zypper --non-interactive install "$@" ;;
    *)      return 1 ;;
  esac
}

for tool in curl unzip; do
  command -v "$tool" >/dev/null || pkg_install "$tool" || die "please install $tool"
done

# A JDK that both Gradle and the Android plugin accept: 17 to 21
jdk_ok() {
  [[ -n "$1" && -x "$1/bin/javac" && -x "$1/bin/jlink" ]] || return 1
  local v
  v="$("$1/bin/javac" -version 2>&1 | sed -n 's/^javac \([0-9][0-9]*\).*/\1/p')"
  [[ -n "$v" ]] && ((v >= 17 && v <= 21))
}

find_jdk() {
  local d
  for d in "${JAVA_HOME:-}" \
           /usr/lib/jvm/* /usr/lib64/jvm/* \
           /opt/homebrew/opt/openjdk@{17,21}/libexec/openjdk.jdk/Contents/Home \
           /usr/local/opt/openjdk@{17,21}/libexec/openjdk.jdk/Contents/Home \
           /Library/Java/JavaVirtualMachines/*/Contents/Home \
           "$TOOLS"/jdk/* "$TOOLS"/jdk/*/Contents/Home; do
    if jdk_ok "$d"; then echo "$d"; return 0; fi
  done
  return 1
}

install_jdk_package() {
  local v name
  for v in 17 21; do
    case "$FAMILY" in
      arch)        name="jdk$v-openjdk" ;;
      debian)      name="openjdk-$v-jdk-headless" ;;
      fedora|suse) name="java-$v-openjdk-devel" ;;
      *)           return 1 ;;
    esac
    pkg_install "$name" && return 0
  done
  return 1
}

# Portable JDK inside the repo, for systems that have no suitable package. No root needed.
download_jdk() {
  local arch
  case "$ARCH" in
    x86_64)        arch=x64 ;;
    arm64|aarch64) arch=aarch64 ;;
    *)             die "no JDK download for $ARCH, install JDK 17 and set JAVA_HOME" ;;
  esac
  log "Downloading Temurin JDK 17 to $TOOLS/jdk"
  mkdir -p "$TOOLS/jdk"
  curl -fL -o "$TOOLS/jdk.tar.gz" "https://api.adoptium.net/v3/binary/latest/17/ga/$OS/$arch/jdk/hotspot/normal/eclipse"
  tar -xzf "$TOOLS/jdk.tar.gz" -C "$TOOLS/jdk"
  rm "$TOOLS/jdk.tar.gz"
}

if ! JDK="$(find_jdk)"; then
  install_jdk_package || true
  if ! JDK="$(find_jdk)"; then
    download_jdk
    JDK="$(find_jdk)" || die "no working JDK 17-21 found"
  fi
fi
export JAVA_HOME="$JDK"
export PATH="$JAVA_HOME/bin:$PATH"
log "Using JDK: $JAVA_HOME"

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
  mkdir -p "$SDK/cmdline-tools" "$TOOLS"
  curl -fL -o "$TOOLS/cmdline.zip" \
    "https://dl.google.com/android/repository/commandlinetools-$OS-${CMDLINE_TOOLS_VERSION}_latest.zip"
  rm -rf "$SDK/cmdline-tools/latest" "$SDK/cmdline-tools/cmdline-tools"
  unzip -q -o "$TOOLS/cmdline.zip" -d "$SDK/cmdline-tools"
  mv "$SDK/cmdline-tools/cmdline-tools" "$SDK/cmdline-tools/latest"
  rm "$TOOLS/cmdline.zip"
fi
export ANDROID_HOME="$SDK"
if [[ ! -d "$SDK/platforms/android-35" || ! -d "$SDK/build-tools/35.0.0" || ! -x "$SDK/platform-tools/adb" ]]; then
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

if ((INSTALL)); then
  log "Installing to device"
  ADB="$(command -v adb || echo "$SDK/platform-tools/adb")"
  if ! "$ADB" install -r dist/drum-homework.apk; then
    echo "Check that USB debugging is on and the phone allows this computer." >&2
    [[ $OS == linux ]] && echo "'no permissions' means missing udev rules (package android-udev or android-sdk-platform-tools-common)." >&2
    exit 1
  fi
fi
