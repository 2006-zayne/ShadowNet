# 17 — Submission Demonstration Script

~10 minute demo using fictional data only. Emphasize: academic prototype, simulated alerts, no real emergency service.

## Setup

1. Install `app-debug.apk` on the demo device (`adb install -r`).
2. Airplane mode ON to prove offline operation.

## Script

1. **Calculator (1 min)** — "Shadow Net looks like an ordinary scientific calculator." Run a calculation, open history.
2. **Private space entry (1 min)** — Tap the private-space action. First run: create a 6–8 digit PIN, confirm it. "There is no default PIN and no bypass."
3. **Workspace (1 min)** — Show the calm dashboard: contacts, alerts, journal counts — all live from encrypted local stores.
4. **Trusted contacts (2 min)** — Add two fictional contacts (e.g. "Amina +255 700 000 001", "Baraka +255 700 000 002"). Edit one, show validation.
5. **Alert workflow (2 min)** — New alert → pick recipient → edit the prefilled demo message → review screen → "Send (simulated)". Point out: *"Simulated delivery completed — no real alert was sent."* Show status/history; demonstrate retry and cancel on a second draft.
6. **Journal (1 min)** — Create a fictional incident entry with date/time; open detail; edit it; delete with confirmation.
7. **Resources (1 min)** — Show bundled support resources; point at "Demo content" badges and the verification disclaimer.
8. **Privacy (2 min)** — Show theme switching (light/dark applies instantly everywhere). Show the privacy explainer. Optionally run "Delete all private data" with the confirmation dialog listing counts — returns to calculator, session locked.
9. **Security close (1 min)** — Background the app, return from recents: private content is hidden (FLAG_SECURE), PIN required again. "Everything is encrypted on-device; nothing leaves the phone; alerts are simulated."

## Closing line

"This is an academic survivor-support prototype demonstrating privacy-first design patterns — authenticated private space, encrypted local storage, simulated alert pipeline and honest labeling. It is not a certified emergency-response system."
