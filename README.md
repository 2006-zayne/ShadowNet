# Shadow Net

Shadow Net is an Android survivor-support **academic prototype** whose public-facing interface is a
scientific calculator. Behind a user-created PIN it provides a private workspace: trusted contacts,
a simulated alert pipeline, a local incident journal, bundled support resources and privacy controls.

> This is a demonstration build for academic submission (30 November 2026). It is **not** a certified
> emergency-response or survivor-safety system. Alerts are simulated — nothing is sent anywhere.

## Features

- **Decoy calculator** — full scientific calculator with history; the public face of the app.
- **PIN onboarding & authentication** — user-created 6–8 digit PIN, confirmation step, salted/verifier
  credential storage (Keystore-backed blob protection), persistent failed-attempt throttling with
  lockout, 180-second idle locking, background/process-death locking.
- **Protected workspace** — dashboard with live counts from encrypted local stores.
- **Trusted contacts** — create, edit, delete fictional contacts; encrypted on-device storage.
- **Alert workflow** — recipient selection, editable message, review, simulated send, delivery status,
  history, retry and cancellation. `SimulatedAlertTransport` only — no network, SMS or Firebase.
- **Incident journal** — create/read/edit/delete private entries with date/time; encrypted storage.
- **Support resources** — bundled demonstration content, clearly labeled "Demo content".
- **Privacy controls** — theme selection (system/light/dark), full private-data deletion with verified
  wipe, backup and device-transfer exclusion.
- **Window security** — `FLAG_SECURE` on every protected surface (reference-counted across the
  navigation guard and screens).

## Technology stack

| Area | Choice |
|---|---|
| Language | Kotlin 2.0.21 |
| UI | Jetpack Compose, Material 3 |
| Platform | Native Android, minSdk 24, target/compileSdk 35 |
| Build | Gradle wrapper 8.13, Android Gradle Plugin 8.7.2 |
| Architecture | Single-activity, Navigation-Compose, manual DI (`AppDependencies`), `StateFlow` ViewModels |
| Security | Android Keystore AES blob protection, salted PIN verifier, encrypted `SecureStore`, `FLAG_SECURE` |
| Alerts | `AlertWorkflow` state machine + `SimulatedAlertTransport` (no I/O) |
| Tests | JUnit 4 unit tests (153), Compose instrumentation tests (compile-verified) |

## Build

```bash
export JAVA_HOME=$HOME/.jdks/jbr-21.0.11   # JBR 21 required; system JDK may be incompatible
./gradlew assembleDebug
```

Requires `local.properties` with `sdk.dir=/path/to/Android/Sdk` (untracked).

Output: `app/build/outputs/apk/debug/app-debug.apk`
(package `com.shadownet.calculator`, versionName `1.0.0`).

## Test

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest
./gradlew connectedDebugAndroidTest   # requires a device/emulator
```

Latest integrated result: **153 unit tests, 0 failures**; lint clean.

## Install

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
# or
./deploy_to_device.sh --device <adb-serial>
```

## Demonstration

See `docs/shadownet/submission-sprint/integration/17_SUBMISSION_DEMONSTRATION_SCRIPT.md` for a
step-by-step demo using fictional data. Walkthrough: open calculator → private space → set PIN →
workspace → add fictional contact → create alert → simulated send → journal entry → privacy settings
→ theme switch → delete all private data.

## Documentation

- Submission-sprint reports: `docs/shadownet/submission-sprint/` (`foundation/`, `agent02/`–`agent05/`, `integration/`)
- [Architecture](docs/shadownet/architecture/ARCHITECTURE.md) · [Decisions](docs/shadownet/architecture/DECISIONS.md)
- [Threat model](docs/shadownet/security/THREAT_MODEL.md) · [Security architecture](docs/shadownet/security/SECURITY_ARCHITECTURE.md)
- [WP1 report](docs/shadownet/wp1/IMPLEMENTATION_REPORT.md) · [WP2 accessibility](docs/shadownet/wp2/ACCESSIBILITY_AUDIT.md)

## Authentication & persistence approach

- PIN → salted, costed verifier (PBKDF2-style) stored via `PinCredentialStore`; the verifier blob is
  AES-protected with an Android Keystore key. Raw PINs are never stored or logged.
- Failed attempts persist across restarts (`SharedPreferencesAuthThrottleStore`) with bounded
  lockout; recovery is "delete all private data", never a bypass.
- Private data lives in `FileSecureStore` (encrypted key-value records) in app-private storage;
  backup and device-to-device transfer are disabled (`allowBackup=false` + data-extraction rules).

## Known limitations

- Simulated alerts deliver nothing; no live provider integration exists or is planned for this build.
- Journal entries are private notes, not verified evidence; no automatic capture of audio/photo/location.
- PIN protects against casual access, not a compromised/rooted device.
- Device-level verification (TalkBack, FLAG_SECURE recents, Keystore, lifecycle locking) is pending —
  see `docs/shadownet/submission-sprint/integration/18_KNOWN_LIMITATIONS.md`.
- Future backend integration points: replace `AlertTransport`/`SimulatedAlertTransport` with a real
  provider behind the same interface; add WorkManager-based queue only after safety review.

## Repository conventions

- No secrets, signing keys, local SDK paths or build outputs are committed.
- The Gradle wrapper JAR and wrapper properties are required source files.
- Feature branches (`feat/agent02…05`) and `integration/shadownet-submission` are preserved for review.
