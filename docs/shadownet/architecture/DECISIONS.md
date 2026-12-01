# Architecture Decisions

Status: WP1 decisions for project-owner review. Dates are not used as approval records; the
project owner has not yet accepted WP1.

## ADR-001 — Keep one Gradle module and introduce logical packages

- **Decision:** Retain the existing `:app` module and establish `app`, `core` and
  `feature/calculator` package boundaries.
- **Alternatives considered:** Create separate Gradle modules for `core` and `feature`.
- **Reasoning:** The application is small, there is no independent consumer of the modules, and
  module proliferation would add build complexity before boundaries are proven. Package direction
  already prevents the calculator from importing future protection code.
- **Unresolved:** Whether a future protection feature should become a separate Gradle module for
  enforced API isolation.

## ADR-002 — Pin the Gradle wrapper to 8.13 with the official checksum

- **Decision:** Use `./gradlew` with Gradle 8.13 and
  `distributionSha256Sum=20f1b1176237254a6fc204d8434196fa11a4cfb387567519c61556e8710aed78`.
- **Alternatives considered:** Keep Gradle 8.7; use Gradle 8.9; use the globally cached Gradle
  9.7.1 selected by the old deploy script.
- **Reasoning:** WP0 established that AGP 8.7.2 requires Gradle 8.9 or newer. Gradle 8.7 fails
  immediately. Gradle 8.13 successfully built the audit copy and is compatible with Kotlin 2.0.21
  and AGP 8.7.2. The checksum makes distribution verification part of the wrapper bootstrap.
- **Verification:** `./gradlew --version` reports Gradle 8.13; CI checks the wrapper properties,
  wrapper JAR hash and distribution checksum.
- **Unresolved:** Upgrade cadence for Gradle/AGP/Kotlin after WP2; no upgrades are part of WP1.

## ADR-003 — Retain compatible Kotlin, AGP and Compose versions

- **Decision:** Keep AGP 8.7.2, Kotlin 2.0.21 and Compose BOM 2024.10.00.
- **Alternatives considered:** Upgrade all dependencies while repairing the build.
- **Reasoning:** WP1 is a foundation/security work package, not a dependency migration. Upgrading
  would increase unexplained behavior changes and make regression attribution harder.
- **Known debt:** Lint reports available dependency and target-SDK updates. They are warnings, not
  suppressed.

## ADR-004 — Remove the demonstration trigger completely

- **Decision:** Delete `TriggerEvaluator`/`SampleSecurityTriggerEvaluator`, the hardcoded credential,
  interception banner, `SECURITY HOOK TRIGGERED`, `INTERCEPTED`, interception state/callbacks and
  the hidden SHIFT+AC exit behavior.
- **Alternatives considered:** Keep the demo behind a debug flag; replace it with a PIN immediately.
- **Reasoning:** The demo was not authentication, leaked a secret into the APK, created a visible
  and audible disclosure risk, and coupled security state to the public calculator. Keeping it
  behind a flag would retain an unauthenticated route and a release-artifact risk. Replacing it in
  WP1 would violate the explicit scope boundary and pre-empt the reviewed activation design.
- **Result:** Previously intercepted four-digit input now evaluates as an ordinary number. No
  protected destination exists.
- **Unresolved:** The actual future activation mechanism, credential policy, duress behavior and
  recovery flow remain owner decisions for a later work package.

## ADR-005 — Keep security state out of calculator state

- **Decision:** `CalculatorUiState` contains calculator state only. No authentication, protected
  session, interception or alert state is added.
- **Alternatives considered:** Add a `SecurityState` field to the existing state.
- **Reasoning:** WP0 identified the public UI coupling as the direct cause of the disclosure
  finding. Future activation must be handled by a host-level asynchronous gate, not rendered by the
  calculator.
- **Unresolved:** Exact host-level coordinator/session API, and whether future protected features
  require a separate module.

## ADR-006 — Use native Compose semantics for the accessibility foundation

- **Decision:** Add `core/accessibility/AccessibleCalculatorKey`, backed by native Compose
  `clickable`, `Role.Button`, explicit content descriptions, optional state descriptions and
  `minimumInteractiveComponentSize()`.
- **Alternatives considered:** Custom accessibility overlays, custom gesture handling, or relying
  only on visible text.
- **Reasoning:** Native semantics work with TalkBack, Switch Access and keyboard focus without a
  parallel accessibility implementation. The equals key previously used pointer gestures and had
  no native click action; it now exposes one.
- **Not claimed:** Full WCAG compliance, full keypad remediation, responsive large-font layout or
  complete screen-reader flow. Those remain WP2 work.

## ADR-007 — Disable backup and exclude app data from extraction

- **Decision:** Set `android:allowBackup="false"`, `android:fullBackupContent="false"` and add
  `data_extraction_rules.xml` excluding shared preferences, files and databases from cloud backup
  and device transfer.
- **Alternatives considered:** Keep backup enabled and exclude only selected keys.
- **Reasoning:** The calculator history is plaintext and the prototype has no protected data store.
  Disabling backup and transfer reduces accidental data propagation. It does not make local data
  encrypted or safe on a compromised device.
- **Unresolved:** Future protected evidence storage requires a separate encryption/key-recovery
  design; backup policy must be revisited with it.

## ADR-008 — Inject the history repository into a plain ViewModel

