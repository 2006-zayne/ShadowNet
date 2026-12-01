# SNET-07 — 02: Media Capture and Import Implementation

## Photo capture (`evidence/capture/photo`)

`CapturePhotoScreen` + `CapturePhotoViewModel`, CameraX `ImageCapture` +
`Preview` bound to the screen lifecycle.

- CAMERA permission requested on first entry via
  `ActivityResultContracts.RequestPermission`; denial shows an accessible
  explanation and a path back to import.
- Live `PreviewView` preview, front/rear `CameraSelector` switch, torch
  toggle where `ImageCapture.flashMode` supports it.
- Capture writes JPEG to `cacheDir/evidence_capture/`; preview shows the
  captured image with Retake / Save / Discard.
- Title + description fields; optional journal association when navigated
  from an entry editor (`entryId` route arg → `journalEntryIds`).
- `save()` streams the temp file through `storeEvidence`; the plaintext temp
  is deleted by the repository on success and by `onCleared`/`cancel`/`retake`
  otherwise. Encryption failure keeps the temp and surfaces a retry path —
  evidence is never silently discarded.
- No MediaStore/gallery writes anywhere in the flow.

## Video recording (`evidence/capture/video`)

`CaptureVideoScreen` + `CaptureVideoViewModel`, CameraX
`VideoCapture<Recorder>` with `QualitySelector` HD +
`FallbackStrategy.lowerQualityOrHigherThan` for low-memory devices.

- CAMERA requested on entry; RECORD_AUDIO requested separately on the first
  record tap. If mic permission is denied, recording proceeds video-only via
  `PendingRecording` without `withAudioEnabled()`.
- Visible REC indicator + elapsed timer driven by a coroutine clock;
  semantics contentDescription announces "Recording in progress, M:SS
  elapsed" for TalkBack.
- Interruption policy (documented in the ViewModel KDoc): `ON_STOP`
  finalizes the recorder; the completed file is kept and presented for
  explicit Save/Discard — recording never continues secretly in background
  and finished footage is not silently lost. Session lock navigates away
  through `GuardedDestination`, which disposes the screen and releases
  camera/mic resources.
- Output: `cacheDir/evidence_capture/video-<ts>.mp4` via
  `FileOutputOptions`; on Finalize the known target file is handed to the
  ViewModel (CameraX 1.4 `OutputResults` exposes only a content Uri).
- Preview → Retake / Save / Discard, same encrypted-commit path as photo.

## Audio recording (`evidence/record/audio`)

`AudioRecordScreen` + `AudioRecordViewModel`, `android.media.MediaRecorder`
→ AAC/MPEG-4 `.m4a` in `cacheDir/evidence_capture/`.

- RECORD_AUDIO permission requested on entry with accessible rationale.
- Explicit Start / Pause / Resume (API 24+ `pause()`/`resume()`) / Stop.
- Elapsed clock, visible recording state, non-speech labelled controls,
  playback preview of the temp file before save, Discard path.
- Recorder released on stop/discard/error/`onCleared`; no background or
  unattended recording anywhere.

## Import (`EvidenceVaultScreen` + entry editor)

- Media: `PickMultipleVisualMedia` (system photo picker, max 8).
- Documents/audio: `OpenDocument` SAF with explicit MIME list
  (audio/*, application/pdf, text/plain, msword, OOXML wildcard).
- `MediaProbe.probe()` validates actual content characteristics (MIME from
  `ContentResolver.getType`, dimensions via `MediaMetadataRetriever` /
  `ExifInterface`, duration, provider timestamp) rather than trusting
  extensions; unsupported types map to DOCUMENT.
- `importUri()` opens a fresh `InputStream` per pick and calls
  `storeEvidence`; the source URI is never retained and no persistent URI
  grant is taken. The original file is never modified or deleted.
- Copy explicitly warns the user that the imported original may still exist
  outside Shadow Net.
- Bounded by `EvidenceItem.MAX_IMPORT_BYTES` (2 GiB) enforced during the
  streaming seal; storage checks surface `EvidenceStoreException` /
  `IOException` as friendly errors.

## Consent / scope guarantees

Every capture surface requires an explicit tap on a visible, labelled
control inside a protected session. No covert recording, no background
mic/camera activation, no hidden indicators, no automatic upload or
sharing. Capture screens carry `ProtectedWindowEffect` and are covered by
`PROTECTED_ROUTES` + `GuardedDestination`.
