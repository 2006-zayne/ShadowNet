# ShadowNet Threat Model

Status: **design baseline for WP1 review**. This threat model covers the calculator prototype and
the requirements that future protected features must meet. It does not assert that future
mitigations exist.

## Scope and assumptions

- The current build is a public scientific calculator. It has no protected destination, real
  authentication, emergency alerting, location collection, evidence capture or backend.
- The device owner is assumed to be the intended user, but the model explicitly considers an
  abuser with physical access.
- Android platform security (app sandbox, device encryption, permission model) is assumed to work
  as designed on a non-compromised device. ShadowNet cannot guarantee concealment, confidentiality
  or availability on a rooted, compromised, instrumented or physically controlled device.
- No cryptographic protocol, backend provider, SMS path or recovery mechanism has been approved.
  Mitigations below are requirements to be designed and reviewed, not implemented controls.
- This model has not been independently reviewed.

## Assets

| Asset | Current state | Sensitivity |
|---|---|---|
| Calculator expression/history | Plaintext SharedPreferences, capped at 20 | Potentially intimate; not evidence-grade |
| Theme preference | Plaintext SharedPreferences | Low |
| Future activation credential/verifier | Not implemented | Critical |
| Future protected-session content | Not implemented | Critical |
| Future evidence (audio/photo/text) | Not implemented | Critical |
| Future location and responder data | Not implemented | High/Critical |
| Future alert delivery state | Not implemented | High |
| APK/source/package metadata | Present | Reveals app identity and implementation |
| Device notifications/recents/accessibility output | Ordinary calculator only | Disclosure channel |

## Trust boundaries

1. Public calculator UI ↔ user input.
2. Calculator feature ↔ Android host/lifecycle.
3. App sandbox ↔ other apps, accessibility services and the operating system.
4. Device ↔ future backend/network.
5. Future user/owner ↔ trusted responders and administrators.
6. Future protected session ↔ ordinary calculator state.

WP1 intentionally keeps boundary 6 absent: no protected state or route exists.

## Threats

### T-01 — Abuser with physical access to an unlocked device

- **Protected asset:** Calculator history; future protected content, credentials and evidence.
- **Threat actor:** Abuser, family member, intimate partner or anyone with temporary physical access.
- **Attack scenario:** The abuser picks up an unlocked device, opens the calculator, inspects
  history, reads visible content, or watches the user operate it.
- **Potential harm:** Discovery of help-seeking, escalation of violence, loss of safety planning,
  coerced disclosure.
- **Proposed mitigation:** Keep the public surface indistinguishable from a normal calculator;
  remove security banners/announcements; minimize stored history; provide a future explicit
  protected-session policy; avoid automatic disclosure of activation state. Device-level locking is
  the primary control and is outside the app.
- **Residual risk:** A user who leaves the device unlocked can expose ordinary calculator history
  today. No app can guarantee concealment from a physically present abuser.
- **Verification requirements:** Manual abuser-scenario review; screenshot/recents review; verify no
  security strings or protected routes; inspect history storage; test lifecycle transitions on a
  device.

### T-02 — Device inspection and application discovery

- **Protected asset:** Existence and nature of ShadowNet; future protected data.
- **Threat actor:** Abuser, forensic examiner, malicious app with device metadata access.
- **Attack scenario:** The abuser inspects Settings, app info, package names, APK metadata, recent
  tasks or source/CI artifacts and identifies ShadowNet or its security-related classes.
- **Potential harm:** Targeted coercion, destruction of evidence, increased surveillance.
- **Proposed mitigation:** Generic launcher name/icon; no security strings in the public UI; remove
  demo trigger and security packages; document package-name disclosure; decide on a less
  identifying application ID before release. Future protected feature names must not appear in
  public resources or accessibility labels.
- **Residual risk:** `applicationId = com.shadownet.calculator` and the repository/project name
  still identify the app. Renaming before first public release is a project-owner decision.
- **Verification requirements:** APK/resource string scan; `aapt dump badging`; package/Settings
  inspection; source grep for security terminology; release review.

