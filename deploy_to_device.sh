#!/usr/bin/env bash
# ==============================================================================
# ShadowNet Calculator - build, install and launch on a connected Android device
# ==============================================================================
#
# Canonical build path: the repository Gradle wrapper (./gradlew). No global Gradle.
# The APK is always built before installation; a failed build stops the script before
# any adb install can run. Existing application data is not cleared or uninstalled.
#
# Usage:
#   ./deploy_to_device.sh                     # select the only connected device
#   ./deploy_to_device.sh --device <serial>   # explicitly select a device
#   DEVICE_ID=<serial> ./deploy_to_device.sh  # environment-based selection
#   ./deploy_to_device.sh --help
#
# Environment:
#   JAVA_HOME        Preferred JDK (JDK 17+; the project is verified with JBR 21)
#   ANDROID_HOME     Android SDK root (or use local.properties)
#   ANDROID_SDK_ROOT Alternative Android SDK root
#   DEVICE_ID        Explicit adb serial when multiple devices are connected
# ==============================================================================

set -euo pipefail

GREEN='\033[0;32m'
BLUE='\033[0;34m'
YELLOW='\033[1;33m'
RED='\033[0;31m'
NC='\033[0m'

PACKAGE_NAME="com.shadownet.calculator"
MAIN_ACTIVITY=".app.MainActivity"
APK_RELATIVE_PATH="app/build/outputs/apk/debug/app-debug.apk"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

usage() {
    sed -n '2,28p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'
}

DEVICE_ID="${DEVICE_ID:-}"
while [ "$#" -gt 0 ]; do
    case "$1" in
        --device|-d)
            if [ "$#" -lt 2 ] || [ -z "${2:-}" ]; then
                echo -e "${RED}Error: --device requires an adb serial.${NC}" >&2
                exit 2
            fi
            DEVICE_ID="$2"
            shift 2
            ;;
        --help|-h)
            usage
            exit 0
            ;;
        *)
            echo -e "${RED}Error: unknown argument: $1${NC}" >&2
            usage >&2
            exit 2
            ;;
    esac
done

log_step() { echo -e "\n${YELLOW}$1${NC}"; }
fail() { echo -e "${RED}Error: $*${NC}" >&2; exit 1; }

echo -e "${BLUE}======================================================${NC}"
echo -e "${BLUE}   ShadowNet Calculator - Build & ADB Deploy Tool     ${NC}"
echo -e "${BLUE}======================================================${NC}"

# ------------------------------------------------------------------------------
# 1. Toolchain discovery
# ------------------------------------------------------------------------------
log_step "[1/5] Checking build and device tooling..."

if [ ! -x "./gradlew" ]; then
    fail "Gradle wrapper ./gradlew is missing or not executable in $SCRIPT_DIR"
fi

if [ -n "${JAVA_HOME:-}" ]; then
    [ -x "$JAVA_HOME/bin/java" ] || fail "JAVA_HOME does not contain bin/java: $JAVA_HOME"
elif command -v java >/dev/null 2>&1; then
    JAVA_HOME="$(dirname "$(dirname "$(readlink -f "$(command -v java)")")")"
    export JAVA_HOME
else
    # Generic developer-machine locations. No user-specific absolute paths.
    for candidate in "$HOME"/.jdks/* "$HOME"/android-studio/jbr "$HOME"/Android/Sdk/../jbr /usr/lib/jvm/*; do
        if [ -x "$candidate/bin/java" ]; then
            JAVA_HOME="$candidate"
            export JAVA_HOME
            break
        fi
    done
    [ -n "${JAVA_HOME:-}" ] || fail "No JDK found. Install JDK 17+ or set JAVA_HOME."
fi

if [ -n "${ANDROID_HOME:-}" ]; then
    SDK_ROOT="$ANDROID_HOME"
elif [ -n "${ANDROID_SDK_ROOT:-}" ]; then
    SDK_ROOT="$ANDROID_SDK_ROOT"
elif [ -f "local.properties" ]; then
    SDK_ROOT="$(sed -n 's/^[[:space:]]*sdk\.dir[[:space:]]*=[[:space:]]*//p' local.properties | tail -n 1)"
else
    SDK_ROOT=""
fi

if [ -z "${SDK_ROOT:-}" ] && [ -d "$HOME/Android/Sdk" ]; then
    SDK_ROOT="$HOME/Android/Sdk"
fi

if [ -n "${SDK_ROOT:-}" ] && [ -d "$SDK_ROOT" ]; then
    export ANDROID_HOME="$SDK_ROOT"
