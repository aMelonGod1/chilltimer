# ChillTimer

**ChillTimer** is an Android IR-blaster air conditioner sleep timer, recurring scheduler, and remote app—built with a **Rust core** for spec-accurate IR encoding & calendar math and a **thin Kotlin + Jetpack Compose Material 3** Android shell.

Designed for phones with built-in IR blasters (such as Xiaomi / Redmi / POCO devices) and tuned for reliable unattended shutoffs (e.g., turning your AC off every day at 5:00 PM).

---

## Features

- **Sleep Countdown**: One-tap quick timers (`15m`, `30m`, `1h`, `2h`) or custom duration, live countdown with `+15m` / Cancel, and an instant **Turn AC OFF Now** button.
- **Recurring Clock Schedules**: Create daily or weekday-specific schedules (e.g., *5:00 PM Mon–Fri Power OFF* or *Apply Cool 24°C*) with automatic rescheduling across device reboots.
- **AC Remote**: Full power, temperature (`16–30°C`), mode (`Auto`, `Cool`, `Dry`, `Fan`, `Heat`), and fan speed (`Auto`, `Low`, `Med`, `High`) controls.
- **Built-in Reliability**:
  - Uses `AlarmManager.setAlarmClock` for exact alarm firing even in Doze mode.
  - Configurable **3× repeat-burst** IR transmission inside a short foreground service (`FOREGROUND_SERVICE_SHORT_SERVICE`) with a brief `PARTIAL_WAKE_LOCK`.
  - Optional **2-minute pre-fire reminder** notification (*"Aim phone at AC in 2 min"*).
- **Dark-First Bedside UI**: Deep slate/midnight palette with frost cyan accents across 4 tabs (**Sleep**, **Schedules**, **Remote**, **Setup**).

---

## Architecture

```text
chilltimer/
├── rust-core/          # Pure Rust crate (`chilltimer-core`) -> libchilltimer_core.so
│   └── src/
│       ├── ir/         # 8 AC IR protocol encoders + Pronto/Flipper/raw parsers
│       ├── scheduler.rs# Pure civil-date & next-trigger / sleep-timer math
│       ├── models.rs   # Shared serde models
│       ├── api.rs      # Host-testable JSON API
│       └── jni_bridge.rs # JNI exports (gated behind `--features android-jni`)
├── android/            # Thin Kotlin + Jetpack Compose Material 3 app (`com.chilltimer`)
│   └── app/src/main/java/com/chilltimer/
│       ├── core/       # `NativeBridge` JNI wrapper
│       ├── ir/         # `IrBlasterController` (`ConsumerIrManager` + repeat-burst)
│       ├── alarm/      # `ScheduleAlarmManager`, `AlarmReceiver`, `BootReceiver`, `IrTransmitService`, `MiuiSetupHelper`
│       ├── data/       # `ChillTimerRepository` & `ChillTimerViewModel`
│       └── ui/         # Sleep, Schedules, Remote, and Setup Compose screens
├── scripts/            # Local build scripts (`build-android.ps1`, `build-android.sh`)
└── .github/workflows/  # CI workflow (`build-apk.yml`)
```

All IR pulse generation, custom IR parsing, and schedule trigger calculations live in `rust-core` and are unit-tested on the host with `cargo test` (no Android NDK required for tests). The Android app calls into `libchilltimer_core.so` via `com.chilltimer.core.NativeBridge` and handles hardware IR emission, exact alarms, and UI.

---

## Supported AC Brands & Custom IR Import

### Built-in AC Protocols (38 kHz)

| Brand ID     | Brand / Protocol              | Encoding Details                        |
|--------------|-------------------------------|-----------------------------------------|
| `midea`      | Midea / Coolix                | 48-bit with inverted byte verification  |
| `gree`       | Gree                          | 64-bit dual-segment with checksum       |
| `daikin`     | Daikin (ARC433)               | Multi-frame with per-frame checksum     |
| `panasonic`  | Panasonic (Kaseikyo)          | Kaseikyo AC frame with checksum         |
| `mitsubishi` | Mitsubishi                    | 144-bit frame with checksum             |
| `lg`         | LG                            | 28-bit frame with 4-bit checksum        |
| `samsung`    | Samsung                       | 2-frame AC protocol with checksum       |
| `haier`      | Haier                         | 13-byte AC protocol with checksum       |

