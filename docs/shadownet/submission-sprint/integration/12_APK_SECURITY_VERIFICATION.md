# 12 — APK Security Verification

Artifact inspected: `app/build/outputs/apk/debug/app-debug.apk` built from `main` @ `3b2a5ae`.

## Manifest (merged debug manifest)

- `package="com.shadownet.calculator"`, `versionCode=1`, `versionName="1.0.0"`.
- `android:allowBackup="false"`, `android:fullBackupContent="false"`, `android:dataExtractionRules="@xml/data_extraction_rules"` — rules exclude `sharedpref`, `file` and `database` domains for both cloud-backup and device-transfer.
- `android:debuggable="true"` — expected for the agreed debug submission artifact.
- Application label `@string/app_name` ("Shadow Net"), icon `@mipmap/ic_launcher`, theme `Theme.Shadownet`.
- Launcher activity: `com.shadownet.calculator.app.MainActivity` (`exported=true`, correct single-activity host).
- Other exported components are debug/tooling artifacts from `androidx.compose.ui:ui-tooling` (`ComponentActivity`, `PreviewActivity`) and `ProfileInstallReceiver` — standard debug-build surface, not app code.
- `androidx.startup.InitializationProvider` is `exported=false`.

## Permissions

Only `com.shadownet.calculator.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (self-referential, auto-generated). **No INTERNET, SMS, CALL, LOCATION, CAMERA, MICROPHONE, CONTACTS or any dangerous permission.**

## Dependencies

`app/build.gradle.kts`: androidx core/lifecycle/activity/navigation, Compose BOM (ui, material3, material-icons-extended), JUnit/Compose test. **No Firebase, no analytics, no network client, no WorkManager, no third-party SDKs.**

## Content scan

- No hardcoded PIN, no credentials, keystores or tokens in source or resources.
- Obsolete demo interception (`TriggerEvaluator`, 7777 trigger) deleted during foundation cleanup — confirmed absent.
- Simulation disclaimers ("Simulated delivery completed — no real alert was sent.", "Demonstration content only…") are intentional honest labels, not insecure demo credentials.
- No real survivor data; all bundled content is demonstration material.
- Calculator history is plaintext SharedPreferences but backup/device-transfer excluded and app-private; documented limitation.

## Hashes

- SHA-256: `49e61f4f9df0e4b5b4df330b30052001d8bf034aafdd9784f8ceb425d8644864`
- Size: 17,546,567 bytes (~16.7 MiB)
