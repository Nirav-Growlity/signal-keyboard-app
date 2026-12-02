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
  periodic update reminder) opens an update screen that fetches the latest release, downloads the APK to the
  cache and opens Android's own installer for it ("Do you want to update this app?"; the app then closes and
  is replaced, data kept). Only the `signal` flavor has the `INTERNET` and
  `REQUEST_INSTALL_PACKAGES` permissions; only that screen and the GIF panel (below) use the network. No crash reporting.
- **GIFs, stickers and Emoji Kitchen** (Gboard-style panel): GIF button in the tool row (or Actions → *GIFs & stickers*).
  GIFs and searchable stickers come from [KLIPY](https://docs.klipy.com/getting-started) with your own free API key
  (Settings → *GIFs & stickers*; never included in settings backups); Emoji Kitchen mixes come from Google's
  gstatic CDN and need no key. Picked images are downloaded to `cache/media/` (deleted after 24 h) and sent with
  `commitContent`, so it works in every app that accepts images. Nothing goes online until the panel is opened.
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
- `java/signal/AndroidManifest.xml` (new): updater permissions, install receiver, FileProvider for the APK, and the "Signal Keyboard" app/keyboard name (labels only)
- `java/signal/res/values/ic_launcher_background.xml` (new): blue icon background, so it is not mistaken for the official FUTO Keyboard
- `java/res/xml/signal_update_paths.xml` (new): FileProvider path for downloaded updates
- `build.gradle`: `signal` flavor (uses the Play Store flavor's `CrashLoggingApplication`, i.e. no crash reporting)
- `signal-release.ps1` (new), `.github/workflows/signal-release.yml` (new): signed release builds on GitHub Actions
- `tools/signal-dict/` (new): builds custom `.dict` dictionaries
- GIF & sticker panel: `java/src/org/futo/inputmethod/latin/uix/actions/gif/` (new: `GifStickerAction.kt` panel,
  `KlipyClient.kt`, `GifMedia.kt` image loader + download/send, `EmojiKitchenData.kt`, `GifStickerSettings.kt`
  settings page and keys `klipyApiKey`, `klipyContentFilter`, `klipyCustomerId`), `actions/Registry.kt` (appended
  `gif_sticker`), `SignalToolbar.kt`, `SettingsNavigator.kt`, `Home.kt`, `SettingsExporter.kt` (API key left out of
  backups), `java/res/drawable/gif_box.xml`, `java/res/xml/signal_update_paths.xml` (`media/` path),
  `java/signal/assets/emoji_kitchen.bin` + `tools/emoji-kitchen/build_emoji_kitchen.py` (regenerate from
  xsalazar/emoji-kitchen-backend `app/metadata.json`, downloaded outside the repo), `build.gradle` (signal assets dir)
- Typing tweaks: auto-capitalization off by default (`Settings.java`, `SettingsValues.java`, `Typing.kt`),
  Gboard-style key preview (`KeyPreviewChoreographer.java`, `config-common.xml`)
- Look: Material You keyboard theme as default (`theme/presets/SignalMaterial.kt`, `ThemeOptions.kt`, ...)
- Gboard look in the Material You theme only (other themes unchanged): rounded-rectangle keys and Enter key,
  no 1-0 hints unless *Show hints* is on, a tool row in the idle suggestion strip (`SignalToolbar.kt`),
  and Material 3 settings with a large-title bar and card lists (`settings/SignalSettingsStyle.kt`).
  Small hooks in `AdvancedThemeOptions.kt`, `BasicThemeProvider.kt`, `AdvancedThemeCustomizer.kt`, `ActionBar.kt`,
  `Components.kt`, `UserSettings.kt`, `Home.kt`. Settings now follow light/dark changes (`Theme.kt`, `SettingsActivity.kt`).

## Rule: updates never reset the user's settings
Every update installs over the old app and keeps its data: settings, theme, the apps allowed to use AI,
the imported model and dictionary, the personal dictionary and clipboard. When adding a feature:
- a new or changed default only applies while the setting is still unset; read it with a default
  (for example `Settings.DEFAULT_AUTO_CAP`), never write it on startup;
- never rename or remove a settings key, clear data, or change the package name or signing key;
- a one-time migration that writes a setting needs the user's explicit OK and a "done" flag so it runs
  only once (the only one: the switch to the Material You theme on 2026-12-02, which the owner asked for;
  `migrateToSignalMaterialThemeOnce`, flag `signalGboardThemeApplied`).

The release workflow enforces part of this: `.github/scripts/settings_guard.py` fails the build if a
settings key that existed in the last release is gone, and lists new code that writes settings. A key
that really must go is listed in `.github/settings-guard-allow.txt` with the reason.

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