- **Decision:** Make `CalculatorViewModel` a plain `ViewModel` that receives
  `CalculatorHistoryRepository`; construct the Android repository in `CalculatorViewModelFactory`
  at the app host.
- **Alternatives considered:** Retain `AndroidViewModel` with direct `SharedPreferences` access.
- **Reasoning:** Keeps the ViewModel JVM-testable and removes Android storage construction from
  presentation. Enables deterministic regression tests with a fake repository.
- **Known debt:** The expression buffer is not saved across process death.

## ADR-009 — Do not create empty `core/security` or `core/testing` packages

- **Decision:** Omit those packages until there is real production code or shared test utility.
- **Alternatives considered:** Create placeholder interfaces/classes to mirror the proposed tree.
- **Reasoning:** The WP1 brief prohibits speculative abstractions and empty placeholder packages.
  The future integration point is documented in the architecture and security documents.
- **Unresolved:** The first real `core/security` API should be defined with the protection design,
  not invented in WP1.

## ADR-010 — Do not globally disable calculator screenshots

- **Decision:** Leave ordinary calculator screenshots enabled.
- **Alternatives considered:** Set `FLAG_SECURE` on the main activity now.
- **Reasoning:** There is no protected screen or sensitive session in WP1; globally blocking
  screenshots would impair normal calculator use without protecting anything. A future protected
  session must define a scoped screenshot/recent-app policy.
- **Unresolved:** How to apply `FLAG_SECURE` without a visible transition or disclosure, and how to
  handle recent-app thumbnails and lifecycle clearing.

## ADR-011 — No backend or alert provider selection

- **Decision:** Do not add network permissions, Firebase, SMS, cloud storage or an alert client.
- **Alternatives considered:** Add a provider-agnostic stub or a demo endpoint.
- **Reasoning:** Provider choice, data residency, responder trust, retention and delivery semantics
  require explicit stakeholder approval and a separate threat-model review.
- **Unresolved:** Backend provider, hosting region, transport/authentication contract, delivery
  guarantees, retention, deletion and responder verification.

## Unresolved stakeholder decisions

1. Whether the app should require device credential, an app passphrase, biometrics, or a
   combination for protected activation.
2. How silent activation can remain accessible to blind/low-vision users without disclosing the
   feature to an observer.
3. Duress behavior, decoy destination and cancellation semantics.
4. Protected screenshot/recent-app policy and session timeout.
5. Evidence encryption/key recovery and who can authorize recovery.
6. Trusted-responder model, verification and revocation.
7. Backend provider, region, retention and deletion policy.
8. Application ID/package naming before any public release (WP0 noted package disclosure risk).
9. Whether to upgrade dependencies and target SDK in WP2 or a later dedicated work package.

## ADR-012 — Optional biometric unlock bound to PIN and Keystore (SNET-07.2)

- **Decision:** Add an opt-in fingerprint unlock using AndroidX Biometric
  `BiometricPrompt` restricted to `BIOMETRIC_STRONG`, gated by a PIN
  verification, with the unlock token sealed under an auth-bound Android
  Keystore AES-256-GCM key. The feature calls the existing
  `SessionManager.unlock()` — it is not a second session authority. It is
  disabled by default, revocable on PIN change / enrollment change / private
  data wipe / explicit disable, and always falls back to PIN.
- **Alternatives considered:** (a) Store a "biometric ok" flag in
  SharedPreferences — rejected: trivially bypassable, no cryptographic binding.
  (b) Allow `BIOMETRIC_WEAK`/`DEVICE_CREDENTIAL` fallback — rejected: weakens
  the auth contract and silently degrades to device PIN/pattern.
  (c) A separate biometric session/token authority — rejected: violates the
  single-session-authority rule.
- **Reasoning:** Keystore-bound `CryptoObject` authentication makes successful
  decryption itself the proof; the sealed token + PIN-verifier fingerprint
  binding auto-revokes on credential change; `attemptSeq` drops stale prompt
  callbacks. PIN remains primary so PIN-only mode is always available.
- **Unresolved:** Biometric coercion risk is inherent (an attacker who can
  reach an unlocked device may use the enrolled finger); documented in-app and
  PIN disable is one tap away. Real-prompt UX requires owner verification on
  enrolled hardware.

## ADR-013 — Calculator keys stay focusable in touch mode (SNET-07.2)

- **Decision:** `AccessibleCalculatorKey` applies `Modifier.focusable()` in
  addition to `clickable()`. `clickable` internally uses
  `focusableInNonTouchMode`, so keys were unreachable by keyboard/Switch
  Access focus and by `requestFocus()` while the window was in touch mode —
  the root cause of the three `CalculatorAccessibilityTest` focus failures
  reproduced on emulator API 35 and previously on TECNO BD4j.
- **Alternatives considered:** Leave as-is and treat failures as device
  quirks — rejected: reproduced deterministically off-device; keyboard users
  without a focus-mode flip could not reach keys. Weakening/removing the
  tests — prohibited by the work package.
- **Reasoning:** `focusable()` keeps one focus target per key in both input
  modes; `clickable` still owns click/role/key-activation semantics. Verified
  by the previously failing tests on emulator (see report 04).
- **Unresolved:** None known; double focus-target behavior in non-touch mode
  resolves to the same LayoutNode bounds.
