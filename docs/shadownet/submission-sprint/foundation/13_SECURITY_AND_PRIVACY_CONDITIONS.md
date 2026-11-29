# 13 — Security and Privacy Conditions

Builds on `docs/shadownet/security/{THREAT_MODEL,SECURITY_ARCHITECTURE}.md`.
Academic-prototype posture; not survivor-safety certified.

## Authentication boundaries

- `SessionManager` (core/security) is the sole session authority; `state:
  StateFlow<SessionState>` consulted by `RequireSession` on every protected route.
- PIN verification: PBKDF2-HMAC-SHA256 (120k iters, 32B salt) → verifier sealed by
  Keystore AES-256-GCM in `PinCredentialStore`. Raw PIN never stored/logged.
- Throttling: ≥3 failures → `5s·2^n` backoff capped 300 s, persisted across
  process death. No wipe, no bypass, no universal credential.
- Session: LOCKED at process start; locks on ON_STOP (background) and 180 s idle;
  re-auth required after lock. `unlock()` callable only post-verification.

## Local private-data protection

- `SecureStore` (`FileSecureStore`): AES-256-GCM per-key files in filesDir;
  256-bit data key wrapped by Keystore protector (`…_store` alias). Used by
  contacts, alert records, journal.
- Fail-closed: decrypt failure ⇒ treated as absent; never plaintext fallback.
- Plaintext remains only for: calculator history (documented), theme, throttle
  counters — all non-secret or explicitly public-surface.

## Platform protections (implemented/required)

- `allowBackup=false`, `fullBackupContent=false`, data-extraction excludes all
  domains → SecureStore/prefs/files not backed up or transferred.
- `ProtectedWindowEffect` (FLAG_SECURE) on every protected screen root →
  excluded from screenshots/recents while visible. Removed on leaving composition.
- Only `.app.MainActivity` exported; no deep links, no new components.
- No permissions beyond launcher defaults (verify `aapt dump permissions` at
  integration; the auto-generated DYNAMIC_RECEIVER permission is expected only).

## Logging / notifications / clipboard

- No `Log.*` of PINs, notes, contacts, messages, expressions. No analytics, no
  crash reporters, no third-party SDKs.
- No notifications in this submission (would risk disclosure); if added later,
  must be generic and non-sensitive.
- Do not put private content on clipboard by default.

## Session lifecycle failure modes

- Process death mid-alert: record stays QUEUED/SENDING in SecureStore; on next
  unlock the status screen shows honest state; demo transport never converts a
  queued record into a "real" send.
- Keystore invalidation (credential reset): protector open() throws → stores fail
  closed; user must re-enroll (documented; data effectively inaccessible — honest
  limitation).
- Corrupt verifier: `loadVerifier()` null → treated as unenrolled → setup flow.

## Explicitly unsafe / unverified (must be documented in submission)

- Rooted/compromised device: app-level encryption cannot protect against it.
- Shoulder surfing / nearby listeners can see/hear the screen incl. TalkBack.
- PIN is 6–8 digits: throttling slows guessing but does not make it unguessable;
  device compromise defeats it. Not a replacement for device lock.
- FLAG_SECURE doesn't stop camera photos of the physical screen or all
  accessibility services.
- No duress/decoy feature; an abuser demanding the PIN gets the private space.
- Journal is not tamper-evident/legal evidence.
- Simulated alerts deliver nothing; never represent them as real.

## Data deletion

`AppDataController.deleteAllPrivateData()` removes all private stores + credential
+ locks session. Verify at integration that files under `filesDir/secure_store/`
are gone and prefs keys removed.
