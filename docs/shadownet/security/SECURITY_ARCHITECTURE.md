# ShadowNet Security Architecture Requirements

Status: **design requirements only**. None of the protected-feature controls below are implemented
in WP1. This document does not approve a cryptographic protocol, backend provider or recovery
scheme, and the design has not been independently reviewed.

## 1. Scope and principles

The current build is an ordinary calculator. A future work package must add a host-level protection
boundary before any survivor-facing feature is enabled. Requirements:

1. **No default credentials.** There must be no universal PIN, secret sequence, hardcoded verifier or
   shared activation code.
2. **Separation.** The public calculator must not render authentication, duress, alert or protected
   session state.
3. **Least data.** Collect and retain only what a reviewed use case requires.
4. **Silence by default.** Activation and protected-session transitions must not create obvious
   visual, audible or notification disclosure unless the user has explicitly configured otherwise.
5. **Honest limits.** The app must state that it cannot protect data on a compromised device.
6. **Review before deployment.** Cryptographic choices, duress behavior, backend contracts and
   recovery require independent security and survivor-safety review.

The current calculator history is plaintext. It must not be used for evidence, emergency records,
credentials or other protected data. A future protected store is separate from calculator history.

## 2. User-configured authentication

**Requirement:** Authentication must be user-configured during a deliberate setup flow, not
shipped as a default or derived from a public constant.

Design requirements:

- Enrolment must explain the safety trade-offs of a credential that can be coerced.
- Support a strong app passphrase and/or device credential/biometric, subject to an owner decision.
- A short numeric PIN may be permitted only if it is not the sole factor for high-risk actions and
  is protected by rate limiting and hardware-backed key wrapping; the minimum length/entropy policy
  is an unresolved owner decision.
- No universal fallback, support backdoor or shared recovery code.
- Authentication state must be held in the host protection layer, never in `CalculatorUiState`.
- Cancellation and failure must return safely to the ordinary calculator without a disclosure
  banner.

**Unresolved:** credential type, minimum entropy, biometric policy, device-credential fallback,
accessibility alternatives for users who cannot use biometrics, and recovery ownership.

## 3. Secure credential verification

**Requirement:** Verify credentials against a stored verifier, never store the raw credential.

Design requirements:

- Use a reviewed password/passphrase KDF with a unique salt and parameters chosen for the target
  device class. Candidate families include Argon2id, scrypt or PBKDF2-HMAC-SHA-256, but **no
  algorithm or parameter set is approved in WP1**.
- Compare verification values in constant time where applicable.
- Store only the verifier and required metadata; never log the credential or derived key.
- Bind verification to Android Keystore key material where the platform supports it, so copying
  the prefs file is insufficient.
- Define behavior for corrupted verifier data without falling back to an open state.
- Do not implement a custom cryptographic construction or invent a protocol.

**Unresolved:** KDF and parameters, Keystore key purpose/accessibility flags, biometric binding,
device-credential invalidation behavior and upgrade/migration policy.

## 4. Android Keystore integration

**Requirement:** Use Android Keystore for non-exportable key material; do not place raw keys in
preferences, source, logs or saved state.

Design requirements:

- Generate/import keys with the narrowest purpose and user-authentication policy that satisfies the
  approved flow.
- Specify behavior when the key is invalidated (device credential reset, biometric enrolment
  change, OS upgrade, backup/restore).
- Prefer hardware-backed/StrongBox keys where available, with a documented, tested fallback.
- Do not claim that Keystore protects a rooted or fully compromised device.
- Key rotation and destruction must be defined before evidence encryption is enabled.

**Unresolved:** key hierarchy, user-authentication validity window, StrongBox requirement, fallback
policy and key rotation.

## 5. Authentication attempt controls

**Requirement:** Rate-limit guessing and persist attempt state without creating an easy denial of
service or a disclosure channel.

Design requirements:

- Exponential or otherwise reviewed backoff; no unlimited rapid retries.
- Persist counters/lockout across process restarts and ordinary app relaunch.
- Do not show a visible banner, notification or screen-reader announcement that reveals the
  protected feature to an observer.
- Avoid automatic destructive wipes unless a separately reviewed, consented policy exists.
- Define how a legitimate user recovers from lockout without a universal bypass.
- Instrument attempts without logging sensitive input.

**Unresolved:** thresholds, backoff schedule, lockout duration, recovery and whether duress attempts
share counters.

