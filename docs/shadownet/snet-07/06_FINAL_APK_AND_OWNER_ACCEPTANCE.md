# SNET-07 — 06: Final APK and Owner Acceptance

## Build provenance

- Code commit: `3cad729` on `main`; instrumented-test updates for the
  evidence permission set and workspace row landed in `25cf2e9`; the
  device-verification doc updates are in the docs commit containing this
  report.
- Remote: `git@github.com:2006-zayne/ShadowNet.git`
  (`0cab458..2238e6c`).
- APK: `app/build/outputs/apk/debug/app-debug.apk`
- Size: 23,810,150 bytes (~22.7 MiB)
- SHA-256: `d3a99b9c8518478ba5844a4bd4ad60443781b226d38602f704c0c2edf7c8ded7`
- Build config: debug, minSdk 24 / targetSdk 35, JBR 21, Gradle 8.13,
  AGP 8.7.2, Kotlin 2.0.21.
- Note: the APK was built from the committed tree (working tree == commit);
  reports 05/06 were committed in a follow-up docs commit — binary content
  is unaffected.

## APK security review (WP31)

Merged manifest (`processDebugManifest`) permissions:

- `CAMERA`, `RECORD_AUDIO` — required, runtime-requested only on capture
  screens.
- `ACCESS_NETWORK_STATE` — pre-existing baseline (connectivity checks);
  evidence storage adds no network use.
- `com.shadownet.calculator.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` —
  auto-generated, signature-level.

Absent: READ/WRITE/MANAGE_EXTERNAL_STORAGE, READ_MEDIA_*,
FOREGROUND_SERVICE, WAKE_LOCK additions for recording, any
background-recording permission.

`allowBackup="false"`, `fullBackupContent="false"`,
`dataExtractionRules` present — evidence and keys are excluded from backup
and device-to-device transfer.

Exported components: `MainActivity` (launcher, expected),
`androidx.activity.ComponentActivity` and Compose `PreviewActivity`
(debug-only tooling artifacts, standard), `ProfileInstallReceiver`
(library-standard). CameraX adds `MetadataHolderService`
`exported=false`. No evidence content provider or FileProvider exists.

Crypto/key hygiene: no hardcoded keys (vault key from `SecureRandom`,
Keystore-wrapped); no plaintext fixtures; no evidence logging (titles,
filenames and digests never hit logs); no test auth bypass added.

## Feature checklist vs. definition of done

- Explicit photo/video/audio capture — implemented (CameraX +
  MediaRecorder), user-initiated, visibly indicated.
- Media/document import — photo picker + SAF, MIME/dimension/duration
  probed, streamed, originals untouched.
- Encrypted app-private storage — chunked AES-256-GCM container,
  Keystore-wrapped key, staging+rename atomic publish.
- Encrypted metadata — index JSON inside existing `SecureStore`.
- Large-file streaming — 1 MiB chunks; 4 MiB round-trip unit-tested.
- No gallery publication — verified by code path (no MediaStore calls).
- Integrity verification — SHA-256 + authenticated decrypt pass, four
  states, unit-tested including tamper/truncation/reorder.
- Protected playback — image zoom/pan viewer, Media3 video/audio,
  in-app document preview / explicit-export path.
- Journal integration — attach existing, capture/import from entry,
  preview, detach; stable IDs; multi-entry association.
- Explicit export — warning dialog + `CreateDocument` SAF; never
  automatic.
- Deletion — individual (confirmed, associations cleaned) and complete
  private-data wipe including vault key wrap.
- Session enforcement — all routes guarded; lock cancels ops, deletes
  playback plaintext, fails pending commits closed.
- Accessibility — content descriptions, recording announcements,
  permission rationale, 48dp targets, no voice/gesture-only paths.
- Offline — zero network use added.
- Existing functionality — all prior tests pass; workspace gained a
  vault entry point only.
- Automated tests — 29 new, all passing; suite total 182/0 failures.
- Security verification — manifest/APK reviewed above.
- Git — `main` pushed at `3cad729`.
- APK — built, hashed, located as specified.

## Known limitations

- Physical-device verification is partial: `connectedDebugAndroidTest`
  ran on TECNO BD4j (Android 11) — 31/34 passed; the 3 failures are
  pre-existing `CalculatorAccessibilityTest` focus/key-input assertions
  on calculator code untouched by this feature (device-specific, see
  report 05). Interactive flows — live camera/mic capture, SAF pickers,
  TalkBack/Switch Access, background-during-record, on-device playback —
  remain compile/unit-verified only pending the acceptance script below.
- Playback uses sequential decrypt-to-private-temp (documented trade-off);
  no persistent plaintext caches are kept.
- Chunked container detects tamper/reorder/truncation but provides no
  random-access reads.
- Vault does not protect against rooted devices, forensic analysis, or
  Keystore invalidation; no legal-admissibility claim is made.

## Suggested owner acceptance script (fictional content only)

1. Install `app-debug.apk` over existing data (same debug signature).
2. Calculator → Private space → PIN → workspace shows "Evidence vault".
3. Vault → Photo → grant camera → capture → Save → appears in inventory.
4. Vault → Video → grant mic → record with visible REC → Save → plays.
5. Vault → Audio → record → preview → Save → plays.
6. Vault → Import → pick a photo + a PDF → both appear as encrypted items.
7. Open item → metadata, Verify integrity → VERIFIED, Play/Preview works.
8. Journal → new entry → attach vault item → detail shows attachment;
   Detach keeps the vault item.
9. Export → warning → save via system picker → file opens decrypted.
10. Delete item → confirm → gone from vault and journal association.
11. Privacy → delete all private data → vault empty, journal/contacts
    wiped, app returns to calculator.
12. Lock session during video playback → playback stops, temp plaintext
    removed; background during recording → recording finalizes for
    explicit save/discard.
13. Confirm captured media does NOT appear in the gallery/Photos app.
