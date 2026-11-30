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
- Designed to be used with a personal language model fine-tuned on your own messages
  (tools: [signal-keyboard](https://github.com/Nirav-Growlity/signal-keyboard)). No personal model or data is
  included in this repository: a model trained on private chats can reproduce them, so import yours on the
  device via Settings → Predictive text → Language models.

## Changed files
- `java/src/org/futo/inputmethod/latin/uix/settings/pages/AiApps.kt` (new): allowlist setting + settings screen
- `java/src/org/futo/inputmethod/latin/xlm/LanguageModelFacilitator.kt`: allowlist check + delayed unload
- `java/src/org/futo/inputmethod/latin/uix/settings/pages/PredictiveText.kt`, `SettingsNavigator.kt`: settings entry
- `java/res/values/strings-signal-keyboard.xml` (new), `java/AndroidManifest.xml` (`<queries>` for the app list)
- `build.gradle`: `signal` flavor

## Build
```
gradlew assembleSignalDebug
```

## Staying up to date with FUTO
```
git fetch upstream
git rebase upstream/master    # on the signal-keyboard branch
```
