# 15 — Android Device Installation

**Status: BLOCKED — no device attached.**

- `adb devices -l` returned an empty list at build time; no authorized device or emulator is available on this machine.
- Per owner instruction, device installation is out of scope for this run; nothing was fabricated.
- `deploy_to_device.sh` was inspected earlier and requires an explicit device when multiples are connected; it was not executed.
- `connectedDebugAndroidTest` therefore could not run; instrumentation tests are compiled but unexecuted.

## When a device is available

```bash
adb devices -l                     # identify the owner's authorized device
./deploy_to_device.sh --device <serial>
# or
adb -s <serial> install -r app/build/outputs/apk/debug/app-debug.apk
```

Do not uninstall or clear app data without owner approval. Run destructive instrumentation tests only with fictional fixtures.