### T-03 — Coerced authentication

- **Protected asset:** Protected session, credentials, evidence, responder contacts.
- **Threat actor:** Abuser who can compel the user to unlock the app.
- **Attack scenario:** The abuser demands that the user authenticate, or watches the user enter a
  credential; the user cannot safely refuse.
- **Potential harm:** Forced disclosure, retaliation, loss of trust, forced entry into a decoy or
  protected area.
- **Proposed mitigation:** Future design must consider a separately reviewed duress policy, decoy
  behavior, safe cancellation and silent escalation. Authentication must not be the only safety
  mechanism. No such behavior is implemented in WP1.
- **Residual risk:** No technical control can guarantee safety under direct coercion. A duress
  feature can itself create new disclosure and misuse risks.
- **Verification requirements:** Coercion-focused design review; usability/safety testing with
  domain experts; verify no visible/audible security state; test cancellation and failure paths.

### T-04 — Shoulder surfing

- **Protected asset:** Activation state, protected content, notification/recents content.
- **Threat actor:** Bystander, abuser, camera or screen recorder.
- **Attack scenario:** Someone observes the screen, notifications, recent-app thumbnail or screen
  reader output while the user activates or uses a protected feature.
- **Potential harm:** Discovery of the hidden feature, coercion, evidence exposure.
- **Proposed mitigation:** Ordinary calculator appearance; no security banner; future protected
  screen policy (scoped `FLAG_SECURE`, recents exclusion, transient notifications); avoid
  conspicuous transitions. Do not globally disable calculator screenshots without justification.
- **Residual risk:** Visual observation of a normal calculator is not sensitive today; future
  protected screens must be separately designed. `FLAG_SECURE` cannot prevent a camera recording
  the physical screen.
- **Verification requirements:** Screenshot/recents behavior tests; screen-reader observation;
  visual review under realistic conditions; accessibility feedback review.

### T-05 — Unauthorized access to cloud data

- **Protected asset:** Backed-up history, future evidence, responder data, credentials.
- **Threat actor:** Cloud account attacker, backup provider insider, malicious app with account
  access, abuser with account access.
- **Attack scenario:** Cloud backup or device-transfer data is accessed without authorization.
- **Potential harm:** Bulk disclosure of sensitive history/evidence and contacts.
- **Proposed mitigation:** WP1 disables backup (`allowBackup=false`, `fullBackupContent=false`) and
  excludes shared preferences/files/databases from cloud backup and device transfer. Future
  protected data must use a separately reviewed encrypted backend with least-privilege access,
  strong authentication, retention limits and deletion.
- **Residual risk:** Disabling Android backup does not protect data already copied by the user, a
  compromised account, or a future improperly configured backend. No backend exists yet.
- **Verification requirements:** Inspect merged manifest and data-extraction rules; test fresh
  install/backup behavior on supported API levels; future backend authorization tests.

### T-06 — Malicious applications and accessibility services

- **Protected asset:** Screen content, input, future credentials and protected session.
- **Threat actor:** Malicious app, accessibility service, screen overlay, clipboard monitor.
- **Attack scenario:** An installed app reads the screen through an accessibility service, overlays
  the UI, observes clipboard content or injects input.
- **Potential harm:** Credential capture, discovery of protected content, coerced navigation.
- **Proposed mitigation:** Keep only the launcher activity exported; do not expose protected
  content through intents, clipboard or notifications; avoid custom accessibility overlays;
  require explicit user consent for sensitive sharing; future protected session should minimize
  on-screen secrets and consider platform protections. Apps must not rely on `FLAG_SECURE` to stop
  every accessibility service.
- **Residual risk:** Android accessibility services and compromised OS components can observe
  legitimate UI. ShadowNet cannot reliably detect or defeat all malicious services.
- **Verification requirements:** Exported-component audit; clipboard/notification review; test with
  TalkBack and at least one third-party accessibility service; document limitations.

### T-07 — Lost or stolen device

