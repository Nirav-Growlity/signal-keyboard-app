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
- `signal-release.ps1` (new), `.github/workflows/signal-release.yml` (new): signed release builds on GitHub Actions
- `tools/signal-dict/` (new): builds custom `.dict` dictionaries
- Typing tweaks: auto-capitalization off by default (`Settings.java`, `SettingsValues.java`, `Typing.kt`),
  Gboard-style key preview (`KeyPreviewChoreographer.java`, `config-common.xml`)
- Look: Material You keyboard theme as default (`theme/presets/SignalMaterial.kt`, `ThemeOptions.kt`, ...)

## Build and release
Builds run on GitHub Actions (`.github/workflows/signal-release.yml`), not locally:
- every push to `signal-keyboard` builds a signed APK and publishes it as a **pre-release** `build-<n>`
  (the app ignores pre-releases), so it can be tested first;
- `.\signal-release.ps1 -Promote <n>` makes `build-<n>` the update the app offers;
- `.\signal-release.ps1 -Publish -Notes "What changed"` (or *Run workflow* on GitHub) builds and publishes
  straight to the app.

Release builds must always be signed with the **same key**, or Android won't install an update over the
old version. The workflow reads it from the repo's Actions secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`,
`KEY_ALIAS`, `KEY_PASSWORD`. For a local build (`.\signal-release.ps1 -Local`), create `keystore.properties`
(git-ignored) next to `build.gradle`:
```
storeFile=D:/android/keys/signal-keyboard-release.jks
storePassword=...
keyAlias=signalkeyboard
keyPassword=...
```
The build number is the commit count of the branch, so every new commit gives a higher number. Release tags
are `build-<number>` with one `.apk` asset; the app compares that number with its own.
If the repo moves to another account, change `SelfUpdater.REPO` in `SelfUpdate.kt` and `-Repo` in the script,
and add the four secrets to the new repo.

## Personal dictionary
`tools/signal-dict` builds a binary main dictionary (`.dict`) from FUTO word lists plus extra words, using
FUTO's own encoder (`.\tools\signal-dict\build.ps1 -Run <out.dict> en "<description>" <lists...>`).
Import the result on the phone by opening the file with the keyboard and choosing the language. Word lists
made from private messages stay out of this repo.

## Staying up to date with FUTO
```
git fetch upstream
git rebase upstream/master    # on the signal-keyboard branch
```
