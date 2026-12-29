#!/usr/bin/env sh
# Builds the ChillTimer Rust core (JNI .so libraries) and Android APK.
# Usage: ./scripts/build-android.sh [--skip-tests] [--release]

set -eu

SKIP_TESTS=0
RELEASE=0

for arg in "$@"; do
    case "$arg" in
        --skip-tests) SKIP_TESTS=1 ;;
        --release) RELEASE=1 ;;
        -h|--help)
            echo "Usage: $0 [--skip-tests] [--release]"
            exit 0
            ;;
        *)
            echo "Unknown option: $arg" >&2
            exit 1
            ;;
    esac
done

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
REPO_ROOT=$(CDPATH= cd -- "$SCRIPT_DIR/.." && pwd)
RUST_CORE_DIR="$REPO_ROOT/rust-core"
ANDROID_DIR="$REPO_ROOT/android"
JNILIBS_DIR="$ANDROID_DIR/app/src/main/jniLibs"

fail() {
    echo "Error: $1" >&2
    exit 1
}

echo "==> Checking prerequisites..."

command -v cargo >/dev/null 2>&1 || fail "cargo not found on PATH. Install Rust via https://rustup.rs/."

if ! command -v cargo-ndk >/dev/null 2>&1 && ! cargo ndk --version >/dev/null 2>&1; then
    fail "cargo-ndk not found. Install it with: cargo install cargo-ndk"
fi

if command -v rustup >/dev/null 2>&1; then
    INSTALLED_TARGETS=$(rustup target list --installed)
    for target in aarch64-linux-android armv7-linux-androideabi; do
        case "$INSTALLED_TARGETS" in
            *"$target"*) ;;
            *)
                fail "Missing Rust target '$target'. Install with: rustup target add aarch64-linux-android armv7-linux-androideabi"
                ;;
        esac
    done
fi

# Locate Android SDK
SDK_ROOT="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
if [ -z "$SDK_ROOT" ]; then
    if [ -d "$HOME/Android/Sdk" ]; then
        SDK_ROOT="$HOME/Android/Sdk"
    elif [ -d "$HOME/Library/Android/sdk" ]; then
        SDK_ROOT="$HOME/Library/Android/sdk"
    fi
fi
[ -n "$SDK_ROOT" ] && [ -d "$SDK_ROOT" ] || fail "Android SDK not found. Set ANDROID_SDK_ROOT or ANDROID_HOME."
export ANDROID_SDK_ROOT="$SDK_ROOT"
export ANDROID_HOME="$SDK_ROOT"

# Locate Android NDK
NDK_HOME_FOUND="${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-${NDK_HOME:-}}}"
if [ -z "$NDK_HOME_FOUND" ] && [ -d "$SDK_ROOT/ndk" ]; then
    LATEST_NDK=$(ls -1 "$SDK_ROOT/ndk" | sort -V | tail -n 1 || true)
    if [ -n "$LATEST_NDK" ] && [ -d "$SDK_ROOT/ndk/$LATEST_NDK" ]; then
        NDK_HOME_FOUND="$SDK_ROOT/ndk/$LATEST_NDK"
    fi
fi
[ -n "$NDK_HOME_FOUND" ] && [ -d "$NDK_HOME_FOUND" ] || fail "Android NDK not found. Install NDK via SDK Manager or set ANDROID_NDK_HOME."
export ANDROID_NDK_HOME="$NDK_HOME_FOUND"

echo "    Android SDK: $SDK_ROOT"
echo "    Android NDK: $NDK_HOME_FOUND"

# Step 1: Rust unit tests
if [ "$SKIP_TESTS" -eq 0 ]; then
    echo "==> Running Rust core unit tests..."
    (cd "$RUST_CORE_DIR" && cargo test)
else
    echo "==> Skipping Rust core unit tests (--skip-tests)."
fi

# Step 2: Build native JNI libraries
echo "==> Building libchilltimer_core.so (arm64-v8a, armeabi-v7a)..."
mkdir -p "$JNILIBS_DIR"
(cd "$RUST_CORE_DIR" && cargo ndk -t arm64-v8a -t armeabi-v7a -o ../android/app/src/main/jniLibs build --release --features android-jni)

# Step 3: Build Android APK via Gradle
if [ "$RELEASE" -eq 1 ]; then
    GRADLE_TASK="assembleRelease"
    APK_REL_PATH="app/build/outputs/apk/release/app-release-unsigned.apk"
else
    GRADLE_TASK="assembleDebug"
    APK_REL_PATH="app/build/outputs/apk/debug/app-debug.apk"
fi

echo "==> Building Android APK ($GRADLE_TASK)..."
if [ -f "$ANDROID_DIR/gradlew" ] && [ -f "$ANDROID_DIR/gradle/wrapper/gradle-wrapper.jar" ]; then
    echo "    Using Gradle wrapper (./gradlew)"
    (cd "$ANDROID_DIR" && sh ./gradlew "$GRADLE_TASK")
elif command -v gradle >/dev/null 2>&1; then
    echo "    gradle-wrapper.jar not found; falling back to system 'gradle'"
    (cd "$ANDROID_DIR" && gradle "$GRADLE_TASK")
else
    fail "Neither gradle-wrapper.jar nor a system 'gradle' binary was found. Install Gradle 8.x or generate the wrapper jar."
fi

APK_PATH="$ANDROID_DIR/$APK_REL_PATH"
if [ -f "$APK_PATH" ]; then
    echo "==> Build succeeded! APK output:"
    echo "    $APK_PATH"
else
    echo "==> Build succeeded! Check APK output directory:"
    echo "    $(dirname "$APK_PATH")"
fi