- **Protected asset:** All local data, future protected session and evidence.
- **Threat actor:** Thief, finder, forensic attacker.
- **Attack scenario:** The device is lost/stolen and later unlocked, or local app data is extracted.
- **Potential harm:** Disclosure of history, contacts, evidence and activation secrets.
- **Proposed mitigation:** Rely on device lock and full-disk/file-based encryption; disable app
  backup; minimize local sensitive storage; future protected data requires app-level encryption and
  a reviewed key policy; no credential bypass. Remote wipe is a device-management decision, not
  implemented here.
- **Residual risk:** Plaintext calculator history remains readable by anyone who can run the app or
  access app-private storage on an unlocked/rooted device. No remote wipe is implemented.
- **Verification requirements:** Test on a locked/unlocked device; inspect backup state; future
  at-rest encryption tests; document device-lock assumptions.

### T-08 — Compromised or rooted device

- **Protected asset:** All local assets and future protected features.
- **Threat actor:** Root-capable attacker, malware, forensic tooling, malicious OS build.
- **Attack scenario:** An attacker reads app-private files, hooks the process, captures keystrokes or
  bypasses Android Keystore protections.
- **Potential harm:** Complete compromise of local data and authentication.
- **Proposed mitigation:** App-level encryption and Keystore-backed keys can raise the cost but
  cannot make a compromised device trustworthy. Minimize stored data, avoid long-lived plaintext
  secrets, and clearly communicate limitations.
- **Residual risk:** **ShadowNet cannot guarantee concealment or protection on a compromised or
  rooted device.** This is an explicit product limitation, not a bug to be hidden.
- **Verification requirements:** Security review against rooted-device assumptions; no claim of
  anti-root guarantees; test failure behavior when Keystore/integrity checks fail.

### T-09 — Network interception

- **Protected asset:** Future credentials, alert payloads, responder data, location.
- **Threat actor:** Network attacker, malicious proxy, compromised TLS endpoint.
- **Attack scenario:** Future traffic is intercepted, replayed, modified or redirected to an
  attacker-controlled service.
- **Potential harm:** Credential theft, false alerts, location disclosure, loss of delivery.
- **Proposed mitigation:** No network permission or client exists in WP1. Future design must use
  authenticated TLS with proper certificate validation, per-device credentials, replay protection,
  idempotency and minimal payloads. Do not add certificate pinning as a substitute for protocol
  review. No provider/protocol is selected.
- **Residual risk:** Not applicable to the current build because it has no network capability.
  Future residual risk depends on the approved backend design.
- **Verification requirements:** Manifest/network permission audit for WP1; future transport
  security review, interception tests and replay/idempotency tests.

### T-10 — Unauthorized location disclosure

- **Protected asset:** User location and location history.
- **Threat actor:** Malicious app, abuser, backend insider, over-broad emergency workflow.
- **Attack scenario:** Location is collected without consent, retained too long, shared with the
  wrong responder or exposed in logs/backups/notifications.
- **Potential harm:** Stalking, tracking, retaliation, disclosure of a safe location.
- **Proposed mitigation:** WP1 requests no location permission and collects no location. Future
  design requires explicit consent, foreground/user-initiated collection, minimal precision,
  retention limits, revocation and a clear recipient list. No background tracking without a
  separately approved safety case.
- **Residual risk:** None in the current build; future risk is high if consent/recipient controls
  are poorly designed.
- **Verification requirements:** Permission audit in WP1; future consent-flow tests; verify
  revocation, payload minimization and retention.

### T-11 — Malicious or compromised trusted responder

- **Protected asset:** User identity, location, evidence, safety plan, responder directory.
- **Threat actor:** A responder account, insider, impersonator or compromised responder device.
- **Attack scenario:** A trusted responder abuses access, forwards evidence, or is impersonated by
  an abuser.
- **Potential harm:** Disclosure, stalking, loss of trust, retaliation.
- **Proposed mitigation:** Future responder verification, least-privilege access, explicit sharing
  consent, revocation, audit trails and minimal payloads. Do not let a responder browse all user
  data. No responder functionality exists in WP1.
