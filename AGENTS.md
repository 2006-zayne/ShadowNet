# Shadow Net — AGENTS.md

## 1. Mission and scope

Shadow Net is a native Android survivor-support academic prototype for a GBV-related project. The immediate submission target is 30 November 2026. Deliver a cohesive, installable, demonstrable application rather than a collection of disconnected screens. Do not represent the prototype as a validated emergency response service.

Repository previously documented at `/home/zayne/Shadownet`; verify the actual checkout, remote, branch and package before changing anything. The documented package is `com.shadownet.calculator`. Preserve the existing Kotlin + Jetpack Compose implementation and calculator engine. Do not rewrite in Flutter, React Native or web technology. Keep Shadow Net separate from Vasto, Spark and Zane.

Read the existing README, WP0 repository audit, WP1 security cleanup, WP2 accessibility reports and project requirements before implementing. The latest source is authoritative; historic reports are evidence, not proof of current behavior.

## 2. Submission priorities

Deliver an authentic calculator, personal PIN onboarding, authenticated private workspace, trusted-contact setup, emergency-message preparation and simulated sending, a protected incident journal, accessible support resources, privacy controls, a tested APK and clear submission documentation. Prioritize a complete end-to-end vertical slice over numerous unfinished features.

Real emergency dispatch, cloud evidence recovery, advanced duress functionality and public survivor deployment are separate safety-gated work. No live responder, SMS, emergency service or third-party provider may be contacted in demonstration mode. If a real sending provider is requested, establish its exact contract, authorized test destination, credentials management, consent, delivery verification and owner approval first. Do not invent a provider called Beam: the term was mentioned but its meaning has not been confirmed. Preserve any existing verified integration and document it before extending it.

## 3. UI and design quality

- Use native Compose and the established Material theme infrastructure; prefer reusable components and a single design-token system.
- Keep the calculator recognizable, convincing and fully functional. Correct broken key mappings and layout issues without gratuitously redesigning its appearance.
- Give the protected workspace a modern, calm, understated interface: clear typography, consistent spacing, coherent iconography, restrained colors, clean surfaces and useful empty states. Avoid excessive gradients, ornamental borders, heavy shadows and clutter.
- Establish common typography, color, spacing, shape, elevation and interaction tokens. Support light/dark/system theme consistently. Respect system insets, keyboard, rotation and small Android screens.
- Design onboarding, PIN confirmation, trusted contacts, alert composition, delivery status, journal, resources and privacy settings as one cohesive experience. No inert buttons, placeholder routes or fake success states.
- Use purposeful transitions; respect reduced-motion preferences where available. Do not rely on animation, color or sound alone to communicate state.
- Minimum 48dp interactive targets, meaningful Compose semantics, logical focus, readable contrast, large-text reflow and accessible errors. Test TalkBack and Switch Access on an authorized device when possible; do not claim certification from source inspection.
- No required speech, vision, gesture-only interaction or timed authentication interaction. Provide accessible, equivalent entry and operation paths. Review whether discreet presentation and accessibility requirements conflict; document tradeoffs with the owner rather than promising invisibility.

## 4. Authentication and PIN contract

- User-created PIN, entered and confirmed during explicit onboarding. Recommended default policy: minimum six numeric digits; Agent 01 must freeze the exact policy and accessible onboarding contract before dependent agents implement. Never select a universal PIN, embed a credential, restore the removed 7777 demo trigger or introduce an authentication bypass.
- Store only a salted, appropriately costed password/PIN verifier using established cryptographic primitives, with Android Keystore-backed protection where appropriate. Never store or log raw PINs. Use secure randomness. Document KDF parameters and test performance on low-resource Android devices.
- Implement persistent bounded failed-attempt throttling, accessible recovery guidance, and no destructive automatic wipe. Recovery must not silently bypass authentication or expose protected information. Do not claim that a short PIN defeats device compromise or offline brute force.
- A single authentication/session authority guards every protected route, deep link and restored navigation state. Lock on background/process recreation according to an explicitly tested lifecycle policy. Handle legitimate permission/system UI transitions safely. Provide an explicit lock/return-to-calculator action.
- Do not expose sensitive content in recent-app previews, logs, notifications, shared storage or backups. Use appropriate screen protection for protected surfaces, verify actual Android behavior, and acknowledge limitations on compromised devices.
- Use fictional data in demonstration builds. A demo entry path must not bypass the PIN gate; never ship a hidden universal demo credential. Do not add a covert entry mechanism without a documented safety/accessibility review. No duress or decoy implementation in this submission unless separately reviewed and approved.

## 5. Alert setup and sending

Implement one typed alert-delivery interface with a clearly marked demonstration adapter. Keep real provider integration separate and disabled by default for this submission.

Trusted contacts are explicitly entered, edited and removed by the user. Use fictional contacts for tests/demo. Validate contact formats and message fields; avoid contact-book permissions unless justified and separately approved. Show the intended recipient and message before sending. Provide an accessible confirmation/cancellation path without requiring voice.

