# 14 — Debug APK Build Report

## Build

- Command: `./gradlew assembleDebug` with `JAVA_HOME=$HOME/.jdks/jbr-21.0.11` (JBR 21; system JDK 27 incompatible).
- Source revision: `main` @ `af3a7fdfbdc4877cb4dd9edd6cc0daf5d7458b87` (exact consolidated main; the APK was also verified byte-identical when built at `3b2a5ae` — the delta is documentation-only).
- Toolchain preserved: Gradle 8.13, Kotlin 2.0.21, AGP 8.7.2, minSdk 24, targetSdk 35.
- Note: `local.properties` (sdk.dir) was recreated locally after the merge untracked it; it is gitignored and was never committed.

## Artifact

- Path: `/home/zayne/Shadownet/ShadowNet/app/build/outputs/apk/debug/app-debug.apk`
- Size: 17,546,567 bytes (~16.7 MiB)
- SHA-256: `49e61f4f9df0e4b5b4df330b30052001d8bf034aafdd9784f8ceb425d8644864`
- Package: `com.shadownet.calculator`
- versionName `1.0.0`, versionCode `1`
- Variant: debug, unsigned-by-release-key (standard debug signing), `debuggable=true`

## Preceding verification build

`./gradlew clean testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest` — BUILD SUCCESSFUL; see report 11.

No release signing, no Firebase config, no Play Store submission — per scope.
