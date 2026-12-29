# Contributing

Thanks for helping YogaNotes stay fast on old hardware.

## Ground rules

- **Old devices first.** Target: Lenovo Yoga Book 1st gen (Atom x5, 4 GB RAM, Android 7.1.1). If it lags there, it doesn't ship.
- **No new dependencies** without discussion. Pure Java, minSdk 23.
- **Never commit** keystores, tokens, APKs, or personal notes.
- Keep the main thread free: file IO, decoding and JSON parsing belong on background threads.

## Workflow

1. Fork, create a branch.
2. Make the change; bump `versionCode`/`versionName` in `app/AndroidManifest.xml` for releases.
3. Build with `./build.sh` and test on a real device or Android 7.1 emulator if possible. Say clearly what you tested on.
4. Open a pull request describing the change and how you verified it.

## Bug reports

Include device model, Android version, app version, and steps to reproduce. If the app froze, attach `Download/YogaNotes/crash.log` if present (it contains no tokens or note content).
