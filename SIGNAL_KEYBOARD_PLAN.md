# Signal Keyboard: plan

The plan for this modified FUTO Keyboard. See [SIGNAL_KEYBOARD.md](SIGNAL_KEYBOARD.md) for what has already changed.
Unofficial and not affiliated with FUTO. Personal, non-commercial use under the FUTO Source First License 1.1.

## Goal
A keyboard whose suggestions, autocorrect and swipe match how *I* text. That includes mixed Hinglish/English
and my own spellings. The personal language model runs **only in apps I allow** (default: Signal). Everywhere
else it's the normal FUTO Keyboard, with no extra battery or memory use.

## Design
- **Base:** FUTO Keyboard. It runs offline, has swipe and voice typing, and has an on-device transformer LM.
- **Personal model:** FUTO's own 36M-parameter model (`ml4`), fine-tuned on my messages with FUTO's native
  LoRA trainer. Same architecture, tokenizer, metadata and autocorrect format, so the app loads it like any
  model. Bigger models (e.g. Qwen2.5 0.5B) were tried and rejected:
  - The vendored llama.cpp has no qwen2 support.
  - FUTO requires a SentencePiece tokenizer and its special-token format.
  - They would be too slow for the 350 ms / single-thread budget.
- **Per-app allowlist** (`AiApps.kt`):
  - A DataStore setting `lmAllowedApps`, defaulting to `org.thoughtcrime.securesms`.
  - `LanguageModelFacilitator.shouldPassThroughToLegacy()` returns true outside allowed apps. The keyboard then
    uses dictionary-only suggestions there.
  - `onStartInput()` schedules freeing the model after 3 minutes, and typing in an allowed app cancels it. This
    avoids reloading on quick app switches but frees memory when I'm done.
- **Privacy:**
  - The personal model and messages are never in this repo. A model trained on private chats can reproduce them.
  - The model is imported on the device through the existing Language models screen.
- **Separate app id:** the `signal` flavor, so it installs next to the official FUTO Keyboard.

## Steps
- [x] Fork, with the `signal-keyboard` branch on top of `upstream/master`
- [x] Allowlist setting + settings screen + LM gating + delayed unload
- [x] `signal` build flavor, modified-version notices
- [x] First personal model trained (separate private repo). On held-out messages vs the stock model:
      perplexity 906 → 42, autocorrect 15% → 48% (synthetic typos) and 20% → 36% (real typos),
      next-word 0.1% → 3.9% (still low; train longer)
- [x] First successful build: signed release via `signal-release.ps1` (JDK 17, SDK 35, NDK 28.2.13676358)
- [x] In-app updater from GitHub releases (Settings → Check for updates manually)
- [x] Emulator test (Android 15): setup, allowlist screen saves and sorts, update check reaches GitHub,
      personal model imports and becomes the active English model, no crashes
- [ ] Install on the phone from the GitHub release, enable it as the default keyboard
- [ ] Import the personal model (Text Prediction → Transformer Models → Import from file), set it for English
- [ ] Test in an allowed app: suggestions and autocorrect in my style; Hinglish isn't "corrected" to English
- [ ] Test in other apps: works normally, model not used, memory freed after 3 min
- [ ] Measure: suggestion latency (no LM timeouts), battery over a day vs. the stock keyboard
- [ ] Personal dictionary import with my vocabulary (Hinglish words, names, my spellings)
- [ ] Decide how to treat Signal's "Incognito keyboard" flag (`mNoLearning`)

## Later
- Dictation that comes out in my spelling (FUTO voice input + a cleanup pass)
- Different personal models per app
- Optionally bundle a model at build time from a local, git-ignored path (never committed)

## Keeping up with FUTO
```
git fetch upstream
git rebase upstream/master          # on branch signal-keyboard
git push --force-with-lease origin signal-keyboard
```
Changes are kept small and mostly in new files, so rebases should rarely conflict. If FUTO ships a new base
model or model format, the personal model is retrained on it with the same tools.
