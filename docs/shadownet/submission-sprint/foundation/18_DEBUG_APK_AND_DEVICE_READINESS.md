# 18 — Debug APK and Device Readiness

## Build readiness

- `./gradlew assembleDebug` succeeds on the foundation branch (verified).
- Required env: `JAVA_HOME=$HOME/.jdks/jbr-21.0.11` (system JDK 27 breaks Gradle).
- APK: `app/build/outputs/apk/debug/app-debug.apk`, debug-signed automatically —
  no keystore/release config needed or permitted.
- Expected size ~16–20 MB; package `com.shadownet.calculator`, minSdk 24,
  targetSdk 35.

## Device readiness

- `adb devices -l` → **empty** as of 2026-11-29. No install/verification possible
  by agents. `deploy_to_device.sh` exists (wrapper-only, device-detecting,
  non-destructive) for Agent 06 when a device is connected.
- No emulator/AVD is configured (`~/Android/Sdk` has system-images but no AVD
  verified). Agent 06 may create one only if needed and authorized.

## Pre-install audit checklist (Agent 06)

- [ ] `aapt dump permissions` → only expected auto-generated permission(s); no
      INTERNET/SMS/location/mic/camera/contacts added.
- [ ] `aapt dump badging` → package/label/activity unchanged.
- [ ] Manifest: `allowBackup=false`, `fullBackupContent=false`,
      `dataExtractionRules` present, only MainActivity exported.
- [ ] Strings/classes scan: no PIN defaults, no "Beam"/provider strings, no demo
      credential, no "SECURITY HOOK"/interception remnants.
- [ ] `classes*.dex` scan for `TriggerEvaluator`, `SampleSecurity`, `isIntercepted`.
- [ ] SHA-256 of APK recorded in submission docs.

## Install command (when device available)

```bash
export JAVA_HOME=$HOME/.jdks/jbr-21.0.11
JAVA_HOME=$HOME/.jdks/jbr-21.0.11 ./deploy_to_device.sh
# or: adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Never uninstall/clear data; never install on an unauthorized device.
