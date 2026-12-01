# Signal Keyboard: a modified FUTO Keyboard

**Notice:** this is a modified version of [FUTO Keyboard](https://github.com/futo-org/android-keyboard),
made for personal, non-commercial use under the [FUTO Source First License 1.1](LICENSE.md).
It is not affiliated with or endorsed by FUTO. All FUTO licensing, copyright notices and payment
functionality are kept unchanged.

## What is different
- **AI suggestions only in chosen apps.** The transformer language model only runs while typing in apps
  on an allowlist (default: Signal, `org.thoughtcrime.securesms`). In all other apps the keyboard works
  normally without the model. The model is freed from memory 3 minutes after leaving an allowed app.
  Settings → Predictive text → *AI suggestions in these apps*.
- **Separate app id** (`signal` build flavor, `.signalkeyboard` suffix), so it installs next to the official app.
- **In-app updates from this repo's GitHub releases.** Settings → *Check for updates manually* (and FUTO's
  periodic update reminder) opens an update screen that fetches the latest release, downloads the APK and
  installs it over the current version. Only the `signal` flavor has the `INTERNET` and
  `REQUEST_INSTALL_PACKAGES` permissions, and only that screen uses the network. No crash reporting.
- Designed to be used with a personal language model fine-tuned on your own messages
  (training tools in a separate private repo). No personal model or data is
  included in this repository: a model trained on private chats can reproduce them, so import yours on the
  device via Settings → Predictive text → Language models.

## Changed files
- `java/src/org/futo/inputmethod/latin/uix/settings/pages/AiApps.kt` (new): allowlist setting + settings screen
- `java/src/org/futo/inputmethod/latin/xlm/LanguageModelFacilitator.kt`: allowlist check + delayed unload
- `java/src/org/futo/inputmethod/latin/uix/settings/pages/PredictiveText.kt`, `SettingsNavigator.kt`: settings entry
- `java/res/values/strings-signal-keyboard.xml` (new), `java/AndroidManifest.xml` (`<queries>` for the app list)
- `java/src/org/futo/inputmethod/latin/uix/settings/pages/SelfUpdate.kt` (new): GitHub release check + install
- `java/src/org/futo/inputmethod/updates/Update.kt`: "Check for updates" opens the in-app updater in the `signal` flavor
- `java/signal/AndroidManifest.xml` (new): updater permissions + install receiver
- `build.gradle`: `signal` flavor (uses the Play Store flavor's `CrashLoggingApplication`, i.e. no crash reporting)
- `signal-release.ps1` (new): build a signed release APK and publish it as a GitHub release

## Build and release
Release builds must always be signed with the **same key**, or Android won't install an update over the
old version. Create `keystore.properties` (git-ignored) next to `build.gradle`:
```
storeFile=D:/android/keys/signal-keyboard-release.jks
storePassword=...
keyAlias=signalkeyboard
keyPassword=...
```
Then:
```
.\signal-release.ps1                                  # build only -> D:\keyboard-src\releases\
.\signal-release.ps1 -Publish -Notes "What changed"   # build, push, create GitHub release build-<n>
```
The build number is the commit count of the branch, so every new commit gives a higher number. Release tags
are `build-<number>` with one `.apk` asset; the app compares that number with its own.
If the repo moves to another account, change `SelfUpdater.REPO` in `SelfUpdate.kt` and `-Repo` in the script.

## Staying up to date with FUTO
```
git fetch upstream
git rebase upstream/master    # on the signal-keyboard branch
```
