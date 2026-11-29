# ShadowNet Protocol

ShadowNet is an Android-based survivor-assistance project whose public-facing interface is a
scientific calculator. This repository currently contains the **WP1 engineering foundation** and
the **WP2 accessibility implementation**, along with the existing calculator prototype. It does
**not** yet contain a protected mode, real authentication, trusted-responder features or emergency
alerting.

## Current status

- Engineering foundation: **WP1 implemented**, with physical-device and GitHub CI verification outstanding.
- Accessibility: **WP2 implemented for engineering acceptance**, with TalkBack/Switch Access/font-scaling verification on a device or emulator outstanding.
- Protected features, onboarding, SOS messaging, location, evidence capture and backend services:
  **not implemented**.
- Threat model and security architecture are **design documents only**. They are not evidence of
  deployed security controls and have not been independently reviewed.

## Technology stack

| Area | Current choice |
|---|---|
| Language | Kotlin 2.0.21 |
| UI | Jetpack Compose, Material 3 |
| Platform | Native Android, minSdk 24, compile/targetSdk 35 |
| Build | Gradle wrapper 8.13, Android Gradle Plugin 8.7.2 |
| State | `StateFlow`-backed ViewModel |
| Math engine | Existing pure Kotlin expression parser |
| Tests | JUnit 4 unit tests; Compose UI instrumentation tests |
| CI | GitHub Actions, wrapper-only build |

## Development prerequisites

- Linux or another standard development environment with Bash.
- JDK 17+ (verified locally with JetBrains Runtime 21). Set `JAVA_HOME` if `java` is not on `PATH`.
- Android SDK with platform 35, build-tools and platform-tools (`adb`).
- A `local.properties` file containing your local SDK path. It is intentionally untracked:

```properties
sdk.dir=/absolute/path/to/Android/Sdk
```

The project uses the checked-in Gradle wrapper. Do not use a globally installed Gradle.

## Build

```bash
export JAVA_HOME=/path/to/jdk-21
./gradlew --version
./gradlew clean
./gradlew assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Test and lint

```bash
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew :app:assembleDebugAndroidTest
```

Unit tests cover the expression engine and calculator state regressions. Compose instrumentation
tests require a connected device or emulator:

```bash
./gradlew connectedDebugAndroidTest
```

WP1 does not claim full accessibility compliance. The shared accessibility foundation and
semantics tests are the starting point for the WP2 accessibility audit.

## Deploy to a device

```bash
./deploy_to_device.sh
./deploy_to_device.sh --device <adb-serial>
```

The script uses `./gradlew` exclusively, detects `adb` and the Android SDK, requires an explicit
device when several are connected, builds before installing, and never uninstalls the app or
clears device data. A failed build stops before installation.

## Documentation

- [Repository audit](docs/shadownet/WP0_REPOSITORY_AUDIT.md)
- [Architecture](docs/shadownet/architecture/ARCHITECTURE.md)
- [Architecture decisions](docs/shadownet/architecture/DECISIONS.md)
- [Threat model](docs/shadownet/security/THREAT_MODEL.md)
- [Security architecture](docs/shadownet/security/SECURITY_ARCHITECTURE.md)
- [WP1 implementation report](docs/shadownet/wp1/IMPLEMENTATION_REPORT.md)
- [WP2 accessibility audit](docs/shadownet/wp2/ACCESSIBILITY_AUDIT.md)
- [WP2 implementation report](docs/shadownet/wp2/IMPLEMENTATION_REPORT.md)
- [WP2 device-test checklist](docs/shadownet/wp2/DEVICE_TEST_CHECKLIST.md)

## Prototype safety limitations

This is a development prototype, not a deployable survivor-safety product.

- There is no authentication, protected destination or emergency workflow.
- Do not enter real survivor information, evidence or emergency contacts into this build.
- Calculator history is currently stored in **plaintext** in app-private SharedPreferences.
  Backup and device-to-device transfer are disabled, but a compromised/rooted device or a user with
  enough device access may still read local data.
- No screenshots are globally blocked. A future protected session must define its own screenshot
  and recent-app policy.
- The app cannot guarantee concealment on a compromised device. Threat-model assumptions and
  unresolved decisions are documented in the security documentation.
- No backend provider, SMS provider, encryption protocol or recovery scheme has been selected.

## Repository conventions

- No secrets, signing keys, local SDK paths or build outputs are committed.
- The Gradle wrapper JAR and wrapper properties are required source files.
- `main` is the project owner's branch; WP1 changes are left uncommitted for owner review.