else
    SDK_ROOT=""
fi

if command -v adb >/dev/null 2>&1; then
    ADB="$(command -v adb)"
elif [ -n "$SDK_ROOT" ] && [ -x "$SDK_ROOT/platform-tools/adb" ]; then
    ADB="$SDK_ROOT/platform-tools/adb"
else
    fail "adb not found. Install Android platform-tools or set ANDROID_HOME/ANDROID_SDK_ROOT."
fi

echo -e "${GREEN}✓ Java:${NC} $("$JAVA_HOME/bin/java" -version 2>&1 | head -n 1)"
echo -e "${GREEN}✓ Gradle wrapper:${NC} ./gradlew"
echo -e "${GREEN}✓ adb:${NC} $ADB"
if [ -n "$SDK_ROOT" ]; then
    echo -e "${GREEN}✓ Android SDK:${NC} $SDK_ROOT"
else
    echo -e "${YELLOW}! Android SDK root not resolved; Gradle may use local.properties or its own SDK discovery.${NC}"
fi

# ------------------------------------------------------------------------------
# 2. Safe device detection and selection
# ------------------------------------------------------------------------------
log_step "[2/5] Detecting connected Android devices..."

DEVICE_LINES="$("$ADB" devices | awk 'NR > 1 && $2 == "device" { print $1 }')"
if [ -z "$DEVICE_LINES" ]; then
    "$ADB" devices
    fail "No authorized adb device detected. Connect a device and enable USB debugging."
fi

mapfile -t DEVICES <<< "$DEVICE_LINES"
if [ "${#DEVICES[@]}" -gt 1 ] && [ -z "$DEVICE_ID" ]; then
    echo -e "${YELLOW}Multiple devices are connected:${NC}"
    "$ADB" devices -l
    fail "Select one device explicitly with --device <serial> or DEVICE_ID=<serial>."
fi

if [ -z "$DEVICE_ID" ]; then
    DEVICE_ID="${DEVICES[0]}"
fi

if ! printf '%s\n' "${DEVICES[@]}" | grep -Fxq "$DEVICE_ID"; then
    "$ADB" devices -l
    fail "Selected device '$DEVICE_ID' is not connected and authorized."
fi

echo -e "${GREEN}✓ Selected device:${NC} $DEVICE_ID"

# ------------------------------------------------------------------------------
# 3. Build with the repository wrapper
# ------------------------------------------------------------------------------
log_step "[3/5] Building debug APK with ./gradlew assembleDebug..."
if ! ./gradlew assembleDebug; then
    fail "Gradle build failed. No APK was installed."
fi

APK_PATH="$SCRIPT_DIR/$APK_RELATIVE_PATH"
[ -f "$APK_PATH" ] || fail "Build reported success but APK is missing: $APK_PATH"
echo -e "${GREEN}✓ APK built:${NC} $APK_PATH"

# ------------------------------------------------------------------------------
# 4. Install only after a successful build
# ------------------------------------------------------------------------------
log_step "[4/5] Installing APK on $DEVICE_ID..."
INSTALL_OUTPUT="$("$ADB" -s "$DEVICE_ID" install -r "$APK_PATH" 2>&1)" || {
    printf '%s\n' "$INSTALL_OUTPUT" >&2
    fail "APK installation failed."
}
printf '%s\n' "$INSTALL_OUTPUT"
if ! printf '%s\n' "$INSTALL_OUTPUT" | grep -q "Success"; then
    fail "adb did not report a successful installation. The app was not launched."
fi

# ------------------------------------------------------------------------------
# 5. Launch
# ------------------------------------------------------------------------------
log_step "[5/5] Launching $PACKAGE_NAME/$MAIN_ACTIVITY on $DEVICE_ID..."
LAUNCH_OUTPUT="$("$ADB" -s "$DEVICE_ID" shell am start -W -n "$PACKAGE_NAME/$MAIN_ACTIVITY" 2>&1)" || {
    printf '%s\n' "$LAUNCH_OUTPUT" >&2
    fail "Application launch failed."
}
printf '%s\n' "$LAUNCH_OUTPUT"
if printf '%s\n' "$LAUNCH_OUTPUT" | grep -qiE '^Error|Exception|does not exist'; then
    fail "Application launch reported an error."
fi

echo -e "\n${GREEN}======================================================${NC}"
echo -e "${GREEN}  ✓ APK INSTALLED AND LAUNCHED ON $DEVICE_ID${NC}"
echo -e "${GREEN}======================================================${NC}"