## 6. Protected session management

**Requirement:** A protected session is explicit, time-bounded and cleared on safety-relevant
transitions.

Design requirements:

- Session state lives in the host protection layer, not the calculator feature.
- Define idle timeout, background timeout and process-death behavior.
- Clear protected data from UI state and transient buffers when the session locks.
- Do not persist decrypted protected content in saved state, logs, clipboard or ordinary history.
- Apply screenshot/recent-app policy only to protected content; ordinary calculator screenshots
  remain enabled unless a documented justification changes that.
- Handle configuration changes and lifecycle races without briefly rendering protected content.
- Provide a safe return to the ordinary calculator.

**Unresolved:** timeout values, screenshot/recents implementation, notification policy, process-death
restoration and whether a locked protected session can be resumed without reauthentication.

## 7. Duress behavior

**Requirement:** Duress behavior is a safety-critical product decision, not an implicit side effect
of a wrong password.

WP1 implements **no duress path**. Future design must explicitly choose among options such as:

- a separately configured duress credential with a silent, reviewed outcome;
- a decoy calculator/protected view;
- an alert without visual confirmation;
- no duress feature at all.

Requirements:

- Distinguish duress from ordinary authentication failure only in a way that an observer cannot
  detect.
- Define what data is exposed in a decoy and how it stays consistent.
- Prevent duress from accidentally destroying evidence or sending false alerts.
- Test under coercion scenarios with survivor-safety expertise.
- Provide clear user consent/education about the chosen behavior.

**Unresolved:** whether duress exists, its trigger, observable behavior, alert semantics, decoy
content and recovery. This requires stakeholder and expert review.

## 8. Data encryption

**Requirement:** Protected data at rest and in transit must be encrypted with reviewed,
authenticated constructions.

Design requirements:

- Use a platform-reviewed AEAD construction or a reviewed encrypted database library; no custom
  crypto.
- Unique nonces/IVs per encryption; never reuse a nonce with a key.
- Keys protected by Android Keystore; separate key domains for credentials, protected content and
  evidence where justified.
- Encrypt before writing to disk; avoid plaintext temporary files and crash dumps.
- Define integrity failure behavior: fail closed, do not silently return partial data.
- Keep ordinary calculator history outside the protected store and document that it is plaintext.
- Disable backup/exfiltration for protected stores and maintain the WP1 data-extraction rules until a
  reviewed protected backup design exists.

**Unresolved:** AEAD/library choice, key hierarchy, metadata leakage, database encryption, migration
and integrity-failure UX.

## 9. Evidence key recovery

**Requirement:** Recovery must be designed before any evidence is captured. WP1 captures no evidence.

Options to evaluate with stakeholders:

- no recovery (user loses access if the key/device is lost);
- a user-held recovery key stored offline;
- a reviewed escrow mechanism with split trust;
- organization-managed recovery for a service context.

Requirements:

- Define who can recover what, under which authorization, with audit and revocation.
- Do not create a universal backdoor or support-visible plaintext.
- Document the safety consequences of recovery for a user whose device is controlled by an abuser.
- Require independent cryptographic and privacy review before implementation.

**Unresolved:** recovery model, custodian, authorization, audit, deletion and survivor-safety
implications.

## 10. Offline alert persistence

**Requirement:** Any future alert queue must preserve integrity and privacy while offline and must
define delivery semantics honestly.

Design requirements:

- Store queued alerts encrypted, with integrity protection and bounded retention.
- Use idempotency keys and duplicate suppression.
- Define retry/backoff, ordering, cancellation and expiry.
- Do not silently claim delivery; expose status only through a non-disclosing, user-approved
  channel.
- Protect against queue tampering and replay.
- Provide a documented fallback when no network is available.
- Avoid storing location/evidence in the queue longer than necessary.

**Unresolved:** delivery guarantees, queue expiry, cancellation semantics, user-visible status and
provider failure behavior. No queue is implemented in WP1.

## 11. Backend authentication

**Requirement:** Every future backend request must be authenticated, authorized, replay-resistant
and associated with a revocable device/user identity.

Design requirements:

- TLS with proper certificate validation; do not add ad-hoc pinning as a substitute for protocol
  review.
