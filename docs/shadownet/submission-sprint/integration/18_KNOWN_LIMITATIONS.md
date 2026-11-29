# 18 — Known Limitations

## Safety / honesty

- **Simulated alerts only.** `SimulatedAlertTransport` performs no network or SMS I/O. No real responder, emergency service or third-party provider is contacted. Success states are explicitly labeled as simulation.
- **Not a certified system.** Academic prototype; no independent security review; not suitable for unsupervised survivor deployment.
- **Journal entries are private notes**, not verified or tamper-evident evidence. No automated audio/photo/location capture exists or is claimed.
- **Support resources are demonstration content** with visible demo labels; no verified helplines, partnerships or availability claims.
- **PIN is not protection against a compromised/rooted device** or offline brute force by a capable attacker; Keystore-backed verifier mitigates casual access only.

## Technical

- **No device verification performed.** Keystore behavior, FLAG_SECURE recents/screenshot behavior, idle (180 s) and background locking, process-death restoration, TalkBack/Switch Access traversal, font scaling and navigation transitions are source-verified and unit-tested but not confirmed on hardware. `connectedDebugAndroidTest` compiled but unexecuted.
- **Deletion mid-process-death**: a wipe interrupted by process kill could leave partial state; recovery path is re-running deletion after fresh PIN setup (PIN is cleared early in the sequence). Residual risk documented, not eliminated.
- **Calculator history is plaintext** app-private SharedPreferences (backup/transfer excluded); acceptable for prototype, documented.
- **FLAG_SECURE limits**: does not stop camera photos of the physical screen or accessibility services reading semantics.
- **Debug artifact only**: `debuggable=true`, debug signing; no release build, no Play Store submission.
- **SpokenMath coverage** for newer scientific functions should be spot-checked with TalkBack on device.

## Process

- Integration reports are self-authored; independent review pending owner acceptance.
- Vasto/Spark/Zane workloads on the shared machine were not disturbed; Gradle builds were serialized.