Use the **Setup** tab to pick your brand and tap **Test OFF** to confirm your AC beeps.

### Custom IR Import (Pronto Hex, Flipper `.ir`, Raw Microseconds)

If your AC isn't in the built-in list, paste a custom OFF signal in the **Setup** tab (format auto-detection is enabled by default, validated for `20–60 kHz` carrier frequencies):

- **Pronto Hex** (`0000 ...`):
  ```text
  0000 006D 0000 0004 0114 008A 0016 0041 0016 0016 0016 0600
  ```
- **Flipper Zero `.ir`** (`type: raw`):
  ```text
  name: AC_Off
  type: raw
  frequency: 38000
  duty_cycle: 0.330000
  data: 4400 4400 540 1620 540 540 540 5200
  ```
- **Raw Microseconds** (comma- or whitespace-separated mark/space durations in `µs`, assumed 38 kHz):
  ```text
  4400, 4400, 540, 1620, 540, 540, 540, 5200
  ```

---

## Local Build Instructions

### Prerequisites

1. **Rust toolchain** with Android targets:
   ```sh
   rustup target add aarch64-linux-android armv7-linux-androideabi
   cargo install cargo-ndk
   ```
2. **JDK 17**
3. **Android SDK & NDK** (set `ANDROID_SDK_ROOT` / `ANDROID_HOME` and `ANDROID_NDK_HOME`, or install via Android Studio SDK Manager)
4. **Gradle 8.x** (used automatically if `android/gradle/wrapper/gradle-wrapper.jar` is not present)

### Build on Windows (PowerShell)

```powershell
.\scripts\build-android.ps1
```

Optional flags: `-SkipTests`, `-Release`.

### Build on macOS / Linux

```sh
./scripts/build-android.sh
```

Optional flags: `--skip-tests`, `--release`.

### Output APK

```text
android/app/build/outputs/apk/debug/app-debug.apk
```

Install to a connected device via ADB:

```sh
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
```

---

## GitHub Actions APK Build

The workflow at `.github/workflows/build-apk.yml` automatically runs on every push, pull request, or manual **Actions → Build ChillTimer Android APK → Run workflow** trigger:

1. Runs `cargo test` in `rust-core/`.
2. Builds `libchilltimer_core.so` for `arm64-v8a` and `armeabi-v7a` using `cargo-ndk`.
3. Installs Gradle via `gradle/actions/setup-gradle@v4` (no committed `gradle-wrapper.jar` required) and runs `gradle assembleDebug`.
4. Uploads the APK as the **`chilltimer-debug-apk`** workflow artifact.

Download and unzip `chilltimer-debug-apk` from the workflow run summary to sideload `app-debug.apk`.

---

## Xiaomi / MIUI / HyperOS Setup Tips (Reliable 5:00 PM Shutoffs)

MIUI and HyperOS aggressively restrict background processes. Open the **Setup** tab in ChillTimer and use the **Reliability Checklist** buttons to configure:

1. **Exact Alarms**: Grant *Alarms & reminders* permission so `setAlarmClock` fires right at 5:00 PM.
2. **Battery Optimization**: Set ChillTimer's battery saver policy to **No restrictions** (*Settings → Apps → Manage apps → ChillTimer → Battery saver → No restrictions*).
3. **Autostart**: Enable **Background autostart** (*Security app → Permissions → Background autostart → ChillTimer*) so schedules survive reboots and screen-off idle periods.
4. **Notifications**: Allow notifications so the 2-minute pre-fire reminder (*"Aim phone at AC"*) and shutoff confirmation appear.
5. **IR Line of Sight**: Keep the phone's top IR blaster pointed generally toward the AC unit. Leave **3× repeat-burst** enabled in your schedule for extra resilience against brief obstructions.
