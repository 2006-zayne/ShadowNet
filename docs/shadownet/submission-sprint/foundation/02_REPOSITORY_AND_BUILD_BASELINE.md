# 02 — Repository and Build Baseline

## Commands (authoritative)

```bash
cd /home/zayne/Shadownet/ShadowNet
export JAVA_HOME=$HOME/.jdks/jbr-21.0.11   # REQUIRED — system java is JDK 27
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
./gradlew assembleDebugAndroidTest        # compiles instrumentation tests
adb devices -l                           # device check only; do NOT install
```

**Never run Gradle without `JAVA_HOME` set to JBR 21.** `java -version` on PATH is
Oracle JDK 27.0.1.1; Gradle 8.13 fails immediately with `FAILURE: 27.0.1.1`.

## Verified results (this session, branch `feat/shadownet-submission-foundation`)

| Command | Result | Evidence |
|---|---|---|
| `./gradlew --version` (JDK27) | launcher works, daemon JVM 27 | warnings only |
| `./gradlew testDebugUnitTest lintDebug assembleDebug` (JDK27) | **FAIL** — `What went wrong: 27.0.1.1` | Gradle/Java incompatibility |
| same, `JAVA_HOME=jbr-21.0.11` | **BUILD SUCCESSFUL in 2m35s** | test/lint/assemble all UP-TO-DATE or executed |
| `testDebugUnitTest` | PASS — 26 tests, 0 failures, 0 errors, 0 skipped | `app/build/test-results/testDebugUnitTest/*.xml` |
| `lintDebug` | PASS — report written; warnings are freshness/deprecation only | `app/build/reports/lint-results-debug.html` |
| `assembleDebug` | PASS — `app-debug.apk` ~16.7 MB | SHA-256 `e3a971a15496ee327da363adc2efd0e9c603152b4a37146aed5ef118b8ff6ab5` (post-contract build) |
| `assembleDebugAndroidTest` | PASS — instrumentation APK compiled | same run as lint |
| `lintDebug` (post-contract) | PASS — `BUILD SUCCESSFUL`, warnings only | lint-results-debug.html |
| `adb devices -l` | **no devices** | daemon started, empty list |

Unit test inventory: `ExpressionParserTest` 11, `CalculatorViewModelTest` 11,
`SpokenMathTest` 4.

## Gradle/dependency changes made by foundation

- `app/build.gradle.kts`: added `androidx.lifecycle:lifecycle-process:2.8.6`
  (process-lifecycle session locking) and `androidx.navigation:navigation-compose:2.8.5`
  (single-activity navigation). Nothing else changed; AGP/Kotlin/Compose pinned as before.
- `AndroidManifest.xml`: added `android:name=".app.ShadowNetApplication"`.
- These files are **foundation-owned**; feature agents must not edit them without
  coordination (see report 15).

## APK facts (pre-feature baseline)

- Path: `app/build/outputs/apk/debug/app-debug.apk`
- Package `com.shadownet.calculator`, minSdk 24, targetSdk 35, launcher label
  "Scientific Calculator", launcher activity `.app.MainActivity`.
- Debug build: no signing config required; installs via `adb install` or
  `deploy_to_device.sh` (script exists, wrapper-based, requires a device).

## Serialization rule

Run Gradle commands **sequentially**, one at a time. The dev machine is resource
limited; parallel Gradle invocations have previously caused failures. Use
`--no-daemon` only if daemon contention appears; otherwise reuse the daemon.
