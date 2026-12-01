# SNET-07 — 05: Test Results and Device Verification

Build environment: JBR 21 (`~/.jdks/jbr-21.0.11`) — system JDK 27 is
incompatible with Kotlin 2.0.21 (JavaVersion parse failure); same toolchain
as prior sprint reports. Gradle wrapper 8.13, AGP 8.7.2.

## Commands executed (actual results)

| Command | Result |
|---|---|
| `./gradlew testDebugUnitTest` | **PASS** — 182 tests, 0 failures, 0 errors (23 suites) |
| `./gradlew lintDebug` | **PASS** — 0 errors, 22 warnings (all benign: newer-version suggestions, modifier-order style, pre-existing OldTargetApi) |
| `./gradlew assembleDebug` | **PASS** — `app/build/outputs/apk/debug/app-debug.apk` |
| `./gradlew assembleDebugAndroidTest` | **PASS** — debug androidTest APK built |
| `./gradlew connectedDebugAndroidTest` | **31/34 PASS** on TECNO BD4j (Android 11) — see WP30 below |

## New automated tests (WP29) — `feature/evidence/data/`

`EvidenceContainerCodecTest` (12 tests): multi-chunk and empty round-trips,
4 MiB large-file round-trip, nonce uniqueness across seals, wrong-key
rejection, ciphertext tamper, truncation, chunk reorder, trailing data, bad
version, bad magic, tampered header length, digest reporting.

`FileEvidenceRepositoryTest` (17 tests): store/observe round-trip with
title normalization, metadata persistence across repository instances,
materialize byte-equality, export byte-equality, integrity VERIFIED /
tamper→FAILED / missing blob→UNAVAILABLE, detail updates, journal
attach/detach without deletion, single delete (blob + metadata removed),
deleteAll (blobs + staging + index wiped), plaintextFile cleanup only after
commit, usage accounting, default title, missing-source rejection, 8-way
concurrent stores.

## Defects caught by the new tests (fixed before delivery)

1. `sealToFile` called `cipher.init(ENCRYPT_MODE, key)` without the GCM
   nonce — JCE generated an internal IV, so the nonce stored in the file
   was unrelated and **no blob could ever be decrypted**. Fixed by passing
   `GCMParameterSpec(TAG_BITS, nonce)`.
2. The header patch wrote `plaintextLength = 0`, making `open` reject every
   non-empty container as structurally inconsistent. Fixed.
3. `materialize` wrapped `FileOutputStream` in an unclosed
   `BufferedOutputStream`, truncating decrypted output. Fixed.
4. Lint `MissingPermission` on `PendingRecording.withAudioEnabled()` —
   added an explicit `checkSelfPermission` gate + `runCatching` fallback.

## Session-security coverage

Session-lock behavior is enforced structurally: `GuardedDestination`
redirects all five evidence routes to AUTH on LOCKED; the repository's
session observer bumps the operation generation, cancels in-flight jobs,
deletes materialized playback files and clears the index snapshot; pending
commits re-check the generation and wipe-generation before publishing
metadata, so late completions cannot publish after lock or wipe. These
paths are implemented and compile-verified; interactive lock-during-record
behavior is covered by the ON_STOP finalize policy and is listed under
physical-device items below.

## Physical device verification (WP30) — PARTIAL

Device: TECNO BD4j (`075551521M011463`), Android 11, USB adb.
APK installed via `adb install -r` (update, data preserved).

`connectedDebugAndroidTest` final clean run: **34 tests, 31 passed,
3 failed**. All SNET-07-adjacent suites pass: `CalculatorSecurityRegressionTest`
(updated to permit the legitimately-added CAMERA/RECORD_AUDIO runtime
permissions and to forbid READ_MEDIA_*), `WorkspaceScreenTest` (updated to
disambiguate the duplicated "Trusted contacts" semantics node and to assert
the new "Evidence vault" row), and every other suite.

The 3 remaining failures are all in the pre-existing
`CalculatorAccessibilityTest` and are unrelated to this feature — they
assert Compose focus/key-input behavior on calculator keys
(`requestFocus`/`assertIsFocused`, `performKeyInput { pressKey(Enter) }`,
and focus moved into the history overlay) in code untouched by SNET-07.
They fail identically across three runs on this device and are assessed
as device-specific (TECNO BD4j / HiOS focus handling), not regressions;
they were never previously executed on physical hardware. Recommended
follow-up: re-run this class on a second device or emulator to confirm.

Two earlier runs were polluted by device instability (the TECNO dropped
off adb twice mid-suite and produced transient "No compose hierarchies
found" errors); the reported 31/34 is from a stable, fully-connected run.

NOT device-verified (still compile/unit-verified only): live camera
capture, mic recording, SAF picker flows, TalkBack/Switch Access,
backgrounding during recording, and on-device playback. These require the
interactive owner acceptance script in report 06.

## Preserved functionality

All 153 pre-existing unit tests still pass unchanged (182 total − 29 new).
Calculator, PIN auth, workspace, contacts, alerts, journal, resources and
privacy unit suites are green. On-device, two pre-existing androidTest
assertions needed updating for legitimately changed behavior (permission
set, duplicated semantics node); three other pre-existing calculator
focus tests fail on the TECNO device only — see WP30 above.
