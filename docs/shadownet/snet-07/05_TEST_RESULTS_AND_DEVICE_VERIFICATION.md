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

## Physical device verification (WP30) — LIMITATION

`adb devices` returned an empty list at verification time; no authorized
physical device or emulator was connected. Therefore camera capture, mic
recording, SAF picker flows, TalkBack, Switch Access, backgrounding during
recording, and on-device playback were **not** executed on hardware. They
are compile-verified, unit-tested at the repository/codec layer, and wired
through the same guarded navigation as the previously device-verified
features — but they must not be reported as device-verified. Recommended
owner acceptance script is in report 06.

## Preserved functionality

All 153 pre-existing unit tests still pass unchanged (182 total − 29 new).
Calculator, PIN auth, workspace, contacts, alerts, journal, resources and
privacy suites are green.