- **Residual risk:** Human trust cannot be fully technicalized. Future responder compromise remains
  possible even with strong authentication.
- **Verification requirements:** Future authorization matrix, revocation tests, compromised-responder
  tabletop exercise, audit-log review.

### T-12 — Accidental emergency activation

- **Protected asset:** User safety, responder attention, alert credibility, concealment.
- **Threat actor:** User error, pocket input, accessibility misfire, malicious app.
- **Attack scenario:** A normal calculation or accidental gesture activates an alert, notifies a
  responder or reveals a protected screen.
- **Potential harm:** False alarm, abuser discovery, wasted responder capacity, loss of trust.
- **Proposed mitigation:** No activation exists in WP1. Future design must use a deliberate,
  accessible activation path with clear cancellation/cooldown, avoid accidental ordinary
  calculations triggering it, and test with assistive technologies. Security state must not be
  shown in the calculator.
- **Residual risk:** Any silent activation mechanism has some false-positive/false-negative risk.
- **Verification requirements:** False-positive/false-negative test plan; accessibility testing;
  pocket/gesture tests; rapid-input and calculation-collision tests.

### T-13 — Delayed or failed emergency delivery

- **Protected asset:** Timely help, alert integrity, user trust.
- **Threat actor:** Network outage, provider failure, device Doze/battery policy, misconfiguration,
  malicious interference.
- **Attack scenario:** An alert is queued but never delivered, delivered late, duplicated or sent to
  the wrong recipient.
- **Potential harm:** Missed rescue opportunity, false sense of safety, duplicate/confusing alerts.
- **Proposed mitigation:** No alerting exists in WP1. Future design must define delivery semantics,
  idempotency, retry/backoff, offline persistence, status reporting and a safe user-visible
  fallback that does not disclose the feature. A backend provider and protocol are not selected.
- **Residual risk:** Delivery cannot be guaranteed on all networks/devices. This must be stated in
  future product documentation.
- **Verification requirements:** Future failure-injection tests, offline/queue tests, duplicate
  suppression, provider status monitoring and a documented delivery SLA.

### T-14 — Accessibility-related disclosure risks

- **Protected asset:** Concealment of activation/protected state; accessible operation.
- **Threat actor:** Bystander, abuser, malicious accessibility service, screen reader output.
- **Attack scenario:** TalkBack announces a security label, protected destination, duress action or
  alert state; focus order reveals a hidden screen; custom gestures are unusable or forced.
- **Potential harm:** Immediate disclosure, coercion, exclusion of blind/low-vision users, accidental
  activation.
- **Proposed mitigation:** Never place security state in public UI semantics; use neutral accessible
  names; test with TalkBack/Switch Access; provide non-visual non-gesture alternatives; avoid
  requiring voice or complex gestures. WP1 adds native semantics to representative controls but
  does not implement a protected accessible flow.
- **Residual risk:** Screen readers necessarily announce focused content; a bystander can hear it.
  Future protected flows require a specific accessible-concealment design and user testing.
- **Verification requirements:** Semantics tests (WP1 representative controls), manual TalkBack
  traversal, Switch Access testing, keyboard focus tests, announcement review for security terms.

## Current WP1 mitigations actually implemented

- Removed demo trigger, hardcoded credential, interception banner/strings and hidden SHIFT+AC exit.
- No protected destination or unauthenticated route.
- Backup disabled and app data excluded from backup/device transfer.
- Only the launcher activity exported.
- No network, location, SMS, camera, microphone or storage permission added.
- No sensitive logging; history parse failures are silent.
- Plaintext calculator history documented as a residual limitation.
- Representative calculator keys use native accessible semantics and native click actions.
- No claim of complete security or accessibility.

## Explicit non-guarantees

ShadowNet cannot guarantee concealment, confidentiality, availability or physical safety on a
compromised, rooted, monitored or physically controlled device. It cannot prevent an abuser who can
compel the user from learning a credential. Future cryptographic and duress designs require
independent review before any survivor-facing deployment.