- Per-device credentials or short-lived tokens with rotation and revocation.
- Request signing/replay protection and idempotency where required by the approved API.
- Server-side authorization per responder and per alert; never trust client-supplied ownership.
- Rate limiting, abuse monitoring and minimal payloads.
- No production secrets in the APK or repository.

**Unresolved:** provider, identity model, token lifetime, key storage, server authorization matrix
and incident response. No backend provider is selected.

## 12. Data minimization and retention

**Requirement:** Collect only data required by an approved use case and retain it for a defined,
short period.

Design requirements:

- Define a data inventory and purpose for every field.
- Prefer on-device processing and coarse location; no background collection without explicit
  approval.
- Set retention and deletion for local history, protected content, evidence and backend records.
- Avoid analytics that reveal calculator usage or protected activity.
- Document third-party processors and data residency.
- Provide deletion/export paths that do not disclose the feature to an observer.

**Unresolved:** retention periods, legal/privacy obligations, deletion verification and processor
inventory.

## 13. Consent and revocation

**Requirement:** Consent must be specific, informed, revocable and accessible.

Design requirements:

- Separate consent for protected features, location, evidence capture and responder sharing.
- Explain risks and limitations in plain language and accessible formats.
- Allow revocation without requiring the user to expose the feature to an observer.
- Define what happens to queued alerts, shared data and responder access after revocation.
- Do not use dark patterns or pre-checked consent.

**Unresolved:** consent copy, withdrawal effects, guardian/administrator model and legal review.

## 14. Safe accessibility feedback

**Requirement:** Accessibility must not become a disclosure channel.

Design requirements:

- Never expose security terms, duress state, protected destination names or alert state through
  public accessible names, state descriptions or live regions.
- Use neutral labels for the public calculator; keep activation feedback silent unless the user has
  explicitly configured an accessible confirmation.
- Support TalkBack, Switch Access and keyboard navigation without requiring voice input or complex
  gestures.
- Test that focus order and announcements do not reveal a hidden route.
- Recognize that a screen reader announcement can be overheard; this is a residual risk requiring
  user-configurable trade-offs.
- Do not claim WCAG compliance from the WP1 foundation.

**Unresolved:** accessible activation alternative, confirmation policy, screen-reader disclosure
trade-off and protected-screen focus behavior.

## 15. Threat traceability and review gate

The threats and residual risks are recorded in `THREAT_MODEL.md`. Before any protected feature is
implemented, the project owner must approve:

1. the authentication and recovery model;
2. the duress policy (including "no duress feature");
3. the protected screenshot/recents/lifecycle policy;
4. the backend/provider and data-retention model;
5. a cryptographic design review and an accessibility/survivor-safety review.

Until those decisions are recorded, this document is a set of requirements and open questions, not
an approved architecture.

## 16. SNET-07.2 implementation note (informative)

The following parts of this requirements document are now implemented and were
verified in SNET-07.2; the owner-approval gate above still stands for the
remaining open items:

- **§2/§3 authentication:** user-created numeric PIN (6–8 digits) verified
  against a salted PBKDF2-HMAC-SHA-256 verifier (`PinKdf`); no raw PIN is
  stored or logged. Persistent exponential-backoff throttling
  (`AuthThrottleStore`) bounds guessing.
- **§4/§2 biometric:** optional, disabled-by-default fingerprint unlock via
  AndroidX `BiometricPrompt` restricted to `BIOMETRIC_STRONG` with an
  auth-bound Keystore AES-256-GCM key (`AndroidBiometricKeyGuard`). No
  fingerprint data or plaintext PIN is stored; the sealed token is bound to a
  SHA-256 fingerprint of the PIN verifier and is revoked on PIN change,
  biometric-enrollment change, private-data wipe or explicit disable. PIN
  remains the primary credential and the only credential in PIN-only mode.
  Biometric coercion risk is documented in-app (Privacy settings) — a
  coerced/unlocked device may still be opened by fingerprint, so PIN-only
  mode is preserved.
- **§6 session:** `SessionManager` remains the single session authority;
  biometric success calls the same `unlock()` transition as PIN. Sessions
  lock on background and after the idle timeout; a process-death cold start
  always lands on the public calculator.
- **Verification:** JVM unit tests cover revocation, stale callbacks,
  key-invalidation detection and PIN auto-verify feedback; instrumented
  `BiometricSecurityTest` covers Keystore no-auth-use rejection, key
  deletion, store round-trip and session non-bypass on device.