Use an explicit state machine such as draft, confirming, queued, sending, simulated-delivered, failed and cancelled. Only use actual provider-confirmed delivery states in a separately authorized live integration; request acceptance is not proof of delivery or assistance. Simulated sending must be visibly and accessibly labeled. No fabricated receipts, no claims that help is coming, and no hidden outbound network requests.

If an offline queue is included, use the existing supported Android persistence and WorkManager patterns where appropriate. Use stable job identity, bounded retries, cancellation and clear status. A demo queued job must never turn into a real alert after reconnecting. Explain that Android background restrictions and connectivity can delay work. No automatic location collection, background surveillance or covert audio/video capture. Optional location in a later approved live workflow requires explicit permission and accurate freshness/status.

## 6. Journal, resources and privacy

Implement a minimal local incident journal using fictional entries for demonstration. Protect private content with authenticated encryption and Keystore-managed keys; keep it in app-private storage. Avoid plaintext sensitive data in preferences, databases, logs, exported files, backups or screenshots. Use existing vetted libraries; no homemade cryptography. If safe persistence is not ready, use clearly labeled transient demo data instead of insecure persistence.

Provide explicit create/read/edit/delete behavior, confirmation where appropriate, understandable failure recovery and a clear privacy explanation. No automatic capture, cloud uploads, real survivor data or unsupported legal/evidence-integrity claims. Resources must be verified before showing real helpline details; otherwise use labeled demonstration content. Do not contact emergency services in tests. Explain that the app cannot guarantee privacy, safety, response or delivery and is not ready for survivor use without specialist review.

## 7. Architecture and shared contracts

Agent 01 must verify the baseline and publish a small, compile-tested contract before parallel implementation begins. Define navigation routes and auth guards, session lifecycle, domain models, repository interfaces, alert-delivery interface and status semantics, persistence ownership, theme tokens, accessibility conventions, package locations and a file-ownership matrix. Prefer the repository's established architecture over speculative new frameworks. Keep UI state separate from domain logic and persistence. Use lifecycle-aware state, coroutines and structured concurrency; handle cancellation, process recreation and error states. No duplicated root navigation, databases, themes, authentication stores or background schedulers.

## 8. Agent coordination and Git

- Agent 01: foundation, calculator correctness, shared contracts, theme foundation and ownership map.
- Agent 02: PIN onboarding, secure authentication/session handling and protected navigation integration.
- Agent 03: private workspace UI, shared visual components and accessibility of workspace screens.
- Agent 04: trusted contacts, alert composition, demonstration sending and offline queue.
- Agent 05: incident journal, privacy controls and verified or clearly simulated support resources.
- Agent 06: final integration, acceptance, APK and submission documentation. Reserve until implementation reports arrive.

These boundaries are provisional until Agent 01 checks the actual tree. Branch from the same agreed foundation commit using isolated worktrees. Avoid concurrent edits to shared Gradle files, manifest, root navigation, theme tokens and persistence schema; foundation/integration owner coordinates these changes. Publish exact interfaces and dependency changes early. Commit and push feature branches, not independent main merges. If no remote is configured, report it instead of inventing one. Never force-push, delete others' work, reset dirty checkouts or commit credentials, signing keys, real contacts, private records or build caches.

## 9. Build, quality and security gates

Inspect actual Gradle tasks and installed toolchain. Use the project wrapper and established versions. Typical checks: `./gradlew testDebugUnitTest`, `./gradlew lintDebug`, `./gradlew assembleDebug`, and `./gradlew assembleDebugAndroidTest`; execute connected tests only with an authorized available device/emulator. Serialize memory-heavy builds on the limited development machine. Do not disable lint, suppress regressions or fabricate results. Check the built APK manifest, backup rules, unnecessary permissions and absence of universal credentials. Test navigation guards, incorrect PINs, lock lifecycle, process recreation, accessibility, queue failure/cancellation, data isolation, deletion and calculator regressions. Document any unexecuted tests and distinguish a compiled test from a passing executed test.

## 10. Integration and submission

Agent 06 reconciles actual implementations semantically, preserving approved work and resolving shared contracts. Verify current main, merge through authorized Git workflow, push final source and retain feature branches until acceptance. Build from the consolidated revision. Deliver an installable debug/demo APK (or an approved appropriately signed artifact), exact commit SHA, checksums, installation instructions, architecture overview, feature checklist, test results, known limitations, privacy/safety statement and a concise demonstration script using fictional data. No public store release, live alert deployment, paid services, destructive migrations or real survivor pilot without separate explicit approval and appropriate specialist review.

## 11. Reporting and decision discipline

Each agent writes a focused implementation report under `docs/shadownet/submission-sprint/<work-package>/` with baseline SHA, changes, contracts, tests, evidence, limitations and handoff. Report blockers promptly. Resolve routine reversible implementation decisions independently within scope; seek approval for new external services, live dispatch, sensitive data collection, security-policy changes, paid infrastructure and destructive operations. Never label a mock as live or a prototype as safety-certified. The owner performs final device acceptance. Do not mark the submission complete merely because Gradle builds successfully.
